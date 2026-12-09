# BaranAC nested dependency audit — 2026-12-09

## Artifact scope

Inspected the exact `BaranAC-0.1.0-alpha.32.jar` output from successful main CI run #74, including its nested GrimAC Fabric archive and recursive Jar-in-Jar modules. Alpha.33 adds release-time checks for this tree and source/license provenance for the main redistributable components.

Target runtime: Minecraft Java 1.21.4, Fabric Loader 0.16.10, Java 21.

## Outer BaranAC archive

The outer BaranAC artifact has:
- `fabric.mod.json` with `environment: server`;
- external runtime dependency `fabric-api >=0.119.4`;
- exactly one nested provider: `META-INF/jars/grimac-fabric.jar`;
- no nested Fabric API aggregate JAR;
- BaranAC Mixin configuration and generated `BaranAC-refmap.json`;
- separate license and provenance notices.

Fabric API is retained as a `modImplementation` compile/remap dependency, but the Loom `include` directive was removed. Install a Minecraft 1.21.4-compatible Fabric API build separately on the server.

## Nested dependency tree verified from the actual JARs

### GrimAC Fabric

- Modrinth version ID: `ChA1smDc`
- Version: `2.3.75-2771209`
- Fabric metadata license: `GPL-3.0`
- Source commit: `27712090a6fee4bb9a7411b46b4c28e3dff62854`
- Source: https://github.com/GrimAnticheat/Grim/tree/27712090a6fee4bb9a7411b46b4c28e3dff62854
- Release artifact: `GrimAC-2.3.75-2771209-source.zip`
- Separate notice: `META-INF/licenses/LICENSE_GrimAC`

The Modrinth version file is SHA-512 verified during the Gradle build. The generated `grim-version.txt` now records the license declared by the actual embedded Fabric metadata rather than inferring it from a marketplace string.

### PacketEvents Fabric

- Version: `2.14.1+addb80e-SNAPSHOT`
- Fabric metadata license: `GPL-3.0`
- Source commit: `addb80e313880cf58fb0c1a32bb8062996166796`
- Source: https://github.com/GrimAnticheat/packetevents/tree/addb80e313880cf58fb0c1a32bb8062996166796
- Release artifact: `PacketEvents-2.14.1-addb80e-source.zip`
- Separate notice: `META-INF/licenses/LICENSE_PacketEvents`

PacketEvents is nested inside the GrimAC aggregator. The selected compatibility module for Minecraft 1.21.4 is `packetevents-fabric-mc1211`, whose metadata supports Minecraft `>=1.20.5 <26`. Its version-specific module declares no Mixin list. The shared `packetevents.mixins.json` exists but has no common, client or server mixin entries.

### Conditional Mixin

- Version: `0.6.4`
- Fabric metadata license: `LGPL-3.0-only`
- Source commit: `654fe54ef3bb47d7cc2a0d2769cbe255d3119f63`
- Source: https://github.com/Fallen-Breath/conditional-mixin/tree/654fe54ef3bb47d7cc2a0d2769cbe255d3119f63
- Release artifact: `Conditional-Mixin-0.6.4-source.zip`
- Separate notice: `META-INF/licenses/LICENSE_ConditionalMixin`
- Embedded license entry: `LICENSE_conditional-mixin`

Conditional Mixin is nested inside PacketEvents and is not copied into BaranAC as original code.

### Cloud Fabric

- Version: `2.0.0-beta.15`
- Fabric metadata license: `MIT`
- Source project: https://github.com/Incendo/cloud
- Separate notice: `META-INF/licenses/LICENSE_Cloud`

The exact bundled Cloud Fabric metadata requires Minecraft `>=1.21.11` and Fabric Loader `>=0.18.2`, so it is incompatible with BaranAC's 1.21.4 / Loader 0.16.10 baseline and is not activated there. GrimAC catches the missing optional Cloud classes while setting up its command bridge and substitutes a no-op Grim command service. This does **not** disable Grim's movement/packet provider or BaranAC's own command tree. The Cloud MIT notice is included; an exact version-matched Cloud source snapshot is not attached in this release.

## Other nested library modules

The inspected GrimAC and PacketEvents archives also contain library JARs such as HikariCP, Adventure, Examination, GeAnTyRef, SLF4J, SnakeYAML, LMAX Disruptor, Configuralize, Dynamics, Fluent, JSON.simple and Cloud submodules. Some preserve their own license resources; many generated Fabric mod descriptors omit a `license` property. The current notice file records the main direct redistributable components above and explicitly avoids claiming that every transitive library's license/provenance has been exhaustively audited. Before extracting and redistributing any of those individual library binaries separately, check their own embedded notices and Maven POM/license metadata.

## Alpha.33 build-time enforcement

The Gradle verifier inspects the actual nested ZIP/JAR bytes and requires:
- exactly one outer nested JAR, the pinned GrimAC provider;
- no nested Fabric API aggregate and a declared external Fabric API dependency;
- the embedded GrimAC ID, version and GPL-3.0 metadata;
- the PacketEvents aggregator ID, version and GPL-3.0 metadata;
- the Conditional Mixin ID, version and LGPL-3.0-only metadata plus its embedded license file;
- the Cloud Fabric ID, version, MIT license and target-version requirements;
- the PacketEvents intermediary aggregator's empty shared Mixin configuration;
- the Minecraft 1.21.4-selected PacketEvents `mc1211` module, version and supported protocol range, with no module-specific Mixin list;
- separate outer license notices and provenance text files;
- the 1.21.4 BaranAC Mixin refmap and server-side mod metadata.

The GitHub workflow downloads and ZIP-tests the exact GrimAC, PacketEvents and Conditional Mixin source commits, then includes those source archives in the release.

## Limits

These checks establish archive structure, metadata, source references and declared compatibility ranges. They do not prove that the entire modpack starts successfully or that every Mixin interaction is compatible at runtime. Live server startup, player respawn, chunk streaming, block update, movement and reconnect tests remain necessary.
