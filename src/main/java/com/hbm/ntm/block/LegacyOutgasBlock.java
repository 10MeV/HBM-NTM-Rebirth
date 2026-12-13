package com.hbm.ntm.block;

import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.TickTask;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

@SuppressWarnings("deprecation")
public class LegacyOutgasBlock extends RadiatingHazardBlock {
    private final Supplier<? extends Block> gas;
    private final boolean onBreak;
    private final boolean onNeighbour;
    private final boolean walkingRelease;
    private final boolean volumeReleaseOnBreak;

    public LegacyOutgasBlock(String legacyName, Properties properties, Supplier<? extends Block> gas, boolean onBreak, boolean onNeighbour) {
        this(legacyName, properties, gas, onBreak, onNeighbour, false);
    }

    public LegacyOutgasBlock(String legacyName, Properties properties, Supplier<? extends Block> gas, boolean onBreak, boolean onNeighbour, boolean walkingRelease) {
        this(legacyName, properties, gas, onBreak, onNeighbour, walkingRelease, false);
    }

    public LegacyOutgasBlock(String legacyName, Properties properties, Supplier<? extends Block> gas, boolean onBreak, boolean onNeighbour,
            boolean walkingRelease, boolean volumeReleaseOnBreak) {
        super(legacyName, properties);
        this.gas = gas;
        this.onBreak = onBreak;
        this.onNeighbour = onNeighbour;
        this.walkingRelease = walkingRelease;
        this.volumeReleaseOnBreak = volumeReleaseOnBreak;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction direction = Direction.values()[random.nextInt(6)];
        placeGas(level, pos.relative(direction));
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (level.isClientSide || !onNeighbour || level.random.nextInt(3) != 0) {
            return;
        }

        for (Direction direction : Direction.values()) {
            placeGas(level, pos.relative(direction));
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (volumeReleaseOnBreak && state.getBlock() != newState.getBlock()) {
            scheduleGasRelease(level, pos, gas, false, true);
        }
    }

    @Override
    public void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience) {
        super.spawnAfterBreak(state, level, pos, tool, dropExperience);
        // The old dropBlockAsItemWithChance hook was bypassed by silk harvests.
        if (onBreak && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) == 0) {
            scheduleGasRelease(level, pos, gas, true, false);
        }
    }

    /** Finish the normal removal/drop transaction before replacing its cell with gas. */
    public static void scheduleGasRelease(Level level, BlockPos pos, Supplier<? extends Block> gas,
            boolean atCenter, boolean volume) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        BlockPos origin = pos.immutable();
        // execute() may run inline on the server thread; tell() always queues this operation.
        serverLevel.getServer().tell(new TickTask(serverLevel.getServer().getTickCount(), () -> {
            if (!serverLevel.hasChunkAt(origin)) return;
            Block gasBlock = gas.get();
            if (atCenter) placeGas(serverLevel, origin, gasBlock);
            if (volume) releaseGasVolume(serverLevel, origin, gasBlock);
        }));
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        BlockPos above = pos.above();
        if (!level.isClientSide && walkingRelease && level.isEmptyBlock(above) && level.random.nextInt(10) == 0) {
            level.setBlock(above, gas.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        if (level.isClientSide && walkingRelease && level.isEmptyBlock(above) && gas.get() == ModBlocks.GAS_ASBESTOS.get()) {
            ParticleUtil.spawnOutgasTownAuraBurst(level, pos, level.random, 5);
        }
    }

    private void placeGas(Level level, BlockPos pos) {
        placeGas(level, pos, gas.get());
    }

    private static void placeGas(Level level, BlockPos pos, Block gas) {
        if (!level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos) && level.isEmptyBlock(pos)) {
            level.setBlock(pos, gas.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static void releaseGasVolume(Level level, BlockPos pos, Block gas) {
        for (int ix = -2; ix <= 2; ix++) {
            for (int iy = -2; iy <= 2; iy++) {
                for (int iz = -2; iz <= 2; iz++) {
                    int legacySum = Math.abs(ix + iy + iz);
                    if (legacySum > 0 && legacySum < 5) {
                        placeGas(level, pos.offset(ix, iy, iz), gas);
                    }
                }
            }
        }
    }
}

