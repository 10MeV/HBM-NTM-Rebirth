package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.block.LegacyTallPlantBlock;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidCopiable;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.util.HarvestOutputInventory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

public class AutosawBlockEntity extends HbmFluidNetworkBlockEntity
        implements HbmStandardFluidReceiver, LegacyLookOverlayProvider {
    private static final net.minecraft.tags.TagKey<Block> SOURCE_DOMAIN = sourceMaterial("vanilla/source_domain");
    private static final int MIN_DIST = 2;
    private static final int MAX_DIST = 9;
    private static final int FELL_HORIZONTAL_RANGE = 10;
    private static final int FELL_BFS_RADIUS = MAX_DIST + FELL_HORIZONTAL_RANGE;
    private static final int FELL_VERTICAL_RANGE = 32;
    private static final int FELL_MAX_BASE_DEPTH = FELL_VERTICAL_RANGE / 2;
    private static final int REPLANT_SCAN_BUDGET = 128;
    private static final int REPLANT_PLACE_BUDGET = 8;
    private static final int REPLANT_INTERVAL = 10;
    private static final List<BlockPos> REPLANT_OFFSETS = createReplantOffsets();
    private static final int TANK_CAPACITY = 100;
    private static final double CUT_ANGLE = 5.0D * Mth.DEG_TO_RAD;
    private static final int[][] EIGHTEEN_DIRS = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1},
            {1, 1, 0}, {1, -1, 0}, {-1, 1, 0}, {-1, -1, 0},
            {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
            {0, 1, 1}, {0, 1, -1}, {0, -1, 1}, {0, -1, -1}
    };
    private static final List<FluidType> FUELS = List.of(
            HbmFluids.WOODOIL,
            HbmFluids.ETHANOL,
            HbmFluids.FISHOIL,
            HbmFluids.HEAVYOIL,
            HbmFluids.COALCREOSOTE);
    private static final List<FluidPort> FLUID_PORTS = List.of(
            FluidPort.of(0, 0, -1, Direction.NORTH),
            FluidPort.of(0, 0, 1, Direction.SOUTH),
            FluidPort.of(-1, 0, 0, Direction.WEST),
            FluidPort.of(1, 0, 0, Direction.EAST),
            FluidPort.of(0, -1, 0, Direction.DOWN));

    private final HbmFluidTank tank;
    private final List<ItemStack> replantSaplings = new ArrayList<>();
    private int replantCursor;
    private int replantCooldown;
    private final HarvestOutputInventory outputs = new HarvestOutputInventory(this, this::prepareHarvestDrop);
    private LazyOptional<IItemHandler> bottomItems = LazyOptional.of(outputs::bottomHandler);
    private boolean suspended;
    private boolean on;
    private int forceSkip;
    private int sawState;
    private float yaw;
    private float lastYaw;
    private float pitch;
    private float lastPitch;
    private float spin;
    private float lastSpin;
    private float targetYaw;
    private float targetPitch;
    private int turnProgress;
    private Object audioLoop;
    private float audioPitch = 1.0F;

    public AutosawBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.WOODOIL, TANK_CAPACITY));
    }

    private AutosawBlockEntity(BlockPos pos, BlockState state, HbmFluidTank tank) {
        super(ModBlockEntities.AUTOSAW.get(), pos, state, List.of(tank));
        this.tank = tank;
        this.tank.conform(new HbmFluidStack(HbmFluids.WOODOIL, 0));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AutosawBlockEntity autosaw) {
        if (level.isClientSide) {
            return;
        }
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, autosaw);
        autosaw.outputs.flushPending();
        boolean oldOn = autosaw.on;
        int oldFill = autosaw.tank.getFill();
        if (autosaw.suspended || !autosaw.acceptsFuel(autosaw.tank.getTankType())) {
            autosaw.on = false;
        } else if (level.getGameTime() % 20L == 0L) {
            autosaw.on = autosaw.tank.drain(1, false) > 0;
            if (autosaw.tank.getTankType() != HbmFluids.NONE) {
                autosaw.refreshTrackedReceiverFluidPorts(autosaw.tank, autosaw);
            }
        }
        if (autosaw.on && !autosaw.suspended) {
            if (!autosaw.replantSaplings.isEmpty() && --autosaw.replantCooldown <= 0) {
                autosaw.replantCooldown = REPLANT_INTERVAL;
                autosaw.replant(level);
            }
            try (var ignored = autosaw.outputs.capture(level)) {
                autosaw.runSaw(level, pos);
            }
        }
        autosaw.networkPackNT(20);
        if (oldOn != autosaw.on || oldFill != autosaw.tank.getFill()) {
            autosaw.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AutosawBlockEntity autosaw) {
        boolean skipAnimation = LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos);
        if (skipAnimation) {
            autosaw.yaw = autosaw.targetYaw;
            autosaw.pitch = autosaw.targetPitch;
            autosaw.turnProgress = 0;
            autosaw.lastYaw = autosaw.yaw;
            autosaw.lastPitch = autosaw.pitch;
            autosaw.lastSpin = autosaw.spin;
        } else {
            autosaw.lastYaw = autosaw.yaw;
            autosaw.lastPitch = autosaw.pitch;
            autosaw.lastSpin = autosaw.spin;
            if (autosaw.turnProgress > 0) {
                autosaw.yaw += Mth.wrapDegrees(autosaw.targetYaw - autosaw.yaw) / autosaw.turnProgress;
                autosaw.pitch += Mth.wrapDegrees(autosaw.targetPitch - autosaw.pitch) / autosaw.turnProgress;
                autosaw.turnProgress--;
            } else {
                // Keep the endpoint on the same angular branch as the three-tick approach.
                autosaw.yaw += Mth.wrapDegrees(autosaw.targetYaw - autosaw.yaw);
                autosaw.pitch = autosaw.targetPitch;
            }
            float wrappedYaw = Mth.wrapDegrees(autosaw.yaw);
            float yawShift = autosaw.yaw - wrappedYaw;
            autosaw.yaw = wrappedYaw;
            autosaw.lastYaw -= yawShift;
            if (autosaw.on) {
                autosaw.spin += 15.0F;
                if (autosaw.spin >= 360.0F) {
                    autosaw.spin -= 360.0F;
                    autosaw.lastSpin -= 360.0F;
                }
                if (level.getGameTime() % 4L == 0L) {
                    Vec3 exhaust = new Vec3(0.625D, 0.0D, 1.625D).yRot(-autosaw.yaw * Mth.DEG_TO_RAD);
                    level.addParticle(ParticleTypes.SMOKE,
                            pos.getX() + 0.5D + exhaust.x,
                            pos.getY() + 2.0625D,
                            pos.getZ() + 0.5D + exhaust.z,
                            0.0D, 0.05D, 0.0D);
                }
            }
        }
        boolean audible = autosaw.on && !autosaw.suspended;
        if (autosaw.audioLoop == null && audible && level.getNearestPlayer(
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 15.0D, false) != null) {
            // The source chooses the small engine pitch variation once per new loop.
            autosaw.audioPitch = 1.0F + level.random.nextFloat() * 0.1F;
        }
        autosaw.audioLoop = LegacyMachineAudioBridge.updateLoop(autosaw.audioLoop, autosaw,
                "hbm:block.engine", audible, 15.0D, 10.0F, autosaw.getVolume(1.0F), autosaw.audioPitch,
                0.0D, 0.0D, 0.0D, 0.5D, 0.5D, 0.5D);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 TileEntityMachineAutosaw#serialize deliberately has no TileEntityLoadedBase prefix.
        data.writeBoolean(on);
        data.writeBoolean(suspended);
        data.writeFloat(yaw);
        data.writeFloat(pitch);
        LegacyFluidTankPacket.write(data, tank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        on = data.readBoolean();
        suspended = data.readBoolean();
        targetYaw = data.readFloat();
        targetPitch = data.readFloat();
        turnProgress = 3; // 1.7.10's three-ply visual approach.
        LegacyFluidTankPacket.read(data, tank);
    }

    public HbmFluidTank getTank() {
        return tank;
    }

    public ItemStackHandler getItems() {
        return outputs.items();
    }

    public List<ItemStack> getDrops() {
        List<ItemStack> drops = outputs.getDrops();
        drops.addAll(replantSaplings);
        replantSaplings.clear();
        replantCursor = 0;
        replantCooldown = 0;
        setChanged();
        return drops;
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        outputs.retireHandlers();
        bottomItems.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        bottomItems = LazyOptional.of(outputs::bottomHandler);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == Direction.DOWN ? bottomItems.cast() : LazyOptional.empty();
        }
        return super.getCapability(capability, side);
    }

    public boolean isOn() {
        return on;
    }

    public boolean isSuspended() {
        return suspended;
    }

    public float getYaw(float partialTick) {
        return lastYaw + Mth.wrapDegrees(yaw - lastYaw) * partialTick;
    }

    public float getPitch(float partialTick) {
        return lastPitch + (pitch - lastPitch) * partialTick;
    }

    public float getSpin(float partialTick) {
        return lastSpin + (spin - lastSpin) * partialTick;
    }

    public float getLastYaw() {
        return lastYaw;
    }

    public float getYaw() {
        return yaw;
    }

    public float getLastPitch() {
        return lastPitch;
    }

    public float getPitch() {
        return pitch;
    }

    public float getLastSpin() {
        return lastSpin;
    }

    public float getSpin() {
        return spin;
    }

    public void toggleSuspended() {
        suspended = !suspended;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void markFluidSettingsChanged() {
        if (!acceptsFuel(tank.getTankType())) {
            tank.setTankType(HbmFluids.WOODOIL);
        }
        onFluidContentsChanged();
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(tank);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        if (!acceptsFuel(type)) {
            return amount;
        }
        long leftover = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return 1_000_000_000L;
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        // The legacy remote input is renewed only by its twenty-tick machine
        // pass. Do not let the generic dirty/keepalive route subscribe early.
        return false;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return FLUID_PORTS;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return side == Direction.UP ? HbmFluidSideMode.NONE : HbmFluidSideMode.INPUT;
    }

    private boolean acceptsFuel(FluidType type) {
        return FUELS.contains(type);
    }

    private void runSaw(Level level, BlockPos pos) {
        if (!replantSaplings.isEmpty() || outputs.hasPending() || outputs.isFull()) return;
        lastYaw = yaw;
        lastPitch = pitch;
        lastSpin = spin;
        Vec3 tip = bladeTip(pos);
        AABB blade = new AABB(tip.x - 1.0D, tip.y - 0.25D, tip.z - 1.0D,
                tip.x + 1.0D, tip.y + 0.25D, tip.z + 1.0D);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, blade)) {
            if (outputs.hasPending() || outputs.isFull()) break;
            DamageSource source = level.damageSources().generic();
            if (EntityDamageUtil.attackEntityFromNt(living, source, 100.0F)) {
                level.playSound(null, living.getX(), living.getY(), living.getZ(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR,
                        SoundSource.HOSTILE, 2.0F, 0.95F + level.random.nextFloat() * 0.2F);
                int count = Math.min((int) Math.ceil(living.getMaxHealth() / 4.0F), 250);
                ParticleUtil.spawnVanillaRedstoneBlockDustBurst(level, living.getX(),
                        living.getY() + living.getBbHeight() * 0.5D, living.getZ(), count * 4, 0.1D);
            }
        }

        if (!replantSaplings.isEmpty() || outputs.hasPending() || outputs.isFull()) return;

        if (sawState == 0) {
            yaw += 1.0F;
            if (yaw >= 360.0F) {
                yaw -= 360.0F;
                lastYaw -= 360.0F;
            }
            if (forceSkip > 0) {
                forceSkip--;
            } else if (findTargetInSweep(level, pos)) {
                sawState = 1;
            }
        }

        int hitY = (int) Math.floor(tip.y);
        int hitX0 = (int) Math.floor(tip.x - 0.5D);
        int hitZ0 = (int) Math.floor(tip.z - 0.5D);
        int hitX1 = (int) Math.floor(tip.x + 0.5D);
        int hitZ1 = (int) Math.floor(tip.z + 0.5D);
        interactWithBlade(level, new BlockPos(hitX0, hitY, hitZ0));
        interactWithBlade(level, new BlockPos(hitX1, hitY, hitZ0));
        interactWithBlade(level, new BlockPos(hitX0, hitY, hitZ1));
        interactWithBlade(level, new BlockPos(hitX1, hitY, hitZ1));

        if (sawState == 1) {
            pitch += 2.0F;
            if (pitch > 80.0F) {
                pitch = 80.0F;
                sawState = 2;
            }
        }
        if (sawState == 2) {
            pitch -= 2.0F;
            if (pitch <= 0.0F) {
                pitch = 0.0F;
                sawState = 0;
            }
        }
    }

    private Vec3 bladeTip(BlockPos pos) {
        return bladeTip(pos, yaw, pitch);
    }

    private static Vec3 bladeTip(BlockPos pos, float yaw, float pitch) {
        Vec3 pivot = new Vec3(pos.getX() + 0.5D, pos.getY() + 1.75D, pos.getZ() + 0.5D);
        float armAngle = (80.0F - pitch) * Mth.DEG_TO_RAD;
        float turn = -yaw * Mth.DEG_TO_RAD;
        Vec3 upperArm = new Vec3(0.0D, 0.0D, -4.0D).xRot(armAngle).yRot(turn);
        Vec3 lowerArm = new Vec3(0.0D, 0.0D, -4.0D).xRot(-armAngle).yRot(turn);
        Vec3 armTip = new Vec3(0.0D, 0.0D, -2.0D).yRot(turn);
        return pivot.add(upperArm).add(lowerArm).add(armTip);
    }

    /** Use the same two-degree samples and blade footprint as actual cutting. */
    private boolean canBladeReach(BlockPos machinePos, BlockPos target) {
        for (float samplePitch = 0.0F; samplePitch <= 80.0F; samplePitch += 2.0F) {
            Vec3 tip = bladeTip(machinePos, yaw, samplePitch);
            if (Mth.floor(tip.y) != target.getY()) continue;
            int x0 = Mth.floor(tip.x - 0.5D);
            int x1 = Mth.floor(tip.x + 0.5D);
            int z0 = Mth.floor(tip.z - 0.5D);
            int z1 = Mth.floor(tip.z + 0.5D);
            if ((target.getX() == x0 || target.getX() == x1)
                    && (target.getZ() == z0 || target.getZ() == z1)) return true;
        }
        return false;
    }

    private boolean findTargetInSweep(Level level, BlockPos pos) {
        double rotationYawRads = ((yaw + 270.0F) % 360.0F) * Mth.DEG_TO_RAD;
        for (int dx = -MAX_DIST; dx <= MAX_DIST; dx++) {
            for (int dz = -MAX_DIST; dz <= MAX_DIST; dz++) {
                if (!isWithinWorkingRange(dx, dz)) {
                    continue;
                }
                double angle = Math.atan2(dz, dx);
                double relAngle = Math.abs(angle - rotationYawRads);
                relAngle = Math.abs((relAngle + Math.PI) % (2.0D * Math.PI) - Math.PI);
                if (relAngle > CUT_ANGLE) {
                    continue;
                }
                BlockPos target = pos.offset(dx, 1, dz);
                if (isSawTarget(level.getBlockState(target)) && canBladeReach(pos, target)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void interactWithBlade(Level level, BlockPos pos) {
        if (tryCutBlock(level, pos)) {
            if (sawState == 1) {
                sawState = 2;
            }
            return;
        }
        if (sawState == 1 && level.getBlockState(pos).isSolidRender(level, pos)) {
            sawState = 2;
            forceSkip = 5;
        }
    }

    private boolean tryCutBlock(Level level, BlockPos pos) {
        if (!replantSaplings.isEmpty() || outputs.hasPending() || outputs.isFull()) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || shouldIgnore(state)) {
            return false;
        }
        if (isMaterial(state, "plants") || isMaterial(state, "leaves")) {
            return cutCrop(level, pos, state);
        }
        if (isMaterial(state, "wood")) {
            fellTree(level, pos);
            return true;
        }
        return false;
    }

    private boolean isSawTarget(BlockState state) {
        return !shouldIgnore(state)
                && (isMaterial(state, "wood") || isMaterial(state, "leaves") || isMaterial(state, "plants"));
    }

    private static net.minecraft.tags.TagKey<Block> sourceMaterial(String material) {
        return BlockTags.create(new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                "fallout_material/" + material));
    }

    private static boolean isMaterial(BlockState state, String material) {
        if (state.is(sourceMaterial(material)) || state.is(sourceMaterial("vanilla/" + material))) return true;
        // Audited source domains use exact constructor materials; retain existing fallback
        // for modern vanilla additions and other namespaces without guessing old materials.
        if (state.is(SOURCE_DOMAIN) || net.minecraft.core.registries.BuiltInRegistries.BLOCK
                .getKey(state.getBlock()).getNamespace().equals(com.hbm.ntm.HbmNtm.MOD_ID)) return false;
        return switch (material) {
            case "wood" -> state.is(BlockTags.LOGS);
            case "leaves" -> state.is(BlockTags.LEAVES);
            case "plants" -> state.getBlock() instanceof BushBlock;
            default -> false;
        };
    }

    private boolean shouldIgnore(BlockState state) {
        return state.is(BlockTags.SAPLINGS)
                || state.getBlock() instanceof LegacyTallPlantBlock plant && plant.shouldAutosawIgnore(state);
    }

    private boolean cutCrop(Level level, BlockPos pos, BlockState state) {
        if (outputs.hasPending() || outputs.isFull()) return false;
        try (var ignored = outputs.capture(level)) {
            outputs.addDrops(harvestDrops(level, pos, state));
            level.levelEvent(2001, pos, Block.getId(state));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return true;
    }

    private static List<ItemStack> harvestDrops(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel) || level.restoringBlockSnapshots
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) return List.of();
        return Block.getDrops(state, serverLevel, pos, level.getBlockEntity(pos));
    }

    private void fellTree(Level level, BlockPos hit) {
        if (outputs.hasPending() || outputs.isFull()) return;
        int sawY = hit.getY();
        BlockPos hitCol = columnKey(hit);
        Map<BlockPos, BlockPos> trunks = new HashMap<>();

        for (int dx = -MAX_DIST; dx <= MAX_DIST; dx++) {
            for (int dz = -MAX_DIST; dz <= MAX_DIST; dz++) {
                if (dx * dx + dz * dz > MAX_DIST * MAX_DIST) {
                    continue;
                }
                BlockPos scan = worldPosition.offset(dx, sawY - worldPosition.getY(), dz);
                if (!isMaterial(level.getBlockState(scan), "wood")) {
                    continue;
                }
                BlockPos base = trunkBase(level, scan, sawY);
                if (canPlaceSapling(level, base, Blocks.OAK_SAPLING.defaultBlockState())) {
                    trunks.put(columnKey(scan), base);
                }
            }
        }

        trunks.putIfAbsent(hitCol, trunkBase(level, hit, sawY));

        Map<BlockPos, BlockPos> blockOwner = new HashMap<>();
        ArrayDeque<OwnedTreePos> deque = new ArrayDeque<>();
        for (Map.Entry<BlockPos, BlockPos> trunk : trunks.entrySet()) {
            deque.addFirst(new OwnedTreePos(trunk.getValue(), trunk.getKey()));
        }

        int minY = Math.max(level.getMinBuildHeight(), sawY - FELL_MAX_BASE_DEPTH);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, sawY + FELL_VERTICAL_RANGE);
        while (!deque.isEmpty()) {
            OwnedTreePos current = deque.pollFirst();
            if (blockOwner.containsKey(current.pos())) {
                continue;
            }
            blockOwner.put(current.pos(), current.ownerColumn());
            for (int[] dir : EIGHTEEN_DIRS) {
                BlockPos next = current.pos().offset(dir[0], dir[1], dir[2]);
                int neighborDx = next.getX() - worldPosition.getX();
                int neighborDz = next.getZ() - worldPosition.getZ();
                if (neighborDx * neighborDx + neighborDz * neighborDz > FELL_BFS_RADIUS * FELL_BFS_RADIUS
                        || next.getY() < minY || next.getY() > maxY || blockOwner.containsKey(next)) {
                    continue;
                }
                BlockState nextState = level.getBlockState(next);
                if (!isMaterial(nextState, "wood") && !isMaterial(nextState, "leaves")
                        && !(nextState.getBlock() instanceof LeavesBlock)) {
                    continue;
                }
                OwnedTreePos entry = new OwnedTreePos(next.immutable(), current.ownerColumn());
                if (dir[0] == 0 && dir[2] == 0) {
                    deque.addFirst(entry);
                } else {
                    deque.addLast(entry);
                }
            }
        }

        Iterable<BlockPos> soundPositions = () -> blockOwner.entrySet().stream()
                .filter(entry -> entry.getValue().equals(hitCol)).map(Map.Entry::getKey).iterator();
        try (var capture = outputs.capture(level);
                var ignored = com.hbm.ntm.sound.BlockBreakSoundBatch.begin(level, soundPositions)) {
            for (Map.Entry<BlockPos, BlockPos> entry : blockOwner.entrySet()) {
                if (!entry.getValue().equals(hitCol)) {
                    continue;
                }
                BlockPos pos = entry.getKey();
                BlockState state = level.getBlockState(pos);
                // Read each live block only when removing it. Neighbor updates may
                // already have removed a later block, whose drops the scope caught.
                if (state.isAir()) continue;
                outputs.addDrops(harvestDrops(level, pos, state));
                level.destroyBlock(pos, false);
            }
        }
    }

    private BlockPos trunkBase(Level level, BlockPos pos, int sawY) {
        BlockPos base = pos;
        while (base.getY() > level.getMinBuildHeight() && sawY - base.getY() < FELL_MAX_BASE_DEPTH
                && isMaterial(level.getBlockState(base.below()), "wood")) {
            base = base.below();
        }
        return base.immutable();
    }

    private static boolean isWithinWorkingRange(int dx, int dz) {
        int distanceSquared = dx * dx + dz * dz;
        return distanceSquared > MIN_DIST * MIN_DIST && distanceSquared <= MAX_DIST * MAX_DIST;
    }

    private static List<BlockPos> createReplantOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        // Only the core block's Y plane, with the same horizontal range as target detection.
        // Shared immutable offsets keep idle saws free of planting scans and allocations.
        for (int dx = -MAX_DIST; dx <= MAX_DIST; dx++) {
            for (int dz = -MAX_DIST; dz <= MAX_DIST; dz++) {
                if (isWithinWorkingRange(dx, dz)) {
                    offsets.add(new BlockPos(dx, 0, dz));
                }
            }
        }
        return List.copyOf(offsets);
    }

    private ItemStack prepareHarvestDrop(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)
                || !item.getBlock().defaultBlockState().is(BlockTags.SAPLINGS)) return stack;
        if (replantSaplings.isEmpty()) replantCooldown = 0;
        // Reserve real drops before a hopper/pipe can extract them. Merge bounded stacks.
        for (ItemStack reserved : replantSaplings) {
            if (!ItemStack.isSameItemSameTags(reserved, stack)) continue;
            int moved = Math.min(stack.getCount(), reserved.getMaxStackSize() - reserved.getCount());
            reserved.grow(moved);
            stack.shrink(moved);
            if (stack.isEmpty()) break;
        }
        while (!stack.isEmpty()) replantSaplings.add(stack.split(stack.getMaxStackSize()));
        setChanged();
        return ItemStack.EMPTY;
    }

    private void replant(Level level) {
        if (replantSaplings.isEmpty()) return;
        int scanned = 0;
        int planted = 0;
        var checkedSpecies = new HashSet<Block>();
        while (replantCursor < REPLANT_OFFSETS.size() && !replantSaplings.isEmpty()
                && scanned++ < REPLANT_SCAN_BUDGET && planted < REPLANT_PLACE_BUDGET) {
            BlockPos pos = worldPosition.offset(REPLANT_OFFSETS.get(replantCursor++));
            // Never load chunks for planting, replace occupied blocks, or plant in water.
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) continue;
            if (level.getBlockState(pos.below()).isAir()) continue;
            checkedSpecies.clear();
            for (int i = 0; i < replantSaplings.size(); i++) {
                ItemStack stack = replantSaplings.get(i);
                Block block = ((BlockItem) stack.getItem()).getBlock();
                if (!checkedSpecies.add(block)) continue;
                BlockState sapling = block.defaultBlockState();
                if (!canPlaceSapling(level, pos, sapling) || !sapling.canSurvive(level, pos)) continue;
                if (level.setBlock(pos, sapling, Block.UPDATE_ALL)) {
                    stack.shrink(1);
                    if (stack.isEmpty()) replantSaplings.remove(i);
                    planted++;
                }
                break;
            }
        }
        if (replantCursor >= REPLANT_OFFSETS.size() || replantSaplings.isEmpty()) {
            // A complete pass has first offered every valid position to every remaining species.
            outputs.storeDrops(replantSaplings);
            replantSaplings.clear();
            replantCursor = 0;
            replantCooldown = 0;
        }
        setChanged();
    }

    private static boolean canPlaceSapling(Level level, BlockPos pos, BlockState sapling) {
        BlockPos soilPos = pos.below();
        return sapling.getBlock() instanceof net.minecraftforge.common.IPlantable plant
                && level.getBlockState(soilPos).canSustainPlant(level, soilPos, Direction.UP, plant);
    }

    private static BlockPos columnKey(BlockPos pos) {
        return new BlockPos(pos.getX(), -1, pos.getZ());
    }

    private record OwnedTreePos(BlockPos pos, BlockPos ownerColumn) {
    }

    @Override
    public CompoundTag getFluidSettings() {
        CompoundTag tag = new CompoundTag();
        tag.putIntArray(HbmFluidCopiable.TAG_FLUID_IDS, new int[] { tank.getTankType().getId() });
        return tag;
    }

    @Override
    public boolean pasteFluidSettings(CompoundTag tag, int index, @Nullable net.minecraft.world.entity.player.Player player,
            boolean recursive) {
        if (tag == null || !tag.contains(HbmFluidCopiable.TAG_FLUID_IDS)) {
            return false;
        }
        java.util.OptionalInt id = HbmFluidCopiable.copiedFluidIdAt(tag, index);
        if (id.isEmpty()) {
            return false;
        }
        FluidType type = HbmFluids.fromId(id.getAsInt());
        if (!acceptsFuel(type)) {
            return false;
        }
        tank.setTankType(type);
        onFluidContentsChanged();
        return true;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        List<Component> lines = new ArrayList<>();
        lines.add(tank.getTankType().getDisplayName().copy()
                .append(Component.literal(": " + tank.getFill() + "/" + tank.getMaxFill() + "mB")
                        .withStyle(ChatFormatting.RESET)));
        if (suspended) {
            lines.add(Component.literal("! ")
                    .append(Component.translatable("block.hbm_ntm_rebirth.machine_autosaw.suspended"))
                    .append(Component.literal(" !"))
                    .withStyle(ChatFormatting.RED));
        }
        return LegacyLookOverlay.forBlock(this, lines);
    }

    @Override
    protected void onFluidContentsChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        outputs.save(tag);
        ListTag saplings = new ListTag();
        for (ItemStack stack : replantSaplings) saplings.add(stack.save(new CompoundTag()));
        tag.put("ReplantSaplings", saplings);
        tag.putInt("ReplantPlaneCursor", replantCursor);
        tag.putInt("ReplantCooldown", replantCooldown);
        tag.putBoolean("isSuspended", suspended);
        tag.putBoolean("isOn", on);
        tag.putInt("skip", forceSkip);
        tag.putInt("state", sawState);
        tag.putFloat("yaw", yaw);
        tag.putFloat("pitch", pitch);
        tank.writeToNbt(tag, "t");
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        outputs.load(tag);
        replantSaplings.clear();
        ListTag saplings = tag.getList("ReplantSaplings", Tag.TAG_COMPOUND);
        for (int i = 0; i < saplings.size(); i++) {
            // Reuse validation so obsolete/unrecognized saved items remain recoverable output.
            ItemStack stack = prepareHarvestDrop(ItemStack.of(saplings.getCompound(i)));
            if (!stack.isEmpty()) outputs.storeDrops(List.of(stack));
        }
        // Old multi-height cursors use a different offset list. Restart their reserved seeds
        // on the core plane so an old completed ground pass cannot skip valid positions.
        replantCursor = Mth.clamp(tag.getInt("ReplantPlaneCursor"), 0, REPLANT_OFFSETS.size());
        replantCooldown = Mth.clamp(tag.getInt("ReplantCooldown"), 0, REPLANT_INTERVAL);
        if (tag.contains("t") || tag.contains("t_type") || tag.contains("t_type_id")) {
            tank.readFromNbt(tag, "t");
        } else if (!tag.contains("hbm_fluids") && (tag.contains("tank") || tag.contains("tank_type"))) {
            tank.readFromNbt(tag, "tank");
        }
        suspended = tag.getBoolean("isSuspended");
        on = tag.getBoolean("isOn");
        forceSkip = tag.getInt("skip");
        sawState = tag.getInt("state");
        yaw = tag.getFloat("yaw");
        lastYaw = yaw;
        targetYaw = yaw;
        pitch = tag.getFloat("pitch");
        lastPitch = pitch;
        targetPitch = pitch;
        turnProgress = 0;
        if (!acceptsFuel(tank.getTankType())) {
            tank.setTankType(HbmFluids.WOODOIL);
        }
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("isOn", on);
        tag.putBoolean("isSuspended", suspended);
        tag.putFloat("yaw", yaw);
        tag.putFloat("pitch", pitch);
        tank.writeToNbt(tag, "t");
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        on = tag.getBoolean("isOn");
        suspended = tag.getBoolean("isSuspended");
        if (tag.contains("t") || tag.contains("t_type") || tag.contains("t_type_id")) {
            tank.readFromNbt(tag, "t");
        }
        targetYaw = tag.getFloat("yaw");
        targetPitch = tag.getFloat("pitch");
        turnProgress = 3;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-12, 0, -12), worldPosition.offset(13, 10, 13));
        }
        return cachedRenderBounds;
    }
}
