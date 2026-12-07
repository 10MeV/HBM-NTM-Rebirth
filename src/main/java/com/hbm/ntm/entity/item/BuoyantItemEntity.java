package com.hbm.ntm.entity.item;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;

/** Modern networked carrier for 1.7.10 {@code EntityItemBuoyant}. */
public final class BuoyantItemEntity extends ItemEntity {
    public BuoyantItemEntity(EntityType<? extends BuoyantItemEntity> type, Level level) {
        super(type, level);
    }

    public BuoyantItemEntity(Level level, double x, double y, double z, ItemStack stack) {
        this(com.hbm.ntm.registry.ModEntityTypes.BUOYANT_ITEM.get(), level);
        setPos(x, y, z);
        setDeltaMovement(level.random.nextDouble() * 0.2D - 0.1D, 0.2D,
                level.random.nextDouble() * 0.2D - 0.1D);
        setItem(stack);
        lifespan = stack.getEntityLifespan(level);
    }

    @Override
    public void tick() {
        BlockPos below = BlockPos.containing(getX(), getY() - 0.0625D, getZ());
        var state = level().getBlockState(below);
        // Old water metadata 0..7 included sources and excluded falling water (8..15).
        if (state.getBlock() instanceof LiquidBlock && state.getFluidState().is(FluidTags.WATER)
                && state.getValue(LiquidBlock.LEVEL) < 8) {
            setDeltaMovement(getDeltaMovement().add(0.0D, 0.045D, 0.0D));
        }
        super.tick();
    }
}
