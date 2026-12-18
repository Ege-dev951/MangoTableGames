package com.mangovanilla.tablegames;

import com.mangovanilla.tablegames.command.TableCommand;
import com.mangovanilla.tablegames.listener.TableListener;
import com.mangovanilla.tablegames.table.TableManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class MangoTableGames extends JavaPlugin {

    private TableManager tableManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        tableManager = new TableManager(this);
        tableManager.load();

        getServer().getPluginManager().registerEvents(new TableListener(tableManager), this);

        TableCommand command = new TableCommand(tableManager);
        PluginCommand pluginCommand = getCommand("tablegames");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        }

        // Spawn after the server finished loading worlds.
        getServer().getScheduler().runTask(this, tableManager::spawnAllLoaded);

        getLogger().info("MangoTableGames enabled with " + tableManager.getTables().size() + " table(s).");
    }

    @Override
    public void onDisable() {
        if (tableManager != null) {
            tableManager.shutdown();
        }
    }

    public TableManager getTableManager() {
        return tableManager;
    }
}