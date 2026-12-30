package me.commandblacklist;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

// opsional: mengganti pesan error argumen bawaan Minecraft (butuh ProtocolLib)
final class ArgumentErrorFilter {
    private ArgumentErrorFilter() { }

    static void register(JavaPlugin owner, Consumer<Player> responder) {
        ProtocolLibrary.getProtocolManager().addPacketListener(
                new PacketAdapter(owner, ListenerPriority.HIGH, PacketType.Play.Server.SYSTEM_CHAT) {
                    @Override
                    public void onPacketSending(PacketEvent e) {
                        handle(owner, responder, e);
                    }
                });
    }

    private static void handle(Plugin owner, Consumer<Player> responder, PacketEvent e) {
        String json = read(e.getPacket());
        if (json == null) return;

        boolean first = json.contains("command.unknown.command")
                || json.contains("command.unknown.argument");
        boolean context = json.contains("command.context.here")
                || json.contains("command.context.parse_error");
        if (!first && !context) return;

        e.setCancelled(true);       // buang pesan bawaan
        if (!first) return;         // baris <--[HERE]: cukup dibuang

        Player p = e.getPlayer();
        if (p == null) return;
        p.getScheduler().run(owner, t -> responder.accept(p), null);
    }

    private static String read(PacketContainer pk) {
        try {
            WrappedChatComponent c = pk.getChatComponents().readSafely(0);
            if (c != null) return c.getJson();
        } catch (Throwable ignored) { }
        try {
            String s = pk.getStrings().readSafely(0);
            if (s != null) return s;
        } catch (Throwable ignored) { }
        return null;
    }
}
