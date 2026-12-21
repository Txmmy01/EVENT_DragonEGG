package de.poisonpulse.dragoneggfight;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class DragonEggCommand implements CommandExecutor, TabCompleter {
    private final DragonEggFightPlugin plugin;
    private final EventManager event;
    private final WorldManager worlds;
    private final ClanManager clans;
    public DragonEggCommand(DragonEggFightPlugin plugin, EventManager event, WorldManager worlds, ClanManager clans) {
        this.plugin = plugin; this.event = event; this.worlds = worlds; this.clans = clans;
    }
    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("clan")) return clanCommand(sender, args);
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) return help(sender);
        try {
            switch (args[0].toLowerCase(Locale.ROOT)) {
                case "join" -> { if (!(sender instanceof Player p)) return fail(sender, "Nur ingame verfügbar."); event.addParticipant(p); sender.sendMessage("§aDu bist angemeldet."); }
                case "leave" -> { if (!(sender instanceof Player p)) return fail(sender, "Nur ingame verfügbar."); event.removeParticipant(p); sender.sendMessage("§eDu hast das Event verlassen."); }
                case "start" -> { if (!admin(sender)) return true; event.startEvent(); sender.sendMessage("§aEvent gestartet."); }
                case "stop" -> { if (!admin(sender)) return true; event.stopEvent(); }
                case "status" -> sender.sendMessage("§5Dragon Egg Fight §8| §fPhase: §d" + event.phaseLabel() + " §8| §fTeilnehmer: §d" + event.participantCount() + " §8| §fEiträger: §d" + event.holderName());
                case "setlobby" -> {
                    if (!admin(sender)) return true;
                    if (!(sender instanceof Player p)) return fail(sender, "Nur ingame verfügbar.");
                    if (p.getWorld().getEnvironment() != org.bukkit.World.Environment.NORMAL) return fail(sender, "Lobby muss in der Overworld gesetzt werden.");
                    worlds.setLobby(p.getLocation()); sender.sendMessage("§aLobby-Spawn gespeichert.");
                }
                case "setegg" -> {
                    if (!admin(sender)) return true;
                    if (!(sender instanceof Player p)) return fail(sender, "Nur ingame verfügbar.");
                    if (p.getWorld().getEnvironment() != org.bukkit.World.Environment.THE_END) return fail(sender, "Ei-Spawn muss im End gesetzt werden.");
                    worlds.setEggSpawn(p.getLocation()); sender.sendMessage("§aEi-Spawn gespeichert.");
                }
                case "reload" -> { if (!admin(sender)) return true; plugin.reloadConfig(); worlds.applyWorldSetup(); sender.sendMessage("§aKonfiguration neu geladen."); }
                default -> { return help(sender); }
            }
        } catch (IllegalStateException ex) { sender.sendMessage("§c" + ex.getMessage()); }
        return true;
    }
    private boolean clanCommand(CommandSender sender, String[] args) {
        if (!admin(sender)) return true;
        if (args.length < 2) { sender.sendMessage("§e/clan set <spieler> <tag> §7| §e/clan remove <spieler>"); return true; }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) return fail(sender, "Spieler nicht online.");
        if (args[0].equalsIgnoreCase("set")) {
            if (args.length != 3 || !clans.set(target, args[2])) return fail(sender, "Ungültiger Tag: 1–12 Zeichen A-Z, 0-9, _, $, -.");
            sender.sendMessage("§aClan-Tag gesetzt.");
        } else if (args[0].equalsIgnoreCase("remove")) { clans.remove(target); sender.sendMessage("§aClan-Tag entfernt."); }
        else return help(sender);
        return true;
    }
    private boolean help(CommandSender sender) {
        sender.sendMessage("§5§lDragon Egg Fight §8- §fHilfe");
        sender.sendMessage("§a/dragonegg join §7- Event beitreten");
        sender.sendMessage("§a/dragonegg leave §7- Event verlassen");
        sender.sendMessage("§a/dragonegg status §7- Eventstatus");
        sender.sendMessage("§a/dragonegg help §7- Befehlsübersicht");
        if (sender.hasPermission("dragonegg.admin")) {
            sender.sendMessage("§cAdmin-Befehle:");
            sender.sendMessage("§c/dragonegg start §7- 90-Minuten-Vorbereitung starten");
            sender.sendMessage("§c/dragonegg stop §7- Event beenden");
            sender.sendMessage("§c/dragonegg setlobby §7- Lobby-Spawn setzen");
            sender.sendMessage("§c/dragonegg setegg §7- Ei-Spawn im End setzen");
            sender.sendMessage("§c/dragonegg reload §7- config.yml neu laden");
            sender.sendMessage("§c/clan set <spieler> <tag> §7- Clan-Tag setzen");
            sender.sendMessage("§c/clan remove <spieler> §7- Clan-Tag entfernen");
        }
        return true;
    }
    private boolean admin(CommandSender sender) { if (sender.hasPermission("dragonegg.admin")) return true; sender.sendMessage("§cKeine Berechtigung."); return false; }
    private boolean fail(CommandSender sender, String message) { sender.sendMessage("§c" + message); return true; }
    @Override public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("clan")) {
            if (!sender.hasPermission("dragonegg.admin")) return List.of();
            if (args.length == 1) return starts(List.of("set", "remove"), args[0]);
            if (args.length == 2) return starts(Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[1]);
            if (args.length == 3 && args[0].equalsIgnoreCase("set")) return starts(List.of("POISN", "POI$N"), args[2]);
            return List.of();
        }
        if (args.length != 1) return List.of();
        List<String> values = new ArrayList<>(List.of("help", "join", "leave", "status"));
        if (sender.hasPermission("dragonegg.admin")) values.addAll(List.of("start", "stop", "setegg", "setlobby", "reload"));
        return starts(values, args[0]);
    }
    private List<String> starts(List<String> values, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        return values.stream().filter(v -> v.toLowerCase(Locale.ROOT).startsWith(p)).toList();
    }
}