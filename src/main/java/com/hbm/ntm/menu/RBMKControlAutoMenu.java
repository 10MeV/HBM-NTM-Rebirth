package com.hbm.ntm.menu;

import com.hbm.ntm.blockentity.RBMKColumnBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.neutron.RBMKControlState;
import com.hbm.ntm.neutron.RBMKMenuScreenPlanner;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmMenuDataSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

public class RBMKControlAutoMenu extends AbstractContainerMenu {
    private final RBMKColumnBlockEntity blockEntity;
    private int levelLower;
    private int levelUpper;
    private int heatLower;
    private int heatUpper;
    private int function;
    private int levelPercent;
    private long power;
    private boolean powered;
    private boolean hasPower;

    public RBMKControlAutoMenu(int containerId, Inventory inventory, FriendlyByteBuf data) {
        this(containerId, inventory, getBlockEntity(inventory, data.readBlockPos()));
    }

    public RBMKControlAutoMenu(int containerId, Inventory inventory, RBMKColumnBlockEntity blockEntity) {
        super(ModMenuTypes.RBMK_CONTROL_AUTO.get(), containerId);
        this.blockEntity = blockEntity;
        levelPercent = (int) (blockEntity.controlState().level() * 100.0D);
        // Screen.init creates the edit boxes before the initial menu data arrives.
        // GUIRBMKControlAuto seeded them from the synchronized column itself.
        var settings = blockEntity.autoSettings();
        levelLower = (int) settings.levelLower();
        levelUpper = (int) settings.levelUpper();
        heatLower = (int) settings.heatLower();
        heatUpper = (int) settings.heatUpper();
        function = settings.function().ordinal();
        HbmInventoryMenuHelper.addPlayerInventoryAndHotbar(this::addSlot, inventory, 8, 104, 162);
        HbmMenuDataSlots.addInt(this::addDataSlot,
                () -> (int) blockEntity.autoSettings().levelLower(), value -> levelLower = value);
        HbmMenuDataSlots.addInt(this::addDataSlot,
                () -> (int) blockEntity.autoSettings().levelUpper(), value -> levelUpper = value);
        HbmMenuDataSlots.addInt(this::addDataSlot,
                () -> (int) blockEntity.autoSettings().heatLower(), value -> heatLower = value);
        HbmMenuDataSlots.addInt(this::addDataSlot,
                () -> (int) blockEntity.autoSettings().heatUpper(), value -> heatUpper = value);
        addDataSlot(new net.minecraft.world.inventory.DataSlot() {
            @Override
            public int get() {
                return blockEntity.hasOperationalLayout() ? blockEntity.autoSettings().function().ordinal() : 0;
            }

            @Override
            public void set(int value) {
                function = value;
            }
        });
        HbmMenuDataSlots.addInt(this::addDataSlot,
                () -> blockEntity.hasOperationalLayout()
                        ? (int) (blockEntity.controlState().level() * 100.0D)
                        : 0,
                value -> levelPercent = value);
        HbmMenuDataSlots.addLong(this::addDataSlot, blockEntity::getPower, () -> power, value -> power = value);
        HbmMenuDataSlots.addBoolean(this::addDataSlot, blockEntity::isPoweredControlRod,
                value -> powered = value);
        HbmMenuDataSlots.addBoolean(this::addDataSlot, blockEntity::controlHasPower, value -> hasPower = value);
    }

    public RBMKColumnBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public int getLevelLower() {
        return levelLower;
    }

    public int getLevelUpper() {
        return levelUpper;
    }

    public int getHeatLower() {
        return heatLower;
    }

    public int getHeatUpper() {
        return heatUpper;
    }

    public int getFunction() {
        return function;
    }

    public int getLevelPercent() {
        return levelPercent;
    }

    public int getLevelHeight() {
        // The column packet carries the full fraction, including movement below one percent.
        return RBMKMenuScreenPlanner.controlLevelHeight(blockEntity.controlState().level());
    }

    public long getPower() {
        return power;
    }

    public long getMaxPower() {
        return RBMKControlState.MAX_POWER;
    }

    public boolean isPoweredControlRod() {
        return powered;
    }

    public boolean hasPower() {
        return hasPower;
    }

    @Override
    public boolean stillValid(Player player) {
        return !blockEntity.isRemoved() && (player.level().isClientSide || blockEntity.hasOperationalLayout());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    private static RBMKColumnBlockEntity getBlockEntity(Inventory inventory, BlockPos pos) {
        BlockEntity blockEntity = inventory.player.level().isClientSide
                ? MultiblockHelper.resolveCoreBlockEntity(inventory.player.level(), pos)
                : MultiblockHelper.resolveOperationalCoreBlockEntity(inventory.player.level(), pos);
        if (blockEntity instanceof RBMKColumnBlockEntity column
                && column.kind().control() && column.kind().automatic()) {
            return column;
        }
        throw new IllegalStateException("Expected RBMK automatic control column block entity at " + pos);
    }
}
