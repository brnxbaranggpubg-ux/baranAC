# Source review and integration scope

## Integrated

- GrimAC Fabric is the primary anti-cheat engine. Its official artifact is selected for Minecraft 1.21.4 and SHA-512 checked at build time.
- Panda Anti-Exploit 1.0.2_1.21.4 is a pinned Fabric server-side add-on. Modrinth marks this exact version Alpha and CC0-1.0. It supplies supplementary combat reach, wall-hit, angle and interaction/packet exploit controls. Its artifact is SHA-512 checked before packaging.
- BaranAC adds operator tools, persistent staff-review counters, heuristic attack telemetry, an inert test marker and opt-in native server bans.

## Uploaded archives reviewed but not copied

- **VulcanSRC**: Bukkit/Paper plugin with PacketEvents; no clear redistribution license in the supplied archive.
- **Matrix Deobf**: Paper/Bukkit with ProtocolLib and deobfuscated class material; no clear redistribution license. It contains multiple combat, packet, movement, scaffold, fast-break and inventory check families, but it is not a Fabric module.
- **Spartan source**: Bukkit/Spigot-oriented classes including KillAura, HitReach, Velocity, FastClicks and FastBreak; no clear redistribution license was included in the archive.
- **BloodAC**: Paper API project with external service dependencies; no compatible Fabric adapter or clear redistribution terms supplied.
- **MLSAC binary**: compiled Paper plugin, not source for a Fabric port.
- **LightSirius archive**: older Spigot project with limited movement checks; its complete license/redistribution terms could not be established from the supplied RAR.
- **AxyronAC archive**: Bukkit/Paper-style project; the supplied RAR did not establish redistribution permission or Fabric compatibility.
- **Ocean archive**: freeze/screenshare administration plugin, not a detection engine.

## Other Modrinth projects

Fragments AntiCheat is a client-and-server mod-whitelist system and requires clients to install a matching component. It is not silently included in a server-only anti-cheat JAR. Defixus/PointZero and other ARR/proprietary projects are not repackaged without redistribution permission.

## Compatibility boundary

This BaranAC distribution targets the Minecraft 1.21.4 Fabric server runtime. ViaVersion protocol translation does not make one mod binary compatible with every server runtime. Separate builds and tests are required for other server versions.

## Detection policy

GrimAC and Panda enforce their own checks. BaranAC's locally written KillAura/AutoClicker heuristics only create staff-review signals; they do not prove cheating. Native auto-ban defaults to disabled and requires an explicit operator action to enable. The admin test marker is invulnerable and does not provide a combat/PvP practice system.
