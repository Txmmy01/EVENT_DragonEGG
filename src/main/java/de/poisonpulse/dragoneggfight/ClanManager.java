package de.poisonpulse.dragoneggfight;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public final class ClanManager implements Listener {
    private static final Pattern VALID_TAG = Pattern.compile("[A-Za-z0-9_$-]{1,12}");
    private final DragonEggFightPlugin plugin;
    private final Map<UUID, String> clans = new HashMap<>();

    public ClanManager(DragonEggFightPlugin plugin) {
        this.plugin = plugin;
        if (plugin.getConfig().isConfigurationSection("clans")) {
            for (String id : plugin.getConfig().getConfigurationSection("clans").getKeys(false)) {
                try { clans.put(UUID.fromString(id), plugin.getConfig().getString("clans." + id, "")); }
                catch (IllegalArgumentException ignored) { plugin.getLogger().warning("Invalid clan UUID: " + id); }
            }
        }
    }
    public boolean set(Player player, String tag) {
        if (tag == null || !VALID_TAG.matcher(tag).matches()) return false;
        clans.put(player.getUniqueId(), tag); persist(); apply(player); return true;
    }
    public boolean remove(Player player) {
        boolean existed = clans.remove(player.getUniqueId()) != null;
        persist(); apply(player); return existed;
    }
    public void apply(Player player) {
        String tag = clans.get(player.getUniqueId());
        String display = tag == null ? player.getName() : "§a§l[" + tag + "] " + player.getName();
        player.setDisplayName(display); player.setPlayerListName(display);
    }
    public void applyAll() { Bukkit.getOnlinePlayers().forEach(this::apply); }
    private void persist() {
        plugin.getConfig().set("clans", null);
        clans.forEach((id, tag) -> plugin.getConfig().set("clans." + id, tag));
        plugin.saveConfig();
    }
    @EventHandler public void onJoin(PlayerJoinEvent event) { apply(event.getPlayer()); }
}