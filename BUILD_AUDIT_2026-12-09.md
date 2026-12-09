# BaranAC packaging and Mixin audit — 2026-12-09

## Scope

This audit checks the BaranAC 0.1.0-alpha.31 release JAR and the matching repository source at commit `bdde6418e560ba7c4760869b862d3f636968b788b1c64d3fc2e00c10e7a381f4`. It distinguishes verified packaging facts from compatibility risks that still need a live dedicated-server test.

## Findings and remediation in alpha.32

### 1. Fabric API was being embedded unnecessarily

**Verified:** the alpha.31 outer JAR contained `META-INF/jars/fabric-api-0.119.4+1.21.4.jar` (2,149,128 bytes). The aggregate API JAR contained 47 module JARs. Ten child modules were explicitly marked `environment: client`; two had no explicit environment marker, and the remaining modules were universal. So the broad concern about carrying client-environment modules was real, but not every named module in the critique was client-only.

The outer `fabric.mod.json` declared that aggregate as a nested JAR and did not declare Fabric API as an external dependency. If the server already installs Fabric API, this creates a duplicate-mod-ID/version-selection risk. Fabric Loader treats mod IDs as identities rather than loading two independent copies of the same mod.

**Fixed in alpha.32:** removed the Fabric API `include` declaration while retaining `modImplementation` for compilation/remapping. Added `fabric-api: >=0.119.4` as a runtime dependency. The outer BaranAC JAR is now expected to contain only the nested GrimAC provider. Fabric API must be installed separately on the server.

The critique's suggestion to replace `modImplementation` with plain Gradle `implementation` is not the appropriate Fabric Loom fix: `modImplementation` is retained for a mod dependency used at compile/remap time; the nested packaging was caused by the separate Loom `include` declaration.

### 2. GrimAC provenance and license visibility

**Verified:** the alpha.31 JAR contained the nested `grimac-fabric.jar`; the pinned Modrinth release identifies GrimAC `2.3.75-2771209`, version ID `ChA1smDc`, and the upstream release metadata identifies GPL-3.0-or-later. The upstream project source commit corresponding to the pinned release was resolved as `27712090a6fee4bb9a7411b46b4c28e3dff62854`.

The alpha.31 outer JAR had BaranAC's `LICENSE_BaranAC`, but did not have a separate GrimAC license path or precise source-commit notice. That was a provenance/notice weakness; this audit does not make a legal finding that the prior distribution was unlawful.

**Fixed in alpha.32:** the JAR gets a separate `META-INF/licenses/LICENSE_GrimAC` notice and exact source-commit metadata. The GitHub release workflow downloads and attaches the exact upstream GrimAC source snapshot. BaranAC's source JAR and GrimAC's upstream source archive are separate artifacts.

### 3. Mixin/refmap and client/server boundary

**Verified in alpha.31:** `fabric.mod.json` declares `environment: server`; the common mixin list contains only the server-side mixins and no client-named mixin. The generated `BaranAC-refmap.json` exists and has entries mapping the Minecraft 1.21.4 Yarn targets for `ChunkData`, `ChunkSection`, `ServerCommonNetworkHandler`, `ServerPlayNetworkHandler` and `ServerPlayerEntity` to intermediary names.

The reviewed BaranAC source did not contain `@Overwrite`. This directly contradicts the claim that the current BaranAC source uses aggressive `@Overwrite` hooks.

### 4. BaranAC and GrimAC Mixin overlap

**Verified:** both projects have a Mixin targeting the `ServerPlayerEntity` class. Their reviewed targets are different methods: BaranAC observes the player `attack` method; the pinned GrimAC intermediary Mixin uses a different ServerPlayerEntity method. The examined sources do not show two injections at the same method/injection point. This does not guarantee compatibility with every other server mod, but there is no evidence from this specific overlap alone that the two mixins reorder packet handling or cause false kicks.

**Fixed/improved in alpha.32:** the BaranAC Anti-Xray palette call site changes from Mixin `@Redirect` to MixinExtras `@WrapOperation`. This retains the original invocation chain and is generally more composable with other wrappers. Other injection points remain explicit and should still be tested in the target modpack.

## Alpha.32 release checks

The Gradle release-verification task now checks:
- server-only mod metadata;
- an external Fabric API dependency and absence of the nested Fabric API aggregate;
- presence of the pinned GrimAC provider;
- separate GrimAC license and third-party notices;
- presence of the generated refmap and the Minecraft 1.21.4 ChunkSection palette mappings;
- no client-named mixin in the common server mixin list;
- no `@Overwrite` annotation in BaranAC Java sources.

The release workflow also downloads and publishes the exact GrimAC upstream source archive for the pinned commit.

## Remaining validation limits

CI can validate Java compilation, unit tests, metadata, source provenance and ZIP/JAR structure. It cannot prove:
- successful startup on the user's exact Fabric server and modpack;
- compatibility with every Lithium/FerriteCore/optimization mixin combination;
- packet correctness under real chunk streaming, chunk borders, dimension changes and disconnects;
- absence of every Anti-Xray false positive or X-ray bypass;
- live server MSPT impact.

The alpha.32 artifact must therefore be tested on a staging server before production use. Automatic punishment remains off by default.
