package vn.liem.liemtags.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chuyen text config -> Component, ho tro legacy &a, &#RRGGBB, va MiniMessage.
 *
 * <p>Cung mot dong co the tron: '&#47F8FF&l✦ <gradient:..>x</gradient>'.
 * Legacy duoc chuan hoa sang tag MiniMessage truoc khi parse, giong Text cua
 * LiemAnnouncer da chay that.</p>
 */
public final class Text {

    private static final Pattern HEX = Pattern.compile("&#([0-9A-Fa-f]{6})");
    private static final char SECTION = '\u00A7';
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private static final String[] CODES = {
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple",
            "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple",
            "yellow", "white"
    };

    private Text() {
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }
        String hexed = replaceHex(input);
        if (hasMiniTags(hexed)) {
            return MINI.deserialize(legacyToMini(hexed));
        }
        return LEGACY.deserialize(ChatColor.translateAlternateColorCodes('&', hexed));
    }

    /**
     * Chuoi legacy (§) de dung cho API khong nhan Component (PAPI, scoreboard
     * string...). Neu dong co tag MiniMessage thi parse ra Component roi
     * serialize — gradient bi flatten ve mau dau tien, nhung khong lo raw tag.
     */
    public static String legacy(String input) {
        if (input == null) {
            return "";
        }
        String hexed = replaceHex(input);
        if (hasMiniTags(hexed)) {
            try {
                return LEGACY.serialize(MINI.deserialize(legacyToMini(hexed)));
            } catch (Throwable ignored) {
                // tag sai -> roi xuong legacy thuan
            }
        }
        return ChatColor.translateAlternateColorCodes('&', hexed);
    }

    /** Bo toan bo mau/tag — dung de tinh do rong hoac so sanh. */
    public static String strip(String input) {
        if (input == null) {
            return "";
        }
        return ChatColor.stripColor(legacy(input)).replaceAll("<[^>]+>", "");
    }

    private static boolean hasMiniTags(String s) {
        return s.indexOf('<') >= 0 && s.indexOf('>') > s.indexOf('<');
    }

    static String legacyToMini(String input) {
        StringBuilder sb = new StringBuilder(input.length() + 16);
        int i = 0;
        while (i < input.length()) {
            char c = input.charAt(i);
            if (c == SECTION && i + 13 < input.length() && input.charAt(i + 1) == 'x') {
                StringBuilder hex = new StringBuilder("#");
                for (int k = 0; k < 6; k++) {
                    int idx = i + 2 + k * 2;
                    if (idx + 1 < input.length() && input.charAt(idx) == SECTION) {
                        hex.append(input.charAt(idx + 1));
                    }
                }
                sb.append('<').append(hex).append('>');
                i += 14;
                continue;
            }
            if ((c == '&' || c == SECTION) && i + 1 < input.length()) {
                char code = Character.toLowerCase(input.charAt(i + 1));
                String tag = tagFor(code);
                if (tag != null) {
                    sb.append('<').append(tag).append('>');
                    i += 2;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    private static String tagFor(char code) {
        if (code >= '0' && code <= '9') {
            return CODES[code - '0'];
        }
        if (code >= 'a' && code <= 'f') {
            return CODES[10 + (code - 'a')];
        }
        return switch (code) {
            case 'k' -> "obfuscated";
            case 'l' -> "bold";
            case 'm' -> "strikethrough";
            case 'n' -> "underlined";
            case 'o' -> "italic";
            case 'r' -> "reset";
            default -> null;
        };
    }

    private static String replaceHex(String input) {
        Matcher m = HEX.matcher(input);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            StringBuilder legacy = new StringBuilder();
            legacy.append(SECTION).append('x');
            for (char c : m.group(1).toCharArray()) {
                legacy.append(SECTION).append(c);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(legacy.toString()));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
