package com.hbm.ntm.blockentity;

import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.MachineFluidSender;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.MiningLaserMenu;
import com.hbm.ntm.network.HbmGuiControlSecurity;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipeRuntime;
import com.hbm.ntm.recipe.StackRecipeCache;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MiningLaserBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, MachineFluidSender, HbmLegacyButtonReceiver,
        ProductionMachineHost {
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_UPGRADE_START = 1;
    public static final int SLOT_UPGRADE_END = 8;
    public static final int SLOT_OUTPUT_START = 9;
    public static final int SLOT_OUTPUT_END = 29;
    public static final int SLOT_COUNT = 30;
    public static final int CONTROL_TOGGLE = 0;

    public static final long MAX_POWER = 100_000_000L;
    public static final int BASE_CONSUMPTION = 10_000;
    public static final int OIL_CAPACITY = 64_000;
    private static final String TAG_ITEMS = "items";
    private static final String TAG_NAME = "name";
    private static final String TAG_POWER = "power";
    private static final String TAG_IS_ON = "isOn";
    private static final String TAG_TARGET_X = "targetX";
    private static final String TAG_TARGET_Y = "targetY";
    private static final String TAG_TARGET_Z = "targetZ";
    private static final String TAG_LAST_TARGET_X = "lastTargetX";
    private static final String TAG_LAST_TARGET_Y = "lastTargetY";
    private static final String TAG_LAST_TARGET_Z = "lastTargetZ";
    private static final String TAG_BEAM = "beam";
    private static final String TAG_BREAK_PROGRESS = "breakProgress";
    private static final String TAG_BREAK_BLOCK = "breakBlock";
    private static final String TAG_REDSTONE_POWERED = "redstonePowered";
    // Vanilla indexes visible cracks by breaker ID. Nearby positions can have identical BlockPos hashes.
    private static final AtomicInteger NEXT_BREAKER_ID = new AtomicInteger(Integer.MIN_VALUE);
    public static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.ofEntries(
            Map.entry(UpgradeType.SPEED, 12),
            Map.entry(UpgradeType.POWER, 12),
            Map.entry(UpgradeType.EFFECT, 12),
            Map.entry(UpgradeType.OVERDRIVE, 9),
            Map.entry(UpgradeType.FORTUNE, 3),
            Map.entry(UpgradeType.SMELTER, 1),
            Map.entry(UpgradeType.NULLIFIER, 1),
            Map.entry(UpgradeType.SHREDDER, 1),
            Map.entry(UpgradeType.CENTRIFUGE, 1),
            Map.entry(UpgradeType.CRYSTALLIZER, 1),
            Map.entry(UpgradeType.SCREM, 1));

    private final HbmFluidTank oilTank;
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_END - SLOT_UPGRADE_START + 1);
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot >= SLOT_UPGRADE_START && slot <= SLOT_UPGRADE_END) {
                upgradeSlotCache.invalidate();
            }
            com.hbm.ntm.util.LegacyUpgradeSlotSound.playIfUpgrade(MiningLaserBlockEntity.this, slot,
                    getStackInSlot(slot), SLOT_UPGRADE_START, SLOT_UPGRADE_END, 1.5D, 1.0F, 1.0F);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot == SLOT_BATTERY) {
                return HbmInventoryMenuHelper.isLegacyBatteryItem(stack);
            }
            if (slot >= SLOT_UPGRADE_START && slot <= SLOT_UPGRADE_END) {
                return stack.getItem() instanceof ItemMachineUpgrade;
            }
            return false;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);

    private boolean isOn;
    private boolean redstonePowered;
    private int targetX;
    private int targetY;
    private int targetZ;
    private int lastTargetX;
    private int lastTargetY;
    private int lastTargetZ;
    private boolean beam;
    private double breakProgress;
    private double clientBreakProgress;
    @Nullable
    private Block breakBlock;
    private final int breakerId = NEXT_BREAKER_ID.getAndIncrement();
    @Nullable
    private BlockPos crackTarget;
    private int speedLevel;
    private int powerLevel;
    private int effectLevel;
    private int overdriveLevel;
    private int fortuneLevel;
    private boolean smelterUpgrade;
    private boolean nullifierUpgrade;
    private boolean shredderUpgrade;
    private boolean centrifugeUpgrade;
    private boolean crystallizerUpgrade;
    private boolean scremUpgrade;
    @Nullable
    private String customName;

    public MiningLaserBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L),
                new HbmFluidTank(HbmFluids.OIL, OIL_CAPACITY));
    }

    private MiningLaserBlockEntity(BlockPos pos, BlockState state, HbmEnergyStorage energy, HbmFluidTank oilTank) {
        super(ModBlockEntities.MINING_LASER.get(), pos, state, energy, List.of(oilTank));
        energy.bindMachineReceiver(this);
        this.oilTank = oilTank;
        this.oilTank.conform(new HbmFluidStack(HbmFluids.OIL, 0));
        this.targetX = pos.getX();
        this.targetY = pos.getY() - 2;
        this.targetZ = pos.getZ();
        this.lastTargetX = targetX;
        this.lastTargetY = targetY;
        this.lastTargetZ = targetZ;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MiningLaserBlockEntity laser) {
        if (level.isClientSide) {
            return;
        }
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, laser);
        long oldPower = laser.energy.getPower();
        int oldOil = laser.oilTank.getFill();
        boolean oldBeam = laser.beam;
        boolean oldRedstone = laser.redstonePowered;

        long charged = HbmEnergyUtil.chargeStorageFromItem(laser.items.getStackInSlot(SLOT_BATTERY),
                laser.energy, laser.energy.getReceiverSpeed());
        laser.oilTank.setTankType(HbmFluids.OIL);
        laser.tryProvideFluidToPorts(laser.oilTank.getTankType(), laser.oilTank.getPressure(), laser);

        // The previous tick's endpoint is for beam interpolation only. Overdrive can
        // change the actual work target several times before the next packet.
        laser.lastTargetX = laser.targetX;
        laser.lastTargetY = laser.targetY;
        laser.lastTargetZ = laser.targetZ;
        laser.redstonePowered = laser.isMultiblockRedstonePowered(level, pos);
        laser.updateUpgrades();

        if (laser.isOn && !laser.redstonePowered) {
            laser.runCycles((ServerLevel) level);
        } else {
            laser.setTarget(laser.targetX, pos.getY() - 2, laser.targetZ);
            laser.beam = false;
        }
        laser.updateCracks(level);

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            laser.tryFillContainer(level, pos.relative(direction, 2));
        }
        laser.networkPackNT(250);
        boolean changed = charged != 0 || oldPower != laser.energy.getPower()
                || oldOil != laser.oilTank.getFill()
                || oldBeam != laser.beam
                || oldRedstone != laser.redstonePowered
                || laser.lastTargetY != laser.targetY;
        if (changed) {
            laser.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, MiningLaserBlockEntity laser) {
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            return;
        }
        laser.clientBreakProgress = laser.breakProgress;
    }

    private void updateUpgrades() {
        var upgrades = upgradeSlotCache.get(items, SLOT_UPGRADE_START, SLOT_UPGRADE_END,
                VALID_UPGRADES);
        speedLevel = upgrades.getLevel(UpgradeType.SPEED);
        powerLevel = upgrades.getLevel(UpgradeType.POWER);
        effectLevel = upgrades.getLevel(UpgradeType.EFFECT);
        overdriveLevel = upgrades.getLevel(UpgradeType.OVERDRIVE);
        fortuneLevel = upgrades.getLevel(UpgradeType.FORTUNE);
        smelterUpgrade = upgrades.getLevel(UpgradeType.SMELTER) > 0;
        nullifierUpgrade = upgrades.getLevel(UpgradeType.NULLIFIER) > 0;
        shredderUpgrade = upgrades.getLevel(UpgradeType.SHREDDER) > 0;
        centrifugeUpgrade = upgrades.getLevel(UpgradeType.CENTRIFUGE) > 0;
        crystallizerUpgrade = upgrades.getLevel(UpgradeType.CRYSTALLIZER) > 0;
        scremUpgrade = upgrades.getLevel(UpgradeType.SCREM) > 0;
    }

    private void runCycles(ServerLevel level) {
        int top = worldPosition.getY() - 2;
        int bottom = level.getMinBuildHeight();
        if (top <= bottom) {
            beam = false;
            return;
        }
        int cycles = 1 + overdriveLevel;
        int speed = 1 + speedLevel;
        int fortune = fortuneLevel;
        int range = getRange();
        int consumption = getAdjustedConsumption();
        BlockPos target = null;
        BlockState targetState = null;
        for (int i = 0; i < cycles; i++) {
            if (energy.getPower() < consumption) {
                beam = false;
                break;
            }
            energy.setPower(energy.getPower() - consumption);
            // Until a block breaks there is no world change between paid cycles.
            if (targetState == null) {
                if (targetY <= bottom || targetY > top) {
                    setTarget(targetX, top, targetZ);
                }
                targetState = scan(level, range);
                target = new BlockPos(targetX, targetY, targetZ);
                beam = targetState != null;
                if (!beam) {
                    // On descent the old laser clears liquid at the new endpoint.
                    // A removed range upgrade must not let it reach outside the new footprint.
                    if (targetY > bottom && Math.abs(targetX - worldPosition.getX()) <= range
                            && Math.abs(targetZ - worldPosition.getZ()) <= range
                            && isLiquid(level.getBlockState(target))
                            && level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) {
                        buildDam(level, target);
                    }
                    continue;
                }
                // A player or another machine can replace the block between ticks.
                // Changing a property of the same block (e.g. lit redstone ore) is harmless.
                if (breakBlock != null && !targetState.is(breakBlock)) resetProgress();
                breakBlock = targetState.getBlock();
            }
            breakProgress += getBreakSpeed(level, target, targetState, speed);
            clientBreakProgress = Math.min(breakProgress, 1.0D);
            // Repeated fractions such as 30 * (1 / 30) can land just below one.
            if (breakProgress >= 1.0D - 1.0E-12D) {
                breakTargetBlock(level, target, targetState, fortune);
                resetProgress();
                targetState = null;
            }
        }
    }

    private void resetProgress() {
        breakProgress = clientBreakProgress = 0.0D;
        breakBlock = null;
    }

    private void setTarget(int x, int y, int z) {
        if (x != targetX || y != targetY || z != targetZ) {
            resetProgress();
            targetX = x;
            targetY = y;
            targetZ = z;
        }
    }

    @Nullable
    private BlockState scan(ServerLevel level, int range) {
        BlockPos.MutableBlockPos candidate = new BlockPos.MutableBlockPos();
        for (int x = -range; x <= range; x++) {
            for (int z = -range; z <= range; z++) {
                candidate.set(worldPosition.getX() + x, targetY, worldPosition.getZ() + z);
                BlockState state = level.getBlockState(candidate);
                if (canBreak(level, candidate, state)) {
                    setTarget(candidate.getX(), targetY, candidate.getZ());
                    return state;
                }
            }
        }
        setTarget(targetX, targetY - 1, targetZ);
        return null;
    }

    private void updateCracks(Level level) {
        BlockPos current = beam && breakProgress > 0 ? new BlockPos(targetX, targetY, targetZ) : null;
        if (crackTarget != null && !crackTarget.equals(current)) {
            clearCracks(level);
        }
        if (current != null) {
            crackTarget = current;
            level.destroyBlockProgress(breakerId, current, (int) (breakProgress * 10));
        }
    }

    private void clearCracks(Level level) {
        if (crackTarget != null) {
            level.destroyBlockProgress(breakerId, crackTarget, -1);
            crackTarget = null;
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) clearCracks(server);
        super.setRemoved();
    }

    private void breakTargetBlock(ServerLevel level, BlockPos target, BlockState state, int fortune) {
        List<ItemStack> drops = processBlockDrops(level, target, state, fortune);
        if (!level.destroyBlock(target, false)) {
            return;
        }
        for (ItemStack drop : drops) {
            Block.popResource(level, target, drop);
        }
        suckDrops(level, target);
        buildDam(level, target);
        if (scremUpgrade) {
            level.playSound(null, target, com.hbm.ntm.registry.ModSounds.BLOCK_SCREM.get(),
                    SoundSource.BLOCKS, 2000.0F, 1.0F);
        }
    }

    private void tryFillContainer(Level level, BlockPos target) {
        BlockState state = level.getBlockState(target);
        BlockEntity receiver = level.getBlockEntity(target);
        boolean vanilla = state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST) || state.is(Blocks.HOPPER);
        StorageCrateBlockEntity crate = receiver instanceof StorageCrateBlockEntity storage
                && storage.kind() != StorageCrateBlockEntity.Kind.TUNGSTEN ? storage : null;
        if ((!vanilla || !(receiver instanceof Container)) && crate == null) return;
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            int before = stack.getCount();
            ItemStack remainder = crate != null
                    ? com.hbm.ntm.util.HbmInventoryUtil.tryAddItemToInventory(crate.getItems(), stack)
                    : com.hbm.ntm.util.HbmInventoryUtil.tryAddItemToInventory((Container) receiver, stack);
            if (remainder.getCount() < before) {
                items.setStackInSlot(slot, remainder);
                receiver.setChanged();
                setChanged();
                return;
            }
        }
    }

    private void buildDam(ServerLevel level, BlockPos target) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = target.relative(direction);
            if (isLiquid(level.getBlockState(neighbor))) {
                level.setBlock(neighbor, ModBlocks.BARRICADE.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private List<ItemStack> processBlockDrops(ServerLevel level, BlockPos target, BlockState state, int fortune) {
        ItemStack blockStack = state.getBlock().asItem() instanceof com.hbm.ntm.item.LegacyStateBlockItem item
                ? item.stackForState(state) : new ItemStack(state.getBlock().asItem());
        if (!blockStack.isEmpty() && hasCrystallizerUpgrade()) {
            List<ItemStack> processed = processCrystallizerDrop(level, blockStack);
            if (processed != null && !processed.isEmpty()) {
                return processed;
            }
        } else if (!blockStack.isEmpty() && hasCentrifugeUpgrade()) {
            List<ItemStack> processed = processItemMachineDrop(level, ItemProcessingRecipe.Machine.CENTRIFUGE,
                    blockStack, false);
            // Source only disables normal drops inside its non-null output-slot loop.
            if (processed != null && !processed.isEmpty()) {
                return processed;
            }
        } else if (!blockStack.isEmpty() && hasShredderUpgrade()) {
            List<ItemStack> processed = processItemMachineDrop(level, ItemProcessingRecipe.Machine.SHREDDER,
                    blockStack, true);
            if (processed != null) {
                return processed;
            }
        } else if (!blockStack.isEmpty() && hasSmelterUpgrade()) {
            SmeltingRecipe recipe = StackRecipeCache.smelting(level, blockStack)
                    .orElse(null);
            if (recipe != null) {
                return List.of(recipe.getResultItem(level.registryAccess()).copy());
            }
        }
        ItemStack tool = ItemStack.EMPTY;
        if (fortune > 0) {
            tool = new ItemStack(Items.DIAMOND_PICKAXE);
            tool.enchant(Enchantments.BLOCK_FORTUNE, fortune);
        }
        return Block.getDrops(state, level, target, level.getBlockEntity(target), null, tool);
    }

    @Nullable
    private List<ItemStack> processCrystallizerDrop(ServerLevel level, ItemStack blockStack) {
        // One mined block supplies one recipe input, even for datapack overrides.
        ItemProcessingRecipe recipe = ItemProcessingRecipeRuntime.findForSlot(level, ItemProcessingRecipe.Machine.CRYSTALLIZER,
                blockStack, HbmFluids.PEROXIDE, 1);
        if (recipe == null) {
            recipe = ItemProcessingRecipeRuntime.findForSlot(level, ItemProcessingRecipe.Machine.CRYSTALLIZER,
                    blockStack, HbmFluids.SULFURIC_ACID, 1);
        }
        return recipe == null ? null : recipe.rollOutputStacks(level.random);
    }

    @Nullable
    private List<ItemStack> processItemMachineDrop(ServerLevel level, ItemProcessingRecipe.Machine machine,
            ItemStack blockStack, boolean ignoreScrapOutput) {
        ItemProcessingRecipe recipe = ItemProcessingRecipeRuntime.findForSlot(level, machine, blockStack, null, 1);
        if (recipe == null) {
            return null;
        }
        List<ItemStack> outputs = recipe.rollOutputStacks(level.random);
        if (ignoreScrapOutput && outputs.stream().allMatch(stack -> stack.is(ModItems.SCRAP.get()))) {
            return null;
        }
        return outputs;
    }

    private void suckDrops(ServerLevel level, BlockPos target) {
        Vec3 center = Vec3.atCenterOf(target);
        AABB itemsBox = AABB.ofSize(center, 6.0D, 2.0D, 6.0D);
        for (ItemEntity entity : level.getEntitiesOfClass(ItemEntity.class, itemsBox)) {
            if (!entity.isAlive()) {
                continue;
            }
            ItemStack stack = entity.getItem();
            if (hasNullifierUpgrade() && isNullifiedDrop(stack)) {
                entity.discard();
                continue;
            }
            if (stack.isEmpty()) {
                entity.discard();
                continue;
            }
            if (isOilOreDrop(stack)) {
                oilTank.setTankType(HbmFluids.OIL);
                oilTank.setFill(Math.min(oilTank.getFill() + 500, oilTank.getMaxFill()));
                entity.discard();
                continue;
            }
            ItemStack remaining = insertIntoOutputs(stack.copy());
            if (remaining.isEmpty()) {
                entity.discard();
            } else if (remaining.getCount() != stack.getCount()) {
                entity.setItem(remaining);
            }
        }
        AABB mobBox = AABB.ofSize(center, 2.0D, 2.0D, 2.0D);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, mobBox)) {
            entity.setSecondsOnFire(5);
        }
    }

    private ItemStack insertIntoOutputs(ItemStack stack) {
        // Source suckDrops writes its own outputs directly; the automation
        // insertion filter deliberately rejects these same output slots.
        return com.hbm.ntm.util.HbmInventoryUtil.tryAddItemToHandlerUnchecked(
                items, SLOT_OUTPUT_START, SLOT_OUTPUT_END, stack);
    }

    private boolean isMultiblockRedstonePowered(Level level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos proxy = pos.relative(direction, 2);
            BlockPos check = proxy.relative(direction.getOpposite());
            if (level.hasNeighborSignal(check)) {
                return true;
            }
        }
        return false;
    }

    private static boolean canBreak(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir()
                && !(state.getBlock() instanceof com.hbm.ntm.block.LegacyGasBlock)
                && !isLiquid(state)
                && !state.is(Blocks.BEDROCK)
                && com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, level, pos) >= 0.0F;
    }

    private static boolean isLiquid(BlockState state) {
        return com.hbm.ntm.explosion.LegacyExplosionFluidCleanup.isLegacyLiquidBlock(state);
    }

    private double getBreakSpeed(ServerLevel level, BlockPos target, BlockState state, int speed) {
        float hardness = com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, level, target) * 15.0F / speed;
        return hardness == 0.0F ? 1.0D : 1.0D / hardness;
    }

    public int getRange() {
        return 1 + effectLevel * 2;
    }

    public int getWidth() {
        return 1 + getRange() * 2;
    }

    public int getAdjustedConsumption() {
        return BASE_CONSUMPTION
                - (BASE_CONSUMPTION * powerLevel / 16)
                + (BASE_CONSUMPTION * speedLevel / 16);
    }

    private boolean hasSmelterUpgrade() {
        return smelterUpgrade;
    }

    private boolean hasNullifierUpgrade() {
        return nullifierUpgrade;
    }

    private boolean hasShredderUpgrade() {
        return shredderUpgrade;
    }

    private boolean hasCentrifugeUpgrade() {
        return centrifugeUpgrade;
    }

    private boolean hasCrystallizerUpgrade() {
        return crystallizerUpgrade;
    }

    private static boolean isNullifiedDrop(ItemStack stack) {
        return stack.is(Blocks.DIRT.asItem())
                || stack.is(Blocks.STONE.asItem())
                || stack.is(Blocks.COBBLESTONE.asItem())
                // Deepslate and its normal mining result are the modern deep-world
                // equivalents of the old stone/cobblestone cleanup pair.
                || stack.is(Blocks.DEEPSLATE.asItem())
                || stack.is(Blocks.COBBLED_DEEPSLATE.asItem())
                || stack.is(Blocks.SAND.asItem())
                || stack.is(Blocks.SANDSTONE.asItem())
                || stack.is(Blocks.GRAVEL.asItem())
                || isLegacyBlockDrop(stack, "basalt")
                || isLegacyBlockDrop(stack, "stone_gneiss")
                || stack.is(net.minecraft.world.item.Items.FLINT)
                || stack.is(net.minecraft.world.item.Items.SNOWBALL)
                || stack.is(net.minecraft.world.item.Items.WHEAT_SEEDS);
    }

    private static boolean isLegacyBlockDrop(ItemStack stack, String legacyBlockId) {
        RegistryObject<? extends Block> block = ModBlocks.legacyBlock(legacyBlockId);
        return block != null && block.isPresent() && stack.is(block.get().asItem());
    }

    private static boolean isOilOreDrop(ItemStack stack) {
        RegistryObject<? extends Block> oilOre = ModBlocks.legacyBlock("ore_oil");
        return oilOre != null && oilOre.isPresent() && stack.is(oilOre.get().asItem());
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmFluidTank getOilTank() {
        return oilTank;
    }

    public long getPower() {
        return energy.getPower();
    }

    public long getMaxPower() {
        return energy.getMaxPower();
    }

    public boolean isOn() {
        return isOn;
    }

    public boolean isRedstonePowered() {
        return redstonePowered;
    }

    public boolean hasBeam() {
        return beam;
    }

    public double getBreakProgress() {
        return clientBreakProgress;
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntityMachineMiningLaser#serialize.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeInt(lastTargetX);
        data.writeInt(lastTargetY);
        data.writeInt(lastTargetZ);
        data.writeInt(targetX);
        data.writeInt(targetY);
        data.writeInt(targetZ);
        data.writeBoolean(beam);
        data.writeBoolean(isOn);
        data.writeDouble(clientBreakProgress);
        LegacyFluidTankPacket.write(data, oilTank);
        data.writeBoolean(redstonePowered);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        lastTargetX = data.readInt();
        lastTargetY = data.readInt();
        lastTargetZ = data.readInt();
        targetX = data.readInt();
        targetY = data.readInt();
        targetZ = data.readInt();
        beam = data.readBoolean();
        isOn = data.readBoolean();
        clientBreakProgress = breakProgress = data.readDouble();
        LegacyFluidTankPacket.read(data, oilTank);
        redstonePowered = data.readBoolean();
    }

    public int getTargetX() {
        return targetX;
    }

    public int getTargetY() {
        return targetY;
    }

    public int getTargetZ() {
        return targetZ;
    }

    public int getLastTargetX() {
        return lastTargetX;
    }

    public int getLastTargetY() {
        return lastTargetY;
    }

    public int getLastTargetZ() {
        return lastTargetZ;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public AABB getRenderBoundingBox() {
        AABB box = super.getRenderBoundingBox().inflate(1.0D);
        if (!beam) {
            return box;
        }
        return box.minmax(beamRenderBoundingBox(targetX, targetY, targetZ))
                .minmax(beamRenderBoundingBox(lastTargetX, lastTargetY, lastTargetZ));
    }

    private AABB beamRenderBoundingBox(int x, int y, int z) {
        Vec3 vector = new Vec3(
                x - worldPosition.getX(),
                y - worldPosition.getY() + 3.0D,
                z - worldPosition.getZ());
        Vec3 normal = vector.normalize().scale(1.5D);
        Vec3 beamVector = vector.subtract(normal);
        Vec3 start = new Vec3(
                worldPosition.getX() + 0.5D + normal.x,
                worldPosition.getY() - 2.0D + normal.y,
                worldPosition.getZ() + 0.5D + normal.z);
        return new AABB(start, start.add(beamVector)).inflate(2.0D);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(oilTank);
    }

    @Override
    public void onMachineFluidTransfer() {
        onFluidContentsChanged();
    }

    @Override
    public long transferPower(long power) {
        return energy.transferPower(power);
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        return List.of(EnergyPort.of(0, 2, 0, Direction.UP));
    }

    @Override
    protected boolean shouldRefreshEnergyPortSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return List.of(
                FluidPort.of(2, 0, 0, Direction.EAST),
                FluidPort.of(-2, 0, 0, Direction.WEST),
                FluidPort.of(0, 0, 2, Direction.SOUTH),
                FluidPort.of(0, 0, -2, Direction.NORTH));
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityMachineMiningLaser retried its four remote OIL outputs
        // during every legacy server tick.
        return true;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.OUTPUT;
    }

    @Override
    public Component getDisplayName() {
        return customName != null && !customName.isBlank()
                ? Component.literal(customName)
                : Component.translatable("container.miningLaser");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MiningLaserMenu(containerId, inventory, this);
    }

    @Override
    public boolean canReceiveLegacyButton(ServerPlayer player, int value, int id) {
        return id == CONTROL_TOGGLE && HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, this);
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_TOGGLE) {
            isOn = !isOn;
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, TAG_ITEMS, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_NAME, customName);
        }
        tag.putLong(TAG_POWER, energy.getPower());
        tag.putBoolean(TAG_IS_ON, isOn);
        oilTank.writeToNbt(tag, "oil");
        tag.putInt(TAG_TARGET_X, targetX);
        tag.putInt(TAG_TARGET_Y, targetY);
        tag.putInt(TAG_TARGET_Z, targetZ);
        tag.putInt(TAG_LAST_TARGET_X, lastTargetX);
        tag.putInt(TAG_LAST_TARGET_Y, lastTargetY);
        tag.putInt(TAG_LAST_TARGET_Z, lastTargetZ);
        tag.putBoolean(TAG_BEAM, beam);
        tag.putDouble(TAG_BREAK_PROGRESS, breakProgress);
        if (breakProgress > 0 && breakBlock != null) {
            tag.putString(TAG_BREAK_BLOCK, BuiltInRegistries.BLOCK.getKey(breakBlock).toString());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadInventory(tag);
        customName = tag.contains(TAG_NAME, Tag.TAG_STRING) ? tag.getString(TAG_NAME) : null;
        if (tag.contains(TAG_POWER)) {
            energy.setPower(tag.getLong(TAG_POWER));
        }
        if (hasTankTag(tag, "oil")) {
            oilTank.readFromNbt(tag, "oil");
        }
        isOn = tag.getBoolean(TAG_IS_ON);
        targetX = tag.contains(TAG_TARGET_X) ? tag.getInt(TAG_TARGET_X) : worldPosition.getX();
        targetY = tag.contains(TAG_TARGET_Y) ? tag.getInt(TAG_TARGET_Y) : worldPosition.getY() - 2;
        targetZ = tag.contains(TAG_TARGET_Z) ? tag.getInt(TAG_TARGET_Z) : worldPosition.getZ();
        lastTargetX = tag.contains(TAG_LAST_TARGET_X) ? tag.getInt(TAG_LAST_TARGET_X) : targetX;
        lastTargetY = tag.contains(TAG_LAST_TARGET_Y) ? tag.getInt(TAG_LAST_TARGET_Y) : targetY;
        lastTargetZ = tag.contains(TAG_LAST_TARGET_Z) ? tag.getInt(TAG_LAST_TARGET_Z) : targetZ;
        beam = tag.getBoolean(TAG_BEAM);
        breakProgress = tag.getDouble(TAG_BREAK_PROGRESS);
        clientBreakProgress = breakProgress;
        // Existing saves only know the position. Bind those on the first matching scan.
        ResourceLocation blockId = tag.contains(TAG_BREAK_BLOCK, Tag.TAG_STRING)
                ? ResourceLocation.tryParse(tag.getString(TAG_BREAK_BLOCK)) : null;
        breakBlock = blockId == null ? null : BuiltInRegistries.BLOCK.get(blockId);
        upgradeSlotCache.invalidate();
        updateUpgrades();
    }

    /**
     * TileEntityMachineMiningLaser#serialize carried its target interpolation
     * and beam state in addition to the loaded-tile energy/tank state.  The
     * base update tag only has the latter, which made a newly watched laser
     * render from its placement defaults until its next binary packet.
     */
    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeClientRuntimeState(tag);
        return tag;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readClientRuntimeState(tag);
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
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            handleClientSyncTag(tag);
        }
    }

    private void writeClientRuntimeState(CompoundTag tag) {
        tag.putInt(TAG_TARGET_X, targetX);
        tag.putInt(TAG_TARGET_Y, targetY);
        tag.putInt(TAG_TARGET_Z, targetZ);
        tag.putInt(TAG_LAST_TARGET_X, lastTargetX);
        tag.putInt(TAG_LAST_TARGET_Y, lastTargetY);
        tag.putInt(TAG_LAST_TARGET_Z, lastTargetZ);
        tag.putBoolean(TAG_BEAM, beam);
        tag.putBoolean(TAG_IS_ON, isOn);
        tag.putDouble(TAG_BREAK_PROGRESS, breakProgress);
        tag.putBoolean(TAG_REDSTONE_POWERED, redstonePowered);
    }

    private void readClientRuntimeState(CompoundTag tag) {
        if (tag.contains(TAG_TARGET_X)) {
            targetX = tag.getInt(TAG_TARGET_X);
        }
        if (tag.contains(TAG_TARGET_Y)) {
            targetY = tag.getInt(TAG_TARGET_Y);
        }
        if (tag.contains(TAG_TARGET_Z)) {
            targetZ = tag.getInt(TAG_TARGET_Z);
        }
        if (tag.contains(TAG_LAST_TARGET_X)) {
            lastTargetX = tag.getInt(TAG_LAST_TARGET_X);
        }
        if (tag.contains(TAG_LAST_TARGET_Y)) {
            lastTargetY = tag.getInt(TAG_LAST_TARGET_Y);
        }
        if (tag.contains(TAG_LAST_TARGET_Z)) {
            lastTargetZ = tag.getInt(TAG_LAST_TARGET_Z);
        }
        if (tag.contains(TAG_BEAM)) {
            beam = tag.getBoolean(TAG_BEAM);
        }
        if (tag.contains(TAG_IS_ON)) {
            isOn = tag.getBoolean(TAG_IS_ON);
        }
        if (tag.contains(TAG_BREAK_PROGRESS)) {
            breakProgress = tag.getDouble(TAG_BREAK_PROGRESS);
            clientBreakProgress = breakProgress;
        }
        if (tag.contains(TAG_REDSTONE_POWERED)) {
            redstonePowered = tag.getBoolean(TAG_REDSTONE_POWERED);
        }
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
            return 21;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = map(slot);
            return !isLoaded() || mapped < 0 ? ItemStack.EMPTY : items.extractItem(mapped, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? 0 : items.getSlotLimit(mapped);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return false;
        }

        private int map(int slot) {
            return slot >= 0 && slot < 21 ? SLOT_OUTPUT_START + slot : -1;
        }
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_ITEMS, Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        } else if (tag.contains(TAG_ITEMS, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_ITEMS, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }
}
