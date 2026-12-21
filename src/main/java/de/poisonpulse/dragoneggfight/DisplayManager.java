package de.poisonpulse.dragoneggfight;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import java.util.UUID;

public final class DisplayManager {
    private final BossBar bossBar = Bukkit.createBossBar("§5§lDRAGON EGG FIGHT", BarColor.PURPLE, BarStyle.SOLID);
    public DisplayManager(DragonEggFightPlugin plugin) { bossBar.setVisible(false); }
    public void preparation(Player player, long seconds) { player.sendActionBar(Component.text("§ePvP startet in §6" + format(seconds))); }
    public void update(EventManager event) {
        boolean active = event.isEndFight();
        bossBar.setVisible(active);
        if (active) {
            UUID holder = event.holder();
            bossBar.setTitle("§5§lDRAGON EGG §8| §d" + event.holderName() + " §8| §f" + event.holdRemaining() + "s");
            bossBar.setProgress(holder == null ? 1.0 : Math.max(0.0, Math.min(1.0, event.holdRemaining() / 60.0)));
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (active && event.isParticipant(player) && player.getWorld().getEnvironment() == org.bukkit.World.Environment.THE_END)
                bossBar.addPlayer(player);
            else bossBar.removePlayer(player);
            if (event.isParticipant(player)) updateSidebar(player, event);
        }
    }
    private void updateSidebar(Player player, EventManager event) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective objective = board.registerNewObjective("dragonfight", "dummy", "§5§lPOISN | DRAGON EGG");
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        objective.getScore("§8§m----------------").setScore(6);
        objective.getScore("§7Status: §f" + event.phaseLabel()).setScore(5);
        objective.getScore("§7Teilnehmer: §f" + event.participantCount()).setScore(4);
        if (event.isEndFight()) {
            objective.getScore("§7Im End: §d" + event.endPlayerCount()).setScore(3);
            objective.getScore("§7Ei: §f" + event.holderName()).setScore(2);
            if (event.holder() != null) objective.getScore("§7Sieg in: §d" + event.holdRemaining() + "s").setScore(1);
        } else if (event.isPreparation()) objective.getScore("§7PvP in: §e" + format(event.preparationRemaining())).setScore(3);
        objective.getScore("§5play.poisonpulse.de").setScore(0);
        player.setScoreboard(board);
    }
    public void showWinner(Player winner) {
        hide();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendTitle("§d§lSIEGER!", "§f" + winner.getName() + " hat gewonnen!", 10, 80, 20);
            if (player.getWorld().equals(winner.getWorld())) {
                org.bukkit.entity.Firework firework = player.getWorld().spawn(player.getLocation().add(0, 1, 0), org.bukkit.entity.Firework.class);
                org.bukkit.inventory.meta.FireworkMeta meta = firework.getFireworkMeta();
                meta.addEffect(org.bukkit.FireworkEffect.builder().withColor(org.bukkit.Color.PURPLE, org.bukkit.Color.LIME, org.bukkit.Color.WHITE)
                        .with(org.bukkit.FireworkEffect.Type.BALL_LARGE).trail(true).flicker(true).build());
                meta.setPower(1); firework.setFireworkMeta(meta);
            }
        }
    }
    public void hide() { bossBar.setVisible(false); bossBar.removeAll(); }
    public void shutdown() { hide(); }
    private String format(long s) { return String.format("%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60); }
}