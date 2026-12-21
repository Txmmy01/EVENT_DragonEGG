package de.poisonpulse.dragoneggfight;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class EventManager implements Listener {
    public enum Phase { IDLE, PREPARATION, END_FIGHT, FINISHED }
    private static final long PREPARATION_SECONDS = 5400, HOLD_SECONDS = 60;
    private static final double PICKUP_RADIUS_SQUARED = 400.0;
    private final DragonEggFightPlugin plugin;
    private final WorldManager worlds;
    private final DisplayManager display;
    private final NamespacedKey eggKey;
    private final Set<UUID> participants = new HashSet<>();
    private Phase phase = Phase.IDLE;
    private UUID holder;
    private long phaseEndsAt, holdStartedAt;
    private BukkitTask ticker;

    public EventManager(DragonEggFightPlugin plugin, WorldManager worlds, DisplayManager display) {
        this.plugin = plugin; this.worlds = worlds; this.display = display;
        eggKey = new NamespacedKey(plugin, "event_dragon_egg"); restore();
    }
    public void start() {
        if (phase == Phase.END_FIGHT) {
            clearMarkedEggs(); holder = null; holdStartedAt = 0; spawnEgg(); save();
        }
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }
    public void shutdown() { if (ticker != null) ticker.cancel(); save(); }
    public void startEvent() {
        if (phase != Phase.IDLE && phase != Phase.FINISHED) throw new IllegalStateException("Ein Event läuft bereits.");
        if (worlds.lobby() == null) throw new IllegalStateException("Overworld-Spawn fehlt oder Welt ist nicht geladen.");
        Bukkit.getOnlinePlayers().forEach(p -> participants.add(p.getUniqueId()));
        phase = Phase.PREPARATION; phaseEndsAt = System.currentTimeMillis() + PREPARATION_SECONDS * 1000;
        holder = null; holdStartedAt = 0;
        for (Player p : Bukkit.getOnlinePlayers()) p.teleport(worlds.lobby());
        Bukkit.broadcastMessage("§5§lDRAGON EGG FIGHT §8» §fVorbereitung gestartet! PvP in 90 Minuten."); save();
    }
    public void stopEvent() {
        phase = Phase.IDLE; holder = null; holdStartedAt = 0; clearMarkedEggs(); display.hide(); save();
        Bukkit.broadcastMessage("§cDragon Egg Fight wurde beendet.");
    }
    private void beginEnd() {
        if (worlds.endWorld() == null || worlds.eggSpawn() == null) {
            Bukkit.broadcastMessage("§cEvent konnte nicht starten: End-Welt oder Ei-Spawn fehlt."); phase = Phase.IDLE; save(); return;
        }
        phase = Phase.END_FIGHT; holder = null; holdStartedAt = 0; spawnEgg();
        for (Player p : onlineParticipants()) {
            p.teleport(worlds.endWorld().getSpawnLocation());
            p.sendTitle("§5§lEND-KAMPF", "§dPvP ist jetzt aktiviert!", 10, 50, 10);
        }
        Bukkit.broadcastMessage("§5§lDRAGON EGG FIGHT §8» §dDie End-Phase hat begonnen!"); save();
    }
    private void tick() {
        long now = System.currentTimeMillis();
        if (phase == Phase.PREPARATION) {
            long left = Math.max(0, (phaseEndsAt - now) / 1000);
            for (Player p : onlineParticipants()) display.preparation(p, left);
            if (now >= phaseEndsAt) beginEnd();
        } else if (phase == Phase.END_FIGHT && holder != null) {
            Player carrier = Bukkit.getPlayer(holder);
            if (carrier == null || !carrier.isOnline() || !hasEgg(carrier)) resetHolder("§cDer Eiträger hat das Ei verloren. Es ist zurück am Spawn.");
            else {
                long remaining = holdRemaining();
                carrier.sendActionBar(Component.text("§5§lDRACHENEI §8» §fNoch §d" + remaining + " Sekunden §fhalten!"));
                if (remaining == 20) {
                    Bukkit.broadcastMessage("§d§lACHTUNG §8» §f" + carrier.getName() + " muss das Ei noch 20 Sekunden halten!");
                    for (Player p : onlineParticipants()) p.sendTitle("§d20 SEKUNDEN!", "§f" + carrier.getName() + " hält das Drachenei", 5, 30, 5);
                }
                if (remaining <= 0) finish(carrier);
            }
        }
        display.update(this);
    }
    private void finish(Player winner) {
        phase = Phase.FINISHED; display.showWinner(winner);
        Bukkit.broadcastMessage("§d§l" + winner.getName() + " hat den DRAGON EGG FIGHT gewonnen! §5GG!");
        clearMarkedEggs(); holder = null; holdStartedAt = 0; save();
    }
    private void resetHolder(String message) {
        clearMarkedEggs(); holder = null; holdStartedAt = 0;
        if (phase == Phase.END_FIGHT) spawnEgg();
        Bukkit.broadcastMessage(message); save();
    }
    private void spawnEgg() {
        Location loc = worlds.eggSpawn();
        if (loc != null && loc.getWorld() != null) loc.getBlock().setType(Material.DRAGON_EGG, false);
    }
    private ItemStack createEgg() {
        ItemStack item = new ItemStack(Material.DRAGON_EGG); ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("POISN Drachenei"));
        meta.lore(List.of(Component.text("Trage es 60 Sekunden zum Sieg.")));
        meta.getPersistentDataContainer().set(eggKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta); return item;
    }
    private boolean isMarkedEgg(ItemStack item) {
        return item != null && item.getType() == Material.DRAGON_EGG && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(eggKey, PersistentDataType.BYTE);
    }
    private boolean hasEgg(Player p) { for (ItemStack item : p.getInventory().getContents()) if (isMarkedEgg(item)) return true; return false; }
    private void clearMarkedEggs() {
        for (Player p : Bukkit.getOnlinePlayers())
            for (int slot = 0; slot < p.getInventory().getSize(); slot++)
                if (isMarkedEgg(p.getInventory().getItem(slot))) p.getInventory().setItem(slot, null);
    }
    private List<Player> onlineParticipants() {
        List<Player> list = new ArrayList<>();
        for (UUID id : participants) { Player p = Bukkit.getPlayer(id); if (p != null) list.add(p); }
        return list;
    }
    private void save() {
        plugin.getConfig().set("state.phase", phase.name());
        plugin.getConfig().set("state.participants", participants.stream().map(UUID::toString).toList());
        plugin.getConfig().set("state.holder", holder == null ? "" : holder.toString());
        plugin.getConfig().set("state.phase-ends-at", phaseEndsAt);
        plugin.getConfig().set("state.hold-started-at", holdStartedAt); plugin.saveConfig();
    }
    private void restore() {
        try { phase = Phase.valueOf(plugin.getConfig().getString("state.phase", "IDLE")); }
        catch (IllegalArgumentException | NullPointerException ignored) { phase = Phase.IDLE; }
        for (String id : plugin.getConfig().getStringList("state.participants"))
            try { participants.add(UUID.fromString(id)); } catch (IllegalArgumentException ignored) { }
        phaseEndsAt = plugin.getConfig().getLong("state.phase-ends-at", 0);
        holder = null; holdStartedAt = 0;
    }
    @EventHandler public void onInteract(PlayerInteractEvent e) {
        if (phase != Phase.END_FIGHT || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null
                || e.getClickedBlock().getType() != Material.DRAGON_EGG) return;
        e.setCancelled(true); Player p = e.getPlayer();
        if (!participants.contains(p.getUniqueId())) { p.sendMessage("§cDu bist kein Teilnehmer dieses Events."); return; }
        if (holder != null) return;
        Location egg = e.getClickedBlock().getLocation().add(0.5, 0.5, 0.5);
        for (Player other : Bukkit.getOnlinePlayers())
            if (!other.equals(p) && other.getWorld().equals(egg.getWorld())
                    && other.getLocation().distanceSquared(egg) < PICKUP_RADIUS_SQUARED) {
                p.sendMessage("§cEin anderer Spieler ist weniger als 20 Blöcke vom Ei entfernt."); return;
            }
        if (p.getInventory().firstEmpty() == -1) { p.sendMessage("§cDein Inventar braucht einen freien Platz."); return; }
        e.getClickedBlock().setType(Material.AIR, false); p.getInventory().addItem(createEgg());
        holder = p.getUniqueId(); holdStartedAt = System.currentTimeMillis();
        Bukkit.broadcastMessage("§d" + p.getName() + " §fhat das Drachenei! Haltet ihn auf!"); save();
    }
    @EventHandler public void onDeath(PlayerDeathEvent e) {
        if (holder != null && holder.equals(e.getEntity().getUniqueId())) {
            e.getDrops().removeIf(this::isMarkedEgg);
            resetHolder("§c" + e.getEntity().getName() + " ist gestorben! Das Ei ist zurück am Spawn.");
        }
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        if (holder != null && holder.equals(e.getPlayer().getUniqueId()))
            resetHolder("§cDer Eiträger hat den Server verlassen. Das Ei ist zurück am Spawn.");
    }
    @EventHandler public void onDrop(PlayerDropItemEvent e) { if (isMarkedEgg(e.getItemDrop().getItemStack())) e.setCancelled(true); }
    @EventHandler public void onPickup(EntityPickupItemEvent e) { if (isMarkedEgg(e.getItem().getItemStack())) e.setCancelled(true); }
    @EventHandler public void onClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && isHolder(p)
                && (isMarkedEgg(e.getCurrentItem()) || isMarkedEgg(e.getCursor()))) e.setCancelled(true);
    }
    @EventHandler public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && isHolder(p) && isMarkedEgg(e.getOldCursor())) e.setCancelled(true);
    }
    @EventHandler public void onDamage(EntityDamageByEntityEvent e) {
        if (phase != Phase.PREPARATION || !(e.getEntity() instanceof Player victim)) return;
        Player attacker = e.getDamager() instanceof Player p ? p
                : e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player p ? p : null;
        if (attacker != null && participants.contains(victim.getUniqueId()) && participants.contains(attacker.getUniqueId())) e.setCancelled(true);
    }
    @EventHandler public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // Remove stale event items left in an offline inventory after an unclean server shutdown.
        for (int slot = 0; slot < p.getInventory().getSize(); slot++)
            if (isMarkedEgg(p.getInventory().getItem(slot))) p.getInventory().setItem(slot, null);
        if (phase == Phase.PREPARATION && participants.contains(p.getUniqueId())) {
            Location loc = worlds.lobby(); if (loc != null) Bukkit.getScheduler().runTask(plugin, () -> p.teleport(loc));
        } else if (phase == Phase.END_FIGHT && participants.contains(p.getUniqueId())) {
            World end = worlds.endWorld(); if (end != null) Bukkit.getScheduler().runTask(plugin, () -> p.teleport(end.getSpawnLocation()));
        }
    }
    @EventHandler public void onWorldChange(PlayerChangedWorldEvent e) {
        Player p = e.getPlayer();
        if (phase == Phase.END_FIGHT && participants.contains(p.getUniqueId()) && p.getWorld().getEnvironment() != World.Environment.THE_END) {
            if (holder != null && holder.equals(p.getUniqueId())) resetHolder("§cDer Eiträger hat das End verlassen. Ei zurückgesetzt.");
            World end = worlds.endWorld(); if (end != null) Bukkit.getScheduler().runTask(plugin, () -> p.teleport(end.getSpawnLocation()));
        }
    }
    private boolean isHolder(Player p) { return phase == Phase.END_FIGHT && holder != null && holder.equals(p.getUniqueId()); }
    public boolean isParticipant(Player p) { return participants.contains(p.getUniqueId()); }
    public boolean isEndFight() { return phase == Phase.END_FIGHT; }
    public boolean isPreparation() { return phase == Phase.PREPARATION; }
    public UUID holder() { return holder; }
    public String holderName() { Player p = holder == null ? null : Bukkit.getPlayer(holder); return p == null ? "Niemand" : p.getName(); }
    public long holdRemaining() { return holder == null ? 60 : Math.max(0, HOLD_SECONDS - (System.currentTimeMillis() - holdStartedAt) / 1000); }
    public long preparationRemaining() { return Math.max(0, (phaseEndsAt - System.currentTimeMillis()) / 1000); }
    public int participantCount() { return participants.size(); }
    public int endPlayerCount() { int n = 0; for (Player p : onlineParticipants()) if (p.getWorld().getEnvironment() == World.Environment.THE_END) n++; return n; }
    public String phaseLabel() { return phase.name(); }
    public void addParticipant(Player p) {
        if (phase != Phase.IDLE && phase != Phase.PREPARATION) throw new IllegalStateException("Anmeldung ist geschlossen.");
        participants.add(p.getUniqueId()); if (phase == Phase.PREPARATION && worlds.lobby() != null) p.teleport(worlds.lobby()); save();
    }
    public void removeParticipant(Player p) {
        if (holder != null && holder.equals(p.getUniqueId())) resetHolder("§cDer Eiträger hat das Event verlassen. Ei zurückgesetzt.");
        participants.remove(p.getUniqueId()); save();
    }
}