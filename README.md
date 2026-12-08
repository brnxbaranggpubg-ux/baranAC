# BaranAC

BaranAC is a server-side Fabric anti-cheat distribution. The current alpha targets **Minecraft Java 1.21.4**, Java 21+, and Fabric Loader. It packages GrimAC, Panda Anti-Exploit and Fabric API into one installable BaranAC JAR.

## Included engines

- **GrimAC Fabric**: primary movement simulation engine. The compatible official Fabric artifact is downloaded during build and verified against its published SHA-512.
- **Panda Anti-Exploit 1.0.2_1.21.4**: pinned Modrinth Fabric server-side add-on for combat reach, wall-hit and hit-angle validation plus entity/interaction/packet exploit protections. This exact 1.21.4 file is an **Alpha** release and is published under CC0-1.0. Build downloads Modrinth version ID `mlIuYgS3` and verifies SHA-512 before packaging.
- **BaranAC telemetry**: supplementary attack-rate/timing and suspicious rapid-target-switch signals for KillAura and AutoClicker review. These are heuristic alerts, not proof of cheating.
- Fabric API is nested. Fabric Loader is still required on the server.

## Important Grim/Panda configuration

Panda's Modrinth documentation warns about overlap with Grim's block placement and breaking checks. Review the Panda documentation before enabling overlapping checks. The build does **not** overwrite the server's Grim configuration automatically.

## Admin menu and commands

Use `/baranac menu` to open the server-side inventory menu. Operator-only menu actions include:

- Create a test NPC (armor stand target).
- Spawn and clear unarmed vanilla-AI practice mobs.
- Give a defensive/food practice kit.
- Set arena corners, create an arena, and inspect its bounds.
- Toggle the optional automatic-ban threshold.
- Inspect the most recently flagged player.

Commands:

- `/baranac status`, `/baranac reload`, `/baranac menu`
- `/baranac inspect <player>`: teleports the operator to an online player and opens the review menu.
- `/baranac punish <player> <reason>`, `/baranac unban <player>`
- `/baranac autoban on|off`
- `/baranac npc spawn`, `/baranac bot spawn|clear`, `/baranac kit practice`
- `/baranac arena pos1|pos2|create|remove|info`

### Staff alerts

A flagged player produces an operator-only message with a persistent counter, for example:

`[BaranAC] player KillAura modülü şüphesi 1X — incelemek için tıkla`

The clickable text runs `/baranac inspect <player>`, which teleports the operator to that player and opens the review/ban panel.

### Punishments

Manual ban and pardon commands use the server's native ban list. Automatic banning defaults to **off**. It can be enabled using `/baranac autoban on` or the management menu. The default threshold is 14 total recorded signals and can be changed in `config/baranac.properties`. Because heuristic detections can be false positives, review evidence before enabling automatic punishments.

### Arena

Set both corners while standing in the same dimension, then use `/baranac arena create`. By default, the arena is only a saved region; normal PvP outside remains unchanged. To restrict player-versus-player damage to players inside the configured arena, set:

```properties
arena.restrict-pvp-outside=true
```

This switch defaults to false. It is not a world-border or region-protection plugin.

## Configuration

`config/baranac.properties` is created on first start:

```properties
enabled=true
combat.max-attacks-per-second=28
alerts.cooldown-ms=5000
punishment.auto-ban=false
punishment.auto-ban-violations=14
arena.restrict-pvp-outside=false
```

Violation totals and a timestamped review log are stored under `config/baranac/`.

## Version support

This initial artifact is compiled for a **1.21.4 Fabric server runtime**. ViaVersion/ViaFabric protocol translation does not convert the server mod's compiled Minecraft API to every other server version. Other server runtimes need corresponding builds and tests. Client protocol support is not the same as server-runtime compatibility.

## Build

Requires JDK 21 and Gradle 8.12.1:

```bash
gradle --no-daemon clean build
```

The build pins and verifies the compatible GrimAC and Panda Anti-Exploit artifacts and creates `build/libs/BaranAC-0.1.0-alpha.11.jar`.

## Sources not repackaged

The uploaded Vulcan, Matrix deobfuscation, Spartan, BloodAC, MLSAC, LightSirius, AxyronAC and Ocean sources were reviewed. Those archives are built around Paper/Spigot/Bukkit APIs or compiled plugin binaries, and redistribution rights were not established for several of them. They were not copied into the Fabric JAR. Ocean is a freeze/screenshare administration tool, not an anti-cheat detection engine.

Fragments AntiCheat is an optional client-and-server mod whitelist system, not a server-only add-on; it requires players to install the client component. Defixus/PointZero and other ARR/proprietary modules are not repackaged.

## License and attribution

- BaranAC integration code: GPL-3.0-only.
- GrimAC: GPL-3.0; source and notices: https://github.com/GrimAnticheat/Grim
- Panda Anti-Exploit 1.0.2_1.21.4: CC0-1.0; exact release: https://modrinth.com/mod/panda-anti-exploit/version/1.0.2_1.21.4
- Fabric API: Apache-2.0; source: https://github.com/FabricMC/fabric

No live dedicated-server runtime test has been claimed. GitHub Actions verifies compilation and packaging; an actual server/plugin interaction test is still required.
