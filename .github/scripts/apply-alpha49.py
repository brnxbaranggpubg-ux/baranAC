from pathlib import Path

def replace_once(path: str, old: str, new: str) -> None:
    file = Path(path)
    source = file.read_text(encoding="utf-8")
    if new in source:
        print(f"Already applied: {path}")
        return
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one anchor in {path}, found {count}: {old[:100]!r}")
    file.write_text(source.replace(old, new, 1), encoding="utf-8")
    print(f"Applied Alpha.49 update: {path}")

replace_once(
    "src/main/java/com/baranac/checks/TimerEvidencePolicy.java",
    "private static final double MAX_MEAN_INTERVAL_MILLIS = 43.5D;\n    private static final double MAX_INTERVAL_CV = 0.30D;",
    "private static final double MAX_MEAN_INTERVAL_MILLIS = 47.0D;\n    private static final double MAX_INTERVAL_CV = 0.65D;"
)
replace_once(
    "src/main/java/com/baranac/mixin/ServerPlayNetworkHandlerMixin.java",
    "        UnifiedDetectionEngine.recordMovementPacket(player);",
    "        UnifiedDetectionEngine.recordMovementPacket(player, packet.changesPosition());"
)
replace_once(
    "src/main/java/com/baranac/checks/UnifiedDetectionEngine.java",
    "    public static void recordMovementPacket(ServerPlayerEntity player) {\n        if (!eligible(player)) return;",
    "    public static void recordMovementPacket(ServerPlayerEntity player, boolean positionChanged) {\n        if (!positionChanged || !eligible(player)) return;"
)
replace_once(
    "src/main/java/com/baranac/checks/UnifiedDetectionEngine.java",
    "            double weight = name.startsWith(\"grim_\") ? 1.45D : 1.20D;",
    "            double weight = name.startsWith(\"grim_\") ? 1.45D\n                    : name.contains(\"timer\") ? 1.35D : 1.20D;"
)

test = """package com.baranac.checks;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TimerEvidencePolicyTest {
    @Test
    void ordinaryTwentyTickPerSecondTrafficIsNotSuspicious() {
        long[] times = new long[41];
        for (int i = 0; i < times.length; i++) times[i] = i * 50_000_000L;
        assertFalse(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void sustainedTwentyTwoPacketsPerSecondIsFlagged() {
        long[] times = new long[37];
        for (int i = 0; i < times.length; i++) times[i] = i * 45_000_000L;
        assertTrue(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void sustainedFastPacketsWithNetworkJitterAreStillFlagged() {
        long[] times = new long[37];
        long elapsed = 0L;
        for (int i = 0; i < times.length; i++) {
            times[i] = elapsed;
            elapsed += i % 2 == 0 ? 20_000_000L : 60_000_000L;
        }
        assertTrue(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void ordinaryRateWithJitterIsNotSuspicious() {
        long[] times = new long[37];
        long elapsed = 0L;
        for (int i = 0; i < times.length; i++) {
            times[i] = elapsed;
            elapsed += i % 2 == 0 ? 30_000_000L : 70_000_000L;
        }
        assertFalse(TimerEvidencePolicy.evaluate(times).suspicious());
    }

    @Test
    void shortPacketBurstIsNotEnough() {
        long[] times = new long[36];
        for (int i = 0; i < times.length; i++) times[i] = i * 10_000_000L;
        assertFalse(TimerEvidencePolicy.evaluate(times).suspicious());
    }
}
"""
Path("src/test/java/com/baranac/checks/TimerEvidencePolicyTest.java").write_text(test, encoding="utf-8")
print("Updated Timer policy, packet hook, unified evidence weighting and regression tests.")
