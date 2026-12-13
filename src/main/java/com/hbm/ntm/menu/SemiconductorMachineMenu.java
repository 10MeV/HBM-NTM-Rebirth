package com.hbm.ntm.menu;

import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.function.IntPredicate;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

/** Source GUI pixels and vanilla container scaling are shared by rendering and hit testing. */
public final class SemiconductorMachineMenu extends AbstractContainerMenu implements SemiconductorRecipeTransfer {
    private final SemiconductorMachineBlockEntity machine;
    private final CleanroomWarningSlot cleanroomWarning;

    public CleanroomWarningSlot cleanroomWarning() { return cleanroomWarning; }
    private final int machineSlots;

    public SemiconductorMachineMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, (SemiconductorMachineBlockEntity) MultiblockHelper.resolveCoreBlockEntity(
                inventory.player.level(), data.readBlockPos()));
        var snapshot = data.readNbt();
        if (snapshot != null) machine.handleClientSyncTag(snapshot);
    }

    public SemiconductorMachineMenu(int id, Inventory inventory, SemiconductorMachineBlockEntity machine) {
        super(ModMenuTypes.SEMICONDUCTOR_MACHINE.get(), id);
        this.machine = machine;
        cleanroomWarning = new CleanroomWarningSlot(machine, machine::needsCleanroomIndicator);
        addDataSlot(cleanroomWarning);
        boolean water = machine.kind() == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE;
        boolean grower = machine.kind() == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER;
        if (grower) {
            for (int row = 0; row < 4; row++)
                addSlot(new RecipeSlot(machine.inventory(), row, 24, 9 + row * 18, machine::isRecipeSlotLocked));
            addSlot(new SlotItemHandler(machine.inventory(), 4, 100, 63));
            addSlot(new SlotItemHandler(machine.inventory(), 5, 134, 72));
        } else if (water) {
            addSlot(new RecipeSlot(machine.inventory(), 0, 53, 38, machine::isRecipeSlotLocked));
            addSlot(new SlotItemHandler(machine.inventory(), 1, 152, 72));
        } else {
            addSlot(new RecipeSlot(machine.inventory(), 0, 41, 34, machine::isRecipeSlotLocked));
            for (int row = 0; row < 3; row++) for (int col = 0; col < 3; col++)
                addSlot(new SlotItemHandler(machine.inventory(), 1 + row * 3 + col, 91 + col * 18, 17 + row * 18));
            addSlot(new SlotItemHandler(machine.inventory(), 10, 147, 53));
        }
        machineSlots = slots.size();
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, inventory, 8,
                water || grower ? 122 : 84, water || grower ? 180 : 142);
    }

    public SemiconductorMachineBlockEntity machine() { return machine; }
    /** Shared by the semiconductor and lithography menus. Check the current batch on every operation. */
    static final class RecipeSlot extends SlotItemHandler {
        private final IntPredicate reserved;
        private final int inventorySlot;

        RecipeSlot(ItemStackHandler inventory, int slot, int x, int y, IntPredicate reserved) {
            super(inventory, slot, x, y);
            this.reserved = reserved;
            this.inventorySlot = slot;
        }

        static boolean locked(Slot slot) {
            return slot instanceof RecipeSlot input && input.reserved.test(input.inventorySlot);
        }

        @Override public boolean mayPickup(Player player) { return !locked(this) && super.mayPickup(player); }
        @Override public boolean mayPlace(ItemStack stack) { return !locked(this) && super.mayPlace(stack); }
        // Vanilla shift-merges into existing stacks without checking mayPlace. Keep misplaced
        // stacks from older saves removable, but do not let a quick move grow them.
        @Override public int getMaxStackSize() {
            if (locked(this)) return 0;
            ItemStack held = getItem();
            return !held.isEmpty() && !mayPlace(held) ? held.getCount() : super.getMaxStackSize();
        }
        // Forge's default size probe temporarily empties the slot, which would clamp a DUV/EUV battery.
        @Override public int getMaxStackSize(ItemStack stack) {
            return mayPlace(stack) ? Math.min(super.getMaxStackSize(), stack.getMaxStackSize()) : 0;
        }
    }

    @Override public void clicked(int index, int button, ClickType type, Player player) {
        if (index >= 0 && index < machineSlots && RecipeSlot.locked(slots.get(index))) return;
        super.clicked(index, button, type, player);
    }
    @Override public boolean canDragTo(Slot slot) { return !RecipeSlot.locked(slot) && super.canDragTo(slot); }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !RecipeSlot.locked(slot) && super.canTakeItemForPickAll(stack, slot);
    }
    @Override public boolean stillValid(Player player) {
        return machine.isEnergyLoaded() && machine.getLevel() != null
                && machine.getLevel().getBlockEntity(machine.getBlockPos()) == machine
                && HbmInventoryMenuHelper.stillValidBlockEntity(player, machine,
                        HbmInventoryMenuHelper.legacyMenuUseDistanceSqr(machine));
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || RecipeSlot.locked(slots.get(index)) || !slots.get(index).hasItem())
            return ItemStack.EMPTY;
        var slot = slots.get(index);
        ItemStack stack = slot.getItem(), original = stack.copy();
        boolean moved;
        if (index < machineSlots) moved = moveItemStackTo(stack, machineSlots, slots.size(), true);
        else if (HbmInventoryMenuHelper.isBatteryLike(stack))
            moved = moveItemStackTo(stack, machineSlots - 1, machineSlots, false);
        else moved = moveItemStackTo(stack, 0,
                machine.kind() == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER ? 4 : 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
