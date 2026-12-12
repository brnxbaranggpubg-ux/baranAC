package com.baranac.mixin;

import com.baranac.checks.CombatRateCheck;
import com.baranac.checks.MovementPredictionEngine;
import com.baranac.checks.UnifiedDetectionEngine;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInputC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerPlayNetworkHandlerMixin {
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onPlayerMove", at = @At("HEAD"), cancellable = true)
    private void baranac$blockFlaggedPositionPacket(PlayerMoveC2SPacket packet, CallbackInfo ci) {
        if (packet.changesPosition() && MovementPredictionEngine.shouldCancelPositionPacket(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "onPlayerMove", at = @At("TAIL"))
    private void baranac$recordMovementAndRotation(PlayerMoveC2SPacket packet, CallbackInfo ci) {
        MovementPredictionEngine.recordMovementPacket(player, packet.changesPosition());
        if (packet.changesPosition()) {
            MovementPredictionEngine.recordAcceptedMove(player);
        }
        CombatRateCheck.recordMovementPacket(player, packet.changesLook(), packet.changesPosition());
        UnifiedDetectionEngine.recordMovementPacket(player);
    }

    @Inject(method = "onPlayerInput", at = @At("TAIL"))
    private void baranac$recordPlayerInput(PlayerInputC2SPacket packet, CallbackInfo ci) {
        MovementPredictionEngine.recordInput(player, packet.input());
    }
}
