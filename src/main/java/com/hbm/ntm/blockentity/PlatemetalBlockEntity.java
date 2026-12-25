package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.PlatemetalBlock;
import com.hbm.ntm.client.ClientGeometryInvalidationBridge;
import com.hbm.ntm.block.RedWireCoatedCt;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelProperty;

/** Lifecycle invalidation for the shared snapshot-based legacy CT model. */
public final class PlatemetalBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity {
    public static final ModelProperty<RedWireCoatedCt.Data> CT_PROPERTY = new ModelProperty<>();

    public PlatemetalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLATEMETAL.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshConnectedTextureModelData();
    }

    @Override
    public void setRemoved() {
        refreshConnectedTextureModelData();
        super.setRemoved();
    }

    public void refreshConnectedTextureModelData() {
        if (level != null && level.isClientSide && getBlockState().getBlock() instanceof PlatemetalBlock) {
            ClientGeometryInvalidationBridge.scheduleNeighborhood(worldPosition);
        }
    }
}
