# Source review and integration scope

BaranAC is a new Fabric server-side distribution, not a byte-for-byte merger of every uploaded archive.

## Integrated engine

- **GrimAC Fabric** is the detection engine in this build. The build obtains the official stable Fabric artifact specifically for Minecraft 1.21.4 from Modrinth, checks its SHA-512 against the published metadata, and embeds it as a nested Fabric mod.
- **BaranAC** contributes the Fabric entrypoint, operator status/reload commands, config file, and a supplementary alert-only attack-rate monitor.

## Sources not copied into the Fabric runtime

The submitted LightSirius, Vulcan, BloodAC, AxyronAC, Matrix deobfuscation, Spartan, Ocean and MLSAC inputs use Bukkit/Spigot/Paper interfaces or are compiled plugin binaries, or did not include a clear redistribution license. They were not copied into the distributable JAR. Ocean is a freeze/screenshare administration plugin rather than an anti-cheat detection engine. The Matrix archive is deobfuscated code; its inclusion would require a clear redistribution basis and a compatible Fabric implementation.

Themis, NCP, LightAntiCheat, FoxAddition, TotemGuard, StoneAC and other linked projects were treated as references for later evaluation, not as permission to repackage their code. Their platform APIs, licenses and server-version assumptions must be checked individually before any code is reused.

## Compatibility boundary

This initial BaranAC build targets the **Minecraft 1.21.4 Fabric server runtime**. ViaVersion/ViaFabric protocol translation does not convert the server mod's compiled Minecraft API to every other server version. Other server runtimes need corresponding builds and tests. The wide client-version support advertised by GrimAC is not a claim that this BaranAC artifact runs on every Minecraft server version.
