package com.baranac.mixin;

import com.baranac.checks.CombatRateCheck;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerPlayNetworkHandlerMixin {
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onPlayerMove", at = @At("TAIL"))
    private void baranac$recordMovementAndRotation(PlayerMoveC2SPacket packet, CallbackInfo ci) {
        CombatRateCheck.recordMovementPacket(player, packet.changesLook());
    }

    @Inject(method = "onPlayerInteractEntity", at = @At("HEAD"))
    private void baranac$recordAttackPacket(PlayerInteractEntityC2SPacket packet, CallbackInfo ci) {
        MinecraftServer server = player.getServer();
        if (server == null) return;
        packet.handle(new PlayerInteractEntityC2SPacket.Handler() {
            @Override
            public void attack() {
                server.execute(() -> {
                    try {
                        Entity target = packet.getEntity(player.getServerWorld());
                        if (target != null) CombatRateCheck.recordAttack(player, target);
                    } catch (RuntimeException ignored) {
                        // Ignore entity IDs that disappeared before server-thread processing.
                    }
                });
            }
            @Override public void interact(Hand hand) {}
            @Override public void interactAt(Hand hand, Vec3d position) {}
        });
    }
}
