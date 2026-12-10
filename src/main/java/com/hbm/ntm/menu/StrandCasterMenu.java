package com.hbm.ntm.menu;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.blockentity.StrandCasterBlockEntity;
import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import com.hbm.ntm.multiblock.MultiblockHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class StrandCasterMenu extends AbstractContainerMenu {
    private static final int MACHINE_SLOT_COUNT = StrandCasterBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INVENTORY_START = MACHINE_SLOT_COUNT;
    private static final int PLAYER_SLOT_END = PLAYER_INVENTORY_START + 36;

    private final StrandCasterBlockEntity blockEntity;
    private HbmFluidGuiHelper.TankData waterTank;
    private HbmFluidGuiHelper.TankData steamTank;
    private int moltenAmount;
    private int moltenColor;
    private int moltenMaterialId = -1;
    private int moltenCapacity;
    private final List<NTMMaterial> materials = Mats.orderedList.stream()
            .sorted(java.util.Comparator.comparingInt(material -> material.id)).toList();
    private final int[] amounts = new int[materials.size()];
    private long lastRevision = Long.MIN_VALUE;

    public StrandCasterMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data) {
        this(containerId, playerInventory, getBlockEntity(playerInventory, data.readBlockPos()));
    }

    public StrandCasterMenu(int containerId, Inventory playerInventory, StrandCasterBlockEntity blockEntity) {
        super(ModMenuTypes.STRAND_CASTER.get(), containerId);
        this.blockEntity = blockEntity;
        refreshMaterials();
        addSlot(HbmInventoryMenuHelper.legacyMachineSlot(blockEntity.getItems(),
                StrandCasterBlockEntity.SLOT_MOLD, 57, 62));
        HbmInventoryMenuHelper.addCraftingOutputSlots(this::addSlot, playerInventory.player, blockEntity.getItems(),
                StrandCasterBlockEntity.SLOT_OUTPUT_START, 125, 26, 3, 2);
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, playerInventory, 8, 132, 190);
        addDataSlots();
    }

    public HbmFluidGuiHelper.TankData getWaterTank() {
        return waterTank;
    }

    public HbmFluidGuiHelper.TankData getSteamTank() {
        return steamTank;
    }

    public List<Component> getWaterTankTooltip(boolean showHidden) {
        return waterTank.tooltip(showHidden);
    }

    public List<Component> getSteamTankTooltip(boolean showHidden) {
        return steamTank.tooltip(showHidden);
    }

    public int getMoltenPixels() {
        return moltenHeight(moltenAmount);
    }

    public int moltenHeight(long amount) {
        return (int) Math.max(0, Math.min(amount * 79 / Math.max(1, moltenCapacity), 92));
    }

    public List<Mats.MaterialStack> getMoltenMaterials() {
        var result = new java.util.ArrayList<Mats.MaterialStack>();
        for (int index = 0; index < amounts.length; index++) if (amounts[index] > 0)
            result.add(new Mats.MaterialStack(materials.get(index), amounts[index]));
        return result;
    }

    public List<Component> getMoltenTooltip(boolean showMb) {
        var lines = new java.util.ArrayList<Component>();
        for (var stack : getMoltenMaterials()) lines.add(Component.translatable(stack.material.getUnlocalizedName())
                .append(": ").append(Mats.formatAmountComponent(stack.amount, showMb))
                .withStyle(net.minecraft.ChatFormatting.YELLOW));
        if (lines.isEmpty()) lines.add(getMoltenText(showMb));
        lines.add(Mats.formatAmountComponent(moltenAmount, showMb).append(" / ")
                .append(Mats.formatAmountComponent(moltenCapacity, showMb)));
        return lines;
    }

    private void refreshMaterials() {
        if (blockEntity.getLevel() != null && blockEntity.getLevel().isClientSide) return;
        if (lastRevision == blockEntity.getMoltenRevision()) return;
        java.util.Arrays.fill(amounts, 0);
        for (var stack : blockEntity.getMoltenMaterials()) {
            int index = materials.indexOf(stack.material);
            if (index >= 0) amounts[index] = stack.amount;
        }
        lastRevision = blockEntity.getMoltenRevision();
    }

    @Override public void broadcastChanges() { refreshMaterials(); super.broadcastChanges(); }

    public int getMoltenColor() {
        return moltenColor;
    }

    public Component getMoltenText(boolean showMb) {
        NTMMaterial material = moltenMaterialId < 0 ? null : Mats.matById.get(moltenMaterialId);
        if (moltenAmount <= 0 || material == null) {
            return Component.translatable("text.hbm_ntm_rebirth.c6c094bc0054").withStyle(net.minecraft.ChatFormatting.RED);
        }
        return Component.translatable(material.getUnlocalizedName())
                .append(": ").append(Mats.formatAmountComponent(moltenAmount, showMb))
                .withStyle(net.minecraft.ChatFormatting.YELLOW);
    }

    @Override
    public boolean stillValid(Player player) {
        return HbmInventoryMenuHelper.stillValidMultiblockMachine(player, blockEntity, 128.0D);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return HbmInventoryMenuHelper.moveMachineStack(slots, this::moveItemStackTo, index,
                MACHINE_SLOT_COUNT, PLAYER_INVENTORY_START, PLAYER_SLOT_END, 1, 2);
    }

    private void addDataSlots() {
        com.hbm.ntm.util.HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getMoltenAmount,
                value -> moltenAmount = value);
        com.hbm.ntm.util.HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getMoltenColor,
                value -> moltenColor = value);
        com.hbm.ntm.util.HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getMoltenMaterialId,
                value -> moltenMaterialId = value);
        com.hbm.ntm.util.HbmMenuDataSlots.addInt(this::addDataSlot, blockEntity::getCapacity,
                value -> moltenCapacity = value);
        for (int index = 0; index < amounts.length; index++) {
            final int slot = index;
            com.hbm.ntm.util.HbmMenuDataSlots.addInt(this::addDataSlot, () -> amounts[slot],
                    value -> amounts[slot] = Math.max(0, value));
        }
        waterTank = HbmFluidGuiHelper.watchTank(this::addDataSlot, blockEntity.getWaterTank());
        steamTank = HbmFluidGuiHelper.watchTank(this::addDataSlot, blockEntity.getSteamTank());
    }

    private static StrandCasterBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        BlockEntity blockEntity = MultiblockHelper.resolveCoreBlockEntity(inventory.player.level(), pos);
        if (blockEntity instanceof StrandCasterBlockEntity caster) {
            return caster;
        }
        throw new IllegalStateException("Expected strand caster block entity at " + pos);
    }
}
