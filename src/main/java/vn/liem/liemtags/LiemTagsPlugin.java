package vn.liem.liemtags;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import vn.liem.liemtags.command.TagsAdminCommand;
import vn.liem.liemtags.command.TagsCommand;
import vn.liem.liemtags.config.TagRegistry;
import vn.liem.liemtags.gui.GuiListener;
import vn.liem.liemtags.hook.EcoSkillsHook;
import vn.liem.liemtags.hook.PlaceholderHook;
import vn.liem.liemtags.hook.ScoreHook;
import vn.liem.liemtags.hook.VaultHook;
import vn.liem.liemtags.listener.ChatListener;
import vn.liem.liemtags.listener.PlayerListener;
import vn.liem.liemtags.storage.SqliteTagStorage;
import vn.liem.liemtags.storage.TagStorage;
import vn.liem.liemtags.tag.PurchaseService;
import vn.liem.liemtags.tag.TagManager;

/**
 * LiemTags — the danh hieu.
 *
 * <p>Khoi tao: config -> tags.yml -> storage -> hook (Vault/Score/EcoSkills) ->
 * manager -> listener/command. Hook deu nil-safe: thieu plugin nao thi tinh
 * nang tuong ung tu tat, khong crash.</p>
 */
public final class LiemTagsPlugin extends JavaPlugin {

    private TagRegistry tagRegistry;
    private TagStorage storage;
    private VaultHook vault;
    private ScoreHook score;
    private EcoSkillsHook ecoSkills;
    private TagManager tagManager;
    private PurchaseService purchase;
    private ChatListener chatListener;
    private NamespacedKey guiTagKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new java.io.File(getDataFolder(), "tags.yml").isFile()) {
            saveResource("tags.yml", false);
        }

        this.guiTagKey = new NamespacedKey(this, "tag_id");

        this.tagRegistry = new TagRegistry(this);
        this.tagRegistry.load();

        this.vault = new VaultHook(this);
        boolean vaultOk = vault.init();

        this.score = new ScoreHook(this);
        this.score.init();

        this.ecoSkills = new EcoSkillsHook(this);
        boolean ecoOk = ecoSkills.init();

        this.storage = new SqliteTagStorage(this, "tags.db");
        this.storage.init();

        this.tagManager = new TagManager(this);
        this.purchase = new PurchaseService(this);

        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        this.chatListener = new ChatListener(this);
        getServer().getPluginManager().registerEvents(chatListener, this);

        setupCommand("tags", new TagsCommand(this));
        setupCommand("tagsadmin", new TagsAdminCommand(this));

        registerPlaceholder();

        getLogger().info("LiemTags da bat. Tag: " + tagRegistry.size()
                + " | Vault: " + (vaultOk ? "co" : "khong")
                + " | EcoSkills: " + (ecoOk ? "co" : "khong")
                + " | Score: " + (score.available() ? "co" : "khong"));
    }

    @Override
    public void onDisable() {
        // Go modifier cua tat ca player dang online truoc khi tat
        if (tagManager != null && ecoSkills != null && ecoSkills.available()) {
            for (var player : Bukkit.getOnlinePlayers()) {
                tagManager.clearModifiers(player);
            }
        }
        if (storage != null) {
            storage.close();
        }
        HandlerList.unregisterAll(this);
    }

    private <T extends org.bukkit.command.CommandExecutor & org.bukkit.command.TabCompleter>
    void setupCommand(String name, T executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) {
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }
    }

    private void registerPlaceholder() {
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        try {
            new PlaceholderHook(this).register();
            getLogger().info("Da dang ky placeholder %liemtags_*%.");
        } catch (Throwable t) {
            getLogger().warning("Khong dang ky duoc PlaceholderAPI: " + t.getMessage());
        }
    }

    /**
     * Reload config + tags.yml + hook, roi dong bo lai modifier cho moi player
     * dang online (tags.yml co the doi bonus).
     */
    public void reloadAll() {
        reloadConfig();
        tagRegistry.load();
        score.reloadConfig();
        for (var player : Bukkit.getOnlinePlayers()) {
            tagManager.sync(player);
        }
        getLogger().info("Reload xong. Tag: " + tagRegistry.size());
    }

    public TagRegistry tagRegistry() {
        return tagRegistry;
    }

    public TagStorage storage() {
        return storage;
    }

    public VaultHook vault() {
        return vault;
    }

    public ScoreHook score() {
        return score;
    }

    public EcoSkillsHook ecoSkills() {
        return ecoSkills;
    }

    public TagManager tagManager() {
        return tagManager;
    }

    public PurchaseService purchase() {
        return purchase;
    }

    public NamespacedKey guiTagKey() {
        return guiTagKey;
    }

    public ChatListener chatListener() {
        return chatListener;
    }
}
