# LiemTags

Thẻ danh hiệu cho Paper 1.20.4 – 1.21.x: GUI, mua đa tiền tệ (Vault + score custom), bonus EcoSkills, PlaceholderAPI.

## Y?u c?u

- Paper/Purpur 1.20.4 - 1.21.x
- Java 21
- Vault + plugin kinh te
- EcoSkills (tuy chon)
- PlaceholderAPI (tuy chon)

## C?i ??t

1. T?i `LiemTags-1.0.0.jar` t? m?c **Releases** (ho?c build ? d??i).
2. B? v?o th? m?c `plugins/`.
3. Kh?i ??ng l?i server.
4. Ch?nh `plugins/LiemTags/config.yml` n?u c?n r?i `/reload confirm`.

## Tính năng

**Tag & GUI**
- Mỗi tag: `display` (Legacy `&a`, `&#RRGGBB`, MiniMessage, PAPI), `description`, `icon`, `price`, `bonuses`, `permission`, `default`.
- GUI phân trang 45 slot/trang, hiển thị rõ **đang trang bị / đã sở hữu / chưa mở khóa** + giá.
- Click icon: trang bị / gỡ / mua. Shift-click: chọn thanh toán score (nếu tag bán cả hai).
- Slot 49 = gỡ tag nhanh, 45/53 = chuyển trang.

**Mua đa tiền tệ**
- **Vault** (`price.money`) — trừ trực tiếp qua API Vault.
- **Score custom** (`price.score`) — đọc số dư qua PAPI placeholder, trừ bằng lệnh cấu hình (`score.deduct-command`), tương thích PlayerPoints/CustomScore/TokenEnchant...
- Cả hai → người chơi chọn. Miễn phí (`default: true`) hoặc mở bằng `permission`.
- Xác nhận sau 1 tick: chỉ cấp quyền khi balance **thực sự giảm** — chống mua khống khi lệnh trừ sai syntax.
- Sở hữu lưu vĩnh viễn; trang bị/gỡ về sau không trừ lại.

**EcoSkills — bonus modifier độc lập**
- Mỗi tag có `bonuses: [stat, amount, operation]`.
- Áp dưới dạng `StatModifier` riêng với UUID tất định `liemtags:{uuid}:{stat}`.
- Namespace `liemtags:` tách hẳn `liemlevel:` — cùng một stat vẫn cộng độc lập, gỡ cái này không ảnh hưởng cái kia.
- **Tối đa 1 tag**: trang bị tag mới → gỡ modifier cũ trước, rồi áp mới.
- Join → `sync()` áp lại (EcoSkills xoá modifier lúc quit).
- Quit → gỡ modifier sạch sẽ, tránh "modifier mồ côi".
- Theo dõi stat đã áp per-player: xoá tag khỏi `tags.yml` vẫn gỡ được modifier cũ.

## Lệnh

| Lệnh | Mô tả |
|---|---|
| `/tags` | Mở GUI |
| `/tags equip <id>` | Trang bị tag đã sở hữu |
| `/tags unequip` | Gỡ tag |
| `/tags buy <id> [money\|score]` | Mua tag |
| `/tagsadmin give <player> <id>` | Cấp tag |
| `/tagsadmin take <player> <id>` | Thu hồi (tự gỡ modifier nếu đang đeo) |
| `/tagsadmin set <player> <id\|none>` | Ép trang bị/gỡ |
| `/tagsadmin reload` | Nạp lại config + tags.yml + sync mọi player |
| `/tagsadmin list` | Liệt kê tag |

Quyền: `liemtags.use` (mặc định true), `liemtags.admin`.

## Placeholder

| Placeholder | Giá trị |
|---|---|
| `%liemtags_tag%` | Tag đang trang bị (có màu) |
| `%liemtags_tag_plain%` | Tag đang trang bị (bỏ màu) |
| `%liemtags_tag_id%` | ID tag đang trang bị, hoặc `-` |
| `%liemtags_equipped%` | `1`/`0` |
| `%liemtags_has_<id>%` | `1`/`0` sở hữu tag đó |
| `%liemtags_owns_<id>%` | alias của `has_` |
| `%liemtags_count%` | số tag đã sở hữu |

## Cấu hình

`config.yml` — `chat.format`, `score.*`, `money.*`, `gui.*`, `messages.*`.

`tags.yml` — định nghĩa tag, ví dụ:

```yaml
warrior:
  display: '&#FF8A3D&l[WARRIOR]'
  icon: DIAMOND_SWORD
  price:
    money: 250000
    score: 2500
  bonuses:
    - stat: strength
      amount: 2
      operation: ADD
    - stat: health
      amount: 5
      operation: ADD
```

## Lưu trữ

SQLite `tags.db`, WAL + busy_timeout, 1 connection + 1 executor thread. Cache RAM cập nhật **ngay trên main thread** (GUI/equip thấy tức thì), chỉ ghi đĩa async. Bảng:

```sql
tag_owned(uuid TEXT, tag_id TEXT, PRIMARY KEY(uuid, tag_id))
tag_equipped(uuid TEXT PRIMARY KEY, tag_id TEXT)
```

Đổi sang MySQL chỉ cần thêm implementation `TagStorage` khác.

## Build

```bat
build-jar.bat
```
Jar → `build/LiemTags-1.0.0.jar`. Hoặc `mvn package`.

## Ghi chú kỹ thuật

- **Async chat an toàn luồng**: `AsyncChatEvent` chạy đa luồng → cache dùng `ConcurrentHashMap` với TTL 5s, không dùng `WeakHashMap`.
- **Hook tách rời**: `LiemTagsPlugin` không import `com.willfp`/`net.milkbowl` (verify bằng byte-scan) → server thiếu EcoSkills/Vault vẫn enable sạch, hook tự tắt.
- **Modifier tất định**: `UUID.nameUUIDFromBytes("liemtags:" + uuid + ":" + stat)` — add lặp không cộng dồn, remove chính xác.
- **Đồng bộ khi reload**: `/tagsadmin reload` gọi `sync()` mọi player online để bonus khớp `tags.yml` mới.
