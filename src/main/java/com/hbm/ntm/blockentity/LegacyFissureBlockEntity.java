package com.hbm.ntm.blockentity;

import api.hbm.fluid.IFluidStandardSender;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Fluid MK2 lava sender preserved from {@code BlockFissure.TileEntityFissure}. */
public final class LegacyFissureBlockEntity extends BlockEntity implements IFluidStandardSender {
    public static final int LAVA_CAPACITY = 1_000;
    private final FluidTank lava = new FluidTank(HbmFluids.LAVA, LAVA_CAPACITY);
    private final List<HbmFluidTank> tanks = List.of(lava);
    private final HbmFluidPortSubscriptionTracker[] ports = java.util.stream.IntStream.range(0, 6)
            .mapToObj(ignored -> new HbmFluidPortSubscriptionTracker()).toArray(HbmFluidPortSubscriptionTracker[]::new);

    public LegacyFissureBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEGACY_FISSURE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LegacyFissureBlockEntity fissure) {
        fissure.tickServer(level, pos);
    }

    private void tickServer(Level level, BlockPos pos) {
        if (level.isClientSide || isRemoved()) return;
        // Canonical BlockFissure updates TilePortShapes.around before replenishing its source.
        for (Direction side : Direction.values()) ports[side.ordinal()].refreshProviderIncludingEmptyNoReport(
                level, pos, HbmFluidPortLayouts.adjacent(side), lava, this);
        lava.setFill(LAVA_CAPACITY);
    }

    /** TilePortShapes.around has one typed outward connection on every physical face. */
    public boolean canConnect(FluidType type, Direction side) {
        return type == HbmFluids.LAVA && side != null;
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) for (var port : ports)
            port.detachAllTrackedDetailed(level, worldPosition, null, this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide) for (var port : ports)
            port.detachAllTrackedDetailed(level, worldPosition, null, this);
        super.onChunkUnloaded();
    }

    public FluidTank lavaTank() {
        return lava;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return tanks;
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return tanks;
    }
}
