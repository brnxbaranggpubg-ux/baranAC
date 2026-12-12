## BaranAC 0.1.0-alpha.42

- Reduce native Speed confirmation from three accepted samples to two; add an immediate short position lock after any confirmed Speed/Spider/NoWeb flag.
- The lock sends a server correction to the last safe position (or current position when setback is disabled) and cancels subsequent position-changing movement packets for six server ticks. Look-only packets are still allowed.
- Replace the NoWeb three-sample / three-tick warmup / one-second cooldown with one strong sample after the first entry tick, and a dedicated 200 ms report cooldown.
- Add a swept bounding-box test so a very fast one-packet traversal through cobwebs is not discarded as a generic teleport/rebase. Large accepted movement that crosses a cobweb now reaches the NoWeb detector.
- Track the actual server-side CobwebBlock collision callback and expose cobweb-contact, movement-lock and blocked-position-packet counters in /baranac status.
- Send NoWeb/Speed/Spider staff alerts with a dedicated short cooldown instead of waiting behind the general per-player alert cooldown.
- Extract the NoWeb evidence gate into a testable policy. Add tests for entry grace, sustained web movement, single-packet transit, very large swept traversal, impulse allowance and network tolerance.

Validation target: Java 21 / Fabric 1.21.4 build, JUnit, Mixin/refmap checks, nested dependency/license checks and release JAR integrity. Live server validation remains required to measure real false positives and verify the lock behavior under the exact client/server setup.

## BaranAC 0.1.0-alpha.41

- Fix airborne Speed blind spot: the predictor now reads the live vanilla PlayerEntity off-ground input speed via a Mixin invoker instead of multiplying the ground movement attribute by an approximate constant.
- Keep horizontal Speed evaluation active during jumps and falls; airborne acceleration and drag are handled separately from ground friction.
- Simulate stable 2-3 tick movement windows instead of dropping every multi-tick sample. Windows are safely rebased when input, yaw or ground state changed during the gap.
- Observe rotation-only movement packets so yaw changes during a packet gap are not mistaken for stable directional input.
- Replace the high Timer packet-count trigger with a sustained, near-regular packet cadence policy; short bursts and jittered lag batches are excluded.
- Add native movement counters for input, movement/look packets, position packets, evaluated samples, Speed/Spider/NoWeb flags, setbacks and rebases.
- Add GrimAC diagnostics for Check instances, alert-hook calls, dispatches, skips and bridge failures; expose all counters via /baranac status.
- Add unit tests for vanilla off-ground speed use, airborne independence from ground movement attributes, multi-tick prediction and conservative Timer cadence.

Validation target: Java 21 / Fabric 1.21.4 build, JUnit tests, Mixin/refmap checks, nested dependency/license checks and release JAR integrity. Live server validation remains necessary before considering the detectors fully proven in production.

## BaranAC 0.1.0-alpha.40

- Replace scalar horizontal-speed prediction with a yaw-aware X/Z velocity-vector simulation.
- Normalize diagonal W/A/S/D input exactly once, so sprinting while strafing or reversing is not incorrectly compared to a 0.707 input scalar.
- Use server-effective movement attributes for Speed/Slowness and sprint modifiers; remove the duplicate sprint multiplier.
- Model acceleration, slipperiness, ground/air drag, item-use slowdown and vector momentum across direction changes.
- Add short warm-up/rebase windows after join, tick gaps, ground transitions and attribute changes to avoid false flags during legitimate movement.
- Freeze each player's last-safe checkpoint from the first suspicious Speed/Spider/NoWeb sample; confirmed detections roll back to that checkpoint.
- Apply the same last-safe-position rollback behavior to confirmed Fly flags.
- Reduce native Speed/Spider/NoWeb confirmation to three sustained movement samples while retaining grace for knockback, jumps and water/lava movement.
- Add vector-model tests for diagonal normalization, yaw rotation, reverse momentum, sprint/potion attributes, sneak/item slowdown and surface friction.

Validation: Java 21 / Fabric 1.21.4 compilation, unit tests, nested dependency/license checks, refmap checks and release JAR integrity checks. Live server playtesting is still required to measure false-positive rates and tune rollback thresholds under the target server's ping/TPS.

## BaranAC 0.1.0-alpha.39

- Add a packet-driven movement predictor using the 1.21.4 `PlayerInputC2SPacket` input state and accepted player-position updates.
- Predict horizontal movement from normalized directional input, current movement/sneak attributes, sprint/sneak state, item-use slowdown, support-block slipperiness, ground/air drag and server tick elapsed time.
- Read the effective server-side `MOVEMENT_SPEED` attribute so Speed, Slowness and server attribute modifiers are reflected automatically; do not apply potion multipliers a second time.
- Include bounded ping tolerance, damage/knockback grace, jump-boost grace, Soul Speed surface allowance and cobweb-specific slowdown prediction.
- Route packet-predictor Speed, Spider and NoWeb evidence through the existing unified adjudication/setback path; disable the older duplicate tick-sampled movement flags.
- Add deterministic unit tests for input normalization, potion attribute scaling, sprint/sneak, friction and prediction bounds.

Validation: Java 21 / Fabric 1.21.4 compilation, unit tests, nested dependency/license checks, Mixin refmap validation and release JAR integrity checks. Water/lava movement remains excluded from the native horizontal Speed predictor pending a separate fluid-physics model. Live dedicated-server and false-positive testing remains required.

## BaranAC 0.1.0-alpha.38

- Add a native NoWeb detector that checks server-side cobweb overlap and accepted movement after a short entry grace period.
- Strengthen Spider detection with geometric wall-contact checks on all four horizontal sides, rather than relying solely on the horizontal-collision flag.
- Tighten the Speed movement envelope and reduce the native movement sample/report delay.
- Add a configurable setback that returns confirmed Speed, Spider or NoWeb movement to the last safe server position. This does not enable automatic bans.
- Add deterministic JUnit policy tests for speed outliers, wall ascent and cobweb slowdown boundaries.
- Add `/baranac setback on|off` and expose the movement checks in `/baranac status`.

Validation: Java 21 / Fabric 1.21.4 compilation, unit tests, nested GrimAC/PacketEvents dependency verification, Mixin refmap verification and release JAR checks. Setback is server-side and configurable. A live test against the submitted client and a legitimate-movement false-positive pass remain required.

## BaranAC 0.1.0-alpha.37

- Fix chunk packet encoding failure caused by the `ChunkBlockEntityDataAccess` bridge being declared inside the Mixin-owned `com.baranac.mixin.*` package.
- Move the access interface to `com.baranac.access` and update both chunk Mixin imports, so normal runtime code can safely reference the interface.
- Extend release verification to require the interface at its new package path and reject the old Mixin-owned class path.

Validation: Java 21 / Fabric 1.21.4 compilation, unit tests, nested dependency/license checks and Mixin refmap verification. The supplied log confirms this error occurred while encoding `clientbound/minecraft:level_chunk_with_light`; a live chunk-streaming retest is still required.

## BaranAC 0.1.0-alpha.36

- Fix the dedicated-server crash when the first player chunk is sent: the `ChunkData` constructor's `@At("HEAD")` Mixin injector is now static, as required before the constructor's `super()` invocation.
- Keep the pending chunk-buffer cleanup thread-local and static; the constructor `TAIL` hook continues to apply the actual serialized section bytes and Anti-Xray block-entity filtering.
- Extend `verifyReleaseVersion` to reject a non-static constructor-HEAD handler so this exact Mixin validation failure is caught during CI before release.

Validation: Java 21 / Fabric 1.21.4 compilation, unit tests, nested dependency/license checks and Mixin refmap verification. The supplied log confirms the previous failure was a Mixin injector application error during initial chunk delivery; a live join/chunk-streaming retest is still required.

## BaranAC 0.1.0-alpha.35

- Bundle Fabric API 0.119.4+1.21.4 in the BaranAC JAR so the server does not need a separate Fabric API installation.
- Filter the Minecraft 26.x official-mappings modules out of the pinned GrimAC and PacketEvents multi-version JARs. Retain the Minecraft 1.21.x intermediary path for this Minecraft 1.21.4 / Java 21 release.
- Extend release verification to inspect the embedded Fabric API identity/version and ensure the incompatible official-mappings providers are absent from the runtime metadata.
- Keep GrimAC, PacketEvents and Conditional Mixin embedded in the single BaranAC JAR; no separate GrimAC or PacketEvents JAR is needed.

Validation: Java 21 / Fabric 1.21.4 CI compilation, unit tests, nested JAR metadata checks, embedded license notices, source provenance and refmap verification. Live dedicated-server loading on the target server is still required.

## BaranAC 0.1.0-alpha.34

- Replace the fixed-size `ChunkData.writeSections` output buffer with a growable buffer capped at Minecraft's 2 MiB chunk-section payload limit for Minecraft 1.21.4 chunk section payloads.
- Capture the actual bytes written and replace `ChunkData.sectionsData` after construction, so the packet length reflects the real serialized section payload rather than the precomputed palette estimate.
- Keep the chunk context in a `try/finally` scope and preserve already-written prefix bytes when wrapping the section writer.
- Route sanitized palette serialization through the complete MixinExtras `Operation` chain instead of calling `PalettedContainer.writePacket` directly.
- Add a rate-limited diagnostic when the actual section byte count differs from vanilla's estimate; expose the resize count in `/baranac status`.
- Retain the exact palette-size check, fail-open palette fallback, and the single unified anti-cheat evidence path.

Validation: Java 21 / Fabric 1.21.4 compilation, unit-test task, pinned dependency/license checks, refmap and JAR integrity checks. A live dedicated-server chunk-streaming reproduction is still required; this build has not yet been verified on the user's actual server.

## BaranAC 0.1.0-alpha.33

- Keep Fabric API external and confirm the nested outer-JAR layout still contains only the pinned GrimAC provider.
- Audit GrimAC's actual nested dependency tree: PacketEvents Fabric 2.14.1+addb80e-SNAPSHOT (GPL-3.0), Conditional Mixin 0.6.4 (LGPL-3.0-only), and Cloud Fabric 2.0.0-beta.15 (MIT).
- Add independent license notices and source provenance metadata for PacketEvents, Conditional Mixin and Cloud.
- Publish exact source snapshots for GrimAC, PacketEvents and Conditional Mixin alongside the release.
- Extend Gradle release verification to inspect nested JAR identities, versions, licenses, and the 1.21.4-selected PacketEvents compatibility module.
- Document the exact BaranAC/GrimAC/PacketEvents Mixin targets and the optional Grim Cloud command bridge limitation on Minecraft 1.21.4.
- Keep the Anti-Xray `@WrapOperation` path and one unified evidence/punishment pipeline.

Installation: keep Fabric API 0.119.4+1.21.4 or another compatible 1.21.4 build installed separately. Do not separately install GrimAC or PacketEvents; both remain nested.

Validation: Java 21 / Fabric 1.21.4 CI compilation, test task, nested dependency metadata checks, embedded license checks, exact source archive ZIP checks, release metadata and JAR integrity. Live dedicated-server loading and target-modpack Mixin/chunk-streaming testing remain required.

## BaranAC 0.1.0-alpha.32

- Remove the aggregate Fabric API JAR from Jar-in-Jar packaging; keep it on the compile/remap classpath and declare Fabric API as an external server dependency (`>=0.119.4`).
- Add CI archive checks for the external Fabric API dependency, absence of an embedded Fabric API aggregate, server-only mod metadata, GrimAC license notices and generated 1.21.4 Mixin refmap targets.
- Replace the Anti-Xray chunk-palette `@Redirect` with MixinExtras `@WrapOperation` so the wrapped vanilla call can compose with compatible third-party wrappers.
- Pin GrimAC provenance to upstream source commit `27712090a6fee4bb9a7411b46b4c28e3dff62854`, include a separate GPL license notice and publish the matching upstream source archive.
- Retain the single verified GrimAC movement/packet signal provider and the BaranAC-native unified evidence pipeline.

Installation change: install Fabric API 0.119.4+1.21.4 or a compatible newer 1.21.4 build separately on the server. BaranAC no longer bundles Fabric API.

Validation: Java 21 / Minecraft 1.21.4 build, JUnit tests, GrimAC SHA-512 verification, release metadata validation and JAR archive checks. Live dedicated-server loading, Mixin interactions with the target modpack, and chunk-streaming regression tests remain required.

## BaranAC 0.1.0-alpha.26

- Replace separate final check outputs with one `UnifiedDetectionEngine` evidence bus covering Movement, Combat, Interaction, Protocol and World domains.
- Combine GrimAC flags, native gravity/drag movement samples, horizontal friction/carry and movement-envelope calculations, combat rotation/target/timing evidence, accepted-attack hitbox range and block-use interaction geometry.
- Require distinct evidence-family agreement or sustained repeated evidence inside a shared rolling window. Apply per-source and per-domain cooldowns.
- Route all detector providers through `PlayerViolationService.flag` into the unified engine; persist, alert and count only final `Unified_*` domain outputs.
- Retire standalone FlyMotionCheck and SpiderClimbCheck classes; their physics sampling is now part of the unified movement model.
- Keep PandaAC out of the nested runtime. GrimAC remains the sole external provider bundled inside the one BaranAC JAR.
- Keep automatic ban disabled by default; legacy alpha.25 per-module counters do not count toward the new unified threshold.
- Add `UNIFIED_ENGINE_DESIGN.md` with calculation models, evidence-family mapping, thresholds and runtime test requirements.

Validation: Java 21 / Fabric 1.21.4 build, embedded GrimAC SHA-512, fabric.mod.json version and JAR archive integrity. Live server false-positive and MSPT testing remains required.

## BaranAC 0.1.0-alpha.25

- Remove PandaAC from the nested distribution to avoid overlapping connection, movement and server packet Mixin stacks alongside GrimAC and BaranAC.
- Retain GrimAC Fabric 2.3.75-2771209 as the single external movement/simulation engine.
- Add native Fabric callback-based BlockReach and Scaffold review signals, informed by the uploaded project check categories without copying their Bukkit/Paper implementation.
- Make BlockReach and Scaffold independently configurable under `checks.*.enabled`.
- Consolidate BaranAC staff alert cooldown by player so simultaneous signal families do not generate stacked messages.
- Update the source audit and engine-selection documentation for all reviewed ZIP/RAR archives.

Validation: Java 21 / Fabric 1.21.4 GitHub Actions build, nested dependency SHA-512 validation and artifact integrity checks. Live dedicated-server false-positive, PvP, chunk-streaming and MSPT tests remain required.

## BaranAC 0.1.0-alpha.24

- Fixes the Minecraft 1.21.4 Anti-Xray chunk serialization crash.
- Restricts the chunk-section redirect to `PalettedContainer<BlockState>.writePacket`; biome `ReadableContainer<RegistryEntry<Biome>>` data is no longer passed into the block-state sanitizer.
- Removes the unchecked biome/block palette type confusion that caused the server tick-loop ClassCastException.

Validation: Java 21 / Fabric 1.21.4 CI build and embedded JAR version verification. Re-test chunk generation and player chunk streaming on the target server before public deployment.

## BaranAC 0.1.0-alpha.23

- Fix combat telemetry sampling to use vanilla-processed server attacks rather than raw pre-validation interaction packets.
- Count only meaningful player position and yaw/pitch changes in the multi-target sequence analysis.
- Evaluate repeated rotation patterns independently on yaw and pitch while retaining multi-signal evidence confirmation.
- Revise Spider detection to compare sustained wall-contact ascent against vanilla gravity/drag and exclude slow-falling contexts.
- Add a documented catalogue screening of 26 Modrinth/GitHub anti-cheat projects and their platform, version, and license limits.
- Keep the existing module architecture; no additional anti-cheat detection module was introduced.

Validation: Java 21 / Fabric 1.21.4 CI compilation, embedded JAR version check, and archive integrity checks are required. No live dedicated-server false-positive or cheat-client regression testing is claimed.

## BaranAC 0.1.0-alpha.22

- Strengthens the existing KillAura/AutoClicker telemetry without adding a new check module or Java class.
- Samples accepted server-side look/movement and attack packets and combines rotation distribution, target-lock error, attack cadence, target switching and attack/look packet sequence.
- Adds a decaying multi-family evidence accumulator; an isolated signal no longer produces a KillAura flag.
- Adds conservative combat-state, world-change and teleport-window resets.
- Keeps the detector in review/alert mode; no automatic hit cancellation, setback or ban was added.
- Records the uploaded-source review and explains platform/license compatibility boundaries.

Validation: GitHub Actions compilation and embedded JAR version verification. Live server playtests remain required to tune false-positive rates under real ping/TPS and varied legitimate combat styles.


## BaranAC 0.1.0-alpha.27

- Extended the unified movement engine with sustained movement-packet cadence telemetry for Timer and block-collision overlap telemetry for Phase.
- Added a Fabric server-side mining provider for accepted FastBreak/Nuker evidence.
- Added accepted block-use cadence telemetry for FastPlace.
- Routed every new observation through the existing unified adjudicator and single staff/punishment output path.
- Added disconnect cleanup for the new player telemetry.
- Kept auto-ban disabled by default and left upstream experimental GrimAC checks disabled.
- Runtime coverage remains review-first; see `UNIFIED_ENGINE_DESIGN.md` for current limitations and live-test requirements.


## BaranAC 0.1.0-alpha.28

- Fix alpha.27 Anti-Xray chunk serialization overflow in Minecraft 1.21.4.
- Stop introducing a new mask block state into a section-local palette; choose the most common opaque non-target state already present in that section.
- Add a packet-size invariant: sanitized block-state palette output may not exceed the original palette's serialized packet size.
- Fail safe by returning the original palette when no safe existing mask state is available or the output size would grow.
- Keep the existing chunk-section Mixin restricted to block states, not biome palettes.


## BaranAC 0.1.0-alpha.29

- Tighten Anti-Xray chunk serialization: the sanitized block-state palette must have exactly the same serialized packet size as the original.
- Fall back to the original palette on either size growth or shrinkage, not only growth.
- Preserve the existing palette-safe mask-state selection and block-state-only Mixin target.
- The reported client-side `level_chunk_with_light` decode message does not include its nested cause; live client/server log validation is still required.


## BaranAC 0.1.0-alpha.30

- Add server-side raycast validation before breaking fully-obscured ores; cancel breaks when no sampled outline point is visible within the server-authoritative interaction range.
- Resync canceled hidden-ore breaks with the obfuscated mask state so the rejection itself does not reveal the real ore state.
- Add unique occluded-ore attempt evidence and a conservative rolling ore-yield signal routed through the unified World adjudicator.
- Add a separate antixray.detector.enabled setting and /baranac antixray-detection on|off command.
- Protect raw ore blocks and gilded blackstone in addition to the existing ore families.
- Inspect cross-chunk neighbours only when already loaded; never force-load neighbours from packet serialization.
- Roll back a failed sanitized palette write and retry the original vanilla palette; expose fallback count in status.
- Add JUnit tests for mining-pattern threshold boundaries.
- Keep X-ray evidence review-first; no direct X-ray ban or new automatic punishment path is introduced.

Validation scope: GitHub Actions Java 21 / Fabric 1.21.4 compilation, JUnit policy tests, nested GrimAC verification, JAR metadata and ZIP integrity. Live client/server chunk-streaming and false-positive testing remains required.

## BaranAC 0.1.0-alpha.31

- Extend the Anti-Xray packet fallback boundary to include exceptions thrown while creating the sanitized palette, not only exceptions thrown while writing it.
- Rewind the section writer index and retry the original vanilla block-state palette after a sanitization or masked-write RuntimeException.
- Replace HEAD/TAIL ThreadLocal context injections with a MixinExtras `@WrapMethod` and `try/finally` around `ChunkData.writeSections`; the section context is now always cleared on exceptional exits.
- Emit a rate-limited full stack trace for the first fallback and retain the runtime fallback counter in `/baranac status`.
- Keep Minecraft 1.21.4 / Fabric / Java 21 compatibility and retain the existing exact-packet-size invariant.

Validation: Java 21 compilation, JUnit tests, MixinExtras API compatibility, nested GrimAC hash verification, release JAR metadata and ZIP integrity. Live client/server chunk-streaming remains required.