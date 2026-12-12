package vn.liem.liemtags.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import vn.liem.liemtags.LiemTagsPlugin;
import vn.liem.liemtags.tag.TagManager;
import vn.liem.liemtags.util.Msg;
import vn.liem.liemtags.util.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /tagsadmin — quan tri. */
public final class TagsAdminCommand implements CommandExecutor, TabCompleter {

    private final LiemTagsPlugin plugin;

    public TagsAdminCommand(LiemTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("liemtags.admin")) {
            Msg.send(sender, plugin, "no-permission");
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> give(sender, args);
            case "take" -> take(sender, args);
            case "set" -> set(sender, args);
            case "reload" -> reload(sender);
            case "list" -> list(sender);
            default -> help(sender);
        }
        return true;
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Msg.send(sender, plugin, "invalid-usage");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Text.legacy("&cNguoi choi &e" + args[1] + " &ckhong online."));
            return;
        }
        String tagId = args[2].toLowerCase(Locale.ROOT);
        if (!plugin.tagRegistry().exists(tagId)) {
            Msg.send(sender, plugin, "tag-not-found", Map.of("id", tagId));
            return;
        }
        plugin.storage().grantTag(target.getUniqueId(), tagId);
        Msg.send(sender, plugin, "tag-given", Map.of("id", tagId, "player", target.getName()));
        target.sendMessage(Text.legacy("&aBạn đã được cấp tag &e" + tagId + "&a."));
    }

    private void take(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Msg.send(sender, plugin, "invalid-usage");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Text.legacy("&cNguoi choi &e" + args[1] + " &ckhong online."));
            return;
        }
        String tagId = args[2].toLowerCase(Locale.ROOT);
        boolean wasEquipped = tagId.equals(plugin.storage().equippedTag(target.getUniqueId()));
        plugin.storage().revokeTag(target.getUniqueId(), tagId);
        // dong bo lai modifier ngay lap tuc (neu tag dang trang bi bi thu hoi)
        plugin.tagManager().sync(target);
        Msg.send(sender, plugin, "tag-taken", Map.of("id", tagId, "player", target.getName()));
        if (wasEquipped) {
            target.sendMessage(Text.legacy("&eTag &f" + tagId + " &ecua ban da bi thu hoi."));
        }
    }

    private void set(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Msg.send(sender, plugin, "invalid-usage");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Text.legacy("&cNguoi choi &e" + args[1] + " &ckhong online."));
            return;
        }
        String tagId = args[2];
        if (tagId.equalsIgnoreCase("none")) {
            plugin.tagManager().unequip(target);
            Msg.send(sender, plugin, "tag-set", Map.of("id", "none", "player", target.getName()));
            return;
        }
        // ep trang bi: cap quyen so huu neu chua co, roi equip
        String id = tagId.toLowerCase(Locale.ROOT);
        if (!plugin.tagRegistry().exists(id)) {
            Msg.send(sender, plugin, "tag-not-found", Map.of("id", id));
            return;
        }
        plugin.storage().grantTag(target.getUniqueId(), id);
        plugin.tagManager().equip(target, id);
        Msg.send(sender, plugin, "tag-set", Map.of("id", id, "player", target.getName()));
    }

    private void reload(CommandSender sender) {
        plugin.reloadAll();
        Msg.send(sender, plugin, "reloaded", Map.of("tags", String.valueOf(plugin.tagRegistry().size())));
    }

    private void list(CommandSender sender) {
        sender.sendMessage(Text.legacy("&#47F8FF&l=== " + plugin.tagRegistry().size() + " tag ==="));
        plugin.tagRegistry().all().forEach((id, def) -> {
            String price = "";
            if (def.hasMoneyPrice()) {
                price += " &a" + (long) def.priceMoney() + "$";
            }
            if (def.hasScorePrice()) {
                price += " &e" + (long) def.priceScore() + "pt";
            }
            if (def.isFree()) {
                price = " &7free";
            }
            sender.sendMessage(Text.legacy(" &e" + id + " &7|" + price
                    + (def.hasBonuses() ? " &b+" + def.bonuses().size() + " stat" : "")));
        });
    }

    private void help(CommandSender sender) {
        sender.sendMessage(Text.legacy("&#47F8FF&l=== LiemTags Admin ==="));
        sender.sendMessage(Text.legacy(" &e/tagsadmin give <player> <id>"));
        sender.sendMessage(Text.legacy(" &e/tagsadmin take <player> <id>"));
        sender.sendMessage(Text.legacy(" &e/tagsadmin set <player> <id|none>"));
        sender.sendMessage(Text.legacy(" &e/tagsadmin reload"));
        sender.sendMessage(Text.legacy(" &e/tagsadmin list"));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : List.of("give", "take", "set", "reload", "list")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2) {
            if (List.of("give", "take", "set").contains(args[0].toLowerCase(Locale.ROOT))) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                        out.add(p.getName());
                    }
                }
            }
        } else if (args.length == 3) {
            if (List.of("give", "take", "set").contains(args[0].toLowerCase(Locale.ROOT))) {
                for (String id : plugin.tagRegistry().all().keySet()) {
                    if (id.startsWith(args[2].toLowerCase(Locale.ROOT))) {
                        out.add(id);
                    }
                }
                if (args[0].equalsIgnoreCase("set") && "none".startsWith(args[2].toLowerCase(Locale.ROOT))) {
                    out.add("none");
                }
            }
        }
        return out;
    }
}
