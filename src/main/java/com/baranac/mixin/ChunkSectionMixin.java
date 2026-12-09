package com.baranac.mixin;

import com.baranac.antixray.AntiXray;
import com.baranac.antixray.AntiXrayPacketContext;
import net.minecraft.block.BlockState;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSection.class)
public abstract class ChunkSectionMixin {
    @Inject(method = "toPacket", at = @At("HEAD"))
    private void baranac$selectChunkSection(PacketByteBuf buf, CallbackInfo ci) {
        AntiXrayPacketContext.enterSection((ChunkSection) (Object) this);
    }

    /**
     * Only the block-state palette uses PalettedContainer.writePacket here.
     * Biomes are written through the ReadableContainer interface and stay on
     * the vanilla path.
     *
     * Both sanitization and replacement serialization are guarded. Earlier
     * builds only caught exceptions from sanitized.writePacket(), allowing a
     * RuntimeException inside sanitize() itself to escape to PacketEncoder.
     */
    @Redirect(method = "toPacket",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/chunk/PalettedContainer;writePacket(Lnet/minecraft/network/PacketByteBuf;)V"))
    private void baranac$writeMaskedBlockStates(PalettedContainer<BlockState> original, PacketByteBuf buf) {
        int writerIndex = buf.writerIndex();
        PalettedContainer<BlockState> sanitized;

        try {
            sanitized = AntiXrayPacketContext.sanitize(original);
        } catch (RuntimeException failure) {
            rollback(buf, writerIndex);
            AntiXray.recordChunkPaletteFallback(failure);
            original.writePacket(buf);
            return;
        }

        if (sanitized == original) {
            original.writePacket(buf);
            return;
        }

        try {
            sanitized.writePacket(buf);
        } catch (RuntimeException failure) {
            rollback(buf, writerIndex);
            AntiXray.recordChunkPaletteFallback(failure);
            original.writePacket(buf);
        }
    }

    private static void rollback(PacketByteBuf buf, int writerIndex) {
        if (buf.writerIndex() >= writerIndex) {
            buf.writerIndex(writerIndex);
        }
    }
}
