package me.commandblacklist;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.command.UnknownCommandEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class CommandBlacklist extends JavaPlugin implements Listener {

    // daftar pola: akhiran * = awalan, tanpa * = persis
    private static final class Patterns {
        final List<String> exact = new ArrayList<>();
        final List<String> prefixes = new ArrayList<>();

        void load(List<String> raw) {
            for (String r : raw) {
                if (r == null) continue;
                String s = r.trim().toLowerCase(Locale.ROOT);
                if (s.startsWith("/")) s = s.substring(1);
                if (s.isEmpty()) continue;
                if (s.endsWith("*")) {
                    String pre = s.substring(0, s.length() - 1);
                    if (!pre.isEmpty()) prefixes.add(pre);
                } else {
                    exact.add(s);
                }
            }
        }

        boolean matches(String label) {
            String l = label.toLowerCase(Locale.ROOT);
            if (exact.contains(l)) return true;
            for (String p : prefixes) {
                if (l.startsWith(p)) return true;
            }
            return false;
        }
    }

    private final Patterns blacklist = new Patterns();
    private final Patterns allow = new Patterns();
    // command yang dikirim server ke tiap pemain (sama dengan saran tab)
    private final Map<UUID, Set<String>> known = new ConcurrentHashMap<>();

    private Component message;
    private boolean actionBar, sound, replaceUnknown, denyUnknown;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        blacklist.load(getConfig().getStringList("blacklist"));
        allow.load(getConfig().getStringList("allow"));

        message = LegacyComponentSerializer.legacyAmpersand().deserialize(
                getConfig().getString("message.text", "&cThis command does not exist"));
        actionBar = getConfig().getBoolean("message.action-bar", true);
        sound = getConfig().getBoolean("message.sound", true);
        replaceUnknown = getConfig().getBoolean("message.replace-unknown", true);
        denyUnknown = getConfig().getBoolean("message.deny-unknown-and-no-permission", true);

        getServer().getPluginManager().registerEvents(this, this);

        if (getConfig().getBoolean("message.replace-argument-errors", true)
                && Bukkit.getPluginManager().getPlugin("ProtocolLib") != null) {
            try {
                ArgumentErrorFilter.register(this, this::deny);
            } catch (Throwable t) {
                getLogger().warning("Filter pesan error argumen tidak aktif: " + t);
            }
        }
        getLogger().info("CommandBlacklist aktif: " + blacklist.exact.size() + " persis, "
                + blacklist.prefixes.size() + " awalan.");
    }

    void deny(Player p) {
        p.sendMessage(message);
        if (actionBar) p.sendActionBar(message);
        if (sound) p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, SoundCategory.MASTER, 1f, 1f);
    }

    // boleh dijalankan pemain ini? (ada di daftar yang dikirim server, atau terdaftar dan lolos permission)
    private boolean allowed(Player p, String label) {
        if (allow.matches(label)) return true;
        Set<String> k = known.get(p.getUniqueId());
        if (k != null && k.contains(label)) return true;
        Command cmd = Bukkit.getCommandMap().getCommand(label);
        return cmd != null && cmd.testPermissionSilent(p);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String raw = e.getMessage().trim();
        if (raw.startsWith("/")) raw = raw.substring(1);
        String label = raw.split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        if (label.isEmpty()) return;

        Player p = e.getPlayer();
        boolean block = blacklist.matches(label);
        if (!block && denyUnknown && !allowed(p, label)) block = true;

        if (block) {
            e.setCancelled(true);
            deny(p);
        }
    }

    // blacklist dihilangkan dari saran tab untuk semua pemain, termasuk OP
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSend(PlayerCommandSendEvent e) {
        e.getCommands().removeIf(blacklist::matches);
    }

    // catat daftar akhir yang diterima pemain
    @EventHandler(priority = EventPriority.MONITOR)
    public void onSendFinal(PlayerCommandSendEvent e) {
        Set<String> s = new HashSet<>();
        for (String c : e.getCommands()) s.add(c.toLowerCase(Locale.ROOT));
        known.put(e.getPlayer().getUniqueId(), s);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        known.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onUnknown(UnknownCommandEvent e) {
        if (replaceUnknown) e.message(message);
    }
}
