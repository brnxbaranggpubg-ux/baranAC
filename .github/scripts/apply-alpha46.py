from pathlib import Path

path = Path("src/main/java/com/baranac/checks/UnifiedDetectionEngine.java")
source = path.read_text(encoding="utf-8")
anchor = '        String name = source.toLowerCase(Locale.ROOT);\n'
marker = "        // BaranAC Alpha.46 accepted item-use signal mapping."
if marker in source:
    raise SystemExit("Alpha.46 classification mapping is already present.")
if source.count(anchor) != 1:
    raise SystemExit("Could not uniquely locate UnifiedDetectionEngine.classify insertion point.")
addition = """        // BaranAC Alpha.46 accepted item-use signal mapping.
        // These are low-confidence supporting signals, not standalone proof.
        if (name.contains("crystal")) {
            return new Classification(Domain.COMBAT, "crystal-item-use", 1.15D);
        }
        if (name.contains("anchor")) {
            return new Classification(Domain.INTERACTION, "anchor-item-use", 1.15D);
        }
        if (name.contains("firework")) {
            return new Classification(Domain.MOVEMENT, "glide-boost-use", 1.15D);
        }
        if (name.contains("potion") || name.contains("experience")) {
            return new Classification(Domain.PROTOCOL, "consumable-use", 1.15D);
        }
        if (name.contains("projectile")) {
            return new Classification(Domain.INTERACTION, "projectile-item-use", 1.15D);
        }
"""
path.write_text(source.replace(anchor, anchor + addition, 1), encoding="utf-8")
print("Alpha.46 item-use evidence families added to UnifiedDetectionEngine.")
