package vn.liem.liemtags.storage;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Luu bang SQLite, WAL + busy_timeout.
 *
 * <h2>Mo hinh luong</h2>
 *
 * <p>Cache RAM cap nhat NGAY tren thread goi (thuong la main thread) de GUI/
 * equip thay thay doi tuc thi. Chi phan ghi dia day qua executor rieng —
 * khong block tick.</p>
 *
 * <p>SQLite chi cho 1 writer, nen toan bo thao tac DB di qua 1 connection duy
 * nhat tren 1 thread duy nhat (executor single-thread). Neu chuyen sang MySQL
 * sau nay chi can doi phan ket noi.</p>
 */
public final class SqliteTagStorage implements TagStorage {

    private final JavaPlugin plugin;
    private final File file;

    private final ConcurrentHashMap<UUID, Set<String>> ownedCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, String> equippedCache = new ConcurrentHashMap<>();

    private Connection connection;
    private ExecutorService executor;

    public SqliteTagStorage(JavaPlugin plugin, String fileName) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), fileName);
    }

    @Override
    public void init() {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            executor = Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "LiemTags-SQLite");
                t.setDaemon(true);
                return t;
            });
            connection = DriverManager.getConnection("jdbc:sqlite:" + file.getAbsolutePath());
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("PRAGMA journal_mode=WAL");
                st.executeUpdate("PRAGMA busy_timeout=5000");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS tag_owned ("
                        + "uuid TEXT NOT NULL,"
                        + "tag_id TEXT NOT NULL,"
                        + "PRIMARY KEY (uuid, tag_id))");
                st.executeUpdate("CREATE TABLE IF NOT EXISTS tag_equipped ("
                        + "uuid TEXT PRIMARY KEY,"
                        + "tag_id TEXT NOT NULL)");
            }
        } catch (SQLException e) {
            plugin.getLogger().severe("Khong mo duoc SQLite: " + e.getMessage());
        }
    }

    @Override
    public void loadPlayer(UUID uuid) {
        if (connection == null) {
            return;
        }
        Set<String> owned = ConcurrentHashMap.newKeySet();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT tag_id FROM tag_owned WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    owned.add(rs.getString("tag_id"));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("loadPlayer owned loi: " + e.getMessage());
        }
        ownedCache.put(uuid, owned);

        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT tag_id FROM tag_equipped WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    equippedCache.put(uuid, rs.getString("tag_id"));
                } else {
                    equippedCache.remove(uuid);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().warning("loadPlayer equipped loi: " + e.getMessage());
        }
    }

    @Override
    public Set<String> ownedTags(UUID uuid) {
        return ownedCache.getOrDefault(uuid, Set.of());
    }

    @Override
    public boolean ownsTag(UUID uuid, String tagId) {
        return ownedCache.getOrDefault(uuid, Set.of()).contains(tagId);
    }

    @Override
    public String equippedTag(UUID uuid) {
        return equippedCache.get(uuid);
    }

    @Override
    public CompletableFuture<Boolean> grantTag(UUID uuid, String tagId) {
        Set<String> owned = ownedCache.computeIfAbsent(uuid, k -> ConcurrentHashMap.newKeySet());
        boolean added = owned.add(tagId);
        if (!added) {
            return CompletableFuture.completedFuture(false);
        }
        return runAsync(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT OR IGNORE INTO tag_owned (uuid, tag_id) VALUES (?, ?)")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, tagId);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("grantTag loi: " + e.getMessage());
            }
        }).thenApply(v -> true);
    }

    @Override
    public CompletableFuture<Void> revokeTag(UUID uuid, String tagId) {
        Set<String> owned = ownedCache.get(uuid);
        if (owned != null) {
            owned.remove(tagId);
        }
        // neu dang trang bi tag bi thu hoi -> go luon
        if (tagId.equals(equippedCache.get(uuid))) {
            equippedCache.remove(uuid);
            runAsync(() -> {
                deleteEquipped(uuid);
                deleteOwned(uuid, tagId);
            });
            return CompletableFuture.completedFuture(null);
        }
        return runAsync(() -> deleteOwned(uuid, tagId));
    }

    @Override
    public CompletableFuture<Void> setEquipped(UUID uuid, String tagId) {
        if (tagId == null) {
            equippedCache.remove(uuid);
        } else {
            equippedCache.put(uuid, tagId);
        }
        return runAsync(() -> {
            if (tagId == null) {
                deleteEquipped(uuid);
                return;
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO tag_equipped (uuid, tag_id) VALUES (?, ?) "
                            + "ON CONFLICT(uuid) DO UPDATE SET tag_id=excluded.tag_id")) {
                ps.setString(1, uuid.toString());
                ps.setString(2, tagId);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().warning("setEquipped loi: " + e.getMessage());
            }
        });
    }

    private void deleteOwned(UUID uuid, String tagId) {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM tag_owned WHERE uuid = ? AND tag_id = ?")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, tagId);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("deleteOwned loi: " + e.getMessage());
        }
    }

    private void deleteEquipped(UUID uuid) {
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM tag_equipped WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().warning("deleteEquipped loi: " + e.getMessage());
        }
    }

    private CompletableFuture<Void> runAsync(Runnable task) {
        if (executor == null || executor.isShutdown()) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(() -> {
            try {
                task.run();
            } catch (Throwable t) {
                plugin.getLogger().warning("SQLite task loi: " + t.getMessage());
            }
        }, executor);
    }

    @Override
    public void unloadPlayer(UUID uuid) {
        ownedCache.remove(uuid);
        equippedCache.remove(uuid);
    }

    @Override
    public void close() {
        if (executor != null) {
            executor.shutdown();
            try {
                executor.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignored) {
            }
            connection = null;
        }
        ownedCache.clear();
        equippedCache.clear();
    }
}
