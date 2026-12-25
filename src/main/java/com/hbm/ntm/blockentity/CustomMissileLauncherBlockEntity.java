package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.entity.RadarCommandReceiver;
import com.hbm.ntm.api.item.DesignatorItem;
import com.hbm.ntm.block.CustomMissileLauncherBlock;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.entity.missile.CustomMissileEntity;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.item.missile.CustomMissileItem;
import com.hbm.ntm.item.missile.CustomMissilePartProfile;
import com.hbm.ntm.item.missile.CustomMissilePartProfile.PartSize;
import com.hbm.ntm.network.HbmClientMissileMultipartReceiver;
import com.hbm.ntm.network.MissileMultipartSnapshot;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.registry.ModEntityTypes;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public abstract class CustomMissileLauncherBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, HbmStandardFluidReceiver, RadarCommandReceiver, HbmClientMissileMultipartReceiver {
    public static final int SLOT_MISSILE = 0;
    public static final int SLOT_DESIGNATOR = 1;
    public static final int SLOT_FUEL_INPUT = 2;
    public static final int SLOT_OXIDIZER_INPUT = 3;
    public static final int SLOT_SOLID_FUEL = 4;
    public static final int SLOT_BATTERY = 5;
    public static final int SLOT_FUEL_OUTPUT = 6;
    public static final int SLOT_OXIDIZER_OUTPUT = 7;
    public static final int SLOT_COUNT = 8;

    private static final long MAX_POWER = 100_000L;
    private static final long LAUNCH_POWER = 75_000L;
    private static final double MULTIPART_SYNC_RANGE = 250.0D;
    private static final String TAG_POWER = "power";
    private static final String TAG_SOLID = "solidfuel";
    private static final String TAG_PAD_SIZE = "padSize";
    private static final String TAG_CLIENT_WARHEAD = "clientWarhead";
    private static final String TAG_CLIENT_FUSELAGE = "clientFuselage";
    private static final String TAG_CLIENT_FINS = "clientFins";
    private static final String TAG_CLIENT_THRUSTER = "clientThruster";

    private String customName;

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == SLOT_MISSILE) {
                syncMultipart();
            }
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            // ContainerCompactLauncher and ContainerLaunchTable use ordinary
            // net.minecraft.inventory.Slot instances.  Slot#isItemValid returns true
            // in 1.7.10, so every one of their eight manual/shift-click GUI slots
            // accepts an arbitrary stack (including the two displayed output slots).
            // The old ISidedInventory automation surface was separately all-false;
            // EmptyExternalItemHandler below is that modern capability boundary.
            return true;
        }
    };

    private LazyOptional<IItemHandler> itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new EmptyExternalItemHandler());
    private MissileMultipartSnapshot clientMultipart = MissileMultipartSnapshot.EMPTY;
    private boolean redstonePowered;
    private int solidFuel;
    private PartSize padSize;

    protected CustomMissileLauncherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            int tankCapacity, PartSize padSize) {
        super(type, pos, state,
                new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L),
                List.of(new HbmFluidTank(HbmFluids.NONE, tankCapacity),
                        new HbmFluidTank(HbmFluids.NONE, tankCapacity)));
        this.padSize = padSize;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CustomMissileLauncherBlockEntity launcher) {
        if (level.isClientSide) {
            return;
        }
        if (level.getGameTime() % 20L == 0L) {
            HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, launcher);
        }
        boolean changed = launcher.tickMachine(level, pos, state);
        if (changed) {
            launcher.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        launcher.networkPackNT(50);
        launcher.syncMultipart();
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, CustomMissileLauncherBlockEntity launcher) {
        if (!level.isClientSide) {
            return;
        }
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            return;
        }
        if (level.getEntitiesOfClass(CustomMissileEntity.class,
                        new net.minecraft.world.phys.AABB(pos.getX() - 0.5D, pos.getY(), pos.getZ() - 0.5D,
                                pos.getX() + 1.5D, pos.getY() + 10.0D, pos.getZ() + 1.5D)).isEmpty()) {
            return;
        }
        ParticleUtil.spawnLaunchTableSmokeBurst(level, pos, launcher.kind() == CustomMissileLauncherBlock.Kind.LAUNCH_TABLE ? 0.65D : 0.5D);
    }

    private boolean tickMachine(Level level, BlockPos pos, BlockState state) {
        long oldPower = energy.getPower();
        int oldSolid = solidFuel;
        int oldFuel = fuelTank().getFill();
        int oldOxidizer = oxidizerTank().getFill();
        boolean oldRedstone = redstonePowered;

        // Legacy updateEntity selects the fuselage's fuel/oxidizer types before
        // it lets slots 2/3 load their containers.  HbmFluidItemTransfer rejects
        // NONE-type tanks, so preserving this order also preserves same-tick
        // loading immediately after a missile is inserted.
        updateTankTypes();
        // Legacy slots are 2 -> 6 and 3 -> 7 (adjacent tanks), unlike the
        // alternating input/output pairs on ordinary launch pads.
        processFluidItemLoadTransfers(items, SLOT_FUEL_INPUT, SLOT_FUEL_OUTPUT, 1, fuelTank(), oxidizerTank());
        HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(SLOT_BATTERY), energy, energy.getReceiverSpeed());
        loadSolidFuel();

        redstonePowered = isPowered(level, pos);
        // Both TileEntityLaunchTable and TileEntityCompactLauncher test their
        // powered footprint every server tick.  A missile or its fuel may be
        // loaded after the redstone signal, and must launch on that later tick
        // without requiring the player to pulse the signal again.
        if (redstonePowered && canLaunch()) {
            launchFromDesignator();
        }
        return oldPower != energy.getPower()
                || oldSolid != solidFuel
                || oldFuel != fuelTank().getFill()
                || oldOxidizer != oxidizerTank().getFill()
                || oldRedstone != redstonePowered;
    }

    private void loadSolidFuel() {
        if (solidFuel + 250 <= maxSolidFuel() && isRocketFuel(items.getStackInSlot(SLOT_SOLID_FUEL))) {
            items.extractItem(SLOT_SOLID_FUEL, 1, false);
            solidFuel += 250;
        }
    }

    private boolean isPowered(Level level, BlockPos pos) {
        int radius = redstoneRadius();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                if (level.hasNeighborSignal(pos.offset(x, 0, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean canLaunch() {
        return energy.getPower() >= LAUNCH_POWER
                && isMissileValid()
                && (!requiresDesignatorForCanLaunch() || hasDesignator())
                && hasFuel();
    }

    public boolean launchFromDesignator() {
        ItemStack stack = items.getStackInSlot(SLOT_DESIGNATOR);
        BlockPos target = designatorTarget(stack);
        return target != null && launchToCoordinate(target.getX(), target.getZ());
    }

    public boolean launchToCoordinate(int targetX, int targetZ) {
        if (!(level instanceof ServerLevel serverLevel) || !canLaunch()) {
            return false;
        }
        CustomMissilePartProfile.Assembly assembly = customAssembly();
        if (assembly == null) {
            return false;
        }
        int[] adjustedTarget = adjustedTarget(serverLevel, targetX, targetZ, assembly);
        CustomMissileEntity missile = new CustomMissileEntity(ModEntityTypes.MISSILE_CUSTOM.get(), serverLevel);
        missile.configureParts(assembly);
        missile.configureLaunch(worldPosition.getX() + 0.5D, worldPosition.getY() + 2.5D,
                worldPosition.getZ() + 0.5D, adjustedTarget[0], adjustedTarget[1]);
        // The legacy launchers commit fuel, power and the multipart stack only
        // after handing the missile to the world. ServerLevel can reject that
        // handoff, so preserve the complete launcher state on modern failure.
        if (!serverLevel.addFreshEntity(missile)) {
            missile.discard();
            return false;
        }
        LegacySoundPlayer.playSoundEffect(serverLevel, worldPosition.getX(), worldPosition.getY(),
                worldPosition.getZ(), "hbm:weapon.missileTakeOff", SoundSource.PLAYERS, 10.0F, 1.0F);
        subtractFuel(assembly);
        items.setStackInSlot(SLOT_MISSILE, ItemStack.EMPTY);
        syncMultipart();
        setChanged();
        return true;
    }

    @Override
    public boolean sendCommandPosition(int x, int y, int z) {
        return launchToCoordinate(x, z);
    }

    @Override
    public boolean sendCommandEntity(Entity target) {
        return target != null && sendCommandPosition((int) Math.floor(target.getX()), worldPosition.getY(),
                // The 1.7.10 launchers accidentally passed target.posX as Z here.
                // Keep entity-target commands aligned with every other radar command
                // carrier: X and Z remain independent world coordinates.
                (int) Math.floor(target.getZ()));
    }

    private int[] adjustedTarget(ServerLevel level, int targetX, int targetZ,
            CustomMissilePartProfile.Assembly assembly) {
        float inaccuracy = assembly.launchInaccuracy();
        double offsetX = (worldPosition.getX() - targetX) * inaccuracy;
        double offsetZ = (worldPosition.getZ() - targetZ) * inaccuracy;
        // Preserve the legacy Vec3#rotateAroundY input verbatim: the old launcher
        // supplied random * 360 as radians, so a conventional 2π turn changes the
        // concrete integer target selected for an inaccurate custom missile.
        float angle = level.random.nextFloat() * 360.0F;
        double cos = Mth.cos(angle);
        double sin = Mth.sin(angle);
        return new int[] {
                targetX + (int) (offsetX * cos + offsetZ * sin),
                targetZ + (int) (offsetZ * cos - offsetX * sin)
        };
    }

    private void subtractFuel(CustomMissilePartProfile.Assembly assembly) {
        int fuel = requiredFuel(assembly);
        switch (assembly.fuselage().profile().fuelType()) {
            case KEROSENE, HYDROGEN, BALEFIRE -> {
                fuelTank().drain(fuel, false);
                oxidizerTank().drain(fuel, false);
            }
            case XENON -> fuelTank().drain(fuel, false);
            case SOLID -> solidFuel = Math.max(0, solidFuel - fuel);
        }
        energy.setPower(Math.max(0L, energy.getPower() - LAUNCH_POWER));
    }

    public boolean isMissileValid() {
        return isMissileValid(items.getStackInSlot(SLOT_MISSILE));
    }

    /**
     * Legacy launch-table validation for a concrete custom-missile stack. Keeping
     * this separate from the slot accessor lets the runtime readiness check and
     * regression checks use the same complete-assembly and pad-size contract.
     */
    public boolean isMissileValid(ItemStack stack) {
        CustomMissilePartProfile.Assembly assembly = customAssembly(stack);
        return assembly != null && assembly.isCompleteForLaunch() && assembly.fuselage().profile().top() == padSize;
    }

    public boolean hasDesignator() {
        return designatorTarget(items.getStackInSlot(SLOT_DESIGNATOR)) != null;
    }

    public int solidState() {
        CustomMissilePartProfile.Assembly assembly = customAssembly();
        if (assembly == null || assembly.fuselage() == null) {
            return -1;
        }
        if (assembly.fuselage().profile().fuelType() != CustomMissilePartProfile.FuelType.SOLID) {
            return -1;
        }
        return solidFuel >= requiredFuel(assembly) ? 1 : 0;
    }

    public int liquidState() {
        CustomMissilePartProfile.Assembly assembly = customAssembly();
        if (assembly == null || assembly.fuselage() == null) {
            return -1;
        }
        return switch (assembly.fuselage().profile().fuelType()) {
            case KEROSENE, HYDROGEN, XENON, BALEFIRE ->
                    fuelTank().getFill() >= requiredFuel(assembly) ? 1 : 0;
            case SOLID -> -1;
        };
    }

    public int oxidizerState() {
        CustomMissilePartProfile.Assembly assembly = customAssembly();
        if (assembly == null || assembly.fuselage() == null) {
            return -1;
        }
        return switch (assembly.fuselage().profile().fuelType()) {
            case KEROSENE, HYDROGEN, BALEFIRE -> oxidizerTank().getFill() >= requiredFuel(assembly) ? 1 : 0;
            case XENON, SOLID -> -1;
        };
    }

    public boolean hasFuel() {
        return solidState() != 0 && liquidState() != 0 && oxidizerState() != 0;
    }

    private void updateTankTypes() {
        CustomMissilePartProfile.Assembly assembly = customAssembly();
        if (assembly == null || assembly.fuselage() == null) {
            return;
        }
        switch (assembly.fuselage().profile().fuelType()) {
            case KEROSENE -> {
                fuelTank().setTankType(HbmFluids.KEROSENE);
                oxidizerTank().setTankType(HbmFluids.PEROXIDE);
            }
            case HYDROGEN -> {
                fuelTank().setTankType(HbmFluids.HYDROGEN);
                oxidizerTank().setTankType(HbmFluids.OXYGEN);
            }
            case XENON -> fuelTank().setTankType(HbmFluids.XENON);
            case BALEFIRE -> {
                fuelTank().setTankType(HbmFluids.BALEFIRE);
                oxidizerTank().setTankType(HbmFluids.PEROXIDE);
            }
            case SOLID -> {
            }
        }
    }

    @Nullable
    private BlockPos designatorTarget(ItemStack stack) {
        if (level != null && stack.getItem() instanceof DesignatorItem designator
                && designator.isReady(level, stack, worldPosition)) {
            return designator.getHorizontalTarget(level, stack, worldPosition);
        }
        return null;
    }

    @Nullable
    public CustomMissilePartProfile.Assembly customAssembly() {
        return customAssembly(items.getStackInSlot(SLOT_MISSILE));
    }

    @Nullable
    private static CustomMissilePartProfile.Assembly customAssembly(ItemStack stack) {
        return CustomMissilePartProfile.assemblyFromStack(stack);
    }

    public MissileMultipartSnapshot multipartSnapshot() {
        return MissileMultipartSnapshot.ofMissile(items.getStackInSlot(SLOT_MISSILE));
    }

    @Nullable
    public CustomMissilePartProfile.Assembly assemblyForPreview() {
        if (level != null && level.isClientSide) {
            return clientMultipart.toAssembly();
        }
        return customAssembly();
    }

    @Override
    public void handleClientMissileMultipart(MissileMultipartSnapshot multipart) {
        clientMultipart = multipart == null ? MissileMultipartSnapshot.EMPTY : multipart;
        setChanged();
    }

    private void syncMultipart() {
        if (level instanceof ServerLevel serverLevel) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            ModMessages.sendToAllAround(ModMessages.missileMultipartPacket(worldPosition, multipartSnapshot()),
                    serverLevel, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    MULTIPART_SYNC_RANGE);
        }
    }

    public void setCustomName(String name) {
        customName = name;
        setChanged();
    }

    protected net.minecraft.network.chat.Component namedDisplayName(net.minecraft.network.chat.Component fallback) {
        return customName != null && !customName.isEmpty()
                ? net.minecraft.network.chat.Component.literal(customName) : fallback;
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public HbmFluidTank fuelTank() {
        return getAllTanks().get(0);
    }

    public HbmFluidTank oxidizerTank() {
        return getAllTanks().get(1);
    }

    public long getStoredPower() {
        return energy.getPower();
    }

    public long getMaxStoredPower() {
        return energy.getMaxPower();
    }

    public int getSolidFuel() {
        return solidFuel;
    }

    public int getMaxSolidFuel() {
        return maxSolidFuel();
    }

    public int getSolidBarHeight(int height) {
        return maxSolidFuel() <= 0 ? 0 : solidFuel * height / maxSolidFuel();
    }

    public PartSize getPadSize() {
        return padSize;
    }

    public void setPadSize(PartSize padSize) {
        this.padSize = padSize == null ? defaultPadSize() : padSize;
        setChanged();
    }

    protected abstract CustomMissileLauncherBlock.Kind kind();

    protected abstract int tankCapacity();

    protected abstract int maxSolidFuel();

    protected abstract int redstoneRadius();

    protected abstract PartSize defaultPadSize();

    /**
     * The legacy launch table rejects both vertical faces, whereas
     * TileEntityCompactLauncher permits its four underside ports.  The null
     * side used by modern internal subscription queries is deliberately not a
     * physical UNKNOWN face and remains available in either case.
     */
    protected boolean allowsDownwardConnections() {
        return false;
    }

    protected boolean requiresDesignatorForCanLaunch() {
        return true;
    }

    protected abstract List<FluidPort> fluidPorts();

    protected abstract List<EnergyPort> energyPorts();

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return List.of(fuelTank(), oxidizerTank());
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return List.of();
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return acceptsConnectionOn(side) ? HbmFluidSideMode.INPUT : HbmFluidSideMode.NONE;
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(fuelTank(), oxidizerTank());
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == fuelTank().getTankType() || type == oxidizerTank().getTankType();
    }

    @Override
    protected Iterable<FluidPort> getNetworkFluidPorts(FluidType type) {
        return fluidPorts();
    }

    /**
     * Legacy compact launchers and launch tables call their remote
     * {@code trySubscribe} loop every 20 ticks. Their outer server ticker
     * preserves that cadence, so every invocation here must retry the remote
     * ports even when an earlier scan ran before a duct was placed.
     */
    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        return energyPorts();
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return acceptsConnectionOn(side) ? HbmEnergySideMode.INPUT : HbmEnergySideMode.NONE;
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return side != null && acceptsConnectionOn(side)
                && type != null && type != HbmFluids.NONE;
    }

    private boolean acceptsConnectionOn(@Nullable Direction side) {
        return side != Direction.UP && (side != Direction.DOWN || allowsDownwardConnections());
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null) tag.putString("name", customName);
        fuelTank().writeToNbt(tag, "fuel");
        oxidizerTank().writeToNbt(tag, "oxidizer");
        tag.putLong(TAG_POWER, energy.getPower());
        tag.putInt(TAG_SOLID, solidFuel);
        tag.putInt(TAG_PAD_SIZE, padSize.ordinal());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        customName = tag.getString("name");
        fuelTank().readFromNbt(tag, "fuel");
        oxidizerTank().readFromNbt(tag, "oxidizer");
        if (tag.contains(TAG_POWER)) {
            energy.setPower(tag.getLong(TAG_POWER));
        }
        solidFuel = tag.getInt(TAG_SOLID);
        if (tag.contains(TAG_PAD_SIZE)) {
            int ordinal = tag.getInt(TAG_PAD_SIZE);
            PartSize[] values = PartSize.values();
            padSize = ordinal >= 0 && ordinal < values.length ? values[ordinal] : defaultPadSize();
        }
        // TileEntityLaunchTable and TileEntityCompactLauncher only persisted
        // inventory, tanks, power, solid fuel and (for the table) pad size.
        // Redstone was sampled afresh every server tick, so a world reload must
        // not carry a stale powered edge into the next machine update.
        redstonePowered = false;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putInt(TAG_SOLID, solidFuel);
        tag.putInt(TAG_PAD_SIZE, padSize.ordinal());
        writeMultipartSnapshot(tag, multipartSnapshot());
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains(TAG_SOLID)) {
            solidFuel = Math.max(0, tag.getInt(TAG_SOLID));
        }
        if (tag.contains(TAG_PAD_SIZE)) {
            int ordinal = tag.getInt(TAG_PAD_SIZE);
            PartSize[] values = PartSize.values();
            padSize = ordinal >= 0 && ordinal < values.length ? values[ordinal] : defaultPadSize();
        }
        clientMultipart = readMultipartSnapshot(tag);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) {
            handleClientSyncTag(packet.getTag());
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityLaunchTable/TileEntityCompactLauncher deliberately omit
        // inventory and loaded-tile fields from this packet.
        data.writeLong(energy.getPower());
        data.writeInt(solidFuel);
        if (kind() == CustomMissileLauncherBlock.Kind.LAUNCH_TABLE) {
            data.writeByte(padSize.ordinal());
        }
        LegacyFluidTankPacket.write(data, fuelTank());
        LegacyFluidTankPacket.write(data, oxidizerTank());
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        energy.setPower(data.readLong());
        solidFuel = Math.max(0, data.readInt());
        if (kind() == CustomMissileLauncherBlock.Kind.LAUNCH_TABLE) {
            int ordinal = data.readByte();
            PartSize[] values = PartSize.values();
            padSize = ordinal >= 0 && ordinal < values.length ? values[ordinal] : defaultPadSize();
        }
        LegacyFluidTankPacket.read(data, fuelTank());
        LegacyFluidTankPacket.read(data, oxidizerTank());
    }

    private static void writeMultipartSnapshot(CompoundTag tag, MissileMultipartSnapshot multipart) {
        writeMultipartPart(tag, TAG_CLIENT_WARHEAD, multipart.warhead());
        writeMultipartPart(tag, TAG_CLIENT_FUSELAGE, multipart.fuselage());
        writeMultipartPart(tag, TAG_CLIENT_FINS, multipart.fins());
        writeMultipartPart(tag, TAG_CLIENT_THRUSTER, multipart.thruster());
    }

    private static void writeMultipartPart(CompoundTag tag, String key, @Nullable net.minecraft.resources.ResourceLocation id) {
        if (id != null) {
            tag.putString(key, id.toString());
        }
    }

    private static MissileMultipartSnapshot readMultipartSnapshot(CompoundTag tag) {
        return new MissileMultipartSnapshot(
                readMultipartPart(tag, TAG_CLIENT_WARHEAD),
                readMultipartPart(tag, TAG_CLIENT_FUSELAGE),
                readMultipartPart(tag, TAG_CLIENT_FINS),
                readMultipartPart(tag, TAG_CLIENT_THRUSTER));
    }

    @Nullable
    private static net.minecraft.resources.ResourceLocation readMultipartPart(CompoundTag tag, String key) {
        return tag.contains(key) ? net.minecraft.resources.ResourceLocation.tryParse(tag.getString(key)) : null;
    }

    @Override
    public AABB getRenderBoundingBox() {
        BlockState state = getBlockState();
        AABB structureBounds = state.getBlock() instanceof CustomMissileLauncherBlock block
                ? block.getMultiblockLayout(state, level, worldPosition).renderBoundingBox(worldPosition, 0.5D)
                : new AABB(worldPosition).inflate(0.5D);
        return structureBounds.minmax(launcherVisibleBounds(state));
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new EmptyExternalItemHandler());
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

    @Override
    protected void onFluidContentsChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static boolean isRocketFuel(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return ForgeRegistries.ITEMS.getKey(stack.getItem()) != null
                && "rocket_fuel".equals(ForgeRegistries.ITEMS.getKey(stack.getItem()).getPath());
    }

    private static int requiredFuel(CustomMissilePartProfile.Assembly assembly) {
        return Math.max(0, Math.round(assembly.fuselage().profile().fuel()));
    }

    private AABB launcherVisibleBounds(BlockState state) {
        boolean launchTable = state.getBlock() instanceof CustomMissileLauncherBlock block
                && block.kind() == CustomMissileLauncherBlock.Kind.LAUNCH_TABLE;
        int radius = launchTable ? 4 : 2;
        CustomMissilePartProfile.Assembly assembly = assemblyForPreview();
        double missileHeight = estimatedMissileHeight(assembly);
        double missileTop = isValidForPad(assembly, launchTable ? getPadSize() : PartSize.SIZE_10)
                ? 2.0625D + missileHeight
                : 1.0D;
        double top = launchTable
                ? Math.max(missileTop, Math.max(10.0D, Math.ceil(missileHeight)) + 2.0D)
                : Math.max(missileTop, 2.0D);
        return new AABB(
                worldPosition.getX() - radius,
                worldPosition.getY(),
                worldPosition.getZ() - radius,
                worldPosition.getX() + radius + 1,
                worldPosition.getY() + top,
                worldPosition.getZ() + radius + 1);
    }

    private static boolean isValidForPad(@Nullable CustomMissilePartProfile.Assembly assembly, PartSize padSize) {
        return assembly != null && assembly.isVisibleOnPad(padSize);
    }

    private static double estimatedMissileHeight(@Nullable CustomMissilePartProfile.Assembly assembly) {
        if (assembly == null) {
            return 10.0D;
        }
        double height = estimatedPartHeight(assembly.thruster())
                + estimatedPartHeight(assembly.fuselage())
                + estimatedPartHeight(assembly.warhead());
        return height <= 0.0D ? 10.0D : height;
    }

    private static double estimatedPartHeight(@Nullable CustomMissilePartProfile.ResolvedPart part) {
        if (part == null || part.profile() == null) {
            return 0.0D;
        }
        CustomMissilePartProfile profile = part.profile();
        return switch (profile.type()) {
            case THRUSTER -> switch (profile.top()) {
                case SIZE_10 -> 1.0D;
                case SIZE_15, SIZE_20 -> 3.0D;
                default -> 0.0D;
            };
            case FUSELAGE -> estimatedFuselageHeight(part.legacyName(), profile.top(), profile.bottom());
            case WARHEAD -> switch (profile.bottom()) {
                case SIZE_10 -> 2.5D;
                case SIZE_15 -> 3.5D;
                case SIZE_20 -> 5.0D;
                default -> 0.0D;
            };
            default -> 0.0D;
        };
    }

    private static double estimatedFuselageHeight(String legacyName, PartSize top, PartSize bottom) {
        if (top == PartSize.SIZE_15 && bottom == PartSize.SIZE_20) {
            return 16.0D;
        }
        if (top == PartSize.SIZE_15) {
            return 10.0D;
        }
        if (top == PartSize.SIZE_10 && bottom == PartSize.SIZE_15) {
            return 9.0D;
        }
        if (top == PartSize.SIZE_10 && bottom == PartSize.SIZE_10) {
            return legacyName != null && legacyName.contains("_long_") ? 7.0D : 4.0D;
        }
        return 10.0D;
    }

    private final class EmptyExternalItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot == 0 ? items.getStackInSlot(SLOT_MISSILE) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? items.getSlotLimit(SLOT_MISSILE) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }
    }
}
