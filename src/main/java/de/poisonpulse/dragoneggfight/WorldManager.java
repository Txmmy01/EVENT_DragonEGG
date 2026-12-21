package de.poisonpulse.dragoneggfight;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldBorder;

public final class WorldManager {
    private final DragonEggFightPlugin plugin;
    private Location lobby;
    private Location eggSpawn;

    public WorldManager(DragonEggFightPlugin plugin) {
        this.plugin = plugin;
        lobby = readLocation("lobby");
        eggSpawn = readLocation("egg-spawn");
    }

    public void applyWorldSetup() {
        double size = Math.max(100.0, plugin.getConfig().getDouble("world-border.size", 3000.0));
        double x = plugin.getConfig().getDouble("world-border.center-x", 0.0);
        double z = plugin.getConfig().getDouble("world-border.center-z", 0.0);
        for (String key : new String[]{"overworld", "nether-world", "end-world"}) {
            String name = plugin.getConfig().getString(key);
            World world = name == null ? null : Bukkit.getWorld(name);
            if (world == null) {
                plugin.getLogger().warning("World '" + name + "' is not loaded; border skipped.");
                continue;
            }
            WorldBorder border = world.getWorldBorder();
            border.setCenter(x, z);
            border.setSize(size);
        }
        World overworld = getWorld("overworld", "world");
        if (overworld != null) {
            if (lobby == null || lobby.getWorld() != overworld) {
                lobby = safeHighest(overworld);
                saveLocation("lobby", lobby);
            }
            overworld.setSpawnLocation(lobby);
        }
        World end = getWorld("end-world", "world_the_end");
        if (end != null) {
            if (eggSpawn == null || eggSpawn.getWorld() != end) {
                eggSpawn = safeHighest(end);
                saveLocation("egg-spawn", eggSpawn);
            }
            end.setSpawnLocation(eggSpawn);
        }
    }

    private Location safeHighest(World world) {
        int y = world.getHighestBlockYAt(0, 0) + 1;
        y = Math.max(world.getMinHeight() + 1, Math.min(y, world.getMaxHeight() - 2));
        return new Location(world, 0.5, y, 0.5);
    }
    private World getWorld(String path, String fallback) {
        return Bukkit.getWorld(plugin.getConfig().getString(path, fallback));
    }
    private void saveLocation(String path, Location location) {
        plugin.getConfig().set(path + ".world", location.getWorld().getName());
        plugin.getConfig().set(path + ".x", location.getX());
        plugin.getConfig().set(path + ".y", location.getY());
        plugin.getConfig().set(path + ".z", location.getZ());
        plugin.saveConfig();
    }
    private Location readLocation(String path) {
        String name = plugin.getConfig().getString(path + ".world");
        World world = name == null ? null : Bukkit.getWorld(name);
        if (world == null || !plugin.getConfig().contains(path + ".y")) return null;
        return new Location(world, plugin.getConfig().getDouble(path + ".x"),
                plugin.getConfig().getDouble(path + ".y"), plugin.getConfig().getDouble(path + ".z"));
    }
    public Location lobby() { return lobby == null ? readLocation("lobby") : lobby.clone(); }
    public Location eggSpawn() { return eggSpawn == null ? readLocation("egg-spawn") : eggSpawn.clone(); }
    public World endWorld() { return getWorld("end-world", "world_the_end"); }
    public void setLobby(Location location) { lobby = location.clone(); saveLocation("lobby", lobby); }
    public void setEggSpawn(Location location) {
        eggSpawn = location.getBlock().getLocation().add(0.5, 0, 0.5);
        saveLocation("egg-spawn", eggSpawn);
    }
}