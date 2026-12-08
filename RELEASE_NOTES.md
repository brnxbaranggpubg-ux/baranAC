## BaranAC 0.1.0-alpha.14

- Documents compatibility with authenticated and offline-mode Fabric servers.
- Clarifies that BaranAC never disables account authentication automatically; offline mode must be deliberately enabled by the server owner in `server.properties`.
- Adds the offline-mode identity-spoofing and authentication warning to the installation documentation.
- Keeps the existing anti-cheat bundle and server-side administration features unchanged.

Alpha status: this release verifies compilation and packaging through GitHub Actions. A live dedicated-server runtime test is still required. Offline mode does not authenticate Minecraft account identities; use an appropriate login/authentication arrangement when allowing offline-mode access.
