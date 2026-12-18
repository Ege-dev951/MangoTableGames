package com.mangovanilla.tablegames.table;

import com.mangovanilla.tablegames.MangoTableGames;
import com.mangovanilla.tablegames.uno.UnoLobbyGui;
import com.mangovanilla.tablegames.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;

/** Owns all tables: persistence, spawning/despawning entities, seating. */
public final class TableManager {

    private static final String PACK_NAMESPACE = "mangotablegames";

    private final MangoTableGames plugin;
    private final Map<String, GameTable> tables = new LinkedHashMap<>();
    private final Map<UUID, GameTable> seated = new HashMap<>();
    private final NamespacedKey seatKey;
    private final File dataFile;

    private double seatHeight;
    private double chairDistance;
    private double hologramHeight;

    public TableManager(MangoTableGames plugin) {
        this.plugin = plugin;
        this.seatKey = new NamespacedKey(plugin, "seat");
        this.dataFile = new File(plugin.getDataFolder(), "tables.yml");
        readConfig();
    }

    private void readConfig() {
        FileConfiguration config = plugin.getConfig();
        seatHeight = config.getDouble("seat.height", 0.6);
        chairDistance = config.getDouble("seat.chair-distance", 1.5);
        hologramHeight = config.getDouble("hologram.height", 2.0);
    }

    // ------------------------------------------------------------------ persistence

    public void load() {
        tables.clear();
        if (!dataFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection section = yaml.getConfigurationSection("tables");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            ConfigurationSection s = section.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            TableType type;
            try {
                type = TableType.valueOf(s.getString("type", "UNO"));
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning("Table " + id + " has an unknown type, skipping it.");
                continue;
            }
            tables.put(id, new GameTable(id, type, s.getString("world", "world"),
                    s.getInt("x"), s.getInt("y"), s.getInt("z")));
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (GameTable table : tables.values()) {
            String path = "tables." + table.getId() + ".";
            yaml.set(path + "type", table.getType().name());
            yaml.set(path + "world", table.getWorldName());
            yaml.set(path + "x", table.getX());
            yaml.set(path + "y", table.getY());
            yaml.set(path + "z", table.getZ());
        }
        try {
            plugin.getDataFolder().mkdirs();
            yaml.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save tables.yml: " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------------ table management

    public Collection<GameTable> getTables() {
        return tables.values();
    }

    public GameTable getTable(String id) {
        return tables.get(id.toLowerCase());
    }

    public GameTable getTableOf(Player player) {
        return seated.get(player.getUniqueId());
    }

    public GameTable create(Location location, TableType type) {
        int n = 1;
        String id;
        do {
            id = type.name().toLowerCase() + "-" + n++;
        } while (tables.containsKey(id));

        GameTable table = new GameTable(id, type, location.getWorld().getName(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
        tables.put(id, table);
        save();
        spawn(table);
        return table;
    }

    public boolean remove(String id) {
        GameTable table = tables.remove(id.toLowerCase());
        if (table == null) {
            return false;
        }
        despawn(table);
        save();
        return true;
    }

    public void reload() {
        plugin.reloadConfig();
        readConfig();
        for (GameTable table : tables.values()) {
            despawn(table);
        }
        for (GameTable table : tables.values()) {
            spawn(table);
        }
    }

    public void shutdown() {
        for (GameTable table : tables.values()) {
            despawn(table);
        }
    }

    public void spawnAllLoaded() {
        for (GameTable table : tables.values()) {
            spawn(table);
        }
    }

    // ------------------------------------------------------------------ chunk handling

    public void onChunkLoad(Chunk chunk) {
        for (GameTable table : tables.values()) {
            if (!table.isSpawned()
                    && table.getWorldName().equals(chunk.getWorld().getName())
                    && table.chunkX() == chunk.getX()
                    && table.chunkZ() == chunk.getZ()) {
                Bukkit.getScheduler().runTask(plugin, () -> spawn(table));
            }
        }
    }

    public void onChunkUnload(Chunk chunk) {
        for (GameTable table : tables.values()) {
            if (table.isSpawned()
                    && table.getWorldName().equals(chunk.getWorld().getName())
                    && table.chunkX() == chunk.getX()
                    && table.chunkZ() == chunk.getZ()) {
                despawn(table);
            }
        }
    }

    // ------------------------------------------------------------------ spawning

    private Location chairLocation(GameTable table, int seat) {
        Location loc = table.center();
        loc.add(GameTable.DX[seat] * chairDistance, 0, GameTable.DZ[seat] * chairDistance);
        loc.setYaw(GameTable.CHAIR_YAW[seat]);
        loc.setPitch(0f);
        return loc;
    }

    public void spawn(GameTable table) {
        if (table.isSpawned() || table.getType() != TableType.UNO) {
            return; // chess visuals arrive in a later stage
        }
        World world = table.getWorld();
        if (world == null || !world.isChunkLoaded(table.chunkX(), table.chunkZ())) {
            return;
        }

        Location center = table.center();
        table.setTableEntity(spawnModel(center.clone().add(0, 0.5, 0), "uno_table").getUniqueId());

        for (int i = 0; i < table.seatCount(); i++) {
            final int seat = i;
            Location chair = chairLocation(table, seat);

            // Visual chair (model origin is the block center, so lift by 0.5)
            table.chairs()[seat] = spawnModel(chair.clone().add(0, 0.5, 0),
                    GameTable.CHAIR_MODELS[seat]).getUniqueId();

            // Invisible click target on the chair
            Interaction clicker = world.spawn(chair, Interaction.class, e -> {
                e.setPersistent(false);
                e.setInteractionWidth(1.0f);
                e.setInteractionHeight(1.0f);
                e.setResponsive(true);
                e.getPersistentDataContainer().set(seatKey, PersistentDataType.STRING,
                        table.getId() + ":" + seat);
            });
            table.clickers()[seat] = clicker.getUniqueId();

            // Invisible vehicle the player rides while sitting
            Location standLoc = chair.clone().add(0, seatHeight, 0);
            ArmorStand stand = world.spawn(standLoc, ArmorStand.class, e -> {
                e.setPersistent(false);
                e.setInvisible(true);
                e.setMarker(true);
                e.setGravity(false);
                e.setSilent(true);
                e.setInvulnerable(true);
                e.setBasePlate(false);
                e.getPersistentDataContainer().set(seatKey, PersistentDataType.STRING,
                        table.getId() + ":" + seat);
            });
            table.stands()[seat] = stand.getUniqueId();
        }

        Location holoLoc = center.clone().add(0, hologramHeight, 0);
        TextDisplay hologram = world.spawn(holoLoc, TextDisplay.class, e -> {
            e.setPersistent(false);
            e.setBillboard(Display.Billboard.CENTER);
            e.setDefaultBackground(false);
            e.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            e.setShadowed(true);
            e.setAlignment(TextDisplay.TextAlignment.CENTER);
        });
        table.setHologramEntity(hologram.getUniqueId());

        table.setSpawned(true);
        updateHologram(table);
    }

    public void despawn(GameTable table) {
        evictAll(table);
        removeEntity(table.getTableEntity());
        removeEntity(table.getHologramEntity());
        for (int i = 0; i < table.seatCount(); i++) {
            removeEntity(table.chairs()[i]);
            removeEntity(table.clickers()[i]);
            removeEntity(table.stands()[i]);
        }
        table.clearRuntime();
    }

    private ItemDisplay spawnModel(Location location, String model) {
        return location.getWorld().spawn(location, ItemDisplay.class, e -> {
            e.setPersistent(false);
            e.setItemStack(modelItem(model));
            e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            e.setViewRange(1.5f);
        });
    }

    private ItemStack modelItem(String model) {
        ItemStack stack = new ItemStack(Material.PAPER);
        ItemMeta meta = stack.getItemMeta();
        meta.setItemModel(NamespacedKey.fromString(PACK_NAMESPACE + ":" + model));
        stack.setItemMeta(meta);
        return stack;
    }

    private void removeEntity(UUID id) {
        if (id == null) {
            return;
        }
        Entity entity = Bukkit.getEntity(id);
        if (entity != null) {
            entity.remove();
        }
    }

    private Entity entity(UUID id) {
        return id == null ? null : Bukkit.getEntity(id);
    }

    // ------------------------------------------------------------------ seating

    public boolean isSeatEntity(Entity entity) {
        return entity.getPersistentDataContainer().has(seatKey, PersistentDataType.STRING);
    }

    /** Called when a player right-clicks an entity. Returns true if it was a seat click target. */
    public boolean handleSeatClick(Player player, Entity clicked) {
        String raw = clicked.getPersistentDataContainer().get(seatKey, PersistentDataType.STRING);
        if (raw == null) {
            return false;
        }
        int split = raw.lastIndexOf(':');
        if (split < 0) {
            return true;
        }
        GameTable table = tables.get(raw.substring(0, split));
        int seat;
        try {
            seat = Integer.parseInt(raw.substring(split + 1));
        } catch (NumberFormatException ex) {
            return true;
        }
        if (table == null) {
            return true;
        }
        if (!player.hasPermission("mangotablegames.play")) {
            Msg.error(player, "You do not have permission to play at tables.");
            return true;
        }
        sit(player, table, seat);
        return true;
    }

    public void sit(Player player, GameTable table, int seat) {
        UUID uuid = player.getUniqueId();
        if (seated.containsKey(uuid)) {
            Msg.error(player, "You are already sitting at a table.");
            return;
        }
        if (player.isInsideVehicle()) {
            Msg.error(player, "Get off your vehicle first.");
            return;
        }
        if (table.getOccupant(seat) != null) {
            Msg.error(player, "That seat is taken.");
            return;
        }
        if (table.humanCount() + table.getSettings().getBotCount() >= table.seatCount()) {
            Msg.error(player, "All seats are taken or reserved for bots.");
            return;
        }
        Entity stand = entity(table.stands()[seat]);
        if (stand == null) {
            Msg.error(player, "This table is not ready yet. Try again in a moment.");
            return;
        }
        if (!stand.addPassenger(player)) {
            Msg.error(player, "You could not sit down here.");
            return;
        }

        table.setOccupant(seat, uuid);
        seated.put(uuid, table);
        if (table.getHost() == null) {
            table.setHost(uuid);
        }
        refresh(table);

        Msg.info(player, "You sit at the <aqua>" + table.getType().getTitle().toLowerCase()
                + "</aqua>. Set up the game in the menu or wait for the host. <dark_gray>(Sneak to stand up)");

        final float yawToTable = GameTable.CHAIR_YAW[seat] + 180f;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && seated.get(uuid) == table) {
                player.setRotation(yawToTable, 15f);
                openLobby(player);
            }
        });
    }

    public void openLobby(Player player) {
        GameTable table = seated.get(player.getUniqueId());
        if (table == null) {
            Msg.error(player, "You are not sitting at a table.");
            return;
        }
        if (table.getType() == TableType.UNO) {
            new UnoLobbyGui(this, table).open(player);
        }
    }

    /**
     * Removes a player from their table.
     *
     * @param dismountEntity true if we must lift the player off the seat entity ourselves
     *                       (false when the dismount already happened, e.g. sneaking or quitting)
     */
    public void leave(Player player, boolean dismountEntity) {
        UUID uuid = player.getUniqueId();
        GameTable table = seated.remove(uuid);
        if (table == null) {
            return;
        }
        int seat = table.seatOf(uuid);
        if (seat >= 0) {
            table.setOccupant(seat, null);
            if (dismountEntity) {
                Entity stand = entity(table.stands()[seat]);
                if (stand != null) {
                    stand.removePassenger(player);
                }
            }
        }

        if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof UnoLobbyGui) {
            player.closeInventory();
        }

        // Host left -> hand over to the next player, or reset the lobby when empty
        if (uuid.equals(table.getHost())) {
            UUID next = null;
            for (int i = 0; i < table.seatCount(); i++) {
                if (table.getOccupant(i) != null) {
                    next = table.getOccupant(i);
                    break;
                }
            }
            table.setHost(next);
            if (next == null) {
                table.getSettings().reset();
            } else {
                Player newHost = Bukkit.getPlayer(next);
                if (newHost != null) {
                    Msg.info(newHost, "You are now the host of this table.");
                }
            }
        }
        refresh(table);

        if (seat >= 0) {
            teleportOut(player, table, seat);
        }
    }

    private void teleportOut(Player player, GameTable table, int seat) {
        Location chair = chairLocation(table, seat);
        // Step to the side of the chair, facing the table
        Location exit = chair.clone().add(GameTable.DZ[seat] * 1.0, 0.1, -GameTable.DX[seat] * 1.0);
        exit.setYaw(GameTable.CHAIR_YAW[seat] + 180f);
        exit.setPitch(0f);
        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && !seated.containsKey(player.getUniqueId())) {
                    player.teleport(exit);
                }
            });
        } else if (player.isOnline()) {
            player.teleport(exit);
        }
    }

    private void evictAll(GameTable table) {
        for (int i = 0; i < table.seatCount(); i++) {
            UUID uuid = table.getOccupant(i);
            if (uuid == null) {
                continue;
            }
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                leave(player, true);
            } else {
                seated.remove(uuid);
                table.setOccupant(i, null);
            }
        }
        table.setHost(null);
        table.getSettings().reset();
    }

    // ------------------------------------------------------------------ hologram + GUI refresh

    public void refresh(GameTable table) {
        updateHologram(table);
        refreshGuis(table);
    }

    public void updateHologram(GameTable table) {
        Entity entity = entity(table.getHologramEntity());
        if (!(entity instanceof TextDisplay display)) {
            return;
        }
        int humans = table.humanCount();
        int bots = table.getSettings().getBotCount();
        String title = "<aqua><bold>" + table.getType().getTitle() + "</bold></aqua>";
        String text;
        if (humans == 0) {
            text = title + "<newline><gray>Click a chair to play";
        } else {
            text = title + "<newline><yellow>Waiting for players"
                    + "<newline><gray>Players: <white>" + (humans + bots) + "/" + table.seatCount()
                    + (bots > 0 ? " <dark_gray>(" + bots + " bot" + (bots == 1 ? "" : "s") + ")" : "");
        }
        display.text(Msg.mm(text));
    }

    private void refreshGuis(GameTable table) {
        for (int i = 0; i < table.seatCount(); i++) {
            UUID uuid = table.getOccupant(i);
            if (uuid == null) {
                continue;
            }
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                continue;
            }
            if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof UnoLobbyGui gui
                    && gui.getTable() == table) {
                gui.refresh();
            }
        }
    }
}