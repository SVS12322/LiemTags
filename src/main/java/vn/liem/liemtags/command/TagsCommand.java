package vn.liem.liemtags.command;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.gui.TagsGui;
import vn.liem.liemtags.model.TagDefinition;
import vn.liem.liemtags.tag.PurchaseService;
import vn.liem.liemtags.tag.TagManager;
import vn.liem.liemtags.util.Msg;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /tags — lenh nguoi choi. */
public final class TagsCommand implements CommandExecutor, TabCompleter {

    private final LiemTagsPlugin plugin;

    public TagsCommand(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Chi nguoi choi moi dung duoc.");
            return true;
        }
        if (!player.hasPermission("liemtags.use")) {
            Msg.send(player, plugin, "no-permission");
            return true;
        }
        if (args.length == 0) {
            new TagsGui(plugin, player, 0).open();
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "equip" -> equip(player, args);
            case "unequip" -> unequip(player);
            case "buy" -> buy(player, args);
            case "help" -> help(player);
            default -> new TagsGui(plugin, player, 0).open();
        }
        return true;
    }

    private void equip(Player player, String[] args) {
        if (args.length < 2) {
            Msg.send(player, plugin, "invalid-usage");
            return;
        }
        TagManager.Result result = plugin.tagManager().equip(player, args[1]);
        switch (result) {
            case EQUIPPED -> Msg.send(player, plugin, "tag-equipped", Map.of("id", args[1]));
            case NOT_FOUND -> Msg.send(player, plugin, "tag-not-found", Map.of("id", args[1]));
            case NOT_OWNED -> Msg.send(player, plugin, "tag-not-owned", Map.of("id", args[1]));
            case ALREADY_EQUIPPED -> Msg.send(player, plugin, "tag-already-owned");
            default -> { }
        }
    }

    private void unequip(Player player) {
        TagManager.Result result = plugin.tagManager().unequip(player);
        if (result == TagManager.Result.UNEQUIPPED) {
            Msg.send(player, plugin, "tag-unequipped");
        } else {
            Msg.send(player, plugin, "tag-no-tag");
        }
    }

    private void buy(Player player, String[] args) {
        if (args.length < 2) {
            Msg.send(player, plugin, "invalid-usage");
            return;
        }
        String method = args.length >= 3 ? args[2] : null;
        TagDefinition def = plugin.tagRegistry().get(args[1]);
        if (def == null) {
            Msg.send(player, plugin, "tag-not-found", Map.of("id", args[1]));
            return;
        }
        PurchaseService.Result result = plugin.purchase().buy(player, def.id(), method);
        switch (result) {
            case SUCCESS_MONEY -> Msg.send(player, plugin, "purchase-success", Map.of("id", def.id()));
            case SUCCESS_SCORE -> {
                // message + equip do PurchaseService lo (sau khi xac nhan balance)
            }
            case ALREADY_OWNED -> Msg.send(player, plugin, "tag-already-owned");
            case NOT_ENOUGH_MONEY -> Msg.send(player, plugin, "cannot-afford-money",
                    Map.of("price", plugin.vault().format(def.priceMoney())));
            case NOT_ENOUGH_SCORE -> Msg.send(player, plugin, "cannot-afford-score",
                    Map.of("price", formatScore(def.priceScore())));
            default -> Msg.send(player, plugin, "tag-not-owned", Map.of("id", def.id()));
        }
    }

    private void help(Player player) {
        player.sendMessage(vn.liem.liemtags.util.Text.legacy("&#47F8FF&l=== LiemTags ==="));
        player.sendMessage(vn.liem.liemtags.util.Text.legacy(" &e/tags &7- mở GUI"));
        player.sendMessage(vn.liem.liemtags.util.Text.legacy(" &e/tags equip <id> &7- trang bị tag"));
        player.sendMessage(vn.liem.liemtags.util.Text.legacy(" &e/tags unequip &7- gỡ tag"));
        player.sendMessage(vn.liem.liemtags.util.Text.legacy(" &e/tags buy <id> [money|score] &7- mua tag"));
    }

    private String formatScore(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("equip", "unequip", "buy", "help")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("equip") || args[0].equalsIgnoreCase("buy")) {
                for (String id : plugin.tagRegistry().all().keySet()) {
                    if (id.startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        out.add(id);
                    }
                }
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("buy")) {
            for (String s : List.of("money", "score")) {
                if (s.startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        }
        return out;
    }
}
