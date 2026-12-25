package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.common.CopiableSettings;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.IBatteryItem;
import com.hbm.ntm.menu.AutocrafterMenu;
import com.hbm.ntm.recipe.RecipeIngredientSync;
import com.hbm.ntm.recipe.StackRecipeCache;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyPatternMatcher;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class AutocrafterBlockEntity extends HbmEnergyBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, CopiableSettings {
    public static final int SLOT_TEMPLATE_START = 0;
    public static final int SLOT_TEMPLATE_END = 8;
    public static final int SLOT_TEMPLATE_OUTPUT = 9;
    public static final int SLOT_INPUT_START = 10;
    public static final int SLOT_INPUT_END = 18;
    public static final int SLOT_OUTPUT = 19;
    public static final int SLOT_BATTERY = 20;
    public static final int SLOT_COUNT = 21;
    public static final long CONSUMPTION = 100L;
    public static final long MAX_POWER = CONSUMPTION * 100L;

    private static final String TAG_ITEMS = "items";
    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_POWER = "power";
    private static final String TAG_RECIPE = "rec";
    private static final String TAG_NAME = "name";
    private static final String TAG_SETTINGS_SLOT = "slot";

    private final LegacyPatternMatcher matcher = new LegacyPatternMatcher(9);
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChangedAndUpdate();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
                return canInsertRecipeSlot(slot, stack);
            }
            return slot == SLOT_BATTERY && isLegacyBattery(stack);
        }
    };
    private LazyOptional<IItemHandler> menuItems = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> automationItems = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);
    private final List<CraftingRecipe> recipes = new ArrayList<>();
    @Nullable
    private Object recipeTable;
    private long matchRevision;
    private final CraftingContainer inputGrid = new TransientCraftingContainer(new EmptyCraftingMenu(), 3, 3);
    @Nullable
    private CraftingRecipe lastInputRecipe;
    private ItemStack lastInputResult = ItemStack.EMPTY;
    private int recipeIndex;
    private int recipeCount;
    @Nullable
    private String customName;

    public AutocrafterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AUTOCRAFTER.get(), pos, state,
                new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutocrafterBlockEntity autocrafter) {
        if (level.isClientSide) {
            return;
        }
        boolean recipesChanged = autocrafter.refreshRecipesIfNeeded();
        long oldPower = autocrafter.energy.getPower();

        HbmEnergyUtil.chargeStorageFromItem(autocrafter.items.getStackInSlot(SLOT_BATTERY), autocrafter.energy,
                autocrafter.energy.getReceiverSpeed());
        autocrafter.subscribeEnergyReceiverToAllSides();

        boolean crafted = !autocrafter.recipes.isEmpty() && autocrafter.energy.getPower() >= CONSUMPTION
                && autocrafter.tryCraft();
        if (crafted || recipesChanged || oldPower != autocrafter.energy.getPower()) {
            autocrafter.setChangedAndUpdate();
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public int getRecipeIndex() {
        return recipeIndex;
    }

    public int getRecipeCount() {
        return recipeCount;
    }

    public int getModeIndex(int slot) {
        return matcher.getModeIndex(items.getStackInSlot(slot), slot);
    }

    public long getConsumption() {
        return CONSUMPTION;
    }

    public void nextMode(int slot) {
        matcher.nextMode(items.getStackInSlot(slot), slot);
        updateTemplateGrid();
        setChangedAndUpdate();
    }

    public void updatePatternSlot(int slot, ItemStack stack) {
        matcher.initPatternSmart(stack, slot);
        updateTemplateGrid();
        setChangedAndUpdate();
    }

    /**
     * Legacy {@code IControlReceiverFilter} settings-tool contract: copy only
     * non-empty template filters 0..8 using their relative slot values, then
     * rebuild matcher modes and the crafting preview after a paste.
     */
    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        ListTag copied = new ListTag();
        for (int slot = SLOT_TEMPLATE_START; slot <= SLOT_TEMPLATE_END; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            CompoundTag slotTag = new CompoundTag();
            slotTag.putByte(TAG_SETTINGS_SLOT, (byte) (slot - SLOT_TEMPLATE_START));
            stack.save(slotTag);
            copied.add(slotTag);
        }
        tag.put(TAG_ITEMS, copied);
        return tag;
    }

    @Override
    public void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) {
        if (tag == null) {
            return;
        }
        ListTag copied = tag.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
        boolean changed = false;
        for (int entry = 0; entry < copied.size(); entry++) {
            CompoundTag slotTag = copied.getCompound(entry);
            int relativeSlot = slotTag.getByte(TAG_SETTINGS_SLOT);
            ItemStack copiedStack = ItemStack.of(slotTag);
            if (relativeSlot < 0 || relativeSlot > SLOT_TEMPLATE_END - SLOT_TEMPLATE_START || copiedStack.isEmpty()) {
                continue;
            }
            int slot = SLOT_TEMPLATE_START + relativeSlot;
            items.setStackInSlot(slot, copiedStack);
            // IControlReceiverFilter invokes nextMode after its raw slot write;
            // it does not serialize a source matcher mode with the copied NBT.
            matcher.nextMode(copiedStack, slot);
            changed = true;
        }
        if (changed) {
            updateTemplateGrid();
            setChangedAndUpdate();
        }
    }

    @Override
    public List<Component> infoForDisplay(Level level, BlockPos pos) {
        return List.of(Component.translatable("copytool.filter"));
    }

    public void nextTemplate() {
        if (level == null || level.isClientSide) {
            return;
        }
        refreshRecipesIfNeeded();
        recipeIndex++;
        if (recipeIndex >= recipes.size()) {
            recipeIndex = 0;
        }
        refreshPreview();
        setChangedAndUpdate();
    }

    public List<ItemStack> getDrops() {
        List<ItemStack> drops = new ArrayList<>();
        for (int slot = SLOT_INPUT_START; slot <= SLOT_BATTERY; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                items.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        for (int slot = SLOT_TEMPLATE_START; slot <= SLOT_TEMPLATE_OUTPUT; slot++) {
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
        return drops;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    protected boolean isEnergyPortKeepalive() {
        // TileEntityMachineAutocrafter subscribes all six adjacent Energy Mk2
        // positions during every legacy server tick.
        return true;
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.autocrafter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new AutocrafterMenu(containerId, inventory, this);
    }

    private void updateTemplateGrid() {
        rebuildRecipes(false);
    }

    private boolean refreshRecipesIfNeeded() {
        if (level == null || level.isClientSide || (recipeTable == level.getRecipeManager().recipes
                && matchRevision == RecipeIngredientSync.matchRevision())) {
            return false;
        }
        rebuildRecipes(true);
        return true;
    }

    private void rebuildRecipes(boolean preserveSelection) {
        if (level == null || level.isClientSide) {
            return;
        }
        int previousIndex = recipeIndex;
        var selectedId = preserveSelection && recipeIndex >= 0 && recipeIndex < recipes.size()
                ? recipes.get(recipeIndex).getId() : null;
        var recipeManager = level.getRecipeManager();
        recipeTable = recipeManager.recipes;
        matchRevision = RecipeIngredientSync.matchRevision();
        recipes.clear();
        lastInputRecipe = null;
        CraftingContainer grid = templateGrid();
        if (!grid.isEmpty()) {
            for (CraftingRecipe recipe : recipeManager.getAllRecipesFor(RecipeType.CRAFTING)) {
                if (recipe.matches(grid, level)) {
                    recipes.add(recipe);
                }
            }
        }
        recipeCount = recipes.size();
        recipeIndex = preserveSelection ? Math.max(0, Math.min(previousIndex, recipeCount - 1)) : 0;
        if (selectedId != null) {
            for (int index = 0; index < recipes.size(); index++) {
                if (selectedId.equals(recipes.get(index).getId())) {
                    recipeIndex = index;
                    break;
                }
            }
        }
        refreshPreview();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (refreshRecipesIfNeeded()) setChangedAndUpdate();
    }

    private void refreshPreview() {
        if (level == null || recipes.isEmpty()) {
            items.setStackInSlot(SLOT_TEMPLATE_OUTPUT, ItemStack.EMPTY);
            recipeCount = recipes.size();
            recipeIndex = 0;
            return;
        }
        recipeIndex = Math.floorMod(recipeIndex, recipes.size());
        ItemStack result = recipes.get(recipeIndex).assemble(templateGrid(), level.registryAccess());
        items.setStackInSlot(SLOT_TEMPLATE_OUTPUT, result.isEmpty() ? ItemStack.EMPTY : result.copy());
        recipeCount = recipes.size();
    }

    private boolean tryCraft() {
        ItemStack output = items.getStackInSlot(SLOT_OUTPUT);
        if (level == null || (!output.isEmpty() && output.getCount() >= output.getMaxStackSize())) {
            return false;
        }
        recipeIndex = Math.floorMod(recipeIndex, recipes.size());
        CraftingRecipe recipe = recipes.get(recipeIndex);
        boolean changed = recipe != lastInputRecipe;
        // Reuse the grid like InventoryCraftingAuto, while isolating the real inventory from recipes.
        for (int i = 0; i < 9; i++) {
            ItemStack stack = items.getStackInSlot(SLOT_INPUT_START + i);
            if (!ItemStack.matches(inputGrid.getItem(i), stack)) {
                inputGrid.setItem(i, stack.copy());
                changed = true;
            }
        }
        if (changed) {
            // Reuse blocked or missing-input results only for ordinary fixed-output recipes.
            // Special recipes still match and assemble against the live grid each tick.
            lastInputRecipe = null;
            lastInputResult = ItemStack.EMPTY;
            if ((recipe.getClass() == net.minecraft.world.item.crafting.ShapedRecipe.class
                    || recipe.getClass() == net.minecraft.world.item.crafting.ShapelessRecipe.class)
                    && StackRecipeCache.isInputOnly(recipe)) {
                lastInputRecipe = recipe;
            }
            if (recipe.matches(inputGrid, level)) {
                lastInputResult = recipe.assemble(inputGrid, level.registryAccess());
            }
        }
        ItemStack result = lastInputResult;
        if (result.isEmpty() || !canMergeOutput(result)) return false;
        if (output.isEmpty()) {
            items.setStackInSlot(SLOT_OUTPUT, result.copy());
        } else {
            output.grow(result.getCount());
            items.setStackInSlot(SLOT_OUTPUT, output);
        }
        lastInputRecipe = null;
        consumeInputs();
        energy.setPower(energy.getPower() - CONSUMPTION);
        return true;
    }

    private boolean canMergeOutput(ItemStack stack) {
        ItemStack output = items.getStackInSlot(SLOT_OUTPUT);
        return output.isEmpty()
                || (ItemStack.isSameItemSameTags(output, stack)
                && output.getCount() + stack.getCount() <= output.getMaxStackSize());
    }

    private void consumeInputs() {
        for (int slot = SLOT_INPUT_START; slot <= SLOT_INPUT_END; slot++) {
            ItemStack ingredient = items.getStackInSlot(slot);
            if (ingredient.isEmpty()) {
                continue;
            }
            ItemStack container = ingredient.getCraftingRemainingItem();
            items.extractItem(slot, 1, false);
            if (items.getStackInSlot(slot).isEmpty() && !container.isEmpty()
                    && (!container.isDamageableItem() || container.getDamageValue() <= container.getMaxDamage())) {
                items.setStackInSlot(slot, container.copy());
            }
        }
    }

    private CraftingContainer templateGrid() {
        CraftingContainer crafting = new TransientCraftingContainer(new EmptyCraftingMenu(), 3, 3);
        for (int slot = 0; slot < 9; slot++) {
            crafting.setItem(slot, items.getStackInSlot(SLOT_TEMPLATE_START + slot).copy());
        }
        return crafting;
    }

    private boolean canInsertRecipeSlot(int slot, ItemStack stack) {
        if (stack.isEmpty() || slot < SLOT_INPUT_START || slot > SLOT_INPUT_END) {
            return false;
        }
        if (stack.getCount() > 1 && stack.hasCraftingRemainingItem()) {
            return false;
        }
        ItemStack filter = items.getStackInSlot(slot - SLOT_INPUT_START);
        if (filter.isEmpty()) {
            return false;
        }
        ItemStack existing = items.getStackInSlot(slot);
        if (!existing.isEmpty() && existing.getCount() + stack.getCount() > 4) {
            return false;
        }
        if (stack.getCount() > 4) {
            return false;
        }
        int target = slot - SLOT_INPUT_START;
        if (matcher.getMode(target) == null || !matcher.isValidForFilter(filter, target, stack)) return false;
        if (existing.isEmpty()) return true;
        if (stack.hasCraftingRemainingItem()) return false;
        for (int i = SLOT_TEMPLATE_START; i <= SLOT_TEMPLATE_END; i++) {
            if (i == target || matcher.getMode(i) == null) continue;
            ItemStack other = items.getStackInSlot(i + SLOT_INPUT_START);
            if (!other.isEmpty() && (!ItemStack.isSameItem(other, stack) || other.getCount() >= existing.getCount())) continue;
            if (matcher.isValidForFilter(items.getStackInSlot(i), i, stack)) return false;
        }
        return true;
    }

    private boolean canExtractSlot(int slot, ItemStack stack) {
        if (slot == SLOT_OUTPUT) {
            return true;
        }
        if (slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
            int filterSlot = slot - SLOT_INPUT_START;
            ItemStack filter = items.getStackInSlot(filterSlot);
            return filter.isEmpty() || matcher.getMode(filterSlot) == null
                    || !matcher.isValidForFilter(filter, filterSlot, stack);
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, TAG_ITEMS, items);
        tag.putLong(TAG_POWER, energy.getPower());
        tag.putInt(TAG_RECIPE, recipeIndex);
        matcher.writeToNbt(tag);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_NAME, customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadInventory(tag);
        if (tag.contains(TAG_POWER)) {
            energy.setPower(tag.getLong(TAG_POWER));
        }
        matcher.readFromNbt(tag);
        recipeIndex = Math.max(0, tag.getInt(TAG_RECIPE));
        customName = tag.contains(TAG_NAME, Tag.TAG_STRING) ? tag.getString(TAG_NAME) : null;
        recipeTable = null;
        recipes.clear();
        lastInputRecipe = null;
        if (level != null && !level.isClientSide) {
            rebuildRecipes(true);
        }
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_ITEMS, Tag.TAG_LIST) || tag.contains(TAG_ITEMS, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_ITEMS, items);
            return;
        }
        if (tag.contains(TAG_INVENTORY, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
            return;
        }
        HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
    }

    @Override
    public CompoundTag getClientSyncTag() {
        // TileEntityMachineAutocrafter#serialize synchronised its loaded-base
        // state, power, pattern matcher and recipe selection.  Inventory stays
        // on the menu slot channel, so never use the persistence loader here.
        CompoundTag tag = super.getClientSyncTag();
        matcher.writeToNbt(tag);
        tag.putInt(TAG_RECIPE, recipeIndex);
        tag.putInt("recipeCount", recipeCount);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readClientRuntimeTag(tag);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            readClientRuntimeTag(tag);
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientRuntimeTag(tag);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        for (int slot = 0; slot < 9; slot++) {
            com.hbm.ntm.util.BufferUtil.writeString(data, matcher.getMode(slot));
        }
        data.writeInt(recipeCount);
        data.writeInt(recipeIndex);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        CompoundTag modes = new CompoundTag();
        for (int slot = 0; slot < 9; slot++) {
            String mode = com.hbm.ntm.util.BufferUtil.readString(data);
            if (mode != null) {
                modes.putString("mode" + slot, mode);
            }
        }
        matcher.readFromNbt(modes);
        recipeCount = Math.max(0, data.readInt());
        recipeIndex = Math.max(0, data.readInt());
    }

    private void readClientRuntimeTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        matcher.readFromNbt(tag);
        recipeCount = Math.max(0, tag.getInt("recipeCount"));
        recipeIndex = Math.max(0, tag.getInt(TAG_RECIPE));
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        menuItems = LazyOptional.of(() -> items);
        automationItems = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        menuItems.invalidate();
        automationItems.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? menuItems.cast() : automationItems.cast();
        }
        return super.getCapability(capability, side);
    }

    private void setChangedAndUpdate() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static boolean isLegacyBattery(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IBatteryItem;
    }

    private final class AccessibleItemHandler implements IItemHandler {
        private final int[] slots = {
                SLOT_INPUT_START, 11, 12, 13, 14, 15, 16, 17, SLOT_INPUT_END, SLOT_OUTPUT
        };

        @Override
        public int getSlots() {
            return slots.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return valid(slot) ? items.getStackInSlot(slots[slot]) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!isLoaded() || !valid(slot)) {
                return stack;
            }
            int target = slots[slot];
            return target >= SLOT_INPUT_START && target <= SLOT_INPUT_END
                    ? items.insertItem(target, stack, simulate)
                    : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!isLoaded() || !valid(slot) || amount <= 0) {
                return ItemStack.EMPTY;
            }
            int target = slots[slot];
            ItemStack stack = items.getStackInSlot(target);
            return canExtractSlot(target, stack) ? items.extractItem(target, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return valid(slot) ? items.getSlotLimit(slots[slot]) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isLoaded() && valid(slot) && items.isItemValid(slots[slot], stack);
        }

        private boolean valid(int slot) {
            return slot >= 0 && slot < slots.length;
        }
    }

    private static final class EmptyCraftingMenu extends AbstractContainerMenu {
        private EmptyCraftingMenu() {
            super(null, -1);
        }

        @Override
        public boolean stillValid(Player player) {
            return false;
        }

        @Override
        public ItemStack quickMoveStack(Player player, int index) {
            return ItemStack.EMPTY;
        }
    }
}
