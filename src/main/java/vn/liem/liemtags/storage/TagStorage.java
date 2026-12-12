package vn.liem.liemtags.storage;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Luu quyen so huu tag + tag dang trang bi theo UUID.
 *
 * <p>Tach interface de sau nay doi sang MySQL khong dung toi phan logic.
 * Moi thao tac ghi tra ve CompletableFuture chay tren thread rieng — khong
 * bao gio block main thread khi nguoi choi mua/trang bi tag.</p>
 */
public interface TagStorage {

    void init();

    /** Tap tag id nguoi choi da so huu. Da nap san vao cache. */
    Set<String> ownedTags(UUID uuid);

    boolean ownsTag(UUID uuid, String tagId);

    /** Tra ve tag dang trang bi, hoac null neu khong deo. */
    String equippedTag(UUID uuid);

    /** Them quyen so huu. Tra true neu moi them (chua co truoc do). */
    CompletableFuture<Boolean> grantTag(UUID uuid, String tagId);

    /** Thu hoi quyen so huu (va go trang bi neu dang deo no). */
    CompletableFuture<Void> revokeTag(UUID uuid, String tagId);

    /** Dat tag dang trang bi; null = go tag. */
    CompletableFuture<Void> setEquipped(UUID uuid, String tagId);

    /** Nap du lieu 1 nguoi choi vao cache (goi khi join). */
    void loadPlayer(UUID uuid);

    /** Xoa cache cua nguoi choi (goi khi quit). */
    void unloadPlayer(UUID uuid);

    void close();
}
