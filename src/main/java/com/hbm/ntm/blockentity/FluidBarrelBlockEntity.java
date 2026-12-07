package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.FluidBarrelBlock;
import com.hbm.ntm.fluid.FluidReleaseType;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.CorrosiveFluidTrait;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.world.saveddata.TomImpactSavedData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;

public class FluidBarrelBlockEntity extends FluidTankBlockEntity {
    private static final List<FluidPort> ADJACENT_PORTS = HbmFluidPortLayouts.allAdjacent();

    public FluidBarrelBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state, ModBlockEntities.FLUID_BARREL.get(),
                new HbmFluidTank(HbmFluids.NONE, getVariant(state).capacity()));
    }

    public FluidBarrelBlock.Variant getVariant() {
        return getVariant(getBlockState());
    }

    @Override
    protected boolean checkHazards() {
        if (getTank().isEmpty() || level == null) {
            return false;
        }

        FluidBarrelBlock.Variant variant = getVariant();
        FluidType type = getTank().getTankType();

        if (variant != FluidBarrelBlock.Variant.ANTIMATTER && type.isAntimatter()) {
            int fill = getTank().getFill();
            dropInventoryItems();
            level.destroyBlock(worldPosition, false);
            level.explode(null, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                    worldPosition.getZ() + 0.5D, 5.0F, true, Level.ExplosionInteraction.BLOCK);
            getTank().setFill(0);
            return fill > 0;
        }

        CorrosiveFluidTrait corrosive = type.getTrait(CorrosiveFluidTrait.class);
        if (variant == FluidBarrelBlock.Variant.PLASTIC && (type.isHot() || corrosive != null)) {
            dropInventoryItems();
            level.destroyBlock(worldPosition, false);
            playFizz();
            return true;
        }

        if (isWaterInTomFirestorm()) {
            explodeTomWaterBarrel();
            return true;
        }

        if (variant == FluidBarrelBlock.Variant.CORRODED) {
            boolean changed = false;
            if (level.random.nextInt(3) == 0) {
                FluidType releasedType = getTank().getTankType();
                getTank().drain(1, false);
                com.hbm.ntm.fluid.HbmFluidReleaseEffects.applyLegacyPollutingRelease(level, worldPosition,
                        releasedType, FluidReleaseType.SPILL, 1.0F);
                changed = true;
            }
            if (level.random.nextInt(3 * 60 * 20) == 0) {
                dropInventoryItems();
                level.destroyBlock(worldPosition, false);
                changed = true;
            }
            return changed;
        }

        return false;
    }

    private boolean isWaterInTomFirestorm() {
        if (level == null || getTank().getTankType() != HbmFluids.WATER) {
            return false;
        }
        if (level.getBrightness(LightLayer.SKY, worldPosition) <= 7) {
            return false;
        }
        return TomImpactSavedData.forLevel(level)
                .map(data -> data.fire() > 1.0e-5F)
                .orElse(false);
    }

    private void explodeTomWaterBarrel() {
        if (level == null || level.isClientSide) {
            return;
        }
        dropInventoryItems();
        level.destroyBlock(worldPosition, false);
        getTank().setFill(0);
        level.explode(null, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D, 5.0F, true, Level.ExplosionInteraction.BLOCK);
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return ADJACENT_PORTS;
    }

    @Override
    protected boolean usesBarrelIoOrder() {
        return true;
    }

    @Override
    protected long getTransferSpeedFloor() {
        return 250L;
    }

    @Override
    public long getProviderSpeed(FluidType type, int pressure) {
        // TileEntityBarrel inherits the unrestricted MK2 sender, unlike the large tank.
        return 1_000_000_000L;
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return 1_000_000_000L;
    }

    @Override
    protected int legacyNetworkPackRange() {
        return 50;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.barrel");
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return type == getTank().getTankType();
    }

    @Override
    public boolean isDamagedForFluidRepair() {
        return false;
    }

    @Override
    public void explodeFromFluidOverpressure(Level level, BlockPos pos) {
        if (level == null || level.isClientSide || level.isEmptyBlock(pos)) {
            return;
        }
        dropInventoryItems();
        level.removeBlock(pos, false);
        level.explode(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 5.0F,
                Level.ExplosionInteraction.NONE);
    }

    @Override
    protected IItemHandler getExternalItemHandler() {
        return getTankContainerAutomationItemHandler();
    }

    @Override
    public void writePersistentState(CompoundTag persistent) {
        if (getTank().getFill() == 0) {
            return;
        }
        getTank().writeToNbt(persistent, "tank");
        persistent.putShort("mode", (short) getMode());
    }

    @Override
    public void readPersistentState(CompoundTag persistent) {
        getTank().readFromNbt(persistent, "tank");
        int mode = persistent.contains("mode") ? persistent.getShort("mode") : persistent.getShort("nbt");
        setMode(mode);
        setChanged();
        if (level != null) {
            refreshFluidNodeState();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    private void playFizz() {
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    private void dropInventoryItems() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (net.minecraft.world.item.ItemStack stack : getDrops()) {
            Block.popResource(level, worldPosition, stack);
        }
    }

    private static FluidBarrelBlock.Variant getVariant(BlockState state) {
        return state.getBlock() instanceof FluidBarrelBlock barrel
                ? barrel.variant()
                : FluidBarrelBlock.Variant.PLASTIC;
    }
}
