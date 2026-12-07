package com.hbm.ntm.menu;

import com.hbm.ntm.blockentity.BasicMachineBlockEntity;
import com.hbm.ntm.item.ItemPressStamp;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmMenuDataSlots;
import com.hbm.ntm.multiblock.MultiblockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.ForgeHooks;

public class BasicMachineMenu extends AbstractContainerMenu {
    private static final int PLAYER_INVENTORY_START = 13;
    private static final int PLAYER_INVENTORY_END = PLAYER_INVENTORY_START + 27;
    private static final int HOTBAR_END = PLAYER_INVENTORY_END + 9;

    private final BasicMachineBlockEntity blockEntity;

    public BasicMachineMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data) {
        this(containerId, playerInventory, getBlockEntity(playerInventory, data.readBlockPos()));
    }

    public BasicMachineMenu(int containerId, Inventory playerInventory, BasicMachineBlockEntity blockEntity) {
        super(ModMenuTypes.BASIC_MACHINE.get(), containerId);
        this.blockEntity = blockEntity;

        addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(), BasicMachineBlockEntity.SLOT_FUEL, 26, 53));
        addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(), BasicMachineBlockEntity.SLOT_STAMP, 80, 17));
        addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(), BasicMachineBlockEntity.SLOT_INPUT, 80, 53));
        // The legacy burner press is one of the achievement-producing machines.  Its
        // output cannot rely on Forge's crafting-grid event, so retain the player-aware
        // output slot used by the other production machines.
        addSlot(HbmInventoryMenuHelper.craftingOutputSlot(playerInventory.player, blockEntity.getItems(),
                BasicMachineBlockEntity.SLOT_OUTPUT, 140, 35));
        for (int column = 0; column < 9; column++) {
            addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(),
                    BasicMachineBlockEntity.SLOT_STORAGE_START + column, 8 + column * 18, 84));
        }
        addPlayerInventory(playerInventory);
        addMachineDataSlots(blockEntity);
    }

    public int getProgressWidth(int maxWidth) {
        int maxProgress = blockEntity.getMaxProgress();
        if (maxProgress <= 0) {
            return 0;
        }
        return blockEntity.getProgress() * maxWidth / maxProgress;
    }

    public int getPressHeight(int maxHeight) {
        return blockEntity.getPress() * maxHeight / BasicMachineBlockEntity.MAX_PRESS;
    }

    public int getSpeedPercent() {
        return blockEntity.getSpeed() * 100 / BasicMachineBlockEntity.MAX_SPEED;
    }

    public int getStoredOperations() {
        return blockEntity.getBurnTime() / BasicMachineBlockEntity.FUEL_PER_OPERATION;
    }

    @Override
    public boolean stillValid(Player player) {
        return HbmInventoryMenuHelper.stillValidBlockEntity(player, blockEntity, HbmInventoryMenuHelper.legacyMenuUseDistanceSqr(blockEntity));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < PLAYER_INVENTORY_START) {
                if (!HbmInventoryMenuHelper.legacyMergeItemStack(slots, stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (ForgeHooks.getBurnTime(stack, RecipeType.SMELTING) > 0) {
                if (!mergeFirstLegacyRange(stack,
                        BasicMachineBlockEntity.SLOT_FUEL, BasicMachineBlockEntity.SLOT_FUEL + 1,
                        BasicMachineBlockEntity.SLOT_STORAGE_START, BasicMachineBlockEntity.SLOT_STORAGE_END)) {
                    return ItemStack.EMPTY;
                }
            } else if (stack.getItem() instanceof ItemPressStamp) {
                if (!mergeFirstLegacyRange(stack,
                        BasicMachineBlockEntity.SLOT_STAMP, BasicMachineBlockEntity.SLOT_STAMP + 1,
                        BasicMachineBlockEntity.SLOT_STORAGE_START, BasicMachineBlockEntity.SLOT_STORAGE_END)) {
                    return ItemStack.EMPTY;
                }
            } else if (!mergeFirstLegacyRange(stack,
                    BasicMachineBlockEntity.SLOT_INPUT, BasicMachineBlockEntity.SLOT_INPUT + 1,
                    BasicMachineBlockEntity.SLOT_STORAGE_START, BasicMachineBlockEntity.SLOT_STORAGE_END)) {
                return ItemStack.EMPTY;
            }

            HbmInventoryMenuHelper.finishQuickMove(slot, stack);
            if (index == BasicMachineBlockEntity.SLOT_OUTPUT) {
                com.hbm.ntm.util.AchievementHandler.fire(player, result);
            }
        }
        return result;
    }

    private boolean mergeFirstLegacyRange(ItemStack stack, int... ranges) {
        for (int i = 0; i < ranges.length; i += 2) {
            if (HbmInventoryMenuHelper.legacyMergeItemStack(slots, stack, ranges[i], ranges[i + 1], false)) return true;
        }
        return false;
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 132 + row * 18));
            }
        }

        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 190));
        }
    }

    private void addMachineDataSlots(BasicMachineBlockEntity blockEntity) {
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getProgress, blockEntity::setProgress);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getBurnTime, blockEntity::setBurnTime);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getSpeed, blockEntity::setSpeed);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getPress, blockEntity::setPress);
    }

    private static BasicMachineBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        BlockEntity blockEntity = MultiblockHelper.resolveCoreBlockEntity(inventory.player.level(), pos);
        if (blockEntity instanceof BasicMachineBlockEntity basicMachine) {
            return basicMachine;
        }
        throw new IllegalStateException("Expected basic machine block entity at " + pos);
    }
}
