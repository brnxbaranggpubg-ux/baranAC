package com.baranac.antixray;

import com.baranac.checks.XrayMiningCheck;
import com.baranac.config.BaranConfig;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Server-side Anti-Xray packet obfuscation and hidden-ore interaction guard.
 *
 * Chunk palettes are only rewritten when the replacement has the exact same
 * encoded size as vanilla's palette. The mining guard uses server-side outline
 * raycasts and only applies to fully-obfuscated ore blocks.
 */
public final class AntiXray {
    private static final Logger LOGGER = LoggerFactory.getLogger("BaranAC/AntiXray");
    private static final AtomicLong CHUNK_PALETTE_FALLBACKS = new AtomicLong();
    private static final AtomicLong LAST_FALLBACK_LOG_NANOS = new AtomicLong();
    private static final AtomicLong CHUNK_SECTION_BUFFER_RESIZES = new AtomicLong();
    private static final AtomicLong LAST_BUFFER_RESIZE_LOG_NANOS = new AtomicLong();
    private static final long FALLBACK_LOG_INTERVAL_NANOS = 30_000_000_000L;

    // Used only for single-block resync packets; chunk palettes use an existing local state.
    public static final BlockState MASK_STATE = Blocks.STONE.getDefaultState();

    private AntiXray() {}

    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register(AntiXray::beforeBlockBreak);
        PlayerBlockBreakEvents.CANCELED.register(AntiXray::resyncCanceledBlockBreak);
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
                || state.isOf(Blocks.ANCIENT_DEBRIS)
                || state.isOf(Blocks.RAW_IRON_BLOCK) || state.isOf(Blocks.RAW_COPPER_BLOCK)
                || state.isOf(Blocks.RAW_GOLD_BLOCK) || state.isOf(Blocks.GILDED_BLACKSTONE);
    }

    public static boolean isContainer(BlockState state) {
        return state.isOf(Blocks.CHEST) || state.isOf(Blocks.TRAPPED_CHEST)
                || state.isOf(Blocks.BARREL) || state.getBlock() instanceof ShulkerBoxBlock;
    }

    public static boolean shouldObfuscate(World world, BlockPos pos, BlockState state, ChunkPos sourceChunk) {
        if (!isEnabledTarget(state)) return false;
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.offset(direction);
            int neighborChunkX = neighborPos.getX() >> 4;
            int neighborChunkZ = neighborPos.getZ() >> 4;
            boolean sameChunk = neighborChunkX == (sourceChunk.getStartX() >> 4)
                    && neighborChunkZ == (sourceChunk.getStartZ() >> 4);
            boolean neighborLoaded = sameChunk || world.isChunkLoaded(neighborPos);
            if (!neighborLoaded) {
                // Never load a neighbouring chunk while serializing. Treat unknown
                // boundary state conservatively so hidden ore is not exposed by a
                // chunk-border peek; the next loaded chunk packet resolves visibility.
                if (AntiXrayPolicy.neighbourAllowsObfuscation(false, false, false)) continue;
                return false;
            }
            BlockState neighbor = world.getBlockState(neighborPos);
            if (!AntiXrayPolicy.neighbourAllowsObfuscation(
                    true, neighbor.isOpaqueFullCube(), isEnabledTarget(neighbor))) return false;
        }
        return true;
    }

    /**
     * Prevents freecam/through-wall clients from mining an ore whose block state
     * is deliberately hidden in this player's chunk data. A single valid ray to
     * any sampled point on the ore outline is enough to allow the break.
     */
    private static boolean beforeBlockBreak(
            World world, net.minecraft.entity.player.PlayerEntity player, BlockPos pos,
            BlockState state, BlockEntity blockEntity) {
        if (!(world instanceof ServerWorld serverWorld)
                || !(player instanceof ServerPlayerEntity serverPlayer)
                || !BaranConfig.isEnabled() || !BaranConfig.isAntiXrayEnabled()
                || !BaranConfig.isAntiXrayOresEnabled()
                || player.isCreative() || player.isSpectator()
                || !isOre(state)) {
            return true;
        }

        if (!shouldObfuscate(serverWorld, pos, state, new ChunkPos(pos))) return true;
        if (hasServerLineOfSight(serverWorld, serverPlayer, pos, state)) return true;

        if (BaranConfig.isAntiXrayDetectionEnabled()) {
            XrayMiningCheck.recordOccludedAttempt(serverPlayer, pos, state);
        }
        return false;
    }

    private static boolean hasServerLineOfSight(
            ServerWorld world, ServerPlayerEntity player, BlockPos pos, BlockState state) {
        Vec3d eye = player.getEyePos();
        VoxelShape outline = state.getOutlineShape(world, pos, ShapeContext.of(player));
        if (outline.isEmpty()) return true;

        Box localBounds = outline.getBoundingBox();
        double minX = pos.getX() + localBounds.minX;
        double minY = pos.getY() + localBounds.minY;
        double minZ = pos.getZ() + localBounds.minZ;
        double maxX = pos.getX() + localBounds.maxX;
        double maxY = pos.getY() + localBounds.maxY;
        double maxZ = pos.getZ() + localBounds.maxZ;

        double nearestX = clamp(eye.x, minX, maxX);
        double nearestY = clamp(eye.y, minY, maxY);
        double nearestZ = clamp(eye.z, minZ, maxZ);
        double reach = player.getBlockInteractionRange() + 0.35D;
        double distanceSquared = eye.squaredDistanceTo(new Vec3d(nearestX, nearestY, nearestZ));
        if (distanceSquared > reach * reach) return false;

        double insetX = Math.min(0.05D, Math.max(0.0D, (maxX - minX) / 4.0D));
        double insetY = Math.min(0.05D, Math.max(0.0D, (maxY - minY) / 4.0D));
        double insetZ = Math.min(0.05D, Math.max(0.0D, (maxZ - minZ) / 4.0D));
        minX += insetX;
        maxX -= insetX;
        minY += insetY;
        maxY -= insetY;
        minZ += insetZ;
        maxZ -= insetZ;

        double midX = (minX + maxX) * 0.5D;
        double midY = (minY + maxY) * 0.5D;
        double midZ = (minZ + maxZ) * 0.5D;
        Vec3d[] samplePoints = {
                new Vec3d(midX, midY, midZ),
                new Vec3d(minX, minY, minZ),
                new Vec3d(maxX, minY, minZ),
                new Vec3d(minX, maxY, minZ),
                new Vec3d(minX, minY, maxZ),
                new Vec3d(maxX, maxY, minZ),
                new Vec3d(maxX, minY, maxZ),
                new Vec3d(minX, maxY, maxZ),
                new Vec3d(maxX, maxY, maxZ)
        };

        for (Vec3d point : samplePoints) {
            BlockHitResult hit = world.raycast(new RaycastContext(
                    eye, point, RaycastContext.ShapeType.OUTLINE,
                    RaycastContext.FluidHandling.NONE, player));
            if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)) {
                return true;
            }
        }
        return false;
    }

    private static void resyncCanceledBlockBreak(
            World world, net.minecraft.entity.player.PlayerEntity player, BlockPos pos,
            BlockState state, BlockEntity blockEntity) {
        if (!(world instanceof ServerWorld serverWorld)
                || !(player instanceof ServerPlayerEntity serverPlayer)
                || !isEnabledTarget(state)) return;

        boolean hidden = shouldObfuscate(serverWorld, pos, state, new ChunkPos(pos));
        BlockState clientState = hidden ? MASK_STATE : serverWorld.getBlockState(pos);
        serverPlayer.networkHandler.sendPacket(new BlockUpdateS2CPacket(pos, clientState));
        if (!hidden) {
            BlockEntity current = serverWorld.getBlockEntity(pos);
            if (current != null) {
                serverPlayer.networkHandler.sendPacket(BlockEntityUpdateS2CPacket.create(current));
            }
        }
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
         * ChunkData reserves section bytes from the original palette sizes.
         * Use only a block state already present in this section and preserve
         * exact encoded size. If either condition cannot be met, fail open to
         * the original palette instead of risking malformed chunk data.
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

        if (masked.getPacketSize() != originalPacketSize) return original;
        return masked;
    }

    /**
     * Chooses the most common opaque, non-target state already present in this
     * section. No new local-palette value is introduced by this selection.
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

    public static void recordChunkPaletteFallback(RuntimeException failure) {
        long count = CHUNK_PALETTE_FALLBACKS.incrementAndGet();
        long now = System.nanoTime();
        long previous = LAST_FALLBACK_LOG_NANOS.get();
        if (now - previous >= FALLBACK_LOG_INTERVAL_NANOS
                && LAST_FALLBACK_LOG_NANOS.compareAndSet(previous, now)) {
            LOGGER.warn("Anti-Xray palette processing failed; original palette was restored. fallbackCount={}",
                    count, failure);
        }
    }

    public static long getChunkPaletteFallbackCount() {
        return CHUNK_PALETTE_FALLBACKS.get();
    }

    /** Records when actual section bytes differ from vanilla's precomputed estimate. */
    public static void recordChunkSectionBufferResize(
            int estimatedBytes, int actualBytes, int chunkX, int chunkZ) {
        if (estimatedBytes == actualBytes) return;

        long count = CHUNK_SECTION_BUFFER_RESIZES.incrementAndGet();
        long now = System.nanoTime();
        long previous = LAST_BUFFER_RESIZE_LOG_NANOS.get();
        if (now - previous >= FALLBACK_LOG_INTERVAL_NANOS
                && LAST_BUFFER_RESIZE_LOG_NANOS.compareAndSet(previous, now)) {
            LOGGER.warn(
                    "Chunk section data used a different size than vanilla's estimate: estimatedBytes={}, actualBytes={}, chunk=({}, {}), resizeCount={}",
                    estimatedBytes, actualBytes, chunkX, chunkZ, count);
        }
    }

    public static long getChunkSectionBufferResizeCount() {
        return CHUNK_SECTION_BUFFER_RESIZES.get();
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
