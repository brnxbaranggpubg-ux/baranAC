package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Existing combat telemetry, consolidated into one multi-signal review pipeline.
 * An isolated rotation, CPS sample, target switch or unusual hit angle is never
 * enough to create a KillAura flag.
 */
public final class CombatRateCheck {
    private static final long ONE_SECOND = TimeUnit.SECONDS.toNanos(1);
    private static final long TARGET_WINDOW = TimeUnit.MILLISECONDS.toNanos(2_000);
    private static final long ROTATION_WINDOW = TimeUnit.SECONDS.toNanos(4);
    private static final long EVIDENCE_WINDOW = TimeUnit.SECONDS.toNanos(6);
    private static final long ATTACK_SEQUENCE_WINDOW = TimeUnit.SECONDS.toNanos(4);
    private static final long KILLAURA_FLAG_COOLDOWN = TimeUnit.SECONDS.toNanos(6);
    private static final long AUTOCLICKER_FLAG_COOLDOWN = TimeUnit.SECONDS.toNanos(4);
    private static final int MAX_ROTATION_SAMPLES = 48;
    private static final int MAX_ATTACK_SAMPLES = 24;
    private static final double EVIDENCE_THRESHOLD = 5.2;

    private static final int ROTATION_FAMILY = 1;
    private static final int AIM_LOCK_FAMILY = 1 << 1;
    private static final int TIMING_FAMILY = 1 << 2;
    private static final int SWITCH_FAMILY = 1 << 3;
    private static final int OFF_ANGLE_FAMILY = 1 << 4;

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private CombatRateCheck() {}

    /** Called after the server processes movement/look packets. */
    public static void recordMovementPacket(ServerPlayerEntity player, boolean changedLook, boolean changedPosition) {
        if (!isEligiblePlayer(player)) return;

        long now = System.nanoTime();
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());

        synchronized (state) {
            Vec3d position = player.getPos();
            if (state.lastWorld != null && (state.lastWorld != player.getWorld()
                    || (state.lastPosition != null && position.squaredDistanceTo(state.lastPosition) > 64.0))) {
                state.resetForTeleport();
            }
            state.lastWorld = player.getWorld();
            boolean meaningfulMovement = changedPosition
                    && state.lastPosition != null
                    && position.squaredDistanceTo(state.lastPosition) > 1.0E-6;
            if (meaningfulMovement) {
                state.movementPacketsSinceAttack = Math.min(1000, state.movementPacketsSinceAttack + 1);
            }
            state.lastPosition = position;
            state.lastMovementAt = now;

            if (!changedLook) return;

            float yaw = player.getYaw();
            float pitch = player.getPitch();
            if (state.hasRotation) {
                double deltaYaw = wrapDegrees(yaw - state.lastYaw);
                double deltaPitch = pitch - state.lastPitch;
                if (Math.abs(deltaYaw) > 0.0001 || Math.abs(deltaPitch) > 0.0001) {
                    double accelerationYaw = Math.abs(deltaYaw - state.previousDeltaYaw);
                    double accelerationPitch = Math.abs(deltaPitch - state.previousDeltaPitch);
                    double targetError = currentTargetError(player, state, now);
                    state.rotations.addLast(new RotationSample(
                            deltaYaw, deltaPitch, accelerationYaw, accelerationPitch, targetError, now));
                    trimRotations(state, now);
                    state.previousDeltaYaw = deltaYaw;
                    state.previousDeltaPitch = deltaPitch;
                    // Count only a real angle change; no-op look packets are not rotation evidence.
                    if (Math.abs(deltaYaw) > 0.02 || Math.abs(deltaPitch) > 0.02) {
                        state.rotationPacketsSinceAttack =
                                Math.min(1000, state.rotationPacketsSinceAttack + 1);
                    }
                }
            }

            state.lastYaw = yaw;
            state.lastPitch = pitch;
            state.hasRotation = true;
        }
    }

    /**
     * Records an accepted ATTACK interaction and fuses rotation, target tracking,
     * attack cadence, target changes and movement/look packet sequence evidence.
     * This method only emits review signals; it does not cancel hits or punish.
     */
    public static void recordAttack(ServerPlayerEntity player, Entity target) {
        if (!isEligiblePlayer(player) || !(target instanceof LivingEntity livingTarget)
                || !livingTarget.isAlive() || target.isRemoved()
                || target.getWorld() != player.getWorld()) {
            return;
        }

        long now = System.nanoTime();
        State state = STATES.computeIfAbsent(player.getUuid(), ignored -> new State());
        double hitAngle = angleError(player, target);

        boolean shouldFlagKillAura;
        boolean shouldFlagAutoClicker;
        String killAuraEvidence;
        String autoClickerEvidence;

        synchronized (state) {
            if (state.lastWorld != null && state.lastWorld != player.getWorld()) {
                state.resetForTeleport();
            }
            state.lastWorld = player.getWorld();

            trimLongs(state.attacks, now, ONE_SECOND);
            state.attacks.addLast(now);
            boolean fastRate = state.attacks.size() >= BaranConfig.maxAttacksPerSecond();

            if (state.lastAttackAt != 0L) {
                long interval = now - state.lastAttackAt;
                if (interval >= TimeUnit.MILLISECONDS.toNanos(35)
                        && interval <= TimeUnit.MILLISECONDS.toNanos(2_000)) {
                    state.intervals.addLast(interval);
                    while (state.intervals.size() > MAX_ATTACK_SAMPLES) state.intervals.removeFirst();
                } else if (interval > TimeUnit.MILLISECONDS.toNanos(2_000)) {
                    state.intervals.clear();
                }
            }
            state.lastAttackAt = now;

            state.targetHits.addLast(new TargetHit(
                    target.getUuid(), now, state.rotationPacketsSinceAttack,
                    state.movementPacketsSinceAttack, hitAngle));
            trimTargetHits(state, now);
            state.attackEvents.addLast(now);
            trimLongs(state.attackEvents, now, ATTACK_SEQUENCE_WINDOW);

            state.rotationPacketsSinceAttack = 0;
            state.movementPacketsSinceAttack = 0;

            RotationProfile rotation = analyzeRotations(state.rotations);
            TimingProfile timing = analyzeTiming(state.intervals);
            TargetProfile targetProfile = analyzeTargetTracking(state.rotations);
            SequenceProfile sequence = analyzeTargetSequence(state.targetHits);
            OffAngleProfile offAngle = analyzeOffAngleHits(state.targetHits);

            boolean regularTiming = timing.stronglyRegular;
            shouldFlagAutoClicker = (fastRate || regularTiming)
                    && now - state.lastAutoClickerFlagAt >= AUTOCLICKER_FLAG_COOLDOWN;
            autoClickerEvidence = fastRate
                    ? "1 saniyelik saldirilar=" + state.attacks.size()
                    : String.format(Locale.ROOT,
                            "saldiri-araligi CV=%.3f, ornek=%d, ortalama=%.0fms",
                            timing.coefficientOfVariation, timing.samples, timing.meanMillis);

            int familyMask = 0;
            double evidencePoints = 0.0;
            StringBuilder reasons = new StringBuilder();

            if (rotation.mechanicalPattern) {
                familyMask |= ROTATION_FAMILY;
                evidencePoints += 1.35;
                appendReason(reasons, "rotasyon dagilimi");
            }
            if (targetProfile.stableTargetLock) {
                familyMask |= AIM_LOCK_FAMILY;
                evidencePoints += 1.55;
                appendReason(reasons, "hedef-kilit kararliligi");
            }
            if (timing.regularPattern) {
                familyMask |= TIMING_FAMILY;
                evidencePoints += 1.45;
                appendReason(reasons, "tekrarlayan saldiri zamanlamasi");
            }
            if (sequence.multiTargetWithoutLook) {
                familyMask |= SWITCH_FAMILY;
                evidencePoints += 1.85;
                appendReason(reasons, "rotasyon guncellemesi olmadan hedef gecisi");
            }
            if (offAngle.repeatedOffAngleHits) {
                familyMask |= OFF_ANGLE_FAMILY;
                evidencePoints += 2.1;
                appendReason(reasons, "tekrarlayan yuksek hedef-acisi");
            }

            decayEvidence(state, now);
            if (familyMask != 0) {
                state.evidence += evidencePoints;
                state.evidenceSamples.addLast(new EvidenceSample(now, familyMask));
            } else {
                state.evidence = Math.max(0.0, state.evidence - 0.35);
            }
            while (!state.evidenceSamples.isEmpty()
                    && now - state.evidenceSamples.peekFirst().time > EVIDENCE_WINDOW) {
                state.evidenceSamples.removeFirst();
            }

            int recentFamilies = 0;
            for (EvidenceSample sample : state.evidenceSamples) recentFamilies |= sample.familyMask;
            int familyCount = Integer.bitCount(recentFamilies);
            shouldFlagKillAura = state.attackEvents.size() >= 6
                    && familyCount >= 2
                    && state.evidence >= EVIDENCE_THRESHOLD
                    && now - state.lastKillAuraFlagAt >= KILLAURA_FLAG_COOLDOWN;

            killAuraEvidence = String.format(Locale.ROOT,
                    "birlesik-kanit=%.2f/%.1f, aile=%d, attack=%d, rotasyon=%d, hedef-ortalama=%.2f°, "
                            + "yaw-entropi=%.2f, pitch-entropi=%.2f, attack-CV=%.3f, hedef-gecis=%d, "
                            + "rotasyonsuz-gecis=%d, yuksek-acili-vurus=%d, son-hit-acisi=%.2f°; %s",
                    state.evidence, EVIDENCE_THRESHOLD, familyCount, state.attackEvents.size(),
                    rotation.samples, targetProfile.meanError, rotation.yawEntropy,
                    rotation.pitchEntropy, timing.coefficientOfVariation,
                    sequence.distinctTargets, sequence.switchesWithoutLook,
                    offAngle.count, hitAngle, reasons.length() == 0 ? "birlesik sinyal yok" : reasons);

            if (shouldFlagKillAura) {
                state.lastKillAuraFlagAt = now;
                state.evidence *= 0.30;
            }
            if (shouldFlagAutoClicker) state.lastAutoClickerFlagAt = now;
            state.lastTarget = target;
        }

        if (shouldFlagAutoClicker) {
            PlayerViolationService.flag(player, "AutoClicker", autoClickerEvidence);
        }
        if (shouldFlagKillAura) {
            PlayerViolationService.flag(player, "KillAura", killAuraEvidence);
        }
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private static boolean isEligiblePlayer(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && player != null
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.hasVehicle()
                && !player.isSleeping();
    }

    private static double currentTargetError(ServerPlayerEntity player, State state, long now) {
        if (state.lastTarget == null || now - state.lastAttackAt > TARGET_WINDOW
                || state.lastTarget.isRemoved() || state.lastTarget.getWorld() != player.getWorld()) {
            return Double.NaN;
        }
        return angleError(player, state.lastTarget);
    }

    private static double angleError(ServerPlayerEntity player, Entity target) {
        Vec3d toward = target.getBoundingBox().getCenter().subtract(player.getEyePos());
        if (toward.lengthSquared() < 1.0E-6) return 0.0;
        double dot = player.getRotationVec(1.0F).normalize().dotProduct(toward.normalize());
        dot = Math.max(-1.0, Math.min(1.0, dot));
        return Math.toDegrees(Math.acos(dot));
    }

    private static void trimRotations(State state, long now) {
        while (state.rotations.size() > MAX_ROTATION_SAMPLES
                || (!state.rotations.isEmpty() && now - state.rotations.peekFirst().time > ROTATION_WINDOW)) {
            state.rotations.removeFirst();
        }
    }

    private static void trimTargetHits(State state, long now) {
        while (!state.targetHits.isEmpty()
                && now - state.targetHits.peekFirst().time > TARGET_WINDOW) {
            state.targetHits.removeFirst();
        }
        while (state.targetHits.size() > 12) state.targetHits.removeFirst();
    }

    private static void trimLongs(ArrayDeque<Long> values, long now, long window) {
        while (!values.isEmpty() && now - values.peekFirst() > window) values.removeFirst();
    }

    private static void decayEvidence(State state, long now) {
        if (state.lastEvidenceAt != 0L) {
            double elapsedSeconds = Math.max(0.0, (now - state.lastEvidenceAt) / 1_000_000_000.0);
            state.evidence = Math.max(0.0, state.evidence - elapsedSeconds * 0.12);
        }
        state.lastEvidenceAt = now;
    }

    private static RotationProfile analyzeRotations(ArrayDeque<RotationSample> samples) {
        if (samples.size() < 26) return RotationProfile.EMPTY;

        Map<Long, Integer> yawBins = new HashMap<>();
        Map<Long, Integer> pitchBins = new HashMap<>();
        double yawAccelerationSum = 0.0;
        double pitchAccelerationSum = 0.0;
        double yawAccelerationSquares = 0.0;
        double pitchAccelerationSquares = 0.0;
        int activeYaw = 0;
        int activePitch = 0;

        for (RotationSample sample : samples) {
            if (Math.abs(sample.deltaYaw) > 0.02) {
                activeYaw++;
                yawBins.merge(Math.round(sample.deltaYaw * 100.0), 1, Integer::sum);
                yawAccelerationSum += sample.accelerationYaw;
                yawAccelerationSquares += sample.accelerationYaw * sample.accelerationYaw;
            }
            if (Math.abs(sample.deltaPitch) > 0.02) {
                activePitch++;
                pitchBins.merge(Math.round(sample.deltaPitch * 100.0), 1, Integer::sum);
                pitchAccelerationSum += sample.accelerationPitch;
                pitchAccelerationSquares += sample.accelerationPitch * sample.accelerationPitch;
            }
        }

        double yawRepeat = repeatedFraction(yawBins, activeYaw);
        double pitchRepeat = repeatedFraction(pitchBins, activePitch);
        double yawEntropy = entropy(yawBins, activeYaw);
        double pitchEntropy = entropy(pitchBins, activePitch);
        double yawAccelerationCv = coefficientOfVariation(yawAccelerationSum, yawAccelerationSquares, activeYaw);
        double pitchAccelerationCv = coefficientOfVariation(pitchAccelerationSum, pitchAccelerationSquares, activePitch);

        // Evaluate each axis independently. A one-axis combat trace should not be discarded
        // merely because the player did not materially change the other axis in this window.
        boolean yawMechanical = activeYaw >= 16
                && yawRepeat >= 0.60 && yawEntropy <= 1.65 && yawAccelerationCv <= 0.58;
        boolean pitchMechanical = activePitch >= 16
                && pitchRepeat >= 0.60 && pitchEntropy <= 1.65 && pitchAccelerationCv <= 0.58;
        boolean mechanical = yawMechanical || pitchMechanical;
        return new RotationProfile(samples.size(), yawEntropy, pitchEntropy, mechanical);
    }

    private static TargetProfile analyzeTargetTracking(ArrayDeque<RotationSample> samples) {
        int count = 0;
        double sum = 0.0;
        double squares = 0.0;
        for (RotationSample sample : samples) {
            if (Double.isFinite(sample.targetError)) {
                count++;
                sum += sample.targetError;
                squares += sample.targetError * sample.targetError;
            }
        }
        if (count < 12) return TargetProfile.EMPTY;
        double mean = sum / count;
        double variance = Math.max(0.0, squares / count - mean * mean);
        double deviation = Math.sqrt(variance);
        return new TargetProfile(mean, count, mean <= 1.35 && deviation <= 0.72);
    }

    private static TimingProfile analyzeTiming(ArrayDeque<Long> intervals) {
        if (intervals.size() < 12) return TimingProfile.EMPTY;
        double sum = 0.0;
        double squares = 0.0;
        Set<Long> buckets = new HashSet<>();
        for (long interval : intervals) {
            double millis = interval / 1_000_000.0;
            sum += millis;
            squares += millis * millis;
            buckets.add(Math.round(millis / 5.0));
        }
        double mean = sum / intervals.size();
        double variance = Math.max(0.0, squares / intervals.size() - mean * mean);
        double cv = mean <= 0.0 ? 1.0 : Math.sqrt(variance) / mean;
        boolean regular = mean >= 45.0 && mean <= 180.0 && cv <= 0.025 && buckets.size() <= 5;
        boolean stronglyRegular = mean >= 45.0 && mean <= 170.0 && cv <= 0.016 && buckets.size() <= 3;
        return new TimingProfile(intervals.size(), mean, cv, regular, stronglyRegular);
    }

    private static SequenceProfile analyzeTargetSequence(ArrayDeque<TargetHit> hits) {
        if (hits.size() < 5) return SequenceProfile.EMPTY;
        Set<UUID> distinct = new HashSet<>();
        int switches = 0;
        int switchesWithoutLook = 0;
        int rotationPackets = 0;
        int movementPackets = 0;
        TargetHit previous = null;
        for (TargetHit hit : hits) {
            distinct.add(hit.target);
            rotationPackets += hit.rotationPacketsBefore;
            movementPackets += hit.movementPacketsBefore;
            if (previous != null && !previous.target.equals(hit.target)) {
                switches++;
                if (hit.rotationPacketsBefore == 0 && hit.movementPacketsBefore <= 1) {
                    switchesWithoutLook++;
                }
            }
            previous = hit;
        }
        double averageRotations = rotationPackets / (double) hits.size();
        double averageMovements = movementPackets / (double) hits.size();
        boolean pattern = distinct.size() >= 4 && switches >= 3
                && switchesWithoutLook >= 2 && averageRotations <= 0.75
                && averageMovements <= 2.0;
        return new SequenceProfile(distinct.size(), switches, switchesWithoutLook,
                averageRotations, pattern);
    }

    private static OffAngleProfile analyzeOffAngleHits(ArrayDeque<TargetHit> hits) {
        int count = 0;
        int samples = 0;
        for (TargetHit hit : hits) {
            samples++;
            if (hit.angleError >= 55.0) count++;
        }
        return new OffAngleProfile(count, samples, samples >= 5 && count >= 3);
    }

    private static double repeatedFraction(Map<Long, Integer> bins, int total) {
        if (total == 0 || bins.isEmpty()) return 0.0;
        int repeated = 0;
        for (int count : bins.values()) if (count > 1) repeated += count;
        return repeated / (double) total;
    }

    private static double entropy(Map<Long, Integer> bins, int total) {
        if (total <= 0) return 0.0;
        double result = 0.0;
        for (int count : bins.values()) {
            double probability = count / (double) total;
            result -= probability * (Math.log(probability) / Math.log(2.0));
        }
        return result;
    }

    private static double coefficientOfVariation(double sum, double squares, int count) {
        if (count <= 1) return Double.MAX_VALUE;
        double mean = sum / count;
        if (mean <= 1.0E-9) return Double.MAX_VALUE;
        double variance = Math.max(0.0, squares / count - mean * mean);
        return Math.sqrt(variance) / mean;
    }

    private static double wrapDegrees(double value) {
        value %= 360.0;
        if (value >= 180.0) value -= 360.0;
        if (value < -180.0) value += 360.0;
        return value;
    }

    private static void appendReason(StringBuilder builder, String reason) {
        if (builder.length() > 0) builder.append(", ");
        builder.append(reason);
    }

    private static final class State {
        private final ArrayDeque<Long> attacks = new ArrayDeque<>();
        private final ArrayDeque<Long> intervals = new ArrayDeque<>();
        private final ArrayDeque<Long> attackEvents = new ArrayDeque<>();
        private final ArrayDeque<RotationSample> rotations = new ArrayDeque<>();
        private final ArrayDeque<TargetHit> targetHits = new ArrayDeque<>();
        private final ArrayDeque<EvidenceSample> evidenceSamples = new ArrayDeque<>();

        private long lastAttackAt;
        private long lastMovementAt;
        private long lastEvidenceAt;
        private long lastKillAuraFlagAt;
        private long lastAutoClickerFlagAt;
        private boolean hasRotation;
        private float lastYaw;
        private float lastPitch;
        private double previousDeltaYaw;
        private double previousDeltaPitch;
        private int rotationPacketsSinceAttack;
        private int movementPacketsSinceAttack;
        private double evidence;
        private Entity lastTarget;
        private net.minecraft.world.World lastWorld;
        private Vec3d lastPosition;

        private void resetForTeleport() {
            attacks.clear();
            intervals.clear();
            attackEvents.clear();
            rotations.clear();
            targetHits.clear();
            evidenceSamples.clear();
            lastAttackAt = 0L;
            lastMovementAt = 0L;
            lastEvidenceAt = 0L;
            rotationPacketsSinceAttack = 0;
            movementPacketsSinceAttack = 0;
            hasRotation = false;
            previousDeltaYaw = 0.0;
            previousDeltaPitch = 0.0;
            evidence = 0.0;
            lastTarget = null;
            lastWorld = null;
            lastPosition = null;
        }
    }

    private record RotationSample(double deltaYaw, double deltaPitch,
                                  double accelerationYaw, double accelerationPitch,
                                  double targetError, long time) {}
    private record TargetHit(UUID target, long time, int rotationPacketsBefore,
                              int movementPacketsBefore, double angleError) {}
    private record EvidenceSample(long time, int familyMask) {}
    private record RotationProfile(int samples, double yawEntropy, double pitchEntropy,
                                   boolean mechanicalPattern) {
        private static final RotationProfile EMPTY = new RotationProfile(0, 0.0, 0.0, false);
    }
    private record TargetProfile(double meanError, int samples, boolean stableTargetLock) {
        private static final TargetProfile EMPTY = new TargetProfile(180.0, 0, false);
    }
    private record TimingProfile(int samples, double meanMillis, double coefficientOfVariation,
                                 boolean regularPattern, boolean stronglyRegular) {
        private static final TimingProfile EMPTY = new TimingProfile(0, 0.0, 1.0, false, false);
    }
    private record SequenceProfile(int distinctTargets, int switches, int switchesWithoutLook,
                                   double averageRotationPackets, boolean multiTargetWithoutLook) {
        private static final SequenceProfile EMPTY = new SequenceProfile(0, 0, 0, 0.0, false);
    }
    private record OffAngleProfile(int count, int samples, boolean repeatedOffAngleHits) {
        private static final OffAngleProfile EMPTY = new OffAngleProfile(0, 0, false);
    }
}
