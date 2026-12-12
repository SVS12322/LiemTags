package vn.liem.liemtags.util;

import org.bukkit.command.CommandSender;
import vn.liem.liemtags.LiemTagsPlugin;

import java.util.Map;

/** Gui message theo key trong config, ho tro placeholder don gian. */
public final class Msg {

    private Msg() {
    }

    public static void send(CommandSender target, LiemTagsPlugin plugin, String key) {
        send(target, plugin, key, Map.of());
    }

    public static void send(CommandSender target, LiemTagsPlugin plugin, String key,
                            Map<String, String> placeholders) {
        if (target == null) {
            return;
        }
        String raw = plugin.getConfig().getString("messages." + key);
        if (raw == null) {
            return;
        }
        String prefix = plugin.getConfig().getString("messages.prefix", "");
        String out = raw.contains("%prefix%") ? raw.replace("%prefix%", prefix) : prefix + raw;
        target.sendMessage(Text.legacy(apply(out, placeholders)));
    }

    private static String apply(String input, Map<String, String> placeholders) {
        if (placeholders.isEmpty()) {
            return input;
        }
        String out = input;
        for (Map.Entry<String, String> e : placeholders.entrySet()) {
            out = out.replace("%" + e.getKey() + "%", e.getValue());
        }
        return out;
    }
}
