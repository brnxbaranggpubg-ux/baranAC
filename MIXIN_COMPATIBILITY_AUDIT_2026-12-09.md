# BaranAC Mixin compatibility audit — 2026-12-09

## Scope and artifact examined

This audit examines the exact BaranAC 0.1.0-alpha.32 binary from CI run #74, its matching source JAR, and the exact nested GrimAC source commit `27712090a6fee4bb9a7411b46b4c28e3dff62854`. The follow-up alpha.33 build adds nested dependency provenance checks and publishes source snapshots for the additional GPL/LGPL components discovered inside GrimAC.

Target: Minecraft Java 1.21.4, Fabric Loader 0.16.10, Java 21.

## BaranAC Mixin inventory

The common Mixin configuration is declared by `baranac.mixins.json`; `fabric.mod.json` sets `environment: server`. No client-side Mixin package is declared.

| Target | BaranAC injection/access | Purpose |
|---|---|---|
| `ChunkData` | `writeSections` via MixinExtras `@WrapMethod`; constructor `TAIL` | Scope chunk context and remove hidden block-entity data |
| `ChunkSection` | `toPacket` `HEAD`; block-state `PalettedContainer.writePacket` via `@WrapOperation` | Apply section-level Anti-Xray masking while preserving the original invocation chain |
| `ChunkData$BlockEntityData` | Shadows `localXz` and `y` | Read block-entity coordinates for packet filtering |
| `ServerCommonNetworkHandler` | `sendPacket` `HEAD`, cancellable | Filter hidden block, block-entity and chunk-delta updates |
| `ServerPlayNetworkHandler` | `onPlayerMove` `TAIL`; accessor for player | Record movement/rotation telemetry and obtain packet recipient |
| `ServerPlayerEntity` | `attack` `TAIL` | Record server-processed attack telemetry |
| GrimAC `Check` | `alert(Supplier)` `HEAD`, `@Pseudo`, `remap=false` | Forward Grim's recorded per-check violation into BaranAC's shared evidence bus |

The source contains no `@Overwrite` annotation. The generated `BaranAC-refmap.json` has the 1.21.4 Yarn-to-intermediary entries for the ChunkData, ChunkSection, ServerCommonNetworkHandler, ServerPlayNetworkHandler and ServerPlayerEntity targets.

## GrimAC active 1.21.4 Mixin inventory

The loaded GrimAC intermediary Mixin configuration contains six mixin classes:

- `CommandSourceStack`: soft-implements Grim's sender interface.
- `LevelChunk`: soft-implements Grim's chunk interface.
- `Level`: soft-implements Grim's world interface.
- `MinecraftServer`: soft-implements Grim's server interface.
- `Entity`: soft-implements Grim's entity interface.
- `ServerPlayer`: soft-implements Grim's player interface and injects at `restoreFrom` `TAIL` to rebind Grim's cached player object after respawn.

**Verified overlap:** GrimAC and BaranAC both target `ServerPlayerEntity`, but Grim's injection is into `restoreFrom`; BaranAC's is into `attack`. These are different methods. No duplicate injection into the same ServerPlayerEntity method was found in the pinned source.

The `GrimCheckFlagMixin` is an intentional bridge into Grim's own `Check.alert(Supplier)`; it does not overwrite that method. Grim calls this method after its own `recordFlag` accepted the violation, before its alert/command dispatch path finishes. BaranAC uses it as a signal source rather than replacing Grim's violation decision.

## PacketEvents and other nested Mixin surfaces

PacketEvents Fabric 2.14.1+addb80e-SNAPSHOT is nested inside GrimAC. For Minecraft 1.21.4, its intermediary aggregator selects the `mc1211` compatibility module. In the inspected artifact:
- the shared `packetevents.mixins.json` has no mixin entries;
- the selected `packetevents-fabric-mc1211` descriptor declares no Mixin list;
- other per-version PacketEvents Mixin descriptors belong to non-selected compatibility modules.

Therefore no PacketEvents Mixin injection into BaranAC's chunk or network targets was found for this 1.21.4 build. PacketEvents still provides its packet processing functionality and access-widener metadata.

Cloud Fabric 2.0.0-beta.15 is also nested in GrimAC and declares `EntitySelectorMixin` and `EntitySelectorParserMixin`. However, its own embedded Fabric metadata requires Minecraft `>=1.21.11` and Fabric Loader `>=0.18.2`, so Fabric Loader does not activate that Cloud module on Minecraft 1.21.4 / Loader 0.16.10. Grim's `createCommandService` catches the resulting missing optional Cloud classes, logs a warning and returns a no-op command service. This disables **Grim's command integration**, not Grim's movement/packet checks and not BaranAC's own commands.

## Compatibility changes already present

- Alpha.32 removed the embedded aggregate Fabric API JAR and declares Fabric API as an external runtime dependency. This avoids shipping a second copy of the API.
- Alpha.32 changed the Anti-Xray block-state call site from Mixin `@Redirect` to MixinExtras `@WrapOperation`, which is more composable with other wrappers around the same invocation.
- Alpha.33 CI inspects the actual nested GrimAC, PacketEvents, Conditional Mixin and Cloud metadata and checks the known Minecraft 1.21.4 module selection assumptions.

## Limits

This is a source/binary compatibility audit of the pinned providers, not a live mixin test against every server mod. It does not prove that Lithium, FerriteCore, Starlight or another optimisation mod will compose with every BaranAC injection. The target modpack still needs a staging-server startup test, chunk streaming, respawn, player movement, block updates and repeated connect/disconnect tests. No automatic guarantee of compatibility is claimed.
