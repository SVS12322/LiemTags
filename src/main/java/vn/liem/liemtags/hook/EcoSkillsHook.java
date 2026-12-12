package vn.liem.liemtags.hook;

import com.willfp.ecoskills.api.EcoSkillsAPI;
import com.willfp.ecoskills.api.modifiers.ModifierOperation;
import com.willfp.ecoskills.api.modifiers.StatModifier;
import com.willfp.ecoskills.stats.Stat;
import com.willfp.ecoskills.stats.Stats;
import com.willfp.libreforge.HolderProviderKt;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Cau noi EcoSkills — chi class nay cham toi com.willfp.*.
 *
 * <h2>Modifier rieng biet</h2>
 *
 * <p>Bonus cua tag la {@link StatModifier} rieng, KHONG ghi de chi so goc.
 * UUID modifier sinh tat dinh tu {@code "liemtags:" + playerUuid + ":" + statId},
 * nen add lap khong cong don va remove chinh xac tuyet doi.</p>
 *
 * <p>Namespace {@code liemtags:} tach han voi {@code liemlevel:} cua LiemLevel:
 * hai plugin cung cong vao mot stat van la 2 modifier doc lap, khong ghi de
 * nhau, go cai nay khong anh huong cai kia.</p>
 */
public final class EcoSkillsHook {

    private static final String NAMESPACE = "liemtags:";

    private final LiemTagsPlugin plugin;
    private boolean available;

    public EcoSkillsHook(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean init() {
        if (Bukkit.getPluginManager().getPlugin("EcoSkills") == null) {
            available = false;
            return false;
        }
        try {
            Class.forName("com.willfp.ecoskills.stats.Stats");
            available = true;
        } catch (Throwable t) {
            available = false;
            plugin.getLogger().warning("EcoSkills co mat nhung khong load duoc API: " + t.getMessage());
        }
        return available;
    }

    public boolean available() {
        return available;
    }

    /** UUID co dinh cho 1 cap (player, statId) trong namespace cua LiemTags. */
    public UUID modifierId(UUID playerId, String statId) {
        String key = NAMESPACE + playerId + ":" + statId.toLowerCase();
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    public Stat stat(String id) {
        if (!available) {
            return null;
        }
        try {
            Object found = Stats.INSTANCE.getByID(id.toLowerCase());
            return found instanceof Stat s ? s : null;
        } catch (Throwable t) {
            return null;
        }
    }

    public boolean hasStat(String id) {
        return stat(id) != null;
    }

    /**
     * Ap bonus cho 1 stat. Go ban cu truoc de tranh trung UUID, roi them moi
     * neu amount != 0.
     */
    public void apply(Player player, String statId, double amount, boolean multiply) {
        if (!available) {
            return;
        }
        Stat stat = stat(statId);
        if (stat == null) {
            return;
        }
        UUID id = modifierId(player.getUniqueId(), statId);
        try {
            EcoSkillsAPI.removeStatModifier(player, id);
            if (amount != 0) {
                ModifierOperation op = multiply ? ModifierOperation.MULTIPLY : ModifierOperation.ADD;
                EcoSkillsAPI.addStatModifier(player, new StatModifier(id, stat, amount, op));
            }
            refreshEffects(player);
        } catch (Throwable t) {
            plugin.getLogger().warning("Loi ap bonus " + statId + " cho "
                    + player.getName() + ": " + t.getMessage());
        }
    }

    /** Go bonus cua 1 stat. */
    public void remove(Player player, String statId) {
        if (!available) {
            return;
        }
        try {
            EcoSkillsAPI.removeStatModifier(player, modifierId(player.getUniqueId(), statId));
        } catch (Throwable ignored) {
        }
    }

    /** Go toan bo modifier do LiemTags tao ra cho player. */
    public void removeAll(Player player, java.util.Collection<String> knownStats) {
        if (!available) {
            return;
        }
        try {
            for (String statId : knownStats) {
                EcoSkillsAPI.removeStatModifier(player, modifierId(player.getUniqueId(), statId));
            }
            refreshEffects(player);
        } catch (Throwable t) {
            plugin.getLogger().warning("Loi go bonus cho " + player.getName() + ": " + t.getMessage());
        }
    }

    /** Gia tri bonus hien tai LiemTags dang giu tren player (0 neu khong co). */
    public double currentBonus(Player player, String statId) {
        if (!available) {
            return 0;
        }
        try {
            StatModifier modifier = EcoSkillsAPI.getStatModifier(player, modifierId(player.getUniqueId(), statId));
            return modifier == null ? 0 : modifier.getModifier();
        } catch (Throwable t) {
            return 0;
        }
    }

    /** Bao libreforge tinh lai effect/holder de chi so cap nhat ngay. */
    public void refreshEffects(Player player) {
        if (!available) {
            return;
        }
        try {
            HolderProviderKt.refreshHolders(player);
            HolderProviderKt.updateEffects(player);
        } catch (Throwable t) {
            plugin.getLogger().fine("Khong refresh duoc holder: " + t.getMessage());
        }
    }
}
