package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.fluid.IFluidIdentifierItem;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.PyroOvenMenu;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.pollution.PollutionManager;
import com.hbm.ntm.pollution.PollutionType;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.RecipeSnapshot;
import com.hbm.ntm.recipe.PyroOvenRecipe;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.util.HbmInventoryUtil;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyUpgradeSlotSound;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PyroOvenBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, HbmStandardFluidTransceiver, com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider {
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_INPUT = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int SLOT_IDENTIFIER = 3;
    public static final int SLOT_UPGRADE_1 = 4;
    public static final int SLOT_UPGRADE_2 = 5;
    public static final int ITEM_COUNT = 6;

    private static final RecipeSnapshot<List<PyroOvenRecipe>> ORDERED_PYRO_OVEN = RecipeSnapshot.ordered(
            () -> ModRecipes.PYRO_OVEN.type().get(), Comparator.comparingInt(PyroOvenRecipe::sourceOrder)
                    .thenComparing(recipe -> recipe.getId().toString()));

    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final String TAG_PROGRESS = "prog";
    private static final String TAG_PROGRESSING = "isProgressing";
    private static final String TAG_VENTING = "isVenting";
    private static final String TAG_SMOKE = "smoke";
    private static final String TAG_LEGACY_SMOKE = "smoke0";
    private static final String TAG_LEGACY_POWER = "power";
    private static final long MAX_POWER = 10_000_000L;
    private static final int BASE_CONSUMPTION = 10_000;
    private static final int TANK_CAPACITY = 24_000;
    private static final int SMOKE_CAPACITY = 50;
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.POWER, 3,
            UpgradeType.OVERDRIVE, 3);

    private final HbmFluidTank inputTank;
    private final HbmFluidTank outputTank;
    private final HbmFluidTank smokeTank;
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_2 - SLOT_UPGRADE_1 + 1);
    private final ItemStackHandler items = new ItemStackHandler(ITEM_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot >= SLOT_UPGRADE_1 && slot <= SLOT_UPGRADE_2) {
                upgradeSlotCache.invalidate();
            }
            LegacyUpgradeSlotSound.playIfUpgrade(PyroOvenBlockEntity.this, slot, getStackInSlot(slot),
                    SLOT_UPGRADE_1, SLOT_UPGRADE_2, 0.5D, 1.0F, 1.0F);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_BATTERY, SLOT_INPUT, SLOT_IDENTIFIER, SLOT_UPGRADE_1, SLOT_UPGRADE_2 -> true;
                default -> false;
            };
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new PyroOvenExternalItemHandler(items));

    private float progress;
    private boolean progressing;
    private boolean venting;
    private int usage = BASE_CONSUMPTION;
    private int speedLevel;
    private int powerLevel;
    private int overdriveLevel;
    private ResourceLocation lastRecipeId;
    private int prevAnim;
    private int anim;
    private Object audioLoop;
    private String customName;

    public PyroOvenBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new LegacyPyroEnergyStorage(),
                new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
                new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
                new HbmFluidTank(HbmFluids.SMOKE, SMOKE_CAPACITY));
    }

    private PyroOvenBlockEntity(BlockPos pos, BlockState state, HbmEnergyStorage energy,
            HbmFluidTank inputTank, HbmFluidTank outputTank, HbmFluidTank smokeTank) {
        super(ModBlockEntities.PYRO_OVEN.get(), pos, state, energy, List.of(inputTank, outputTank, smokeTank));
        this.inputTank = inputTank;
        this.outputTank = outputTank;
        this.smokeTank = smokeTank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PyroOvenBlockEntity oven) {
        if (level.isClientSide) {
            return;
        }
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, oven);
        boolean changed = oven.tickServer(level);
        if (changed) {
            oven.setChanged();
        }
        oven.networkPackNT(50);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, PyroOvenBlockEntity oven) {
        if (!level.isClientSide) {
            return;
        }
        oven.tickClient(level, pos, state);
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmFluidTank getInputTank() {
        return inputTank;
    }

    public HbmFluidTank getOutputTank() {
        return outputTank;
    }

    public HbmFluidTank getSmokeTank() {
        return smokeTank;
    }

    public float getProgressFraction() {
        return progress;
    }

    public int getProgressPixels(int width) {
        return Math.max(0, Math.min(width, (int) (progress * width)));
    }

    public boolean isProgressing() {
        return progressing;
    }

    public boolean isVenting() {
        return venting;
    }

    public int getUsage() {
        return usage;
    }

    public int getSpeedLevel() {
        return speedLevel;
    }

    public int getPowerLevel() {
        return powerLevel;
    }

    public int getOverdriveLevel() {
        return overdriveLevel;
    }

    public int getPrevAnim() {
        return prevAnim;
    }

    public int getAnim() {
        return anim;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(inputTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(outputTank, smokeTank);
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return List.of(inputTank);
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return List.of(outputTank, smokeTank);
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type != HbmFluids.NONE && type == inputTank.getTankType();
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type != HbmFluids.NONE
                && ((type == outputTank.getTankType() && outputTank.getFill() > 0)
                || (type == smokeTank.getTankType() && smokeTank.getFill() > 0));
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityMachinePyroOven#updateEntity refreshes its process and smoke ports every server tick.
        return true;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return fluidPorts(getBlockState());
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        return energyPorts(getBlockState());
    }

    @Override
    protected boolean shouldRefreshEnergyPortSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected Iterable<FluidPort> getNetworkFluidPorts(FluidType type) {
        if (type == HbmFluids.SMOKE) {
            return smokePorts(getBlockState());
        }
        return fluidPorts(getBlockState());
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
        onFluidContentsChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        tag.putLong(TAG_LEGACY_POWER, getPower());
        tag.putFloat(TAG_PROGRESS, progress);
        inputTank.writeToNbt(tag, "t0");
        outputTank.writeToNbt(tag, "t1");
        smokeTank.writeToNbt(tag, TAG_SMOKE);
        smokeTank.writeToNbt(tag, TAG_LEGACY_SMOKE);

    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadInventory(tag);
        upgradeSlotCache.invalidate();
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
        if (tag.contains(TAG_LEGACY_POWER)) {
            setPower(tag.getLong(TAG_LEGACY_POWER));
        }
        progress = tag.getFloat(TAG_PROGRESS);
        if (hasTankTag(tag, "t0")) {
            inputTank.readFromNbt(tag, "t0");
        }
        if (hasTankTag(tag, "t1")) {
            outputTank.readFromNbt(tag, "t1");
        }
        if (tag.contains(TAG_SMOKE)) {
            smokeTank.readFromNbt(tag, TAG_SMOKE);
        } else if (tag.contains(TAG_LEGACY_SMOKE)) {
            smokeTank.readFromNbt(tag, TAG_LEGACY_SMOKE);
        }
        usage = BASE_CONSUMPTION;
        speedLevel = 0;
        powerLevel = 0;
        overdriveLevel = 0;
        lastRecipeId = null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putBoolean(TAG_PROGRESSING, progressing);
        tag.putBoolean(TAG_VENTING, venting);
        // TileEntityMachinePyroOven#serialize appends the live float progress
        // after its two visual gates.  It is needed immediately when a client
        // starts tracking this block, while the parent already supplies the
        // energy and both tanks.
        tag.putFloat(TAG_PROGRESS, progress);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        progressing = tag.getBoolean(TAG_PROGRESSING);
        venting = tag.getBoolean(TAG_VENTING);
        if (tag.contains(TAG_PROGRESS, Tag.TAG_FLOAT)) {
            progress = Math.max(0.0F, tag.getFloat(TAG_PROGRESS));
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMachinePyroOven#serialize: MachinePolluting inherits MachineBase/LoadedBase.
        writeLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.write(data, inputTank);
        LegacyFluidTankPacket.write(data, outputTank);
        data.writeLong(energy.getPower());
        data.writeBoolean(venting);
        data.writeBoolean(progressing);
        data.writeFloat(progress);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.read(data, inputTank);
        LegacyFluidTankPacket.read(data, outputTank);
        energy.setPower(data.readLong());
        venting = data.readBoolean();
        progressing = data.readBoolean();
        progress = data.readFloat();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.machinePyroOven");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PyroOvenMenu(containerId, inventory, this);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? itemHandler.cast() : externalItemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> items);
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new PyroOvenExternalItemHandler(items));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        externalItemHandler.invalidate();
    }

    private boolean tickServer(Level level) {
        boolean changed = false;
        long oldPower = energy.getPower();
        int oldInputFill = inputTank.getFill();
        int oldOutputFill = outputTank.getFill();
        int oldSmokeFill = smokeTank.getFill();
        boolean oldProgressing = progressing;
        boolean oldVenting = venting;

        HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(SLOT_BATTERY), energy, energy.getReceiverSpeed());
        changed |= oldPower != energy.getPower();
        changed |= setInputTankTypeFromIdentifier();
        changed |= updateUpgrades();
        if (smokeTank.getFill() > 0) {
            com.hbm.ntm.fluid.HbmFluidUtil.tryProvideToPorts(level, worldPosition, smokePorts(getBlockState()),
                    smokeTank.getTankType(), smokeTank.getPressure(), this);
        }

        progressing = false;
        venting = false;
        PyroOvenRecipe recipe = getMatchingRecipe(level);
        if (canProcess(recipe)) {
            progressing = true;
            energy.setPower(energy.getPower() - usage);
            int effectiveDuration = effectiveDuration(recipe);
            progress += 1.0F / effectiveDuration;
            if (progress >= 1.0F) {
                finishRecipe(recipe);
                progress = 0.0F;
            }
            polluteSoot(level);
            changed = true;
        } else if (progress != 0.0F) {
            progress = 0.0F;
            changed = true;
        }

        if (outputTank.getTankType() != HbmFluids.NONE && outputTank.getFill() > 0) {
            tryProvideFluidToPorts(outputTank.getTankType(), outputTank.getPressure(), this);
        }
        changed |= oldInputFill != inputTank.getFill()
                || oldOutputFill != outputTank.getFill()
                || oldSmokeFill != smokeTank.getFill()
                || oldProgressing != progressing
                || oldVenting != venting
                || oldPower != energy.getPower();
        return changed;
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_INVENTORY)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
    }

    private void tickClient(Level level, BlockPos pos, BlockState state) {
        prevAnim = anim;
        boolean skipAnimation = LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos);
        Direction dir = legacyFacing(state);
        Direction rot = dir.getCounterClockWise();
        if (progressing) {
            if (!skipAnimation) {
                anim++;
                spawnOperatingClouds(level, pos, dir, rot);
            }
            audioLoop = LegacyMachineAudioBridge.updateLoop(audioLoop, this, "hbm:block.pyroOperate",
                    true, Double.POSITIVE_INFINITY, 15.0F, getVolume(1.0F), 1.0F, 0.0D, 0.0D, 0.0D);
        } else {
            audioLoop = LegacyMachineAudioBridge.updateLoop(audioLoop, this, "hbm:block.pyroOperate",
                    false, Double.POSITIVE_INFINITY, 15.0F, getVolume(1.0F), 1.0F, 0.0D, 0.0D, 0.0D);
        }
        if (venting && !skipAnimation && level.getGameTime() % 2L == 0L) {
            ParticleUtil.spawnPyroOvenVentSmoke(level, pos, rot);
        }
    }

    private boolean setInputTankTypeFromIdentifier() {
        ItemStack stack = items.getStackInSlot(SLOT_IDENTIFIER);
        if (!(stack.getItem() instanceof IFluidIdentifierItem identifier)) {
            return false;
        }
        FluidType selected = identifier.getIdentifiedFluid(level, worldPosition, stack);
        if (selected == null || selected == inputTank.getTankType()) {
            return false;
        }
        inputTank.setTankType(selected);
        onFluidContentsChanged();
        return true;
    }

    private boolean updateUpgrades() {
        int oldUsage = usage;
        int oldSpeed = speedLevel;
        int oldPower = powerLevel;
        int oldOverdrive = overdriveLevel;
        LegacyMachineUpgradeManager.Levels levels =
                upgradeSlotCache.get(items, SLOT_UPGRADE_1, SLOT_UPGRADE_2, VALID_UPGRADES);
        speedLevel = Math.min(levels.getLevel(UpgradeType.SPEED), 3);
        powerLevel = Math.min(levels.getLevel(UpgradeType.POWER), 3);
        overdriveLevel = Math.min(levels.getLevel(UpgradeType.OVERDRIVE), 3);
        usage = getConsumption(speedLevel + overdriveLevel * 2, powerLevel);
        return oldUsage != usage || oldSpeed != speedLevel || oldPower != powerLevel || oldOverdrive != overdriveLevel;
    }

    private void polluteSoot(Level level) {
        venting = SmokeExhaustPollution.polluteBuffered(level, worldPosition, smokeTank,
                PollutionType.SOOT, PollutionManager.SOOT_PER_SECOND, false);
    }

    private static int getConsumption(int speed, int powerSaving) {
        return (int) (BASE_CONSUMPTION * Math.pow(speed + 1, 2)) / (powerSaving + 1);
    }

    @Nullable
    private PyroOvenRecipe getMatchingRecipe(Level level) {
        if (lastRecipeId != null) {
            PyroOvenRecipe last = level.getRecipeManager().byKey(lastRecipeId)
                    .filter(PyroOvenRecipe.class::isInstance)
                    .map(PyroOvenRecipe.class::cast)
                    .orElse(null);
            if (last != null && doesRecipeMatch(last)) {
                return last;
            }
        }
        SimpleContainer container = new SimpleContainer(items.getStackInSlot(SLOT_INPUT));
        for (PyroOvenRecipe recipe : ORDERED_PYRO_OVEN.get(level.getRecipeManager())) {
            if (recipe.matches(container, level) && doesRecipeMatch(recipe)) {
                lastRecipeId = recipe.getId();
                return recipe;
            }
        }
        lastRecipeId = null;
        return null;
    }

    private boolean doesRecipeMatch(PyroOvenRecipe recipe) {
        ItemStack item = items.getStackInSlot(SLOT_INPUT);
        if (recipe.inputItem().isPresent()) {
            if (item.isEmpty() || !recipe.inputItem().get().test(item)) {
                return false;
            }
        } else if (!item.isEmpty()) {
            return false;
        }
        return recipe.inputFluid().map(fluid -> inputTank.getTankType() == fluid.type()).orElse(true);
    }

    private boolean canProcess(@Nullable PyroOvenRecipe recipe) {
        // The legacy eligibility check excludes overdrive; the work debit includes it.
        if (recipe == null || energy.getPower() < getConsumption(speedLevel, powerLevel)) {
            return false;
        }
        if (recipe.inputFluid().isPresent()) {
            HbmFluidStack input = recipe.inputFluid().get();
            if (inputTank.getTankType() != input.type()
                    || inputTank.getPressure() != input.pressure()
                    || inputTank.getFill() < input.amount()) {
                return false;
            }
        }
        if (recipe.inputItem().isPresent()) {
            HbmIngredient input = recipe.inputItem().get();
            if (!input.test(items.getStackInSlot(SLOT_INPUT))) {
                return false;
            }
        }
        if (recipe.outputFluid().isPresent()) {
            HbmFluidStack output = recipe.outputFluid().get();
            if (!canAcceptOutputFluid(output)) {
                return false;
            }
        }
        return canFitOutputs(recipe);
    }

    private boolean canAcceptOutputFluid(HbmFluidStack output) {
        if (output.isEmpty()) {
            return true;
        }
        return output.amount() <= outputTank.getSpace() && (outputTank.getFill() == 0
                || (outputTank.getTankType() == output.type() && outputTank.getPressure() == output.pressure()));
    }

    private int effectiveDuration(PyroOvenRecipe recipe) {
        int speedDuration = recipe.duration() - speedLevel * (recipe.duration() / 4);
        return Math.max(speedDuration / (overdriveLevel * 2 + 1), 1);
    }

    private void finishRecipe(PyroOvenRecipe recipe) {
        List<ItemStack> inputRemainders = inputRemainders(recipe);
        recipe.outputItem().map(output -> output.collapse(level.random)).ifPresent(this::addOutput);
        recipe.outputFluid().ifPresent(this::addOutputFluid);
        recipe.inputItem().ifPresent(input -> HbmInventoryUtil.consumeMatchedInput(items, SLOT_INPUT, input.count()));
        inputRemainders.forEach(this::addOutput);
        recipe.inputFluid().ifPresent(input -> inputTank.drain(input.amount(), false));
        onFluidContentsChanged();
    }

    private void addOutputFluid(HbmFluidStack output) {
        if (output.isEmpty()) {
            return;
        }
        if (outputTank.getTankType() != output.type() || outputTank.getPressure() != output.pressure()) {
            outputTank.conform(new HbmFluidStack(output.type(), 0, output.pressure()));
        }
        outputTank.setFill(outputTank.getFill() + output.amount());
    }

    private List<ItemStack> inputRemainders(PyroOvenRecipe recipe) {
        return recipe.inputItem().map(input -> input.remainingItems(items.getStackInSlot(SLOT_INPUT)))
                .orElseGet(List::of);
    }

    private boolean canFitOutputs(PyroOvenRecipe recipe) {
        List<ItemStack> returns = inputRemainders(recipe);
        if (recipe.outputItem().isEmpty()) {
            return HbmInventoryUtil.canFitLegacyOutput(items, SLOT_OUTPUT, returns);
        }
        return HbmInventoryUtil.canFitLegacyProduct(items, SLOT_OUTPUT, recipe.outputItem().get(), returns);
    }

    private void addOutput(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        HbmInventoryUtil.addLegacyOutput(items, SLOT_OUTPUT, stack);
    }

    private static final class LegacyPyroEnergyStorage extends HbmEnergyStorage {
        private long rawPower;

        private LegacyPyroEnergyStorage() {
            super(MAX_POWER, MAX_POWER, 0L);
        }

        @Override
        public long getPower() {
            return rawPower;
        }

        @Override
        public void setPower(long power) {
            rawPower = power;
        }

        @Override
        public CompoundTag serializeNBT() {
            CompoundTag tag = new CompoundTag();
            tag.putLong(DEFAULT_POWER_TAG, rawPower);
            return tag;
        }
    }

    private static List<FluidPort> fluidPorts(BlockState state) {
        Direction dir = legacyFacing(state);
        // Match MachinePyroOven's actual proxies and the old getRotation(DOWN) ports.
        Direction rot = dir.getCounterClockWise();
        List<FluidPort> ports = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            ports.add(FluidPort.of(dir.getStepX() * i + rot.getStepX() * 3, 0,
                    dir.getStepZ() * i + rot.getStepZ() * 3, rot));
        }
        return ports;
    }

    private static List<EnergyPort> energyPorts(BlockState state) {
        Direction dir = legacyFacing(state);
        Direction rot = dir.getCounterClockWise();
        List<EnergyPort> ports = new ArrayList<>();
        for (int i = -2; i <= 2; i++) {
            ports.add(EnergyPort.of(dir.getStepX() * i + rot.getStepX() * 3, 0,
                    dir.getStepZ() * i + rot.getStepZ() * 3, rot));
        }
        return ports;
    }

    private static List<FluidPort> smokePorts(BlockState state) {
        Direction rot = legacyFacing(state).getCounterClockWise();
        return List.of(FluidPort.of(-rot.getStepX(), 3, -rot.getStepZ(), Direction.UP));
    }

    private static Direction legacyFacing(BlockState state) {
        return state.hasProperty(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                ? state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private static void spawnOperatingClouds(Level level, BlockPos pos, Direction dir, Direction rot) {
        ParticleUtil.spawnPyroOvenOperatingClouds(level, pos, dir, rot);
    }

    private final class PyroOvenExternalItemHandler implements IItemHandler {
        private final IItemHandlerModifiable items;

        private PyroOvenExternalItemHandler(IItemHandlerModifiable items) {
            this.items = items;
        }

        @Override
        public int getSlots() {
            return 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? items.getStackInSlot(SLOT_INPUT)
                    : slot == 1 ? items.getStackInSlot(SLOT_OUTPUT)
                    : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isLoaded() || slot != 0 || stack.isEmpty() || !items.isItemValid(SLOT_INPUT, stack)) {
                return stack;
            }
            return items.insertItem(SLOT_INPUT, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!isLoaded() || slot != 1 || amount <= 0) {
                return ItemStack.EMPTY;
            }
            return items.extractItem(SLOT_OUTPUT, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? items.getSlotLimit(SLOT_INPUT)
                    : slot == 1 ? items.getSlotLimit(SLOT_OUTPUT)
                    : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isLoaded() && slot == 0 && items.isItemValid(SLOT_INPUT, stack);
        }
    }

    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }
}
