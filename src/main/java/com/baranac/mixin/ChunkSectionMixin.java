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
     * Redirect only the block-state palette. The biome palette is a different
     * container type and must remain on vanilla's original serialization path.
     */
    @Redirect(method = "toPacket",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/chunk/PalettedContainer;writePacket(Lnet/minecraft/network/PacketByteBuf;)V"))
    private void baranac$writeMaskedBlockStates(PalettedContainer<BlockState> original, PacketByteBuf buf) {
        PalettedContainer<BlockState> sanitized = AntiXrayPacketContext.sanitize(original);
        if (sanitized == original) {
            original.writePacket(buf);
            return;
        }

        int writerIndex = buf.writerIndex();
        try {
            sanitized.writePacket(buf);
        } catch (RuntimeException failure) {
            // Do not leave a partially written palette in the chunk packet.
            // Rewind and retry with vanilla's untouched source palette.
            buf.writerIndex(writerIndex);
            AntiXray.recordChunkPaletteFallback(failure);
            original.writePacket(buf);
        }
    }
}
