package com.hbm.ntm.blockentity;

import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.item.ArcElectrodeItem;
import com.hbm.ntm.item.FoundryScrapsItem;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.ArcFurnaceMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.pollution.PollutionManager;
import com.hbm.ntm.pollution.PollutionType;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyUpgradeSlotSound;
import com.hbm.util.CrucibleUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ArcFurnaceBlockEntity extends HbmEnergyBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, HbmLegacyButtonReceiver, ProductionMachineHost, com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider {
    public static final int SLOT_ELECTRODE_0 = 0;
    public static final int SLOT_ELECTRODE_1 = 1;
    public static final int SLOT_ELECTRODE_2 = 2;
    public static final int SLOT_BATTERY = 3;
    public static final int SLOT_UPGRADE = 4;
    public static final int SLOT_GRID_START = 5;
    public static final int SLOT_GRID_END = 24;
    public static final int SLOT_QUEUE_START = 25;
    public static final int SLOT_QUEUE_END = 29;
    public static final int SLOT_COUNT = 30;
    public static final int CONTROL_LIQUID_MODE = 0;

    public static final long MAX_POWER = 2_500_000L;
    private static final String TAG_ITEMS = "items";
    private static final String TAG_PROGRESS = "progress";
    private static final String TAG_LID = "lid";
    private static final String TAG_DELAY = "delay";
    private static final String TAG_LIQUID_MODE = "liquidMode";
    private static final String TAG_IS_PROGRESSING = "isProgressing";
    private static final String TAG_HAS_MATERIAL = "hasMaterial";
    private static final String TAG_LIQUIDS = "liquids";
    private static final String TAG_FINISHED_GRID = "finishedGrid";
    private static final String TAG_BATCH_STARTED = "batchStarted";
    private static final String TAG_SYNC_ELECTRODE_PREFIX = "syncedElectrode";
    private static final int MAX_LIQUID = MaterialShapes.BLOCK.q(128);
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(UpgradeType.SPEED, 3);

    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(1);
    // Track output ownership in the furnace, without adding tags to its products.
    private final ItemStack[] finishedGrid = new ItemStack[SLOT_GRID_END - SLOT_GRID_START + 1];
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot >= SLOT_GRID_START && slot <= SLOT_GRID_END) {
                int index = slot - SLOT_GRID_START;
                ItemStack finished = finishedGrid[index];
                if (finished != null && !ItemStack.isSameItemSameTags(finished, getStackInSlot(slot))) {
                    finishedGrid[index] = null;
                }
            }
            setChanged();
            if (slot == SLOT_UPGRADE) {
                upgradeSlotCache.invalidate();
                if (!loadingInventory) {
                    LegacyUpgradeSlotSound.playIfUpgrade(ArcFurnaceBlockEntity.this, slot, getStackInSlot(slot),
                            SLOT_UPGRADE, SLOT_UPGRADE, 0.5D, 1.0F, 1.0F);
                }
            }
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot >= SLOT_ELECTRODE_0 && slot <= SLOT_ELECTRODE_2) {
                return isFreshElectrode(stack);
            }
            if (slot == SLOT_BATTERY) {
                return HbmInventoryMenuHelper.isLegacyBatteryItem(stack);
            }
            if (slot == SLOT_UPGRADE) {
                return stack.getItem() instanceof ItemMachineUpgrade upgrade
                        && upgrade.getUpgradeType() == UpgradeType.SPEED;
            }
            if (slot >= SLOT_GRID_START && slot <= SLOT_QUEUE_END) {
                return !isFinishedGridSlot(slot) && (level == null || findRecipe(level, stack) != null);
            }
            return false;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public int getSlotLimit(int slot) {
            if (slot >= SLOT_ELECTRODE_0 && slot <= SLOT_ELECTRODE_2) {
                return 1;
            }
            if (slot >= SLOT_GRID_START && slot <= SLOT_GRID_END) {
                ItemStack existing = getStackInSlot(slot);
                return existing.isEmpty() ? 1 : getMaxInputSize();
            }
            return super.getSlotLimit(slot);
        }

        @Override
        protected int getStackLimit(int slot, @NotNull ItemStack stack) {
            if (slot >= SLOT_GRID_START && slot <= SLOT_GRID_END && !getStackInSlot(slot).isEmpty()) {
                return gridInputLimit(stack);
            }
            return super.getStackLimit(slot, stack);
        }
    };
    /** Full inventory capability for menu/internal callers (side == null only). */
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    /** Legacy ISidedInventory contract for pipes and other external automation. */
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);

    // The source accumulates a fraction, so changing upgrades never rescales completed work.
    private float progress;
    private int delay;
    private int upgrade;
    private float lid = 1.0F;
    private float previousLid = 1.0F;
    // The legacy packet sends the lid separately and approaches intermediate values over two client ticks.
    private float syncLid = 1.0F;
    private int lidApproachTicks;
    private boolean progressing;
    private boolean hasMaterial;
    private boolean liquidMode;
    private boolean batchStarted;
    private boolean loadingInventory;
    private final List<MaterialStack> liquids = new ArrayList<>();
    private final byte[] syncedElectrodeStates = new byte[3];
    private Object lidAudioLoop;
    private Object progressAudioLoop;

    public ArcFurnaceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_FURNACE.get(), pos, state,
                new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L));
        energy.bindMachineReceiver(this);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArcFurnaceBlockEntity furnace) {
        long oldPower = furnace.energy.getPower();
        float oldProgress = furnace.progress;
        int oldDelay = furnace.delay;
        int oldUpgrade = furnace.upgrade;
        float oldLid = furnace.lid;
        boolean oldProgressing = furnace.progressing;
        boolean oldBatchStarted = furnace.batchStarted;
        boolean oldHasMaterial = furnace.hasMaterial;
        int oldLiquidAmount = furnace.getLiquidAmount();

        HbmEnergyUtil.chargeStorageFromItem(furnace.items.getStackInSlot(SLOT_BATTERY),
                furnace.energy, furnace.energy.getReceiverSpeed());
        furnace.subscribeEnergyReceiverToPorts(furnace.energyPorts(state), furnace.energy);

        furnace.upgrade = furnace.upgradeLevels().getLevel(UpgradeType.SPEED);
        furnace.progressing = false;

        if (furnace.lid > 0.0F) {
            furnace.loadIngredients(level);
        }

        boolean ingredients = furnace.hasIngredients(level);
        boolean preloaded = furnace.hasMaximumInputStorage(level);
        boolean ioRedstone = furnace.hasRedstoneSignalOnIo(level, pos, state);
        boolean electrodes = furnace.hasElectrodes();
        int consumption = furnace.consumption();
        if (furnace.energy.getPower() > 0L) {
            if (ingredients && electrodes && furnace.delay <= 0
                    && furnace.liquids.isEmpty()
                    && (furnace.batchStarted || preloaded || ioRedstone)) {
                furnace.batchStarted = true;
                if (furnace.lid > 0.0F) {
                    furnace.lid = Math.max(0.0F, furnace.lid - furnace.lidStep());
                    furnace.progress = 0;
                } else if (furnace.energy.getPower() >= consumption) {
                    furnace.progress += 1.0F / furnace.processTime();
                    furnace.progressing = true;
                    furnace.energy.setPower(furnace.energy.getPower() - consumption);
                    if (furnace.progress >= 1.0F) {
                        furnace.process(level);
                        furnace.batchStarted = false;
                        furnace.progress = 0;
                        furnace.delay = (int) (120.0D / (furnace.upgrade * 0.5D + 1.0D));
                        PollutionManager.incrementPollution(level, pos, PollutionType.SOOT, 10.0F);
                    }
                }
            } else {
                furnace.batchStarted = false;
                if (furnace.delay > 0) {
                    furnace.delay--;
                }
                furnace.progress = 0;
                if (furnace.lid < 1.0F) {
                    furnace.lid = Math.min(1.0F, furnace.lid + furnace.lidStep());
                }
            }
            furnace.hasMaterial = ingredients;
        }
        if (!furnace.hasMaterial) {
            furnace.hasMaterial = furnace.hasIngredients(level);
        }
        if (!furnace.liquids.isEmpty() && furnace.lid > 0.0F) {
            furnace.pourLiquids(level, pos, state);
        }
        furnace.cleanupLiquids();

        boolean changed = oldPower != furnace.energy.getPower()
                || oldProgress != furnace.progress
                || oldDelay != furnace.delay
                || oldUpgrade != furnace.upgrade
                || oldLid != furnace.lid
                || oldProgressing != furnace.progressing
                || oldBatchStarted != furnace.batchStarted
                || oldHasMaterial != furnace.hasMaterial
                || oldLiquidAmount != furnace.getLiquidAmount();
        furnace.networkPackNT(25);
        if (changed) {
            furnace.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, ArcFurnaceBlockEntity furnace) {
        if (!level.isClientSide) {
            return;
        }
        furnace.previousLid = furnace.lid;
        if (furnace.lidApproachTicks > 0) {
            furnace.lid += (furnace.syncLid - furnace.lid) / furnace.lidApproachTicks;
            furnace.lidApproachTicks--;
        } else {
            furnace.lid = furnace.syncLid;
        }
        float oldLid = furnace.previousLid;
        float currentLid = furnace.lid;
        boolean lidMoved = currentLid != oldLid;
        furnace.updateAudioLoops(lidMoved);
        if ((currentLid == 0.0F || currentLid == 1.0F) && lidMoved
                && !(oldLid == 0.0F && currentLid == 1.0F)) {
            LegacyMachineAudioBridge.playLocal(furnace, "hbm:door.wgh_stop", furnace.getVolume(1.0F), 1.0F, Double.POSITIVE_INFINITY);
        }
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            return;
        }
        if (currentLid != oldLid && level.getNearestPlayer(pos.getX() + 0.5D, pos.getY() + 4.0D,
                pos.getZ() + 0.5D, 50.0D, false) != null) {
            if (currentLid > oldLid && !(oldLid == 0.0F && currentLid == 1.0F)) {
                double x = pos.getX() + 0.5D + level.random.nextGaussian() * 0.5D;
                double z = pos.getZ() + 0.5D + level.random.nextGaussian() * 0.5D;
                int lifetime = 70 + level.random.nextInt(30);
                float alpha = oldLid / Math.max(currentLid, 0.0001F);
                for (int i = 0; i < 3; i++) {
                    ParticleUtil.spawnCoolingTower(level, x, pos.getY() + 4.0D, z,
                            0.01F, 0.5F, 2.0F, lifetime, true, 0.05F, alpha, 0x000000);
                }
            } else if (currentLid < oldLid && currentLid > 0.5F && furnace.hasMaterial
                    && level.random.nextInt(5) == 0) {
                double x = pos.getX() + 0.5D + level.random.nextGaussian() * 0.5D;
                double z = pos.getZ() + 0.5D + level.random.nextGaussian() * 0.5D;
                for (int i = 0; i < 2; i++) {
                    ParticleUtil.spawnRbmkFlame(level, x, pos.getY() + 2.75D, z, 50);
                }
            }
        }
    }

    private void updateAudioLoops(boolean lidMoved) {
        // 1.7.10 TileEntityMachineArcFurnaceLarge#updateEntity client branch.
        lidAudioLoop = LegacyMachineAudioBridge.updateLoop(lidAudioLoop, this, "hbm:door.wgh_start",
                lidMoved, Double.POSITIVE_INFINITY, 15.0F, getVolume(0.75F), 1.0F, 0.0D, 0.0D, 0.0D);
        progressAudioLoop = LegacyMachineAudioBridge.updateLoop(progressAudioLoop, this, "ELECTRIC_HUM_LOOP",
                progressing, Double.POSITIVE_INFINITY, 15.0F, getVolume(1.5F), 0.75F, 0.0D, 0.0D, 0.0D);
    }

    private void loadIngredients(Level level) {
        boolean changed = false;
        for (int queue = SLOT_QUEUE_START; queue <= SLOT_QUEUE_END; queue++) {
            ItemStack queued = items.getStackInSlot(queue);
            if (queued.isEmpty()) {
                continue;
            }
            GenericMachineRecipe recipe = findRecipe(level, queued);
            if (recipe == null) {
                continue;
            }
            int max = maxInputSizeFor(recipe, queued);
            for (int grid = SLOT_GRID_START; grid <= SLOT_GRID_END && !queued.isEmpty(); grid++) {
                ItemStack existing = items.getStackInSlot(grid);
                if (existing.isEmpty() || isFinishedGridSlot(grid)
                        || !ItemStack.isSameItemSameTags(existing, queued)) {
                    continue;
                }
                int toMove = Math.min(Math.min(existing.getMaxStackSize() - existing.getCount(), queued.getCount()),
                        max - existing.getCount());
                if (toMove > 0) {
                    ItemStack moved = queued.split(toMove);
                    existing.grow(moved.getCount());
                    items.setStackInSlot(grid, existing);
                    items.setStackInSlot(queue, queued);
                    changed = true;
                }
            }
            for (int grid = SLOT_GRID_START; grid <= SLOT_GRID_END && !queued.isEmpty(); grid++) {
                if (!items.getStackInSlot(grid).isEmpty()) {
                    continue;
                }
                int toMove = Math.min(max, queued.getCount());
                ItemStack moved = queued.split(toMove);
                items.setStackInSlot(grid, moved);
                items.setStackInSlot(queue, queued);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
    }

    private void process(Level level) {
        for (int slot = SLOT_GRID_START; slot <= SLOT_GRID_END; slot++) {
            ItemStack input = items.getStackInSlot(slot);
            if (input.isEmpty()) {
                continue;
            }
            GenericMachineRecipe recipe = processableRecipe(level, slot);
            if (recipe == null) {
                continue;
            }
            if (liquidMode) {
                List<MaterialStack> outputs = liquidOutputs(recipe);
                if (outputs.isEmpty()) {
                    continue;
                }
                int outputAmount = totalMaterialAmount(outputs);
                while (!input.isEmpty()) {
                    if (getLiquidAmount() + outputAmount > MAX_LIQUID) {
                        break;
                    }
                    input.shrink(1);
                    for (MaterialStack output : outputs) {
                        addLiquid(output);
                    }
                }
                items.setStackInSlot(slot, input);
            } else {
                ItemStack output = recipe.getItemOutputEntries().get(0).representativeStack();
                output.setCount(input.getCount() * output.getCount());
                items.setStackInSlot(slot, output);
                finishedGrid[slot - SLOT_GRID_START] = output.copyWithCount(1);
            }
        }
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            ItemStack electrode = items.getStackInSlot(slot);
            if (!electrode.isEmpty() && ArcElectrodeItem.damage(electrode)) {
                items.setStackInSlot(slot, burntElectrode(electrode));
            } else {
                items.setStackInSlot(slot, electrode);
            }
        }
    }

    @Nullable
    private GenericMachineRecipe findRecipe(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (GenericMachineRecipe recipe : GenericMachineRecipeRuntime.recipes(level,
                GenericMachineRecipe.Machine.ARC_FURNACE)) {
            if (recipe.getItemInputs().size() != 1) {
                continue;
            }
            HbmIngredient input = recipe.getItemInputs().get(0);
            if (!com.hbm.ntm.cleanroom.CleanroomRecipeRules.permits(this, recipe)) continue;
            if (input.test(stack, true)) {
                if (liquidMode) {
                    if (!liquidOutputs(recipe).isEmpty()) {
                        return recipe;
                    }
                } else if (solidInputLimit(recipe) > 0) {
                    return recipe;
                }
            }
        }
        return null;
    }

    private boolean isFinishedGridSlot(int slot) {
        if (slot < SLOT_GRID_START || slot > SLOT_GRID_END) return false;
        ItemStack finished = finishedGrid[slot - SLOT_GRID_START];
        return finished != null && ItemStack.isSameItemSameTags(finished, items.getStackInSlot(slot));
    }

    private static List<MaterialStack> liquidOutputs(GenericMachineRecipe recipe) {
        List<MaterialStack> outputs = recipe.getExtraData().arcMaterialOutputs();
        if (!outputs.isEmpty()) {
            return outputs;
        }
        MaterialStack fallback = switch (recipe.getInternalName()) {
            case "arc.sand" -> new MaterialStack(Mats.MAT_SILICON, MaterialShapes.NUGGET.q(1));
            case "arc.flint", "arc.fiberglass", "arc.asbestos" ->
                    new MaterialStack(Mats.MAT_SILICON, MaterialShapes.INGOT.q(1, 2));
            case "arc.quartz", "arc.quartz_dust" ->
                    new MaterialStack(Mats.MAT_SILICON, MaterialShapes.NUGGET.q(3));
            case "arc.quartzblock", "arc.quartz_block" ->
                    new MaterialStack(Mats.MAT_SILICON, MaterialShapes.NUGGET.q(12));
            case "arc.fiberglassblock", "arc.asbestosblock" ->
                    new MaterialStack(Mats.MAT_SILICON, MaterialShapes.INGOT.q(9, 2));
            case "arc.asbestosdust" -> new MaterialStack(Mats.MAT_SILICON, MaterialShapes.INGOT.q(1, 2));
            case "arc.borax" -> new MaterialStack(Mats.MAT_BORON, MaterialShapes.NUGGET.q(3));
            default -> null;
        };
        return fallback == null ? List.of() : List.of(fallback);
    }

    private static int solidInputLimit(GenericMachineRecipe recipe) {
        if (recipe.getItemOutputEntries().isEmpty()) return 0;
        ItemStack output = recipe.getItemOutputEntries().get(0).representativeStack();
        return output.getMaxStackSize() / output.getCount();
    }

    @Nullable
    private GenericMachineRecipe processableRecipe(Level level, int slot) {
        if (isFinishedGridSlot(slot)) return null;
        ItemStack input = items.getStackInSlot(slot);
        GenericMachineRecipe recipe = findRecipe(level, input);
        // A mode change can leave a molten batch too large for one solid output stack.
        // Keep it as feed in the grid, even when other slots finish in the same tick.
        return recipe != null && (liquidMode || input.getCount() <= solidInputLimit(recipe)) ? recipe : null;
    }

    private boolean hasIngredients(Level level) {
        for (int slot = SLOT_GRID_START; slot <= SLOT_GRID_END; slot++) {
            if (processableRecipe(level, slot) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * The normal automatic mode waits until every processing-grid slot is at its
     * current recipe/upgrade limit.  This is deliberately based on raw inputs,
     * not on non-empty slots: finished products never count as raw input.
     */
    private boolean hasMaximumInputStorage(Level level) {
        for (int slot = SLOT_GRID_START; slot <= SLOT_GRID_END; slot++) {
            ItemStack input = items.getStackInSlot(slot);
            GenericMachineRecipe recipe = processableRecipe(level, slot);
            if (recipe == null) {
                return false;
            }
            int capacity = maxInputSizeFor(recipe, input);
            if (capacity <= 0 || input.getCount() < capacity) {
                return false;
            }
        }
        return true;
    }

    private boolean hasRedstoneSignalOnIo(Level level, BlockPos pos, BlockState state) {
        for (EnergyPort port : energyPorts(state)) {
            BlockPos io = port.conductorPos(pos).relative(port.direction().getOpposite());
            if (level.isLoaded(io) && level.hasNeighborSignal(io)) {
                return true;
            }
        }
        return false;
    }

    private void addLiquid(MaterialStack incoming) {
        if (incoming == null || incoming.isEmpty()) {
            return;
        }
        for (MaterialStack stack : liquids) {
            if (stack.material == incoming.material) {
                stack.amount = Math.min(MAX_LIQUID, stack.amount + incoming.amount);
                return;
            }
        }
        liquids.add(new MaterialStack(incoming.material, Math.min(MAX_LIQUID, incoming.amount)));
    }

    private static int totalMaterialAmount(List<MaterialStack> stacks) {
        int amount = 0;
        for (MaterialStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) {
                amount += stack.amount;
            }
        }
        return amount;
    }

    private void pourLiquids(Level level, BlockPos pos, BlockState state) {
        Direction dir = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        CrucibleUtil.ImpactHolder impact = new CrucibleUtil.ImpactHolder();
        CrucibleUtil.PourResult result = CrucibleUtil.pourFullStackDetailed(level,
                pos.getX() + 0.5D + dir.getStepX() * 2.875D,
                pos.getY() + 1.25D,
                pos.getZ() + 0.5D + dir.getStepZ() * 2.875D,
                6.0D, true, liquids, MaterialShapes.INGOT.q(1), impact);
        if (result.moved() != null && !result.moved().isEmpty()) {
            Vec3 hit = impact.value();
            float length = Math.max(1.0F, pos.getY() + 1.0F - (float) (Math.ceil(hit.y) - 0.875D));
            ParticleUtil.spawnFoundryPour(level,
                    new Vec3(pos.getX() + 0.5D + dir.getStepX() * 2.875D,
                            pos.getY() + 1.0D,
                            pos.getZ() + 0.5D + dir.getStepZ() * 2.875D),
                    result.moved().material.moltenColor, dir, length);
        }
    }

    private void cleanupLiquids() {
        liquids.removeIf(stack -> stack == null || stack.isEmpty());
    }

    private boolean hasElectrodes() {
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            if (!isFreshElectrode(items.getStackInSlot(slot))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isFreshElectrode(ItemStack stack) {
        return stack.getItem() instanceof ArcElectrodeItem electrode && !electrode.burnt();
    }

    private static ItemStack burntElectrode(ItemStack electrode) {
        if (!(electrode.getItem() instanceof ArcElectrodeItem arcElectrode)) {
            return ItemStack.EMPTY;
        }
        Item item = switch (arcElectrode.type()) {
            case GRAPHITE -> ModItems.ARC_ELECTRODE_BURNT_GRAPHITE.get();
            case LANTHANIUM -> ModItems.ARC_ELECTRODE_BURNT_LANTHANIUM.get();
            case DESH -> ModItems.ARC_ELECTRODE_BURNT_DESH.get();
            case SATURNITE -> ModItems.ARC_ELECTRODE_BURNT_SATURNITE.get();
        };
        return new ItemStack(item);
    }

    private int maxInputSizeFor(GenericMachineRecipe recipe, ItemStack input) {
        int limit = Math.min(getMaxInputSize(), input.getMaxStackSize());
        return liquidMode ? limit : Math.min(limit, solidInputLimit(recipe));
    }

    public int gridInputLimit(ItemStack stack) {
        if (liquidMode) return Math.min(getMaxInputSize(), stack.getMaxStackSize());
        GenericMachineRecipe recipe = level == null ? null : findRecipe(level, stack);
        return recipe == null ? 0 : maxInputSizeFor(recipe, stack);
    }

    /** ContainerMachineArcFurnaceLarge.SlotArcFurnace has its own manual rule. */
    public boolean isValidManualGridInput(ItemStack stack) {
        return liquidMode || !stack.isEmpty() && stack.getCount() <= gridInputLimit(stack);
    }

    public boolean isValidManualGridInput(int slot, ItemStack stack) {
        return !isFinishedGridSlot(slot) && isValidManualGridInput(stack);
    }

    private float lidStep() {
        return (float) (1.0D / (60.0D / (upgrade * 0.5D + 1.0D)));
    }

    private List<EnergyPort> energyPorts(BlockState state) {
        Direction dir = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        Direction rot = dir.getClockWise();
        return List.of(
                port(dir, 3, rot, 1, dir),
                port(dir, 3, rot, -1, dir),
                port(rot, 3, dir, 1, rot),
                port(rot, 3, dir, -1, rot),
                port(rot.getOpposite(), 3, dir, 1, rot.getOpposite()),
                port(rot.getOpposite(), 3, dir, -1, rot.getOpposite()));
    }

    private static EnergyPort port(Direction primary, int primaryOffset, Direction secondary, int secondaryOffset,
            Direction face) {
        return EnergyPort.of(primary.getStepX() * primaryOffset + secondary.getStepX() * secondaryOffset,
                0,
                primary.getStepZ() * primaryOffset + secondary.getStepZ() * secondaryOffset,
                face);
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public int getProgress() {
        return Math.round(progress * processTime());
    }

    public float getProgressFraction() {
        return progress;
    }

    public int getProcessTime() {
        return processTime();
    }

    public int getMaxInputSize() {
        return switch (upgrade) {
            case 1 -> 4;
            case 2 -> 8;
            case 3 -> 16;
            default -> 1;
        };
    }

    public int getDelay() {
        return delay;
    }

    public int getUpgrade() {
        return upgrade;
    }

    public int consumption() {
        return (int) (1_000 * Math.pow(5, upgrade));
    }

    public int processTime() {
        return 400 / (upgrade * 2 + 1);
    }

    public float getLid() {
        return lid;
    }

    public float getPreviousLid() {
        return previousLid;
    }

    public boolean isProgressing() {
        return progressing;
    }

    public boolean hasMaterial() {
        return hasMaterial;
    }

    public boolean isLiquidMode() {
        return liquidMode;
    }

    public int getLiquidAmount() {
        int amount = 0;
        for (MaterialStack stack : liquids) {
            if (stack != null && !stack.isEmpty()) {
                amount += stack.amount;
            }
        }
        return amount;
    }

    public List<MaterialStack> getLiquidStacks() {
        List<MaterialStack> result = new ArrayList<>(liquids.size());
        for (MaterialStack stack : liquids) {
            if (stack != null && !stack.isEmpty()) {
                result.add(stack.copy());
            }
        }
        return result;
    }

    public int getLiquidColor() {
        for (MaterialStack stack : liquids) {
            if (stack != null && !stack.isEmpty() && stack.material != null) {
                return stack.material.moltenColor;
            }
        }
        return 0xFFFFFF;
    }

    public int getLiquidMaterialId() {
        for (MaterialStack stack : liquids) {
            if (stack != null && !stack.isEmpty() && stack.material != null) {
                return stack.material.id;
            }
        }
        return -1;
    }

    public int getMaxLiquid() {
        return MAX_LIQUID;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public List<ItemStack> drainLiquidsAsScraps() {
        List<ItemStack> scraps = new ArrayList<>();
        for (MaterialStack stack : liquids) {
            ItemStack scrap = FoundryScrapsItem.create(stack == null ? null : stack.copy());
            if (!scrap.isEmpty()) {
                scraps.add(scrap);
            }
        }
        liquids.clear();
        hasMaterial = hasIngredients(level);
        setChanged();
        return scraps;
    }

    public List<Byte> electrodeStates() {
        List<Byte> states = new ArrayList<>(3);
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            states.add(electrodeStateInSlot(slot));
        }
        return states;
    }

    public byte electrodeStateInSlot(int slot) {
        if (slot < SLOT_ELECTRODE_0 || slot > SLOT_ELECTRODE_2) {
            return 0;
        }
        if (level != null && level.isClientSide) {
            return syncedElectrodeStates[slot];
        }
        return electrodeState(items.getStackInSlot(slot));
    }

    public byte electrodeState(ItemStack stack) {
        if (!(stack.getItem() instanceof ArcElectrodeItem electrode)) {
            return 0;
        }
        if (electrode.burnt()) {
            return 3;
        }
        return progressing || ArcElectrodeItem.hasBeenUsed(stack) ? (byte) 2 : (byte) 1;
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        return energyPorts(getBlockState());
    }

    @Override
    protected boolean isEnergyPortKeepalive() {
        // TileEntityMachineArcFurnaceLarge re-subscribes all six remote ports every server tick.
        return true;
    }

    @Override
    public long transferPower(long power) {
        return energy.transferPower(power);
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.machineArcFurnaceLarge");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ArcFurnaceMenu(containerId, inventory, this);
    }

    @Override
    public boolean canReceiveLegacyButton(ServerPlayer player, int value, int id) {
        return id == CONTROL_LIQUID_MODE
                && player.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) <= 256.0D;
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_LIQUID_MODE) {
            liquidMode = !liquidMode;
            setChanged();
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntityMachineArcFurnaceLarge#serialize.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeFloat(progress);
        data.writeFloat(lid);
        data.writeBoolean(progressing);
        data.writeBoolean(liquidMode);
        data.writeBoolean(hasMaterial);
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            data.writeByte(electrodeState(items.getStackInSlot(slot)));
        }
        data.writeShort(liquids.size());
        for (MaterialStack stack : liquids) {
            data.writeInt(stack.material.id);
            data.writeInt(stack.amount);
        }
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        // The packet and authoritative process state both use the source normalized fraction.
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        progress = data.readFloat();
        receiveLidSync(data.readFloat());
        progressing = data.readBoolean();
        liquidMode = data.readBoolean();
        hasMaterial = data.readBoolean();
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            syncedElectrodeStates[slot] = data.readByte();
        }
        int materialCount = data.readShort();
        liquids.clear();
        for (int i = 0; i < materialCount; i++) {
            liquids.add(new MaterialStack(Mats.matById.get(data.readInt()), data.readInt()));
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeClientSyncFields(tag);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readClientSyncFields(tag);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            handleClientSyncTag(tag);
        }
    }

    private void writeClientSyncFields(CompoundTag tag) {
        // TileEntityMachineArcFurnaceLarge#serialize after LoadedBase/power.
        // Inventory remains menu/persistence state; the renderer only needs
        // the old electrode state bytes and material queue.
        tag.putFloat(TAG_PROGRESS, progress);
        tag.putFloat(TAG_LID, lid);
        tag.putBoolean(TAG_IS_PROGRESSING, progressing);
        tag.putBoolean(TAG_LIQUID_MODE, liquidMode);
        tag.putBoolean(TAG_HAS_MATERIAL, hasMaterial);
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            tag.putByte(TAG_SYNC_ELECTRODE_PREFIX + slot, electrodeState(items.getStackInSlot(slot)));
        }
        tag.put(TAG_LIQUIDS, Mats.writeList(liquids));
    }

    private void readClientSyncFields(CompoundTag tag) {
        if (tag.contains(TAG_PROGRESS)) {
            progress = readProgress(tag);
        }
        if (tag.contains(TAG_LID)) {
            receiveLidSync(tag.getFloat(TAG_LID));
        }
        if (tag.contains(TAG_IS_PROGRESSING)) {
            progressing = tag.getBoolean(TAG_IS_PROGRESSING);
        }
        if (tag.contains(TAG_LIQUID_MODE)) {
            liquidMode = tag.getBoolean(TAG_LIQUID_MODE);
        }
        if (tag.contains(TAG_HAS_MATERIAL)) {
            hasMaterial = tag.getBoolean(TAG_HAS_MATERIAL);
        }
        for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
            String key = TAG_SYNC_ELECTRODE_PREFIX + slot;
            if (tag.contains(key)) {
                syncedElectrodeStates[slot] = tag.getByte(key);
            }
        }
        if (tag.contains(TAG_LIQUIDS)) {
            liquids.clear();
            liquids.addAll(Mats.readList(tag.getList(TAG_LIQUIDS, net.minecraft.nbt.Tag.TAG_COMPOUND)));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_ITEMS, items);
        int finishedMask = 0;
        for (int slot = SLOT_GRID_START; slot <= SLOT_GRID_END; slot++) {
            if (isFinishedGridSlot(slot)) finishedMask |= 1 << (slot - SLOT_GRID_START);
        }
        tag.putInt(TAG_FINISHED_GRID, finishedMask);
        tag.putBoolean(TAG_BATCH_STARTED, batchStarted);
        tag.putFloat(TAG_PROGRESS, progress);
        tag.putInt(TAG_DELAY, delay);
        tag.putFloat(TAG_LID, lid);
        tag.putBoolean(TAG_LIQUID_MODE, liquidMode);
        tag.putBoolean(TAG_IS_PROGRESSING, progressing);
        tag.putBoolean(TAG_HAS_MATERIAL, hasMaterial);
        tag.put(TAG_LIQUIDS, Mats.writeList(liquids));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadingInventory = true;
        try {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_ITEMS, items);
        } finally {
            loadingInventory = false;
        }
        int finishedMask = tag.getInt(TAG_FINISHED_GRID);
        for (int slot = SLOT_GRID_START; slot <= SLOT_GRID_END; slot++) {
            finishedGrid[slot - SLOT_GRID_START] = (finishedMask & (1 << (slot - SLOT_GRID_START))) != 0
                    && !items.getStackInSlot(slot).isEmpty() ? items.getStackInSlot(slot).copyWithCount(1) : null;
        }
        delay = tag.getInt(TAG_DELAY);
        liquidMode = tag.getBoolean(TAG_LIQUID_MODE);
        progressing = tag.getBoolean(TAG_IS_PROGRESSING);
        hasMaterial = tag.getBoolean(TAG_HAS_MATERIAL);
        float loadedLid = tag.contains(TAG_LID) ? tag.getFloat(TAG_LID) : 1.0F;
        if (level != null && level.isClientSide) {
            receiveLidSync(loadedLid);
            for (int slot = SLOT_ELECTRODE_0; slot <= SLOT_ELECTRODE_2; slot++) {
                syncedElectrodeStates[slot] = electrodeState(items.getStackInSlot(slot));
            }
        } else {
            lid = loadedLid;
            previousLid = lid;
            syncLid = lid;
            lidApproachTicks = 0;
        }
        liquids.clear();
        liquids.addAll(Mats.readList(tag.getList(TAG_LIQUIDS, net.minecraft.nbt.Tag.TAG_COMPOUND)));
        upgradeSlotCache.invalidate();
        upgrade = upgradeLevels().getLevel(UpgradeType.SPEED);
        progress = readProgress(tag);
        batchStarted = tag.contains(TAG_BATCH_STARTED) ? tag.getBoolean(TAG_BATCH_STARTED)
                : delay <= 0 && (progress > 0.0F || lid == 0.0F);
    }

    private float readProgress(CompoundTag tag) {
        // Read saves from this port's former tick-counter representation without altering new float saves.
        return tag.contains(TAG_PROGRESS, net.minecraft.nbt.Tag.TAG_INT)
                ? (float) tag.getInt(TAG_PROGRESS) / processTime() : tag.getFloat(TAG_PROGRESS);
    }

    private void receiveLidSync(float targetLid) {
        syncLid = targetLid;
        if (targetLid != 0.0F && targetLid != 1.0F) {
            lidApproachTicks = 2;
        } else {
            lid = targetLid;
            lidApproachTicks = 0;
        }
    }

    private LegacyMachineUpgradeManager.Levels upgradeLevels() {
        return upgradeSlotCache.get(items, SLOT_UPGRADE, SLOT_UPGRADE, VALID_UPGRADES);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItemHandler = LazyOptional.of(() -> items);
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);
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

    private final class AccessibleItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return 28;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int mapped = map(slot);
            if (!isLoaded()) return stack;
            if (mapped < SLOT_ELECTRODE_0 || (mapped > SLOT_ELECTRODE_2 && mapped < SLOT_QUEUE_START)) {
                return stack;
            }
            if (mapped >= SLOT_GRID_START && mapped <= SLOT_GRID_END) {
                return stack;
            }
            return items.insertItem(mapped, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = map(slot);
            if (!isLoaded() || mapped < 0) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = items.getStackInSlot(mapped);
            if (mapped <= SLOT_ELECTRODE_2) {
                return lid >= 1.0F && !isFreshElectrode(stack) ? items.extractItem(mapped, amount, simulate)
                        : ItemStack.EMPTY;
            }
            if (mapped >= SLOT_GRID_START && mapped <= SLOT_GRID_END) {
                return lid > 0.0F && (isFinishedGridSlot(mapped) || level == null || findRecipe(level, stack) == null)
                        ? items.extractItem(mapped, amount, simulate)
                        : ItemStack.EMPTY;
            }
            if (mapped >= SLOT_QUEUE_START) {
                return level == null || findRecipe(level, stack) == null
                        ? items.extractItem(mapped, amount, simulate)
                        : ItemStack.EMPTY;
            }
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? 0 : items.getSlotLimit(mapped);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int mapped = map(slot);
            return isLoaded() && (mapped >= SLOT_ELECTRODE_0 && mapped <= SLOT_ELECTRODE_2
                    || mapped >= SLOT_QUEUE_START) && items.isItemValid(mapped, stack);
        }

        private int map(int slot) {
            if (slot >= 0 && slot <= 2) {
                return slot;
            }
            if (slot >= 3 && slot <= 22) {
                return SLOT_GRID_START + slot - 3;
            }
            if (slot >= 23 && slot <= 27) {
                return SLOT_QUEUE_START + slot - 23;
            }
            return -1;
        }
    }

    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }
}
