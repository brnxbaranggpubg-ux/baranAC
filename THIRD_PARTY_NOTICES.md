# Third-party notices

## BaranAC

- Project: BaranAC
- License: GPL-3.0-only
- Source: https://github.com/brnxbaranggpubg-ux/baranAC

## GrimAC Fabric provider

- Component: GrimAC Fabric 2.3.75-2771209
- Modrinth version ID: `ChA1smDc`
- License declared by the upstream release metadata: GPL-3.0-or-later
- Exact upstream source commit used for provenance: `27712090a6fee4bb9a7411b46b4c28e3dff62854`
- Source URL: https://github.com/GrimAnticheat/Grim/tree/27712090a6fee4bb9a7411b46b4c28e3dff62854
- The matching upstream source snapshot is attached to each BaranAC alpha release as `GrimAC-2.3.75-2771209-source.zip`.
- A separate copy of the GPL version 3 license text is included in the BaranAC JAR at `META-INF/licenses/LICENSE_GrimAC`; the pinned component metadata is at `META-INF/baranac/grim-version.txt`.

GrimAC is the bundled third-party server-side movement/packet provider. BaranAC does not represent the upstream GrimAC code as original BaranAC code. The upstream source archive and attribution are provided separately from the BaranAC-native integration source JAR.

## Fabric API

- Component: Fabric API `0.119.4+1.21.4` (compile-time API baseline)
- License: Apache-2.0
- Source: https://github.com/FabricMC/fabric
- Runtime distribution: **not bundled** inside BaranAC. Install Fabric API as a separate server mod. BaranAC declares an external runtime dependency with minimum version `>=0.119.4`.

This avoids shipping a second Fabric API aggregate JAR when the server already installs Fabric API. The target Minecraft version remains 1.21.4; use a Fabric API build compatible with Minecraft 1.21.4.

## Other reviewed projects

Projects listed in `SOURCES_REVIEW.md` and `AC_AUDIT_2026-12-08.md` were screened for platform compatibility and license terms. Their source code, binary assets and proprietary components are not bundled in BaranAC unless explicitly listed above.
