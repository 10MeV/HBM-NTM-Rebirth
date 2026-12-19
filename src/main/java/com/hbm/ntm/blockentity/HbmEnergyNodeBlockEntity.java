package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.HbmEnergyNodeBlock;
import com.hbm.ntm.energy.HbmEnergyNode;
import com.hbm.ntm.energy.HbmEnergyConnectionUtil;
import com.hbm.ntm.energy.HbmEnergyConnector;
import com.hbm.ntm.energy.HbmEnergyNodeHost;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

public abstract class HbmEnergyNodeBlockEntity extends BlockEntity implements HbmEnergyNodeHost, HbmEnergyConnector {
    private HbmEnergyNode energyNode;
    private LazyOptional<IEnergyStorage>[] cableInputs;

    @SuppressWarnings("unchecked")
    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ENERGY && side != null && !isRemoved()
                && getBlockState().getBlock() instanceof HbmEnergyNodeBlock && shouldCreateEnergyNode()
                && canConnectEnergy(side)) {
            if (cableInputs == null) cableInputs = new LazyOptional[6];
            int index = side.ordinal();
            if (cableInputs[index] == null) {
                cableInputs[index] = LazyOptional.of(() -> new CableInput(side));
            }
            return cableInputs[index].cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        var old = cableInputs;
        cableInputs = null;
        if (old != null) {
            for (var view : old) if (view != null) view.invalidate();
        }
    }

    private final class CableInput implements IEnergyStorage {
        private final Direction side;
        private final LazyOptional<IEnergyStorage>[] generation = cableInputs;

        CableInput(Direction side) { this.side = side; }

        @Override public boolean canReceive() {
            return generation == cableInputs && !isRemoved() && shouldCreateEnergyNode() && canConnectEnergy(side);
        }

        @Override public int receiveEnergy(int amount, boolean simulate) {
            if (amount <= 0 || !canReceive() || !(level instanceof ServerLevel server)
                    || !server.getServer().isSameThread() || energyNode == null || energyNode.isExpired()
                    || !com.hbm.ntm.util.HbmRegistryUtil.isCurrentBlockEntity(HbmEnergyNodeBlockEntity.this)) return 0;
            var net = energyNode.getPowerNet();
            return net == null ? 0 : net.receiveFromCable(amount, simulate);
        }

        @Override public int extractEnergy(int amount, boolean simulate) { return 0; }
        @Override public boolean canExtract() { return false; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return receiveEnergy(Integer.MAX_VALUE, true); }
    }

    protected HbmEnergyNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static <T extends HbmEnergyNodeBlockEntity> void serverTick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        if (!level.isClientSide) {
            blockEntity.refreshEnergyNodeState();
        }
    }

    @Override
    public HbmEnergyNode getEnergyNode() {
        return energyNode;
    }

    protected Set<Direction> getEnergyConnections() {
        return level == null
                ? Set.of()
                : HbmEnergyConnectionUtil.collectNodeConnections(level, worldPosition, this);
    }

    protected HbmEnergyNode createEnergyNode() {
        return new HbmEnergyNode(worldPosition, getEnergyConnections());
    }

    @Override
    public void refreshEnergyNode() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (!shouldCreateEnergyNode()) {
            removeEnergyNode();
            return;
        }
        if (energyNode != null) {
            HbmEnergyNodespace.destroyNode(level, energyNode);
            energyNode = null;
        }
        energyNode = HbmEnergyNodespace.createNode(level, createEnergyNode());
    }

    protected boolean shouldCreateEnergyNode() {
        return true;
    }

    protected void refreshEnergyNodeState() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean shouldCreateNode = shouldCreateEnergyNode();
        boolean hasNode = energyNode != null && !energyNode.isExpired();
        if (!shouldCreateNode) {
            if (energyNode != null) {
                removeEnergyNode();
            }
            return;
        }
        if (!hasNode) {
            refreshEnergyNode();
        } else if (!(getBlockState().getBlock() instanceof HbmEnergyNodeBlock)) {
            // Cables declare a fixed six-way node. Only wire hosts have a mutable port layout.
            HbmEnergyNode currentShape = createEnergyNode();
            if (!energyNode.getPositions().equals(currentShape.getPositions())
                    || !energyNode.getConnectionPoints().equals(currentShape.getConnectionPoints())) {
                refreshEnergyNode();
            }
        }
        if (energyNode != null) {
            boolean fixedCable = getBlockState().getBlock() instanceof HbmEnergyNodeBlock;
            if (energyNode.refreshExternalInputs(level, this, true, fixedCable)
                    && getBlockState().getBlock() instanceof HbmEnergyNodeBlock cable) {
                cable.updateConnectionState(level, worldPosition);
            }
        }
    }

    @Override
    public void removeEnergyNode() {
        if (level == null || level.isClientSide) {
            energyNode = null;
            return;
        }
        HbmEnergyNodespace.destroyNode(level, energyNode);
        energyNode = null;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshEnergyNodeState();
    }

    @Override
    public void setRemoved() {
        removeEnergyNode();
        super.setRemoved();
    }
}
