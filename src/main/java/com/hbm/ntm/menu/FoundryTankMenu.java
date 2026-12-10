package com.hbm.ntm.menu;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.blockentity.FoundryTankBlockEntity;
import com.hbm.ntm.blockentity.FoundryTankReservoir;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmMenuDataSlots;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** The clicked cell is only an interaction anchor; data always describes the whole connected pool. */
public class FoundryTankMenu extends AbstractContainerMenu {
    private final FoundryTankBlockEntity tank;
    private final boolean client;
    private final List<NTMMaterial> materials = Mats.orderedList.stream().sorted(Comparator.comparingInt(mat -> mat.id)).toList();
    private final int[] amounts = new int[materials.size()];
    private int capacity;
    private int poolSize;
    private FoundryTankReservoir lastReservoir;
    private long lastRevision = Long.MIN_VALUE;

    public FoundryTankMenu(int id, Inventory inventory, FriendlyByteBuf data) {
        this(id, inventory, (FoundryTankBlockEntity) inventory.player.level().getBlockEntity(data.readBlockPos()));
    }
    public FoundryTankMenu(int id, Inventory inventory, FoundryTankBlockEntity tank) {
        super(ModMenuTypes.FOUNDRY_TANK.get(), id);
        this.tank = java.util.Objects.requireNonNull(tank);
        client = inventory.player.level().isClientSide;
        refresh();
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, inventory, 8, 132, 190);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> capacity, value -> capacity = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> poolSize, value -> poolSize = value);
        for (int index = 0; index < amounts.length; index++) {
            final int slot = index;
            HbmMenuDataSlots.addInt(this::addDataSlot, () -> amounts[slot], value -> amounts[slot] = Math.max(0, value));
        }
    }
    private void refresh() {
        if (client) return;
        var reservoir = tank.reservoir();
        if (reservoir == lastReservoir && reservoir.revision() == lastRevision) return;
        java.util.Arrays.fill(amounts, 0);
        for (MaterialStack stack : tank.getMaterials()) {
            int index = materials.indexOf(stack.material);
            if (index >= 0) amounts[index] = stack.amount;
        }
        capacity = tank.getCapacity(); poolSize = tank.getPoolSize();
        lastReservoir = reservoir; lastRevision = reservoir.revision();
    }
    @Override public void broadcastChanges() { refresh(); super.broadcastChanges(); }
    public int capacity() { return capacity; }
    public int poolSize() { return poolSize; }
    public List<MaterialStack> getMaterials() {
        var stacks = new java.util.ArrayList<MaterialStack>();
        for (int index = 0; index < amounts.length; index++) if (amounts[index] > 0)
            stacks.add(new MaterialStack(materials.get(index), amounts[index]));
        return stacks;
    }
    public FoundryTankBlockEntity getTank() { return tank; }
    @Override public boolean stillValid(Player player) {
        return !tank.isRemoved() && tank.getLevel() == player.level()
                && player.level().getBlockEntity(tank.getBlockPos()) == tank
                && player.distanceToSqr(tank.getBlockPos().getX() + .5, tank.getBlockPos().getY() + .5,
                    tank.getBlockPos().getZ() + .5) <= 64;
    }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size() || !slots.get(index).hasItem()) return ItemStack.EMPTY;
        var slot = slots.get(index); var stack = slot.getItem(); var copy = stack.copy();
        if (!(index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player, stack); return copy;
    }
}
