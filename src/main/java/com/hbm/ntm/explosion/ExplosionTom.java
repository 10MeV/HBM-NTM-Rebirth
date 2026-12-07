package com.hbm.ntm.explosion;

import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

public class ExplosionTom {
    public int posX;
    public int posY;
    public int posZ;
    public int lastposX = 0;
    public int lastposZ = 0;
    public int radius;
    public int radius2;
    public Level level;
    private int n = 1;
    private int nlimit;
    private int shell;
    private int leg;
    private int element;

    public ExplosionTom(int x, int y, int z, Level level, int radius) {
        this.posX = x;
        this.posY = y;
        this.posZ = z;
        this.level = level;
        this.radius = radius;
        this.radius2 = radius * radius;
        this.nlimit = this.radius2 * 4;
    }

    public void saveToNbt(CompoundTag tag, String name) {
        tag.putInt(name + "posX", posX);
        tag.putInt(name + "posY", posY);
        tag.putInt(name + "posZ", posZ);
        tag.putInt(name + "lastposX", lastposX);
        tag.putInt(name + "lastposZ", lastposZ);
        tag.putInt(name + "radius", radius);
        tag.putInt(name + "radius2", radius2);
        tag.putInt(name + "n", n);
        tag.putInt(name + "nlimit", nlimit);
        tag.putInt(name + "shell", shell);
        tag.putInt(name + "leg", leg);
        tag.putInt(name + "element", element);
    }

    public void readFromNbt(CompoundTag tag, String name) {
        posX = tag.getInt(name + "posX");
        posY = tag.getInt(name + "posY");
        posZ = tag.getInt(name + "posZ");
        lastposX = tag.getInt(name + "lastposX");
        lastposZ = tag.getInt(name + "lastposZ");
        radius = tag.getInt(name + "radius");
        radius2 = tag.getInt(name + "radius2");
        n = tag.getInt(name + "n");
        nlimit = tag.getInt(name + "nlimit");
        shell = tag.getInt(name + "shell");
        leg = tag.getInt(name + "leg");
        element = tag.getInt(name + "element");
    }

    public boolean update() {
        if (level == null || level.isClientSide() || n == 0) {
            return true;
        }

        breakColumn(lastposX, lastposZ);
        shell = (int) Math.floor((Math.sqrt(n) + 1.0D) / 2.0D);
        int shell2 = shell * 2;
        if (shell2 == 0) {
            return true;
        }

        leg = (int) Math.floor((double) (n - (shell2 - 1) * (shell2 - 1)) / shell2);
        element = (n - (shell2 - 1) * (shell2 - 1)) - shell2 * leg - shell + 1;
        lastposX = leg == 0 ? shell : leg == 1 ? -element : leg == 2 ? -shell : element;
        lastposZ = leg == 0 ? element : leg == 1 ? shell : leg == 2 ? -element : -shell;
        n++;
        return n > nlimit;
    }

    public int currentWorldX() {
        return posX + lastposX;
    }

    public int currentWorldZ() {
        return posZ + lastposZ;
    }

    private void breakColumn(int x, int z) {
        int distanceRemaining = radius2 - (x * x + z * z);
        if (distanceRemaining <= 0) {
            return;
        }

        int worldX = posX + x;
        int worldZ = posZ + z;
        // MathHelper.sqrt_double returned float in 1.7.10, even when assigned to double.
        double distance = (float) Math.sqrt(Math.pow(posX - worldX, 2.0D) + Math.pow(posZ - worldZ, 2.0D));
        int terrain = 63;
        double radialDistance = Math.sqrt(x * x + z * z);
        double craterBase = terrain - Math.pow(Math.E, -Math.pow(radialDistance, 2.0D) / 40000.0D) * 13.0D + level.random.nextInt(2);
        double craterRing = craterBase + Math.pow(Math.E, -Math.pow(radialDistance - 200.0D, 2.0D) / 400.0D) * 13.0D;
        int craterFloor = (int) (craterRing + Math.pow(Math.E, -Math.pow(radialDistance - 500.0D, 2.0D) / 2000.0D) * 37.0D);

        int minBuildHeight = level.getMinBuildHeight();
        // The legacy 256..0 probe meant "from the top of the world down", not
        // an absolute modern Y=256 cap.  Starting at this dimension's ceiling
        // preserves that terrain-search contract in tall and negative-Y worlds.
        int sampleTop = level.getMaxBuildHeight() - 1;
        // WORLD_SURFACE tracks exactly !state.isAir(), including water and
        // foliage. Its first-free Y replaces only the empty top-of-column scan;
        // all destructive writes still use Level, in the original order.
        // Obtain the real chunk first: Level#getHeight returns the world bottom
        // for an unloaded chunk, whereas the source getBlock always loads it.
        int surface = level.getChunk(worldX >> 4, worldZ >> 4)
                .getHeight(Heightmap.Types.WORLD_SURFACE, worldX & 15, worldZ & 15);
        int floorProbe = craterFloor >= minBuildHeight && craterFloor <= sampleTop
                ? craterFloor : minBuildHeight - 1;
        int firstMatch = Math.max(surface, floorProbe);
        int y = firstMatch >= minBuildHeight ? Math.min(sampleTop, firstMatch) : sampleTop;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos base = new BlockPos.MutableBlockPos();

        int height = terrain - 14;
        int offset = 20;
        int threshold = (int) ((float) radialDistance * (float) (height + offset) / (float) radius)
                + level.random.nextInt(2) - offset;
        // A source threshold at/below zero dug to the old world floor. Preserve
        // that meaning, and the source's untouched bottom layer, in modern worlds.
        if (threshold <= 0) {
            threshold = minBuildHeight;
        }
        while (y > threshold && y > minBuildHeight) {
            cursor.set(worldX, y, worldZ);
            if (y <= craterFloor) {
                level.setBlock(cursor, level.random.nextInt(200) == 0 ? tektiteOreState() : tektiteState(), 2);
            } else if (y > terrain + 1) {
                if (distance < 500.0D) {
                    clearVolatileNeighborhood(cursor, neighbor);
                    clearBlock(cursor, 2);
                }
            } else {
                floodLavaNeighborhood(cursor, neighbor, base);
                level.setBlock(cursor, Blocks.LAVA.defaultBlockState(), 2);
            }
            y--;
        }
    }

    private void clearVolatileNeighborhood(BlockPos center, BlockPos.MutableBlockPos cursor) {
        for (int dx = -2; dx < 3; dx++) {
            for (int dy = -2; dy < 3; dy++) {
                for (int dz = -2; dz < 3; dz++) {
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (level.isOutsideBuildHeight(cursor)) {
                        continue;
                    }
                    if (isTomVolatile(level.getBlockState(cursor))) {
                        clearBlock(cursor, 3);
                        clearBlock(center, 3);
                    }
                }
            }
        }
    }

    private void floodLavaNeighborhood(BlockPos center, BlockPos.MutableBlockPos cursor,
            BlockPos.MutableBlockPos baseCursor) {
        for (int dx = -2; dx < 3; dx++) {
            for (int dy = -2; dy < 3; dy++) {
                for (int dz = -2; dz < 3; dz++) {
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    baseCursor.set(center.getX() + dx, center.getY(), center.getZ() + dz);
                    if (level.isOutsideBuildHeight(cursor) || level.isOutsideBuildHeight(baseCursor)) {
                        continue;
                    }
                    BlockState scannedState = level.getBlockState(cursor);
                    BlockState baseState = level.getBlockState(baseCursor);
                    if (isLegacyWaterBlock(scannedState) || scannedState.is(Blocks.ICE) || baseState.isAir()) {
                        level.setBlock(baseCursor, Blocks.LAVA.defaultBlockState(), 2);
                        level.setBlock(center, Blocks.LAVA.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private boolean isTomVolatile(BlockState state) {
        return isLegacyWaterBlock(state)
                || state.is(Blocks.ICE)
                // Material.snow is the thin snow layer, not craftedSnow or
                // modern powder snow. ignitedByLava carries old canBurn.
                || state.is(Blocks.SNOW)
                || state.ignitedByLava();
    }

    private static boolean isLegacyWaterBlock(BlockState state) {
        return state.is(Blocks.WATER);
    }

    private void clearBlock(BlockPos pos, int flags) {
        LegacyExplosionFluidCleanup.clearBlockOrLegacyLiquidNeighborhood(level, pos, flags);
    }

    private static BlockState tektiteState() {
        return ModBlocks.TEKTITE.get().defaultBlockState();
    }

    private static BlockState tektiteOreState() {
        return ModBlocks.ORE_TEKTITE_OSMIRIDIUM.get().defaultBlockState();
    }
}
