package vn.liem.liemtags.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.config.TagRegistry;
import vn.liem.liemtags.model.TagDefinition;
import vn.liem.liemtags.util.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * GUI danh sach tag co phan trang.
 *
 * <p>Slot cuoi hang duoi: trang truoc / trang sau. Moi slot noi dung la 1 tag,
 * lore the hien trang thai (dang trang bi / da so huu / chua mo khoa) va gia.</p>
 */
public final class TagsGui implements InventoryHolder {

    private final LiemTagsPlugin plugin;
    private final Player viewer;
    private final int page;
    private final List<TagDefinition> pageTags;
    private Inventory inventory;

    private static final int PAGE_SIZE = 45;

    public TagsGui(LiemTagsPlugin plugin, Player viewer, int page) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.page = Math.max(0, page);

        List<TagDefinition> all = plugin.tagRegistry().list();
        if (plugin.getConfig().getBoolean("gui.sort-by-price", false)) {
            all.sort((a, b) -> Double.compare(a.priceMoney(), b.priceMoney()));
        }
        int from = this.page * PAGE_SIZE;
        int to = Math.min(all.size(), from + PAGE_SIZE);
        this.pageTags = from >= all.size() ? List.of() : all.subList(from, to);
    }

    public void open() {
        String title = plugin.getConfig().getString("gui.title", "&lThẻ Danh Hiệu")
                .replace("%page%", String.valueOf(page + 1))
                .replace("%pages%", String.valueOf(totalPages()));
        this.inventory = Bukkit.createInventory(this, 54,
                net.kyori.adventure.text.Component.text(Text.strip(title)));
        fill();
        viewer.openInventory(inventory);
    }

    private void fill() {
        Material filler = material(plugin.getConfig().getString("gui.filler", "GRAY_STAINED_GLASS_PANE"));
        ItemStack fillerItem = new ItemStack(filler);
        ItemMeta fm = fillerItem.getItemMeta();
        if (fm != null) {
            fm.setDisplayName(" ");
            fillerItem.setItemMeta(fm);
        }
        for (int i = 0; i < 45; i++) {
            inventory.setItem(i, fillerItem);
        }

        String equippedId = plugin.storage().equippedTag(viewer.getUniqueId());

        for (int i = 0; i < pageTags.size(); i++) {
            TagDefinition def = pageTags.get(i);
            inventory.setItem(i, buildIcon(def, equippedId));
        }

        // Dieu huong
        if (page > 0) {
            inventory.setItem(45, navItem(Material.ARROW, "&e« Trang trước"));
        }
        if (page < totalPages() - 1) {
            inventory.setItem(53, navItem(Material.ARROW, "&eTrang sau »"));
        }
        inventory.setItem(49, navItem(Material.BARRIER, "&cGỡ tag", "&7Bỏ danh hiệu đang trang bị"));
    }

    private ItemStack buildIcon(TagDefinition def, String equippedId) {
        ItemStack icon = new ItemStack(TagRegistry.iconOf(def));
        ItemMeta meta = icon.getItemMeta();
        if (meta == null) {
            return icon;
        }
        meta.setDisplayName(Text.legacy(def.display()));

        List<String> lore = new ArrayList<>();
        for (String line : def.description()) {
            lore.add(Text.legacy(line));
        }
        lore.add("");

        boolean equipped = def.id().equals(equippedId);
        boolean usable = plugin.tagManager().canUse(viewer, def);
        boolean owned = plugin.storage().ownsTag(viewer.getUniqueId(), def.id());

        if (equipped) {
            lore.add(Text.legacy(plugin.getConfig().getString("messages.gui-equipped", "&a✔ ĐANG TRANG BỊ")));
        } else if (usable) {
            lore.add(Text.legacy(plugin.getConfig().getString("messages.gui-owned", "&a✔ Đã sở hữu")));
            lore.add(Text.legacy(plugin.getConfig().getString("messages.gui-click-to-equip", "&aChuột trái: trang bị")));
        } else if (def.requiresPermission()) {
            lore.add(Text.legacy(plugin.getConfig().getString("messages.gui-locked", "&c✘ Chưa mở khóa")));
        } else {
            lore.add(Text.legacy(plugin.getConfig().getString("messages.gui-locked", "&c✘ Chưa mở khóa")));
            if (def.hasMoneyPrice()) {
                lore.add(Text.legacy("&7Giá: &a" + plugin.vault().format(def.priceMoney())));
            }
            if (def.hasScorePrice()) {
                lore.add(Text.legacy("&7Giá: &e" + formatScore(def.priceScore()) + " "
                        + plugin.score().displayName()));
            }
            lore.add(Text.legacy(plugin.getConfig().getString("messages.gui-click-to-buy", "&eChuột trái: mua")));
        }

        meta.setLore(lore);
        // PDC danh dau de listener biet day la tag nao
        meta.getPersistentDataContainer().set(plugin.guiTagKey(), org.bukkit.persistence.PersistentDataType.STRING, def.id());
        icon.setItemMeta(meta);
        return icon;
    }

    private ItemStack navItem(Material material, String name) {
        return navItem(material, name, null);
    }

    private ItemStack navItem(Material material, String name, String loreLine) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Text.legacy(name));
            if (loreLine != null) {
                meta.setLore(List.of(Text.legacy(loreLine)));
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private static Material material(String name) {
        Material m = Material.matchMaterial(name == null ? "" : name.toUpperCase());
        return m == null ? Material.GRAY_STAINED_GLASS_PANE : m;
    }

    private String formatScore(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    public int totalPages() {
        int total = plugin.tagRegistry().size();
        return Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    public int page() {
        return page;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
