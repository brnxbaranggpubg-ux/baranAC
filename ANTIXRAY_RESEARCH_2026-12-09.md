# Open-source Anti-Xray and anti-cheat review — 2026-12-09

## Scope and honesty about coverage

BaranAC targets **Minecraft Java 1.21.4, Fabric server-side, Java 21**. This review screened directly relevant Anti-Xray repositories and broader anti-cheat project catalogues, then inspected source components where the algorithm was useful.

Two public check catalogues advertise **130+ checks** and **175 rule paths** respectively. Those figures are the projects' published/catalogued counts; they are not a claim that every one of those individual code paths was read, tested, or found compatible. Source-level review was focused on the Anti-Xray, hidden block access, chunk packet rewrite, mining-history and block line-of-sight components listed below.

## Reviewed projects and decisions

| Project | Published platform / licence | Relevant design or observation | BaranAC decision |
|---|---|---|---|
| [DrexHD/AntiXray](https://github.com/DrexHD/AntiXray) | Fabric/Forge project; MIT | Engine modes 1/2/3, hidden/replacement block pools, dimension-specific settings, update radius, block tags and layer-oriented replacement selection. README identifies it as a Fabric/Forge port of Paper's Anti-Xray patch. | Adopt the design distinction between hidden targets and safe replacement states. Retain BaranAC's existing-palette-only mask selection and exact packet-size invariant; do not transplant its version-specific packet internals. |
| [MeowAnti-Xray](https://github.com/xiaoyiluck666/MeowAnti-Xray) | Fabric/NeoForge; MIT | Per-dimension hidden/replacement lists, reveal updates for mining and explosions, optional async rewrite, bounded work/permit capacity, configuration validation and profiling. Its current published compatibility targets Minecraft 26.x / Java 25, not BaranAC's 1.21.4 / Java 21. | Use the bounded-work, visibility-reveal, config-validation and profiling ideas as design references. Do not copy its current-version APIs or asynchronous packet pipeline. |
| [AntiXRY](https://github.com/Amirmkordi/AntiXRY) | Fabric; Apache-2.0; listed for Minecraft 1.21.10 | Counts mined ores and uses surrounding-block visibility as a hidden-ore signal. | Use only the idea of hidden ore access as one evidence input. BaranAC adds server-side pre-break ray validation, unique-position tracking and multi-signal review instead of relying on a raw ore count. |
| [ChunkVeil](https://github.com/DeKaeyman/ChunkVeil) | Paper + ProtocolLib; MIT | Packet-level chunk obfuscation, view-ray handling, reveal budgets, packet-protection health and dedicated rewrite/reveal/ray/lifecycle tests. | Platform APIs are not Fabric-compatible. Reuse the safety concepts: fail-open fallback, bounded state, visibility-aware reveals and explicit tests. |
| [PandaAntiExploit](https://github.com/TreeOfSelf/PandaAntiExploit) | Fabric; CC0-1.0; includes 1.21.4 compatibility | Source inspected in its block-break callback and block utility. It checks server-side block visibility/range with multiple sample points and repairs ghost-block client state after a rejected mining action. | Reimplement the line-of-sight/range idea using Yarn 1.21.4 APIs inside BaranAC. Do not add Panda's JAR or Mixin stack; Panda was previously removed to avoid overlapping packet/movement hooks with the bundled GrimAC runtime. |
| [Earthcomputer/anti-xray](https://github.com/Earthcomputer/anti-xray) | Fabric; MIT; older Minecraft target | Palette/chunk-packet interception approach. | Historical reference only; not a 1.21.4 drop-in. BaranAC retains its own narrowly targeted block-state palette redirect. |
| [AntiXrayViewer](https://github.com/RiseShieldDev/AntiXrayViewer) | Bukkit/Paper plugin | Mining-history evidence and time-series/admin review recordings. | Keep the distinction between prevention and staff review. Do not transplant Bukkit recording or scheduler code. |
| [Oreveil](https://github.com/soymods/oreveil) | License metadata is NOASSERTION | Paper packet rewrite and hidden ore replacement approach. | No source code copied because an explicit redistribution license was not established. |
| [xray-fix](https://github.com/esaiaswestberg/xray-fix) | No explicit SPDX licence verified in this review | Paper/ProtocolLib ore obfuscation and replacement concepts. | No source code copied; platform and licence status are not suitable for direct reuse. |
| [NoSkillAntiCheat](https://github.com/NoSkill-Development/NoSkillAntiCheat) | Paper-family project | Public project metadata advertises 130+ checks, including X-ray / mining-related categories. | Catalogue taxonomy only. It is not a Fabric 1.21.4 module source. |
| [LinoAC](https://github.com/LinoAC/LinoAC) | Paper/Spigot family | Public project metadata advertises 175 rule paths. | Catalogue taxonomy only. The count is not a compatibility or correctness guarantee. |
| [Fragments AntiCheat](https://modrinth.com/mod/fragments-anticheat) | Fabric; MIT; client + server | Mod/hash whitelist enforcement; client component is required. | Not a server-side X-ray packet protection system; no code imported. |
| [Vigil](https://github.com/vylorq/anti-cheat) | Fabric server-side; newer 1.21.11 target | Broad anti-cheat taxonomy for a later Minecraft version. | Compatibility reference only; do not bundle a different target-version Mixin/runtime. |
| [PRAXIC](https://github.com/jrxmod/praxic) | Fabric server-side; newer 1.21.11 target | Broad movement/combat/world/inventory/packet taxonomy for a later Minecraft version. | Compatibility reference only; no direct runtime import. |
| [GrimAC](https://github.com/GrimAnticheat/Grim) | GPL-3.0; existing bundled provider | Server movement/simulation and packet evidence. | Already pinned and embedded inside the single BaranAC JAR. It is not a replacement for Anti-Xray chunk obfuscation. |

## Upstream algorithm references

- [Paper Anti-Xray documentation](https://docs.papermc.io/paper/anti-xray/) describes three engine modes, hidden and replacement block pools, height/update-radius controls and per-world configuration. The mode distinction informed the design, but Paper NMS code is not compiled into this Fabric mod.
- The [DrexHD README](https://github.com/DrexHD/AntiXray#readme) documents engine modes and the hidden-only ore tag. That supports the distinction between blocks to conceal and blocks suitable as fake replacements.
- Fabric's 1.21.4 [PlayerBlockBreakEvents](https://maven.fabricmc.net/docs/fabric-api-0.119.2+1.21.4/net/fabricmc/fabric/api/event/player/PlayerBlockBreakEvents.html) provides a server-side BEFORE callback that can cancel a break and a CANCELED callback for client resynchronization.
- Yarn 1.21.4 exposes player block interaction range, outline shapes, raycast context and hit results. BaranAC uses those target-version APIs rather than a Paper/ProtocolLib packet hook.

## Alpha.30 integration

1. **Chunk obfuscation remains palette-safe.** Only block-state palettes are redirected. A replacement is accepted only when its encoded packet size exactly equals the original. If the sanitized write throws, BaranAC rewinds the packet writer index and retries the original vanilla palette.
2. **Loaded-neighbour boundary handling.** A neighbour across a chunk edge is inspected only if that chunk is already loaded. Packet serialization never forces a chunk load. If the adjacent chunk is not loaded, BaranAC fails open at that edge.
3. **Hidden ore break prevention.** Only ore blocks that are currently fully obfuscated are checked. Nine sample points on the target outline are raycast from the authoritative server eye position. One visible sample permits the break; if none is visible within the block interaction-range allowance, the break is canceled.
4. **Safe cancellation resync.** The CANCELED event sends the mask state when the ore remains hidden; it does not send the real ore state or hidden block-entity data to the player.
5. **Evidence-only X-ray review.** Each distinct blocked hidden-ore attempt is submitted as Xray evidence. A separate rolling ore-yield heuristic requires at least 48 unique broken positions, at least 10 ores and a 20% ore share. The unified evidence engine, not this provider, decides whether repeated or independent evidence is enough to emit a staff alert. No provider directly bans a player.
6. **Bounded per-player state.** Both attempt and mining histories are time-pruned and capped at 256 entries; disconnect cleanup removes the state.
7. **Operator visibility.** /baranac status exposes the X-ray detector state and the count of palette-rewrite fallbacks. /baranac antixray-detection on|off controls evidence gathering separately from the Anti-Xray packet protection.

## Deliberate non-integrations

- No Paper, Spigot, ProtocolLib, Bukkit scheduler or NeoForge-specific class is added to the Fabric runtime.
- No project with missing/unclear licence metadata is copied.
- No new third-party Anti-Xray JAR is nested inside BaranAC.
- No unbounded async chunk-rewrite executor is introduced. Chunk packet rewriting remains on vanilla's serialization path with bounded work, exact-size invariants and fail-open fallback.
- The low-confidence ore-yield feature is not used as standalone proof and does not create its own punishment path.

## Validation still required

The JUnit tests cover the ore-yield threshold boundaries, not all Minecraft world states. CI must also compile against Minecraft 1.21.4 / Yarn build.8 / Fabric API 0.119.4 / Java 21, run JUnit, verify the embedded GrimAC hash, verify the mod version inside the JAR, and validate ZIP integrity.

Live testing remains necessary for exposed ores, caves, chunk boundaries with loaded/unloaded neighbours, high ping, mining with Efficiency/Haste, Silk Touch, custom ore blocks, containers, explosions, canceled mining resync, clients using X-ray/freecam variants, and chunk streaming while players cross section/chunk boundaries. The default auto-ban setting remains off.