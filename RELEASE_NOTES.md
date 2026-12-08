## BaranAC 0.1.0-alpha.16

- Adds a bridge from successful GrimAC check-alert callbacks into BaranAC review counters and logs.
- Forwards GrimAC movement checks, including Speed/Simulation and NoSlow, to private in-game messages for online operators.
- Adds a clearly marked private alert with a clickable teleport-and-review action.
- Expands inspection summaries to include all stored GrimAC check counters.
- Improves /baranac status to verify GrimAC's meta-mod and its Fabric runtime module.
- Keeps GrimAC's native movement prediction and check thresholds unchanged.

Alpha status: GitHub Actions verifies compilation and packaging. A live dedicated-server test is still required to confirm in-game movement flags, private operator notifications, and the clickable teleport/review flow.
