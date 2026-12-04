package com.hbm.ntm.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import com.hbm.util.fauxpointtwelve.ChunkCoordIntPair;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

/** Shared mutable coordinate implementation; namespace entry points keep their own equality domain. */
@Deprecated(forRemoval = false)
public abstract class LegacySubChunkKeyFacade {
    private int chunkX;
    private int chunkZ;
    private int sectionY;
    private int hash;

    protected LegacySubChunkKeyFacade() {
    }

    protected abstract boolean acceptsKey(Object object);

    @FunctionalInterface
    protected interface KeyFactory<K> {
        K create(int x, int z, int y);
    }

    protected static <K> List<K> convertKeys(List<com.hbm.ntm.world.SubChunkKey> keys, KeyFactory<K> factory) {
        List<K> converted = new java.util.ArrayList<>(keys.size());
        for (com.hbm.ntm.world.SubChunkKey key : keys) {
            converted.add(factory.create(key.getChunkXPos(), key.getChunkZPos(), key.getSectionY()));
        }
        return converted;
    }

    public LegacySubChunkKeyFacade update(int chunkX, int chunkZ, int sectionY) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.sectionY = sectionY;
        int result = sectionY;
        result = 31 * result + chunkX;
        result = 31 * result + chunkZ;
        this.hash = result;
        return this;
    }

    public int getSubY() {
        return sectionY;
    }

    public int getSectionY() {
        return sectionY;
    }

    public int getChunkXPos() {
        return chunkX;
    }

    public int getChunkZPos() {
        return chunkZ;
    }

    public ChunkCoordIntPair getPos() {
        return new ChunkCoordIntPair(chunkX, chunkZ);
    }

    public ChunkPos modernPos() {
        return new ChunkPos(chunkX, chunkZ);
    }

    public long chunkLong() {
        return ChunkPos.asLong(chunkX, chunkZ);
    }

    public SectionPos sectionPos() {
        return SectionPos.of(chunkX, sectionY, chunkZ);
    }

    public long sectionLong() {
        return SectionPos.asLong(chunkX, sectionY, chunkZ);
    }

    public int getMinBlockX() {
        return SectionPos.sectionToBlockCoord(chunkX);
    }

    public int getMinBlockY() {
        return SectionPos.sectionToBlockCoord(sectionY);
    }

    public int getMinBlockZ() {
        return SectionPos.sectionToBlockCoord(chunkZ);
    }

    public int getMaxBlockX() {
        return getMinBlockX() + 15;
    }

    public int getMaxBlockY() {
        return getMinBlockY() + 15;
    }

    public int getMaxBlockZ() {
        return getMinBlockZ() + 15;
    }

    public boolean containsBlock(BlockPos pos) {
        return containsBlock(pos.getX(), pos.getY(), pos.getZ());
    }

    public boolean containsBlock(int blockX, int blockY, int blockZ) {
        return SectionPos.blockToSectionCoord(blockX) == chunkX
                && SectionPos.blockToSectionCoord(blockY) == sectionY
                && SectionPos.blockToSectionCoord(blockZ) == chunkZ;
    }

    public com.hbm.ntm.world.SubChunkKey modern() {
        return new com.hbm.ntm.world.SubChunkKey(chunkX, chunkZ, sectionY);
    }

    @Override
    public final int hashCode() {
        return hash;
    }

    @Override
    public final boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!acceptsKey(object)) {
            return false;
        }
        LegacySubChunkKeyFacade other = (LegacySubChunkKeyFacade) object;
        return sectionY == other.sectionY && chunkX == other.chunkX && chunkZ == other.chunkZ;
    }

    @Override
    public String toString() {
        return "SubChunkKey[" + chunkX + "," + sectionY + "," + chunkZ + "]";
    }

}
