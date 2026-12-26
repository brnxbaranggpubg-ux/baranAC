package com.baranac.mixin;

import com.baranac.checks.ItemUseTelemetryCheck;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Samples authoritative stack changes after vanilla has handled item-use packets.
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class ItemUseTelemetryMixin {
    @Shadow public ServerPlayerEntity player;

    @Unique private ItemStack baranac$beforeBlockUse;
    @Unique private BlockPos baranac$blockUsePos;
    @Unique private ItemStack baranac$beforeItemUse;

    @Inject(method = "onPlayerInteractBlock", at = @At("HEAD"))
    private void baranac$captureBlockUse(PlayerInteractBlockC2SPacket packet, CallbackInfo ci) {
        baranac$beforeBlockUse = player.getStackInHand(packet.getHand()).copy();
        baranac$blockUsePos = packet.getBlockHitResult().getBlockPos();
    }

    @Inject(method = "onPlayerInteractBlock", at = @At("TAIL"))
    private void baranac$recordBlockUse(PlayerInteractBlockC2SPacket packet, CallbackInfo ci) {
        ItemStack before = baranac$beforeBlockUse;
        BlockPos pos = baranac$blockUsePos;
        baranac$beforeBlockUse = null;
        baranac$blockUsePos = null;
        if (before == null) return;
        ItemStack after = player.getStackInHand(packet.getHand()).copy();
        ItemUseTelemetryCheck.recordAcceptedUse(player, before, after, pos);
    }

    @Inject(method = "onPlayerInteractItem", at = @At("HEAD"))
    private void baranac$captureItemUse(PlayerInteractItemC2SPacket packet, CallbackInfo ci) {
        baranac$beforeItemUse = player.getStackInHand(packet.getHand()).copy();
    }

    @Inject(method = "onPlayerInteractItem", at = @At("TAIL"))
    private void baranac$recordItemUse(PlayerInteractItemC2SPacket packet, CallbackInfo ci) {
        ItemStack before = baranac$beforeItemUse;
        baranac$beforeItemUse = null;
        if (before == null) return;
        ItemStack after = player.getStackInHand(packet.getHand()).copy();
        ItemUseTelemetryCheck.recordAcceptedUse(player, before, after, null);
    }
}
