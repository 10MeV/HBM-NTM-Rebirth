package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.RBMKCraneConsoleBlock;
import com.hbm.ntm.item.RBMKFuelRodItem;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.neutron.NeutronHandler;
import com.hbm.ntm.neutron.RBMKCranePlanner;
import com.hbm.ntm.neutron.RBMKFuelRodSpec;
import com.hbm.ntm.neutron.RBMKFuelRodState;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmModelRenderDistances;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class RBMKCraneConsoleBlockEntity extends BlockEntity implements HbmLegacyLoadedTile {
    private static final int LAYOUT_REPAIR_INTERVAL = 20;
    private static final double CRANE_HORIZONTAL_RENDER_PADDING = 4.0D;
    private static final double CRANE_VERTICAL_RENDER_PADDING = 4.0D;
    private static final double CRANE_LIFT_EXTENSION = 4.0D;

    private static final String TAG_CRANE = "crane";
    private static final String TAG_CRANE_ROTATION = "craneRotationOffset";
    private static final String TAG_CENTER_X = "centerX";
    private static final String TAG_CENTER_Y = "centerY";
    private static final String TAG_CENTER_Z = "centerZ";
    private static final String TAG_SPAN_F = "spanF";
    private static final String TAG_SPAN_B = "spanB";
    private static final String TAG_SPAN_L = "spanL";
    private static final String TAG_SPAN_R = "spanR";
    private static final String TAG_HEIGHT = "height";
    private static final String TAG_POS_FRONT = "posFront";
    private static final String TAG_POS_LEFT = "posLeft";
    private static final String TAG_PROGRESS = "progress";

    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private int centerX;
    private int centerY;
    private int centerZ;
    private int spanF;
    private int spanB;
    private int spanL;
    private int spanR;
    private int height;
    private boolean setUpCrane;
    private int craneRotationOffset;
    private double lastTiltFront;
    private double lastTiltLeft;
    private double tiltFront;
    private double tiltLeft;
    private double lastPosFront;
    private double lastPosLeft;
    private double posFront;
    private double posLeft;
    private double syncFront;
    private double syncLeft;
    private boolean goesDown;
    private double lastProgress = 1.0D;
    private double progress = 1.0D;
    private double syncProgress = 1.0D;
    private ItemStack loadedItem = ItemStack.EMPTY;
    private boolean clientHasLoaded;
    private double loadedHeat;
    private double loadedEnrichment;
    private int turnProgress;

    public RBMKCraneConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RBMK_CRANE_CONSOLE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RBMKCraneConsoleBlockEntity console) {
        if (level.isClientSide || !HbmRegistryUtil.isCurrentBlockEntity(level, pos, console)
                || !console.ensureConsoleLayout(level, pos)) {
            return;
        }
        if (!console.setUpCrane) {
            console.networkPackNT(RBMKCranePlanner.NETWORK_RANGE);
            return;
        }
        console.tickServer(level);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) {
            ensureConsoleLayoutNow(level, worldPosition);
        }
    }

    private boolean ensureConsoleLayout(Level level, BlockPos pos) {
        if (level.isClientSide || (level.getGameTime() + pos.asLong()) % LAYOUT_REPAIR_INTERVAL != 0) {
            return MultiblockHelper.isOperationalCoreLayoutComplete(level, pos);
        }
        return ensureConsoleLayoutNow(level, pos);
    }

    private static boolean ensureConsoleLayoutNow(Level level, BlockPos pos) {
        MultiblockHelper.CoreLookup core = MultiblockHelper.findCoreAt(level, pos);
        if (level.isClientSide || core == null) {
            return false;
        }
        return MultiblockHelper.ensureOperationalCoreLayoutComplete(level, core.pos());
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RBMKCraneConsoleBlockEntity console) {
        console.lastTiltFront = console.tiltFront;
        console.lastTiltLeft = console.tiltLeft;
        console.lastPosFront = console.posFront;
        console.lastPosLeft = console.posLeft;
        console.lastProgress = console.progress;

        RBMKCranePlanner.CraneClientTickPlan plan = RBMKCranePlanner.planClientTick(console.clientState());
        RBMKCranePlanner.CraneClientState next = plan.state();
        console.posFront = next.posFront();
        console.posLeft = next.posLeft();
        console.constrainTravel();
        console.progress = next.progress();
        console.syncFront = next.syncFront();
        console.syncLeft = next.syncLeft();
        console.syncProgress = next.syncProgress();
        console.turnProgress = next.turnProgress();

        // The source packet does not contain tilt: the client evaluates the
        // operator's synchronized key state locally, independently of movement.
        Player operator = console.operator(level);
        RBMKCranePlanner.MovePlan move = RBMKCranePlanner.planMove(
                new RBMKCranePlanner.CranePosition(console.posFront, console.posLeft),
                operator == null ? RBMKCranePlanner.MovementInput.NONE : console.movementInput(operator),
                new RBMKCranePlanner.CraneBounds(console.spanF, console.spanB, console.spanL, console.spanR),
                console.isCraneLoading());
        console.tiltFront = move.tiltFront();
        console.tiltLeft = move.tiltLeft();
    }

    public boolean setTarget(BlockPos targetColumnCore) {
        if (level == null || targetColumnCore == null || !hasCompleteLayout()) {
            return false;
        }
        targetColumnCore = normalizeColumnTarget(targetColumnCore);
        if (targetColumnCore == null) {
            return false;
        }
        int columnHeightAbove = RBMKStructureDimensions.columnHeightAboveCore(level);
        BlockPos center = targetColumnCore.above(columnHeightAbove + 1);
        Direction facing = facing();
        int girderY = center.getY() + 6;
        Direction spanFront = facing.getOpposite();
        Direction spanRight = spanFront.getClockWise();
        Direction spanBack = spanRight.getClockWise();
        Direction spanLeft = spanBack.getClockWise();

        int front = findRoomExtent(center, girderY, spanFront);
        int right = findRoomExtent(center, girderY, spanRight);
        int back = findRoomExtent(center, girderY, spanBack);
        int left = findRoomExtent(center, girderY, spanLeft);
        if (front < 0 || right < 0 || back < 0 || left < 0) {
            // Keep the previous setup if a span could not be measured.
            return false;
        }
        RBMKCranePlanner.SetupPlan plan = RBMKCranePlanner.planSetup(targetColumnCore, columnHeightAbove,
                front, back, left, right);
        centerX = plan.center().getX();
        centerY = plan.center().getY();
        centerZ = plan.center().getZ();
        spanF = plan.spanFront();
        spanB = plan.spanBack();
        spanL = plan.spanLeft();
        spanR = plan.spanRight();
        height = plan.height();
        setUpCrane = plan.setUpCrane();
        constrainTravel();
        setChangedAndSync();
        return true;
    }

    public void cycleCraneRotation() {
        if (!hasCompleteLayout()) {
            return;
        }
        craneRotationOffset = RBMKCranePlanner.cycleRotation(craneRotationOffset);
        setChangedAndSync();
    }

    public boolean hasItemLoaded() {
        return hasCompleteLayout() && (!loadedItem.isEmpty() || clientHasLoaded);
    }

    public boolean isCraneLoading() {
        return hasCompleteLayout() && progress != 1.0D;
    }

    public boolean isAboveValidTarget() {
        return hasCompleteLayout() && hasLoadableTarget();
    }

    private boolean hasLoadableTarget() {
        RBMKColumnBlockEntity target = targetColumn();
        return target != null && target.isCraneLoadable();
    }

    public RBMKCranePlanner.CraneState cranePlannerState() {
        if (!hasCompleteLayout()) {
            return new RBMKCranePlanner.CraneState(false, 0, BlockPos.ZERO,
                    new RBMKCranePlanner.CraneBounds(0, 0, 0, 0), 0,
                    new RBMKCranePlanner.CranePosition(0.0D, 0.0D));
        }
        return new RBMKCranePlanner.CraneState(
                setUpCrane,
                craneRotationOffset,
                new BlockPos(centerX, centerY, centerZ),
                new RBMKCranePlanner.CraneBounds(spanF, spanB, spanL, spanR),
                height,
                new RBMKCranePlanner.CranePosition(posFront, posLeft));
    }

    public RBMKCranePlanner.CraneConsoleRenderState consoleRenderState() {
        if (!hasCompleteLayout()) {
            return RBMKCranePlanner.CraneConsoleRenderState.EMPTY;
        }
        return new RBMKCranePlanner.CraneConsoleRenderState(
                lastTiltFront,
                tiltFront,
                lastTiltLeft,
                tiltLeft,
                loadedHeat,
                loadedEnrichment,
                progress != 1.0D,
                !loadedItem.isEmpty() || clientHasLoaded,
                hasLoadableTarget());
    }

    public RBMKCranePlanner.CraneRenderState craneRenderState() {
        if (!hasCompleteLayout()) {
            return new RBMKCranePlanner.CraneRenderState(
                    false, 0, RBMKCranePlanner.CraneBounds.ZERO,
                    0.0D, 0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 0);
        }
        return new RBMKCranePlanner.CraneRenderState(
                setUpCrane,
                height,
                new RBMKCranePlanner.CraneBounds(spanF, spanB, spanL, spanR),
                lastPosFront,
                posFront,
                lastPosLeft,
                posLeft,
                lastProgress,
                progress,
                craneRotationOffset);
    }

    public BlockPos craneCenter() {
        return new BlockPos(centerX, centerY, centerZ);
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    @Override
    public AABB getRenderBoundingBox() {
        AABB box = new AABB(worldPosition).inflate(2.0D);
        if (!setUpCrane) {
            return box;
        }
        double horizontalRadius = Math.max(Math.max(spanF, spanB), Math.max(spanL, spanR))
                + CRANE_HORIZONTAL_RENDER_PADDING;
        double minY = centerY - CRANE_LIFT_EXTENSION - CRANE_VERTICAL_RENDER_PADDING;
        double maxY = centerY + Math.max(height, RBMKCranePlanner.CRANE_HEIGHT) + CRANE_VERTICAL_RENDER_PADDING;
        AABB craneBox = new AABB(
                centerX + 0.5D - horizontalRadius,
                minY,
                centerZ + 0.5D - horizontalRadius,
                centerX + 0.5D + horizontalRadius,
                maxY,
                centerZ + 0.5D + horizontalRadius);
        return box.minmax(craneBox);
    }

    public double getViewDistance() {
        return HbmModelRenderDistances.BLOCKS;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        writeCraneTag(tag, true, false);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        readCraneTag(tag, true, false);
        syncFront = posFront;
        syncLeft = posLeft;
        syncProgress = progress;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
}

    @Override
    public void handleUpdateTag(CompoundTag tag) { handleClientSyncTag(tag); }

    @Override
    public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) handleClientSyncTag(packet.getTag());
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = legacyLoadedTileClientTag();
        writeCraneTag(tag, true, true);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        readCraneTag(tag, true, true);
        syncFront = posFront;
        syncLeft = posLeft;
        syncProgress = progress;
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        data.writeBoolean(setUpCrane);
        if (!setUpCrane) {
            return;
        }
        data.writeInt(craneRotationOffset);
        data.writeInt(centerX);
        data.writeInt(centerY);
        data.writeInt(centerZ);
        data.writeInt(spanF);
        data.writeInt(spanB);
        data.writeInt(spanL);
        data.writeInt(spanR);
        data.writeInt(height);
        data.writeDouble(posFront);
        data.writeDouble(posLeft);
        data.writeDouble(progress);
        data.writeBoolean(!loadedItem.isEmpty());
        data.writeDouble(loadedHeat);
        data.writeDouble(loadedEnrichment);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        setUpCrane = data.readBoolean();
        if (!setUpCrane) {
            return;
        }
        craneRotationOffset = data.readInt();
        centerX = data.readInt();
        centerY = data.readInt();
        centerZ = data.readInt();
        spanF = data.readInt();
        spanB = data.readInt();
        spanL = data.readInt();
        spanR = data.readInt();
        height = data.readInt();
        syncFront = data.readDouble();
        syncLeft = data.readDouble();
        syncProgress = data.readDouble();
        clientHasLoaded = data.readBoolean();
        if (!clientHasLoaded) {
            loadedItem = ItemStack.EMPTY;
        }
        loadedHeat = data.readDouble();
        loadedEnrichment = data.readDouble();
        turnProgress = 5;
    }

    private void tickServer(Level level) {
        // A narrower binding must also constrain a loaded or unattended hoist.
        constrainTravel();
        RBMKColumnBlockEntity target = targetColumn();
        if (target != null) {
            target.setCraneIndicator(RBMKCranePlanner.COLUMN_INDICATOR_TICKS);
        }

        boolean targetLoadable = target != null && target.isCraneLoadable();
        boolean canInteract = target != null && RBMKCranePlanner.canTargetInteract(
                targetLoadable,
                !loadedItem.isEmpty(),
                target.canCraneLoad(loadedItem),
                target.canCraneUnload());
        RBMKCranePlanner.LoadMotionPlan loadPlan = RBMKCranePlanner.planLoadMotion(
                progress,
                goesDown,
                targetLoadable,
                canInteract,
                !loadedItem.isEmpty());
        progress = loadPlan.progress();
        goesDown = loadPlan.goesDown();
        executeInteraction(target, loadPlan.interaction());

        Player operator = operator(level);
        tiltFront = 0.0D;
        tiltLeft = 0.0D;
        if (operator != null && !isCraneLoading()) {
            RBMKCranePlanner.MovePlan move = RBMKCranePlanner.planMove(
                    new RBMKCranePlanner.CranePosition(posFront, posLeft),
                    movementInput(operator),
                    new RBMKCranePlanner.CraneBounds(spanF, spanB, spanL, spanR),
                    isCraneLoading());
            posFront = move.position().posFront();
            posLeft = move.position().posLeft();
            tiltFront = move.tiltFront();
            tiltLeft = move.tiltLeft();
            if (HbmPlayerProperties.isCraneLoadPressed(operator)) {
                goesDown = true;
            }
        }

        updateLoadedRodInfo();
        setChanged();
        networkPackNT(RBMKCranePlanner.NETWORK_RANGE);
    }

    private void executeInteraction(@Nullable RBMKColumnBlockEntity target, RBMKCranePlanner.Interaction interaction) {
        if (target == null || interaction == RBMKCranePlanner.Interaction.NONE) {
            return;
        }
        if (interaction == RBMKCranePlanner.Interaction.LOAD_TO_COLUMN) {
            if (!loadedItem.isEmpty() && target.craneLoad(loadedItem)) {
                loadedItem = ItemStack.EMPTY;
                setChangedAndSync();
            }
            return;
        }
        if (interaction == RBMKCranePlanner.Interaction.UNLOAD_FROM_COLUMN && loadedItem.isEmpty()) {
            ItemStack unloaded = target.craneUnload();
            if (!unloaded.isEmpty()) {
                loadedItem = unloaded;
                setChangedAndSync();
            }
        }
    }

    @Nullable
    private RBMKColumnBlockEntity targetColumn() {
        if (level == null || !setUpCrane) {
            return null;
        }
        BlockPos targetPos = RBMKCranePlanner.targetColumnPos(craneCenter(), facing(), facing().getCounterClockWise(),
                posFront, posLeft);
        return RBMKColumnBlockEntity.resolveOperationalColumn(level, targetPos);
    }

    @Nullable
    private BlockPos normalizeColumnTarget(BlockPos pos) {
        RBMKColumnBlockEntity column = RBMKColumnBlockEntity.resolveOperationalColumn(level, pos);
        return column == null ? null : column.getBlockPos();
    }

    private void constrainTravel() {
        posFront = RBMKCranePlanner.clampOffset(posFront, spanB, spanF);
        posLeft = RBMKCranePlanner.clampOffset(posLeft, spanR, spanL);
    }

    private int findRoomExtent(BlockPos center, int y, Direction direction) {
        boolean[] air = new boolean[RBMKCranePlanner.MAX_ROOM_EXTENT - 1];
        for (int i = 1; i < RBMKCranePlanner.MAX_ROOM_EXTENT; i++) {
            BlockPos sample = new BlockPos(
                    center.getX() + direction.getStepX() * i,
                    y,
                    center.getZ() + direction.getStepZ() * i);
            if (!HbmRegistryUtil.isBlockLoaded(level, sample)) {
                return -1;
            }
            if (!level.isEmptyBlock(sample)) {
                break;
            }
            air[i - 1] = true;
        }
        return RBMKCranePlanner.planRoomExtent(air);
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(RBMKCraneConsoleBlock.FACING)
                ? state.getValue(RBMKCraneConsoleBlock.FACING)
                : Direction.SOUTH;
    }

    @Nullable
    private Player operator(Level level) {
        Direction facing = facing();
        RBMKCranePlanner.CraneOperationBox box =
                RBMKCranePlanner.operationBox(worldPosition, facing, facing.getClockWise());
        List<Player> players = level.getEntitiesOfClass(Player.class,
                new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
        return players.isEmpty() ? null : players.get(0);
    }

    private RBMKCranePlanner.MovementInput movementInput(Player player) {
        return new RBMKCranePlanner.MovementInput(
                HbmPlayerProperties.isCraneUpPressed(player),
                HbmPlayerProperties.isCraneDownPressed(player),
                HbmPlayerProperties.isCraneLeftPressed(player),
                HbmPlayerProperties.isCraneRightPressed(player));
    }

    private RBMKCranePlanner.CraneClientState clientState() {
        return new RBMKCranePlanner.CraneClientState(
                posFront,
                posLeft,
                progress,
                syncFront,
                syncLeft,
                syncProgress,
                tiltFront,
                tiltLeft,
                lastPosFront,
                lastPosLeft,
                lastProgress,
                lastTiltFront,
                lastTiltLeft,
                turnProgress);
    }

    private void updateLoadedRodInfo() {
        if (loadedItem.getItem() instanceof RBMKFuelRodItem item) {
            RBMKFuelRodSpec spec = item.getSpec();
            RBMKFuelRodState state = item.getState(loadedItem);
            RBMKCranePlanner.RodInfoPlan info =
                    RBMKCranePlanner.rodInfo(spec, state, item.getLegacyRodId());
            loadedHeat = info.hullHeat();
            loadedEnrichment = info.enrichment();
        } else {
            loadedHeat = 0.0D;
            loadedEnrichment = 0.0D;
        }
        clientHasLoaded = !loadedItem.isEmpty();
    }

    private void writeCraneTag(CompoundTag tag, boolean includeHeld, boolean runtime) {
        tag.putBoolean(TAG_CRANE, setUpCrane);
        tag.putInt(TAG_CRANE_ROTATION, craneRotationOffset);
        tag.putInt(TAG_CENTER_X, centerX);
        tag.putInt(TAG_CENTER_Y, centerY);
        tag.putInt(TAG_CENTER_Z, centerZ);
        tag.putInt(TAG_SPAN_F, spanF);
        tag.putInt(TAG_SPAN_B, spanB);
        tag.putInt(TAG_SPAN_L, spanL);
        tag.putInt(TAG_SPAN_R, spanR);
        tag.putInt(TAG_HEIGHT, height);
        tag.putDouble(TAG_POS_FRONT, posFront);
        tag.putDouble(TAG_POS_LEFT, posLeft);
        if (runtime) {
            tag.putDouble(TAG_PROGRESS, progress);
            tag.putDouble("loadedHeat", loadedHeat);
            tag.putDouble("loadedEnrichment", loadedEnrichment);
            tag.putBoolean("hasLoaded", !loadedItem.isEmpty() || clientHasLoaded);
        }
        if (includeHeld && !loadedItem.isEmpty()) {
            tag.put(RBMKCranePlanner.HELD_ITEM_NBT_KEY, loadedItem.save(new CompoundTag()));
        }
    }

    private void readCraneTag(CompoundTag tag, boolean includeHeld, boolean runtime) {
        setUpCrane = tag.getBoolean(TAG_CRANE);
        craneRotationOffset = tag.getInt(TAG_CRANE_ROTATION);
        centerX = tag.getInt(TAG_CENTER_X);
        centerY = tag.getInt(TAG_CENTER_Y);
        centerZ = tag.getInt(TAG_CENTER_Z);
        spanF = tag.getInt(TAG_SPAN_F);
        spanB = tag.getInt(TAG_SPAN_B);
        spanL = tag.getInt(TAG_SPAN_L);
        spanR = tag.getInt(TAG_SPAN_R);
        height = tag.getInt(TAG_HEIGHT);
        posFront = tag.getDouble(TAG_POS_FRONT);
        posLeft = tag.getDouble(TAG_POS_LEFT);
        progress = runtime && tag.contains(TAG_PROGRESS) ? tag.getDouble(TAG_PROGRESS) : 1.0D;
        loadedHeat = runtime ? tag.getDouble("loadedHeat") : 0.0D;
        loadedEnrichment = runtime ? tag.getDouble("loadedEnrichment") : 0.0D;
        clientHasLoaded = runtime && tag.getBoolean("hasLoaded");
        if (!runtime) goesDown = false;
        if (includeHeld && tag.contains(RBMKCranePlanner.HELD_ITEM_NBT_KEY)) {
            loadedItem = ItemStack.of(tag.getCompound(RBMKCranePlanner.HELD_ITEM_NBT_KEY));
        } else if (!clientHasLoaded) {
            loadedItem = ItemStack.EMPTY;
        }
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            if (!level.isClientSide) {
                networkPackNT(RBMKCranePlanner.NETWORK_RANGE);
            }
        }
    }

    private boolean hasCompleteLayout() {
        return HbmRegistryUtil.isCurrentBlockEntity(this)
                && MultiblockHelper.isOperationalCoreLayoutComplete(level, worldPosition);
    }
}
