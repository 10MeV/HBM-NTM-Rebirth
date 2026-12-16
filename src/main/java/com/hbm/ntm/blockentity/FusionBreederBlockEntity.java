package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.fluid.IFluidIdentifierItem;
import com.hbm.ntm.api.tile.InfoProviderEC;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fusion.FusionPowerReceiver;
import com.hbm.ntm.menu.FusionBreederMenu;
import com.hbm.ntm.recipe.FusionFluidBreederRecipe;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.OutgasserRecipe;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.uninos.networkproviders.PlasmaNetwork;
import com.hbm.ntm.uninos.networkproviders.PlasmaNode;
import com.hbm.ntm.uninos.networkproviders.PlasmaNodespace;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FusionBreederBlockEntity extends HbmFluidNetworkBlockEntity
        implements MenuProvider, HbmStandardFluidTransceiver, FusionPowerReceiver, InfoProviderEC {
    public static final int SLOT_FLUID_ID = 0;
    public static final int SLOT_INPUT = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int SLOT_COUNT = 3;
    public static final int TANK_CAPACITY = 16_000;
    public static final double CAPACITY = 10_000.0D;
    private static final String TAG_NEUTRON_ENERGY_SYNC = "neutronEnergySync";
    private static final String TAG_PROGRESS = "progress";
    private static final Comparator<OutgasserRecipe> SOLID_ORDER = Comparator.comparingInt(OutgasserRecipe::sourceOrder)
            .thenComparing(recipe -> recipe.getId().toString());
    private static final Comparator<FusionFluidBreederRecipe> LIQUID_ORDER =
            Comparator.comparingInt(FusionFluidBreederRecipe::sourceOrder).thenComparing(recipe -> recipe.getId().toString());

    private final HbmFluidTank inputTank;
    private final HbmFluidTank outputTank;
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_FLUID_ID -> stack.getItem() instanceof IFluidIdentifierItem;
                case SLOT_INPUT -> level == null || hasFusionSolidRecipe(stack);
                default -> false;
            };
        }
    };
    private final LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> new AccessibleItemHandler());
    private PlasmaNode plasmaNode;
    private Direction cachedPortFacing;
    private List<FluidPort> fluidPorts;
    private double neutronEnergy;
    private double neutronEnergySync;
    private double progress;

    public FusionBreederBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
                new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY));
    }

    private FusionBreederBlockEntity(BlockPos pos, BlockState state, HbmFluidTank inputTank,
            HbmFluidTank outputTank) {
        super(ModBlockEntities.FUSION_BREEDER.get(), pos, state, List.of(inputTank, outputTank));
        this.inputTank = inputTank;
        this.outputTank = outputTank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FusionBreederBlockEntity breeder) {
        boolean changed = breeder.updateIdentifierTankType();
        breeder.tickServer(level);
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, breeder);
        breeder.networkPackNT(25);
        if (changed) {
            breeder.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() { return items; }
    public HbmFluidTank getInputTank() { return inputTank; }
    public HbmFluidTank getOutputTank() { return outputTank; }
    public double getNeutronEnergySync() { return displayedNeutronEnergy(); }
    public double getProgress() { return progress; }
    public List<ItemStack> getDrops() { return HbmInventoryMenuHelper.clearToDrops(items); }

    @Override
    public boolean receivesFusionPower() {
        return false;
    }

    @Override
    public void receiveFusionPower(long fusionPower, double neutronPower, float r, float g, float b) {
        neutronEnergy = neutronPower;
        doProgress();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.fusionBreeder");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new FusionBreederMenu(containerId, inventory, this);
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(inputTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(outputTank);
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return getReceivingTanks();
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return getSendingTanks();
    }

    @Override
    public boolean supportsFluidSettingsCopy() {
        return false;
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
    protected Iterable<FluidPort> getFluidPorts() {
        Direction facing = facing();
        if (facing == cachedPortFacing) {
            return fluidPorts;
        }
        Direction rot = facing.getClockWise();
        fluidPorts = List.of(
                FluidPort.of(facing.getStepX() * 3, 2, facing.getStepZ() * 3, facing),
                FluidPort.of(rot.getStepX() * 2, 0, rot.getStepZ() * 2, rot),
                FluidPort.of(-rot.getStepX() * 2, 0, -rot.getStepZ() * 2, rot.getOpposite()),
                FluidPort.of(facing.getStepX() + rot.getStepX() * 2, 0,
                        facing.getStepZ() + rot.getStepZ() * 2, rot),
                FluidPort.of(facing.getStepX() - rot.getStepX() * 2, 0,
                        facing.getStepZ() - rot.getStepZ() * 2, rot.getOpposite()));
        cachedPortFacing = facing;
        return fluidPorts;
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
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == inputTank.getTankType() && type != HbmFluids.NONE;
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type == outputTank.getTankType() && outputTank.getFill() > 0;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityFusionBreeder#updateEntity retried its five remote Fluid
        // Mk2 input/output ports on every server tick.
        return true;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-2, 0, -2), worldPosition.offset(3, 4, 3));
        }
        return cachedRenderBounds;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, "items", items);
        tag.putDouble(TAG_PROGRESS, progress);
        inputTank.writeToNbt(tag, "t0");
        outputTank.writeToNbt(tag, "t1");
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, "items", items);
        progress = tag.getDouble(TAG_PROGRESS);
        if (hasTankTag(tag, "t0")) {
            inputTank.readFromNbt(tag, "t0");
        }
        if (hasTankTag(tag, "t1")) {
            outputTank.readFromNbt(tag, "t1");
        }
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putDouble(TAG_NEUTRON_ENERGY_SYNC, neutronEnergySync);
        tag.putDouble(TAG_PROGRESS, progress);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains(TAG_NEUTRON_ENERGY_SYNC)) {
            neutronEnergy = tag.getDouble(TAG_NEUTRON_ENERGY_SYNC);
        }
        if (tag.contains(TAG_PROGRESS)) {
            progress = tag.getDouble(TAG_PROGRESS);
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        data.writeDouble(neutronEnergySync);
        data.writeDouble(progress);
        writeTank(data, inputTank);
        writeTank(data, outputTank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        neutronEnergy = data.readDouble();
        progress = data.readDouble();
        readTank(data, inputTank);
        readTank(data, outputTank);
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        data.putBoolean(CompatEnergyControl.B_ACTIVE, displayedNeutronEnergy() > 0.0D && (canProcessSolid() || canProcessLiquid()));
        data.putDouble(CompatEnergyControl.D_NEUTRON_FLUX, displayedNeutronEnergy());
        data.putInt(CompatEnergyControl.I_PROGRESS, (int) Math.round(progress * 100.0D / CAPACITY));
        data.putDouble(CompatEnergyControl.D_FUSION_PROGRESS_RAW, progress / CAPACITY);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_FUSION_INPUT, inputTank);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_FUSION_OUTPUT, outputTank);
        putItemInfo(data, items.getStackInSlot(SLOT_INPUT),
                CompatEnergyControl.S_FUSION_INPUT_ITEM, CompatEnergyControl.I_FUSION_INPUT_COUNT);
        putItemInfo(data, items.getStackInSlot(SLOT_OUTPUT),
                CompatEnergyControl.S_FUSION_OUTPUT_ITEM, CompatEnergyControl.I_FUSION_OUTPUT_COUNT);
    }

    private static void putItemInfo(CompoundTag data, ItemStack stack, String nameKey, String countKey) {
        data.putString(nameKey, stack.isEmpty() ? "" : stack.getDescriptionId());
        data.putInt(countKey, stack.isEmpty() ? 0 : stack.getCount());
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    @Override
    public void setRemoved() {
        destroyNode();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
    }

    private void destroyNode() {
        if (level != null && !level.isClientSide && plasmaNode != null) {
            PlasmaNodespace.destroyNode(level, plasmaNode);
        }
        plasmaNode = null;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private void tickServer(Level level) {
        if (!canProcessSolid() && !canProcessLiquid() && progress != 0.0D) {
            progress = 0.0D;
            level.blockEntityChanged(worldPosition);
        }
        neutronEnergySync = neutronEnergy;
        ensureNode(level);
        if (inputTank.getTankType() != HbmFluids.NONE) {
            refreshTrackedReceiverFluidPorts(inputTank, this);
        }
        if (outputTank.getFill() > 0) {
            tryProvideFluidToPorts(outputTank.getTankType(), outputTank.getPressure(), this);
        }
        neutronEnergy = 0.0D;
    }

    private boolean updateIdentifierTankType() {
        return setFluidTankTypeFromIdentifierSlotReport(items, SLOT_FLUID_ID, SLOT_FLUID_ID, inputTank,
                0, false).changed();
    }

    private void ensureNode(Level level) {
        if (plasmaNode == null || plasmaNode.isExpired()) {
            Direction direction = facing().getOpposite();
            BlockPos nodePos = worldPosition.relative(direction, 2).above(2);
            PlasmaNode existing = PlasmaNodespace.getNode(level, nodePos);
            plasmaNode = existing == null
                    ? PlasmaNodespace.createNode(level, new PlasmaNode(nodePos, Set.of(direction)))
                    : existing;
        }
        PlasmaNetwork net = plasmaNode.getPlasmaNet();
        if (net != null) {
            net.addReceiver(this);
        }
    }

    private void doProgress() {
        if (level == null || level.isClientSide) {
            return;
        }
        double previousProgress = progress;
        if (canProcessSolid() || canProcessLiquid()) {
            progress += neutronEnergy;
            if (progress > CAPACITY) {
                if (!processSolid()) {
                    processLiquid();
                }
                progress = 0.0D;
                setChanged();
                return;
            }
        } else {
            progress = 0.0D;
        }
        if (previousProgress != progress) {
            // Partial progress is persistent but does not change the inventory or comparator output.
            level.blockEntityChanged(worldPosition);
        }
    }

    private double displayedNeutronEnergy() {
        return level != null && level.isClientSide ? neutronEnergy : neutronEnergySync;
    }

    private boolean canProcessSolid() {
        return canProcessSpecialMeteoriteSword() || findSolidRecipe() != null;
    }

    private boolean processSolid() {
        if (canProcessSpecialMeteoriteSword()) {
            return processSpecialMeteoriteSword();
        }
        OutgasserRecipe recipe = findSolidRecipe();
        if (recipe == null) {
            return false;
        }
        items.extractItem(SLOT_INPUT, 1, false);
        recipe.fluidOutput().ifPresent(output -> outputTank.setFill(outputTank.getFill() + output.amount()));
        recipe.solidOutput().ifPresent(this::mergeOutput);
        return true;
    }

    @Nullable
    private OutgasserRecipe findSolidRecipe() {
        ItemStack input = items.getStackInSlot(SLOT_INPUT);
        if (input.isEmpty() || level == null) {
            return null;
        }
        for (OutgasserRecipe recipe : sortedOutgasserRecipes()) {
            if (!recipe.matchesFusionBreeder(input)) {
                continue;
            }
            if (recipe.fluidOutput().isPresent() && !canFitOutputFluid(recipe.fluidOutput().get())) {
                continue;
            }
            if (canFitOutputItem(recipe)) {
                return recipe;
            }
        }
        return null;
    }

    private boolean hasFusionSolidRecipe(ItemStack input) {
        if (input.isEmpty() || level == null) {
            return false;
        }
        for (OutgasserRecipe recipe : sortedOutgasserRecipes()) {
            if (recipe.matchesFusionBreeder(input)) {
                return true;
            }
        }
        return false;
    }

    private List<OutgasserRecipe> sortedOutgasserRecipes() {
        return inSourceOrder(level.getRecipeManager().getAllRecipesFor(ModRecipes.OUTGASSER.type().get()), SOLID_ORDER);
    }

    // Use a fresh snapshot for reloads. Keep early matches cheap and only copy when sorting is necessary.
    private static <T> List<T> inSourceOrder(List<T> recipes, Comparator<T> order) {
        for (int i = 1; i < recipes.size(); i++) {
            if (order.compare(recipes.get(i - 1), recipes.get(i)) > 0) {
                List<T> sorted = new ArrayList<>(recipes);
                sorted.sort(order);
                return sorted;
            }
        }
        return recipes;
    }

    private boolean canProcessSpecialMeteoriteSword() {
        return isSpecialMeteoriteSwordInput(items.getStackInSlot(SLOT_INPUT))
                && items.getStackInSlot(SLOT_OUTPUT).isEmpty()
                && ModItems.legacyItem("meteorite_sword_fused") != null;
    }

    private static boolean isSpecialMeteoriteSwordInput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        var sword = ModItems.legacyItem("meteorite_sword_irradiated");
        return sword != null && stack.is(sword.get());
    }

    private boolean processSpecialMeteoriteSword() {
        return java.util.Optional.ofNullable(ModItems.legacyItem("meteorite_sword_fused"))
                .map(item -> {
                    items.extractItem(SLOT_INPUT, 1, false);
                    items.setStackInSlot(SLOT_OUTPUT, new ItemStack(item.get()));
                    return true;
                })
                .orElse(false);
    }

    private boolean canProcessLiquid() {
        return findLiquidRecipe() != null;
    }

    private boolean processLiquid() {
        FusionFluidBreederRecipe recipe = findLiquidRecipe();
        if (recipe == null) {
            return false;
        }
        inputTank.setFill(inputTank.getFill() - recipe.input().amount());
        outputTank.setFill(outputTank.getFill() + recipe.output().amount());
        return true;
    }

    @Nullable
    private FusionFluidBreederRecipe findLiquidRecipe() {
        if (level == null || inputTank.isEmpty()) {
            return null;
        }
        var recipes = level.getRecipeManager().getAllRecipesFor(ModRecipes.FUSION_FLUID_BREEDER.type().get());
        for (FusionFluidBreederRecipe recipe : inSourceOrder(recipes, LIQUID_ORDER)) {
            if (recipe.matches(inputTank.getTankType(), inputTank.getFill()) && canFitOutputFluid(recipe.output())) {
                return recipe;
            }
        }
        return null;
    }

    private boolean canFitOutputFluid(HbmFluidStack output) {
        if (outputTank.getTankType() != output.type()) {
            if (outputTank.getFill() > 0) {
                return false;
            }
            outputTank.setTankType(output.type());
            outputTank.withPressure(output.pressure());
        } else if (outputTank.getFill() == 0 && outputTank.getPressure() != output.pressure()) {
            outputTank.withPressure(output.pressure());
        }
        return outputTank.getFill() + output.amount() <= outputTank.getMaxFill();
    }

    private boolean canFitOutputItem(OutgasserRecipe recipe) {
        ItemStack existing = items.getStackInSlot(SLOT_OUTPUT);
        // solidOutput() copies the stack, which is unnecessary until the slot is occupied.
        if (existing.isEmpty()) {
            return true;
        }
        ItemStack output = recipe.solidOutput().orElse(null);
        return output == null || (sameLegacyOutputItem(existing, output)
                && existing.getCount() + output.getCount() <= existing.getMaxStackSize());
    }

    private void mergeOutput(ItemStack output) {
        ItemStack existing = items.getStackInSlot(SLOT_OUTPUT);
        if (existing.isEmpty()) {
            items.setStackInSlot(SLOT_OUTPUT, output.copy());
        } else if (sameLegacyOutputItem(existing, output)) {
            existing.grow(output.getCount());
            items.setStackInSlot(SLOT_OUTPUT, existing);
        }
    }

    private static boolean sameLegacyOutputItem(ItemStack existing, ItemStack output) {
        return existing.is(output.getItem()) && existing.getDamageValue() == output.getDamageValue();
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private final class AccessibleItemHandler implements IItemHandler {
        @Override public int getSlots() { return 2; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
        }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int mapped = map(slot);
            return isLoaded() && mapped == SLOT_INPUT ? items.insertItem(mapped, stack, simulate) : stack;
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = map(slot);
            return isLoaded() && mapped == SLOT_OUTPUT ? items.extractItem(mapped, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? 0 : items.getSlotLimit(mapped);
        }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int mapped = map(slot);
            return isLoaded() && mapped == SLOT_INPUT && items.isItemValid(mapped, stack);
        }

        private int map(int slot) {
            return switch (slot) {
                case 0 -> SLOT_INPUT;
                case 1 -> SLOT_OUTPUT;
                default -> -1;
            };
        }
    }

    private static void writeTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, tank);
    }

    private static void readTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, tank);
    }
}
