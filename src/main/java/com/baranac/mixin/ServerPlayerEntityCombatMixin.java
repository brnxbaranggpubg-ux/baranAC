package com.baranac.mixin;

import com.baranac.checks.CombatRateCheck;
import com.baranac.checks.UnifiedDetectionEngine;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Samples attacks only after the vanilla server handler has routed the attack
 * through ServerPlayerEntity.attack, rather than counting a raw interaction packet.
 */
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityCombatMixin {
    @Inject(method = "attack", at = @At("TAIL"))
    private void baranac$recordProcessedAttack(Entity target, CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        CombatRateCheck.recordAttack(player, target);
        UnifiedDetectionEngine.recordAttack(player, target);
    }
}
