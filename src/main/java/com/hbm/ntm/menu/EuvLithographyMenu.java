package com.hbm.ntm.menu;

import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.menu.SemiconductorMachineMenu.RecipeSlot;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;

/** All coordinates are native GUI pixels; menu slots and rendering share the same vanilla scale. */
public final class EuvLithographyMenu extends AbstractContainerMenu implements SemiconductorRecipeTransfer {
    public static final int[][] MACHINE_SLOTS = {
            {8, 15}, {115, 15}, {115, 53},
            {8, 86}, {26, 86}, {44, 86}, {62, 86}, {80, 86}, {98, 86}, {116, 86}, {152, 84}
    };
    private final EuvLithographyBlockEntity machine;
    private final CleanroomWarningSlot cleanroomWarning;

    public CleanroomWarningSlot cleanroomWarning() { return cleanroomWarning; }
    public EuvLithographyMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, (EuvLithographyBlockEntity) MultiblockHelper.resolveCoreBlockEntity(
                inventory.player.level(), data.readBlockPos()));
        var snapshot = data.readNbt();
        if (snapshot != null) machine.handleClientSyncTag(snapshot);
    }
    public EuvLithographyMenu(int id, Inventory inventory, EuvLithographyBlockEntity machine) {
        super(ModMenuTypes.EUV_LITHOGRAPHY.get(), id);
        this.machine = machine;
        cleanroomWarning = new CleanroomWarningSlot(machine, machine::needsCleanroomIndicator);
        addDataSlot(cleanroomWarning);
        for (int slot = 0; slot < MACHINE_SLOTS.length; slot++) {
            int x = MACHINE_SLOTS[slot][0], y = MACHINE_SLOTS[slot][1];
            if (slot == EuvLithographyBlockEntity.OUTPUT_SLOT || slot == EuvLithographyBlockEntity.BATTERY_SLOT)
                addSlot(new SlotItemHandler(machine.inventory(), slot, x, y));
            else addSlot(new RecipeSlot(machine.inventory(), slot, x, y, machine::isRecipeSlotLocked));
        }
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, inventory, 8, 134, 192);
    }
    public EuvLithographyBlockEntity machine() { return machine; }
    @Override public void clicked(int index, int button, ClickType type, Player player) {
        if (index >= 0 && index < MACHINE_SLOTS.length && RecipeSlot.locked(slots.get(index))) return;
        super.clicked(index, button, type, player);
    }
    @Override public boolean canDragTo(Slot slot) { return !RecipeSlot.locked(slot) && super.canDragTo(slot); }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !RecipeSlot.locked(slot) && super.canTakeItemForPickAll(stack, slot);
    }
    @Override public boolean stillValid(Player player) {
        return machine.isEnergyLoaded() && machine.getLevel().getBlockEntity(machine.getBlockPos()) == machine
                && HbmInventoryMenuHelper.stillValidBlockEntity(player, machine,
                HbmInventoryMenuHelper.legacyMenuUseDistanceSqr(machine));
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || RecipeSlot.locked(slots.get(index)) || !slots.get(index).hasItem())
            return ItemStack.EMPTY;
        var slot = slots.get(index);
        ItemStack stack = slot.getItem(), original = stack.copy();
        boolean moved;
        if (index < 11) moved = moveItemStackTo(stack, 11, 47, true);
        else if (HbmInventoryMenuHelper.isBatteryLike(stack)) moved = moveItemStackTo(stack, 10, 11, false);
        else if (EuvLithographyBlockEntity.isLightSource(stack)) moved = moveItemStackTo(stack, 0, 1, false);
        else if (EuvLithographyBlockEntity.isWaferInput(stack)) moved = moveItemStackTo(stack, 2, 3, false);
        else moved = moveItemStackTo(stack, 3, 10, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
