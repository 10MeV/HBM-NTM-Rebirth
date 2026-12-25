package com.hbm.ntm.menu;

import com.hbm.ntm.network.HbmGuiControlSecurity;
import com.hbm.ntm.network.HbmMenuActionReceiver;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** The SlotPattern drag path shared by the pneumatic menus in GuiInfoContainer. */
public abstract class PneumaticFilterMenu extends AbstractContainerMenu implements HbmMenuActionReceiver {
    public static final int ACTION_SET_PATTERN = 0;

    protected PneumaticFilterMenu(MenuType<?> type, int containerId) {
        super(type, containerId);
    }

    public abstract BlockEntity getBlockEntity();

    public boolean acceptsPattern(int index) {
        if (index < 0 || index >= slots.size()) return false;
        Slot slot = slots.get(index);
        return slot.isActive() && HbmInventoryMenuHelper.isLegacyPatternSlot(slot);
    }

    @Override
    public final boolean canReceiveMenuAction(ServerPlayer player, int action, int menuId, CompoundTag data) {
        return action == ACTION_SET_PATTERN && menuId == containerId && player.containerMenu == this
                && data.contains("slot", Tag.TAG_INT) && data.contains("stack", Tag.TAG_COMPOUND)
                && acceptsPattern(data.getInt("slot")) && stillValid(player)
                && HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, getBlockEntity());
    }

    @Override
    public final void handleMenuAction(ServerPlayer player, int action, int menuId, CompoundTag data) {
        if (!canReceiveMenuAction(player, action, menuId, data)) return;
        int index = data.getInt("slot");
        ItemStack pattern = ItemStack.of(data.getCompound("stack"));
        if (pattern.isEmpty() || pattern.getCount() > 64) return;
        // The slot copies one item, or the requested count for an exporter. Never touch the cursor.
        slots.get(index).set(pattern);
        onPatternDropped(index);
    }

    protected void onPatternDropped(int index) {
    }
}
