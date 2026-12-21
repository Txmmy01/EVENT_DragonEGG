package de.poisonpulse.dragoneggfight;

import org.bukkit.plugin.java.JavaPlugin;

public final class DragonEggFightPlugin extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("DragonEggFight enabled.");
    }

    @Override
    public void onDisable() {
        getLogger().info("DragonEggFight disabled.");
    }
}
