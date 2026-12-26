package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Low-confidence telemetry for server-accepted item consumption actions.
 *
 * The mixin calls this only after vanilla has processed an item interaction.
 * It records a use only when the server-side held stack was actually consumed
 * or transformed. These signals are supporting evidence, never standalone
 * proof of automation and never a direct punishment.
 */
public final class ItemUseTelemetryCheck {
    private static final long REPORT_COOLDOWN_NANOS = 4_000_000_000L;
    private static final Map<UUID, PlayerState> STATES = new ConcurrentHashMap<>();

    static {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                STATES.remove(handler.getPlayer().getUuid()));
    }

    private ItemUseTelemetryCheck() {}

    public static void recordAcceptedUse(ServerPlayerEntity player, ItemStack before,
                                         ItemStack after, BlockPos blockPos) {
        if (player == null || before == null || after == null || before.isEmpty()
                || !BaranConfig.isEnabled() || !player.isAlive()
                || player.isCreative() || player.isSpectator()) {
            return;
        }

        // A packet attempt is not enough: only count an action if vanilla changed
        // the authoritative held stack (consumption or a consumed-container swap).
        boolean consumed = before.getCount() > after.getCount()
                || before.getItem() != after.getItem();
        if (!consumed) return;

        String itemId = Registries.ITEM.getId(before.getItem()).toString();
        Action action = classify(itemId, player, blockPos);
        if (action == null) return;

        long now = System.nanoTime();
        PlayerState state = STATES.computeIfAbsent(player.getUuid(), ignored -> new PlayerState());
        boolean report = false;
        int count = 0;
        synchronized (state) {
            ArrayDeque<Long> times = state.times.get(action);
            times.addLast(now);
            while (!times.isEmpty() && now - times.peekFirst() > action.windowNanos) {
                times.removeFirst();
            }
            while (times.size() > 64) times.removeFirst();

            long lastReport = state.lastReport.get(action);
            long[] samples = times.stream().mapToLong(Long::longValue).toArray();
            if (ItemUseEvidencePolicy.shouldSignal(samples, now,
                    action.windowNanos, action.threshold)
                    && (lastReport == 0L || now - lastReport >= REPORT_COOLDOWN_NANOS)) {
                state.lastReport.put(action, now);
                report = true;
                count = ItemUseEvidencePolicy.countWithinWindow(
                        samples, now, action.windowNanos);
            }
        }

        if (report) {
            PlayerViolationService.flag(player, action.source,
                    "server-accepted item consumption cadence=" + count
                            + "/" + (action.windowNanos / 1_000_000L) + "ms"
                            + "; item=" + itemId
                            + "; review-only supporting evidence");
        }
    }

    private static Action classify(String itemId, ServerPlayerEntity player, BlockPos blockPos) {
        return switch (itemId) {
            case "minecraft:end_crystal" -> Action.CRYSTAL;
            case "minecraft:firework_rocket" -> Action.FIREWORK;
            case "minecraft:experience_bottle" -> Action.EXPERIENCE;
            case "minecraft:splash_potion", "minecraft:lingering_potion" -> Action.POTION;
            case "minecraft:ender_pearl", "minecraft:wind_charge" -> Action.PROJECTILE;
            case "minecraft:glowstone" -> blockPos != null
                    && player.getWorld().getBlockState(blockPos).isOf(Blocks.RESPAWN_ANCHOR)
                    ? Action.ANCHOR : null;
            default -> null;
        };
    }

    private static final class PlayerState {
        private final Map<Action, ArrayDeque<Long>> times = new EnumMap<>(Action.class);
        private final Map<Action, Long> lastReport = new EnumMap<>(Action.class);

        private PlayerState() {
            for (Action action : Action.values()) {
                times.put(action, new ArrayDeque<>());
                lastReport.put(action, 0L);
            }
        }
    }

    private enum Action {
        CRYSTAL("CrystalCadence", 9, 1_500_000_000L),
        ANCHOR("AnchorCadence", 8, 2_000_000_000L),
        FIREWORK("FireworkCadence", 8, 1_500_000_000L),
        EXPERIENCE("ExperienceCadence", 10, 1_500_000_000L),
        POTION("PotionCadence", 7, 2_000_000_000L),
        PROJECTILE("ProjectileCadence", 7, 1_500_000_000L);

        private final String source;
        private final int threshold;
        private final long windowNanos;

        Action(String source, int threshold, long windowNanos) {
            this.source = source;
            this.threshold = threshold;
            this.windowNanos = windowNanos;
        }
    }
}
