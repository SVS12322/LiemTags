package vn.liem.liemtags.tag;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.model.TagDefinition;
import vn.liem.liemtags.util.Msg;

import java.util.Locale;

/**
 * Xu ly mua tag bang tien Vault hoac score custom.
 *
 * <p>Kiem tra theo thu tu: tag ton tai -> chua so huu -> du kha nang tra ->
 * tru -> cap quyen so huu. Chi cap quyen SAU khi tru thanh cong, tranh
 * truong hop tru that bai ma van so huu.</p>
 */
public final class PurchaseService {

    private final LiemTagsPlugin plugin;

    public PurchaseService(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    public enum Result {
        SUCCESS_MONEY,
        SUCCESS_SCORE,
        NOT_FOUND,
        ALREADY_OWNED,
        NO_PAYMENT_METHOD,
        NOT_ENOUGH_MONEY,
        NOT_ENOUGH_SCORE,
        PAYMENT_FAILED
    }

    /**
     * Mua tag. {@code method} = "money" | "score" | null (tu dong chon cach
     * re nhat / cach duy nhat co).
     */
    public Result buy(Player player, String tagId, String method) {
        TagDefinition def = plugin.tagRegistry().get(tagId);
        if (def == null) {
            return Result.NOT_FOUND;
        }
        if (plugin.storage().ownsTag(player.getUniqueId(), def.id())) {
            return Result.ALREADY_OWNED;
        }

        // Tag chi permission / mien phi: khong ban
        if (def.requiresPermission()) {
            return Result.NO_PAYMENT_METHOD;
        }

        boolean canMoney = def.hasMoneyPrice() && plugin.vault().available();
        boolean canScore = def.hasScorePrice() && plugin.score().available();

        if (def.isFree()) {
            // mien phi: cap truc tiep
            plugin.storage().grantTag(player.getUniqueId(), def.id());
            return Result.SUCCESS_MONEY;
        }
        if (!canMoney && !canScore) {
            return Result.NO_PAYMENT_METHOD;
        }

        String chosen = resolveMethod(method, canMoney, canScore);
        if (chosen == null) {
            return Result.NO_PAYMENT_METHOD;
        }

        if ("money".equals(chosen)) {
            return payMoney(player, def);
        }
        return payScore(player, def);
    }

    /** Chon cach thanh toan: uu tien tham so, neu khong thi cach re nhat. */
    private String resolveMethod(String requested, boolean canMoney, boolean canScore) {
        if (requested != null) {
            String m = requested.toLowerCase(Locale.ROOT);
            if (m.equals("money") && canMoney) {
                return "money";
            }
            if (m.equals("score") && canScore) {
                return "score";
            }
            // yeu cau khong hop le -> thu cach con lai
        }
        if (canMoney && canScore) {
            return "money"; // mac dinh uu tien tien neu co ca hai
        }
        return canMoney ? "money" : (canScore ? "score" : null);
    }

    private Result payMoney(Player player, TagDefinition def) {
        if (!plugin.vault().has(player, def.priceMoney())) {
            return Result.NOT_ENOUGH_MONEY;
        }
        if (!plugin.vault().withdraw(player, def.priceMoney())) {
            return Result.PAYMENT_FAILED;
        }
        plugin.storage().grantTag(player.getUniqueId(), def.id());
        return Result.SUCCESS_MONEY;
    }

    private Result payScore(Player player, TagDefinition def) {
        double bal = plugin.score().balance(player);
        if (bal < 0) {
            return Result.PAYMENT_FAILED;
        }
        if (bal < def.priceScore()) {
            return Result.NOT_ENOUGH_SCORE;
        }
        if (!plugin.score().deduct(player, def.priceScore())) {
            return Result.PAYMENT_FAILED;
        }
        // Lenh tru co the that bai am tham (sai syntax, plugin chua nap).
        // Xac nhan lai so du o tick sau: chi cap quyen khi balance thuc su giam.
        final double before = bal;
        final double price = def.priceScore();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                // offline giua chung: van cap de tranh mat tien da tru
                plugin.storage().grantTag(player.getUniqueId(), def.id());
                return;
            }
            double after = plugin.score().balance(player);
            boolean deducted = after >= 0 && after <= before - price + 0.0001;
            if (deducted) {
                plugin.storage().grantTag(player.getUniqueId(), def.id());
                plugin.tagManager().equip(player, def.id());
                Msg.send(player, plugin, "purchase-success-score", java.util.Map.of(
                        "id", def.id(),
                        "amount", formatAmount(price),
                        "currency", plugin.score().displayName()));
            } else {
                Msg.send(player, plugin, "tag-not-owned", java.util.Map.of("id", def.id()));
                plugin.getLogger().warning("Tru score that bai cho " + player.getName()
                        + " (tag " + def.id() + "): kiem tra score.deduct-command trong config.");
            }
        }, 1L);
        return Result.SUCCESS_SCORE;
    }

    private String formatAmount(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
