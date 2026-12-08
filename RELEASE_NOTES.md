## BaranAC 0.1.0-alpha.11

- Added pinned Panda Anti-Exploit 1.0.2_1.21.4 as a nested Fabric server mod; build verifies its SHA-512.
- Retained GrimAC as the main movement simulation engine and Fabric API as a nested dependency.
- Added supplementary alert-only KillAura/AutoClicker telemetry for rapid target switching, repeated unusual hit angles and regularized attack timing.
- Added clickable operator alerts with per-module persistent X counters and an inspect/teleport workflow.
- Added admin inventory menu, test NPC, unarmed AI practice mobs and defensive/food practice kit.
- Added PvP arena corner selection and optional PvP damage restriction.
- Added manual ban/pardon controls and opt-in automatic bans (off by default).
- Added persistent violation counters and review log.

Alpha status: compilation and packaging are verified by GitHub Actions; a live dedicated-server test is still required. Heuristic signals can be false positives; keep auto-ban off until the server has been tested and thresholds tuned.
