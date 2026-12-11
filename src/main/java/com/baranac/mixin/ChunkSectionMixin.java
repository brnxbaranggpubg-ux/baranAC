package com.baranac.mixin;

import com.baranac.antixray.AntiXray;
import com.baranac.antixray.AntiXrayPacketContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.BlockState;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSection.class)
public abstract class ChunkSectionMixin {
    @Inject(method = "toPacket", at = @At("HEAD"))
    private void baranac$selectChunkSection(PacketByteBuf buf, CallbackInfo ci) {
        AntiXrayPacketContext.enterSection((ChunkSection) (Object) this);
    }

    /**
     * Use the wrapped invocation for both masked and original palettes. This
     * preserves compatible third-party MixinExtras wrappers instead of
     * bypassing them with a direct method call.
     *
     * The chunk-level serializer now owns a growable output buffer, so its
     * final byte array is based on actual bytes written rather than only on
     * vanilla's precomputed palette size estimate.
     */
    @WrapOperation(method = "toPacket",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/chunk/PalettedContainer;writePacket(Lnet/minecraft/network/PacketByteBuf;)V"))
    private void baranac$writeMaskedBlockStates(
            PalettedContainer<BlockState> original,
            PacketByteBuf buf,
            Operation<Void> vanillaWrite) {
        int writerIndex = buf.writerIndex();
        PalettedContainer<BlockState> sanitized;
        try {
            sanitized = AntiXrayPacketContext.sanitize(original);
        } catch (RuntimeException failure) {
            rollback(buf, writerIndex);
            AntiXray.recordChunkPaletteFallback(failure);
            vanillaWrite.call(original, buf);
            return;
        }

        if (sanitized == original) {
            vanillaWrite.call(original, buf);
            return;
        }

        try {
            vanillaWrite.call(sanitized, buf);
        } catch (RuntimeException failure) {
            rollback(buf, writerIndex);
            AntiXray.recordChunkPaletteFallback(failure);
            vanillaWrite.call(original, buf);
        }
    }

    private static void rollback(PacketByteBuf buf, int writerIndex) {
        if (buf.writerIndex() >= writerIndex) {
            buf.writerIndex(writerIndex);
        }
    }
}
