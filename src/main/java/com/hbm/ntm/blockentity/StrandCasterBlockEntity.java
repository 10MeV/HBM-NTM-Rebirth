package com.hbm.ntm.blockentity;

import api.hbm.block.ICrucibleAcceptor;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.ForgeFluidHandlerAdapter;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.menu.StrandCasterMenu;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyPatternMatcher;
import java.util.ArrayList;
import java.util.List;
import java.util.Collection;
import java.util.TreeMap;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class StrandCasterBlockEntity extends HbmFluidBlockEntity
        implements MenuProvider, ICrucibleAcceptor, HbmStandardFluidTransceiver, LegacyProxyDelegateProvider {
    public static final int SLOT_MOLD = 0;
    public static final int SLOT_OUTPUT_START = 1;
    public static final int SLOT_OUTPUT_END = 6;
    public static final int SLOT_COUNT = 7;

    private static final String TAG_ITEMS = "Items";
    private static final String TAG_TYPE = "type";
    private static final String TAG_AMOUNT = "amount";
    private static final String TAG_LAST_PROGRESS = "t";
    private static final String TAG_CLIENT_MOLD = "clientMold";
    private static final int WATER_CAPACITY = 64_000;
    private static final int STEAM_CAPACITY = 64_000;

    private final HbmFluidTank waterTank;
    private final HbmFluidTank steamTank;
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            inventoryChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot == SLOT_MOLD && FoundryMoldItem.isMold(stack);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    // Menus and internal logic require the mold slot plus all output slots; sided
    // automation is intentionally limited to completed casting output.
    private final LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    private final LazyOptional<IItemHandler> externalItemHandler = LazyOptional.of(() -> new ExternalItemHandler(items));
    private final LazyOptional<IFluidHandler> proxyFluidHandler;
    private final ICapabilityProvider fluidDelegate;
    private final List<HbmFluidTank> receivingTanks;
    private final List<HbmFluidTank> sendingTanks;
    private final TreeMap<Integer, MoltenEntry> molten = new TreeMap<>();
    private int amount;
    private boolean syncNeeded;
    private long moltenRevision;
    private int lastServedMaterial = -1;
    private Direction geometryFacing;
    private List<BlockPos> metalPositions;
    private List<BlockPos> proxyPositions;
    private List<FluidPort> cachedFluidPorts;

    private static final class MoltenEntry {
        final NTMMaterial material;
        int amount;
        long lastProgress;
        MoltenEntry(NTMMaterial material, int amount, long lastProgress) {
            this.material = material; this.amount = amount; this.lastProgress = lastProgress;
        }
    }

    private void inventoryChanged() { setChanged(); syncNeeded = true; }
    private void moltenChanged() { moltenRevision++; inventoryChanged(); }
    public long getMoltenRevision() { return moltenRevision; }
    private NTMMaterial firstMaterial() { return molten.isEmpty() ? null : molten.get(molten.firstKey()).material; }
    public List<MaterialStack> getMoltenMaterials() {
        var result = new ArrayList<MaterialStack>(molten.size());
        for (var entry : molten.values()) result.add(new MaterialStack(entry.material, entry.amount));
        return result;
    }

    public StrandCasterBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.WATER, WATER_CAPACITY),
                new HbmFluidTank(HbmFluids.SPENTSTEAM, STEAM_CAPACITY));
    }

    private StrandCasterBlockEntity(BlockPos pos, BlockState state, HbmFluidTank waterTank,
            HbmFluidTank steamTank) {
        super(ModBlockEntities.STRAND_CASTER.get(), pos, state, List.of(waterTank, steamTank));
        this.waterTank = waterTank;
        this.steamTank = steamTank;
        this.receivingTanks = List.of(waterTank);
        this.sendingTanks = List.of(steamTank);
        this.waterTank.setTankType(HbmFluids.WATER);
        this.steamTank.setTankType(HbmFluids.SPENTSTEAM);
        // TileEntityMachineStrandCaster#updateConnections uses both tanks at
        // every one of its four remote endpoints.  Keep the proxy capability
        // aligned with that shared-port contract as well.
        IFluidHandler fluidHandler = new ForgeFluidHandlerAdapter(List.of(waterTank), List.of(steamTank), 0, true, true,
                this::onFluidContentsChanged);
        proxyFluidHandler = LazyOptional.of(() -> fluidHandler);
        fluidDelegate = new FluidDelegate(proxyFluidHandler);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, StrandCasterBlockEntity caster) {
        if (level.isClientSide) {
            return;
        }
        boolean changed = caster.tickServer(level);
        caster.networkPackNT(150);
        if (changed || caster.syncNeeded) {
            caster.syncNeeded = false;
            caster.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmFluidTank getWaterTank() {
        return waterTank;
    }

    public HbmFluidTank getSteamTank() {
        return steamTank;
    }

    public ItemStack getMold() {
        return items.getStackInSlot(SLOT_MOLD);
    }

    public void setMold(ItemStack mold) {
        items.setStackInSlot(SLOT_MOLD, mold);
    }

    public ItemStack removeMold() {
        ItemStack mold = items.getStackInSlot(SLOT_MOLD);
        if (mold.isEmpty()) {
            return ItemStack.EMPTY;
        }
        items.setStackInSlot(SLOT_MOLD, ItemStack.EMPTY);
        return mold.copy();
    }

    public int getMoltenAmount() {
        return amount;
    }

    public int getMoltenColor() {
        var type = firstMaterial();
        return type == null ? 0xFFFFFF : type.moltenColor;
    }

    public int getMoltenMaterialId() {
        var type = firstMaterial();
        return type == null ? -1 : type.id;
    }

    public String getMoltenMaterialName() {
        var type = firstMaterial();
        return type == null ? "" : type.names[0];
    }

    public int getCapacity() {
        FoundryMoldItem.Mold mold = getInstalledMold();
        return mold == null ? 100_000 : mold.cost() * 20;
    }

    public int getWaterRequired() {
        FoundryMoldItem.Mold mold = getInstalledMold();
        return mold == null ? 50 : 5 * mold.cost();
    }

    public List<ItemStack> drainMoltenAsScrap() {
        var drops = new ArrayList<ItemStack>();
        if (level instanceof ServerLevel server) for (var entry : molten.values())
            drops.addAll(HbmItemPoolRegistry.rollFoundryScrapTable(server, this, new MaterialStack(entry.material, entry.amount)));
        if (!molten.isEmpty()) { molten.clear(); amount = 0; moltenChanged(); }
        return drops;
    }

    public List<ItemStack> getDrops() {
        List<ItemStack> drops = new ArrayList<>(HbmInventoryMenuHelper.clearToDrops(items));
        drops.addAll(drainMoltenAsScrap());
        return drops;
    }

    @Nullable
    public FoundryMoldItem.Mold getInstalledMold() {
        return FoundryMoldItem.getMold(items.getStackInSlot(SLOT_MOLD));
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.machineStrandCaster");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new StrandCasterMenu(containerId, inventory, this);
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        FoundryMoldItem.Mold mold = getInstalledMold();
        return LegacyLookOverlay.forBlock(this, List.of(
                mold == null
                        ? Component.translatable("foundry.noCast").withStyle(net.minecraft.ChatFormatting.RED)
                        : mold.title().copy().withStyle(net.minecraft.ChatFormatting.BLUE)));
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return receivingTanks;
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return sendingTanks;
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return receivingTanks;
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return sendingTanks;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        refreshGeometry();
        return cachedFluidPorts;
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidTransceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        HbmStandardFluidTransceiver.super.useUpFluid(type, pressure, amount);
        if (amount > 0L) {
            onFluidContentsChanged();
        }
    }

    @Override
    public boolean canAcceptPartialPour(Level level, BlockPos pos, Vec3 hit, Direction side, MaterialStack stack) {
        return side == Direction.UP && stack != null && !stack.isEmpty() && !isRemoved()
                && metalPourPositions().contains(pos) && getInstalledMold() != null
                && amount < getInstalledMold().cost() * 18;
    }

    @Override
    public MaterialStack pour(Level level, BlockPos pos, Vec3 hit, Direction side, MaterialStack stack) {
        if (!canAcceptPartialPour(level, pos, hit, side, stack)) return stack;
        int accepted = Math.min(stack.amount, getInstalledMold().cost() * 18 - amount);
        var entry = molten.computeIfAbsent(stack.material.id,
                id -> new MoltenEntry(stack.material, 0, level.getGameTime()));
        entry.amount += accepted; entry.lastProgress = level.getGameTime();
        amount += accepted; moltenChanged();
        return accepted >= stack.amount ? null : new MaterialStack(stack.material, stack.amount - accepted);
    }

    @Override
    public boolean canAcceptPartialFlow(Level level, BlockPos pos, Direction side, MaterialStack stack) {
        return false;
    }

    @Override
    public MaterialStack flow(Level level, BlockPos pos, Direction side, MaterialStack stack) {
        return stack;
    }

    @Nullable
    @Override
    public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        return fluidProxyPositions().contains(proxyPos) ? fluidDelegate : null;
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        externalItemHandler.invalidate();
        proxyFluidHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability,
            @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? internalItemHandler.cast() : externalItemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_ITEMS, items);
        waterTank.writeToNbt(tag, "w");
        steamTank.writeToNbt(tag, "s");
        tag.put("moltenMaterials", writeMolten());
        tag.putInt("lastServedMaterial", lastServedMaterial);
    }

    private ListTag writeMolten() {
        var list = new ListTag();
        for (var entry : molten.values()) {
            var tag = new MaterialStack(entry.material, entry.amount).serializeNBT();
            tag.putLong(TAG_LAST_PROGRESS, entry.lastProgress); list.add(tag);
        }
        return list;
    }

    private void readMolten(CompoundTag tag) {
        molten.clear(); amount = 0;
        if (tag.contains("moltenMaterials", Tag.TAG_LIST)) {
            for (var element : tag.getList("moltenMaterials", Tag.TAG_COMPOUND)) {
                var saved = (CompoundTag) element; var stack = MaterialStack.fromNBT(saved);
                if (stack == null || stack.isEmpty()) continue;
                int accepted = (int) Math.min(stack.amount, (long) Integer.MAX_VALUE - amount);
                if (accepted <= 0) continue;
                var entry = molten.computeIfAbsent(stack.material.id,
                        id -> new MoltenEntry(stack.material, 0, saved.getLong(TAG_LAST_PROGRESS)));
                entry.amount += accepted; entry.lastProgress = Math.max(entry.lastProgress, saved.getLong(TAG_LAST_PROGRESS));
                amount += accepted;
            }
        } else {
            var material = tag.contains(TAG_TYPE) ? Mats.matById.get(tag.getInt(TAG_TYPE)) : null;
            int saved = tag.getInt(TAG_AMOUNT);
            if (material != null && saved > 0) {
                molten.put(material.id, new MoltenEntry(material, saved, tag.getLong(TAG_LAST_PROGRESS))); amount = saved;
            }
        }
        moltenRevision++;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_ITEMS, items);
        if (tag.contains("w") || tag.contains("w_type")) waterTank.readFromNbt(tag, "w");
        if (tag.contains("s") || tag.contains("s_type")) steamTank.readFromNbt(tag, "s");
        readMolten(tag);
        lastServedMaterial = tag.contains("lastServedMaterial") ? tag.getInt("lastServedMaterial") : -1;
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.put("moltenMaterials", writeMolten());
        ItemStack mold = items.getStackInSlot(SLOT_MOLD);
        if (!mold.isEmpty()) tag.put(TAG_CLIENT_MOLD, mold.save(new CompoundTag()));
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag); readMolten(tag);
        items.setStackInSlot(SLOT_MOLD, tag.contains(TAG_CLIENT_MOLD)
                ? ItemStack.of(tag.getCompound(TAG_CLIENT_MOLD)) : ItemStack.EMPTY);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMachineStrandCaster has no FoundryCastingBase prefix here.
        LegacyFluidTankPacket.write(data, waterTank);
        LegacyFluidTankPacket.write(data, steamTank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        LegacyFluidTankPacket.read(data, waterTank);
        LegacyFluidTankPacket.read(data, steamTank);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-7, 0, -7), worldPosition.offset(7, 3, 7));
        }
        return cachedRenderBounds;
    }

    private boolean tickServer(Level level) {
        int oldWater = waterTank.getFill(), oldSteam = steamTank.getFill();
        refreshTrackedTransceiverFluidPorts(waterTank, steamTank, this);
        if (steamTank.getFill() > 0) tryProvideFluidToPorts(steamTank.getTankType(), steamTank.getPressure(), this);
        trimOverflow(level);
        FoundryMoldItem.Mold mold = getInstalledMold();
        if (mold != null && amount >= mold.cost() && waterTank.getFill() >= 5 * mold.cost()
                && steamTank.getSpace() >= 5 * mold.cost() && hasOutputSpace()) {
            int startAfter = lastServedMaterial;
            castAvailable(molten.tailMap(startAfter, false).values(), mold, level.getGameTime());
            castAvailable(molten.headMap(startAfter, true).values(), mold, level.getGameTime());
        }
        return oldWater != waterTank.getFill() || oldSteam != steamTank.getFill();
    }

    private void castAvailable(Collection<MoltenEntry> entries, FoundryMoldItem.Mold mold, long time) {
        var iterator = entries.iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            int fluidLimit = Math.min(waterTank.getFill(), steamTank.getSpace()) / (5 * mold.cost());
            if (fluidLimit <= 0) break;
            int available = Math.min(entry.amount / mold.cost(), fluidLimit);
            // Resolve live tags only for a potentially runnable material; no stale tag cache.
            if (available <= 0 || available < 9 && time < entry.lastProgress + 200L) continue;
            ItemStack output = mold.getOutput(entry.material);
            if (output.isEmpty()) continue;
            int count = maxProcessable(mold, entry, output);
            if (count <= 0 || count < 9 && time < entry.lastProgress + 200L) continue;
            cast(mold, entry, output, count); entry.lastProgress = time;
            lastServedMaterial = entry.material.id;
            if (entry.amount == 0) iterator.remove();
        }
    }

    private boolean hasOutputSpace() {
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < Math.min(stack.getMaxStackSize(), items.getSlotLimit(slot))) return true;
        }
        return false;
    }

    private void trimOverflow(Level level) {
        int excess = amount - getCapacity();
        if (excess <= 0) return;
        var iterator = molten.descendingMap().values().iterator();
        while (iterator.hasNext() && excess > 0) {
            var entry = iterator.next(); int removed = Math.min(entry.amount, excess);
            if (level instanceof ServerLevel server) for (var drop : HbmItemPoolRegistry.rollFoundryScrapTable(server,
                    this, new MaterialStack(entry.material, removed))) {
                level.addFreshEntity(new ItemEntity(level, worldPosition.getX() + .5, worldPosition.getY() + 2,
                        worldPosition.getZ() + .5, drop));
            }
            entry.amount -= removed; amount -= removed; excess -= removed;
            if (entry.amount == 0) iterator.remove();
        }
        moltenChanged();
    }

    private int maxProcessable(FoundryMoldItem.Mold mold, MoltenEntry entry, ItemStack output) {
        int freeSlots = 0, stackLimit = Math.min(output.getMaxStackSize(), items.getSlotLimit(SLOT_OUTPUT_START));
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END; slot++) {
            ItemStack current = items.getStackInSlot(slot);
            if (current.isEmpty()) freeSlots += stackLimit;
            else if (LegacyPatternMatcher.matchesLegacyExact(current, output)) freeSlots += Math.max(0, stackLimit - current.getCount());
        }
        int count = Math.min(entry.amount / mold.cost(), freeSlots / output.getCount());
        return Math.min(count, Math.min(waterTank.getFill(), steamTank.getSpace()) / (5 * mold.cost()));
    }

    private void cast(FoundryMoldItem.Mold mold, MoltenEntry entry, ItemStack output, int count) {
        int consumed = count * mold.cost(); entry.amount -= consumed; amount -= consumed;
        int remaining = output.getCount() * count, maxStackSize = Math.min(output.getMaxStackSize(), items.getSlotLimit(SLOT_OUTPUT_START));
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END && remaining > 0; slot++) {
            ItemStack current = items.getStackInSlot(slot);
            if (current.isEmpty()) {
                int moved = Math.min(remaining, maxStackSize);
                items.setStackInSlot(slot, output.copyWithCount(moved)); remaining -= moved;
            } else if (LegacyPatternMatcher.matchesLegacyExact(current, output)) {
                int moved = Math.min(remaining, Math.max(0, maxStackSize - current.getCount()));
                if (moved > 0) { current.grow(moved); remaining -= moved; items.setStackInSlot(slot, current); }
            }
        }
        int water = 5 * mold.cost() * count;
        waterTank.setFill(waterTank.getFill() - water); steamTank.setFill(steamTank.getFill() + water);
        moltenChanged();
    }

    private void refreshGeometry() {
        Direction current = facing(getBlockState());
        if (geometryFacing == current) return;
        geometryFacing = current;
        proxyPositions = createFluidProxyPositions(); metalPositions = createMetalPourPositions();
        cachedFluidPorts = fluidPorts(getBlockState());
    }
    private List<BlockPos> fluidProxyPositions() { refreshGeometry(); return proxyPositions; }
    private List<BlockPos> metalPourPositions() { refreshGeometry(); return metalPositions; }

    private List<BlockPos> createFluidProxyPositions() {
        Direction facing = facing(getBlockState());
        Direction rot = facing.getClockWise();
        // MachineStrandCaster#fillSpace creates these four makeExtra dummies.
        // They sit one block inward from the Fluid Mk2 connection endpoints in
        // TileEntityMachineStrandCaster#getFluidConPos. Capability forwarding
        // belongs to the formed dummies; getFluidPorts() below deliberately
        // keeps the distinct external endpoint coordinates.
        return List.of(
                worldPosition.offset(relative(facing, rot, -1, 1, 0)),
                worldPosition.offset(relative(facing, rot, -1, 0, 0)),
                worldPosition.offset(relative(facing, rot, -5, 0, 0)),
                worldPosition.offset(relative(facing, rot, -5, 1, 0)));
    }

    private List<BlockPos> createMetalPourPositions() {
        Direction facing = facing(getBlockState());
        Direction rot = facing.getClockWise();
        return List.of(
                worldPosition.offset(relative(facing, rot, -1, 1, 2)),
                worldPosition.offset(relative(facing, rot, -1, 0, 2)),
                worldPosition.offset(relative(facing, rot, 0, 1, 2)),
                worldPosition.offset(relative(facing, rot, 0, 0, 2)));
    }

    private static List<FluidPort> fluidPorts(BlockState state) {
        Direction facing = facing(state);
        Direction rot = facing.getClockWise();
        return List.of(
                fluidPort(relative(facing, rot, -1, 2, 0), rot),
                fluidPort(relative(facing, rot, -1, -1, 0), rot.getOpposite()),
                fluidPort(relative(facing, rot, -5, 2, 0), rot),
                fluidPort(relative(facing, rot, -5, -1, 0), rot.getOpposite()));
    }

    private static Direction facing(BlockState state) {
        return state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.NORTH;
    }

    private static BlockPos relative(Direction facing, Direction rot, int forward, int side, int y) {
        return new BlockPos(
                facing.getStepX() * forward + rot.getStepX() * side,
                y,
                facing.getStepZ() * forward + rot.getStepZ() * side);
    }

    private static FluidPort fluidPort(BlockPos offset, Direction side) {
        return FluidPort.of(offset.getX(), offset.getY(), offset.getZ(), side);
    }

    private record FluidDelegate(LazyOptional<IFluidHandler> handler) implements ICapabilityProvider {
        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability,
            @Nullable Direction side) {
            return capability == ForgeCapabilities.FLUID_HANDLER
                    ? handler.cast()
                    : LazyOptional.empty();
        }
    }

    private final class ExternalItemHandler implements IItemHandler {
        private final IItemHandlerModifiable items;

        private ExternalItemHandler(IItemHandlerModifiable items) {
            this.items = items;
        }

        @Override
        public int getSlots() {
            return SLOT_OUTPUT_END - SLOT_OUTPUT_START + 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < getSlots()
                    ? items.getStackInSlot(SLOT_OUTPUT_START + slot)
                    : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isLoaded() && slot >= 0 && slot < getSlots()
                    ? items.extractItem(SLOT_OUTPUT_START + slot, amount, simulate)
                    : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < getSlots() ? items.getSlotLimit(SLOT_OUTPUT_START + slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    }
}
