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
