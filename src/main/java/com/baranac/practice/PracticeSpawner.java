package com.baranac.practice;

import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

/**
 * Creates an inert, invulnerable marker for checking menu and staff workflows.
 * It is not a combat NPC or a sparring bot.
 */
public final class PracticeSpawner {
    private PracticeSpawner() {}

    public static void spawnTestMarker(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        var pos = player.getPos().add(0.0, 0.0, 1.5);
        ArmorStandEntity marker = new ArmorStandEntity(world, pos.x, pos.y, pos.z);
        marker.setCustomName(Text.literal("§6BaranAC • Test Marker"));
        marker.setCustomNameVisible(true);
        marker.setNoGravity(true);
        marker.setInvulnerable(true);
        world.spawnEntity(marker);
        player.sendMessage(Text.literal("[BaranAC] Zararsız test işaretçisi oluşturuldu."), false);
    }
}