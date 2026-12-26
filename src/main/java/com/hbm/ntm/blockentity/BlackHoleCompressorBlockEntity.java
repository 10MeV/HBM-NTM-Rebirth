package com.hbm.ntm.blockentity;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORFunctionException;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.block.BlackHoleCompressorBlock;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmLoadedEnergy;
import com.hbm.ntm.menu.BlackHoleCompressorMenu;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import com.hbm.ntm.recipe.BlackHoleCompressorRecipe;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmInventoryUtil;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** Fixed machine; one physical store shared by its four explicitly modelled couplings. */
public final class BlackHoleCompressorBlockEntity extends HbmEnergyNetworkBlockEntity
        implements HbmEnergyReceiver, MenuProvider, LegacyProxyDelegateProvider, RORValueProvider, RORInteractive {
    public static final int FIRST_INPUT_SLOT = 0;
    public static final int SECOND_INPUT_SLOT = 1;
    public static final int PARTICLE_SLOT = 2;
    public static final int FIRST_OUTPUT_SLOT = 3;
    public static final int SECOND_OUTPUT_SLOT = 4;
    // Keep the five original slot IDs visible to the ports. Only the menu exposes the battery.
    private static final int AUTOMATION_SLOTS = SECOND_OUTPUT_SLOT + 1;
    public static final int BATTERY_SLOT = AUTOMATION_SLOTS;
    public static final int INVENTORY_SIZE = BATTERY_SLOT + 1;
    public static final int INPUT_CAPACITY = 16_384;
    public static final long ENERGY_CAPACITY = 256_000_000_000L;
    public static final int BLACK_HOLE_LIFETIME_TICKS = 86 * 20;
    public static final int DOUBLING_TICKS = 4 * 20;
    public static final int LAST_STAGE = (BLACK_HOLE_LIFETIME_TICKS - 1) / DOUBLING_TICKS;
    public static final int TICK_MILLIS = 50;
    private static final long INITIAL_POWER = 100_000L;
    private static final int PULSE_LENGTH = 2;

    private final ItemStackHandler items = new ItemStackHandler(INVENTORY_SIZE) {
        @Override public int getSlotLimit(int slot) {
            if (slot == BATTERY_SLOT) return 1;
            return slot < PARTICLE_SLOT ? INPUT_CAPACITY : super.getSlotLimit(slot);
        }
        @Override protected int getStackLimit(int slot, ItemStack stack) {
            return slot < PARTICLE_SLOT ? INPUT_CAPACITY : super.getStackLimit(slot, stack);
        }
        @Override public CompoundTag serializeNBT() {
            CompoundTag tag = new CompoundTag();
            ListTag slots = new ListTag();
            for (int i = 0; i < INVENTORY_SIZE; i++) {
                ItemStack stack = getStackInSlot(i);
                if (stack.isEmpty()) continue;
                CompoundTag entry = stack.copyWithCount(1).save(new CompoundTag());
                entry.putInt("Slot", i);
                entry.putInt("StoredCount", stack.getCount());
                slots.add(entry);
            }
            tag.putInt("Size", INVENTORY_SIZE);
            tag.put("Items", slots);
            return tag;
        }
        @Override public void deserializeNBT(CompoundTag tag) {
            for (int i = 0; i < INVENTORY_SIZE; i++) stacks.set(i, ItemStack.EMPTY);
            ListTag slots = tag.getList("Items", Tag.TAG_COMPOUND);
            for (int i = 0; i < slots.size(); i++) {
                CompoundTag entry = slots.getCompound(i);
                int slot = entry.getInt("Slot");
                if (slot < 0 || slot >= INVENTORY_SIZE) continue;
                ItemStack stack = ItemStack.of(entry);
                if (stack.isEmpty()) continue;
                int count = entry.contains("StoredCount", Tag.TAG_INT) ? entry.getInt("StoredCount") : stack.getCount();
                stack.setCount(Math.max(0, Math.min(getSlotLimit(slot), count)));
                stacks.set(slot, stack);
            }
        }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.isEmpty()) return false;
            if (slot == PARTICLE_SLOT) return stack.is(ModItems.PARTICLE_DIGAMMA.get());
            if (slot == BATTERY_SLOT) return HbmInventoryMenuHelper.isLegacyBatteryItem(stack);
            return (slot == FIRST_INPUT_SLOT || slot == SECOND_INPUT_SLOT) && acceptsRawMaterial(stack);
        }
        @Override protected void onContentsChanged(int slot) {
            candidate = null;
            nextSearch = 0;
            if (level != null && !level.isClientSide) setChanged();
        }
    };
    private final Map<BlockPos, UniversalPort> ports = new LinkedHashMap<>();
    private List<HbmEnergyUtil.EnergyPort> energyPorts = List.of();
    @Nullable private BlockState portState;
    private boolean capabilitiesAvailable = true;
    private boolean chunkUnavailable;
    private long capabilityGeneration;
    private boolean active;
    private boolean working;
    private int ageTicks;
    private int pulseTicks;
    private long progressMillis;
    private long processMillis;
    private int lockedStage;
    private double lockedSpeed = 1;
    private List<ItemStack> batchOutputs = List.of();
    private boolean redstoneWasHigh;
    private boolean redstoneInitialized;
    private int queuedPulses;
    private long animationMillis;
    private long clientSampleTime;
    private long lastTick = Long.MIN_VALUE;
    private long nextSync;
    private long lastSyncedPower = Long.MIN_VALUE;
    @Nullable private BlackHoleCompressorRecipe candidate;
    private long nextSearch;
    private boolean urgentSync;
    private boolean inputExtractionEnabled;
    private boolean enabled = true;
    private boolean batchEnabled = true;
    private boolean restartSignal;
    private boolean restartPending;
    private final RORDispatcher radio = RORDispatcher.builder()
            .value("blackhole", () -> active ? "1" : "0")
            .value("remainingms", () -> Long.toString(getRemainingMillis()))
            .value("stage", () -> Integer.toString(active ? ageTicks / DOUBLING_TICKS : 0))
            .value("power", () -> Long.toString(getPower()))
            .value("hepersecond", () -> Long.toString(getPowerRequirement() * 20L))
            .value("compressing", () -> batchOutputs.isEmpty() ? "0" : "1")
            .value("progressms", () -> Long.toString(progressMillis))
            .value("durationms", () -> Long.toString(processMillis))
            .value("batchstage", () -> Integer.toString(batchOutputs.isEmpty() ? 0 : lockedStage))
            .value("upperinput", () -> Integer.toString(getInputCount(FIRST_INPUT_SLOT)))
            .value("lowerinput", () -> Integer.toString(getInputCount(SECOND_INPUT_SLOT)))
            .value("particles", () -> Integer.toString(items.getStackInSlot(PARTICLE_SLOT).getCount()))
            .value("output", () -> Integer.toString(items.getStackInSlot(FIRST_OUTPUT_SLOT).getCount()
                    + items.getStackInSlot(SECOND_OUTPUT_SLOT).getCount()))
            .value("rawextract", () -> inputExtractionEnabled ? "1" : "0")
            .value("greenhigh", () -> redstoneWasHigh ? "1" : "0")
            .value("redsignal", () -> Integer.toString(getRedstoneOutput()))
            .value("enabled", () -> enabled ? "1" : "0")
            .value("batchenabled", () -> batchEnabled ? "1" : "0")
            .value("restartsignal", () -> restartSignal ? "1" : "0")
            .function("setstate", params -> {
                boolean value = switchValue(params);
                if (enabled != value) {
                    enabled = value;
                    setChanged();
                    sync();
                }
                return null;
            }, "state")
            .function("setbatch", params -> {
                boolean value = switchValue(params);
                if (batchEnabled != value) {
                    batchEnabled = value;
                    setChanged();
                    sync();
                }
                return null;
            }, "state")
            .function("setrestart", params -> {
                boolean value = switchValue(params);
                if (restartSignal != value) {
                    restartSignal = value;
                    // Polling repeats a level. Only a new high may request a replacement.
                    if (value && enabled && active) restartPending = true;
                    setChanged();
                }
                return null;
            }, "state")
            .build();

    private static boolean switchValue(String[] params) {
        if (params.length != 1 || params[0] == null) throw new RORFunctionException(RORInteractive.EX_FORMAT);
        return RORInteractive.parseBool(params[0]);
    }

    @Override public String[] getFunctionInfo() { return radio.getFunctionInfo(); }
    @Override public String provideRORValue(String name) {
        return isEnergyLoaded() ? radio.provideValue(name) : null;
    }
    @Override public String runRORFunction(String name, String[] params) {
        return level instanceof ServerLevel && isEnergyLoaded() ? radio.runFunction(name, params) : null;
    }

    public BlackHoleCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLACK_HOLE_COMPRESSOR.get(), pos, state,
                new HbmEnergyStorage(ENERGY_CAPACITY, ENERGY_CAPACITY, 0));
        energy.bindMachineReceiver(this);
    }

    public ItemStackHandler inventory() { return items; }
    public boolean isInputExtractionEnabled() { return inputExtractionEnabled; }
    public void toggleInputExtraction() {
        if (level == null || level.isClientSide || !isEnergyLoaded()) return;
        inputExtractionEnabled = !inputExtractionEnabled;
        setChanged();
        sync();
    }
    public int getInputCount(int slot) {
        if (slot < 0 || slot > 1) return 0;
        return items.getStackInSlot(slot).getCount();
    }
    public boolean isBlackHoleActive() { return active; }
    public boolean isEnabled() { return enabled; }
    public boolean isBatchEnabled() { return batchEnabled; }
    public long getRemainingMillis() {
        return active ? (long) (BLACK_HOLE_LIFETIME_TICKS - getBlackHoleAgeTicks()) * TICK_MILLIS : 0;
    }
    public boolean isWorking() { return working; }
    public int getBlackHoleAgeTicks() {
        return Math.min(BLACK_HOLE_LIFETIME_TICKS, ageTicks + (int) clientElapsedTicks());
    }
    public long getProgressMillis() {
        return Math.min(processMillis, progressMillis + (working ? clientElapsedTicks() * TICK_MILLIS : 0));
    }
    public long getProcessMillis() { return processMillis; }
    public double getLockedSpeed() { return lockedSpeed; }
    public int getRedstoneOutput() { return pulseTicks > 0 ? 15 : 0; }
    public float getBlackHoleMass() { return getBlackHoleMass(0); }
    public float getBlackHoleMass(float partialTick) {
        if (!active) return 0;
        double age = getBlackHoleAgeTicks() + Math.max(0, Math.min(1, partialTick));
        return (float) Math.max(0, 1 - age / BLACK_HOLE_LIFETIME_TICKS);
    }
    public long animationMillis(float partialTick) {
        long extra = working ? clientElapsedTicks() * TICK_MILLIS
                + (long) (Math.max(0, Math.min(1, partialTick)) * TICK_MILLIS) : 0;
        return animationMillis + extra;
    }
    private long clientElapsedTicks() {
        return level != null && level.isClientSide && active
                ? Math.max(0, level.getGameTime() - clientSampleTime) : 0;
    }

    public long getPowerRequirement() {
        return active ? powerAtAge(getBlackHoleAgeTicks()) : 0;
    }
    private static long powerAtAge(int age) {
        return INITIAL_POWER << Math.min(LAST_STAGE, age / DOUBLING_TICKS);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || !isEnergyLoaded() || lastTick == server.getGameTime()) return;
        lastTick = server.getGameTime();
        HbmEnergyNetworkBlockEntity.serverTick(level, worldPosition, getBlockState(), this);
        HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(BATTERY_SLOT), this, energy.getReceiverSpeed());
        urgentSync = false;
        boolean high = pulseTicks > 0;
        if (high) {
            --pulseTicks;
            server.blockEntityChanged(worldPosition);
        }
        runMachineTick(server);
        // Leave a low tick between pulses when a second hole starts during the first pulse.
        if (!high && queuedPulses > 0) {
            --queuedPulses;
            pulseTicks = PULSE_LENGTH;
        }
        if (high != (pulseTicks > 0)) {
            notifyRedstone();
            urgentSync = true;
        }
        if (urgentSync || (active || pulseTicks > 0 || getPower() != lastSyncedPower)
                && server.getGameTime() >= nextSync) sync();
    }

    private void runMachineTick(ServerLevel server) {
        boolean wasWorking = working;
        working = false;
        Boolean redstoneHigh = redstoneSignal();
        boolean rising = redstoneHigh != null && redstoneInitialized && redstoneHigh && !redstoneWasHigh;
        if (redstoneHigh != null) {
            if (!redstoneInitialized || redstoneWasHigh != redstoneHigh) setChanged();
            redstoneWasHigh = redstoneHigh;
            redstoneInitialized = true;
        }
        if (active && (!enabled || rising || restartPending || ageTicks >= BLACK_HOLE_LIFETIME_TICKS
                || getPower() < powerAtAge(ageTicks))) closeBlackHole();
        restartPending = false;
        if (!active && enabled) tryOpenBlackHole();
        if (active) {
            energy.setPower(getPower() - powerAtAge(ageTicks));
            advanceRecipes(server);
            ++ageTicks;
            server.blockEntityChanged(worldPosition);
            if (ageTicks >= BLACK_HOLE_LIFETIME_TICKS) {
                closeBlackHole();
                // Starting at the exact boundary keeps a continuously supplied effect visible.
                tryOpenBlackHole();
            }
        }
        if (wasWorking != working) { urgentSync = true; setChanged(); }
    }

    @Nullable private Boolean redstoneSignal() {
        Direction front = getBlockState().getValue(BlackHoleCompressorBlock.FACING);
        BlockPos input = worldPosition.offset(BlackHoleCompressorBlock.redstoneInputOffset(getBlockState()));
        BlockPos source = input.relative(front);
        // Unloading the neighbouring source is not a falling edge and must not re-arm a saved high input.
        return HbmRegistryUtil.isBlockLoaded(level, input) && HbmRegistryUtil.isBlockLoaded(level, source)
                ? level.getSignal(source, front) > 0 : null;
    }

    private void closeBlackHole() {
        if (!active) return;
        active = false;
        working = false;
        batchOutputs = List.of();
        lockedStage = 0;
        lockedSpeed = 1;
        processMillis = 0;
        progressMillis = 0;
        urgentSync = true;
        setChanged();
    }

    private void tryOpenBlackHole() {
        if (getPower() < INITIAL_POWER || !items.getStackInSlot(PARTICLE_SLOT).is(ModItems.PARTICLE_DIGAMMA.get())) return;
        HbmInventoryUtil.consumeMatchedInput(items, PARTICLE_SLOT, 1);
        active = true;
        ageTicks = 0;
        animationMillis = 0;
        queuedPulses++;
        urgentSync = true;
        setChanged();
    }

    private void advanceRecipes(ServerLevel server) {
        long availableMillis = TICK_MILLIS;
        while (availableMillis > 0) {
            if (batchOutputs.isEmpty() && (!batchEnabled || !startBatch(server))) break;
            long used = Math.min(availableMillis, processMillis - progressMillis);
            progressMillis += used;
            animationMillis += used;
            availableMillis -= used;
            working |= used > 0;
            if (progressMillis < processMillis) break;
            if (!deliverBatch()) break;
            // A second batch may use this tick's fractional remainder. Since every duration is
            // at least 50ms, it cannot finish here: at most one product is completed per tick.
        }
    }

    private boolean startBatch(ServerLevel server) {
        BlackHoleCompressorRecipe recipe = findRecipe(server);
        if (recipe == null) return false;
        int[] debits = recipe.inputDebits(items.getStackInSlot(0), items.getStackInSlot(1));
        List<ItemStack> outputs = recipe.outputs();
        if (debits == null || !canFitOutputs(outputs)) return false;
        int stage = ageTicks / DOUBLING_TICKS;
        long duration = recipe.durationMillisAtStage(stage);
        // All matching, duration and output checks precede the first committed debit.
        for (int slot = 0; slot < 2; slot++) HbmInventoryUtil.consumeMatchedInput(items, slot, debits[slot]);
        batchOutputs = outputs;
        processMillis = duration;
        progressMillis = 0;
        lockedStage = stage;
        lockedSpeed = Math.pow(1.2, stage);
        urgentSync = true;
        setChanged();
        return true;
    }

    @Nullable private BlackHoleCompressorRecipe findRecipe(ServerLevel server) {
        if (items.getStackInSlot(0).isEmpty() && items.getStackInSlot(1).isEmpty()) return null;
        if (candidate != null) {
            if (server.getRecipeManager().byKey(candidate.getId()).orElse(null) != candidate
                    || candidate.inputDebits(items.getStackInSlot(0), items.getStackInSlot(1)) == null) candidate = null;
            else return candidate;
        }
        if (server.getGameTime() < nextSearch) return null;
        nextSearch = server.getGameTime() + 20;
        List<BlackHoleCompressorRecipe> recipes = server.getRecipeManager().getAllRecipesFor(ModRecipes.BLACK_HOLE_COMPRESSOR.type().get());
        // Prefer full two-ingredient charges. Otherwise consume the upper raw slot first,
        // independent of RecipeManager's iteration order after resource reloads.
        int best = 0;
        for (BlackHoleCompressorRecipe recipe : recipes) {
            int[] debits = recipe.inputDebits(items.getStackInSlot(0), items.getStackInSlot(1));
            if (debits == null) continue;
            if (recipe.inputs().size() == 2) return candidate = recipe;
            int priority = debits[0] > 0 ? 2 : 1;
            if (priority > best) { best = priority; candidate = recipe; }
        }
        return candidate;
    }

    private boolean acceptsRawMaterial(ItemStack stack) {
        if (stack.is(ModItems.PARTICLE_DIGAMMA.get()) || level == null) return false;
        for (BlackHoleCompressorRecipe recipe : level.getRecipeManager().getAllRecipesFor(ModRecipes.BLACK_HOLE_COMPRESSOR.type().get()))
            for (var input : recipe.inputs()) if (input.count() <= INPUT_CAPACITY && input.test(stack, true)) return true;
        return false;
    }

    private boolean canFitOutputs(List<ItemStack> outputs) {
        return planOutputs(outputs) != null;
    }

    /** Both products share both output slots; the complete transaction is simulated before committing. */
    @Nullable private ItemStack[] planOutputs(List<ItemStack> outputs) {
        ItemStack[] planned = {items.getStackInSlot(FIRST_OUTPUT_SLOT).copy(),
                items.getStackInSlot(SECOND_OUTPUT_SLOT).copy()};
        for (ItemStack output : outputs) {
            int remaining = output.getCount();
            // Fill existing matching stacks before consuming an empty slot.
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int slot = 0; slot < planned.length && remaining > 0; slot++) {
                    ItemStack current = planned[slot];
                    if (pass == 0 ? current.isEmpty() || !ItemStack.isSameItemSameTags(current, output) : !current.isEmpty()) continue;
                    int maximum = Math.min(items.getSlotLimit(FIRST_OUTPUT_SLOT + slot), output.getMaxStackSize());
                    if (!current.isEmpty()) maximum = Math.min(maximum, current.getMaxStackSize());
                    int added = Math.min(remaining, Math.max(0, maximum - current.getCount()));
                    if (added <= 0) continue;
                    if (current.isEmpty()) planned[slot] = output.copyWithCount(added);
                    else current.grow(added);
                    remaining -= added;
                }
            }
            if (remaining > 0) return null;
        }
        return planned;
    }

    private boolean deliverBatch() {
        // Automated output insertion is forbidden. Recheck reserved space at the commit boundary
        // in case an external edit or a restored world changed the slots during processing.
        ItemStack[] planned = planOutputs(batchOutputs);
        if (planned == null) return false;
        for (int slot = 0; slot < planned.length; slot++) items.setStackInSlot(FIRST_OUTPUT_SLOT + slot, planned[slot]);
        batchOutputs = List.of();
        progressMillis = 0;
        processMillis = 0;
        urgentSync = true;
        setChanged();
        return true;
    }

    @Override public boolean isEnergyLoaded() {
        return capabilitiesAvailable && !chunkUnavailable && HbmRegistryUtil.isCurrentBlockEntity(this);
    }
    @Override public long transferPower(long amount) {
        return isEnergyLoaded() ? energy.transferPower(amount) : amount;
    }
    @Override public void setPower(long amount) {
        long previous = getPower();
        super.setPower(amount);
        if (previous != getPower()) setChanged();
    }
    @Override protected boolean shouldUseRemotePortEnergyNode() { return true; }
    @Override protected boolean shouldSubscribeAsReceiver() { return isEnergyLoaded(); }
    @Override protected HbmEnergyReceiver getNetworkEnergyReceiver() { return this; }
    @Override protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) { return HbmEnergySideMode.NONE; }
    @Override public boolean canConnectEnergy(@Nullable Direction side) { return false; }
    @Override protected Iterable<HbmEnergyUtil.EnergyPort> getEnergyPorts() { ensurePorts(); return energyPorts; }

    private void ensurePorts() {
        if (portState == getBlockState()) return;
        ports.values().forEach(UniversalPort::invalidate);
        ports.clear();
        List<HbmEnergyUtil.EnergyPort> electricity = new ArrayList<>();
        for (var port : BlackHoleCompressorBlock.universalPorts(getBlockState())) {
            ports.put(port.cell(), new UniversalPort(port.cell(), port.outward(), capabilityGeneration));
            electricity.add(new HbmEnergyUtil.EnergyPort(port.cell().relative(port.outward()), port.outward()));
        }
        energyPorts = List.copyOf(electricity);
        portState = getBlockState();
    }

    private static final ICapabilityProvider NO_CAPABILITIES = new ICapabilityProvider() {
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            return LazyOptional.empty();
        }
    };
    @Override public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        ensurePorts();
        BlockPos cell = proxyPos.subtract(worldPosition);
        UniversalPort port = ports.get(cell);
        if (port != null && port.boundProxy != null && HbmRegistryUtil.isBlockLoaded(level, proxyPos)
                && level.getBlockEntity(proxyPos) instanceof MultiblockDummyBlockEntity proxy
                && proxy != port.boundProxy && proxy.isProxy() && !proxy.isRemoved()
                && worldPosition.equals(proxy.getCorePos())) {
            // A remote coupling can reload independently while its core stays loaded.
            // Retire its old views and give the replacement proxy a fresh ownership binding.
            port.invalidate();
            port = new UniversalPort(cell, port.outward, capabilityGeneration);
            ports.put(cell, port);
        }
        return port == null ? NO_CAPABILITIES : port;
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        // Menu access is deliberately separate from every external capability, including the null face.
        return LazyOptional.empty();
    }

    private final class AutomationItems implements IItemHandler {
        private final UniversalPort port;
        private AutomationItems(UniversalPort port) { this.port = port; }
        private int check(int slot) {
            if (slot < 0 || slot >= AUTOMATION_SLOTS) throw new IllegalArgumentException("Invalid black hole compressor slot " + slot);
            return slot;
        }
        @Override public int getSlots() { return AUTOMATION_SLOTS; }
        @Override public ItemStack getStackInSlot(int slot) {
            check(slot);
            return port.live() ? items.getStackInSlot(slot).copy() : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(check(slot)); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return port.live() && items.isItemValid(check(slot), stack);
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            check(slot);
            return port.live() && slot < FIRST_OUTPUT_SLOT ? items.insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            check(slot);
            boolean allowed = slot >= FIRST_OUTPUT_SLOT || slot < PARTICLE_SLOT && inputExtractionEnabled;
            return amount > 0 && allowed && port.live() ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
    }

    private final class UniversalPort implements ICapabilityProvider, HbmEnergyReceiver, HbmLoadedEnergy {
        private final BlockPos cell;
        private final Direction outward;
        private final long generation;
        private final LazyOptional<IItemHandler> itemCapability;
        private final LazyOptional<IEnergyStorage> energyCapability;
        @Nullable private MultiblockDummyBlockEntity boundProxy;
        private boolean available = true;
        UniversalPort(BlockPos cell, Direction outward, long generation) {
            this.cell = cell; this.outward = outward; this.generation = generation;
            itemCapability = LazyOptional.of(() -> new AutomationItems(this));
            energyCapability = LazyOptional.of(() -> new ForgeEnergyAdapter(this, true, false));
        }
        private boolean matches(@Nullable Direction side) { return side == null || side == outward; }
        private boolean live() {
            BlockPos pos = worldPosition.offset(cell);
            if (!available || generation != capabilityGeneration || !BlackHoleCompressorBlockEntity.this.isEnergyLoaded()
                    || portState != getBlockState() || ports.get(cell) != this || !HbmRegistryUtil.isBlockLoaded(level, pos)) return false;
            if (!(level.getBlockEntity(pos) instanceof MultiblockDummyBlockEntity proxy)
                    || proxy.isRemoved() || !proxy.isProxy() || !worldPosition.equals(proxy.getCorePos())) return false;
            if (boundProxy == null) boundProxy = proxy;
            return boundProxy == proxy;
        }
        void invalidate() { available = false; itemCapability.invalidate(); energyCapability.invalidate(); }
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            if (!live() || !matches(side)) return LazyOptional.empty();
            if (capability == ForgeCapabilities.ITEM_HANDLER) return itemCapability.cast();
            if (capability == ForgeCapabilities.ENERGY) return energyCapability.cast();
            return LazyOptional.empty();
        }
        @Override public boolean isEnergyLoaded() { return live(); }
        @Override public boolean canConnectEnergy(Direction side) { return live() && matches(side); }
        @Override public long getPower() { return BlackHoleCompressorBlockEntity.this.getPower(); }
        @Override public long getMaxPower() { return ENERGY_CAPACITY; }
        @Override public long getReceiverSpeed() { return ENERGY_CAPACITY; }
        @Override public void setPower(long amount) { if (live()) BlackHoleCompressorBlockEntity.this.setPower(amount); }
        @Override public long transferPower(long amount) {
            return live() ? BlackHoleCompressorBlockEntity.this.transferPower(amount) : amount;
        }
        @Override public Object energyStorageIdentity() { return energy; }
    }

    @Override public void onLoad() {
        chunkUnavailable = false;
        portState = null;
        super.onLoad();
        clientSampleTime = level == null ? 0 : level.getGameTime();
        lastTick = Long.MIN_VALUE;
    }
    @Override public void invalidateCaps() {
        capabilitiesAvailable = false;
        capabilityGeneration++;
        ports.values().forEach(UniversalPort::invalidate);
        portState = null;
        super.invalidateCaps();
    }
    @Override public void reviveCaps() {
        super.reviveCaps();
        capabilitiesAvailable = true;
        portState = null;
    }
    @Override public void onChunkUnloaded() {
        chunkUnavailable = true;
        super.onChunkUnloaded();
    }

    private void notifyRedstone() {
        if (level == null || level.isClientSide) return;
        BlockPos output = worldPosition.offset(BlackHoleCompressorBlock.redstoneOutputOffset(getBlockState()));
        if (HbmRegistryUtil.isBlockLoaded(level, output)) {
            Block source = level.getBlockState(output).getBlock();
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = output.relative(direction);
                if (HbmRegistryUtil.isBlockLoaded(level, neighbor)) level.neighborChanged(neighbor, source, output);
            }
        }
        setChanged();
    }
    private void sync() {
        if (level == null || level.isClientSide) return;
        nextSync = level.getGameTime() + 4;
        lastSyncedPower = getPower();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    @Override public AABB getRenderBoundingBox() { return new AABB(-3, 0, -3, 4, 5, 4).move(worldPosition); }
    @Override public Component getDisplayName() {
        return Component.translatable("block." + HbmNtm.MOD_ID + ".machine_black_hole_compressor");
    }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new BlackHoleCompressorMenu(id, inventory, this);
    }
    public void dropInventory() {
        if (level == null || level.isClientSide) return;
        closeBlackHole();
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            items.setStackInSlot(slot, ItemStack.EMPTY);
            while (!stack.isEmpty()) HbmInventoryMenuHelper.dropStack(level, worldPosition, stack.split(stack.getMaxStackSize()));
        }
    }

    private void writeState(CompoundTag tag) {
        tag.putBoolean("BlackHoleActive", active);
        tag.putBoolean("Working", working);
        tag.putInt("BlackHoleAgeTicks", ageTicks);
        tag.putInt("PulseTicks", pulseTicks);
        tag.putLong("ProgressMillis", progressMillis);
        tag.putLong("ProcessMillis", processMillis);
        tag.putInt("LockedStage", lockedStage);
        tag.putLong("AnimationMillis", animationMillis);
        tag.putBoolean("RedstoneWasHigh", redstoneWasHigh);
        tag.putBoolean("RedstoneInitialized", redstoneInitialized);
        tag.putInt("QueuedPulses", queuedPulses);
        tag.putBoolean("InputExtractionEnabled", inputExtractionEnabled);
        tag.putBoolean("Disabled", !enabled);
        tag.putBoolean("BatchDisabled", !batchEnabled);
    }
    private void readState(CompoundTag tag) {
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            CompoundTag inventory = tag.getCompound("Inventory").copy();
            inventory.putInt("Size", INVENTORY_SIZE);
            items.deserializeNBT(inventory);
        }
        ageTicks = Math.max(0, Math.min(BLACK_HOLE_LIFETIME_TICKS, tag.getInt("BlackHoleAgeTicks")));
        active = tag.getBoolean("BlackHoleActive") && ageTicks < BLACK_HOLE_LIFETIME_TICKS;
        working = tag.getBoolean("Working") && active;
        pulseTicks = Math.max(0, Math.min(PULSE_LENGTH, tag.getInt("PulseTicks")));
        queuedPulses = Math.max(0, tag.getInt("QueuedPulses"));
        redstoneWasHigh = tag.getBoolean("RedstoneWasHigh");
        redstoneInitialized = tag.getBoolean("RedstoneInitialized");
        inputExtractionEnabled = tag.getBoolean("InputExtractionEnabled");
        enabled = !tag.getBoolean("Disabled");
        batchEnabled = !tag.getBoolean("BatchDisabled");
        processMillis = Math.max(0, tag.getLong("ProcessMillis"));
        progressMillis = Math.max(0, Math.min(processMillis, tag.getLong("ProgressMillis")));
        lockedStage = Math.max(0, Math.min(LAST_STAGE, tag.getInt("LockedStage")));
        lockedSpeed = Math.pow(1.2, lockedStage);
        animationMillis = Math.max(0, tag.getLong("AnimationMillis"));
        clientSampleTime = level == null ? 0 : level.getGameTime();
        candidate = null;
        nextSearch = 0;
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeState(tag);
        tag.putBoolean("RestartSignal", restartSignal);
        tag.putBoolean("RestartPending", restartPending);
        tag.put("Inventory", items.serializeNBT());
        ListTag outputs = new ListTag();
        for (ItemStack stack : batchOutputs) outputs.add(stack.save(new CompoundTag()));
        tag.put("BatchOutputs", outputs);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        readState(tag);
        restartSignal = tag.getBoolean("RestartSignal");
        restartPending = active && tag.getBoolean("RestartPending");
        List<ItemStack> outputs = new ArrayList<>();
        ListTag list = tag.getList("BatchOutputs", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(2, list.size()); index++) outputs.add(ItemStack.of(list.getCompound(index)));
        batchOutputs = List.copyOf(outputs);
        if (batchOutputs.isEmpty() || !active) {
            batchOutputs = List.of();
            progressMillis = 0;
            processMillis = 0;
            working = false;
        } else if (processMillis < TICK_MILLIS) processMillis = TICK_MILLIS;
    }
    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeState(tag);
        return tag;
    }
    @Override public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readState(tag);
    }
}
