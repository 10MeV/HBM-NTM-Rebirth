package com.hbm.ntm.blockentity;

import com.hbm.ntm.config.AshpitConfig;
import com.hbm.ntm.menu.AshpitMenu;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class AshpitBlockEntity extends BlockEntity implements MenuProvider, HbmLegacyLoadedTile {
    public static final int SLOT_COUNT = 5;

    private static final String TAG_ASH_WOOD = "ashLevelWood";
    private static final String TAG_ASH_COAL = "ashLevelCoal";
    private static final String TAG_ASH_MISC = "ashLevelMisc";
    private static final String TAG_ASH_FLY = "ashLevelFly";
    private static final String TAG_ASH_SOOT = "ashLevelSoot";
    private static final String TAG_PLAYERS_USING = "playersUsing";
    private static final String TAG_IS_FULL = "isFull";

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /** Full inventory capability for menu/internal callers (side == null only). */
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    /** Legacy ISidedInventory contract: every ash slot is output-only. */
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(ExtractionOnlyItemHandler::new);
    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();

    private int ashLevelWood;
    private int ashLevelCoal;
    private int ashLevelMisc;
    private int ashLevelFly;
    private int ashLevelSoot;
    private int playersUsing;
    private float doorAngle;
    private float prevDoorAngle;
    private boolean isFull;

    public AshpitBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASHPIT.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AshpitBlockEntity ashpit) {
        if (level.isClientSide) {
            return;
        }
        boolean oldFull = ashpit.isFull;
        boolean changed = false;
        changed |= ashpit.processAsh(AshType.WOOD);
        changed |= ashpit.processAsh(AshType.COAL);
        changed |= ashpit.processAsh(AshType.MISC);
        changed |= ashpit.processAsh(AshType.FLY);
        changed |= ashpit.processAsh(AshType.SOOT);
        ashpit.isFull = ashpit.hasOutputAsh();
        changed |= oldFull != ashpit.isFull;
        if (changed) {
            ashpit.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        ashpit.networkPackNT(50);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AshpitBlockEntity ashpit) {
        if (!level.isClientSide) {
            return;
        }
        ashpit.prevDoorAngle = ashpit.doorAngle;
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            return;
        }
        float swingSpeed = ashpit.doorAngle / 10.0F + 3.0F;
        ashpit.doorAngle += ashpit.playersUsing > 0 ? swingSpeed : -swingSpeed;
        ashpit.doorAngle = Mth.clamp(ashpit.doorAngle, 0.0F, 135.0F);
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public float getDoorAngle(float partialTick) {
        return prevDoorAngle + (doorAngle - prevDoorAngle) * partialTick;
    }

    public boolean isFull() {
        return isFull;
    }

    public int getPlayersUsing() {
        return playersUsing;
    }

    public void closeMenu(Player player) {
        playersUsing = Math.max(0, playersUsing - 1);
        syncToClient();
    }

    public void addWoodAsh(long amount) {
        ashLevelWood = addAsh(ashLevelWood, amount);
    }

    public void addCoalAsh(long amount) {
        ashLevelCoal = addAsh(ashLevelCoal, amount);
    }

    public void addMiscAsh(long amount) {
        ashLevelMisc = addAsh(ashLevelMisc, amount);
    }

    public void addFlyAsh(long amount) {
        ashLevelFly = addAsh(ashLevelFly, amount);
    }

    public void addSoot(long amount) {
        ashLevelSoot = addAsh(ashLevelSoot, amount);
    }

    private boolean processAsh(AshType type) {
        int threshold = type.threshold();
        if (ashLevel(type) < threshold) {
            return false;
        }
        if (!insertAsh(type)) {
            return false;
        }
        setAshLevel(type, ashLevel(type) - threshold);
        return true;
    }

    private boolean insertAsh(AshType type) {
        ItemStack output = new ItemStack(type.item());
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack existing = items.getStackInSlot(slot);
            if (existing.isEmpty()) {
                items.setStackInSlot(slot, output);
                // Source processAsh also debits wood on every empty-slot insert;
                // updateEntity then debits the requested type (wood is debited twice).
                ashLevelWood -= type.threshold();
                return true;
            }
            if (existing.is(output.getItem()) && existing.getCount() < existing.getMaxStackSize()) {
                existing.grow(1);
                items.setStackInSlot(slot, existing);
                return true;
            }
        }
        return false;
    }

    private boolean hasOutputAsh() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private int ashLevel(AshType type) {
        return switch (type) {
            case WOOD -> ashLevelWood;
            case COAL -> ashLevelCoal;
            case MISC -> ashLevelMisc;
            case FLY -> ashLevelFly;
            case SOOT -> ashLevelSoot;
        };
    }

    private void setAshLevel(AshType type, int value) {
        switch (type) {
            case WOOD -> ashLevelWood = value;
            case COAL -> ashLevelCoal = value;
            case MISC -> ashLevelMisc = value;
            case FLY -> ashLevelFly = value;
            case SOOT -> ashLevelSoot = value;
        }
    }

    private int addAsh(int current, long amount) {
        setChanged();
        // Old int += long narrows after addition; it does not saturate.
        return (int) (current + amount);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.hbm_ntm_rebirth.ashpit");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        playersUsing++;
        syncToClient();
        return new AshpitMenu(containerId, inventory, this);
    }

    private void syncToClient() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            networkPackNT(50);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        tag.putInt(TAG_ASH_WOOD, ashLevelWood);
        tag.putInt(TAG_ASH_COAL, ashLevelCoal);
        tag.putInt(TAG_ASH_MISC, ashLevelMisc);
        tag.putInt(TAG_ASH_FLY, ashLevelFly);
        tag.putInt(TAG_ASH_SOOT, ashLevelSoot);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        ashLevelWood = tag.getInt(TAG_ASH_WOOD);
        ashLevelCoal = tag.getInt(TAG_ASH_COAL);
        ashLevelMisc = tag.getInt(TAG_ASH_MISC);
        ashLevelFly = tag.getInt(TAG_ASH_FLY);
        ashLevelSoot = tag.getInt(TAG_ASH_SOOT);
        playersUsing = 0;
        doorAngle = 0.0F;
        prevDoorAngle = 0.0F;
        isFull = hasOutputAsh();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        writeLegacyLoadedTileClientTag(tag);
        tag.putInt(TAG_PLAYERS_USING, playersUsing);
        tag.putBoolean(TAG_IS_FULL, isFull);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        playersUsing = tag.getInt(TAG_PLAYERS_USING);
        isFull = tag.getBoolean(TAG_IS_FULL);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection,
            net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) handleClientSyncTag(packet.getTag());
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityAshpit#serialize: TileEntityLoadedBase state, then the two renderer inputs.
        // Ash counters/inventory are saved; door interpolation is client-local.
        writeLegacyLoadedTileBinary(data);
        data.writeInt(playersUsing);
        data.writeBoolean(isFull);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        playersUsing = Math.max(0, data.readInt());
        isFull = data.readBoolean();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItemHandler = LazyOptional.of(() -> items);
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(ExtractionOnlyItemHandler::new);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        externalItemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return (side == null ? internalItemHandler : externalItemHandler).cast();
        }
        return super.getCapability(capability, side);
    }

    private final class ExtractionOnlyItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOT_COUNT;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < SLOT_COUNT ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isLoaded() && slot >= 0 && slot < SLOT_COUNT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < SLOT_COUNT ? items.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return LegacyMachineRenderBounds.visibleMultiblockOrGet(this, super::getRenderBoundingBox);
    }

    private enum AshType {
        WOOD("powder_ash_wood"),
        COAL("powder_ash_coal"),
        MISC("powder_ash_misc"),
        FLY("powder_ash_fly"),
        SOOT("powder_ash_soot");

        private final String itemName;

        AshType(String itemName) {
            this.itemName = itemName;
        }

        private int threshold() {
            return switch (this) {
                case WOOD -> AshpitConfig.thresholdWood();
                case COAL -> AshpitConfig.thresholdCoal();
                case MISC -> AshpitConfig.thresholdMisc();
                case FLY -> AshpitConfig.thresholdFly();
                case SOOT -> AshpitConfig.thresholdSoot();
            };
        }

        private net.minecraft.world.item.Item item() {
            return ModItems.legacyItem(itemName).get();
        }
    }
}
