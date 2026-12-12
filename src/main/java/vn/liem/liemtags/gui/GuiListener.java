package vn.liem.liemtags.gui;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.model.TagDefinition;
import vn.liem.liemtags.tag.PurchaseService;
import vn.liem.liemtags.tag.TagManager;
import vn.liem.liemtags.util.Msg;

import java.util.Map;

/**
 * Xu ly click trong {@link TagsGui}.
 *
 * <ul>
 *   <li>Click icon tag: neu dang trang bi -> go; neu da so huu -> trang bi;
 *       neu chua -> mua (tu dong chon cach thanh toan).</li>
 *   <li>Slot 45/53: chuyen trang. Slot 49: go tag.</li>
 * </ul>
 */
public final class GuiListener implements Listener {

    private final LiemTagsPlugin plugin;

    public GuiListener(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof TagsGui gui)) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        event.setCancelled(true);

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return;
        }

        if (slot == 45) {
            new TagsGui(plugin, player, gui.page() - 1).open();
            return;
        }
        if (slot == 53) {
            new TagsGui(plugin, player, gui.page() + 1).open();
            return;
        }
        if (slot == 49) {
            handleUnequip(player);
            return;
        }
        if (slot >= 45) {
            return; // filler / nav khong dung
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR || !clicked.hasItemMeta()) {
            return;
        }
        String tagId = clicked.getItemMeta().getPersistentDataContainer()
                .get(plugin.guiTagKey(), PersistentDataType.STRING);
        if (tagId == null) {
            return;
        }
        TagDefinition def = plugin.tagRegistry().get(tagId);
        if (def == null) {
            return;
        }

        String equippedId = plugin.storage().equippedTag(player.getUniqueId());
        boolean equipped = def.id().equals(equippedId);

        if (equipped) {
            // click tag dang deo -> go
            handleUnequip(player);
            return;
        }

        if (plugin.tagManager().canUse(player, def)) {
            // da so huu / default / co permission -> trang bi
            equip(player, def);
            return;
        }

        // chua so huu -> mua. Shift-click chon thanh toan score neu co.
        String method = null;
        if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
            if (def.hasScorePrice()) {
                method = "score";
            } else if (def.hasMoneyPrice()) {
                method = "money";
            }
        }
        buy(player, def, method);
    }

    private void equip(Player player, TagDefinition def) {
        TagManager.Result result = plugin.tagManager().equip(player, def.id());
        switch (result) {
            case EQUIPPED -> Msg.send(player, plugin, "tag-equipped", Map.of("id", def.id()));
            case ALREADY_EQUIPPED -> Msg.send(player, plugin, "tag-already-owned");
            default -> { }
        }
        // mo lai GUI de cap nhat trang thai
        new TagsGui(plugin, player, 0).open();
    }

    private void handleUnequip(Player player) {
        TagManager.Result result = plugin.tagManager().unequip(player);
        if (result == TagManager.Result.UNEQUIPPED) {
            Msg.send(player, plugin, "tag-unequipped");
        } else {
            Msg.send(player, plugin, "tag-no-tag");
        }
        new TagsGui(plugin, player, 0).open();
    }

    private void buy(Player player, TagDefinition def, String method) {
        PurchaseService.Result result = plugin.purchase().buy(player, def.id(), method);
        switch (result) {
            case SUCCESS_MONEY -> {
                Msg.send(player, plugin, "purchase-success", Map.of("id", def.id()));
                // neeu da mua thi trang bi luon cho tien
                plugin.tagManager().equip(player, def.id());
            }
            case SUCCESS_SCORE -> {
                // Xac nhan + message + equip da xu ly trong task 1 tick cua
                // PurchaseService (cho balance giam that su). Khong lam lai o day.
            }
            case NOT_ENOUGH_MONEY -> Msg.send(player, plugin, "cannot-afford-money",
                    Map.of("price", plugin.vault().format(def.priceMoney())));
            case NOT_ENOUGH_SCORE -> Msg.send(player, plugin, "cannot-afford-score",
                    Map.of("price", formatScore(def.priceScore()) + " " + plugin.score().displayName()));
            case ALREADY_OWNED -> { }
            case NOT_FOUND -> Msg.send(player, plugin, "tag-not-found", Map.of("id", def.id()));
            case NO_PAYMENT_METHOD, PAYMENT_FAILED -> Msg.send(player, plugin, "tag-not-owned", Map.of("id", def.id()));
        }
        new TagsGui(plugin, player, 0).open();
    }

    private String formatScore(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
