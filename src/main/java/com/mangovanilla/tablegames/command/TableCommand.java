package com.mangovanilla.tablegames.command;

import com.mangovanilla.tablegames.table.GameTable;
import com.mangovanilla.tablegames.table.TableManager;
import com.mangovanilla.tablegames.table.TableType;
import com.mangovanilla.tablegames.util.Msg;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class TableCommand implements CommandExecutor, TabCompleter {

    private static final String ADMIN = "mangotablegames.admin";
    private static final String PLAY = "mangotablegames.play";

    private final TableManager manager;

    public TableCommand(TableManager manager) {
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "create" -> create(sender, args);
            case "remove" -> remove(sender, args);
            case "list" -> list(sender);
            case "join" -> join(sender, args);
            case "leave" -> leave(sender);
            case "settings" -> settings(sender);
            case "reload" -> reload(sender);
            default -> help(sender);
        }
        return true;
    }

    private void help(CommandSender sender) {
        Msg.info(sender, "<aqua>/tablegames join <id></aqua> <dark_gray>-</dark_gray> sit at a table");
        Msg.info(sender, "<aqua>/tablegames leave</aqua> <dark_gray>-</dark_gray> stand up");
        Msg.info(sender, "<aqua>/tablegames settings</aqua> <dark_gray>-</dark_gray> open the lobby menu");
        if (sender.hasPermission(ADMIN)) {
            Msg.info(sender, "<aqua>/tablegames create <uno|chess></aqua> <dark_gray>-</dark_gray> create a table where you stand");
            Msg.info(sender, "<aqua>/tablegames remove <id></aqua> <dark_gray>-</dark_gray> remove a table");
            Msg.info(sender, "<aqua>/tablegames list</aqua> <dark_gray>-</dark_gray> list all tables");
            Msg.info(sender, "<aqua>/tablegames reload</aqua> <dark_gray>-</dark_gray> reload config and respawn tables");
        }
    }

    private void create(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            Msg.error(sender, "You do not have permission to do that.");
            return;
        }
        if (!(sender instanceof Player player)) {
            Msg.error(sender, "Only players can create tables.");
            return;
        }
        if (args.length < 2) {
            Msg.error(sender, "Usage: /tablegames create <uno|chess>");
            return;
        }
        TableType type;
        try {
            type = TableType.valueOf(args[1].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            Msg.error(sender, "Unknown table type. Use uno or chess.");
            return;
        }
        if (type == TableType.CHESS) {
            Msg.error(sender, "Chess tables are not part of this build yet.");
            return;
        }
        GameTable table = manager.create(player.getLocation(), type);
        Msg.info(sender, "Created table <aqua>" + table.getId()
                + "</aqua>. It needs a free 6x6 area around the center block you stood on.");
    }

    private void remove(CommandSender sender, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            Msg.error(sender, "You do not have permission to do that.");
            return;
        }
        if (args.length < 2) {
            Msg.error(sender, "Usage: /tablegames remove <id>");
            return;
        }
        if (manager.remove(args[1])) {
            Msg.info(sender, "Removed table <aqua>" + args[1].toLowerCase(Locale.ROOT) + "</aqua>.");
        } else {
            Msg.error(sender, "No table with that id.");
        }
    }

    private void list(CommandSender sender) {
        if (!sender.hasPermission(ADMIN)) {
            Msg.error(sender, "You do not have permission to do that.");
            return;
        }
        if (manager.getTables().isEmpty()) {
            Msg.info(sender, "There are no tables yet.");
            return;
        }
        for (GameTable table : manager.getTables()) {
            Msg.info(sender, "<aqua>" + table.getId() + "</aqua> <dark_gray>|</dark_gray> "
                    + table.getType().name() + " <dark_gray>|</dark_gray> " + table.getWorldName()
                    + " " + table.getX() + " " + table.getY() + " " + table.getZ()
                    + " <dark_gray>|</dark_gray> players " + table.humanCount() + "/" + table.seatCount());
        }
    }

    private void join(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Msg.error(sender, "Only players can sit at tables.");
            return;
        }
        if (!player.hasPermission(PLAY)) {
            Msg.error(sender, "You do not have permission to do that.");
            return;
        }
        if (args.length < 2) {
            Msg.error(sender, "Usage: /tablegames join <id>");
            return;
        }
        GameTable table = manager.getTable(args[1]);
        if (table == null || !table.isSpawned()) {
            Msg.error(sender, "That table does not exist or is not loaded.");
            return;
        }
        for (int seat = 0; seat < table.seatCount(); seat++) {
            if (table.getOccupant(seat) == null) {
                manager.sit(player, table, seat);
                return;
            }
        }
        Msg.error(sender, "That table is full.");
    }

    private void leave(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Msg.error(sender, "Only players can do that.");
            return;
        }
        if (manager.getTableOf(player) == null) {
            Msg.error(sender, "You are not sitting at a table.");
            return;
        }
        manager.leave(player, true);
    }

    private void settings(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Msg.error(sender, "Only players can do that.");
            return;
        }
        manager.openLobby(player);
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission(ADMIN)) {
            Msg.error(sender, "You do not have permission to do that.");
            return;
        }
        manager.reload();
        Msg.info(sender, "Configuration reloaded and tables respawned.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("help", "join", "leave", "settings"));
            if (sender.hasPermission(ADMIN)) {
                options.addAll(List.of("create", "remove", "list", "reload"));
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("create") && sender.hasPermission(ADMIN)) {
                options.addAll(List.of("uno", "chess"));
            } else if (sub.equals("join") || (sub.equals("remove") && sender.hasPermission(ADMIN))) {
                for (GameTable table : manager.getTables()) {
                    options.add(table.getId());
                }
            }
        }
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(typed));
        return options;
    }
}