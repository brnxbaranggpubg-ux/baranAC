package com.baranac.mixin;

import com.baranac.antixray.AntiXray;
import com.baranac.config.BaranConfig;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.server.network.ServerCommonNetworkHandler;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.ArrayList;
import java.util.List;

@Mixin(ServerCommonNetworkHandler.class)
public abstract class ServerCommonNetworkHandlerMixin {
    @Inject(method = "sendPacket", at = @At("HEAD"), cancellable = true)
    private void baranac$filterSensitiveUpdates(Packet<?> packet, CallbackInfo ci) {
        if (!BaranConfig.isEnabled() || !BaranConfig.isAntiXrayEnabled()) return;
        Object self = this;
        if (!(self instanceof ServerPlayNetworkHandler playHandler)) return;
        ServerPlayerEntity recipient = ((ServerPlayNetworkHandlerAccessor) self).baranac$getPlayer();
        ServerWorld world = recipient.getServerWorld();

        if (packet instanceof BlockUpdateS2CPacket update) {
            BlockPos pos = update.getPos();
            if (AntiXray.shouldObfuscate(world, pos, update.getState(), new ChunkPos(pos))) {
                playHandler.sendPacket(new BlockUpdateS2CPacket(pos, AntiXray.MASK_STATE));
                ci.cancel();
            }
            return;
        }
        if (packet instanceof BlockEntityUpdateS2CPacket update) {
            BlockPos pos = update.getPos();
            if (AntiXray.shouldObfuscate(world, pos, world.getBlockState(pos), new ChunkPos(pos))) ci.cancel();
            return;
        }
        if (packet instanceof ChunkDeltaUpdateS2CPacket delta) {
            List<PendingBlockUpdate> updates = new ArrayList<>();
            boolean[] changed = {false};
            delta.visitUpdates((pos, state) -> {
                if (AntiXray.shouldObfuscate(world, pos, state, new ChunkPos(pos))) {
                    updates.add(new PendingBlockUpdate(pos, Blocks.STONE.getDefaultState()));
                    changed[0] = true;
                } else updates.add(new PendingBlockUpdate(pos, state));
            });
            if (changed[0]) {
                for (PendingBlockUpdate update : updates) {
                    playHandler.sendPacket(new BlockUpdateS2CPacket(update.pos(), update.state()));
                }
                ci.cancel();
            }
        }
    }

    private record PendingBlockUpdate(BlockPos pos, BlockState state) {}
}
