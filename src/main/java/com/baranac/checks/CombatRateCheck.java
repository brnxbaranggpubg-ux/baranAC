package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

public final class CombatRateCheck {
    private static final long WINDOW = TimeUnit.SECONDS.toNanos(1);
    private static final long TARGET_WINDOW = TimeUnit.MILLISECONDS.toNanos(1_500);
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private CombatRateCheck() {}

    public static void recordAttack(ServerPlayerEntity player, Entity target) {
        if (!BaranConfig.isEnabled() || player.isCreative() || player.isSpectator() || target == null) return;
        long now = System.nanoTime();
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());

        boolean fastRate;
        boolean targetSwitching;
        boolean impossibleAngle;
        boolean regularTiming;
        synchronized (state) {
            while (!state.attacks.isEmpty() && now - state.attacks.peekFirst() > WINDOW) state.attacks.removeFirst();
            state.attacks.addLast(now);
            while (!state.targets.isEmpty() && now - state.targets.peekFirst().time > TARGET_WINDOW) state.targets.removeFirst();
            state.targets.addLast(new TargetHit(target.getUuid(), now));
            Set<UUID> distinct = new HashSet<>();
            for (TargetHit hit : state.targets) distinct.add(hit.target);
            targetSwitching = distinct.size() >= 5;
            fastRate = state.attacks.size() >= BaranConfig.maxAttacksPerSecond();

            if (!state.times.isEmpty()) {
                long interval = now - state.times.peekLast();
                if (interval > TimeUnit.MILLISECONDS.toNanos(20) && interval < TimeUnit.MILLISECONDS.toNanos(160)) {
                    state.intervals.addLast(interval);
                    while (state.intervals.size() > 20) state.intervals.removeFirst();
                } else {
                    state.intervals.clear();
                }
            }
            state.times.addLast(now);
            while (state.times.size() > 22) state.times.removeFirst();

            regularTiming = false;
            if (state.intervals.size() >= 18) {
                double mean = state.intervals.stream().mapToDouble(Long::doubleValue).average().orElse(0);
                double variance = state.intervals.stream().mapToDouble(v -> (v - mean) * (v - mean))
                        .average().orElse(Double.MAX_VALUE);
                regularTiming = mean > 0 && Math.sqrt(variance) / mean < 0.035;
            }
            var direction = player.getRotationVec(1.0F).normalize();
            var towardTarget = target.getBoundingBox().getCenter().subtract(player.getEyePos()).normalize();
            boolean angle = direction.dotProduct(towardTarget) < -0.15;
            if (angle) state.impossibleAngles++;
            else if (state.impossibleAngles > 0) state.impossibleAngles--;
            impossibleAngle = state.impossibleAngles >= 4;
        }

        if (fastRate) {
            PlayerViolationService.flag(player, "AutoClicker",
                    "tek saniyede " + BaranConfig.maxAttacksPerSecond() + "+ saldırı paketi");
        } else if (regularTiming) {
            PlayerViolationService.flag(player, "AutoClicker", "olağan dışı düzenli saldırı aralığı");
        }
        if (targetSwitching || impossibleAngle) {
            PlayerViolationService.flag(player, "KillAura",
                    targetSwitching ? "1.5 saniyede 5 farklı hedefe geçiş" : "tekrarlanan olağan dışı saldırı açısı");
        }
    }

    public static void clear(UUID playerId) { STATES.remove(playerId); }

    private static final class State {
        private final ArrayDeque<Long> attacks = new ArrayDeque<>();
        private final ArrayDeque<Long> times = new ArrayDeque<>();
        private final ArrayDeque<Long> intervals = new ArrayDeque<>();
        private final ArrayDeque<TargetHit> targets = new ArrayDeque<>();
        private int impossibleAngles;
    }
    private record TargetHit(UUID target, long time) {}
}