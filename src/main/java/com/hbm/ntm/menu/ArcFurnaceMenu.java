package com.hbm.ntm.menu;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.blockentity.ArcFurnaceBlockEntity;
import com.hbm.ntm.item.ArcElectrodeItem;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmMenuDataSlots;
import com.hbm.ntm.multiblock.MultiblockHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class ArcFurnaceMenu extends AbstractContainerMenu implements com.hbm.ntm.api.tile.LegacyUpgradeInfoMenu {
    private static final int MACHINE_SLOT_COUNT = ArcFurnaceBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INVENTORY_START = MACHINE_SLOT_COUNT;
    private static final int HOTBAR_END = PLAYER_INVENTORY_START + 36;

    private final ArcFurnaceBlockEntity blockEntity;
    private long power;
    private long maxPower;
    private float progress;
    private int processTime;
    private int consumption;
    private int lid;
    private int liquidMode;
    private int progressing;
    private int hasMaterial;
    private int liquidAmount;
    private int liquidColor = 0xFFFFFF;
    private int liquidMaterialId = -1;
    private int maxLiquid = 1;

    public ArcFurnaceMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data) {
        this(containerId, playerInventory, getBlockEntity(playerInventory, data.readBlockPos()));
    }

    public ArcFurnaceMenu(int containerId, Inventory playerInventory, ArcFurnaceBlockEntity blockEntity) {
        super(ModMenuTypes.ARC_FURNACE.get(), containerId);
        this.blockEntity = blockEntity;
        addMachineSlots(playerInventory);
        addDataSlots();
    }

    private void addMachineSlots(Inventory playerInventory) {
        for (int i = 0; i < 3; i++) {
            addSlot(HbmInventoryMenuHelper.legacyMachineSlot(blockEntity.getItems(), i, 62 + i * 18, 22));
        }
        addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(),
                ArcFurnaceBlockEntity.SLOT_BATTERY, 8, 108));
        addSlot(HbmInventoryMenuHelper.plainMachineSlot(blockEntity.getItems(),
                ArcFurnaceBlockEntity.SLOT_UPGRADE, 152, 108));
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 5; column++) {
                int slot = ArcFurnaceBlockEntity.SLOT_GRID_START + column + row * 5;
                addSlot(new net.minecraftforge.items.SlotItemHandler(blockEntity.getItems(), slot,
                        44 + column * 18, 54 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return blockEntity.isValidManualGridInput(slot, stack);
                    }

                    @Override
                    public int getMaxStackSize() {
                        return hasItem() ? blockEntity.getMaxInputSize() : 1;
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        if (!hasItem()) return 1;
                        int limit = blockEntity.gridInputLimit(stack);
                        // Never give Slot.safeInsert negative space after a mode or upgrade change.
                        return ItemStack.isSameItemSameTags(getItem(), stack)
                                ? Math.max(getItem().getCount(), limit) : limit;
                    }

                    @Override
                    public boolean mayPickup(Player player) {
                        return true;
                    }

                    @Override
                    public ItemStack remove(int amount) {
                        return blockEntity.getItems().extractItem(slot, amount, false);
                    }
                });
            }
        }
        for (int i = 0; i < 5; i++) {
            addSlot(HbmInventoryMenuHelper.legacyMachineSlot(blockEntity.getItems(),
                    ArcFurnaceBlockEntity.SLOT_QUEUE_START + i, 44 + i * 18, 129));
        }
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, playerInventory, 8, 174, 232);
    }

    private void addDataSlots() {
        HbmMenuDataSlots.addLong(this::addDataSlot, blockEntity::getPower, () -> power, value -> power = value);
        HbmMenuDataSlots.addLong(this::addDataSlot, blockEntity::getMaxPower,
                () -> maxPower, value -> maxPower = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> Float.floatToRawIntBits(blockEntity.getProgressFraction()),
                value -> progress = Float.intBitsToFloat(value));
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getProcessTime, value -> processTime = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::consumption, value -> consumption = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> Math.round(blockEntity.getLid() * 1000.0F),
                value -> lid = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> blockEntity.isLiquidMode() ? 1 : 0,
                value -> liquidMode = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> blockEntity.isProgressing() ? 1 : 0,
                value -> progressing = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, () -> blockEntity.hasMaterial() ? 1 : 0,
                value -> hasMaterial = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getLiquidAmount, value -> liquidAmount = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getLiquidColor, value -> liquidColor = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getLiquidMaterialId,
                value -> liquidMaterialId = value);
        HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getMaxLiquid, value -> maxLiquid = value);
    }

    public ArcFurnaceBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public long getPower() {
        return power;
    }

    public long getMaxPower() {
        return maxPower;
    }

    public int getConsumption() {
        return consumption;
    }

    public boolean isLiquidMode() {
        return liquidMode != 0;
    }

    public boolean isProgressing() {
        return progressing != 0;
    }

    public boolean hasMaterial() {
        return hasMaterial != 0;
    }

    public float getLid() {
        return lid / 1000.0F;
    }

    public int getPowerBarHeight(int maxHeight) {
        return maxPower <= 0L ? 0 : (int) (power * maxHeight / maxPower);
    }

    public int getProgressBarHeight(int maxHeight) {
        return (int) (progress * maxHeight);
    }

    public int getLiquidAmount() {
        return liquidAmount;
    }

    public int getLiquidColor() {
        return liquidColor;
    }

    public int getLiquidHeight(int maxHeight) {
        return getLiquidHeight(liquidAmount, maxHeight);
    }

    public int getLiquidHeight(long amount, int maxHeight) {
        return (int) Math.max(0, Math.min(maxHeight, amount * maxHeight / Math.max(1, maxLiquid)));
    }

    public List<Mats.MaterialStack> getLiquidStacks() {
        return blockEntity.getLiquidStacks();
    }

    public List<Component> getLiquidTooltip(boolean showMb) {
        List<Component> lines = new ArrayList<>();
        for (var stack : getLiquidStacks()) {
            lines.add(Component.translatable(stack.material.getUnlocalizedName())
                    .append(": ").append(Mats.formatAmountComponent(stack.amount, showMb))
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (lines.isEmpty()) {
            lines.add(liquidTooltip(showMb).withStyle(liquidAmount > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED));
        }
        return lines;
    }

    public MutableComponent liquidTooltip(boolean showMb) {
        if (liquidMaterialId < 0 || liquidAmount <= 0) {
            return Component.translatable("text.hbm_ntm_rebirth.c6c094bc0054");
        }
        NTMMaterial material = Mats.matById.get(liquidMaterialId);
        if (material == null) {
            return Component.translatable("text.hbm_ntm_rebirth.eed434226bc0", Mats.formatAmountComponent(liquidAmount, showMb));
        }
        return Component.translatable(material.getUnlocalizedName())
                .append(": ").append(Mats.formatAmountComponent(liquidAmount, showMb));
    }

    @Override
    public boolean stillValid(Player player) {
        return HbmInventoryMenuHelper.stillValidMultiblockMachine(player, blockEntity, HbmInventoryMenuHelper.legacyMenuUseDistanceSqr(blockEntity));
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
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!movePlayerStackToMachine(stack)) {
            return ItemStack.EMPTY;
        }
        HbmInventoryMenuHelper.finishQuickMove(slot, stack);
        return original;
    }

    private boolean movePlayerStackToMachine(ItemStack stack) {
        if (HbmInventoryMenuHelper.isLegacyBatteryItem(stack)) {
            return HbmInventoryMenuHelper.moveStackToAnyRange(slots, stack,
                    ArcFurnaceBlockEntity.SLOT_BATTERY, ArcFurnaceBlockEntity.SLOT_BATTERY + 1);
        }
        if (stack.getItem() instanceof ArcElectrodeItem electrode && !electrode.burnt()) {
            return HbmInventoryMenuHelper.moveStackToAnyRange(slots, stack,
                    ArcFurnaceBlockEntity.SLOT_ELECTRODE_0, ArcFurnaceBlockEntity.SLOT_ELECTRODE_2 + 1);
        }
        if (stack.getItem() instanceof ItemMachineUpgrade) {
            return HbmInventoryMenuHelper.moveStackToAnyRange(slots, stack,
                    ArcFurnaceBlockEntity.SLOT_UPGRADE, ArcFurnaceBlockEntity.SLOT_UPGRADE + 1);
        }
        return HbmInventoryMenuHelper.moveStackToAnyRange(slots, stack,
                ArcFurnaceBlockEntity.SLOT_QUEUE_START, ArcFurnaceBlockEntity.SLOT_QUEUE_END + 1);
    }

    private static ArcFurnaceBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        BlockEntity blockEntity = MultiblockHelper.resolveCoreBlockEntity(inventory.player.level(), pos);
        if (blockEntity instanceof ArcFurnaceBlockEntity furnace) {
            return furnace;
        }
        throw new IllegalStateException("Expected arc furnace block entity at " + pos);
    }

    @Override
    public com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider getUpgradeInfoProvider() {
        return blockEntity;
    }
}
