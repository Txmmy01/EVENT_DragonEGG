package de.poisonpulse.dragoneggfight;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.entity.Firework;
import org.bukkit.FireworkEffect;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.*;

import java.util.*;

public final class DragonEggFightPlugin extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private enum Phase { IDLE, PREPARATION, END_FIGHT, FINISHED }
    private Phase phase = Phase.IDLE;
    private final Set<UUID> participants = new HashSet<>();
    private final Map<UUID, String> clans = new HashMap<>();
    private NamespacedKey eggKey;
    private Location eggSpawn;
    private Location lobby;
    private UUID holder;
    private long phaseEndsAt;
    private long holdStartedAt;
    private BukkitTask ticker;
    private BossBar bossBar;

    private static final long PREP_SECONDS = 90 * 60L;
    private static final long HOLD_SECONDS = 60L;
    private static final double SAFE_RADIUS = 20.0;

    @Override public void onEnable() {
        saveDefaultConfig();
        eggKey = new NamespacedKey(this, "event_dragon_egg");
        loadLocations();
        loadClans();
        applyWorldSetup();
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("dragonegg")).setExecutor(this);
        Objects.requireNonNull(getCommand("dragonegg")).setTabCompleter(this);
        Objects.requireNonNull(getCommand("clan")).setExecutor(this);
        Objects.requireNonNull(getCommand("clan")).setTabCompleter(this);
        Bukkit.getOnlinePlayers().forEach(this::applyClanDisplay);
        bossBar = Bukkit.createBossBar("§5§lDRAGON EGG FIGHT", BarColor.PURPLE, BarStyle.SOLID);
        bossBar.setVisible(false);
        restoreState();
        if (phase == Phase.END_FIGHT) bossBar.setVisible(true);
        ticker = Bukkit.getScheduler().runTaskTimer(this, this::tick, 20L, 20L);
        getLogger().info("DragonEggFight enabled.");
    }

    @Override public void onDisable() {
        saveState();
        if (ticker != null) ticker.cancel();
        if (bossBar != null) bossBar.removeAll();
    }

    private void applyWorldSetup() {
        World overworld = Bukkit.getWorld(getConfig().getString("overworld", "world"));
        double borderSize = getConfig().getDouble("world-border.size", 3000.0);
        double borderX = getConfig().getDouble("world-border.center-x", 0.0);
        double borderZ = getConfig().getDouble("world-border.center-z", 0.0);
        for (String worldName : List.of(
                getConfig().getString("overworld", "world"),
                getConfig().getString("nether-world", "world_nether"),
                getConfig().getString("end-world", "world_the_end"))) {
            World world = Bukkit.getWorld(worldName);
            if (world != null) {
                WorldBorder border = world.getWorldBorder();
                border.setCenter(borderX, borderZ);
                border.setSize(borderSize);
            } else getLogger().warning("Welt '" + worldName + "' ist nicht geladen; Weltgrenze wurde übersprungen.");
        }
        World overworld = Bukkit.getWorld(getConfig().getString("overworld", "world"));
        if (overworld != null) {
            Location spawn = new Location(overworld, 0.5, overworld.getHighestBlockYAt(0, 0) + 1.0, 0.5);
            overworld.setSpawnLocation(spawn);
            lobby = spawn;
            writeLocation("lobby", lobby);
        }
        World end = Bukkit.getWorld(getConfig().getString("end-world", "world_the_end"));
        if (end != null) {
            int topY = end.getHighestBlockYAt(0, 0);
            eggSpawn = new Location(end, 0.5, topY + 1.0, 0.5);
            end.setSpawnLocation(eggSpawn);
            writeLocation("egg-spawn", eggSpawn);
        }
    }

    private void loadClans() {
        clans.clear();
        if (getConfig().isConfigurationSection("clans")) {
            for (String key : Objects.requireNonNull(getConfig().getConfigurationSection("clans")).getKeys(false)) {
                try { clans.put(UUID.fromString(key), getConfig().getString("clans." + key, "")); }
                catch (IllegalArgumentException ignored) {}
            }
        }
    }
    private void saveClans() {
        getConfig().set("clans", null);
        clans.forEach((id, clan) -> getConfig().set("clans." + id, clan));
        saveConfig();
    }
    private void applyClanDisplay(Player player) {
        String clan = clans.get(player.getUniqueId());
        if (clan == null || clan.isBlank()) return;
        String tag = "§a§l[" + clan + "] ";
        player.setDisplayName(tag + "§a§l" + player.getName());
        player.setPlayerListName(tag + "§a§l" + player.getName());
    }

    private void loadLocations() {
        eggSpawn = readLocation("egg-spawn");
        lobby = readLocation("lobby");
    }
    private Location readLocation(String path) {
        if (!getConfig().contains(path + ".world")) return null;
        World w = Bukkit.getWorld(getConfig().getString(path + ".world", ""));
        if (w == null) return null;
        return new Location(w, getConfig().getDouble(path + ".x"), getConfig().getDouble(path + ".y"),
                getConfig().getDouble(path + ".z"), (float)getConfig().getDouble(path + ".yaw"),
                (float)getConfig().getDouble(path + ".pitch"));
    }
    private void writeLocation(String path, Location l) {
        getConfig().set(path + ".world", l.getWorld().getName());
        getConfig().set(path + ".x", l.getX()); getConfig().set(path + ".y", l.getY());
        getConfig().set(path + ".z", l.getZ()); getConfig().set(path + ".yaw", l.getYaw());
        getConfig().set(path + ".pitch", l.getPitch());
        saveConfig();
    }
    private void restoreState() {
        String p = getConfig().getString("state.phase", "IDLE");
        try { phase = Phase.valueOf(p); } catch (IllegalArgumentException ignored) { phase = Phase.IDLE; }
        for (String id : getConfig().getStringList("state.participants")) {
            try { participants.add(UUID.fromString(id)); } catch (IllegalArgumentException ignored) {}
        }
        String h = getConfig().getString("state.holder", "");
        try { if (!h.isBlank()) holder = UUID.fromString(h); } catch (IllegalArgumentException ignored) {}
        phaseEndsAt = getConfig().getLong("state.phase-ends-at", 0);
        holdStartedAt = getConfig().getLong("state.hold-started-at", 0);
        if (phase == Phase.END_FIGHT && holder != null && holdStartedAt <= 0) holder = null;
    }
    private void saveState() {
        getConfig().set("state.phase", phase.name());
        getConfig().set("state.participants", participants.stream().map(UUID::toString).toList());
        getConfig().set("state.holder", holder == null ? "" : holder.toString());
        getConfig().set("state.phase-ends-at", phaseEndsAt);
        getConfig().set("state.hold-started-at", holdStartedAt);
        saveConfig();
    }

    private void tick() {
        if (phase == Phase.PREPARATION && System.currentTimeMillis() >= phaseEndsAt) beginEnd();
        if (phase == Phase.PREPARATION) {
            long left = Math.max(0, (phaseEndsAt - System.currentTimeMillis()) / 1000);
            for (Player p : onlineParticipants()) p.sendActionBar(Component.text("§ePvP startet in §6" + format(left)));
        }
        if (phase == Phase.END_FIGHT) {
            updateBossBar();
            if (holder != null) {
                Player p = Bukkit.getPlayer(holder);
                if (p == null || !p.isOnline() || !p.getInventory().containsAtLeast(createEgg(), 1)) {
                    resetHolder();
                } else {
                    long elapsed = (System.currentTimeMillis() - holdStartedAt) / 1000;
                    long left = Math.max(0, HOLD_SECONDS - elapsed);
                    p.sendActionBar(Component.text("§5§lDRACHENEI §8» §fHalte es §d" + left + "s §fzum Sieg!"));
                    if (left == 20) {
                        Bukkit.broadcastMessage("§d§lACHTUNG §8» §f" + p.getName() + " muss das Ei noch 20 Sekunden halten!");
                        for (Player online : onlineParticipants()) online.sendTitle("§d20 SEKUNDEN!", "§f" + p.getName() + " hält das Drachenei", 5, 30, 5);
                    }
                    if (elapsed >= HOLD_SECONDS) finish(p);
                }
            }
        }
        updateScoreboards();
    }
    private String format(long s) { return String.format(Locale.ROOT, "%02d:%02d:%02d", s/3600, (s%3600)/60, s%60); }
    private Collection<Player> onlineParticipants() {
        List<Player> result = new ArrayList<>();
        for (UUID id : participants) { Player p = Bukkit.getPlayer(id); if (p != null) result.add(p); }
        return result;
    }
    private void updateScoreboards() {
        for (Player p : onlineParticipants()) {
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective objective = board.registerNewObjective("dragonfight", "dummy", Component.text("POISN | DRAGON EGG", NamedTextColor.LIGHT_PURPLE));
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            int score = 7;
            objective.getScore("§8§m----------------").setScore(score--);
            objective.getScore("§7Status: §f" + phaseLabel()).setScore(score--);
            if (phase == Phase.PREPARATION) {
                objective.getScore("§7PvP in: §e" + format(Math.max(0, (phaseEndsAt-System.currentTimeMillis())/1000))).setScore(score--);
            } else {
                objective.getScore("§7Im End: §d" + countEndPlayers()).setScore(score--);
                objective.getScore("§7Ei: §f" + (holder == null ? "Spawn" : safeName(holder))).setScore(score--);
                if (holder != null) objective.getScore("§7Sieg in: §d" + Math.max(0, HOLD_SECONDS-(System.currentTimeMillis()-holdStartedAt)/1000) + "s").setScore(score--);
            }
            objective.getScore("§7Teilnehmer: §f" + participants.size()).setScore(score--);
            objective.getScore("§5play.poisonpulse.de").setScore(score);
            p.setScoreboard(board);
        }
    }
    private int countEndPlayers() {
        int count = 0;
        for (Player p : onlineParticipants()) if (p.getWorld().getEnvironment() == World.Environment.THE_END) count++;
        return count;
    }
    private String phaseLabel() {
        return switch (phase) {
            case IDLE -> "Wartet";
            case PREPARATION -> "Vorbereitung";
            case END_FIGHT -> "End-Kampf";
            case FINISHED -> "Beendet";
        };
    }

    private void updateBossBar() {
        int inEnd = 0;
        for (Player p : onlineParticipants()) if (p.getWorld().getEnvironment() == World.Environment.THE_END) inEnd++;
        int nearby = 0;
        Player carrier = holder == null ? null : Bukkit.getPlayer(holder);
        if (carrier != null) {
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (!other.equals(carrier) && other.getWorld().equals(carrier.getWorld())
                        && other.getLocation().distanceSquared(carrier.getLocation()) <= SAFE_RADIUS * SAFE_RADIUS) nearby++;
            }
        }
        String name = holder == null ? "§5§lDRAGON EGG FIGHT §8| §fIm End: §d" + inEnd
                : "§5§lDRAGON EGG §8| §d" + safeName(holder) + " §8| §f" + Math.max(0, HOLD_SECONDS - (System.currentTimeMillis()-holdStartedAt)/1000) + "s §8| §c" + nearby + " in 20m";
        bossBar.setTitle(name);
        bossBar.setProgress(holder == null ? 1.0 : Math.max(0, Math.min(1, 1.0 - (double)(System.currentTimeMillis()-holdStartedAt)/(HOLD_SECONDS*1000))));
        for (Player p : onlineParticipants()) {
            if (p.getWorld().getEnvironment() == World.Environment.THE_END) bossBar.addPlayer(p);
            else bossBar.removePlayer(p);
        }
    }
    private String safeName(UUID id) {
        Player p = Bukkit.getPlayer(id);
        return p == null ? "Unbekannt" : p.getName();
    }

    private void beginEnd() {
        if (eggSpawn == null || eggSpawn.getWorld() == null) {
            broadcast("§cEvent abgebrochen: Kein Ei-Spawn gesetzt. §7/dragonegg setegg");
            phase = Phase.IDLE; return;
        }
        phase = Phase.END_FIGHT;
        holder = null; holdStartedAt = 0;
        applyWorldSetup();
        spawnEgg();
        for (Player p : onlineParticipants()) {
            World end = Bukkit.getWorld(getConfig().getString("end-world", "world_the_end"));
            if (end != null) p.teleport(end.getSpawnLocation());
            p.sendMessage("§5§lDRAGON EGG FIGHT §8» §dPvP ist jetzt aktiviert! Holt euch das Drachenei.");
        }
        bossBar.setVisible(true);
        broadcast("§5§lDRAGON EGG FIGHT §8» §dDie End-Phase hat begonnen!");
        saveState();
    }
    private void spawnEgg() {
        if (eggSpawn == null || eggSpawn.getWorld() == null) return;
        eggSpawn.getBlock().setType(Material.DRAGON_EGG, false);
    }
    private ItemStack createEgg() {
        ItemStack item = new ItemStack(Material.DRAGON_EGG);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("POISN Drachenei", NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(Component.text("Trage es 60 Sekunden zum Sieg.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(eggKey, PersistentDataType.BYTE, (byte)1);
        item.setItemMeta(meta);
        return item;
    }
    private boolean isEventEgg(ItemStack item) {
        if (item == null || item.getType() != Material.DRAGON_EGG || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(eggKey, PersistentDataType.BYTE);
    }
    private boolean hasEgg(Player p) {
        for (ItemStack item : p.getInventory().getContents()) if (isEventEgg(item)) return true;
        return false;
    }
    private void resetHolder() {
        if (holder != null) {
            Player p = Bukkit.getPlayer(holder);
            if (p != null) removeEgg(p);
        }
        holder = null; holdStartedAt = 0;
        if (phase == Phase.END_FIGHT) spawnEgg();
        broadcast("§cDas Drachenei ist zurück am Spawn! Der 60-Sekunden-Timer wurde zurückgesetzt.");
        saveState();
    }
    private void removeEgg(Player p) {
        for (int i=0;i<p.getInventory().getSize();i++) if (isEventEgg(p.getInventory().getItem(i))) p.getInventory().setItem(i, null);
    }
    private void finish(Player winner) {
        phase = Phase.FINISHED;
        broadcast("§d§l" + winner.getName() + " hat den DRAGON EGG FIGHT gewonnen! §5GG!");
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendTitle("§d§lSIEGER!", "§f" + winner.getName() + " hat gewonnen!", 10, 80, 20);
            if (online.getWorld().equals(winner.getWorld())) {
                Firework firework = online.getWorld().spawn(online.getLocation().add(0, 1, 0), Firework.class);
                FireworkMeta meta = firework.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder().withColor(Color.PURPLE, Color.LIME, Color.WHITE)
                        .with(FireworkEffect.Type.BALL_LARGE).trail(true).flicker(true).build());
                meta.setPower(1);
                firework.setFireworkMeta(meta);
            }
        }
        bossBar.setVisible(false); bossBar.removeAll();
        holder = null; holdStartedAt = 0;
        saveState();
    }
    private void broadcast(String message) { Bukkit.broadcastMessage(message); }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (phase != Phase.END_FIGHT || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        if (event.getClickedBlock().getType() != Material.DRAGON_EGG) return;
        if (holder != null) return;
        Player p = event.getPlayer();
        if (!participants.contains(p.getUniqueId())) { p.sendMessage("§cDu bist nicht für dieses Event angemeldet."); return; }
        Location eggLocation = event.getClickedBlock().getLocation().add(0.5, 0.5, 0.5);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other.equals(p)) continue;
            if (other.getWorld().equals(eggLocation.getWorld())
                    && other.getLocation().distanceSquared(eggLocation) < SAFE_RADIUS * SAFE_RADIUS) {
                p.sendMessage("§cDu kannst das Ei nicht nehmen: Ein anderer Spieler ist näher als 20 Blöcke am Ei.");
                return;
            }
        }
        if (p.getInventory().firstEmpty() == -1) {
            p.sendMessage("§cDu brauchst einen freien Inventarplatz, um das Ei aufzunehmen.");
            return;
        }
        event.setCancelled(true);
        event.getClickedBlock().setType(Material.AIR);
        p.getInventory().addItem(createEgg());
        holder = p.getUniqueId(); holdStartedAt = System.currentTimeMillis();
        broadcast("§d" + p.getName() + " §fhat das Drachenei! Haltet ihn auf!");
        saveState();
    }
    @EventHandler public void onDeath(PlayerDeathEvent event) {
        Player p = event.getEntity();
        if (holder != null && holder.equals(p.getUniqueId())) {
            event.getDrops().removeIf(this::isEventEgg);
            holder = null; holdStartedAt = 0;
            Bukkit.getScheduler().runTask(this, this::spawnEgg);
            broadcast("§c" + p.getName() + " ist gestorben! Das Ei ist zurück am Spawn.");
            saveState();
        }
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) {
        if (holder != null && holder.equals(event.getPlayer().getUniqueId())) resetHolder();
    }
    @EventHandler public void onDamage(EntityDamageByEntityEvent event) {
        if (phase == Phase.PREPARATION && event.getEntity() instanceof Player victim) {
            Player attacker = event.getDamager() instanceof Player p ? p :
                    event.getDamager() instanceof org.bukkit.entity.Projectile projectile && projectile.getShooter() instanceof Player p ? p : null;
            if (attacker != null && participants.contains(victim.getUniqueId()) && participants.contains(attacker.getUniqueId())) event.setCancelled(true);
        }
    }
    @EventHandler public void onDrop(PlayerDropItemEvent event) {
        if (isEventEgg(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cDas Drachenei kann nicht gedroppt werden.");
        }
    }
    @EventHandler public void onPickup(org.bukkit.event.entity.EntityPickupItemEvent event) {
        if (isEventEgg(event.getItem().getItemStack())) event.setCancelled(true);
    }
    @EventHandler public void onClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player p && phase == Phase.END_FIGHT && holder != null && holder.equals(p.getUniqueId())) {
            if (isEventEgg(event.getCurrentItem()) || isEventEgg(event.getCursor())) event.setCancelled(true);
        }
    }
    @EventHandler public void onDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player p && holder != null && holder.equals(p.getUniqueId())) {
            if (isEventEgg(event.getOldCursor())) event.setCancelled(true);
        }
    }
    @EventHandler public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        applyClanDisplay(player);
        if (phase == Phase.PREPARATION && participants.contains(player.getUniqueId()) && lobby != null) {
            Bukkit.getScheduler().runTask(this, () -> player.teleport(lobby));
        } else if (phase == Phase.END_FIGHT && participants.contains(player.getUniqueId())) {
            World end = Bukkit.getWorld(getConfig().getString("end-world", "world_the_end"));
            if (end != null) Bukkit.getScheduler().runTask(this, () -> player.teleport(end.getSpawnLocation()));
        }
    }
    @EventHandler public void onTeleport(PlayerChangedWorldEvent event) {
        if (phase == Phase.END_FIGHT && participants.contains(event.getPlayer().getUniqueId()) && event.getPlayer().getWorld().getEnvironment() != World.Environment.THE_END) {
            if (holder != null && holder.equals(event.getPlayer().getUniqueId())) resetHolder();
            World end = Bukkit.getWorld(getConfig().getString("end-world", "world_the_end"));
            if (end != null) Bukkit.getScheduler().runTask(this, () -> event.getPlayer().teleport(end.getSpawnLocation()));
        }
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("clan")) {
            if (!sender.hasPermission("dragonegg.admin")) { sender.sendMessage("§cKeine Berechtigung."); return true; }
            if (args.length != 3 || !args[0].equalsIgnoreCase("set")) {
                sender.sendMessage("§a§lClan-System §8» §f/clan set <spieler> <clan>");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            if (target == null) { sender.sendMessage("§cSpieler muss online sein."); return true; }
            String clan = args[2].replaceAll("[^A-Za-z0-9_$-]", "");
            if (clan.isBlank() || clan.length() > 12) { sender.sendMessage("§cClan-Tag: 1 bis 12 Zeichen."); return true; }
            clans.put(target.getUniqueId(), clan);
            saveClans();
            applyClanDisplay(target);
            sender.sendMessage("§a§lClan gesetzt: §a§l[" + clan + "] §ffür " + target.getName());
            target.sendMessage("§a§lDein Clan-Tag ist jetzt [" + clan + "].");
            return true;
        }
        if (args.length == 0) return help(sender);
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("join")) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Nur Spieler."); return true; }
            if (phase != Phase.IDLE && phase != Phase.PREPARATION) { p.sendMessage("§cDas Event läuft bereits."); return true; }
            participants.add(p.getUniqueId());
            if (lobby != null && phase == Phase.PREPARATION) p.teleport(lobby);
            p.sendMessage("§aDu bist beim Dragon Egg Fight angemeldet."); saveState(); return true;
        }
        if (sub.equals("leave")) {
            if (!(sender instanceof Player p)) return true;
            if (holder != null && holder.equals(p.getUniqueId())) resetHolder();
            participants.remove(p.getUniqueId()); p.sendMessage("§eDu hast das Event verlassen."); saveState(); return true;
        }
        if (!sender.hasPermission("dragonegg.admin")) { sender.sendMessage("§cKeine Berechtigung."); return true; }
        switch (sub) {
            case "start" -> {
                applyWorldSetup();
                if (phase != Phase.IDLE && phase != Phase.FINISHED) { sender.sendMessage("§cEin Event läuft bereits."); return true; }
                if (lobby != null) for (Player p : onlineParticipants()) p.teleport(lobby);
                phase = Phase.PREPARATION; phaseEndsAt = System.currentTimeMillis() + PREP_SECONDS*1000;
                broadcast("§5§lDRAGON EGG FIGHT §8» §fVorbereitung gestartet! §ePvP in 90 Minuten.");
                saveState();
            }
            case "stop" -> {
                phase = Phase.IDLE; holder = null; holdStartedAt = 0; bossBar.setVisible(false); bossBar.removeAll();
                for (Player p : Bukkit.getOnlinePlayers()) removeEgg(p);
                broadcast("§cDragon Egg Fight wurde beendet."); saveState();
            }
            case "setegg" -> { if (!(sender instanceof Player p)) return true; eggSpawn = p.getLocation().getBlock().getLocation(); writeLocation("egg-spawn", eggSpawn); sender.sendMessage("§aEi-Spawn gesetzt."); }
            case "setlobby" -> { if (!(sender instanceof Player p)) return true; lobby = p.getLocation(); writeLocation("lobby", lobby); sender.sendMessage("§aLobby gesetzt."); }
            case "status" -> sender.sendMessage("§dPhase: §f"+phase+" §8| §dTeilnehmer: §f"+participants.size()+" §8| §dEi-Träger: §f"+(holder == null ? "niemand" : safeName(holder)));
            case "reload" -> { reloadConfig(); loadLocations(); sender.sendMessage("§aKonfiguration neu geladen."); }
            default -> { return help(sender); }
        }
        return true;
    }
    private boolean help(CommandSender s) {
        s.sendMessage("§5DragonEggFight §8» §f/dragonegg join, leave");
        s.sendMessage("§a§lClan §8» §f/clan set <spieler> <clan>");
        if (s.hasPermission("dragonegg.admin")) s.sendMessage("§7/dragonegg start|stop|setegg|setlobby|status|reload");
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s, Command c, String a, String[] args) {
        if (c.getName().equalsIgnoreCase("clan")) {
            if (args.length == 1) return List.of("set");
            if (args.length == 2) return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(n -> n.toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))).toList();
            return List.of("POISN", "POI$N");
        }
        if (args.length != 1) return List.of();
        List<String> options = new ArrayList<>(List.of("join","leave"));
        if (s.hasPermission("dragonegg.admin")) options.addAll(List.of("start","stop","setegg","setlobby","status","reload"));
        return options.stream().filter(x -> x.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
    }
}