package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity;
import com.hbm.ntm.config.ServerConfig;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.Containers;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

public class PneumaticStorageClutterBlock extends BaseEntityBlock {
    public PneumaticStorageClutterBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PneumaticStorageClutterBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.PNEUMATIC_STORAGE_CLUTTER.get(),
                PneumaticStorageClutterBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof PneumaticStorageClutterBlockEntity storage) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, storage, buffer -> buffer.writeBlockPos(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PneumaticStorageClutterBlockEntity storage) {
            storage.loadFromPlacedStack(stack);
        }
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            boolean willHarvest, FluidState fluidState) {
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof PneumaticStorageClutterBlockEntity storage) {
            boolean keep = ServerConfig.crateKeepContentsEnabled();
            boolean dropBlock = !player.getAbilities().instabuild && (!keep || willHarvest);
            boolean oversized = keep && dropBlock && storage.hasOversizedDrop();
            if (oversized) {
                player.displayClientMessage(Component.literal("Warning: Container NBT exceeds 6kB, contents will be ejected!")
                        .withStyle(ChatFormatting.RED), false);
            }
            if (dropBlock) {
                // Both branches use the live table. Its condition controls the optional slot payload.
                HbmItemPoolRegistry.rollRemovalTable(server, pos, state, player)
                        .forEach(drop -> HbmInventoryMenuHelper.dropStack(level, pos, drop));
            }
            // The source allows breakBlock to spill only for keep-off or the oversized fallback.
            if (keep && !oversized) storage.clearForRemoval();
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluidState);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof PneumaticStorageClutterBlockEntity storage) {
            storage.removePneumaticNode();
            for (int slot = 0; slot < storage.getItems().getSlots(); slot++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                        storage.getItems().getStackInSlot(slot));
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public java.util.List<ItemStack> getDrops(BlockState state,
            net.minecraft.world.level.storage.loot.LootParams.Builder builder) {
        // The old removedByPlayer path made the populated block item itself;
        // normal loot would create a second empty block item.
        return java.util.List.of();
    }
}
