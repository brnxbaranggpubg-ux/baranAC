package com.baranac.checks;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Correlates repeated server-observed item-use release/restart cycles with
 * accepted movement. It emits review evidence only; it never setbacks or bans.
 */
public final class NoSlowPacketCheck {
    private static final long WINDOW_NANOS = 2_000_000_000L;
    private static final long RESTART_WINDOW_NANOS = 500_000_000L;
    private static final long REPORT_COOLDOWN_NANOS = 2_000_000_000L;
    private static final int REQUIRED_MOVING_SAMPLES = 5;
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private NoSlowPacketCheck() {}

    public static void recordRelease(ServerPlayerEntity player) {
        if (!eligible(player) || !player.isUsingItem()) return;
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
        synchronized (state) {
            state.pendingReleaseNanos = System.nanoTime();
        }
    }

    public static void recordStart(ServerPlayerEntity player) {
        if (!eligible(player) || !player.isUsingItem()) return;
        long now = System.nanoTime();
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
        synchronized (state) {
            if (state.pendingReleaseNanos != 0L
                    && now - state.pendingReleaseNanos >= 0L
                    && now - state.pendingReleaseNanos <= RESTART_WINDOW_NANOS) {
                state.completedCycles.addLast(now);
            }
            state.pendingReleaseNanos = 0L;
            trim(state, now);
        }
    }

    /** Called only for accepted position-changing movement packets. */
    public static void recordMovement(ServerPlayerEntity player) {
        if (!eligible(player)) return;
        long now = System.nanoTime();
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
        boolean report = false;
        String evidence = "";
        synchronized (state) {
            Vec3d position = player.getPos();
            if (state.lastPosition == null || state.lastWorld != player.getWorld()) {
                state.lastPosition = position;
                state.lastWorld = player.getWorld();
                return;
            }
            double delta = Math.hypot(position.x - state.lastPosition.x,
                    position.z - state.lastPosition.z);
            state.lastPosition = position;
            trim(state, now);

            if (state.completedCycles.size() >= 4 && delta > 0.12D) {
                state.movingSamples = Math.min(16, state.movingSamples + 1);
                state.movementTotal += delta;
            } else {
                state.movingSamples = Math.max(0, state.movingSamples - 1);
                if (state.movingSamples == 0) state.movementTotal = 0.0D;
            }

            double average = state.movingSamples == 0
                    ? 0.0D : state.movementTotal / state.movingSamples;
            if (NoSlowPacketEvidencePolicy.shouldSignal(
                    state.completedCycles.size(), state.movingSamples, average)
                    && now - state.lastReportNanos >= REPORT_COOLDOWN_NANOS) {
                state.lastReportNanos = now;
                report = true;
                evidence = "repeated accepted item-use release/restart cycles correlated with movement; "
                        + "cycles=" + state.completedCycles.size()
                        + "; moving-samples=" + state.movingSamples
                        + "; average-horizontal-delta=" + String.format(java.util.Locale.ROOT, "%.3f", average)
                        + "; review-only";
                state.movingSamples = 0;
                state.movementTotal = 0.0D;
            }
        }
        if (report) UnifiedDetectionEngine.submit(player, "Packet_NoSlowCycle", evidence);
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private static void trim(State state, long now) {
        while (!state.completedCycles.isEmpty()
                && now - state.completedCycles.peekFirst() > WINDOW_NANOS) {
            state.completedCycles.removeFirst();
        }
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return player != null && player.isAlive() && !player.isCreative()
                && !player.isSpectator() && !player.hasVehicle() && !player.isSleeping();
    }

    private static final class State {
        private final ArrayDeque<Long> completedCycles = new ArrayDeque<>();
        private long pendingReleaseNanos;
        private long lastReportNanos;
        private int movingSamples;
        private double movementTotal;
        private Vec3d lastPosition;
        private net.minecraft.world.World lastWorld;
    }
}
