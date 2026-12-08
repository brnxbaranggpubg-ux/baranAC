## BaranAC 0.1.0-alpha.17

- Adds a server-side Spider movement heuristic for sustained upward movement against ordinary walls without a climbable block.
- Requires multiple consecutive movement ticks; a single jump is not enough to flag.
- Excludes creative/spectator flight, elytra, swimming/water, climbable blocks, vehicles and levitation.
- Spider flags are recorded in operator review counters and private clickable staff alerts.
- Clears per-player Spider tracking state when a player disconnects.

Alpha status: compilation and packaging are verified by GitHub Actions. A live dedicated-server test is still required to tune false-positive behavior and verify Spider detection against actual clients.
