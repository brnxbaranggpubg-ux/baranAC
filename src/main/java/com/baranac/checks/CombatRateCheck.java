package com.baranac.checks;

import com.baranac.config.BaranConfig;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Conservative supplementary telemetry. It never cancels attacks, kicks, or bans players.
 * GrimAC remains responsible for full movement/combat simulation checks.
 */
public final class CombatRateCheck {
    private static final long WINDOW_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static final Map<UUID, AttackWindow> WINDOWS = new ConcurrentHashMap<>();

    private CombatRateCheck() {
    }

    public static void recordAttack(ServerPlayerEntity player) {
        if (!BaranConfig.isEnabled() || player.isCreative() || player.isSpectator()) {
            return;
        }

        long now = System.nanoTime();
        AttackWindow window = WINDOWS.computeIfAbsent(player.getUuid(), ignored -> new AttackWindow());
        synchronized (window) {
            while (!window.timestamps.isEmpty() && now - window.timestamps.peekFirst() > WINDOW_NANOS) {
                window.timestamps.removeFirst();
            }
            window.timestamps.addLast(now);

            int threshold = BaranConfig.maxAttacksPerSecond();
            if (window.timestamps.size() < threshold) {
                return;
            }

            long cooldownNanos = TimeUnit.MILLISECONDS.toNanos(BaranConfig.alertCooldownMillis());
            if (window.lastAlertNanos != 0L && now - window.lastAlertNanos < cooldownNanos) {
                return;
            }
            window.lastAlertNanos = now;
        }

        String alert = "[BaranAC] CombatRate alert: " + player.getGameProfile().getName()
                + " reached " + BaranConfig.maxAttacksPerSecond() + "+ attack actions in a 1s window. "
                + "This is telemetry only; review context before taking action.";
        var server = player.getServer();
        if (server == null) {
            return;
        }
        server.getPlayerManager().getPlayerList().stream()
                .filter(staff -> staff.hasPermissionLevel(2))
                .forEach(staff -> staff.sendMessage(Text.literal(alert), false));
    }

    public static void clear(UUID playerId) {
        WINDOWS.remove(playerId);
    }

    private static final class AttackWindow {
        private final ArrayDeque<Long> timestamps = new ArrayDeque<>();
        private long lastAlertNanos = 0L;
    }
}
