package vn.liem.liemtags.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import vn.liem.liemtags.model.TagDefinition;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Doc tags.yml thanh danh sach {@link TagDefinition} bat bien.
 *
 * <p>Toan bo tag duoc build trong map cuc bo roi swap vao field volatile —
 * /tagsadmin reload khong the lam hong vong doc cua GUI/listener dang chay.</p>
 */
public final class TagRegistry {

    private final JavaPlugin plugin;
    private final File file;

    private volatile Map<String, TagDefinition> tags = Map.of();

    public TagRegistry(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "tags.yml");
    }

    public void load() {
        Map<String, TagDefinition> loaded = new LinkedHashMap<>();
        if (!file.isFile()) {
            tags = Map.of();
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("tags");
        if (root == null) {
            tags = Map.of();
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            try {
                TagDefinition def = readTag(id.toLowerCase(Locale.ROOT), s);
                if (def != null) {
                    loaded.put(def.id(), def);
                }
            } catch (Exception e) {
                plugin.getLogger().warning("Bo qua tag loi '" + id + "': " + e.getMessage());
            }
        }
        tags = Map.copyOf(loaded);
        plugin.getLogger().info("Da nap " + tags.size() + " tag tu tags.yml");
    }

    private TagDefinition readTag(String id, ConfigurationSection s) {
        String display = s.getString("display");
        if (display == null || display.isBlank()) {
            return null;
        }
        List<String> description = List.copyOf(s.getStringList("description"));
        String icon = s.getString("icon", "PAPER");
        String permission = s.getString("permission");

        ConfigurationSection price = s.getConfigurationSection("price");
        double money = price == null ? 0 : price.getDouble("money", 0);
        double score = price == null ? 0 : price.getDouble("score", 0);

        boolean isDefault = s.getBoolean("default", false);

        List<TagDefinition.StatBonus> bonuses = new ArrayList<>();
        List<Map<?, ?>> rawBonuses = s.getMapList("bonuses");
        for (Map<?, ?> raw : rawBonuses) {
            Object stat = raw.get("stat");
            if (stat == null) {
                continue;
            }
            double amount = toDouble(raw.get("amount"), 0);
            String op = raw.get("operation") == null ? "ADD" : String.valueOf(raw.get("operation"));
            if (amount == 0) {
                continue;
            }
            bonuses.add(new TagDefinition.StatBonus(
                    String.valueOf(stat).toLowerCase(Locale.ROOT), amount, op));
        }

        return new TagDefinition(id, display, description, icon,
                permission == null ? "" : permission,
                Math.max(0, money), Math.max(0, score),
                isDefault, List.copyOf(bonuses));
    }

    private static double toDouble(Object o, double fallback) {
        if (o instanceof Number n) {
            return n.doubleValue();
        }
        try {
            return Double.parseDouble(String.valueOf(o));
        } catch (Exception e) {
            return fallback;
        }
    }

    // ---------------------------------------------------------------- query

    public TagDefinition get(String id) {
        return id == null ? null : tags.get(id.toLowerCase(Locale.ROOT));
    }

    public boolean exists(String id) {
        return get(id) != null;
    }

    public List<TagDefinition> list() {
        return new ArrayList<>(tags.values());
    }

    public Map<String, TagDefinition> all() {
        return tags;
    }

    public int size() {
        return tags.size();
    }

    /** Ten tat ca stat id xuat hien trong bat ky tag nao (dung de go modifier cu). */
    public java.util.Set<String> allStatIds() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (TagDefinition def : tags.values()) {
            for (TagDefinition.StatBonus bonus : def.bonuses()) {
                out.add(bonus.stat());
            }
        }
        return out;
    }

    /** Material icon, fallback PAPER neu sai. */
    public static Material iconOf(TagDefinition def) {
        Material m = Material.matchMaterial(def.iconMaterial().toUpperCase(Locale.ROOT));
        return m == null ? Material.PAPER : m;
    }
}
