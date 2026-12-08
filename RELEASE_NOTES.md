## BaranAC 0.1.0-alpha.18

- Updates the bundled GrimAC Fabric engine to 2.3.75-2771209, including vanilla Elytra rocket-boost movement prediction.
- Removes reliance on the older permissive Elytra/firework uncertainty approximation; legitimate vanilla rocket boosts remain governed by the game physics prediction.
- Keeps GrimAC TimerA and TickTimer checks active and forwards their flags to BaranAC's private operator review alerts.
- Keeps TimerA's default 120 ms latency drift rather than imposing a crude fixed movement-packet cap.
- Pins the exact GrimAC Modrinth version ID and verifies its SHA-512 before packaging.

Alpha status: GitHub Actions verifies compilation, nested dependency compatibility and packaging. A live 1.21.4 dedicated-server test is still required to validate firework edge cases, Timer flags and false-positive behavior.
