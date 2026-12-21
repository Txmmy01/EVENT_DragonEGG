package de.poisonpulse.dragoneggfight;

import org.bukkit.plugin.java.JavaPlugin;
import java.util.Objects;

public final class DragonEggFightPlugin extends JavaPlugin {
    private WorldManager worldManager;
    private ClanManager clanManager;
    private DisplayManager displayManager;
    private EventManager eventManager;

    @Override public void onEnable() {
        saveDefaultConfig();
        worldManager = new WorldManager(this);
        clanManager = new ClanManager(this);
        displayManager = new DisplayManager(this);
        eventManager = new EventManager(this, worldManager, displayManager);
        DragonEggCommand commands = new DragonEggCommand(this, eventManager, worldManager, clanManager);
        Objects.requireNonNull(getCommand("dragonegg")).setExecutor(commands);
        Objects.requireNonNull(getCommand("dragonegg")).setTabCompleter(commands);
        Objects.requireNonNull(getCommand("clan")).setExecutor(commands);
        Objects.requireNonNull(getCommand("clan")).setTabCompleter(commands);
        getServer().getPluginManager().registerEvents(eventManager, this);
        getServer().getPluginManager().registerEvents(clanManager, this);
        worldManager.applyWorldSetup();
        clanManager.applyAll();
        eventManager.start();
        getLogger().info("DragonEggFight enabled.");
    }

    @Override public void onDisable() {
        if (eventManager != null) eventManager.shutdown();
        if (displayManager != null) displayManager.shutdown();
    }
}