package com.hbm.ntm.blockentity;

import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.block.WatzEndBlock;
import com.hbm.ntm.entity.projectile.ShrapnelEntity;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingStep;
import com.hbm.ntm.item.WatzPelletItem;
import com.hbm.ntm.menu.WatzReactorMenu;
import com.hbm.ntm.network.HbmLegacyControlReceiver;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.recipe.WatzFuelRuntime;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModSounds;
import com.hbm.ntm.util.AchievementHandler;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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

public class WatzReactorBlockEntity extends HbmFluidNetworkBlockEntity
        implements MenuProvider, HbmStandardFluidTransceiver, HbmLegacyControlReceiver, RORValueProvider {
    public static final int PELLET_SLOT_COUNT = 24;
    public static final int SLOT_COUNT = PELLET_SLOT_COUNT;
    public static final int TANK_CAPACITY = 64_000;
    public static final double USE_DISTANCE_SQR = 128.0D;

    private static final String TAG_ITEMS = "items";
    private static final String TAG_LOCKS = "locks";
    // A menu data word carries four filters (0 = closed, 1..12 = active pellet type).
    private static final int LOCKS_PER_WORD = Short.SIZE / 4;
    private static final List<FluidPort> TOP_PORTS = List.of(
            FluidPort.of(0, 3, 0, Direction.UP),
            FluidPort.of(2, 3, 0, Direction.UP),
            FluidPort.of(-2, 3, 0, Direction.UP),
            FluidPort.of(0, 3, 2, Direction.UP),
            FluidPort.of(0, 3, -2, Direction.UP));
    private static final List<FluidPort> BOTTOM_PORTS = List.of(
            FluidPort.of(0, -1, 0, Direction.DOWN),
            FluidPort.of(2, -1, 0, Direction.DOWN),
            FluidPort.of(-2, -1, 0, Direction.DOWN),
            FluidPort.of(0, -1, 2, Direction.DOWN),
            FluidPort.of(0, -1, -2, Direction.DOWN));
    private static final List<FluidPort> ALL_PORTS =
            java.util.stream.Stream.concat(TOP_PORTS.stream(), BOTTOM_PORTS.stream()).toList();
    private static final String[] ROR = {
            RORInfo.PREFIX_VALUE + "heat",
            RORInfo.PREFIX_VALUE + "flux",
            RORInfo.PREFIX_VALUE + "mud",
            RORInfo.PREFIX_VALUE + "coolant_hot",
            RORInfo.PREFIX_VALUE + "coolant_cold"
    };

    private final HbmFluidTank coolantTank;
    private final HbmFluidTank hotCoolantTank;
    private final HbmFluidTank mudTank;
    private final HbmFluidTank coolantDisplayTank;
    private final HbmFluidTank hotCoolantDisplayTank;
    private final HbmFluidTank mudDisplayTank;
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
            return slot >= 0 && slot < PELLET_SLOT_COUNT && isValidPelletForSlot(slot, stack);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new AccessibleItemHandler());

    private final ItemStack[] locks = new ItemStack[SLOT_COUNT];
    private int heat;
    private int displayHeat;
    private double fluxLastBase;
    private double fluxLastReaction;
    private double fluxDisplay;
    private boolean on;
    private boolean locked;

    public WatzReactorBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.COOLANT, TANK_CAPACITY),
                new HbmFluidTank(HbmFluids.COOLANT_HOT, TANK_CAPACITY),
                new HbmFluidTank(HbmFluids.WATZ, TANK_CAPACITY));
    }

    private WatzReactorBlockEntity(BlockPos pos, BlockState state, HbmFluidTank coolantTank,
            HbmFluidTank hotCoolantTank, HbmFluidTank mudTank) {
        super(ModBlockEntities.WATZ_REACTOR.get(), pos, state, List.of(coolantTank, hotCoolantTank, mudTank));
        Arrays.fill(locks, ItemStack.EMPTY);
        this.coolantTank = coolantTank;
        this.hotCoolantTank = hotCoolantTank;
        this.mudTank = mudTank;
        this.coolantDisplayTank = new HbmFluidTank(HbmFluids.COOLANT, TANK_CAPACITY);
        this.hotCoolantDisplayTank = new HbmFluidTank(HbmFluids.COOLANT_HOT, TANK_CAPACITY);
        this.mudDisplayTank = new HbmFluidTank(HbmFluids.WATZ, TANK_CAPACITY);
        copyTank(coolantTank, coolantDisplayTank);
        copyTank(hotCoolantTank, hotCoolantDisplayTank);
        copyTank(mudTank, mudDisplayTank);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WatzReactorBlockEntity reactor) {
        if (level.isClientSide || !reactor.isLoaded() || reactor.hasWatzAbove(level)) {
            return;
        }
        reactor.tickTopSegment(level);
    }

    @Override
    public boolean hasPermission(ServerPlayer player) {
        return !isRemoved() && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D) <= USE_DISTANCE_SQR;
    }

    @Override
    public void receiveControl(ServerPlayer player, CompoundTag data) {
        if (data.contains("lock")) {
            toggleLocks();
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmFluidTank getCoolantTank() {
        return coolantTank;
    }

    public HbmFluidTank getHotCoolantTank() {
        return hotCoolantTank;
    }

    public HbmFluidTank getMudTank() {
        return mudTank;
    }

    public HbmFluidTank getCoolantDisplayTank() {
        return coolantDisplayTank;
    }

    public HbmFluidTank getHotCoolantDisplayTank() {
        return hotCoolantDisplayTank;
    }

    public HbmFluidTank getMudDisplayTank() {
        return mudDisplayTank;
    }

    public int getHeat() {
        return heat;
    }

    public int getDisplayHeat() {
        return displayHeat;
    }

    public int getFluxDisplayScaled() {
        return (int) Math.round(fluxDisplay * 1000.0D);
    }

    public double getFluxDisplay() {
        return fluxDisplay;
    }

    public boolean isOn() {
        return on;
    }

    public boolean isLocked() {
        return locked;
    }

    /** Menu slots validate inserts on both sides, including after the original pellet has moved. */
    public ContainerData createLockData() {
        return new ContainerData() {
            @Override
            public int getCount() {
                return 1 + SLOT_COUNT / LOCKS_PER_WORD;
            }

            @Override
            public int get(int index) {
                if (index == 0) return locked ? 1 : 0;
                if (!locked) return 0;
                int start = (index - 1) * LOCKS_PER_WORD;
                int word = 0;
                for (int i = 0; i < LOCKS_PER_WORD; i++) {
                    ItemStack filter = locks[start + i];
                    if (WatzFuelRuntime.isPellet(filter)) {
                        word |= (WatzFuelRuntime.type(filter).ordinal() + 1) << (i * 4);
                    }
                }
                return word;
            }

            @Override
            public void set(int index, int value) {
                if (level != null && !level.isClientSide) return;
                if (index == 0) {
                    locked = value != 0;
                    return;
                }
                int start = (index - 1) * LOCKS_PER_WORD;
                for (int i = 0; i < LOCKS_PER_WORD; i++) {
                    int code = (value >>> (i * 4)) & 0xF;
                    locks[start + i] = code > 0 && code <= ModItems.WATZ_PELLET_ITEMS.size()
                            ? new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(code - 1).get()) : ItemStack.EMPTY;
                }
            }
        };
    }

    /** Source: {@code TileEntityWatz#getFunctionInfo}. */
    @Override
    public String[] getFunctionInfo() {
        return ROR.clone();
    }

    /** Source: {@code TileEntityWatz#provideRORValue}. */
    @Override
    public String provideRORValue(String name) {
        if ((RORInfo.PREFIX_VALUE + "heat").equals(name)) return Integer.toString(heat);
        if ((RORInfo.PREFIX_VALUE + "flux").equals(name)) {
            return Integer.toString((int) (fluxLastBase + fluxLastReaction));
        }
        if ((RORInfo.PREFIX_VALUE + "mud").equals(name)) return Integer.toString(mudTank.getFill());
        if ((RORInfo.PREFIX_VALUE + "coolant_hot").equals(name)) return Integer.toString(hotCoolantTank.getFill());
        if ((RORInfo.PREFIX_VALUE + "coolant_cold").equals(name)) return Integer.toString(coolantTank.getFill());
        return null;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.watz");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new WatzReactorMenu(containerId, inventory, this);
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(coolantTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(hotCoolantTank, mudTank);
    }

    @Override
    public boolean supportsFluidSettingsCopy() {
        return false;
    }

    @Override
    public int[] getFluidIdsToCopy() {
        List<HbmFluidTank> tanks = getAllTanks();
        int[] ids = new int[tanks.size()];
        int count = 0;
        for (HbmFluidTank tank : tanks) {
            FluidType type = tank.getTankType();
            if (type != null && !type.hasNoId()) {
                ids[count++] = type.getId();
            }
        }
        if (count == ids.length) {
            return ids;
        }
        int[] compact = new int[count];
        System.arraycopy(ids, 0, compact, 0, count);
        return compact;
    }

    @Nullable
    @Override
    public HbmFluidTank getTankToPasteFluidSettings() {
        return null;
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
    protected Iterable<FluidPort> getFluidPorts() {
        return ALL_PORTS;
    }

    @Override
    protected boolean shouldUseRemotePortFluidNode(FluidType type) {
        return true;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNodeStateNow() {
        // WATZ only has remote endpoints. A local node keepalive would tear down healthy
        // pipe subscriptions every 40 ticks. Load, removal and unload still run their hooks.
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityWatz invoked subscribeToTop from its unlocked top-segment
        // updateEntity path on every legacy server tick.
        return true;
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == coolantTank.getTankType() && level != null && !hasWatzAbove(level);
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return ((type == hotCoolantTank.getTankType() && hotCoolantTank.getFill() > 0)
                || (type == mudTank.getTankType() && mudTank.getFill() > 0))
                && level != null && !(level.getBlockEntity(worldPosition.below(3)) instanceof WatzReactorBlockEntity);
    }

    @Override
    protected List<FluidPort> getNetworkFluidPorts(FluidType type) {
        if (type == coolantTank.getTankType()) {
            return TOP_PORTS;
        }
        if (type == hotCoolantTank.getTankType() || type == mudTank.getTankType()) {
            return BOTTOM_PORTS;
        }
        return List.of();
    }

    @Override
    protected List<FluidPort> snapshotNetworkFluidPorts(FluidType type) {
        // Both lists and their offsets are immutable, even when a column splits or joins.
        return getNetworkFluidPorts(type);
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return side == Direction.DOWN ? List.of() : List.of(coolantTank);
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return side == null || side == Direction.DOWN ? List.of(hotCoolantTank, mudTank) : List.of();
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        coolantTank.writeToNbt(tag, "t0");
        hotCoolantTank.writeToNbt(tag, "t1");
        mudTank.writeToNbt(tag, "t2");
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_ITEMS, items);
        saveLocks(tag);
        tag.putInt("heat", heat);
        tag.putDouble("lastFluxB", fluxLastBase);
        tag.putDouble("lastFluxR", fluxLastReaction);
        tag.putBoolean("isLocked", locked);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (hasTankTag(tag, "t0")) {
            coolantTank.readFromNbt(tag, "t0");
        }
        if (hasTankTag(tag, "t1")) {
            hotCoolantTank.readFromNbt(tag, "t1");
        }
        if (hasTankTag(tag, "t2")) {
            mudTank.readFromNbt(tag, "t2");
        }
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_ITEMS, items);
        loadLocks(tag);
        heat = tag.getInt("heat");
        displayHeat = heat;
        fluxLastBase = readSavedFlux(tag, "lastFluxB");
        fluxLastReaction = readSavedFlux(tag, "lastFluxR");
        fluxDisplay = fluxLastBase + fluxLastReaction;
        copyTank(coolantTank, coolantDisplayTank);
        copyTank(hotCoolantTank, hotCoolantDisplayTank);
        copyTank(mudTank, mudDisplayTank);
        on = false;
        locked = tag.getBoolean("isLocked");
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-3, 0, -3), worldPosition.offset(4, 3, 4));
        }
        return cachedRenderBounds;
    }

    private CompoundTag localSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putInt("heat", displayHeat);
        tag.putBoolean("isOn", on);
        tag.putBoolean("isLocked", locked);
        tag.putDouble("fluxDisplay", fluxDisplay);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        // Ongoing display changes already use the compact binary packet. Local tank updates
        // must neither repeat those three tanks nor overwrite a more recent column snapshot.
        return ClientboundBlockEntityDataPacket.create(this,
                entity -> ((WatzReactorBlockEntity) entity).localSyncTag());
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = localSyncTag();
        coolantDisplayTank.writeToNbt(tag, "shared0");
        hotCoolantDisplayTank.writeToNbt(tag, "shared1");
        mudDisplayTank.writeToNbt(tag, "shared2");
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        heat = tag.getInt("heat");
        displayHeat = heat;
        on = tag.getBoolean("isOn");
        locked = tag.getBoolean("isLocked");
        fluxDisplay = tag.getDouble("fluxDisplay");
        if (hasTankTag(tag, "shared0")) {
            coolantDisplayTank.readFromNbt(tag, "shared0");
            hotCoolantDisplayTank.readFromNbt(tag, "shared1");
            mudDisplayTank.readFromNbt(tag, "shared2");
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        data.writeInt(displayHeat);
        data.writeBoolean(on);
        data.writeBoolean(locked);
        data.writeDouble(getFluxDisplay());
        writeTank(data, coolantDisplayTank);
        writeTank(data, hotCoolantDisplayTank);
        writeTank(data, mudDisplayTank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        heat = data.readInt();
        displayHeat = heat;
        on = data.readBoolean();
        locked = data.readBoolean();
        fluxDisplay = data.readDouble();
        readTank(data, coolantDisplayTank);
        readTank(data, hotCoolantDisplayTank);
        readTank(data, mudDisplayTank);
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

    private void tickTopSegment(Level level) {
        List<WatzReactorBlockEntity> segments = collectSegments(level);
        boolean turnedOn = level.getBlockState(worldPosition.above(3)).is(ModBlocks.WATZ_PUMP.get())
                && level.getSignal(worldPosition.above(5), Direction.DOWN) > 0;
        SharedTanks shared = assembleSharedTanks(segments);

        for (int i = segments.size() - 1; i >= 0; i--) {
            segments.get(i).updateCoolant(shared);
        }
        for (int i = 0; i < segments.size(); i++) {
            WatzReactorBlockEntity above = i == 0 ? null : segments.get(i - 1);
            segments.get(i).updateReaction(above, shared, turnedOn);
        }
        for (WatzReactorBlockEntity segment : segments) {
            // TileEntityWatz compiles its display packet before passive cooling and redistribution.
            double previousFlux = segment.fluxDisplay;
            segment.on = turnedOn;
            segment.displayHeat = segment.heat;
            segment.fluxDisplay = segment.fluxLastBase + segment.fluxLastReaction;
            segment.copySharedTanksForDisplay(shared);
            segment.networkPackNT(25);
            segment.heat = (int) (segment.heat * 0.99D);
            // A freshly loaded, unpowered segment can still have persisted flux to clear.
            if (turnedOn || previousFlux != segment.fluxDisplay || segment.displayHeat != 0) {
                segment.setChanged();
            }
        }
        distributeSharedTanks(segments, shared);
        WatzReactorBlockEntity bottom = segments.get(segments.size() - 1);
        bottom.sendOutBottom();
        // Advertise what remains after direct transfers. Former endpoints need a final
        // detach pass, while steady interior segments have no ports to poll.
        for (WatzReactorBlockEntity segment : segments) {
            if (segment == this || (segment == bottom && segment.hasOutputFluid())
                    || segment.hasNetworkFluidSubscriptions()) {
                HbmFluidNetworkBlockEntity.serverTick(level, segment.worldPosition, segment.getBlockState(), segment);
            }
        }
        if (shared.mud.getFill() > 0 || shared.mudOverflow > 0) {
            explodeOnMudOverflow(level);
        }
    }

    private void explodeOnMudOverflow(Level level) {
        on = false;
        clearUpperStructure(level);
        disassembleToMud(level);
        ChunkRadiationManager.proxy.incrementRad(level, worldPosition.above(), 1_000.0F);
        level.playSound(null, worldPosition.getX() + 0.5D, worldPosition.getY() + 2.0D,
                worldPosition.getZ() + 0.5D, ModSounds.BLOCK_RBMK_EXPLOSION.get(), SoundSource.BLOCKS, 50.0F, 1.0F);
        ParticleUtil.spawnRbmkMush(level, worldPosition.getX() + 0.5D, worldPosition.getY() + 2.0D,
                worldPosition.getZ() + 0.5D, 5.0F);
        awardWatzBoom(level);
    }

    private void awardWatzBoom(Level level) {
        AABB area = new AABB(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D, worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D).inflate(50.0D);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area)) {
            AchievementHandler.award(player, AchievementHandler.WATZ_BOOM);
        }
    }

    private void clearUpperStructure(Level level) {
        for (int x = -3; x <= 3; x++) {
            for (int y = 3; y < 6; y++) {
                for (int z = -3; z <= 3; z++) {
                    level.setBlock(worldPosition.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
    }

    private void disassembleToMud(Level level) {
        spawnWatzShrapnel(level);
        level.setBlock(worldPosition, ModBlocks.MUD_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);

        setMud(worldPosition.above());
        setMud(worldPosition.above(2));

        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 1, 0);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 2, 0);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 0, 1);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 0, 2);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, -1, 0);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, -2, 0);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 0, -1);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 0, -2);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 1, 1);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, 1, -1);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, -1, 1);
        setBrokenColumn(0, ModBlocks.WATZ_ELEMENT.get(), false, -1, -1);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, 2, 1);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, 2, -1);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, 1, 2);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, -1, 2);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, -2, 1);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, -2, -1);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, 1, -2);
        setBrokenColumn(0, ModBlocks.WATZ_COOLER.get(), false, -1, -2);

        for (int j = -1; j < 2; j++) {
            setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, 3, j);
            setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, j, 3);
            setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, -3, j);
            setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, j, -3);
        }
        setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, 2, 2);
        setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, 2, -2);
        setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, -2, 2);
        setBrokenColumn(1, ModBlocks.WATZ_END.get(), true, -2, -2);
    }

    private void spawnWatzShrapnel(Level level) {
        int count = 20;
        for (int i = 0; i < count * 5; i++) {
            ShrapnelEntity shrapnel = new ShrapnelEntity(level);
            shrapnel.setPos(worldPosition.getX() + 0.5D, worldPosition.getY() + 3.0D, worldPosition.getZ() + 0.5D);
            double motionY = ((level.random.nextFloat() * 0.5D) + 0.5D)
                    * (1.0D + count / (15 + level.random.nextInt(21)))
                    + (level.random.nextFloat() / 50.0D * count);
            double motionX = level.random.nextGaussian() * (1.0D + count / 100);
            double motionZ = level.random.nextGaussian() * (1.0D + count / 100);
            shrapnel.setDeltaMovement(motionX, motionY, motionZ);
            shrapnel.setWatz(true);
            level.addFreshEntity(shrapnel);
        }
    }

    private void setBrokenColumn(int minHeight, Block block, boolean riveted, int x, int z) {
        int height = minHeight + level.random.nextInt(3 - minHeight);
        for (int y = 0; y < 3; y++) {
            BlockPos target = worldPosition.offset(x, y, z);
            if (y <= height) {
                BlockState state = block.defaultBlockState();
                if (riveted && state.hasProperty(WatzEndBlock.RIVETED)) {
                    state = state.setValue(WatzEndBlock.RIVETED, true);
                }
                level.setBlock(target, state, Block.UPDATE_ALL);
            } else {
                setMud(target);
            }
        }
    }

    private void setMud(BlockPos pos) {
        level.setBlock(pos, ModBlocks.MUD_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    private List<WatzReactorBlockEntity> collectSegments(Level level) {
        List<WatzReactorBlockEntity> segments = new ArrayList<>();
        segments.add(this);
        for (BlockPos scan = worldPosition.below(3); scan.getY() >= level.getMinBuildHeight(); scan = scan.below(3)) {
            BlockEntity blockEntity = level.getBlockEntity(scan);
            if (blockEntity instanceof WatzReactorBlockEntity segment) {
                segments.add(segment);
            } else {
                break;
            }
        }
        return segments;
    }

    private boolean hasWatzAbove(Level level) {
        return level.getBlockEntity(worldPosition.above(3)) instanceof WatzReactorBlockEntity;
    }

    private SharedTanks assembleSharedTanks(List<WatzReactorBlockEntity> segments) {
        SharedTanks shared = new SharedTanks(0);
        for (WatzReactorBlockEntity segment : segments) {
            segment.setupCoolant();
            shared.coolant.changeTankSize(shared.coolant.getMaxFill() + segment.coolantTank.getMaxFill());
            shared.hotCoolant.changeTankSize(shared.hotCoolant.getMaxFill() + segment.hotCoolantTank.getMaxFill());
            shared.mud.changeTankSize(shared.mud.getMaxFill() + segment.mudTank.getMaxFill());
            shared.coolant.setFill(shared.coolant.getFill() + segment.coolantTank.getFill());
            shared.hotCoolant.setFill(shared.hotCoolant.getFill() + segment.hotCoolantTank.getFill());
            shared.mud.setFill(shared.mud.getFill() + segment.mudTank.getFill());
        }
        return shared;
    }

    private void distributeSharedTanks(List<WatzReactorBlockEntity> segments, SharedTanks shared) {
        for (int i = segments.size() - 1; i >= 0; i--) {
            WatzReactorBlockEntity segment = segments.get(i);
            boolean changed = fillFromShared(segment.coolantTank, shared.coolant);
            changed |= fillFromShared(segment.hotCoolantTank, shared.hotCoolant);
            changed |= fillFromShared(segment.mudTank, shared.mud);
            if (changed) {
                segment.onFluidContentsChanged();
            }
        }
    }

    private static boolean fillFromShared(HbmFluidTank target, HbmFluidTank shared) {
        int fill = Math.min(target.getMaxFill(), shared.getFill());
        shared.setFill(shared.getFill() - fill);
        if (target.getFill() == fill) {
            return false;
        }
        target.setFill(fill);
        return true;
    }

    private void setupCoolant() {
        coolantTank.setTankType(HbmFluids.COOLANT);
        HeatableFluidTrait trait = coolantTank.getTankType().getTrait(HeatableFluidTrait.class);
        HeatableFluidTrait.HeatingStep step = trait == null ? null : trait.getFirstStep();
        hotCoolantTank.setTankType(step == null ? HbmFluids.COOLANT_HOT : step.producedType());
    }

    private void updateCoolant(SharedTanks shared) {
        double heatToUse = heat * 0.2D;
        HeatableFluidTrait trait = shared.coolant.getTankType().getTrait(HeatableFluidTrait.class);
        HeatingStep step = trait.getFirstStep();
        int heatCycles = (int) (heatToUse / step.heatRequired());
        int coolCycles = shared.coolant.getFill() / step.amountRequired();
        int hotCycles = (shared.hotCoolant.getMaxFill() - shared.hotCoolant.getFill()) / step.amountProduced();
        int cycles = Math.min(heatCycles, Math.min(hotCycles, coolCycles));
        heat -= cycles * step.heatRequired();
        shared.coolant.setFill(shared.coolant.getFill() - cycles * step.amountRequired());
        shared.hotCoolant.setFill(shared.hotCoolant.getFill() + cycles * step.amountProduced());
    }

    private void updateReaction(@Nullable WatzReactorBlockEntity above, SharedTanks shared, boolean turnedOn) {
        if (turnedOn) {
            List<ItemStack> pellets = collectActivePellets();
            double baseFlux = 0.0D;
            for (ItemStack stack : pellets) {
                baseFlux += WatzFuelRuntime.type(stack).passive();
            }
            double inputFlux = baseFlux + fluxLastReaction;
            double addedFlux = 0.0D;
            double addedHeat = 0.0D;
            for (ItemStack stack : pellets) {
                WatzFuelRuntime.Type type = WatzFuelRuntime.type(stack);
                WatzFuelRuntime.Curve burnFunc = type.burnFunc();
                if (burnFunc != null) {
                    double div = type.heatDiv() != null ? type.heatDiv().eval(heat) : 1.0D;
                    double burn = burnFunc.eval(inputFlux) / div;
                    WatzPelletItem.setYield(stack, WatzPelletItem.getYield(stack) - burn);
                    addedFlux += burn;
                    addedHeat += type.heatEmission() * burn;
                    addMud(shared, (int) Math.round(type.mudContent() * burn));
                }
            }
            for (ItemStack stack : pellets) {
                WatzFuelRuntime.Type type = WatzFuelRuntime.type(stack);
                WatzFuelRuntime.Curve absorbFunc = type.absorbFunc();
                if (absorbFunc != null) {
                    double absorb = absorbFunc.eval(inputFlux);
                    addedHeat += absorb;
                    WatzPelletItem.setYield(stack, WatzPelletItem.getYield(stack) - absorb);
                    addMud(shared, (int) Math.round(type.mudContent() * absorb));
                }
            }
            heat += addedHeat;
            fluxLastBase = baseFlux;
            fluxLastReaction = addedFlux;
        } else {
            fluxLastBase = 0;
            fluxLastReaction = 0;
        }
        depleteSpentPellets();
        if (above != null) {
            fallAndSwapFromAbove(above);
        }
    }

    private List<ItemStack> collectActivePellets() {
        List<ItemStack> pellets = new ArrayList<>();
        for (int slot = 0; slot < PELLET_SLOT_COUNT; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (WatzFuelRuntime.isPellet(stack)) {
                pellets.add(stack);
            }
        }
        return pellets;
    }

    private void depleteSpentPellets() {
        for (int slot = 0; slot < PELLET_SLOT_COUNT; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (WatzFuelRuntime.isPellet(stack) && WatzPelletItem.getEnrichment(stack) <= 0.0D) {
                items.setStackInSlot(slot, WatzFuelRuntime.depletedProduct(stack));
            }
        }
    }

    private void fallAndSwapFromAbove(WatzReactorBlockEntity above) {
        for (int slot = 0; slot < PELLET_SLOT_COUNT; slot++) {
            ItemStack bottom = items.getStackInSlot(slot);
            ItemStack top = above.items.getStackInSlot(slot);
            if (bottom.isEmpty() && !top.isEmpty()) {
                items.setStackInSlot(slot, top.copy());
                above.items.setStackInSlot(slot, ItemStack.EMPTY);
            } else if (WatzFuelRuntime.isPellet(bottom) && WatzFuelRuntime.isDepletedPellet(top)) {
                items.setStackInSlot(slot, top.copy());
                above.items.setStackInSlot(slot, bottom.copy());
            }
        }
    }

    private boolean isValidPelletForSlot(int slot, ItemStack stack) {
        if (!WatzFuelRuntime.isPellet(stack)) {
            return false;
        }
        if (!locked) {
            return true;
        }
        ItemStack lockedStack = locks[slot];
        return !lockedStack.isEmpty()
                && lockedStack.getItem() == stack.getItem()
                && WatzFuelRuntime.type(lockedStack) == WatzFuelRuntime.type(stack);
    }

    private void toggleLocks() {
        if (locked) {
            Arrays.fill(locks, ItemStack.EMPTY);
        } else {
            for (int slot = 0; slot < locks.length; slot++) {
                locks[slot] = items.getStackInSlot(slot).copy();
            }
        }
        locked = !locked;
        setChanged();
    }

    private void saveLocks(CompoundTag tag) {
        ListTag list = new ListTag();
        for (int slot = 0; slot < locks.length; slot++) {
            ItemStack stack = locks[slot];
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte("slot", (byte) slot);
                stack.save(entry);
                list.add(entry);
            }
        }
        tag.put(TAG_LOCKS, list);
    }

    private void loadLocks(CompoundTag tag) {
        Arrays.fill(locks, ItemStack.EMPTY);
        ListTag list = tag.getList(TAG_LOCKS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int slot = entry.getByte("slot");
            if (slot >= 0 && slot < locks.length) {
                locks[slot] = entry.contains("stack", Tag.TAG_COMPOUND)
                        ? ItemStack.of(entry.getCompound("stack"))
                        : ItemStack.of(entry);
            }
        }
    }

    private void copySharedTanksForDisplay(SharedTanks shared) {
        copyTank(shared.coolant, coolantDisplayTank);
        copyTank(shared.hotCoolant, hotCoolantDisplayTank);
        copyTank(shared.mud, mudDisplayTank);
    }

    private static void copyTank(HbmFluidTank source, HbmFluidTank target) {
        target.changeTankSize(source.getMaxFill());
        target.setTankType(source.getTankType());
        target.withPressure(source.getPressure());
        target.setFill(source.getFill());
    }

    private static double readSavedFlux(CompoundTag tag, String key) {
        return tag.contains(key, Tag.TAG_INT) ? tag.getInt(key) / 1000.0D : tag.getDouble(key);
    }

    private static void addMud(SharedTanks shared, int amount) {
        if (amount <= 0) {
            return;
        }
        int attempted = shared.mud.getFill() + amount;
        shared.mudOverflow += Math.max(0, attempted - shared.mud.getMaxFill());
        shared.mud.setFill(attempted);
    }

    private boolean hasOutputFluid() {
        return hotCoolantTank.getFill() > 0 || mudTank.getFill() > 0;
    }

    private void sendOutBottom() {
        for (FluidPort port : BOTTOM_PORTS) {
            if (!hasOutputFluid()) break;
            if (hotCoolantTank.getFill() > 0) {
                HbmFluidUtil.tryProvideDirectlyToPort(level, worldPosition, port,
                        hotCoolantTank.getTankType(), hotCoolantTank.getPressure(), this);
            }
            if (mudTank.getFill() > 0) {
                HbmFluidUtil.tryProvideDirectlyToPort(level, worldPosition, port,
                        mudTank.getTankType(), mudTank.getPressure(), this);
            }
        }
    }

    private static void writeTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, tank);
    }

    private static void readTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, tank);
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private static final class SharedTanks {
        private final HbmFluidTank coolant;
        private final HbmFluidTank hotCoolant;
        private final HbmFluidTank mud;
        private int mudOverflow;

        private SharedTanks(int capacity) {
            coolant = new HbmFluidTank(HbmFluids.COOLANT, capacity);
            hotCoolant = new HbmFluidTank(HbmFluids.COOLANT_HOT, capacity);
            mud = new HbmFluidTank(HbmFluids.WATZ, capacity);
        }
    }

    private class AccessibleItemHandler implements IItemHandler {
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
            return isLoaded() ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!isLoaded() || slot < 0 || slot >= SLOT_COUNT) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = items.getStackInSlot(slot);
            if (WatzFuelRuntime.isPellet(stack)) {
                return ItemStack.EMPTY;
            }
            return items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < SLOT_COUNT ? 1 : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isLoaded() && items.isItemValid(slot, stack);
        }
    }
}
