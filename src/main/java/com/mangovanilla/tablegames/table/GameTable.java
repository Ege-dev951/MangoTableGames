package com.mangovanilla.tablegames.table;

import com.mangovanilla.tablegames.uno.UnoSettings;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

/**
 * One table: saved position + lobby state + the UUIDs of its spawned entities.
 * Holds no rendering code (see TableManager).
 */
public final class GameTable {

    /** Seat directions: 0 = south, 1 = west, 2 = north, 3 = east. */
    public static final int[] DX = {0, -1, 0, 1};
    public static final int[] DZ = {1, 0, -1, 0};
    /** Yaw that makes the chair BACK point away from the table (Bukkit: 0 = south, 90 = west, 180 = north, 270 = east). */
    public static final float[] CHAIR_YAW = {0f, 90f, 180f, 270f};
    public static final String[] CHAIR_MODELS = {"chair_red", "chair_yellow", "chair_green", "chair_blue"};

    private final String id;
    private final TableType type;
    private final String worldName;
    private final int x;
    private final int y;
    private final int z;

    private final UUID[] occupants;
    private UUID host;
    private final UnoSettings settings = new UnoSettings();

    // Runtime entity ids (entities are not persistent, they are respawned on chunk load)
    private UUID tableEntity;
    private UUID hologramEntity;
    private final UUID[] chairEntities;
    private final UUID[] clickerEntities;
    private final UUID[] standEntities;
    private boolean spawned;

    public GameTable(String id, TableType type, String worldName, int x, int y, int z) {
        this.id = id;
        this.type = type;
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
        int seats = type.getSeats();
        this.occupants = new UUID[seats];
        this.chairEntities = new UUID[seats];
        this.clickerEntities = new UUID[seats];
        this.standEntities = new UUID[seats];
    }

    public String getId() {
        return id;
    }

    public TableType getType() {
        return type;
    }

    public String getWorldName() {
        return worldName;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public World getWorld() {
        return Bukkit.getWorld(worldName);
    }

    /** Center of the table at floor level. */
    public Location center() {
        return new Location(getWorld(), x + 0.5, y, z + 0.5);
    }

    public int chunkX() {
        return x >> 4;
    }

    public int chunkZ() {
        return z >> 4;
    }

    public int seatCount() {
        return occupants.length;
    }

    public UUID getOccupant(int seat) {
        return occupants[seat];
    }

    public void setOccupant(int seat, UUID player) {
        occupants[seat] = player;
    }

    public int seatOf(UUID player) {
        for (int i = 0; i < occupants.length; i++) {
            if (player.equals(occupants[i])) {
                return i;
            }
        }
        return -1;
    }

    public int humanCount() {
        int count = 0;
        for (UUID occupant : occupants) {
            if (occupant != null) {
                count++;
            }
        }
        return count;
    }

    public UUID getHost() {
        return host;
    }

    public void setHost(UUID host) {
        this.host = host;
    }

    public UnoSettings getSettings() {
        return settings;
    }

    public boolean isSpawned() {
        return spawned;
    }

    public void setSpawned(boolean spawned) {
        this.spawned = spawned;
    }

    public UUID getTableEntity() {
        return tableEntity;
    }

    public void setTableEntity(UUID tableEntity) {
        this.tableEntity = tableEntity;
    }

    public UUID getHologramEntity() {
        return hologramEntity;
    }

    public void setHologramEntity(UUID hologramEntity) {
        this.hologramEntity = hologramEntity;
    }

    public UUID[] chairs() {
        return chairEntities;
    }

    public UUID[] clickers() {
        return clickerEntities;
    }

    public UUID[] stands() {
        return standEntities;
    }

    public void clearRuntime() {
        tableEntity = null;
        hologramEntity = null;
        for (int i = 0; i < occupants.length; i++) {
            chairEntities[i] = null;
            clickerEntities[i] = null;
            standEntities[i] = null;
        }
        spawned = false;
    }
}