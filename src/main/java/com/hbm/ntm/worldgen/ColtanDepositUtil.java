package com.hbm.ntm.worldgen;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import java.util.Random;
import net.minecraft.core.BlockPos;

public final class ColtanDepositUtil {
    public static final int LEGACY_RANGE = 750;

    // The center is a pure function of the seed. Keep Gaussian generation out of
    // the hot ring predicate: Microsoft Java 17.0.8 crashed in C2 while inlining
    // that path. Bound retained seeds and let Guava serialize concurrent loads.
    private static final LoadingCache<Long, BlockPos> CENTERS = CacheBuilder.newBuilder()
            .maximumSize(16)
            .build(new CacheLoader<>() {
                @Override
                public BlockPos load(Long worldSeed) {
                    return calculateCenter(worldSeed);
                }
            });

    public static BlockPos center(long worldSeed) {
        return CENTERS.getUnchecked(worldSeed);
    }

    private static BlockPos calculateCenter(long worldSeed) {
        Random random = new Random(worldSeed + 5L);
        int x = (int) (random.nextGaussian() * 1500.0D);
        int z = (int) (random.nextGaussian() * 1500.0D);
        return new BlockPos(x, 0, z);
    }

    public static boolean isInsideDepositRing(long worldSeed, int x, int z, int ring) {
        BlockPos center = center(worldSeed);
        int range = LEGACY_RANGE / Math.max(1, ring);
        return x <= center.getX() + range && x >= center.getX() - range
                && z <= center.getZ() + range && z >= center.getZ() - range;
    }

    public static boolean isInsideDeposit(long worldSeed, int x, int z) {
        return isInsideDepositRing(worldSeed, x, z, 1);
    }

    private ColtanDepositUtil() {
    }
}
