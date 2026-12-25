package com.hbm.ntm.blockentity;

import com.hbm.ntm.item.RBMKFuelRodItem;
import com.hbm.ntm.menu.WasteDrumMenu;
import com.hbm.ntm.neutron.NeutronHandler;
import com.hbm.ntm.neutron.RBMKFuelRodRuntime;
import com.hbm.ntm.neutron.RBMKFuelRodSpec;
import com.hbm.ntm.neutron.RBMKFuelRodState;
import com.hbm.ntm.neutron.RBMKRuntimeSettings;
import com.hbm.ntm.recipe.FuelPoolRecipes;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class WasteDrumBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_COUNT = 12;
    private static final Direction[] SIDES = Direction.values();
    private String customName;

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof RBMKFuelRodItem || FuelPoolRecipes.isInput(level, stack);
        }
    };
    private LazyOptional<IItemHandler> itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new AccessibleItemHandler());

    public WasteDrumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WASTE_DRUM.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WasteDrumBlockEntity drum) {
        if (level.isClientSide || drum.isRemoved()) {
            return;
        }
        int chance = 0;
        boolean rodChanged = false;
        RBMKRuntimeSettings settings = null;
        RBMKFuelRodState heat = null;
        RBMKFuelRodItem lastRod = null;
        RBMKFuelRodSpec spec = null;
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = drum.items.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (chance == 0) {
                int water = adjacentWater(level, pos);
                if (water == 0) {
                    return;
                }
                chance = 60 * 60 * 20 / water;
            }
            if (stack.getItem() instanceof RBMKFuelRodItem rod) {
                // Legacy RBMK cooling is a separate branch even when already
                // cold; it must never roll or apply ordinary waste recipes.
                var tag = stack.getTag();
                if (tag == null || tag.isEmpty()) {
                    rod.setLegacyDefaultState(stack);
                    rodChanged = true;
                    continue;
                }
                if (heat == null) {
                    heat = new RBMKFuelRodState();
                }
                heat.loadHeat(tag);
                if (heat.coreHeat() == RBMKFuelRodState.DEFAULT_HEAT
                        && heat.hullHeat() == RBMKFuelRodState.DEFAULT_HEAT) {
                    continue;
                }
                if (settings == null) {
                    settings = NeutronHandler.rbmkRuntimeSettings(level);
                }
                // Legacy rods rebuild their spec from mutable item fields. Never retain it across ticks.
                if (rod != lastRod) {
                    spec = rod.getSpec();
                    lastRod = rod;
                }
                rodChanged |= coolRbmkRod(settings, spec, heat, tag);
                continue;
            }
            if (level.random.nextInt(chance) != 0) {
                continue;
            }
            ItemStack output = FuelPoolRecipes.cool(level, stack);
            if (!output.isEmpty()) {
                drum.items.setStackInSlot(i, output);
            }
        }
        // Replacements notify through the handler. Only in-place changes need
        // marking here. Open menus synchronize the stacks, the model is static.
        if (rodChanged) {
            drum.setChanged();
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public boolean stillValid(Player player) {
        return level != null && player.level() == level
                && HbmInventoryMenuHelper.stillValidBlockEntity(player, this, 64.0D)
                && HbmRegistryUtil.isBlockLoaded(level, worldPosition)
                && level.getBlockEntity(worldPosition) == this;
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isEmpty()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.wasteDrum");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new WasteDrumMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, "items", items);
        if (customName != null && !customName.isEmpty()) {
            tag.putString("name", customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, "items", items);
        customName = tag.getString("name");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return new CompoundTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        // TileEntityWasteDrum had no legacy description packet; its inventory
        // is synchronized by the container. An empty initial update tag must
        // not be interpreted as an empty persistent inventory on the client.
        if (tag != null && !tag.isEmpty()) {
            load(tag);
        }
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new AccessibleItemHandler());
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private static int adjacentWater(Level level, BlockPos pos) {
        var chunks = level.getChunkSource();
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        var local = chunks.getChunkNow(chunkX, chunkZ);
        var neighbor = pos.mutable();
        int water = 0;
        for (Direction direction : SIDES) {
            neighbor.setWithOffset(pos, direction);
            int x = neighbor.getX() >> 4;
            int z = neighbor.getZ() >> 4;
            // Reuse this tick's loaded chunk. Only a border face can need another one.
            var chunk = x == chunkX && z == chunkZ ? local : chunks.getChunkNow(x, z);
            // Both still and flowing vanilla water are Blocks.WATER in 1.20.
            // A waterlogged solid is neither of the legacy cooling blocks.
            if (chunk != null && chunk.getBlockState(neighbor).is(Blocks.WATER)) {
                water++;
            }
        }
        return water;
    }

    private static boolean coolRbmkRod(RBMKRuntimeSettings settings, RBMKFuelRodSpec spec,
                                       RBMKFuelRodState state, CompoundTag tag) {
        double beforeCore = state.coreHeat();
        double beforeHull = state.hullHeat();
        RBMKFuelRodRuntime.updateHeat(settings, spec, state, 0.025D);
        RBMKFuelRodRuntime.provideHeat(settings, spec, state, RBMKFuelRodState.DEFAULT_HEAT, 0.025D);
        // Unlike burn(), the pool never writes yield or xenon.
        if (state.coreHeat() != beforeCore) {
            tag.putDouble(RBMKFuelRodState.TAG_CORE_HEAT, state.coreHeat());
        }
        if (state.hullHeat() != beforeHull) {
            tag.putDouble(RBMKFuelRodState.TAG_HULL_HEAT, state.hullHeat());
        }
        return state.coreHeat() != beforeCore || state.hullHeat() != beforeHull;
    }

    private final class AccessibleItemHandler implements IItemHandler {
        @Override public int getSlots() { return SLOT_COUNT; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return !isRemoved() ? items.insertItem(slot, stack, simulate) : stack;
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return !isRemoved() && FuelPoolRecipes.canExtract(level, items.getStackInSlot(slot))
                    ? items.extractItem(slot, amount, simulate)
                    : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return !isRemoved() && items.isItemValid(slot, stack); }
    }
}
