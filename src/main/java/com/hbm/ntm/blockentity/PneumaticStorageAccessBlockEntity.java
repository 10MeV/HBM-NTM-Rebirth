package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.PneumaticStorageAccessMenu;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class PneumaticStorageAccessBlockEntity extends PneumaticCacheBlockEntity {

    public PneumaticStorageAccessBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PNEUMATIC_STORAGE_ACCESS.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PneumaticStorageAccessBlockEntity access) {
        access.refreshCache();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.pneumoStorageAccess");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PneumaticStorageAccessMenu(containerId, inventory, this);
    }
}
