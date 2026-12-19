package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnector;
import com.hbm.ntm.fluid.HbmFluidNet;
import com.hbm.ntm.fluid.HbmFluidNode;
import com.hbm.ntm.fluid.HbmFluidNodeHost;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FluidDuctExhaustBlockEntity extends BlockEntity implements HbmFluidConnector, HbmFluidNodeHost,
        LegacyLookOverlayProvider {
    private final HbmFluidNode[] nodes = new HbmFluidNode[SmokeExhaustPollution.SMOKES.length];

    public FluidDuctExhaustBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_DUCT_EXHAUST.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidDuctExhaustBlockEntity exhaust) {
        if (!level.isClientSide) {
            exhaust.ensureFluidNodes();
            boolean changed = false;
            for (HbmFluidNode node : exhaust.nodes) {
                if (node != null) {
                    changed |= node.refreshExternalInputs(level, exhaust, true);
                }
            }
            if (changed && state.getBlock() instanceof HbmFluidNodeBlock block) {
                block.updateConnectionState(level, pos);
            }
        }
    }

    @Override
    public void setChanged() {
        NetworkBlockUpdates.markChanged(this);
    }

    @Override
    public HbmFluidNode getFluidNode() {
        return nodes[0];
    }

    public HbmFluidNet getFluidNet(FluidType type) {
        for (int i = 0; i < SmokeExhaustPollution.SMOKES.length; i++) {
            if (SmokeExhaustPollution.SMOKES[i] == type) {
                return nodes[i] == null ? null : nodes[i].getFluidNet();
            }
        }
        return null;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(net.minecraft.world.level.Level level, BlockPos viewedPos) {
        return LegacyLookOverlay.forBlock(this, LegacyLookOverlayLines.fluidNames(SmokeExhaustPollution.SMOKES));
    }

    @Override
    public void refreshFluidNode() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (int i = 0; i < SmokeExhaustPollution.SMOKES.length; i++) {
            FluidType type = SmokeExhaustPollution.SMOKES[i];
            if (nodes[i] != null) {
                HbmFluidNodespace.destroyNode(level, worldPosition, type);
                nodes[i] = null;
            }
            // TileEntityPipeExhaust inherits IFluidPipeMK2#createNode, whose
            // node declares all six endpoint positions for every smoke type.
            nodes[i] = HbmFluidNodespace.createNode(level, new HbmFluidNode(worldPosition, type));
        }
    }

    @Override
    public void removeFluidNode() {
        if (level != null && !level.isClientSide) {
            for (FluidType type : SmokeExhaustPollution.SMOKES) {
                HbmFluidNodespace.destroyNode(level, worldPosition, type);
            }
        }
        for (int i = 0; i < nodes.length; i++) {
            nodes[i] = null;
        }
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return side != null && SmokeExhaustPollution.isSmoke(type);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshFluidNode();
    }

    private void ensureFluidNodes() {
        for (HbmFluidNode node : nodes) {
            if (node == null || node.isExpired()) {
                refreshFluidNode();
                return;
            }
        }
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER && side != null && !isRemoved()) {
            for (HbmFluidNode node : nodes) {
                if (node != null) {
                    LazyOptional<IFluidHandler> output = node.pipeOutput(side);
                    if (output.isPresent()) {
                        return output.cast();
                    }
                }
            }
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        for (HbmFluidNode node : nodes) {
            if (node != null) {
                node.detachExternalInputs();
            }
        }
        super.invalidateCaps();
    }

    @Override
    public void setRemoved() {
        removeFluidNode();
        super.setRemoved();
    }
}
