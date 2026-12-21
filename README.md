# DragonEggFight

Automatisches POISN-Drachenei-Event für Minecraft Paper.

## Voraussetzungen

### Server
- Minecraft-Server auf **Paper 26.4.1** (passende Paper-Version).
- **Java 25** als Server-Runtime.
- Eine Overworld, ein Nether und ein End mit den Standardnamen:
  - `world`
  - `world_nether`
  - `world_the_end`

### Build-Umgebung
- JDK 25
- Gradle Wrapper des Projekts (`./gradlew` bzw. unter Windows `gradlew.bat`)
- Internetzugang beim ersten Build, damit Gradle Paper API und Plugins laden kann.

### Benötigte zusätzliche Plugins
**Keine.** DragonEggFight verwendet Paper/Bukkit-APIs und benötigt keine externen Plugins. Andere Plugins für Permissions, Chat oder Scoreboards sind optional; mögliche Konflikte mit Scoreboard-/Nametag-Plugins sollten auf dem Testserver geprüft werden.

## Installation

1. Lade das gebaute `DragonEggFight-*.jar` aus dem GitHub-Actions-Artefakt **DragonEggFight** herunter.
2. Kopiere die JAR in den Ordner `plugins/` deines Paper-Servers.
3. Starte den Server neu.
4. Prüfe die Konsole auf eine erfolgreiche Aktivierung von DragonEggFight.
5. Die Datei `plugins/DragonEggFight/config.yml` wird beim ersten Start angelegt.

Nicht gleichzeitig mehrere Versionen des Plugins im `plugins`-Ordner liegen lassen.

## Build aus dem Quellcode

Linux/macOS:

```bash
./gradlew clean build
```

Windows:

```bat
gradlew.bat clean build
```

Das JAR liegt anschließend unter:

```
build/libs/
```

Der GitHub-Actions-Workflow baut das Projekt mit Java 25. Die Builds und herunterladbaren Artefakte findest du unter [Actions](../../actions).

## Standard-Konfiguration

Die ausgelieferte `config.yml` verwendet:

| Einstellung | Standardwert | Bedeutung |
|---|---:|---|
| `overworld` | `world` | Welt für die Vorbereitung |
| `nether-world` | `world_nether` | Nether |
| `end-world` | `world_the_end` | End |
| `world-border.center-x` | `0` | Weltgrenzen-Mittelpunkt X |
| `world-border.center-z` | `0` | Weltgrenzen-Mittelpunkt Z |
| `world-border.size` | `3000` | Durchmesser der Weltgrenze |
| `spawn.x` | `0.5` | Standard-X für automatische Spawnpunkte |
| `spawn.z` | `0.5` | Standard-Z für automatische Spawnpunkte |

Die Weltgrenze wird auf Overworld, Nether und End angewendet. Lobby-Spawn und Ei-Spawn werden beim ersten Start automatisch nahe den höchsten Blöcken bei X/Z 0 ermittelt. Eigene Positionen können anschließend mit den Admin-Befehlen gespeichert werden.

Nach Änderungen an der Konfiguration: `/dragonegg reload`. Für Änderungen an Welt-/Spawn-Einstellungen ist ein anschließender Neustart empfehlenswert.

## Event-Ablauf

1. Ein Admin startet das Event mit `/dragonegg start`.
2. Die 90-minütige Vorbereitungsphase beginnt. PvP zwischen Spielern ist in dieser Phase deaktiviert.
3. Teilnehmer werden in die Lobby-/Overworld-Phase geführt und können farmen sowie Ausrüstung herstellen.
4. Nach Ablauf der Vorbereitung beginnt die End-Phase und Teilnehmer werden in den End teleportiert.
5. Das Event-Ziel ist das Drachenei am konfigurierten Ei-Spawn.
6. Ein Spieler kann das Ei per Rechtsklick aufnehmen, sofern die 20-Block-Abstandsregel erfüllt ist.
7. Der Träger muss das Ei 60 Sekunden ununterbrochen halten, um zu gewinnen.
8. Stirbt der Träger oder wird das Event-Ei zurückgesetzt, beginnt der Haltefortschritt erneut.

## Befehle

### Spieler

| Befehl | Funktion |
|---|---|
| `/dragonegg help` | Hilfe anzeigen |
| `/dragonegg join` | Event beitreten |
| `/dragonegg leave` | Event verlassen |
| `/dragonegg status` | Eventstatus anzeigen |

Aliase für `/dragonegg`: `/def`, `/eggfight`.

### Admin

| Befehl | Funktion |
|---|---|
| `/dragonegg start` | Vorbereitungsphase starten |
| `/dragonegg stop` | Event beenden |
| `/dragonegg setlobby` | Lobby-Spawn an der eigenen Position in der Overworld speichern |
| `/dragonegg setegg` | Ei-Spawn an der eigenen Position im End speichern |
| `/dragonegg reload` | Konfiguration neu laden |
| `/clan set <spieler> <tag>` | Clan-Tag für einen online Spieler setzen |
| `/clan remove <spieler>` | Clan-Tag entfernen |

Admin-Befehle benötigen die Permission `dragonegg.admin`. Diese ist standardmäßig **OP**.

Clan-Tags sind 1–12 Zeichen lang und dürfen Buchstaben, Zahlen sowie `_`, `$` und `-` enthalten. Beispiele: `POISN`, `POI$N`.

## Empfohlene Einrichtung vor dem Event

1. Stelle sicher, dass alle drei Welten geladen sind und die Namen mit der Konfiguration übereinstimmen.
2. Setze dich an den gewünschten Lobby-Ort in der Overworld und führe `/dragonegg setlobby` aus.
3. Gehe im End zum gewünschten Ei-Spawn und führe `/dragonegg setegg` aus.
4. Prüfe die Weltgrenzen und sichere die Welt.
5. Teste mit mindestens zwei Spielern:
   - Beitritt und Verlassen
   - Ei-Aufnahme und 20-Block-Regel
   - Tod und Respawn des Trägers
   - Disconnect und Rejoin
   - Serverneustart während des Events
   - vollständiger 60-Sekunden-Sieg
6. Prüfe die Konsole und das Scoreboard auf Fehler sowie Konflikte mit anderen Plugins.

## Hinweise und Grenzen

- Das Plugin ist für Paper ausgelegt; auf Spigot oder modifizierten Server-Forks ist die Kompatibilität nicht garantiert.
- Es gibt keine zwingende Plugin-Abhängigkeit außer Paper selbst.
- Bei Plugins, die Scoreboards, Nametags oder Tablist-Darstellung verwalten, sind visuelle Überschneidungen möglich.
- Indirekte PvP-Wege (z. B. Feuer, Lava oder andere Umweltschäden) müssen in einem realen Mehrspieler-Test gezielt geprüft werden.
- Ein erfolgreicher CI-Build bestätigt die Kompilierung, ersetzt aber keinen Ingame-Test auf einem echten Paper-Server.
- Vor Updates ein Backup von Weltordnern und `plugins/DragonEggFight/config.yml` anlegen.

## Projektstruktur

Java-Quellcode: `src/main/java/de/poisonpulse/dragoneggfight/`

Plugin-Metadaten und Standardkonfiguration:
- `src/main/resources/plugin.yml`
- `src/main/resources/config.yml`

Build-Konfiguration:
- `build.gradle.kts`
- `gradle.properties`
- `settings.gradle.kts`

## Support / Fehler melden

Bei Problemen bitte folgende Informationen mitsenden:
- Serverversion und Paper-Build
- Java-Version (`java -version`)
- vollständige Fehlermeldung aus der Serverkonsole
- betroffener Befehl bzw. genaue Schritte zur Reproduktion
- aktuelle Plugin-Version
