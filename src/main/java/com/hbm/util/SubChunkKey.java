package com.hbm.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import com.hbm.util.fauxpointtwelve.ChunkCoordIntPair;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Legacy 1.7.10 package bridge for sub-chunk coordinate keys.
 */
@Deprecated(forRemoval = false)
public class SubChunkKey extends com.hbm.ntm.util.LegacySubChunkKeyFacade {
    public SubChunkKey(int chunkX, int chunkZ, int sectionY) {
        update(chunkX, chunkZ, sectionY);
    }

    public SubChunkKey(ChunkPos pos, int sectionY) {
        update(pos.x, pos.z, sectionY);
    }

    public SubChunkKey(ChunkCoordIntPair pos, int sectionY) {
        update(pos.chunkXPos, pos.chunkZPos, sectionY);
    }

    public static SubChunkKey ofBlock(int blockX, int blockY, int blockZ) {
        return new SubChunkKey(SectionPos.blockToSectionCoord(blockX),
                SectionPos.blockToSectionCoord(blockZ),
                SectionPos.blockToSectionCoord(blockY));
    }

    public static SubChunkKey ofBlock(BlockPos pos) {
        return ofBlock(pos.getX(), pos.getY(), pos.getZ());
    }

    public static SubChunkKey ofSection(SectionPos pos) {
        return new SubChunkKey(pos.x(), pos.z(), pos.y());
    }

    public static List<SubChunkKey> betweenBlocks(BlockPos first, BlockPos second) {
        return convertKeys(com.hbm.ntm.world.SubChunkKey.betweenBlocks(first, second), SubChunkKey::new);
    }

    public static List<SubChunkKey> betweenBuildHeight(Level level, BlockPos first, BlockPos second) {
        return convertKeys(com.hbm.ntm.world.SubChunkKey.betweenBuildHeight(level, first, second), SubChunkKey::new);
    }

    public static List<SubChunkKey> aroundSphere(Level level, BlockPos origin, int radius) {
        return convertKeys(com.hbm.ntm.world.SubChunkKey.aroundSphere(level, origin, radius), SubChunkKey::new);
    }

    public static List<SubChunkKey> aroundSphere(Level level, BlockPos origin, int radius, int margin) {
        return convertKeys(com.hbm.ntm.world.SubChunkKey.aroundSphere(level, origin, radius, margin), SubChunkKey::new);
    }

    public static List<SubChunkKey> betweenSections(int minSectionX, int maxSectionX, int minSectionY,
            int maxSectionY, int minSectionZ, int maxSectionZ) {
        return convertKeys(com.hbm.ntm.world.SubChunkKey.betweenSections(minSectionX, maxSectionX, minSectionY,
                maxSectionY, minSectionZ, maxSectionZ), SubChunkKey::new);
    }

    @Override
    public SubChunkKey update(int chunkX, int chunkZ, int sectionY) {
        super.update(chunkX, chunkZ, sectionY);
        return this;
    }

    @Override
    protected final boolean acceptsKey(Object object) {
        return object instanceof SubChunkKey;
    }
}
