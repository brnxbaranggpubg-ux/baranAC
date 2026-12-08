# BaranAC

BaranAC is a server-side Fabric anti-cheat distribution. The first build targets **Minecraft Java 1.21.4** and delivers one installable mod JAR.

## What is included

- **GrimAC Fabric** is embedded as a nested Fabric mod and provides the primary movement/combat simulation engine. The build downloads the stable GrimAC Fabric artifact that explicitly lists Minecraft 1.21.4 in its Modrinth metadata, then verifies its SHA-512 hash before packaging.
- **BaranAC administration layer** provides `/baranac status` and `/baranac reload` for operators.
- **CombatRate telemetry** counts server-received entity attack actions and reports unusually high rates to operators. This supplementary check is alert-only: it does not cancel attacks, kick, or ban. Review context before taking moderation action.
- Fabric API is nested in the release JAR. Fabric Loader is still required on the server.

## Install

1. Run a Fabric **1.21.4** dedicated server with Java 21 or newer.
2. Put `BaranAC-*.jar` in the server's `mods` folder.
3. Start the server. BaranAC creates `config/baranac.properties` on first launch.
4. As an operator, use `/baranac status` to check that the nested GrimAC mod was detected.

## Version support: important distinction

The initial artifact is compiled for a **1.21.4 server**. ViaFabric/ViaVersion can translate supported *client protocol versions* when installed and configured on the backend, but it does not make a 1.21.4 Fabric server mod compatible with every Minecraft server runtime. Supporting other server versions requires matching per-version builds and testing. This project will not claim universal server-version compatibility until those builds exist.

## Configuration

`config/baranac.properties`:

```properties
enabled=true
combat.max-attacks-per-second=28
alerts.cooldown-ms=5000
```

Threshold values are bounded to avoid invalid settings. The check is intentionally conservative and alert-only; it can produce false positives in unusual server conditions.

## Build

Requires JDK 21 and Gradle 8.12.1:

```bash
gradle --no-daemon clean build
```

The build resolves Fabric API and the Loom mappings for 1.21.4, fetches the compatible GrimAC Fabric artifact from Modrinth, verifies SHA-512, and creates `build/libs/BaranAC-0.1.0-alpha.1.jar`.

## Third-party components and licenses

- GrimAC: GPL-3.0-or-later, copyright its upstream contributors. Source: https://github.com/GrimAnticheat/Grim . The official upstream source and license are retained; BaranAC does not claim ownership of GrimAC.
- Fabric API: Apache-2.0. Source: https://github.com/FabricMC/fabric .
- BaranAC source code: GPL-3.0-only. See [LICENSE](LICENSE).

The supplied Vulcan, Matrix deobfuscation, Spartan, Ocean, LightSirius and other archives were not copied into this project: their platform targets and/or redistribution licenses could not be established as compatible with this Fabric distribution. Ocean is a screenshare/freeze administration plugin, not an anti-cheat detection engine.

## Security and moderation

Detection results are evidence for staff review, not proof of cheating. No automatic punishment is enabled by BaranAC's supplementary check.
