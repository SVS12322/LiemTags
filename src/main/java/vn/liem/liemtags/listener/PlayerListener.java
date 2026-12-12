package vn.liem.liemtags.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.model.TagDefinition;

/**
 * Nap du lieu tag khi join, dong bo modifier.
 *
 * <p>Thu tu quan trong: {@code loadPlayer} phai xong TRUOC khi {@code sync},
 * neu khong {@code sync} se thay tag sai. Ca hai deu nhe (doc cache + 1 query)
 * nhung ta van chay {@code sync} o tick ke tiep de EcoSkills da khoi phuc
 * holder xong.</p>
 */
public final class PlayerListener implements Listener {

    private final LiemTagsPlugin plugin;

    public PlayerListener(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        var player = event.getPlayer();
        plugin.storage().loadPlayer(player.getUniqueId());

        // tick sau: EcoSkills chua chac da khoi phuc holder cua player moi
        plugin.getServer().getScheduler().runTaskLater(plugin,
                () -> {
                    if (player.isOnline()) {
                        plugin.tagManager().sync(player);
                    }
                }, 5L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        // Go modifier truoc khi cache bi xoa, de tranh modifier "mo coi"
        plugin.tagManager().clearModifiers(event.getPlayer());
        plugin.tagManager().forget(event.getPlayer().getUniqueId());
        plugin.chatListener().forget(event.getPlayer().getUniqueId());
        plugin.storage().unloadPlayer(event.getPlayer().getUniqueId());
    }
}
