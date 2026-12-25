package com.hbm.ntm.blockentity;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.fluid.FluidReleaseType;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.ForgeFluidHandlerAdapter;
import com.hbm.ntm.fluid.HbmFluidContainerRegistry;
import com.hbm.ntm.fluid.HbmExtinguishType;
import com.hbm.ntm.fluid.HbmFluidOverpressurable;
import com.hbm.ntm.fluid.HbmFluidReleaseEffects;
import com.hbm.ntm.fluid.HbmFluidRepairMaterials;
import com.hbm.ntm.fluid.HbmFluidRepairMaterials.HbmRepairMaterial;
import com.hbm.ntm.fluid.HbmFluidRepairable;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmStandardFluidSender;
import com.hbm.ntm.fluid.trait.CorrosiveFluidTrait;
import com.hbm.ntm.fluid.trait.FlammableFluidTrait;
import com.hbm.ntm.fluid.trait.SimpleFluidTraits;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.explosion.vnt.ExplosionVnt;
import com.hbm.ntm.menu.FluidTankMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FluidTankBlockEntity extends HbmFluidNetworkBlockEntity
        implements MenuProvider, HbmStandardFluidReceiver, HbmStandardFluidSender, HbmLegacyButtonReceiver,
        HbmPersistentBlockState, RORValueProvider, RORInteractive, HbmFluidOverpressurable, HbmFluidRepairable,
        LegacyLookOverlayProvider {
    public static final int SLOT_TYPE_INPUT = 0;
    public static final int SLOT_TYPE_OUTPUT = 1;
    public static final int SLOT_LOAD_INPUT = 2;
    public static final int SLOT_LOAD_OUTPUT = 3;
    public static final int SLOT_UNLOAD_INPUT = 4;
    public static final int SLOT_UNLOAD_OUTPUT = 5;
    public static final int CONTROL_MODE = 0;

    public static final int MODE_INPUT = 0;
    public static final int MODE_BUFFER = 1;
    public static final int MODE_OUTPUT = 2;
    public static final int MODE_NONE = 3;
    public static final ModelProperty<ResourceLocation> SMALL_TANK_TEXTURE_PROPERTY = new ModelProperty<>();
    public static final ModelProperty<Boolean> SMALL_TANK_EXPLODED_PROPERTY = new ModelProperty<>();

    protected static final int DEFAULT_TANK_CAPACITY = 256_000;
    private static final long DEFAULT_TRANSFER_SPEED_FLOOR = 500L;
    private static final String TAG_INVENTORY = HbmInventoryMenuHelper.LEGACY_ITEMS_TAG;
    private static final String TAG_MODERN_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final String TAG_LEGACY_TANK = "tank";
    private static final java.util.Map<Direction, List<FluidPort>> FLUID_PORTS = java.util.Map.of(
            Direction.NORTH, HbmFluidPortLayouts.fluidTank(Direction.NORTH),
            Direction.SOUTH, HbmFluidPortLayouts.fluidTank(Direction.SOUTH),
            Direction.EAST, HbmFluidPortLayouts.fluidTank(Direction.EAST),
            Direction.WEST, HbmFluidPortLayouts.fluidTank(Direction.WEST));

    private final HbmFluidTank tank;
    private final RORDispatcher ror;
    private final ItemStackHandler items = new ItemStackHandler(6) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isValidForInternalItemSlot(slot, stack);
        }
    };
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(this::getExternalItemHandler);

    private int mode = MODE_INPUT;
    private boolean exploded;
    private boolean onFire;
    private int age;
    private int lastComparatorPower;
    private Explosion lastExplosion;
    @Nullable
    private String customName;

    public FluidTankBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.NONE, DEFAULT_TANK_CAPACITY));
    }

    protected FluidTankBlockEntity(BlockPos pos, BlockState state, HbmFluidTank tank) {
        this(pos, state, ModBlockEntities.FLUID_TANK.get(), tank);
    }

    protected FluidTankBlockEntity(BlockPos pos, BlockState state, BlockEntityType<?> type, HbmFluidTank tank) {
        super(type, pos, state, List.of(tank));
        this.tank = tank;
        this.ror = createRorDispatcher();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidTankBlockEntity blockEntity) {
        if (level.isClientSide) {
            return;
        }
        boolean changed = false;
        boolean barrelOrder = blockEntity.usesBarrelIoOrder();
        if (barrelOrder) {
            changed |= blockEntity.updateComparatorOutput(level, pos, state);
        } else {
            HbmFluidNetworkBlockEntity.serverTick(level, pos, state, blockEntity);
        }

        if (!blockEntity.exploded) {
            blockEntity.age = (blockEntity.age + 1) % 20;
            if (!barrelOrder) {
                blockEntity.provideOutputToPorts();
            }
            changed |= blockEntity.handleItemTransfer();
            if (barrelOrder) {
                HbmFluidNetworkBlockEntity.serverTick(level, pos, state, blockEntity);
                blockEntity.provideOutputToPorts();
            } else {
                changed |= blockEntity.updateComparatorOutput(level, pos, state);
            }
            changed |= blockEntity.checkHazards();
            if (!barrelOrder && blockEntity.exploded) {
                changed |= blockEntity.leakDamagedTank(level, pos);
            }
        } else {
            if (!barrelOrder) {
                changed |= blockEntity.updateComparatorOutput(level, pos, state);
            }
            changed |= blockEntity.leakDamagedTank(level, pos);
        }

        if (blockEntity.getType() == ModBlockEntities.FLUID_TANK.get()) {
            blockEntity.markPlayersOnFauxLadder(level, pos, state);
        }

        if (!barrelOrder) {
            // TileEntityMachineFluidTank unloads even after it has exploded.
            changed |= blockEntity.processFluidItemUnloadTransfer(blockEntity.items,
                    SLOT_UNLOAD_INPUT, SLOT_UNLOAD_OUTPUT, blockEntity.tank);
        }

        if (changed || blockEntity.age == 0) {
            blockEntity.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }

        int networkRange = blockEntity.legacyNetworkPackRange();
        if (networkRange > 0) {
            blockEntity.networkPackNT(networkRange);
        }
    }

    protected int legacyNetworkPackRange() {
        return 150;
    }

    protected boolean usesBarrelIoOrder() {
        return false;
    }

    private void provideOutputToPorts() {
        if (mode == MODE_OUTPUT && !tank.isEmpty() && getFluidSideMode(null).canDrain()) {
            // The preceding network tick already subscribed every output, including
            // empty tanks. Only the adjacent inventory transfer remains here.
            FluidType type = tank.getTankType();
            int pressure = tank.getPressure();
            for (FluidPort port : getFluidPorts()) {
                HbmFluidUtil.tryProvideDirectlyToPort(level, worldPosition, port, type, pressure, this);
            }
        } else if (mode == MODE_BUFFER && getFluidSideMode(null).canDrain()) {
            var node = getFluidNode(tank.getTankType());
            if (node != null) {
                node.refreshExternalInputs(level, this, false);
            }
        }
    }

    private boolean updateComparatorOutput(Level level, BlockPos pos, BlockState state) {
        int comparator = getComparatorPower();
        if (comparator == lastComparatorPower) {
            return false;
        }
        lastComparatorPower = comparator;
        NetworkBlockUpdates.updateOutputSignal(level, pos, state.getBlock());
        for (FluidPort port : getFluidPorts()) {
            BlockPos outlet = port.connectorPos(pos).relative(port.direction().getOpposite());
            NetworkBlockUpdates.updateOutputSignal(level, outlet, state.getBlock());
        }
        return true;
    }

    protected boolean handleItemTransfer() {
        // Small tank: network/provision -> load -> setType -> hazards -> unload.
        if (!usesBarrelIoOrder()) {
            return processFluidItemLoadTransfer(items, SLOT_LOAD_INPUT, SLOT_LOAD_OUTPUT, tank)
                    | setTankTypeFromIdentifierSlot();
        }
        boolean changed = false;
        changed |= setTankTypeFromIdentifierSlot();
        changed |= processFluidItemLoadTransfer(items, SLOT_LOAD_INPUT, SLOT_LOAD_OUTPUT, tank)
                | processFluidItemUnloadTransfer(items, SLOT_UNLOAD_INPUT, SLOT_UNLOAD_OUTPUT, tank);
        return changed;
    }

    protected boolean setTankTypeFromIdentifierSlot() {
        return setFluidTankTypeFromIdentifierSlot(items, SLOT_TYPE_INPUT, SLOT_TYPE_OUTPUT, tank);
    }

    // TileEntityMachineFluidTank runs this outside the server-only fluid and damage logic.
    public void markPlayersOnFauxLadder(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        Direction side = facing.getClockWise();
        AABB ladderBox = new AABB(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + 1.0D, pos.getY() + 2.875D, pos.getZ() + 1.0D)
                .move(facing.getStepX() * 0.5D - side.getStepX() * 2.25D,
                        0.0D,
                        facing.getStepZ() * 0.5D - side.getStepZ() * 2.25D);
        for (Player player : level.getEntitiesOfClass(Player.class, ladderBox)) {
            if (!level.isClientSide || player.isLocalPlayer()) {
                HbmPlayerProperties.markOnLadder(player);
            }
        }
    }

    protected boolean checkHazards() {
        if (tank.isEmpty()) {
            return false;
        }
        FluidType type = tank.getTankType();
        if (type.isAntimatter()) {
            explodeAntimatterContents();
            explodeTank();
            tank.setFill(0);
            return true;
        }
        CorrosiveFluidTrait corrosive = type.getTrait(CorrosiveFluidTrait.class);
        if (corrosive != null && corrosive.isHighlyCorrosive()) {
            explodeTank();
            return true;
        }
        return false;
    }

    protected boolean leakDamagedTank(Level level, BlockPos pos) {
        if (tank.isEmpty()) {
            return false;
        }
        FluidType type = tank.getTankType();
        int leaking;
        if (type.isAntimatter()) {
            leaking = tank.getFill();
        } else if (type.hasTrait(SimpleFluidTraits.Gaseous.class)
                || type.hasTrait(SimpleFluidTraits.GaseousAtRoomTemperature.class)) {
            leaking = Math.min(tank.getFill(), tank.getMaxFill() / 100);
        } else {
            leaking = Math.min(tank.getFill(), tank.getMaxFill() / 10_000);
        }
        if (leaking <= 0) {
            return false;
        }
        FluidReleaseType release = getDamagedTankPollutionRelease(type);
        HbmFluidReleaseEffects.applyLegacyTraitRelease(level, pos, type, leaking, release);
        tank.drain(leaking, false);
        if (onFire && type.hasTrait(FlammableFluidTrait.class)) {
            AABB flameBox = new AABB(pos.getX() - 1.5D, pos.getY(), pos.getZ() - 1.5D,
                    pos.getX() + 2.5D, pos.getY() + 5.0D, pos.getZ() + 2.5D);
            for (net.minecraft.world.entity.Entity entity : level.getEntities((net.minecraft.world.entity.Entity) null, flameBox)) {
                entity.setSecondsOnFire(5);
            }
            com.hbm.ntm.particle.ParticleUtil.spawnGasFlame(level,
                    pos.getX() + level.random.nextDouble(), pos.getY() + 0.5D + level.random.nextDouble(),
                    pos.getZ() + level.random.nextDouble(), level.random.nextGaussian() * 0.2D,
                    0.1D, level.random.nextGaussian() * 0.2D);
        }
        if (release != FluidReleaseType.VOID && level.getGameTime() % 5L == 0L) {
            HbmFluidReleaseEffects.applyLegacyPollutingRelease(level, pos, type, release, leaking * 5.0F);
        }
        return true;
    }

    private FluidReleaseType getDamagedTankPollutionRelease(FluidType type) {
        if (onFire && type.hasTrait(FlammableFluidTrait.class)) {
            return FluidReleaseType.BURN;
        }
        if (type.hasTrait(SimpleFluidTraits.Gaseous.class)
                || type.hasTrait(SimpleFluidTraits.GaseousAtRoomTemperature.class)) {
            return FluidReleaseType.SPILL;
        }
        return FluidReleaseType.VOID;
    }

    public void explodeTank() {
        if (exploded) {
            return;
        }
        exploded = true;
        onFire = tank.getTankType().hasTrait(FlammableFluidTrait.class);
        invalidateFluidHandlers();
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
            notifyFluidNeighbors();
        }
    }

    protected void explodeAntimatterContents() {
        if (level == null || level.isClientSide) {
            return;
        }
        new ExplosionVnt(level, worldPosition.getX() + 0.5D, worldPosition.getY() + 1.5D,
                worldPosition.getZ() + 0.5D, 5.0F)
                .makeAmat()
                .setBlockAllocator(null)
                .setBlockProcessor(null)
                .explode();
    }

    public void cycleMode() {
        setMode((mode + 1) % 4);
    }

    public void setMode(int mode) {
        int clamped = Math.max(MODE_INPUT, Math.min(MODE_NONE, mode));
        if (this.mode != clamped) {
            this.mode = clamped;
            invalidateFluidHandlers();
            markTankTypesDirty();
            onFluidContentsChanged();
            if (level != null) {
                notifyFluidNeighbors();
            }
        }
    }

    public boolean setIdentifiedType(FluidType newType) {
        if (newType == null || newType == tank.getTankType()) {
            return false;
        }
        tank.setTankType(newType);
        onFluidContentsChanged();
        return true;
    }

    public HbmFluidTank getTank() {
        return tank;
    }

    public ResourceLocation getSmallTankAtlasTexture() {
        return smallTankAtlasTextureFor(tank.getTankType());
    }

    public static ResourceLocation smallTankAtlasTextureFor(FluidType type) {
        if (type == null || type == HbmFluids.NONE || type.shouldRenderTankWithTint()) {
            return smallTankAtlasTexture("none");
        }
        if (type.isAntimatter()) {
            return smallTankAtlasTexture("danger");
        }
        CorrosiveFluidTrait corrosive = type.getTrait(CorrosiveFluidTrait.class);
        if (corrosive != null && corrosive.isHighlyCorrosive()) {
            return smallTankAtlasTexture("danger");
        }
        return smallTankAtlasTexture(type.getName());
    }

    public static int smallTankTintFor(FluidType type) {
        return type != null && type.shouldRenderTankWithTint() ? type.getGuiTint() : 0xFFFFFF;
    }

    private static ResourceLocation smallTankAtlasTexture(String name) {
        return new ResourceLocation(HbmNtm.MOD_ID, "block/tank/tank_" + name.toLowerCase(Locale.US));
    }

    public ItemStackHandler getItems() {
        return items;
    }

    protected IItemHandler getExternalItemHandler() {
        return EmptyItemHandler.INSTANCE;
    }

    /**
     * Allows a concrete legacy machine to preserve its old menu-slot insertion
     * contract while the shared inventory remains usable by the menu.
     */
    protected boolean isValidForInternalItemSlot(int slot, ItemStack stack) {
        return true;
    }

    protected IItemHandler getTankContainerAutomationItemHandler() {
        return new TankContainerAutomationItemHandler();
    }

    public int getMode() {
        return mode;
    }

    @Override
    public int[] getFluidIdsToCopy() {
        FluidType type = tank.getTankType();
        return new int[] {(type == null ? HbmFluids.NONE : type).getId()};
    }

    @Nullable
    @Override
    public HbmFluidTank getTankToPasteFluidSettings() {
        return tank;
    }

    public boolean isExploded() {
        return exploded;
    }

    public boolean isOnFire() {
        return onFire;
    }

    protected boolean hasDamageState() {
        return true;
    }

    public void repairTank() {
        if (!exploded) {
            return;
        }
        exploded = false;
        invalidateFluidHandlers();
        onFluidContentsChanged();
        if (level != null) {
            notifyFluidNeighbors();
        }
    }

    public boolean markExplosionHandled(Explosion explosion) {
        if (lastExplosion == explosion) {
            return false;
        }
        lastExplosion = explosion;
        return true;
    }

    public boolean usesExternalExplosionDamageChain() {
        return hasDamageState();
    }

    public void tryExtinguish(HbmExtinguishType type) {
        if (!exploded || !onFire) {
            return;
        }
        if (type == HbmExtinguishType.WATER) {
            if (tank.getTankType().hasTrait(SimpleFluidTraits.Liquid.class) && level != null) {
                level.explode(null, worldPosition.getX() + 0.5D, worldPosition.getY() + 1.5D,
                        worldPosition.getZ() + 0.5D, 5.0F, true, Level.ExplosionInteraction.TNT);
            } else {
                onFire = false;
                onFluidContentsChanged();
            }
            return;
        }
        if (type == HbmExtinguishType.FOAM || type == HbmExtinguishType.CO2) {
            onFire = false;
            onFluidContentsChanged();
        }
    }

    @Override
    public boolean isDamagedForFluidRepair() {
        return exploded;
    }

    @Override
    public List<HbmRepairMaterial> getFluidRepairMaterials() {
        return List.of(HbmFluidRepairMaterials.item(ModItems.STEEL_PLATE.get(), 6));
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, Player player, BlockPos viewedPos) {
        if (!isDamagedForFluidRepair()) {
            return null;
        }
        return LegacyLookOverlay.forBlock(this, LegacyLookOverlayLines.repairMaterials(getFluidRepairMaterials()));
    }

    @Override
    public void repairFluidMachine() {
        repairTank();
    }

    @Override
    public void explodeFromFluidOverpressure(Level level, BlockPos pos) {
        explodeTank();
    }

    public int getComparatorPower() {
        if (tank.getFill() == 0 || tank.getMaxFill() <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(15, (int) ((double) tank.getFill() / (double) tank.getMaxFill() * 15.0D) + 1));
    }

    public int getTankFillHeight(int maxHeight) {
        return tank.getMaxFill() <= 0 ? 0 : tank.getFill() * maxHeight / tank.getMaxFill();
    }

    public Object[] getFluidStored() {
        return new Object[] {tank.getFill()};
    }

    public Object[] getMaxStored() {
        return new Object[] {tank.getMaxFill()};
    }

    public Object[] getTypeStored() {
        return new Object[] {tank.getTankType().getName()};
    }

    public Object[] getInfo() {
        return new Object[] {tank.getFill(), tank.getMaxFill(), tank.getTankType().getName()};
    }

    @Override
    public String[] getFunctionInfo() {
        return ror.getFunctionInfo();
    }

    @Override
    public String provideRORValue(String name) {
        return ror.provideValue(name);
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        return ror.runFunction(name, params);
    }

    private RORDispatcher createRorDispatcher() {
        return RORDispatcher.builder()
                .value("type", () -> tank.getTankType().getName())
                .value("fill", () -> Integer.toString(tank.getFill()))
                .value("fillpercent", () -> Integer.toString(tank.getFill() * 100 / Math.max(tank.getMaxFill(), 1)))
                .function("setmode", this::runRorSetMode,
                        "mode (0-3)",
                        "mode" + RORInteractive.PARAM_SEPARATOR + "fallback (0-3)")
                .build();
    }

    private String runRorSetMode(String[] params) {
        if (params.length > 0) {
            int nextMode = RORInteractive.parseInt(params[0], MODE_INPUT, MODE_NONE);
            if (nextMode != mode) {
                setMode(nextMode);
            } else if (params.length > 1) {
                setMode(RORInteractive.parseInt(params[1], MODE_INPUT, MODE_NONE));
            }
        }
        return null;
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return !exploded && (mode == MODE_INPUT || mode == MODE_BUFFER) ? super.getAllTanks() : List.of();
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return !exploded && (mode == MODE_BUFFER || mode == MODE_OUTPUT) ? super.getAllTanks() : List.of();
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        if (amount <= 0L) {
            return amount;
        }
        int accepted = (int) Math.min(amount, getDemand(type, pressure));
        if (accepted > 0) {
            // Fixed-type legacy tanks do not auto-identify from incoming fluid.
            tank.setFill(tank.getFill() + accepted);
            onFluidContentsChanged();
        }
        return amount - accepted;
    }

    @Override
    public long getDemand(FluidType type, int pressure) {
        if ((mode != MODE_INPUT && mode != MODE_BUFFER)
                || type != tank.getTankType() || pressure != tank.getPressure()) {
            return 0L;
        }
        return tank.getSpace();
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return Math.max(getTransferSpeedFloor(), tank.getSpace() / 100L);
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        HbmStandardFluidSender.super.useUpFluid(type, pressure, amount);
        if (amount > 0L) {
            onFluidContentsChanged();
        }
    }

    @Override
    public long getProviderSpeed(FluidType type, int pressure) {
        return Math.max(getTransferSpeedFloor(), tank.getFill() / 100L);
    }

    @Override
    public HbmEnergyReceiver.ConnectionPriority getFluidPriority() {
        return mode == MODE_BUFFER
                ? HbmEnergyReceiver.ConnectionPriority.LOW
                : HbmEnergyReceiver.ConnectionPriority.NORMAL;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return !exploded && mode == MODE_BUFFER && tank.getTankType() != HbmFluids.NONE;
    }

    @Override
    protected boolean shouldUseRemotePortFluidNode(FluidType type) {
        return !exploded && mode == MODE_BUFFER && type == tank.getTankType();
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return !exploded && (mode == MODE_BUFFER || mode == MODE_OUTPUT) && tank.getTankType() == type;
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return !exploded && (mode == MODE_INPUT || mode == MODE_BUFFER) && tank.getTankType() == type;
    }

    /**
     * TileEntityMachineFluidTank reapplied its mode-0 receiver and mode-2
     * provider at every legacy server tick; FluidBarrel inherits that same
     * contract. Buffer-mode local-node recovery remains owned by the base
     * node lifecycle, while this hook keeps remote ducts recoverable on the
     * next machine tick.
     */
    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                ? state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING) : Direction.SOUTH;
        return FLUID_PORTS.get(facing);
    }

    protected long getTransferSpeedFloor() {
        return DEFAULT_TRANSFER_SPEED_FLOOR;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        if (exploded) {
            return HbmFluidSideMode.NONE;
        }
        return switch (mode) {
            case MODE_INPUT -> HbmFluidSideMode.INPUT;
            case MODE_BUFFER -> HbmFluidSideMode.BOTH;
            case MODE_OUTPUT -> HbmFluidSideMode.OUTPUT;
            default -> HbmFluidSideMode.NONE;
        };
    }

    @Override
    protected ForgeFluidHandlerAdapter createFluidHandlerAdapter(@Nullable Direction side, HbmFluidSideMode mode) {
        var live = fluidHandlerLifetime();
        return new ForgeFluidHandlerAdapter(List.of(tank), List.of(tank), getInputPressure(side),
                true, true, this::onFluidContentsChanged) {
            @Override
            protected boolean canFillNow() {
                return live.getAsBoolean() && !isRemoved() && tank.getTankType() != HbmFluids.NONE && getFluidSideMode(side).canFill();
            }

            @Override
            protected boolean canDrainNow() {
                return live.getAsBoolean() && !isRemoved() && getFluidSideMode(side).canDrain() && super.canDrainNow();
            }
        };
    }

    @Override
    public boolean canSupplyExternalInput(FluidType type, Direction side) {
        return mode == MODE_BUFFER && tank.getTankType() == type && getFluidSideMode(side).canDrain();
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        // TileEntityMachineFluidTank explicitly accepts every native connector;
        // getDemand and the Forge side adapter independently enforce transfer state.
        return true;
    }

    @Override
    public Component getDisplayName() {
        return customName != null && !customName.isBlank()
                ? Component.literal(customName)
                : Component.translatable("container.fluidtank");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FluidTankMenu(id, inventory, this);
    }

    @Override
    public boolean canReceiveLegacyButton(ServerPlayer player, int value, int id) {
        return id == CONTROL_MODE && HbmInventoryMenuHelper.stillValidBlockEntity(player, this,
                HbmInventoryMenuHelper.LEGACY_MACHINE_USE_DISTANCE_SQR);
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_MODE) {
            cycleMode();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        tank.writeToNbt(tag, TAG_LEGACY_TANK);
        tag.putInt("mode", mode);
        tag.putBoolean("exploded", exploded);
        tag.putBoolean("onFire", onFire);
    }

    @Override
    public void load(CompoundTag tag) {
        boolean clientSmallTankModel = usesSmallTankBakedModel() && level != null && level.isClientSide;
        ResourceLocation previousTexture = clientSmallTankModel ? getSmallTankAtlasTexture() : null;
        boolean previousExploded = clientSmallTankModel && exploded;
        super.load(tag);
        loadInventory(tag);
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
        if (tag.contains(TAG_LEGACY_TANK)) {
            tank.readFromNbt(tag, TAG_LEGACY_TANK);
        }
        mode = Math.max(MODE_INPUT, Math.min(MODE_NONE, tag.getInt("mode")));
        exploded = tag.getBoolean("exploded");
        onFire = tag.getBoolean("onFire");
        age = 0;
        lastComparatorPower = 0;
        invalidateFluidHandlers();
        if (clientSmallTankModel
                && (previousExploded != exploded || !previousTexture.equals(getSmallTankAtlasTexture()))) {
            refreshSmallTankModelData();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshSmallTankModelData();
    }

    @Override
    public @NotNull ModelData getModelData() {
        return ModelData.builder()
                .with(SMALL_TANK_TEXTURE_PROPERTY, getSmallTankAtlasTexture())
                .with(SMALL_TANK_EXPLODED_PROPERTY, exploded)
                .build();
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        // The legacy tank packet carried mode, damage state and tank data.
        // Mode drives the GUI/overlay; exploded drives the small-tank model.
        tag.putInt("mode", mode);
        tag.putBoolean("exploded", exploded);
        tag.putBoolean("onFire", onFire);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        boolean clientSmallTankModel = usesSmallTankBakedModel() && level != null && level.isClientSide;
        ResourceLocation previousTexture = clientSmallTankModel ? getSmallTankAtlasTexture() : null;
        boolean previousExploded = clientSmallTankModel && exploded;
        super.handleClientSyncTag(tag);
        if (tag.contains("mode")) {
            mode = Math.max(MODE_INPUT, Math.min(MODE_NONE, tag.getInt("mode")));
        }
        if (tag.contains("exploded")) {
            exploded = tag.getBoolean("exploded");
        }
        if (tag.contains("onFire")) {
            onFire = tag.getBoolean("onFire");
        }
        if (clientSmallTankModel
                && (previousExploded != exploded || !previousTexture.equals(getSmallTankAtlasTexture()))) {
            refreshSmallTankModelData();
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItemHandler = LazyOptional.of(() -> items);
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(this::getExternalItemHandler);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        externalItemHandler.invalidate();
    }

    @Override
    public void writePersistentState(CompoundTag persistent) {
        if (tank.getFill() == 0 && (!hasDamageState() || !exploded)) {
            return;
        }
        tank.writeToNbt(persistent, "tank");
        persistent.putShort("mode", (short) mode);
        if (hasDamageState()) {
            persistent.putBoolean("hasExploded", exploded);
            persistent.putBoolean("onFire", onFire);
        }
    }

    @Override
    public void readPersistentState(CompoundTag persistent) {
        tank.readFromNbt(persistent, "tank");
        mode = Math.max(MODE_INPUT, Math.min(MODE_NONE, persistent.getShort("mode")));
        exploded = hasDamageState() && persistent.getBoolean("hasExploded");
        onFire = hasDamageState() && persistent.getBoolean("onFire");
        invalidateFluidHandlers();
        refreshFluidNodeState();
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            notifyFluidNeighbors();
        }
    }

    public ItemStack createPersistentBlockDrop(Item item) {
        ItemStack stack = new ItemStack(item);
        writePersistentStateToStack(stack);
        return stack;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return (side == null ? internalItemHandler : externalItemHandler).cast();
        }
        return super.getCapability(capability, side);
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    private void refreshSmallTankModelData() {
        if (usesSmallTankBakedModel() && level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        }
    }

    public boolean usesSmallTankBakedModel() {
        return getType() == ModBlockEntities.FLUID_TANK.get();
    }

    protected void copyInventoryFrom(FluidTankBlockEntity other) {
        for (int slot = 0; slot < items.getSlots() && slot < other.items.getSlots(); slot++) {
            items.setStackInSlot(slot, other.items.getStackInSlot(slot).copy());
            other.items.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_INVENTORY)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        } else if (tag.contains(TAG_MODERN_INVENTORY)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_MODERN_INVENTORY, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
    }

    private class TankContainerAutomationItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return isAutomationSlot(slot) ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack)) {
                return stack;
            }
            return items.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (isRemoved() || slot != SLOT_LOAD_OUTPUT && slot != SLOT_UNLOAD_OUTPUT) {
                return ItemStack.EMPTY;
            }
            return items.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return isAutomationSlot(slot) ? items.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (isRemoved()) return false;
            if (slot == SLOT_LOAD_INPUT) {
                return wouldLoadFluid(stack);
            }
            if (slot == SLOT_UNLOAD_INPUT) {
                return wouldUnloadFluid(stack);
            }
            return false;
        }

        private boolean isAutomationSlot(int slot) {
            return slot == SLOT_LOAD_INPUT || slot == SLOT_LOAD_OUTPUT
                    || slot == SLOT_UNLOAD_INPUT || slot == SLOT_UNLOAD_OUTPUT;
        }

        private boolean wouldLoadFluid(ItemStack stack) {
            int content = HbmFluidContainerRegistry.getFluidContent(stack, tank.getTankType());
            return content > 0 && content <= tank.getMaxFill();
        }

        private boolean wouldUnloadFluid(ItemStack stack) {
            ItemStack full = HbmFluidContainerRegistry.getFullContainer(stack, tank.getTankType());
            return !full.isEmpty()
                    && HbmFluidContainerRegistry.getFluidContent(full, tank.getTankType()) <= tank.getMaxFill();
        }
    }

    private enum EmptyItemHandler implements IItemHandler {
        INSTANCE;

        @Override
        public int getSlots() {
            return 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
