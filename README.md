# BaranAC

**BaranAC is one server-side Fabric anti-cheat mod for Minecraft Java 1.21.4 / Java 21.** All detection signals pass through one adjudication engine: `UnifiedDetectionEngine`. GrimAC is bundled internally as a movement/packet signal provider; it is not a second mod that administrators need to install or configure as a separate JAR.

## One engine, multiple calculation models

The goal is not to run a collection of unrelated anti-cheats side by side. Different projects calculate the same movement or combat situation in different ways. BaranAC therefore treats those calculations as independent evidence providers and sends their observations into one shared player model.

`UnifiedDetectionEngine` owns the common evidence window, source cooldowns, family mapping, domain score, final violation counters and unified review output. Providers do not independently create punishments or send their own BaranAC staff alerts.

See **[`UNIFIED_ENGINE_DESIGN.md`](UNIFIED_ENGINE_DESIGN.md)** for the detailed data flow, formulas, family mapping, thresholds and known validation limits.

### Unified domains

| Unified result | Fused evidence |
|---|---|
| `Unified_Movement` | vertical gravity/drag, wall collision, horizontal friction/carry, movement simulation, timer, slowdown and glide signals |
| `Unified_Combat` | rotation/aim history, target tracking, attack cadence, accepted-hit range and velocity-response signals |
| `Unified_Interaction` | block interaction range and repeated placement geometry |
| `Unified_Protocol` | packet-sequence and item-interaction provider signals |
| `Unified_World` | mining and world-interaction provider signals |

### Movement models

The unified movement sampler compares the same server-observed movement trace against independent server-side models. Native checks now include Speed, Spider and NoWeb:

1. **Horizontal friction/carry:** derives ground drag from the support block's slipperiness, uses airborne drag, and estimates acceleration allowance from the player's effective movement speed.
2. **Absolute movement envelope:** independently bounds expected horizontal displacement with extra tolerance for special-friction surfaces and legitimate movement contexts.
3. **Vertical gravity/drag:** compares vertical displacement with the vanilla gravity/drag recurrence.
4. **Spider wall contact:** checks geometric contact on all four horizontal sides instead of relying only on the server's horizontal-collision flag.
5. **NoWeb:** checks actual overlap with cobweb blocks and compares accepted movement after a short web-entry grace period against vanilla slowdown.

Confirmed native Speed, Spider and NoWeb detections can trigger a setback to the last safe server position. Setback is independent of auto-ban and is enabled by default; administrators can toggle it with `/baranac setback on|off`. The three movement checks can be individually disabled in `config/baranac.properties`.

Large teleports, vehicles, granted flight, water, climbing, Elytra, levitation and slow falling reset or pause the predictors. Surface friction and movement attributes remain part of the speed envelope. Native movement signals are generated only after consecutive server-side samples, not from client-provided module names.

These are defensive server-side checks, not a guarantee against every modified client or modded movement mechanic. Live testing is required to tune false-positive rates across the server's actual modpack and network conditions.

### Combat and interaction models

The existing combat sensor combines yaw/pitch rotation distributions, target angular-error history, attack interval regularity, target switching relative to actual look updates and repeated high-angle accepted hits. AutoClicker cadence is kept distinct from KillAura evidence. Accepted attack samples also compare the player's eye position with the closest point on the server-side target hitbox.

BlockReach and Scaffold use Fabric's server-side block-use callback. Their observations enter the same unified engine; neither check cancels placements, rolls back blocks or independently punishes players.

## Evidence fusion and administration

- Evidence window: 18 seconds.
- Per-source ingestion cooldown: 900 ms.
- Unified domain output cooldown: 5 seconds for the movement domain; other domains retain their configured adjudication window.
- A final result requires either agreement from multiple evidence families or repeated evidence from one source above its domain-specific threshold.
- Multiple reports from one family do not count as independent families.
- All BaranAC detector flags pass through one storage, alert and punishment path.
- Legacy per-check counters from alpha.25 remain historical and are excluded from the new unified automatic-ban threshold.
- Automatic ban defaults to **off**. Review evidence before enabling it.

The GrimAC flag bridge forwards successful GrimAC flags into this evidence bus. Grim's internal packet processing remains bundled, but BaranAC controls the unified final output. No PandaAC JAR or second packet engine is shipped.

Commands:
- `/baranac status`, `/baranac reload`, `/baranac menu`
- `/baranac inspect <player>`
- `/baranac punish <player> <reason>`, `/baranac unban <player>`
- `/baranac autoban on|off`
- `/baranac setback on|off`
- `/baranac antixray on|off`
- `/baranac npc spawn`, `/baranac npc remove`

The status command reports the bundled GrimAC runtime and unified engine domains.

## Anti-Xray (Minecraft 1.21.4)

- The chunk-section serializer wraps only `PalettedContainer<BlockState>.writePacket`; it does not intercept the biome `ReadableContainer<RegistryEntry<Biome>>` serializer.
- The Mixin uses MixinExtras `@WrapOperation` so it participates in the invocation chain instead of replacing the call site with a standalone `@Redirect`.
- Concealed ores, containers, shulker boxes and beds are obfuscated in chunk data and relevant block/block-entity updates.
- Targets are sent normally when exposed to air or a non-opaque block. At chunk edges, neighbouring blocks are inspected only when that neighbouring chunk is already loaded; BaranAC never loads a chunk during packet encoding, and fails open at an unloaded edge.
- Hidden ore break attempts are checked with server-side outline raycasts before a block can break; canceled actions are resynced using the mask state rather than the real hidden ore.
- Unique occluded-ore attempts and a conservative ore-yield window can contribute evidence to Unified_World; neither directly kicks nor bans.
- The chunk serializer rewinds and retries with the original palette if sanitization or masked serialization throws, and records a fallback counter.
- If vanilla's precomputed chunk-section buffer is still too small, BaranAC retries the entire section payload in a growable buffer and replaces `ChunkData.sectionsData` with the exact bytes written. Normal chunks retain vanilla's fixed-buffer path.
- `/baranac status` reports `ChunkBufferResizes` when the actual serialized length differs from vanilla's estimate.
- This is layered server-side prevention and review evidence, not a guarantee against every X-ray technique. Test with the specific server modpack and client versions.

## Offline-mode / cracked-client compatibility

BaranAC can run on a Fabric server configured for authenticated or offline-mode clients. Players do not need BaranAC on their own clients. Installing the mod does **not** change `server.properties`. To allow offline-mode clients, the server owner must deliberately set `online-mode=false` and restart the server. Offline-mode names and UUIDs are not authenticated identities; protect operator access and configure a suitable login/authentication arrangement.

## Included components and source review

- **GrimAC Fabric 2.3.75-2771209**: pinned and SHA-512 verified internal movement/simulation provider. Exact source commit: [27712090a6fee4bb9a7411b46b4c28e3dff62854](https://github.com/GrimAnticheat/Grim/tree/27712090a6fee4bb9a7411b46b4c28e3dff62854). Its matching source archive and separate GPLv3 notice are published with each release.
- **PacketEvents Fabric 2.14.1+addb80e-SNAPSHOT**: a second GPL-3.0 component nested inside GrimAC. Its exact source commit [addb80e313880cf58fb0c1a32bb8062996166796](https://github.com/GrimAnticheat/packetevents/tree/addb80e313880cf58fb0c1a32bb8062996166796), license notice and matching source archive are also published.
- **Conditional Mixin 0.6.4**: nested inside PacketEvents, LGPL-3.0-only. The release includes its license text and the source archive for commit [654fe54ef3bb47d7cc2a0d2769cbe255d3119f63](https://github.com/Fallen-Breath/conditional-mixin/tree/654fe54ef3bb47d7cc2a0d2769cbe255d3119f63).
- **Cloud Fabric 2.0.0-beta.15**: bundled by GrimAC, MIT. Its published Fabric metadata requires Minecraft >=1.21.11 and Fabric Loader >=0.18.2, so this optional module is skipped on BaranAC's Minecraft 1.21.4 / Loader 0.16.10 baseline. GrimAC catches the missing Cloud bridge and disables only Grim's own command integration; Grim's movement/packet provider remains loaded. BaranAC's `/baranac` commands are independent.
- **Fabric API 0.119.4+1.21.4**: bundled inside the BaranAC JAR as a Jar-in-Jar runtime dependency. A separate Fabric API download is not required; Fabric Loader resolves the embedded API and its nested modules.
- **BaranAC-native sensors**: unified movement predictor, combat telemetry, entity-hitbox range, block reach, scaffold and Anti-Xray.

Uploaded Matrix, Vulcan, Spartan, Axyron, BloodAC, LightSirius and Ocean archives were reviewed for their calculation approaches, platform APIs and scope. Their Bukkit/Paper/Spigot/PacketEvents/ProtocolLib code, deobfuscated classes and third-party assets are not copied wholesale into this Fabric mod. Their useful defensive concepts informed independently written Fabric-side signal providers. See `SOURCES_REVIEW.md` and `AC_AUDIT_2026-12-08.md`.

PandaAC was removed from the bundled runtime to avoid an additional connection/movement Mixin stack. Its relevant interaction categories are handled by BaranAC-native sensors and the unified evidence bus.

## Configuration

Created at `config/baranac.properties`:

```properties
enabled=true
combat.max-attacks-per-second=28
alerts.cooldown-ms=5000
punishment.auto-ban=false
punishment.auto-ban-violations=14
movement.setback.enabled=true
checks.movement.speed.enabled=true
checks.movement.spider.enabled=true
checks.movement.noweb.enabled=true
antixray.enabled=true
antixray.ores=true
antixray.containers=true
antixray.beds=true
antixray.detector.enabled=true
checks.block-reach.enabled=true
checks.scaffold.enabled=true
```

Violation totals and review logs are stored under `config/baranac/`. The auto-ban threshold counts unified domain outputs only, not legacy alpha.25 per-check counters.

## Build and validation

Requires JDK 21, Gradle 8.12.1 and Fabric API 0.119.4+1.21.4 on the development classpath:

```bash
gradle --no-daemon clean build
```

The build pins and verifies GrimAC 2.3.75-2771209, filters the incompatible Minecraft 26.x official-mappings variants from the nested GrimAC/PacketEvents aggregators, inspects the remaining PacketEvents and Conditional Mixin binaries and their license metadata, verifies the embedded Fabric API aggregate, validates the generated 1.21.4 Mixin refmap and checks third-party notices. The build output is `build/libs/BaranAC-0.1.0-alpha.38.jar`. Each GitHub release publishes matching GrimAC, PacketEvents and Conditional Mixin source snapshots. See [`MIXIN_COMPATIBILITY_AUDIT_2026-12-09.md`](MIXIN_COMPATIBILITY_AUDIT_2026-12-09.md) for the exact 1.21.4 Mixin inventory and known optional Cloud command limitation. Read [`NESTED_DEPENDENCY_AUDIT_2026-12-09.md`](NESTED_DEPENDENCY_AUDIT_2026-12-09.md) for the recursive dependency/license inventory.

**CI compilation, unit tests and JAR integrity checks do not replace live server testing.** Required tests include vanilla sprint/jump, speed effects, ice/slime/honey, knockback, piston/explosion movement, water/climbing/Elytra, high ping, legitimate PvP, reach/placement behavior, chunk streaming and MSPT under load. New native signals are review-first; automatic punishments should remain disabled until these tests are complete.

## Version support and license

This artifact targets **Minecraft Java 1.21.4**, Fabric Loader and Java 21+. ViaVersion/ViaFabric protocol translation does not convert the server mod's compiled Minecraft API to every other server version.

- BaranAC integration: GPL-3.0-only.
- GrimAC: GPLv3 as declared by its embedded Fabric metadata; see `META-INF/licenses/LICENSE_GrimAC` and the pinned source archive.
- PacketEvents: GPL-3.0; see `META-INF/licenses/LICENSE_PacketEvents` and its matching source archive.
- Conditional Mixin: LGPL-3.0-only; see `META-INF/licenses/LICENSE_ConditionalMixin` and its matching source archive.
- Cloud: MIT; see `META-INF/licenses/LICENSE_Cloud`. This bundled optional command adapter is not compatible with the 1.21.4 baseline in this GrimAC pin.
- Fabric API: Apache-2.0; bundled inside the BaranAC release JAR. See https://github.com/FabricMC/fabric.

For the full third-party inventory, provenance and source references, read [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Alpha.27 — expanded native coverage

Alpha.27 expands the single unified signal pipeline without adding a second punishment path:

- **Timer telemetry:** processed movement packets are measured over a rolling 1.5-second window. A sustained rate above 32 packets/second submits a Timer signal; a single burst is not enough for a unified violation.
- **Phase telemetry:** the server checks the player's bounding box against block collision shapes. Four consecutive overlap samples are required before evidence is submitted.
- **FastPlace telemetry:** accepted block-item use cadence is sampled over 1.5 seconds. The high-rate threshold is 18 uses; the detector is review-only.
- **FastBreak/Nuker telemetry:** only server-accepted block-break callbacks are counted. The engine records both a rolling mining-rate window and unusual multi-block bursts inside one world tick.
- **Lifecycle hygiene:** new per-player telemetry state is cleared on disconnect.

### Coverage and limits

| Module family | Provider in this build | Status |
|---|---|---|
| Speed / Fly / Spider / Simulation | GrimAC plus native movement physics | Active |
| Timer | GrimAC plus native processed-packet cadence | Active |
| NoSlow / Knockback / Explosion / vehicle movement | GrimAC provider | Active when the bundled Grim runtime loads |
| Phase | GrimAC plus native block-collision overlap | Active |
| KillAura / AutoClicker / entity reach | Native combat telemetry plus Grim Reach | Active |
| BlockReach / Scaffold / FastPlace | Native Fabric block-use callbacks | Active |
| FastBreak / Nuker | Native accepted block-break telemetry | Active, review-only |
| X-ray | BaranAC chunk data obfuscation | Prevention, not a reliable X-ray detector |
| Protocol / inventory manipulation | Unified domain can accept provider signals; no complete native packet/inventory suite is claimed in alpha.27 | Partial |

GrimAC stable checks are retained with their upstream defaults. Experimental checks remain off; they are not silently enabled because their false-positive profile is different. Auto-ban remains off by default. All native signals still pass through `UnifiedDetectionEngine` and the single `PlayerViolationService` output path.

## Alpha.28 — Anti-Xray chunk packet overflow fix

Alpha.27 could overflow the pre-sized chunk-section output buffer while masking a section. Vanilla calculates chunk section packet capacity from the original palette sizes; replacing a target state with a state not already present can enlarge a local palette and increase its bits-per-entry.

Alpha.28 chose the most common opaque, non-target block state already present in the same section as the mask value, avoiding a new palette entry. Alpha.29 tightens the packet invariant: the replacement palette is used only when its serialized size is exactly equal to the original. If the result would be either larger or smaller, BaranAC writes the untouched original palette instead, preserving the section's exact byte length and preventing later section data from shifting.

If no opaque non-target state is available, or if the exact-size invariant is not met, masking is skipped for that section rather than risking malformed chunk data.

This is a targeted fix for the reported Minecraft 1.21.4 alpha.27 crash. It has CI compilation and packaged-JAR verification, but still needs live chunk-streaming regression tests on the affected server.

## Alpha.29 — chunk decode packet-length safeguard

- Require exact equality between the original and sanitized block-state palette packet sizes.
- Fall back to the original palette if the sanitized result is either larger or smaller.
- This is a defensive packet-layout safeguard for client-side `level_chunk_with_light` decode failures. A client/server live reproduction is still required to confirm the exact failure cause.

## Alpha.30 — layered Anti-Xray and evidence pipeline

- Add a server-side pre-break validator for fully-obscured ores. It samples nine points on the block outline and accepts the break when at least one ray is visible within the player's block interaction range plus a small latency allowance.
- Cancel hidden-ore breaks with no visible ray. The cancellation resync preserves the obfuscated mask state and does not send the real ore or block-entity data.
- Feed unique blocked hidden-ore attempts into the existing unified World evidence bus. A separate rolling ore-yield heuristic is emitted only after at least 48 unique mined blocks, at least 10 ores, and an ore share of 20% or more; this low-confidence feature is review evidence, not standalone proof.
- Expand protected ore targets to include raw ore blocks and gilded blackstone, in addition to the existing overworld and Nether ores.
- Inspect an adjacent chunk at chunk edges only when already loaded; never cause a chunk load from the packet serializer.
- Add a writer-index rollback and vanilla-palette retry if the sanitized palette write throws. /baranac status reports the number of runtime palette fallbacks.
- Add /baranac antixray-detection on|off; antixray.detector.enabled=true controls evidence collection separately from the protection itself.
- Add JUnit boundary tests for the ore-yield policy. CI tests still do not replace live client/server chunk-streaming and legitimate-mining playtests.

## Alpha.31 — chunk encoder fail-safe

- Catch runtime failures from both Anti-Xray palette sanitization and replacement palette serialization; rewind the packet writer and retry the untouched vanilla block-state palette.
- Wrap `ChunkData.writeSections` in a `try/finally` context so the per-thread chunk reference is always removed, even when a section serializer throws.
- Log the full first fallback stack trace (rate-limited) and count fallbacks for `/baranac status`.
- This is a fail-open packet safety correction. If sanitization itself fails, that palette is sent unchanged; it does not silently continue with partially written bytes.

## Alpha.32 — dependency, licensing and Mixin audit

- Remove the aggregate Fabric API JAR from BaranAC's nested contents to avoid shipping 47 child API modules, including client-environment modules, and to avoid a second copy when the server already installs Fabric API.
- Keep Fabric API on the compile/remap classpath and declare it as an external runtime dependency. Server installation now requires Fabric API 0.119.4+1.21.4 or a compatible newer 1.21.4 build.
- Record the exact upstream GrimAC source commit, include a separate GPL license notice, and publish the matching upstream source archive with the release.
- Replace the Anti-Xray chunk-palette `@Redirect` with MixinExtras `@WrapOperation`, preserving the wrapped invocation chain for compatible third-party wrappers.
- Extend release verification to check server-only metadata, external Fabric API dependency, no embedded Fabric API aggregate, GrimAC presence, third-party notices and generated Minecraft 1.21.4 refmap mappings.

Validation: Java 21 / Fabric 1.21.4 CI compilation, unit tests, nested GrimAC SHA-512 verification, JAR metadata and archive integrity. Live dedicated-server loading with Fabric API installed, mixed-mod Mixin compatibility and chunk-streaming tests remain required.


## Alpha.34 — dynamic chunk section buffer retry

- The alpha.31 fail-open palette fallback did not prevent a crash if the original vanilla writer itself exceeded its precomputed fixed capacity.
- Alpha.34 first attempts the normal vanilla section serialization. Only when an `IndexOutOfBoundsException` occurs does it rewind to the original writer index and replay the complete `ChunkData.writeSections` operation into a growable buffer.
- After a successful retry, the constructor's `sectionsData` field is replaced with the exact serialized byte array. The chunk packet therefore carries the actual number of section bytes written, with no trailing capacity padding.
- The sanitized palette write now uses the full MixinExtras `Operation` chain for both masked and original palettes.
- `/baranac status` includes the number of chunk-section buffer resizes. A rate-limited warning records estimated size, actual size and chunk coordinates.
- This is a targeted response to the earlier `writerIndex == maxCapacity` failure. CI compilation and refmap checks do not prove live compatibility; repeat chunk generation and player streaming tests are still required.
