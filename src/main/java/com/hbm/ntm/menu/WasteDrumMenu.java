package com.hbm.ntm.menu;

import com.hbm.ntm.blockentity.WasteDrumBlockEntity;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.RBMKFuelRodItem;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.neutron.RBMKFuelRodRegistry;
import com.hbm.ntm.recipe.FuelPoolRecipe;
import com.hbm.ntm.recipe.FuelPoolRecipes;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmInventoryUtil;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class WasteDrumMenu extends AbstractContainerMenu implements RecipeTransferMenu {
    private static final int MACHINE_SLOT_COUNT = WasteDrumBlockEntity.SLOT_COUNT;
    private static final int PLAYER_START = MACHINE_SLOT_COUNT;
    private static final int PLAYER_END = PLAYER_START + 36;
    private static final int[][] SLOT_POSITIONS = {
            { 71, 21 }, { 89, 21 },
            { 53, 39 }, { 71, 39 }, { 89, 39 }, { 107, 39 },
            { 53, 57 }, { 71, 57 }, { 89, 57 }, { 107, 57 },
            { 71, 75 }, { 89, 75 }
    };

    private final WasteDrumBlockEntity blockEntity;

    public WasteDrumMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data) {
        this(containerId, playerInventory, getBlockEntity(playerInventory, data.readBlockPos()));
    }

    public WasteDrumMenu(int containerId, Inventory playerInventory, WasteDrumBlockEntity blockEntity) {
        super(ModMenuTypes.WASTE_DRUM.get(), containerId);
        this.blockEntity = blockEntity;
        for (int i = 0; i < SLOT_POSITIONS.length; i++) {
            addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(), i, SLOT_POSITIONS[i][0], SLOT_POSITIONS[i][1]));
        }
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, playerInventory, 8, 107, 165);
    }

    public WasteDrumBlockEntity getBlockEntity() {
        return blockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity.stillValid(player);
    }

    @Override
    public ResourceLocation transferAction() {
        return HbmNetworkActions.FUEL_POOL_TRANSFER;
    }

    public static CompoundTag transferRequest(FuelPoolRecipes.DisplayRecipe page) {
        var request = new CompoundTag();
        request.putString("Input", HbmRegistryUtil.itemKey(page.input().getItem()).toString());
        if (page.recipeId() != null) request.putString("Recipe", page.recipeId().toString());
        return request;
    }

    @Override
    public boolean hasTransferKey(CompoundTag request) {
        return request.contains("Input", Tag.TAG_STRING);
    }

    @Override
    public Result fillRecipe(Player player, CompoundTag request, boolean commit) {
        var key = ResourceLocation.tryParse(request.getString("Input"));
        var item = key == null ? null : HbmRegistryUtil.item(key).orElse(null);
        if (item == null || item instanceof FluidIconItem || player.isSpectator()) return Result.UNAVAILABLE;
        var recipe = RecipeTransferMenu.currentRecipe(player, request);
        if (item instanceof RBMKFuelRodItem rod) {
            if (request.contains("Recipe") || !RBMKFuelRodRegistry.find(rod.getLegacyRodId())
                    .map(RBMKFuelRodRegistry.Entry::craftable).orElse(false)) return Result.UNAVAILABLE;
        } else if (!(recipe instanceof FuelPoolRecipe)) {
            return Result.UNAVAILABLE;
        }

        // These are independent single-item slots. Never clear or rearrange
        // existing charges, and keep the real rod's yield, xenon and heat.
        int source = PLAYER_START;
        boolean moved = false;
        for (int i = 0; i < MACHINE_SLOT_COUNT; i++) {
            Slot target = getSlot(i);
            if (target.hasItem()) continue;
            while (source < PLAYER_END) {
                Slot slot = getSlot(source);
                ItemStack stack = slot.getItem();
                if (!stack.isEmpty() && stack.is(item) && slot.mayPickup(player) && target.mayPlace(stack)
                        && (item instanceof RBMKFuelRodItem
                            ? !FuelPoolRecipes.canExtract(stack)
                            : FuelPoolRecipes.findRecipe(player.level(), stack) == recipe)) {
                    if (!commit) return Result.READY;
                    target.setByPlayer(slot.remove(1));
                    if (!request.getBoolean("Max")) return Result.READY;
                    moved = true;
                    break;
                }
                source++;
            }
            if (source == PLAYER_END) return moved ? Result.READY : Result.MISSING;
        }
        return moved ? Result.READY : Result.OCCUPIED;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < MACHINE_SLOT_COUNT) {
            if (!HbmInventoryUtil.mergeItemStack(slots, stack, PLAYER_START, PLAYER_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!HbmInventoryUtil.mergeItemStack(slots, stack, 0, MACHINE_SLOT_COUNT, false)) {
            return ItemStack.EMPTY;
        }
        HbmInventoryMenuHelper.finishQuickMove(slot, stack);
        slot.onTake(player, stack.isEmpty() ? original : stack);
        return original;
    }

    private static WasteDrumBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        BlockEntity blockEntity = MultiblockHelper.resolveCoreBlockEntity(inventory.player.level(), pos);
        if (blockEntity instanceof WasteDrumBlockEntity drum) {
            return drum;
        }
        throw new IllegalStateException("Expected waste drum block entity at " + pos);
    }
}
