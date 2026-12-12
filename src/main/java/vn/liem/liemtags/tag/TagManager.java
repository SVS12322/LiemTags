package vn.liem.liemtags.tag;

import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.model.TagDefinition;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Trung tam logic: trang bi / go tag va dong bo modifier EcoSkills.
 *
 * <h2>Bat bien quan trong</h2>
 * <ul>
 *   <li>Moi nguoi choi toi da 1 tag dang trang bi. Trang bi tag moi -> go tag
 *       cu (va modifier cua no) TRUOC roi moi ap tag moi.</li>
 *   <li>Moi lan trang bi/go deu: xoa toan bo modifier cua LiemTags tren player,
 *       roi (neu co tag) ap lai bonus cua tag do. Cach nay chong ca truong hop
 *       du lieu cu bi lech.</li>
 *   <li>Modifier namespace {@code liemtags:} tach khoi {@code liemlevel:} nen
 *       cung stat van cong doc lap.</li>
 * </ul>
 *
 * <h2>Theo doi stat da ap</h2>
 *
 * <p>{@link #appliedStats} ghi nho moi stat id da tung duoc ap cho player,
 * ke ca khi tag do da bi xoa khoi tags.yml. Nho vay {@code clearModifiers}
 * go duoc ca modifier mo coi — neu chi dua vao {@code allStatIds()} cua
 * registry, xoa tag khoi file se de lai stat vinh vien.</p>
 */
public final class TagManager {

    private final LiemTagsPlugin plugin;

    /** player UUID -> tap stat id LiemTags da ap. */
    private final Map<UUID, Set<String>> appliedStats = new ConcurrentHashMap<>();

    public TagManager(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    // ---------------------------------------------------------------- equip

    public Result equip(Player player, String tagId) {
        TagDefinition def = plugin.tagRegistry().get(tagId);
        if (def == null) {
            return Result.NOT_FOUND;
        }
        if (!canUse(player, def)) {
            return Result.NOT_OWNED;
        }
        String current = plugin.storage().equippedTag(player.getUniqueId());
        if (def.id().equals(current)) {
            return Result.ALREADY_EQUIPPED;
        }

        // 1. Go modifier cua tag cu (neu co)
        clearModifiers(player);

        // 2. Luu trang bi moi
        plugin.storage().setEquipped(player.getUniqueId(), def.id());

        // 3. Ap bonus cua tag moi
        applyModifiers(player, def);

        return Result.EQUIPPED;
    }

    public Result unequip(Player player) {
        String current = plugin.storage().equippedTag(player.getUniqueId());
        if (current == null) {
            return Result.NOTHING_EQUIPPED;
        }
        clearModifiers(player);
        plugin.storage().setEquipped(player.getUniqueId(), null);
        return Result.UNEQUIPPED;
    }

    // ---------------------------------------------------------------- modifier

    /**
     * Ap bonus cua tag len player duoi dang StatModifier rieng.
     * Go modifier cu cua chinh stat do truoc (apply tu go ban cu).
     */
    public void applyModifiers(Player player, TagDefinition def) {
        if (!plugin.ecoSkills().available() || !def.hasBonuses()) {
            return;
        }
        Set<String> tracked = appliedStats.computeIfAbsent(
                player.getUniqueId(), k -> ConcurrentHashMap.newKeySet());
        for (TagDefinition.StatBonus bonus : def.bonuses()) {
            plugin.ecoSkills().apply(player, bonus.stat(), bonus.amount(), bonus.isMultiply());
            tracked.add(bonus.stat());
        }
    }

    /**
     * Go toan bo modifier do LiemTags tao ra tren player.
     *
     * <p>Quet hop union cua: stat trong tags.yml hien tai VA stat da tung ap
     * cho player nay. Nho vay modifier cua tag bi xoa khoi file van duoc go.</p>
     */
    public void clearModifiers(Player player) {
        if (!plugin.ecoSkills().available()) {
            return;
        }
        Set<String> stats = new java.util.HashSet<>(plugin.tagRegistry().allStatIds());
        Set<String> tracked = appliedStats.get(player.getUniqueId());
        if (tracked != null) {
            stats.addAll(tracked);
            tracked.clear();
        }
        plugin.ecoSkills().removeAll(player, stats);
    }

    /**
     * Dong bo lai modifier khi du lieu co the lech: admin sua bonus, thu hoi tag,
     * hoac player join lai (modifier co the bi EcoSkills xoa luc quit).
     */
    public void sync(Player player) {
        clearModifiers(player);
        String equipped = plugin.storage().equippedTag(player.getUniqueId());
        if (equipped == null) {
            return;
        }
        TagDefinition def = plugin.tagRegistry().get(equipped);
        if (def == null) {
            plugin.storage().setEquipped(player.getUniqueId(), null);
            return;
        }
        if (!canUse(player, def)) {
            plugin.storage().setEquipped(player.getUniqueId(), null);
            return;
        }
        applyModifiers(player, def);
    }

    // ---------------------------------------------------------------- permission / ownership

    /**
     * Nguoi choi co the dung tag khong:
     * <ul>
     *   <li>Tag co permission -> can quyen (bo qua quyen so huu).</li>
     *   <li>Tag default -> moi nguoi.</li>
     *   <li>Con lai -> phai da mua (co trong danh sach so huu).</li>
     * </ul>
     */
    public boolean canUse(Player player, TagDefinition def) {
        if (def.requiresPermission()) {
            return player.hasPermission(def.permission());
        }
        if (def.isDefault()) {
            return true;
        }
        return plugin.storage().ownsTag(player.getUniqueId(), def.id());
    }

    public TagDefinition equipped(Player player) {
        String id = plugin.storage().equippedTag(player.getUniqueId());
        return id == null ? null : plugin.tagRegistry().get(id);
    }

    public String equippedId(UUID uuid) {
        return plugin.storage().equippedTag(uuid);
    }

    public Set<String> owned(UUID uuid) {
        return plugin.storage().ownedTags(uuid);
    }

    /** Don trang thai theo doi khi player quit. */
    public void forget(UUID uuid) {
        appliedStats.remove(uuid);
    }

    public enum Result {
        EQUIPPED,
        UNEQUIPPED,
        NOT_FOUND,
        NOT_OWNED,
        ALREADY_EQUIPPED,
        NOTHING_EQUIPPED
    }
}
