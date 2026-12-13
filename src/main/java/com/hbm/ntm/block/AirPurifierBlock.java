package com.hbm.ntm.block;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayBlockProvider;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Source Air Vent appearance and crosshair UI; no gas/depressurization effects. */
public class AirPurifierBlock extends BaseEntityBlock implements LegacyLookOverlayBlockProvider {
    public AirPurifierBlock(Properties properties) { super(properties); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AirPurifierBlockEntity(pos, state); }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server)
            com.hbm.ntm.room.SealedRoomManager.get(server).purifierRemoved(pos);
        super.onRemove(state, level, pos, replacement, moving);
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.AIR_PURIFIER.get(), AirPurifierBlockEntity::serverTick);
    }
    @Override public @Nullable LegacyLookOverlay getLookOverlay(Level level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof AirPurifierBlockEntity purifier ? purifier.lookOverlay() : null;
    }
}
