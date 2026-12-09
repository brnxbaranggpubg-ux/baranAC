package com.baranac.antixray;

import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashMap;
import java.util.Map;

public final class AntiXray {
    // Used only for single-block resync packets; chunk palettes use an existing local state.
    public static final BlockState MASK_STATE = Blocks.STONE.getDefaultState();

    private AntiXray() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register(AntiXray::afterBlockBreak);
    }

    public static boolean isEnabledTarget(BlockState state) {
        if (state == null || !BaranConfig.isAntiXrayEnabled()) return false;
        if (BaranConfig.isAntiXrayOresEnabled() && isOre(state)) return true;
        if (BaranConfig.isAntiXrayContainersEnabled() && isContainer(state)) return true;
        return BaranConfig.isAntiXrayBedsEnabled() && state.getBlock() instanceof BedBlock;
    }

    public static boolean isOre(BlockState state) {
        return state.isOf(Blocks.COAL_ORE) || state.isOf(Blocks.DEEPSLATE_COAL_ORE)
                || state.isOf(Blocks.IRON_ORE) || state.isOf(Blocks.DEEPSLATE_IRON_ORE)
                || state.isOf(Blocks.COPPER_ORE) || state.isOf(Blocks.DEEPSLATE_COPPER_ORE)
                || state.isOf(Blocks.GOLD_ORE) || state.isOf(Blocks.DEEPSLATE_GOLD_ORE)
                || state.isOf(Blocks.REDSTONE_ORE) || state.isOf(Blocks.DEEPSLATE_REDSTONE_ORE)
                || state.isOf(Blocks.LAPIS_ORE) || state.isOf(Blocks.DEEPSLATE_LAPIS_ORE)
                || state.isOf(Blocks.DIAMOND_ORE) || state.isOf(Blocks.DEEPSLATE_DIAMOND_ORE)
                || state.isOf(Blocks.EMERALD_ORE) || state.isOf(Blocks.DEEPSLATE_EMERALD_ORE)
                || state.isOf(Blocks.NETHER_GOLD_ORE) || state.isOf(Blocks.NETHER_QUARTZ_ORE)
                || state.isOf(Blocks.ANCIENT_DEBRIS);
    }

    public static boolean isContainer(BlockState state) {
        return state.isOf(Blocks.CHEST) || state.isOf(Blocks.TRAPPED_CHEST)
                || state.isOf(Blocks.BARREL) || state.getBlock() instanceof ShulkerBoxBlock;
    }

    public static boolean shouldObfuscate(World world, BlockPos pos, BlockState state, ChunkPos sourceChunk) {
        if (!isEnabledTarget(state)) return false;
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.offset(direction);
            if ((neighborPos.getX() >> 4) != (sourceChunk.getStartX() >> 4)
                    || (neighborPos.getZ() >> 4) != (sourceChunk.getStartZ() >> 4)) return false;
            BlockState neighbor = world.getBlockState(neighborPos);
            if (!neighbor.isOpaqueFullCube() && !isEnabledTarget(neighbor)) return false;
        }
        return true;
    }

    public static PalettedContainer<BlockState> sanitize(
            PalettedContainer<BlockState> original, WorldChunk chunk, int sectionY) {
        if (!BaranConfig.isEnabled() || !BaranConfig.isAntiXrayEnabled()
                || !original.hasAny(AntiXray::isEnabledTarget)) return original;

        int startX = chunk.getPos().getStartX();
        int startZ = chunk.getPos().getStartZ();
        ChunkPos chunkPos = chunk.getPos();
        World world = chunk.getWorld();

        /*
         * ChunkData allocates its sections buffer from the ORIGINAL section
         * packet sizes before ChunkSection.toPacket invokes our redirect.
         * Replacing a rare state with a new STONE entry can cross a local
         * palette bit-width boundary (for example 4 -> 5 bits per block),
         * making the sanitized palette larger than the buffer reserved by
         * vanilla. That is the cause of the alpha.27 writerIndex/maxCapacity
         * crash when a chunk section is serialized.
         *
         * Pick an opaque, non-target state already present in this section.
         * Setting blocks to an existing palette value preserves the palette
         * width and therefore the serialized byte size.
         */
        BlockState maskState = chooseExistingMaskState(original);
        if (maskState == null) return original;

        int originalPacketSize = original.getPacketSize();
        PalettedContainer<BlockState> masked = original.copy();

        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = original.get(x, y, z);
                    if (!isEnabledTarget(state)) continue;
                    BlockPos pos = new BlockPos(startX + x, sectionY + y, startZ + z);
                    if (shouldObfuscate(world, pos, state, chunkPos)) {
                        masked.set(x, y, z, maskState);
                    }
                }
            }
        }

        // The serialized section layout must remain byte-for-byte the same
        // length as vanilla reserved from the original palette. Fall back on
        // either growth or shrinkage so following section data cannot shift.
        if (masked.getPacketSize() != originalPacketSize) {
            return original;
        }
        return masked;
    }

    /**
     * Selects a mask value already represented in the source palette. The
     * most common opaque non-target state creates the least visible change.
     * Returning null is fail-safe: the section is left untouched rather than
     * expanding its palette or risking another chunk serialization failure.
     */
    private static BlockState chooseExistingMaskState(PalettedContainer<BlockState> original) {
        Map<BlockState, Integer> counts = new HashMap<>();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = original.get(x, y, z);
                    if (isEnabledTarget(state) || !state.isOpaqueFullCube()) continue;
                    counts.merge(state, 1, Integer::sum);
                }
            }
        }

        BlockState selected = null;
        int highestCount = 0;
        for (Map.Entry<BlockState, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > highestCount) {
                selected = entry.getKey();
                highestCount = entry.getValue();
            }
        }
        return selected;
    }

    private static void afterBlockBreak(
            World world, net.minecraft.entity.player.PlayerEntity player, BlockPos brokenPos,
            BlockState brokenState, BlockEntity brokenEntity) {
        if (!(world instanceof ServerWorld serverWorld)
                || !(player instanceof ServerPlayerEntity serverPlayer)
                || !BaranConfig.isEnabled() || !BaranConfig.isAntiXrayEnabled()) return;

        for (Direction direction : Direction.values()) {
            BlockPos candidate = brokenPos.offset(direction);
            BlockState state = serverWorld.getBlockState(candidate);
            if (!isEnabledTarget(state)
                    || shouldObfuscate(serverWorld, candidate, state, new ChunkPos(candidate))) continue;

            serverPlayer.networkHandler.sendPacket(new BlockUpdateS2CPacket(serverWorld, candidate));
            BlockEntity blockEntity = serverWorld.getBlockEntity(candidate);
            if (blockEntity != null) {
                serverPlayer.networkHandler.sendPacket(BlockEntityUpdateS2CPacket.create(blockEntity));
            }
        }
    }
}
