package com.baranac.practice;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Spawns and manages the player-shaped BaranAC practice target.
 * The target is a server-side fake player entity, not a real client session.
 */
public final class PracticeSpawner {
    private PracticeSpawner() {}

    public static void spawnTestPlayer(ServerPlayerEntity staff) {
        ServerWorld world = staff.getServerWorld();
        Vec3d pos = staff.getPos().add(0.0, 0.0, 1.5);

        BaranTestPlayer target = world.getPlayers().stream()
                .filter(BaranTestPlayer.class::isInstance)
                .map(BaranTestPlayer.class::cast)
                .findFirst()
                .orElse(null);

        if (target != null && !target.isRemoved()) {
            target.refreshPositionAndAngles(pos.x, pos.y, pos.z, staff.getYaw(), 0.0F);
            target.setHealth(target.getMaxHealth());
            staff.sendMessage(Text.literal("[BaranAC] Mevcut test oyuncusu yanına taşındı ve yenilendi."), false);
            return;
        }

        target = new BaranTestPlayer(world);
        target.refreshPositionAndAngles(pos.x, pos.y, pos.z, staff.getYaw(), 0.0F);

        if (!world.spawnEntity(target)) {
            staff.sendMessage(Text.literal("[BaranAC] Test oyuncusu oluşturulamadı."), false);
            return;
        }

        staff.sendMessage(Text.literal(
                "[BaranAC] BaranAC_Test oluşturuldu. Normal vuruş işlemleri çalışır; sağlık her kabul edilen vuruştan sonra yenilenir."
        ), false);
    }

    public static void removeTestPlayer(ServerPlayerEntity staff) {
        ServerWorld world = staff.getServerWorld();
        int removed = 0;

        for (ServerPlayerEntity player : List.copyOf(world.getPlayers())) {
            if (player instanceof BaranTestPlayer) {
                player.discard();
                removed++;
            }
        }

        staff.sendMessage(Text.literal(removed > 0
                ? "[BaranAC] Test oyuncusu kaldırıldı."
                : "[BaranAC] Kaldırılacak test oyuncusu bulunamadı."), false);
    }
}
