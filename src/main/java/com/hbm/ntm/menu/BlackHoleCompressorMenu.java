package com.hbm.ntm.menu;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.BlackHoleCompressorRecipe;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

/** Slot positions are the exact inner 16x16 rectangles in the supplied GUI. */
public final class BlackHoleCompressorMenu extends AbstractContainerMenu implements RecipeTransferMenu {
    static final int MACHINE_SLOTS = BlackHoleCompressorBlockEntity.INVENTORY_SIZE;
    private static final ResourceLocation TRANSFER = new ResourceLocation(HbmNtm.MOD_ID, "black_hole_compressor_transfer");
    private final BlackHoleCompressorBlockEntity machine;
    private final int[] clientInputCounts = new int[2];
    private final Set<Integer> dragSlots = new LinkedHashSet<>();
    private int dragMode = -1;

    public BlackHoleCompressorMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, resolve(inventory, data));
        CompoundTag snapshot = data.readNbt();
        if (snapshot != null) machine.handleClientSyncTag(snapshot);
    }

    public BlackHoleCompressorMenu(int id, Inventory inventory, BlackHoleCompressorBlockEntity machine) {
        super(ModMenuTypes.BLACK_HOLE_COMPRESSOR.get(), id);
        this.machine = machine;
        addSlot(new BulkInputSlot(0, 44, 23));
        addSlot(new BulkInputSlot(1, 44, 41));
        addSlot(HbmInventoryMenuHelper.legacyMachineSlot(machine.inventory(), 2, 91, 33));
        addSlot(HbmInventoryMenuHelper.outputSlot(machine.inventory(), 3, 130, 33));
        addSlot(HbmInventoryMenuHelper.outputSlot(machine.inventory(), 4, 152, 33));
        addSlot(HbmInventoryMenuHelper.legacyMachineSlot(machine.inventory(),
                BlackHoleCompressorBlockEntity.BATTERY_SLOT, 8, 82));
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, inventory, 27, 126, 184);
        // 16,384 fits a menu's signed short, but not the byte count on an ItemStack packet.
        for (int index = 0; index < clientInputCounts.length; index++) {
            int input = index;
            addDataSlot(new DataSlot() {
                @Override public int get() { return inputCount(input); }
                @Override public void set(int value) { clientInputCounts[input] = value; }
            });
        }
    }

    public BlackHoleCompressorBlockEntity machine() { return machine; }
    public int inputCount(int slot) { return server() ? machine.getInputCount(slot) : clientInputCounts[slot]; }

    private final class BulkInputSlot extends SlotItemHandler {
        BulkInputSlot(int input, int x, int y) {
            super(machine.inventory(), input, x, y);
        }
        @Override public ItemStack getItem() {
            ItemStack stack = super.getItem();
            // Large stacks use a singleton icon. The screen draws the synchronized total once.
            return stack.getCount() > stack.getMaxStackSize() ? stack.copyWithCount(1) : stack;
        }
        // Forge's default probe temporarily writes an empty stack. A bulk display is never writable this way.
        @Override public int getMaxStackSize(ItemStack stack) { return getMaxStackSize(); }
    }

    ItemStack bulkStack(int slot) {
        ItemStack sample = getSlot(slot).getItem();
        return sample.isEmpty() ? ItemStack.EMPTY : sample.copyWithCount(inputCount(slot));
    }

    private boolean server() { return machine.getLevel() != null && !machine.getLevel().isClientSide; }

    @Override public void clicked(int index, int button, ClickType type, Player player) {
        if (type == ClickType.QUICK_CRAFT) {
            if (server()) drag(index, button, player);
            return;
        }
        dragSlots.clear();
        dragMode = -1;
        if (type == ClickType.PICKUP_ALL) {
            if (server()) collect(button, player);
            return;
        }
        if (index < 0 || index > 1) {
            super.clicked(index, button, type, player);
            return;
        }
        if (!server() || player.isSpectator()) return;
        switch (type) {
            case PICKUP -> pickup(index, button);
            case QUICK_MOVE -> quickMoveStack(player, index);
            case SWAP -> swap(index, button, player);
            case THROW -> {
                if (getCarried().isEmpty()) {
                    ItemStack held = bulkStack(index);
                    if (!held.isEmpty()) player.drop(machine.inventory().extractItem(index,
                            button == 0 ? 1 : Math.min(held.getCount(), held.getMaxStackSize()), false), true);
                }
            }
            case CLONE -> {
                ItemStack held = bulkStack(index);
                if (player.getAbilities().instabuild && getCarried().isEmpty() && !held.isEmpty())
                    setCarried(held.copyWithCount(held.getMaxStackSize()));
            }
            default -> { }
        }
        broadcastChanges();
    }

    private void pickup(int index, int button) {
        if (button != 0 && button != 1) return;
        ItemStack stored = bulkStack(index), carried = getCarried();
        if (carried.isEmpty()) {
            if (stored.isEmpty()) return;
            int window = Math.min(stored.getCount(), stored.getMaxStackSize());
            setCarried(machine.inventory().extractItem(index, button == 0 ? window : (window + 1) / 2, false));
        } else if (stored.isEmpty() || ItemStack.isSameItemSameTags(stored, carried)) {
            int requested = button == 1 ? 1 : carried.getCount();
            ItemStack remainder = machine.inventory().insertItem(index, carried.copyWithCount(requested), false);
            carried.shrink(requested - remainder.getCount());
            setCarried(carried);
        } else if (stored.getCount() <= stored.getMaxStackSize()
                && machine.inventory().isItemValid(index, carried)) {
            machine.inventory().setStackInSlot(index, carried.copy());
            setCarried(stored);
        }
    }

    private void swap(int index, int button, Player player) {
        if ((button < 0 || button > 8) && button != 40) return;
        ItemStack hotbar = player.getInventory().getItem(button), stored = bulkStack(index);
        if (hotbar.isEmpty()) {
            if (!stored.isEmpty()) player.getInventory().setItem(button, machine.inventory().extractItem(index,
                    Math.min(stored.getCount(), stored.getMaxStackSize()), false));
        } else if (stored.isEmpty() || ItemStack.isSameItemSameTags(stored, hotbar)) {
            player.getInventory().setItem(button, machine.inventory().insertItem(index, hotbar, false));
        } else if (stored.getCount() <= stored.getMaxStackSize() && machine.inventory().isItemValid(index, hotbar)) {
            machine.inventory().setStackInSlot(index, hotbar.copy());
            player.getInventory().setItem(button, stored);
        }
    }

    private void collect(int button, Player player) {
        ItemStack carried = getCarried();
        if (carried.isEmpty() || player.isSpectator()) return;
        for (int step = 0; step < slots.size() && carried.getCount() < carried.getMaxStackSize(); step++) {
            int i = button == 1 ? slots.size() - 1 - step : step;
            Slot slot = getSlot(i);
            ItemStack held = i < 2 ? bulkStack(i) : slot.getItem();
            if (held.isEmpty() || !ItemStack.isSameItemSameTags(held, carried) || !slot.mayPickup(player)) continue;
            int requested = Math.min(carried.getMaxStackSize() - carried.getCount(), held.getCount());
            ItemStack taken = i < 2 ? machine.inventory().extractItem(i, requested, false) : slot.remove(requested);
            carried.grow(taken.getCount());
            slot.onTake(player, taken);
        }
        setCarried(carried);
        broadcastChanges();
    }

    /** Handle the whole drag so capped display windows do not limit the real bulk capacity. */
    private void drag(int index, int button, Player player) {
        int header = button & 3, mode = (button >> 2) & 3;
        if (player.isSpectator()) return;
        if (header == 0) {
            dragSlots.clear();
            dragMode = !getCarried().isEmpty() && (mode == 0 || mode == 1 || mode == 2 && player.getAbilities().instabuild)
                    ? mode : -1;
        } else if (header == 1 && dragMode == mode && index >= 0 && index < slots.size()) {
            Slot slot = getSlot(index);
            ItemStack carried = getCarried(), held = index < 2 ? bulkStack(index) : slot.getItem();
            int limit = index < 2 ? machine.inventory().getSlotLimit(index) : Math.min(slot.getMaxStackSize(carried), carried.getMaxStackSize());
            if (!carried.isEmpty() && slot.mayPlace(carried) && canDragTo(slot)
                    && (held.isEmpty() || ItemStack.isSameItemSameTags(held, carried)) && held.getCount() < limit
                    && (mode == 2 || carried.getCount() > dragSlots.size())) dragSlots.add(index);
        } else if (header == 2 && dragMode == mode && !dragSlots.isEmpty()) {
            ItemStack carried = getCarried();
            int each = mode == 0 ? carried.getCount() / dragSlots.size() : mode == 1 ? 1 : Integer.MAX_VALUE;
            for (int target : dragSlots) {
                if (carried.isEmpty() && mode != 2) break;
                Slot slot = getSlot(target);
                ItemStack held = target < 2 ? bulkStack(target) : slot.getItem();
                int limit = target < 2 ? machine.inventory().getSlotLimit(target) : Math.min(slot.getMaxStackSize(carried), carried.getMaxStackSize());
                int amount = Math.min(each, limit - held.getCount());
                if (mode != 2) amount = Math.min(amount, carried.getCount());
                if (amount <= 0 || !slot.mayPlace(carried) || !held.isEmpty() && !ItemStack.isSameItemSameTags(held, carried)) continue;
                if (target < 2) {
                    ItemStack remainder = machine.inventory().insertItem(target, carried.copyWithCount(amount), false);
                    amount -= remainder.getCount();
                } else slot.set(carried.copyWithCount(held.getCount() + amount));
                if (mode != 2) carried.shrink(amount);
            }
            setCarried(carried);
            dragSlots.clear();
            dragMode = -1;
            broadcastChanges();
        } else {
            dragSlots.clear();
            dragMode = -1;
        }
    }

    @Override public boolean stillValid(Player player) {
        return machine.getLevel() != null && machine.getLevel().getBlockEntity(machine.getBlockPos()) == machine
                && HbmInventoryMenuHelper.stillValidMultiblockMachine(player, machine,
                        HbmInventoryMenuHelper.legacyMenuUseDistanceSqr(machine));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (!server() || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        var slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        if (index < 2) {
            ItemStack original = slot.getItem().copy();
            boolean moved = false;
            while (!bulkStack(index).isEmpty()) {
                ItemStack stored = bulkStack(index);
                ItemStack window = stored.copyWithCount(Math.min(stored.getCount(), stored.getMaxStackSize()));
                int before = window.getCount();
                moveItemStackTo(window, MACHINE_SLOTS, slots.size(), true);
                int amount = before - window.getCount();
                if (amount == 0) break;
                machine.inventory().extractItem(index, amount, false);
                moved = true;
            }
            return moved ? original : ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < MACHINE_SLOTS) moved = moveItemStackTo(stack, MACHINE_SLOTS, slots.size(), true);
        else if (HbmInventoryMenuHelper.isLegacyBatteryItem(stack))
            moved = moveItemStackTo(stack, BlackHoleCompressorBlockEntity.BATTERY_SLOT, MACHINE_SLOTS, false);
        else if (stack.is(ModItems.PARTICLE_DIGAMMA.get())) moved = moveItemStackTo(stack, 2, 3, false);
        else {
            // ItemStackHandler may retain the inserted instance when the destination was empty.
            // The player slot is updated below and must not share that instance.
            ItemStack remainder = stack.copy();
            // Fill the current identity before opening an empty input slot.
            for (int pass = 0; pass < 2; pass++) for (int target = 0; target < 2; target++) {
                ItemStack stored = bulkStack(target);
                if (pass == 0 ? stored.isEmpty() : !stored.isEmpty()) continue;
                remainder = machine.inventory().insertItem(target, remainder, false);
            }
            moved = remainder.getCount() != stack.getCount();
            stack.setCount(remainder.getCount());
        }
        if (!moved) return ItemStack.EMPTY;
        HbmInventoryMenuHelper.finishQuickMove(slot, stack);
        slot.onTake(player, stack);
        return original;
    }

    @Override public ResourceLocation transferAction() { return TRANSFER; }
    @Override public Result fillRecipe(Player player, CompoundTag request, boolean commit) {
        if (player.isSpectator() || !(RecipeTransferMenu.currentRecipe(player, request)
                instanceof BlackHoleCompressorRecipe recipe)) return Result.UNAVAILABLE;
        return BlackHoleCompressorRecipeTransfer.fill(this, recipe, player, request.getBoolean("Max"), commit);
    }

    private static BlackHoleCompressorBlockEntity resolve(Inventory inventory, FriendlyByteBuf data) {
        var pos = data.readBlockPos();
        var blockEntity = MultiblockHelper.resolveCoreBlockEntity(inventory.player.level(), pos);
        if (blockEntity instanceof BlackHoleCompressorBlockEntity compressor) return compressor;
        throw new IllegalStateException("Expected black-hole compressor at " + pos);
    }
}
