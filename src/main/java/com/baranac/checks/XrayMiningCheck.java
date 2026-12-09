package com.baranac.checks;

import com.baranac.antixray.AntiXray;
import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * X-ray evidence providers. The occluded-ore channel records unique, server-
 * verified ore break attempts with no ray to the ore. The ore-yield channel is
 * a lower-confidence mining-statistics signal and never punishes directly.
 */
public final class XrayMiningCheck {
    private static final long WINDOW_NANOS = 300_000_000_000L;
    private static final int MAX_WINDOW_SAMPLES = 256;
    private static final int MIN_BLOCKS_FOR_PATTERN = 48;
    private static final int MIN_ORES_FOR_PATTERN = 10;
    private static final long PATTERN_SIGNAL_COOLDOWN_NANOS = 600_000_000_000L;
    private static final Map<UUID, MiningState> STATES = new ConcurrentHashMap<>();

    private XrayMiningCheck() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register(XrayMiningCheck::afterBlockBreak);
    }

    public static void recordOccludedAttempt(ServerPlayerEntity player, BlockPos pos, BlockState state) {
        if (!eligible(player) || !AntiXray.isOre(state)) return;

        long now = System.nanoTime();
        MiningState history = STATES.computeIfAbsent(player.getUuid(), ignored -> new MiningState());
        int attempts;
        synchronized (history) {
            resetForWorldChange(history, player.getWorld());
            trimAttempts(history, now);
            long positionKey = pos.asLong();
            if (!history.occludedPositions.add(positionKey)) return;
            history.occludedAttempts.addLast(new TimedPosition(now, positionKey));
            while (history.occludedAttempts.size() > MAX_WINDOW_SAMPLES) {
                TimedPosition removed = history.occludedAttempts.removeFirst();
                history.occludedPositions.remove(removed.positionKey());
            }
            attempts = history.occludedAttempts.size();
        }

        // Every distinct attempt is one observation. The shared engine's source
        // cooldown and three-repeat rule decide whether this becomes a staff flag.
        PlayerViolationService.flag(player, "Xray",
                "unique fully-obscured ore break attempts in rolling 5m=" + attempts
                        + "; server raycast found no visible point; target=" + pos.toShortString());
    }

    private static void afterBlockBreak(
            World world, net.minecraft.entity.player.PlayerEntity player, BlockPos pos,
            BlockState state, net.minecraft.block.entity.BlockEntity blockEntity) {
        if (!(player instanceof ServerPlayerEntity serverPlayer)
                || !eligible(serverPlayer) || state.isAir()) return;

        long now = System.nanoTime();
        MiningState history = STATES.computeIfAbsent(serverPlayer.getUuid(), ignored -> new MiningState());
        boolean reportPattern = false;
        int totalBlocks = 0;
        int oreBlocks = 0;
        synchronized (history) {
            resetForWorldChange(history, world);
            trimMinedBlocks(history, now);
            long positionKey = pos.asLong();
            if (!history.minedPositions.add(positionKey)) return;

            history.minedBlocks.addLast(new MiningSample(now, positionKey, AntiXray.isOre(state)));
            while (history.minedBlocks.size() > MAX_WINDOW_SAMPLES) {
                MiningSample removed = history.minedBlocks.removeFirst();
                history.minedPositions.remove(removed.positionKey());
            }

            totalBlocks = history.minedBlocks.size();
            for (MiningSample sample : history.minedBlocks) {
                if (sample.ore()) oreBlocks++;
            }

            if (isOreMiningPattern(totalBlocks, oreBlocks)
                    && now - history.lastOrePatternSignal >= PATTERN_SIGNAL_COOLDOWN_NANOS) {
                history.lastOrePatternSignal = now;
                reportPattern = true;
            }
        }

        if (reportPattern) {
            double ratio = oreBlocks / (double) totalBlocks;
            PlayerViolationService.flag(serverPlayer, "OreMiningPattern",
                    String.format(java.util.Locale.ROOT,
                            "unusually high ore share in rolling mining window: ores=%d blocks=%d ratio=%.3f; review-only",
                            oreBlocks, totalBlocks, ratio));
        }
    }

    static boolean isOreMiningPattern(int totalBlocks, int oreBlocks) {
        return totalBlocks >= MIN_BLOCKS_FOR_PATTERN
                && oreBlocks >= MIN_ORES_FOR_PATTERN
                && oreBlocks <= totalBlocks
                && oreBlocks / (double) totalBlocks >= 0.20D;
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && BaranConfig.isAntiXrayEnabled()
                && BaranConfig.isAntiXrayDetectionEnabled()
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.hasVehicle()
                && !player.isSleeping();
    }

    private static void resetForWorldChange(MiningState history, World world) {
        if (history.lastWorld == world) return;
        history.lastWorld = world;
        history.occludedAttempts.clear();
        history.occludedPositions.clear();
        history.minedBlocks.clear();
        history.minedPositions.clear();
        history.lastOrePatternSignal = 0L;
    }

    private static void trimAttempts(MiningState history, long now) {
        while (!history.occludedAttempts.isEmpty()
                && now - history.occludedAttempts.peekFirst().timeNanos() > WINDOW_NANOS) {
            TimedPosition removed = history.occludedAttempts.removeFirst();
            history.occludedPositions.remove(removed.positionKey());
        }
    }

    private static void trimMinedBlocks(MiningState history, long now) {
        while (!history.minedBlocks.isEmpty()
                && now - history.minedBlocks.peekFirst().timeNanos() > WINDOW_NANOS) {
            MiningSample removed = history.minedBlocks.removeFirst();
            history.minedPositions.remove(removed.positionKey());
        }
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private static final class MiningState {
        private final ArrayDeque<TimedPosition> occludedAttempts = new ArrayDeque<>();
        private final Set<Long> occludedPositions = new HashSet<>();
        private final ArrayDeque<MiningSample> minedBlocks = new ArrayDeque<>();
        private final Set<Long> minedPositions = new HashSet<>();
        private long lastOrePatternSignal;
        private World lastWorld;
    }

    private record TimedPosition(long timeNanos, long positionKey) {}
    private record MiningSample(long timeNanos, long positionKey, boolean ore) {}
}
