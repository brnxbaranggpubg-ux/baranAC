## BaranAC 0.1.0-alpha.21

- Adds server-side Anti-Xray obfuscation for ores, chests, trapped chests, barrels, shulker boxes and beds.
- Masks concealed block states during chunk serialization without mutating the server world.
- Filters single-block, multi-block and block-entity update packets.
- Reveals a protected block to the breaker when a neighbouring block is mined and the target becomes exposed.
- Adds `/baranac antixray on|off` and per-category properties for ores, containers and beds.
- Bumps the embedded mod version to alpha.21.

Validation: GitHub Actions compilation and JAR metadata verification are required. Live 1.21.4 server tests remain necessary, especially around chunk reloads, block-entity visibility and exposure edge cases.
