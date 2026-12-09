package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fabric-native telemetry for server-accepted mining actions.
 *
 * The callback runs only after vanilla accepted a player block break. It does
 * not cancel mining or alter block state. A high-rate window and a multi-block
 * same-tick burst are sent to the shared adjudicator as separate evidence
 * families. Creative/spectator actions are deliberately excluded.
 */
public final class WorldMiningCheck {
    private static final long RATE_WINDOW_NANOS = 1_500_000_000L;
    private static final long SIGNAL_COOLDOWN_NANOS = 2_500_000_000L;
    private static final int FAST_BREAK_THRESHOLD = 14;
    private static final int SAME_TICK_BURST_THRESHOLD = 3;

    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private WorldMiningCheck() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register(WorldMiningCheck::afterBlockBreak);
    }

    private static void afterBlockBreak(World world, PlayerEntity player, BlockPos pos,
                                        BlockState state, net.minecraft.block.entity.BlockEntity blockEntity) {
        if (!(world instanceof ServerWorld serverWorld)
                || !(player instanceof ServerPlayerEntity serverPlayer)
                || !eligible(serverPlayer)) {
            return;
        }

        long now = System.nanoTime();
        long tick = serverWorld.getTime();
        State telemetry = STATES.computeIfAbsent(serverPlayer.getUuid(), ignored -> new State());

        boolean fastBreak = false;
        boolean burstBreak = false;
        String fastBreakDetails = "";
        String burstDetails = "";

        synchronized (telemetry) {
            telemetry.breakTimes.addLast(now);
            while (!telemetry.breakTimes.isEmpty()
                    && now - telemetry.breakTimes.peekFirst() > RATE_WINDOW_NANOS) {
                telemetry.breakTimes.removeFirst();
            }

            if (tick != telemetry.currentTick) {
                telemetry.currentTick = tick;
                telemetry.sameTickPositions.clear();
            }
            telemetry.sameTickPositions.add(new BlockPos(pos.getX(), pos.getY(), pos.getZ()));

            if (telemetry.breakTimes.size() >= FAST_BREAK_THRESHOLD
                    && now - telemetry.lastFastBreakAt >= SIGNAL_COOLDOWN_NANOS) {
                telemetry.lastFastBreakAt = now;
                fastBreak = true;
                fastBreakDetails = "server-accepted block breaks="
                        + telemetry.breakTimes.size() + "/1500ms; threshold="
                        + FAST_BREAK_THRESHOLD;
            }

            if (telemetry.sameTickPositions.size() >= SAME_TICK_BURST_THRESHOLD
                    && telemetry.lastBurstTick != tick) {
                telemetry.lastBurstTick = tick;
                burstBreak = true;
                burstDetails = "server-accepted distinct block breaks in one world tick="
                        + telemetry.sameTickPositions.size() + "; threshold="
                        + SAME_TICK_BURST_THRESHOLD;
            }
        }

        if (fastBreak) {
            PlayerViolationService.flag(serverPlayer, "FastBreak", fastBreakDetails);
        }
        if (burstBreak) {
            // A same-tick multi-break is both a mining-rate anomaly and a spatial
            // mining anomaly. They remain two features from one accepted-event
            // stream, and the shared engine still requires repeated evidence or
            // agreement from another detector before a staff-facing flag.
            PlayerViolationService.flag(serverPlayer, "FastBreak", burstDetails);
            PlayerViolationService.flag(serverPlayer, "Nuker", burstDetails);
        }
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && BaranConfig.isMiningCheckEnabled()
                && player.isAlive()
                && !player.isCreative()
                && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.hasVehicle()
                && !player.isSleeping();
    }

    public static void clear(UUID playerId) {
        STATES.remove(playerId);
    }

    private static final class State {
        private final ArrayDeque<Long> breakTimes = new ArrayDeque<>();
        private final Set<BlockPos> sameTickPositions = new HashSet<>();
        private long currentTick = Long.MIN_VALUE;
        private long lastFastBreakAt;
        private long lastBurstTick = Long.MIN_VALUE;
    }
}
