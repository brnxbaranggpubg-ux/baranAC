# UnifiedDetectionEngine — alpha.26 design

## Goal

BaranAC has one detection/adjudication pipeline, not several anti-cheat runtimes competing to alert or punish. GrimAC remains an internal, pinned Fabric movement/packet signal provider inside the single BaranAC distribution. BaranAC-native movement, combat and interaction sensors provide independent evidence. All results pass through `UnifiedDetectionEngine` before they can become a stored violation.

The uploaded Bukkit/Paper/Spigot projects were used as design references only. Their source files, obfuscated classes and third-party assets are not copied into BaranAC. Their packet APIs are not loaded on Fabric.

## Data flow

```text
GrimAC flags ───────────────┐
CombatRateCheck ────────────┤
WorldInteractionCheck ──────┤
Unified native physics ─────┤
Entity hitbox-range samples ┤
                            ▼
                 UnifiedDetectionEngine
                 ├─ source normalization
                 ├─ domain + evidence-family mapping
                 ├─ per-source cooldown
                 ├─ rolling 18-second evidence window
                 ├─ independent-family agreement
                 ├─ repeated-signal fallback
                 └─ 12-second domain emission cooldown
                            ▼
                  PlayerViolationService
                 ├─ one unified domain counter
                 ├─ one staff alert cooldown per player
                 ├─ one review log
                 └─ opt-in auto-ban threshold
```

The check providers do not write independent counters. A new source can be added as another evidence provider without adding another alert/punishment system.

## Unified domains

| Unified output | Evidence families | Main inputs |
|---|---|---|
| `Unified_Movement` | vertical physics, wall collision, horizontal friction, movement simulation, timer, slowdown, glide | GrimAC Simulation/Timer/NoSlow/Elytra flags; native gravity, wall and friction models |
| `Unified_Combat` | aim/target tracking, attack cadence, entity range, velocity response | existing multi-signal KillAura/AutoClicker telemetry; accepted server attacks; hitbox-range sampling |
| `Unified_Interaction` | block range, placement sequence | BlockReach and Scaffold block-use context |
| `Unified_Protocol` | packet sequence, item interaction sequence | packet/inventory-related provider flags routed through the same bus |
| `Unified_World` | mining/world interaction | world-interaction and X-ray-related provider signals |

A source is mapped to one domain and one evidence family. Multiple reports from the same family do not masquerade as independent checks.

## Shared evidence policy

- Rolling evidence window: **18 seconds**.
- Same-source ingestion cooldown: **900 ms**.
- Unified domain output cooldown: **12 seconds**.
- Movement: two independent families and score at least **2.35**, or at least three repeats from one source with score at least **3.30**.
- Combat: two independent families and score at least **2.45**, or at least three repeats from one source with score at least **3.40**.
- Interaction: two independent families and score at least **2.10**, or at least two repeats from one source with score at least **2.30**.
- Protocol: two independent families and score at least **2.35**, or at least three repeats from one source with score at least **3.30**.
- World: two independent families and score at least **2.20**, or at least three repeats from one source with score at least **3.15**.

GrimAC-origin evidence has a higher source weight than the native low-level review sensors. Scores are not a probability that a player is cheating; they are an evidence-fusion threshold.

## Movement model fusion

The unified world-tick sampler uses three independent views of the same accepted server position history.

### 1. Horizontal friction/carry model

For each server tick it computes horizontal displacement and predicts carry using:

- ground drag derived from the support block's slipperiness, multiplied by the vanilla ground drag factor;
- airborne drag of 0.91;
- an acceleration allowance scaled by the player's effective movement speed.

The friction residual is the observed horizontal displacement minus predicted carry.

### 2. Absolute movement envelope

A separate upper envelope is calculated from the server-observed effective movement speed, with additional tolerance for high-friction surfaces. A horizontal speed sample is suspicious only when both the carry model and the absolute envelope disagree, after context and impulse grace checks.

Seven accumulated suspicious samples are required before a `Physics_Speed` signal is submitted.

### 3. Vertical gravity/drag and wall-contact model

The vertical predictor uses the vanilla gravity/drag recurrence:

`predictedDy = (previousDy - 0.08) × 0.98`

Sustained unsupported hover/ascent contributes to the vertical family. Six samples are required for `Physics_Fly`. Repeated upward movement while in horizontal wall contact, outside climbable/valid contexts, contributes to the wall family; five samples are required for `Physics_Spider`.

### Context and grace handling

Creative, spectator, granted flight, Elytra, swimming/water, climbing, vehicles, sleep, levitation, slow falling and Dolphin's Grace are excluded from the movement model. Large server corrections/teleports reset prediction history. High-friction surfaces widen the horizontal envelope. Sudden impulses and large movement discontinuities pause the horizontal speed sample instead of counting them as ordinary acceleration.

This is a conservative predictor, not a byte-for-byte port of Grim or Axyron. It does not currently model every possible collision box, piston path, explosion vector, vehicle or custom-mod block. Dedicated-server testing is needed before changing any thresholds.

## Combat model fusion

The existing CombatRateCheck remains a sensor, not the adjudicator. It submits a combined KillAura signal after it has considered:

- wrapped yaw and pitch deltas separately;
- repeated rotation values, entropy and angular acceleration;
- angle from the player's look vector to the target hitbox centre over a rolling window;
- attack interval distribution and coefficient of variation;
- target changes relative to intervening look/movement updates;
- repeated high-angle accepted hits.

AutoClicker cadence is its own family, so a high click rate alone is not treated as KillAura. The unified engine can combine aim, cadence, reach and movement context with other sources.

After vanilla has routed an accepted attack, the unified engine also measures the shortest distance from the player's eye to the target's server-side bounding box. Repeated out-of-envelope accepted attacks can contribute entity-range evidence; one sample is insufficient and a tolerance is retained for latency and hitbox shape.

## Interaction model fusion

BlockReach samples server-side block-use hit positions against the player's server interaction range with a tolerance and a rolling sample requirement. Scaffold uses repeated placements while moving and view-to-hit geometry. Both are review signals; neither cancels a placement, changes the world, or applies a setback.

## Administration and persistence

- Operators see domain-level messages such as `Birleşik Hareket`, `Birleşik Combat` and `Birleşik Etkileşim`, not one message for every source detector.
- Per-player alert cooldown remains shared.
- Stored counters use only `Unified_*` keys for the new automatic-ban threshold. Legacy alpha.25 per-check counters remain in the file for historical reference but do not cause an immediate ban after upgrading.
- Automatic ban remains **off by default**.
- `/baranac status` reports the unified engine and GrimAC runtime state.

## Source/compatibility decisions

The reviewed sources included Vulcan, Matrix, Spartan, BloodAC, AxyronAC, LightSirius and Ocean. Their useful categories informed the independent signal layout: friction/context, movement prediction, block effects, rotation/target history, reach, placement and evidence windows. Their Bukkit/Paper/ProtocolLib/PacketEvents APIs and unlicensed source assets were not imported into Fabric.

PandaAC remains excluded from the nested distribution to avoid a second packet/movement Mixin runtime. GrimAC is the sole external engine packaged inside the single BaranAC JAR; its successful flags are routed into the unified evidence bus.

## Validation boundary

GitHub Actions build and JAR-integrity checks prove compilation and packaging, not real-play accuracy. Required runtime checks still include vanilla sprint/jump, speed effects, ice/slime/honey, knockback, piston/explosion movement, water/climbing/Elytra, high ping, combat styles, reach interactions, Scaffold patterns, chunk streaming and MSPT under realistic load.

All new native signals are staff-review signals. Do not enable automatic punishment until those tests have been run and the evidence thresholds have been tuned from legitimate-player traces.


## Alpha.27 provider expansion

Alpha.27 adds native server telemetry for three previously under-covered surfaces:

1. **Movement timing:** `ServerPlayNetworkHandlerMixin` forwards each post-vanilla movement packet to the shared engine. A rolling 1.5-second window must exceed 48 processed packets before a Timer signal is submitted. The unified evidence window and repeated-source policy still decide whether the domain is emitted.
2. **Phase:** the world-tick sampler uses the block-only collision query for the player's bounding box. Four consecutive overlap samples are needed; movement exclusions, teleports, and dimension changes reset the trace.
3. **Block actions:** `WorldInteractionCheck` records accepted block-item use cadence for FastPlace. `WorldMiningCheck` listens to Fabric's server-side AFTER block-break callback, so it only observes successful server-accepted breaks. A rolling fast-break window and same-world-tick multi-break feature are submitted as separate world evidence families.

These additions remain advisory. They do not cancel packets, stop block breaks, teleport players, or ban directly. The unified domain score is a heuristic evidence score, not a probability.

### Runtime coverage statement

Alpha.27 covers common movement, combat, block-interaction, block-mining and chunk-obfuscation paths. It does **not** claim a complete native detector for every client modification. Protocol/inventory exploit coverage remains provider-dependent; X-ray handling is primarily data obfuscation; NoFall/NoSlow/knockback checks rely on the bundled GrimAC provider where present. Stable upstream defaults are retained; GrimAC experimental checks are not force-enabled. Live-server testing is still required for modded movement, high latency, unusual block shapes, haste/efficiency tools and custom item behavior.


## Alpha.28 — Anti-Xray packet-size safety

The alpha.27 crash report identified the block-state PalettedContainer.Data.writePacket call inside the ChunkSection.toPacket Anti-Xray redirect. Minecraft 1.21.4 reserves chunk-section bytes from the original section packet sizes before the redirect runs. A replacement block state absent from the source section palette can force a local-palette resize and increase the serialized size beyond that reservation.

The revised sanitizer scans the same 16×16×16 section for an opaque, non-target block state already present there; uses the most frequent such state as the obfuscation value, avoiding a new palette entry; requires masked.getPacketSize() == original.getPacketSize() before returning; and returns the original container if no suitable existing state is available or if the masked palette's serialized size differs in either direction.

This preserves the original section's buffer budget and prefers skipping obfuscation over crashing chunk serialization. It does not change the biome palette, and the Mixin continues to target only the block-state PalettedContainer.writePacket call.


## Alpha.29 — chunk packet byte-length invariant

The Anti-Xray replacement palette is now accepted only when its encoded packet size is exactly equal to the original palette's size. A larger or smaller result falls back to the original data. This maintains the vanilla section layout and avoids shifting bytes consumed by subsequent chunk sections. The client-side `level_chunk_with_light` message still needs confirmation against the nested client decoder exception and the matching server log.


## Alpha.30 — X-ray evidence families

The World domain now receives two native X-ray-related evidence sources:

- Xray / family hidden-data-access: each distinct attempt to break a currently fully-obscured ore is checked before the break. A nine-point outline raycast allows any legitimate visible sample; if all samples are blocked or out of range, the server cancels and resyncs the masked state. Unique attempts are submitted to the existing per-source cooldown and repeated-evidence policy.
- OreMiningPattern / family ore-mining-pattern: a bounded rolling history of up to 256 unique block positions across five minutes. It submits a low-weight observation only after at least 48 mined positions, 10 ore positions, and an ore share of 20% or more. This heuristic alone is not a violation; it is intended to add context alongside independent hidden-access evidence.

Neither provider bans or kicks. Both enter PlayerViolationService.flag and the existing UnifiedDetectionEngine path. The default antixray.detector.enabled=true setting controls evidence collection; disabling it does not disable chunk obfuscation or the server-side hidden-ore break prevention.

The hidden-ore prevention is intentionally restricted to ores that BaranAC is already obfuscating. It does not block ordinary mining of exposed ores, containers, beds, or unrelated blocks. Its ray tests use the server's block outline and interaction-range allowance; runtime tuning still requires legitimate mining and latency tests.

## Alpha.31 — chunk serialization error isolation

The block-state palette interceptor now treats the entire sanitize-and-write sequence as a guarded operation. If `AntiXrayPacketContext.sanitize` or the masked palette writer throws a RuntimeException, BaranAC restores the `PacketByteBuf.writerIndex`, logs a rate-limited stack trace, increments the fallback counter and writes the untouched source palette. A failure from the vanilla source-palette write itself is allowed to propagate rather than being hidden or retried indefinitely.

The `ChunkData.writeSections` wrapper uses MixinExtras `@WrapMethod` to establish the current chunk context and always calls `AntiXrayPacketContext.end()` from `finally`. This prevents a thrown chunk-section write from leaving a stale ThreadLocal reference that could be observed by a later section serialization on the same thread.

This is a packet-availability fallback: if the Anti-Xray transform throws, the affected block-state palette is sent unchanged. The fallback prioritizes successful vanilla serialization over obfuscation for that section and records the event for diagnosis.