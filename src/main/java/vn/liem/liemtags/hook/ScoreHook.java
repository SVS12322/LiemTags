package vn.liem.liemtags.hook;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;

/**
 * Cau noi tien te score custom — khong hard-depend plugin cu the.
 *
 * <p>Doc so du bang PlaceholderAPI numeric. Tru diem bang lenh cau hinh
 * (vd. {@code points take %player% 500}), ho tro nhieu plugin score/point:
 * PlayerPoints, CustomScore, TokenEnchant... mien la co lenh tru.</p>
 *
 * <p>Day la cach linh hoat nhat cho "mua bang score custom" ma khong phai
 * viet adapter rieng cho tung plugin.</p>
 */
public final class ScoreHook {

    private final LiemTagsPlugin plugin;
    private boolean papiAvailable;
    private String balancePlaceholder = "%playerpoints_points%";
    private String deductCommand = "";
    private boolean deductAsConsole = true;

    public ScoreHook(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    public void init() {
        papiAvailable = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
        reloadConfig();
    }

    /** Doc lai cac gia tri tu config (goi ca khi /tagsadmin reload). */
    public void reloadConfig() {
        balancePlaceholder = plugin.getConfig().getString(
                "score.balance-placeholder", "%playerpoints_points%");
        deductCommand = plugin.getConfig().getString("score.deduct-command", "");
        String mode = plugin.getConfig().getString("score.deduct-mode", "COMMAND");
        deductAsConsole = !"PLAYER".equalsIgnoreCase(mode);
    }

    public boolean available() {
        return papiAvailable && !deductCommand.isBlank();
    }

    /** So du hien tai tu PAPI. Tra -1 neu khong doc duoc. */
    public double balance(Player player) {
        if (!papiAvailable) {
            return -1;
        }
        try {
            String raw = PlaceholderAPI.setPlaceholders(player, balancePlaceholder);
            if (raw == null || raw.isBlank()) {
                return -1;
            }
            // Bo dau phan cach nghin neu co: 1,234 -> 1234
            raw = raw.replace(",", "").replace("_", "").trim();
            return Double.parseDouble(raw);
        } catch (Throwable t) {
            return -1;
        }
    }

    public boolean has(Player player, double amount) {
        double bal = balance(player);
        return bal >= amount;
    }

    /**
     * Tru diem qua lenh cau hinh. Tra true neu da dispatch (khong the biet
     * ngay lenh co thanh cong hay khong — cac plugin score khong co API chung).
     * Caller nen re-check balance sau 1 tick neu can.
     */
    public boolean deduct(Player player, double amount) {
        if (!available()) {
            return false;
        }
        String cmd = deductCommand
                .replace("%player%", player.getName())
                .replace("%amount%", formatAmount(amount));
        try {
            if (deductAsConsole) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            } else {
                player.performCommand(cmd.startsWith("/") ? cmd.substring(1) : cmd);
            }
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("Tru score loi: " + t.getMessage());
            return false;
        }
    }

    private String formatAmount(double amount) {
        if (amount == Math.floor(amount)) {
            return String.valueOf((long) amount);
        }
        return String.valueOf(amount);
    }

    public String displayName() {
        return plugin.getConfig().getString("score.display-name", "Score");
    }
}
