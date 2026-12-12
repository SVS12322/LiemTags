package vn.liem.liemtags.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.model.TagDefinition;

/**
 * Placeholder API cho LiemTags.
 *
 * <p>Placeholder:</p>
 * <ul>
 *   <li>{@code %liemtags_tag%} — tag dang trang bi (da parse mau + PAPI con)</li>
 *   <li>{@code %liemtags_tag_plain%} — tag dang trang bi, bo het mau</li>
 *   <li>{@code %liemtags_tag_id%} — id tag dang trang bi (hoặc {@code -})</li>
 *   <li>{@code %liemtags_equipped%} — 1/0 người chơi có đang trang bị tag không</li>
 *   <li>{@code %liemtags_has_<id>%} — 1/0 người chơi có sở hữu tag đó không</li>
 *   <li>{@code %liemtags_owns_<id>%} — như has (alias rõ nghĩa hơn)</li>
 *   <li>{@code %liemtags_count%} — số tag đã sở hữu</li>
 * </ul>
 */
public final class PlaceholderHook extends PlaceholderExpansion {

    private final LiemTagsPlugin plugin;

    public PlaceholderHook(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "liemtags";
    }

    @Override
    public String getAuthor() {
        return "Liem";
    }

    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, String params) {
        if (player == null) {
            return "";
        }
        String p = params.toLowerCase(java.util.Locale.ROOT);

        if (p.equals("tag")) {
            TagDefinition def = plugin.tagManager().equipped(player);
            return def == null ? "" : renderDisplay(player, def);
        }
        if (p.equals("tag_plain")) {
            TagDefinition def = plugin.tagManager().equipped(player);
            return def == null ? "" : vn.liem.liemtags.util.Text.strip(renderDisplay(player, def));
        }
        if (p.equals("tag_id")) {
            String id = plugin.storage().equippedTag(player.getUniqueId());
            return id == null ? "-" : id;
        }
        if (p.equals("equipped")) {
            return plugin.storage().equippedTag(player.getUniqueId()) != null ? "1" : "0";
        }
        if (p.equals("count")) {
            return String.valueOf(plugin.storage().ownedTags(player.getUniqueId()).size());
        }
        if (p.startsWith("has_") || p.startsWith("owns_")) {
            String id = p.substring(p.indexOf('_') + 1);
            boolean owned = plugin.storage().ownsTag(player.getUniqueId(), id);
            if (!owned) {
                // tag default cung coi la so huu
                TagDefinition def = plugin.tagRegistry().get(id);
                if (def != null && def.isDefault()) {
                    owned = true;
                }
            }
            return owned ? "1" : "0";
        }
        return null;
    }

    /**
     * Tag co the chua placeholder khac ben trong (vd. %player_name%), nen
     * parse PAPI long nhau truoc khi doi sang mau.
     */
    private String renderDisplay(Player player, TagDefinition def) {
        String raw = def.display();
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            try {
                raw = PlaceholderAPI.setPlaceholders(player, raw);
            } catch (Throwable ignored) {
            }
        }
        return vn.liem.liemtags.util.Text.legacy(raw);
    }
}
