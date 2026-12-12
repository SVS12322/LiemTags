package vn.liem.liemtags.listener;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.model.TagDefinition;
import vn.liem.liemtags.util.Text;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chen tag dang trang bi vao dau dong chat qua {@code AsyncChatEvent}.
 *
 * <h2>An toan luong</h2>
 *
 * <p>{@code AsyncChatEvent} chay tren thread phu (co the dong thoi nhieu
 * thread cho nhieu nguoi chat cung luc). Vi vay:</p>
 * <ul>
 *   <li>Cache dung {@link ConcurrentHashMap}, KHONG dung HashMap/WeakHashMap.</li>
 *   <li>Moi entry co thoi diem tao; qua {@value #CACHE_TTL_MS} ms thi render lai
 *       de phan anh PAPI placeholder thay doi.</li>
 *   <li>PlaceholderAPI.setPlaceholders() duoc goi truc tiep — chapp nhan cho
 *       placeholder khong phu thuoc tick; neu tag chua PAPI dong thi nen bo
 *       de tranh chi phi.</li>
 * </ul>
 */
public final class ChatListener implements Listener {

    private static final long CACHE_TTL_MS = 5000L;

    private final LiemTagsPlugin plugin;
    private final Map<UUID, Entry> cache = new ConcurrentHashMap<>();

    private record Entry(String equippedId, String rendered, long createdAt) {
        boolean fresh(String id) {
            return id.equals(equippedId) && (System.currentTimeMillis() - createdAt) < CACHE_TTL_MS;
        }
    }

    public ChatListener(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!plugin.getConfig().getBoolean("chat.enabled", true)) {
            return;
        }
        Player player = event.getPlayer();
        String equippedId = plugin.storage().equippedTag(player.getUniqueId());
        if (equippedId == null) {
            return; // khong deo tag -> giu format mac dinh
        }

        String rendered = renderedTag(player, equippedId);
        if (rendered == null) {
            return;
        }

        String format = plugin.getConfig().getString("chat.format", "{tag} {player}: {message}");
        String message = PlainTextComponentSerializer.plainText().serialize(event.message());
        String line = format
                .replace("{tag}", rendered)
                .replace("{player}", player.getName())
                .replace("{message}", message);
        var component = Text.parse(line);

        event.renderer((source, sourceDisplayName, msg, viewer) -> component);
    }

    private String renderedTag(Player player, String equippedId) {
        Entry e = cache.get(player.getUniqueId());
        if (e != null && e.fresh(equippedId)) {
            return e.rendered();
        }
        TagDefinition def = plugin.tagRegistry().get(equippedId);
        if (def == null) {
            return null;
        }
        String raw = def.display();
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null && raw.indexOf('%') >= 0) {
            try {
                raw = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, raw);
            } catch (Throwable ignored) {
            }
        }
        String rendered = Text.legacy(raw);
        cache.put(player.getUniqueId(), new Entry(equippedId, rendered, System.currentTimeMillis()));
        return rendered;
    }

    /** Don cache khi player quit. */
    public void forget(UUID uuid) {
        cache.remove(uuid);
    }
}
