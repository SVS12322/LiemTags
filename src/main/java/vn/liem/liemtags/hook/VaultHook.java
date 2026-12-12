package vn.liem.liemtags.hook;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import vn.liem.liemtags.LiemTagsPlugin;

/** Cau noi Vault Economy. Softdepend — thieu Vault thi khong ban tag bang tien. */
public final class VaultHook {

    private final LiemTagsPlugin plugin;
    private Economy economy;

    public VaultHook(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean init() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        try {
            RegisteredServiceProvider<Economy> rsp =
                    Bukkit.getServicesManager().getRegistration(Economy.class);
            if (rsp == null) {
                plugin.getLogger().warning("Vault co nhung khong co Economy provider.");
                return false;
            }
            economy = rsp.getProvider();
            return economy != null;
        } catch (Throwable t) {
            plugin.getLogger().warning("Khoi tao Vault loi: " + t.getMessage());
            return false;
        }
    }

    public boolean available() {
        return economy != null;
    }

    public double balance(OfflinePlayer player) {
        return economy == null ? 0 : economy.getBalance(player);
    }

    public boolean has(OfflinePlayer player, double amount) {
        return economy != null && economy.has(player, amount);
    }

    /** Tra true neu tru tien thanh cong. */
    public boolean withdraw(OfflinePlayer player, double amount) {
        if (economy == null) {
            return false;
        }
        try {
            return economy.withdrawPlayer(player, amount).transactionSuccess();
        } catch (Throwable t) {
            plugin.getLogger().warning("Vault withdraw loi: " + t.getMessage());
            return false;
        }
    }

    public void deposit(OfflinePlayer player, double amount) {
        if (economy == null) {
            return;
        }
        try {
            economy.depositPlayer(player, amount);
        } catch (Throwable t) {
            plugin.getLogger().warning("Vault deposit loi: " + t.getMessage());
        }
    }

    public String format(double amount) {
        return economy == null ? String.valueOf(amount) : economy.format(amount);
    }
}
