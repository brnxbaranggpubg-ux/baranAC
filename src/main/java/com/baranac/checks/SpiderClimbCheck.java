package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Detects sustained upward movement while pressed against ordinary walls. */
public final class SpiderClimbCheck {
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();
    private static final double MIN_UPWARD_DELTA = 0.12D;
    private static final double MAX_UPWARD_DELTA = 0.75D;
    private static final int REQUIRED_CONSECUTIVE_TICKS = 4;
    private static final long FLAG_COOLDOWN_MS = 10_000L;

    private SpiderClimbCheck() {}

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(SpiderClimbCheck::onWorldTick);
    }

    private static void onWorldTick(ServerWorld world) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            UUID id = player.getUuid();
            State state = STATES.computeIfAbsent(id, ignored -> new State(player.getY()));
            double currentY = player.getY();
            double deltaY = currentY - state.lastY;
            state.lastY = currentY;

            if (!eligible(player)) {
                state.upwardWallTicks = 0;
                continue;
            }

            boolean wallClimb = player.horizontalCollision && !player.isOnGround()
                    && deltaY >= MIN_UPWARD_DELTA && deltaY <= MAX_UPWARD_DELTA;
            state.upwardWallTicks = wallClimb ? state.upwardWallTicks + 1 : 0;

            long now = System.currentTimeMillis();
            if (state.upwardWallTicks >= REQUIRED_CONSECUTIVE_TICKS
                    && now - state.lastFlagAt >= FLAG_COOLDOWN_MS) {
                state.lastFlagAt = now;
                state.upwardWallTicks = 0;
                PlayerViolationService.flag(player, "Spider",
                        "tırmanılabilir blok olmadan duvar temasıyla art arda yukarı hareket");
            }
        }
    }

    private static boolean eligible(ServerPlayerEntity player) {
        return BaranConfig.isEnabled()
                && !player.isCreative() && !player.isSpectator()
                && !player.getAbilities().allowFlying
                && !player.isFallFlying() && !player.isSwimming()
                && !player.isTouchingWater() && !player.isClimbing()
                && !player.hasVehicle()
                && !player.hasStatusEffect(StatusEffects.LEVITATION);
    }

    public static void clear(UUID playerId) { STATES.remove(playerId); }

    private static final class State {
        private double lastY;
        private int upwardWallTicks;
        private long lastFlagAt;
        private State(double initialY) { lastY = initialY; }
    }
}
