package com.mangovanilla.tablegames.uno;

import com.mangovanilla.tablegames.table.GameTable;
import com.mangovanilla.tablegames.table.TableManager;
import com.mangovanilla.tablegames.util.Msg;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The 5-row UNO lobby menu (layout copied from the reference screenshots). */
public final class UnoLobbyGui implements InventoryHolder {

    private static final int SLOT_INFO = 4;
    private static final int SLOT_BOTS = 11;
    private static final int SLOT_DIFFICULTY = 13;
    private static final int SLOT_TIMER = 15;
    private static final int SLOT_STACKING = 20;
    private static final int SLOT_DRAW = 22;
    private static final int SLOT_SEVEN_ZERO = 24;
    private static final int SLOT_START = 31;
    private static final int SLOT_STAND = 40;

    private final TableManager manager;
    private final GameTable table;
    private final Inventory inventory;

    public UnoLobbyGui(TableManager manager, GameTable table) {
        this.manager = manager;
        this.table = table;
        this.inventory = Bukkit.createInventory(this, 45, Component.text("UNO"));
        refresh();
    }

    public GameTable getTable() {
        return table;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open(Player player) {
        refresh();
        player.openInventory(inventory);
    }

    // ------------------------------------------------------------------ rendering

    public void refresh() {
        UnoSettings s = table.getSettings();
        inventory.clear();

        inventory.setItem(SLOT_INFO, icon(Material.KNOWLEDGE_BOOK, "<aqua><bold>LOBBY</bold>", List.of(
                "<gray>Table",
                "",
                "<white>Players: <aqua>" + table.humanCount() + "<white>/" + table.seatCount(),
                "<white>Bots: <aqua>" + s.getBotCount(),
                "<white>Host: <aqua>" + hostName())));

        inventory.setItem(SLOT_BOTS, setting(Material.ARMOR_STAND, "BOTS",
                "Fill empty seats with bots.",
                "<gray>Amount: <white>" + s.getBotCount(),
                "Left-click lower, right-click higher"));

        inventory.setItem(SLOT_DIFFICULTY, setting(Material.COMPARATOR, "DIFFICULTY",
                "How smart the bots play.",
                "<gray>Level: <white>" + s.getDifficulty().label(),
                "Left-click lower, right-click higher"));

        inventory.setItem(SLOT_TIMER, setting(Material.CLOCK, "TURN TIME",
                "How long you get per turn.\nAfter that a card is drawn for you.",
                "<gray>Time: <white>" + formatTime(s.getTurnSeconds()),
                "Left-click lower, right-click higher"));

        inventory.setItem(SLOT_STACKING, rule(Material.PAPER, "STACKING",
                "Play +2 or +4 on a draw card\nand pass it on to the next player.",
                s.isStacking()));

        inventory.setItem(SLOT_DRAW, rule(Material.HOPPER, "DRAW UNTIL PLAYABLE",
                "Keep drawing until you get\na card that fits.",
                s.isDrawUntilPlayable()));

        inventory.setItem(SLOT_SEVEN_ZERO, rule(Material.ENDER_EYE, "7-0 SWAP",
                "A 7 swaps your hand with someone,\na 0 passes everyone's hand along.",
                s.isSevenZero()));

        boolean canStart = participants() >= 2;
        List<String> startLore = new ArrayList<>(List.of(
                "<gray>Game",
                "",
                "<white>Start the game with everyone",
                "<white>who is sitting at the table.",
                ""));
        startLore.add(canStart ? "<yellow>→ Click to start" : "<red>✖ Add a player or a bot");
        inventory.setItem(SLOT_START, icon(Material.EMERALD, "<green><bold>START</bold>", startLore));

        inventory.setItem(SLOT_STAND, icon(Material.BARRIER, "<red><bold>STAND UP</bold>", List.of(
                "<gray>Leave the table",
                "",
                "<yellow>→ Click to stand up")));
    }

    private int participants() {
        return table.humanCount() + table.getSettings().getBotCount();
    }

    private String hostName() {
        UUID host = table.getHost();
        if (host == null) {
            return "none";
        }
        String name = Bukkit.getOfflinePlayer(host).getName();
        return name == null ? "unknown" : name;
    }

    private static String formatTime(int seconds) {
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }

    private ItemStack setting(Material material, String title, String description, String valueLine, String hint) {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>Setting");
        lore.add("");
        for (String line : description.split("\n")) {
            lore.add("<white>" + line);
        }
        lore.add("");
        lore.add(valueLine);
        lore.add("");
        lore.add("<yellow>→ " + hint);
        return icon(material, "<aqua><bold>" + title + "</bold>", lore);
    }

    private ItemStack rule(Material material, String title, String description, boolean enabled) {
        List<String> lore = new ArrayList<>();
        lore.add("<gray>House rule");
        lore.add("");
        for (String line : description.split("\n")) {
            lore.add("<white>" + line);
        }
        lore.add("");
        lore.add("<gray>Status: " + (enabled ? "<green>On" : "<red>Off"));
        lore.add("");
        lore.add("<yellow>→ Click to turn " + (enabled ? "off" : "on"));
        return icon(material, "<green><bold>" + title + "</bold>", lore);
    }

    private ItemStack icon(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Msg.plain(name));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) {
            lines.add(Msg.plain(line));
        }
        meta.lore(lines);
        stack.setItemMeta(meta);
        return stack;
    }

    // ------------------------------------------------------------------ clicking

    public void handleClick(Player player, int slot, ClickType click) {
        UnoSettings s = table.getSettings();
        boolean left = click.isLeftClick();
        boolean right = click.isRightClick();
        boolean host = player.getUniqueId().equals(table.getHost());

        if (slot == SLOT_STAND) {
            player.closeInventory();
            manager.leave(player, true);
            return;
        }

        if (slot == SLOT_START) {
            if (!host) {
                Msg.error(player, "Only the host can start the game.");
            } else if (participants() < 2) {
                Msg.error(player, "You need at least 2 participants. Add a player or a bot.");
            } else {
                player.closeInventory();
                Msg.info(player, "<yellow>The UNO game engine is not part of this build yet (coming in stage 2).");
            }
            return;
        }

        boolean isSettingSlot = slot == SLOT_BOTS || slot == SLOT_DIFFICULTY || slot == SLOT_TIMER
                || slot == SLOT_STACKING || slot == SLOT_DRAW || slot == SLOT_SEVEN_ZERO;
        if (!isSettingSlot) {
            return;
        }
        if (!host) {
            Msg.error(player, "Only the host can change the settings.");
            return;
        }

        switch (slot) {
            case SLOT_BOTS -> {
                if (left) {
                    s.setBotCount(s.getBotCount() - 1);
                } else if (right) {
                    if (table.humanCount() + s.getBotCount() + 1 > table.seatCount()) {
                        Msg.error(player, "There is no free seat left for another bot.");
                        return;
                    }
                    s.setBotCount(s.getBotCount() + 1);
                }
            }
            case SLOT_DIFFICULTY -> {
                if (left) {
                    s.setDifficulty(s.getDifficulty().lower());
                } else if (right) {
                    s.setDifficulty(s.getDifficulty().higher());
                }
            }
            case SLOT_TIMER -> {
                if (left) {
                    s.setTurnSeconds(s.getTurnSeconds() - 5);
                } else if (right) {
                    s.setTurnSeconds(s.getTurnSeconds() + 5);
                }
            }
            case SLOT_STACKING -> s.setStacking(!s.isStacking());
            case SLOT_DRAW -> s.setDrawUntilPlayable(!s.isDrawUntilPlayable());
            case SLOT_SEVEN_ZERO -> s.setSevenZero(!s.isSevenZero());
            default -> {
                return;
            }
        }

        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1.0f);
        manager.refresh(table);
    }
}