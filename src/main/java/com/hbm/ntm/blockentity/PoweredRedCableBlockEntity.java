package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.PoweredRedCableBlock;
import com.hbm.ntm.energy.HbmEnergyNode;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class PoweredRedCableBlockEntity extends HbmEnergyNodeBlockEntity {
    public PoweredRedCableBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static PoweredRedCableBlockEntity switchEntity(BlockPos pos, BlockState state) {
        return new PoweredRedCableBlockEntity(ModBlockEntities.CABLE_SWITCH.get(), pos, state);
    }

    public static PoweredRedCableBlockEntity detectorEntity(BlockPos pos, BlockState state) {
        return new PoweredRedCableBlockEntity(ModBlockEntities.CABLE_DETECTOR.get(), pos, state);
    }

    /** An active legacy CableSwitch is still a TileEntityCableBaseNT conductor. */
    @Override
    protected HbmEnergyNode createEnergyNode() {
        return HbmEnergyNode.withStandardLegacyConnections(worldPosition);
    }

    @Override
    protected boolean shouldCreateEnergyNode() {
        // TileEntityCableSwitch gates the node only. Both switch types keep six physical connections.
        return getBlockState().getBlock() instanceof PoweredRedCableBlock cable && cable.isActive(getBlockState());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // Older block states saved the adjacent cable arms as disconnected while the switch was off.
        if (level != null && !level.isClientSide && getBlockState().getBlock() instanceof PoweredRedCableBlock cable
                && !cable.isActive(getBlockState())) {
            cable.updateNeighborConnectionStates(level, worldPosition);
        }
    }
}
