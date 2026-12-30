package me.commandblacklist;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.command.UnknownCommandEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class CommandBlacklist extends JavaPlugin implements Listener {
    private final List<String> exact = new ArrayList<>();
    private final List<String> prefixes = new ArrayList<>();
    private Component message;
    private boolean actionBar, sound, replaceUnknown;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        for (String raw : getConfig().getStringList("blacklist")) {
            if (raw == null) continue;
            String s = raw.trim().toLowerCase(Locale.ROOT);
            if (s.startsWith("/")) s = s.substring(1);
            if (s.isEmpty()) continue;
            if (s.endsWith("*")) {
                String pre = s.substring(0, s.length() - 1);
                if (!pre.isEmpty()) prefixes.add(pre);
            } else {
                exact.add(s);
            }
        }

        message = LegacyComponentSerializer.legacyAmpersand().deserialize(
                getConfig().getString("message.text", "&cThis command does not exist"));
        actionBar = getConfig().getBoolean("message.action-bar", true);
        sound = getConfig().getBoolean("message.sound", true);
        replaceUnknown = getConfig().getBoolean("message.replace-unknown", true);

        getServer().getPluginManager().registerEvents(this, this);

        if (getConfig().getBoolean("message.replace-argument-errors", true)
                && Bukkit.getPluginManager().getPlugin("ProtocolLib") != null) {
            try {
                ArgumentErrorFilter.register(this, this::deny);
            } catch (Throwable t) {
                getLogger().warning("Filter pesan error argumen tidak aktif: " + t);
            }
        }
        getLogger().info("CommandBlacklist aktif: " + exact.size() + " persis, "
                + prefixes.size() + " awalan.");
    }

    private boolean blacklisted(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        if (exact.contains(l)) return true;
        for (String p : prefixes) {
            if (l.startsWith(p)) return true;
        }
        return false;
    }

    void deny(Player p) {
        p.sendMessage(message);
        if (actionBar) p.sendActionBar(message);
        if (sound) p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, SoundCategory.MASTER, 1f, 1f);
    }

    // diblokir untuk semua pemain, termasuk OP
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String raw = e.getMessage().trim();
        if (raw.startsWith("/")) raw = raw.substring(1);
        String label = raw.split("\\s+", 2)[0];
        if (label.isEmpty() || !blacklisted(label)) return;
        e.setCancelled(true);
        deny(e.getPlayer());
    }

    // dihilangkan dari saran tab untuk semua pemain, termasuk OP
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSend(PlayerCommandSendEvent e) {
        e.getCommands().removeIf(this::blacklisted);
    }

    @EventHandler
    public void onUnknown(UnknownCommandEvent e) {
        if (replaceUnknown) e.message(message);
    }
}
