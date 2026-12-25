package com.hbm.ntm.menu;

import com.hbm.ntm.blockentity.NetworkSeparatorBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmMenuDataSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class NetworkSeparatorMenu extends AbstractContainerMenu {
    private final NetworkSeparatorBlockEntity blockEntity;
    private long throughputLimit;
    private int priorityOrdinal;

    public NetworkSeparatorMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, (NetworkSeparatorBlockEntity) inventory.player.level().getBlockEntity(data.readBlockPos()));
    }
    public NetworkSeparatorMenu(int id, Inventory inventory, NetworkSeparatorBlockEntity host) {
        super(ModMenuTypes.NETWORK_SEPARATOR.get(), id);
        blockEntity = host;
        throughputLimit = host.getConfiguredLimit();
        priorityOrdinal = host.getPriority().ordinal();
        HbmMenuDataSlots.addLong(this::addDataSlot, host::getConfiguredLimit, () -> throughputLimit, value -> throughputLimit = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> host.getPriority().ordinal(), value -> priorityOrdinal = value);
    }
    public NetworkSeparatorBlockEntity getBlockEntity() { return blockEntity; }
    public long getThroughputLimit() { return throughputLimit; }
    public int getPriorityOrdinal() { return priorityOrdinal; }
    @Override public boolean stillValid(Player player) {
        BlockPos pos = blockEntity.getBlockPos();
        return !blockEntity.isRemoved() && player.level().getBlockEntity(pos) == blockEntity
                && MultiblockHelper.isOperationalCoreLayoutComplete(player.level(), pos)
                && player.distanceToSqr(pos.getX()+.5, pos.getY()+.5, pos.getZ()+.5) <= 128;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
