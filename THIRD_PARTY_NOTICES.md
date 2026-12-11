# Third-party notices

## BaranAC

- Project: BaranAC
- License: GPL-3.0-only
- Source: https://github.com/brnxbaranggpubg-ux/baranAC

## GrimAC Fabric provider

- Component: GrimAC Fabric 2.3.75-2771209
- Modrinth version ID: `ChA1smDc`
- Embedded Fabric metadata license: `GPL-3.0`
- Exact upstream source commit: `27712090a6fee4bb9a7411b46b4c28e3dff62854`
- Source: https://github.com/GrimAnticheat/Grim/tree/27712090a6fee4bb9a7411b46b4c28e3dff62854
- Release source archive: `GrimAC-2.3.75-2771209-source.zip`
- Outer JAR license notice: `META-INF/licenses/LICENSE_GrimAC`
- Provenance: `META-INF/baranac/grim-version.txt`

GrimAC is the bundled third-party movement/simulation provider. BaranAC does not claim authorship of the upstream GrimAC code.

## PacketEvents Fabric

- Component: PacketEvents Fabric 2.14.1+addb80e-SNAPSHOT
- Embedded Fabric metadata license: `GPL-3.0`
- Exact upstream source commit: `addb80e313880cf58fb0c1a32bb8062996166796`
- Source: https://github.com/GrimAnticheat/packetevents/tree/addb80e313880cf58fb0c1a32bb8062996166796
- Release source archive: `PacketEvents-2.14.1-addb80e-source.zip`
- Outer JAR license notice: `META-INF/licenses/LICENSE_PacketEvents`
- Provenance: `META-INF/baranac/packetevents-version.txt`

PacketEvents is nested inside the GrimAC Fabric aggregator and is a separate GPL-3.0 component. Its source snapshot is published separately from the GrimAC source snapshot.

## Conditional Mixin

- Component: Conditional Mixin Fabric 0.6.4
- Embedded Fabric metadata license: `LGPL-3.0-only`
- Exact upstream source commit: `654fe54ef3bb47d7cc2a0d2769cbe255d3119f63`
- Source: https://github.com/Fallen-Breath/conditional-mixin/tree/654fe54ef3bb47d7cc2a0d2769cbe255d3119f63
- Release source archive: `Conditional-Mixin-0.6.4-source.zip`
- Outer JAR license notice: `META-INF/licenses/LICENSE_ConditionalMixin`
- Provenance: `META-INF/baranac/conditional-mixin-version.txt`

The bundled Conditional Mixin JAR also carries its own `LICENSE_conditional-mixin` entry. The outer BaranAC artifact includes a separate copy of the exact LGPL-3.0 license text.

## Cloud Fabric

- Component: Cloud Fabric 2.0.0-beta.15
- Embedded Fabric metadata license: `MIT`
- Source project: https://github.com/Incendo/cloud
- Outer JAR license notice: `META-INF/licenses/LICENSE_Cloud`
- Provenance: `META-INF/baranac/cloud-version.txt`

This Cloud Fabric module is part of the GrimAC nested dependency tree. Its embedded Fabric metadata requires Minecraft `>=1.21.11` and Fabric Loader `>=0.18.2`, so it is not loaded for this BaranAC build's Minecraft 1.21.4 / Loader 0.16.10 target. GrimAC catches the missing optional Cloud command bridge and disables only Grim's own commands; BaranAC commands and Grim's movement/packet provider are separate.

## Fabric API

- Component: Fabric API `0.119.4+1.21.4` (compile-time API baseline)
- License: Apache-2.0
- Source: https://github.com/FabricMC/fabric
- Runtime distribution: **bundled** inside the BaranAC release JAR at `META-INF/jars/fabric-api-0.119.4+1.21.4.jar` as a Jar-in-Jar aggregate. Fabric Loader resolves its nested API modules; a separate Fabric API installation is not required. The outer BaranAC metadata retains the minimum runtime dependency `>=0.119.4`.

## Additional nested libraries

The GrimAC and PacketEvents aggregators also contain third-party library modules such as HikariCP, Adventure, Examination, Cloud submodules, GeAnTyRef, SLF4J, SnakeYAML, LMAX Disruptor, Configuralize, Dynamics, Fluent and JSON.simple. Generated nested Fabric metadata does not expose a uniform license field for every generated library mod. The release preserves the upstream nested JARs and their embedded license files where present; this list is an inventory, not a claim that every transitive library's separate notice/source package has been exhaustively audited. Refer to the individual upstream projects and Maven POM metadata before redistributing any extracted component separately.

## Scope

Projects screened in `SOURCES_REVIEW.md` and `AC_AUDIT_2026-12-08.md` are not copied wholesale into BaranAC unless explicitly listed above. Their platform-specific code, assets and binaries are not presented as BaranAC-native code.
