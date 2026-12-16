package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.RBMKConsoleBlock;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.neutron.RBMKConsolePlanner;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.BufferUtil;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class RBMKConsoleBlockEntity extends BlockEntity implements HbmLegacyLoadedTile {
    private static final int LAYOUT_REPAIR_INTERVAL = 20;

    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private BlockPos target = BlockPos.ZERO;
    private int rotation;
    private int[] fluxBuffer = new int[RBMKConsolePlanner.FLUX_BUFFER_SIZE];
    private RBMKConsolePlanner.ColumnSnapshot[] columns =
            new RBMKConsolePlanner.ColumnSnapshot[RBMKConsolePlanner.CONSOLE_GRID_SIZE * RBMKConsolePlanner.CONSOLE_GRID_SIZE];
    private RBMKConsolePlanner.ScreenState[] screens = RBMKConsolePlanner.defaultScreens();

    public RBMKConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RBMK_CONSOLE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RBMKConsoleBlockEntity console) {
        if (level.isClientSide || !HbmRegistryUtil.isCurrentBlockEntity(level, pos, console)
                || !console.ensureConsoleLayout(level, pos)) {
            return;
        }
        RBMKConsolePlanner.ConsoleTickPlan plan = RBMKConsolePlanner.planTick(level.getGameTime());
        if (plan.rescan()) {
            console.rescan(level);
        }
        if (plan.prepareScreenInfo()) {
            console.prepareScreenInfo();
        }
        console.networkPackNT(plan.networkRange());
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

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public BlockPos target() {
        return target;
    }

    public int rotation() {
        return rotation;
    }

    public int[] fluxBuffer() {
        return hasCompleteLayout() ? fluxBuffer.clone() : new int[fluxBuffer.length];
    }

    public RBMKConsolePlanner.ColumnSnapshot[] columns() {
        return hasCompleteLayout() ? columns.clone() : new RBMKConsolePlanner.ColumnSnapshot[columns.length];
    }

    public RBMKConsolePlanner.ScreenState[] screens() {
        return screens.clone();
    }

    public boolean setTarget(BlockPos target) {
        if (target == null || !hasCompleteLayout()) {
            return false;
        }
        BlockPos normalized = normalizeColumnTarget(target);
        if (normalized == null) {
            return false;
        }
        this.target = normalized;
        if (level != null && !level.isClientSide) {
            rescan(level);
            prepareScreenInfo();
        }
        setChangedAndSync();
        return true;
    }

    public void rotateConsole() {
        if (!hasCompleteLayout()) {
            return;
        }
        rotation = RBMKConsolePlanner.rotate(rotation);
        if (level != null && !level.isClientSide) {
            rescan(level);
            prepareScreenInfo();
        }
        setChangedAndSync();
    }

    @Override
    public AABB getRenderBoundingBox() {
        if (level != null && getBlockState().getBlock() instanceof RBMKConsoleBlock block) {
            LegacyMultiblockLayout layout = block.getMultiblockLayout(getBlockState(), level, worldPosition);
            if (layout != null) {
                return layout.renderBoundingBox(worldPosition, 1.0D);
            }
        }
        return RBMKConsolePlanner.renderBoundingBox(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        writeConsoleData(tag, false);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        readConsoleData(tag, false);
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
        writeConsoleData(tag, true);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        readConsoleData(tag, true);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        RBMKConsolePlanner.ConsolePacketPlan plan = RBMKConsolePlanner.planPacket(
                level == null ? 0L : level.getGameTime(), columns, fluxBuffer, screens);
        data.writeBoolean(plan.fullPacket());
        if (plan.fullPacket()) {
            writeLegacyColumns(data, plan.columns());
            BufferUtil.writeIntArray(data, plan.fluxBuffer());
            for (RBMKConsolePlanner.ScreenState screen : plan.screens()) {
                BufferUtil.writeString(data, screen.display());
            }
            return;
        }
        for (RBMKConsolePlanner.ScreenState screen : plan.screens()) {
            data.writeByte((byte) screen.type().ordinal());
        }
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        if (data.readBoolean()) {
            readLegacyColumns(data);
            int[] loadedFlux = BufferUtil.readIntArray(data);
            if (loadedFlux.length == fluxBuffer.length) {
                fluxBuffer = loadedFlux;
            }
            RBMKConsolePlanner.ScreenState[] nextScreens = screens.clone();
            for (int i = 0; i < nextScreens.length; i++) {
                RBMKConsolePlanner.ScreenState current = nextScreens[i] == null
                        ? RBMKConsolePlanner.defaultScreen() : nextScreens[i];
                nextScreens[i] = new RBMKConsolePlanner.ScreenState(
                        current.type(), current.columns(), BufferUtil.readString(data));
            }
            screens = nextScreens;
            return;
        }
        RBMKConsolePlanner.ScreenType[] types = RBMKConsolePlanner.ScreenType.values();
        RBMKConsolePlanner.ScreenState[] nextScreens = screens.clone();
        for (int i = 0; i < nextScreens.length; i++) {
            int ordinal = data.readByte();
            RBMKConsolePlanner.ScreenType type = ordinal >= 0 && ordinal < types.length
                    ? types[ordinal] : RBMKConsolePlanner.ScreenType.NONE;
            RBMKConsolePlanner.ScreenState current = nextScreens[i] == null
                    ? RBMKConsolePlanner.defaultScreen() : nextScreens[i];
            nextScreens[i] = new RBMKConsolePlanner.ScreenState(type, current.columns(), current.display());
        }
        screens = nextScreens;
    }

    @Override
    public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        return tag != null
                && hasCompleteLayout()
                && RBMKConsolePlanner.planPermission(player.distanceToSqr(
                worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D)).permitted();
    }

    @Override
    public void handleClientControl(ServerPlayer player, CompoundTag tag) {
        if (tag == null || level == null || level.isClientSide || !hasCompleteLayout()) {
            return;
        }
        if (tag.contains("level")) {
            applyManualLevel(tag.getDouble("level"), selectedFromLegacyControl(tag));
        }
        if (tag.contains("toggle")) {
            RBMKConsolePlanner.ScreenTogglePlan plan =
                    RBMKConsolePlanner.planToggleScreen(tag.getByte("toggle"), screens);
            screens = plan.screens();
        }
        if (tag.contains("id")) {
            RBMKConsolePlanner.ScreenSelectionPlan plan = RBMKConsolePlanner.planScreenSelection(
                    tag.getByte("id"), selectedBooleans(tag), screens);
            screens = plan.screens();
        }
        if (tag.contains("assignColor")) {
            applyColor(tag.getByte("assignColor"), tag.getIntArray("cols"));
        }
        if (tag.contains("compressor")) {
            applyCompressorCycle(tag.getIntArray("cols"));
        }
        prepareScreenInfo();
        setChangedAndSync();
    }

    private void rescan(Level level) {
        // The source stores the scan origin independently of the center column.
        // A missing/unloaded center must neither erase the binding nor hide the
        // remaining columns in the 15x15 area. setTarget normalizes new links.
        double flux = 0.0D;
        int index = 0;
        for (BlockPos scanPos : RBMKConsolePlanner.scanPositions(target, RBMKConsolePlanner.CONSOLE_GRID_SIZE, rotation)) {
            RBMKColumnBlockEntity column = columnAt(level, scanPos);
            if (column == null) {
                columns[index++] = null;
                continue;
            }
            // The 15x15 console preserves the manual color short and the
            // integral moderation flag. The 7x7 display uses its own payload.
            columns[index++] = RBMKConsolePlanner.columnSnapshot(column.consoleType(), column.consoleData(),
                    column.heat(), column.maxHeat(), column.craneIndicator(), column.isRBMKModerated());
            if (column.kind().rod()) {
                flux += column.lastFluxQuantity();
            }
        }
        fluxBuffer = RBMKConsolePlanner.shiftFluxBuffer(fluxBuffer, flux);
        setChanged();
    }

    private void prepareScreenInfo() {
        for (int i = 0; i < screens.length; i++) {
            RBMKConsolePlanner.ScreenState screen = screens[i];
            RBMKConsolePlanner.ScreenDisplayPlan display =
                    RBMKConsolePlanner.prepareScreen(screen.type(), screen.columns(), columns);
            screens[i] = new RBMKConsolePlanner.ScreenState(screen.type(), screen.columns(), display.display());
        }
    }

    @Nullable
    private RBMKColumnBlockEntity columnAt(Level level, BlockPos pos) {
        return RBMKColumnBlockEntity.resolveOperationalColumn(level, pos);
    }

    @Nullable
    private BlockPos normalizeColumnTarget(BlockPos pos) {
        if (pos == null || level == null) {
            return null;
        }
        RBMKColumnBlockEntity column = RBMKColumnBlockEntity.resolveOperationalColumn(level, pos);
        return column == null ? null : column.getBlockPos();
    }

    private void clearColumns() {
        for (int i = 0; i < columns.length; i++) {
            columns[i] = null;
        }
    }

    private void applyManualLevel(double levelValue, int[] selectedColumns) {
        RBMKConsolePlanner.ManualLevelControlPlan plan =
                RBMKConsolePlanner.planManualLevelControl(levelValue, selectedColumns, target, rotation);
        for (RBMKConsolePlanner.ColumnAction action : plan.actions()) {
            RBMKColumnBlockEntity column = columnAt(level, action.worldPos());
            if (column != null && column.kind().control() && !column.kind().automatic()) {
                column.setControlTarget(plan.targetLevel());
            }
        }
    }

    private void applyColor(int rawColor, int[] selectedColumns) {
        RBMKConsolePlanner.ColorAssignmentPlan plan =
                RBMKConsolePlanner.planColorAssignment(rawColor, selectedColumns, target, rotation);
        for (RBMKConsolePlanner.ColumnAction action : plan.actions()) {
            RBMKColumnBlockEntity column = columnAt(level, action.worldPos());
            if (column != null && column.kind().control() && !column.kind().automatic()) {
                column.setManualControlColor(plan.color());
            }
        }
    }

    private void applyCompressorCycle(int[] selectedColumns) {
        RBMKConsolePlanner.CompressorCyclePlan plan =
                RBMKConsolePlanner.planCompressorCycle(selectedColumns, target, rotation);
        for (RBMKConsolePlanner.ColumnAction action : plan.actions()) {
            RBMKColumnBlockEntity column = columnAt(level, action.worldPos());
            if (column != null && column.kind() == com.hbm.ntm.block.RBMKColumnBlock.Kind.BOILER) {
                column.cycleBoilerCompressor();
            }
        }
    }

    private static int[] selectedFromLegacyControl(CompoundTag tag) {
        int[] selected = new int[RBMKConsolePlanner.CONSOLE_GRID_SIZE * RBMKConsolePlanner.CONSOLE_GRID_SIZE];
        int count = 0;
        for (String key : tag.getAllKeys()) {
            if (key.startsWith("sel_")) {
                int index = tag.getInt(key);
                if (index >= 0 && index < selected.length && count < selected.length) {
                    selected[count++] = index;
                }
            }
        }
        int[] result = new int[count];
        System.arraycopy(selected, 0, result, 0, count);
        return result;
    }

    private static boolean[] selectedBooleans(CompoundTag tag) {
        boolean[] selected = new boolean[RBMKConsolePlanner.CONSOLE_GRID_SIZE * RBMKConsolePlanner.CONSOLE_GRID_SIZE];
        for (int i = 0; i < selected.length; i++) {
            selected[i] = tag.getBoolean("s" + i);
        }
        return selected;
    }

    private void writeConsoleData(CompoundTag tag, boolean runtime) {
        RBMKConsolePlanner.ConsoleNbtPlan plan = RBMKConsolePlanner.nbtSnapshot(target, rotation, screens);
        tag.putInt(plan.targetXTag(), plan.target().getX());
        tag.putInt(plan.targetYTag(), plan.target().getY());
        tag.putInt(plan.targetZTag(), plan.target().getZ());
        tag.putByte(plan.rotationTag(), plan.rotation());
        for (int i = 0; i < plan.screens().length; i++) {
            RBMKConsolePlanner.ScreenState screen = plan.screens()[i];
            tag.putByte(plan.screenTypeTagPrefix() + i, (byte) screen.type().ordinal());
            tag.putIntArray(plan.screenColumnsTagPrefix() + i, screen.columns());
            if (runtime && screen.display() != null) {
                tag.putString("display" + i, screen.display());
            }
        }
        if (!runtime) return;
        tag.putIntArray("fluxBuffer", fluxBuffer);
        for (int i = 0; i < columns.length; i++) {
            RBMKConsolePlanner.ColumnSnapshot column = columns[i];
            if (column == null || column.type() == null) {
                tag.putByte("columnType" + i, (byte) -1);
            } else {
                tag.putByte("columnType" + i, (byte) column.type().ordinal());
                tag.put("columnData" + i, column.data().copy());
            }
        }
    }

    private void readConsoleData(CompoundTag tag, boolean runtime) {
        target = new BlockPos(
                tag.getInt(RBMKConsolePlanner.TARGET_X_TAG),
                tag.getInt(RBMKConsolePlanner.TARGET_Y_TAG),
                tag.getInt(RBMKConsolePlanner.TARGET_Z_TAG));
        rotation = Math.floorMod(tag.getByte(RBMKConsolePlanner.ROTATION_TAG), 4);
        RBMKConsolePlanner.ScreenType[] screenTypes = RBMKConsolePlanner.ScreenType.values();
        RBMKConsolePlanner.ScreenState[] nextScreens = RBMKConsolePlanner.defaultScreens();
        for (int i = 0; i < nextScreens.length; i++) {
            int typeOrdinal = tag.getByte(RBMKConsolePlanner.SCREEN_TYPE_TAG_PREFIX + i);
            RBMKConsolePlanner.ScreenType type = typeOrdinal >= 0 && typeOrdinal < screenTypes.length
                    ? screenTypes[typeOrdinal] : RBMKConsolePlanner.ScreenType.NONE;
            nextScreens[i] = new RBMKConsolePlanner.ScreenState(type,
                    tag.getIntArray(RBMKConsolePlanner.SCREEN_COLUMNS_TAG_PREFIX + i),
                    runtime && tag.contains("display" + i) ? tag.getString("display" + i) : null);
        }
        screens = nextScreens;
        if (!runtime) {
            fluxBuffer = new int[RBMKConsolePlanner.FLUX_BUFFER_SIZE];
            clearColumns();
            return;
        }
        int[] loadedFlux = tag.getIntArray("fluxBuffer");
        if (loadedFlux.length == fluxBuffer.length) {
            fluxBuffer = loadedFlux;
        }
        RBMKConsolePlanner.ColumnType[] columnTypes = RBMKConsolePlanner.ColumnType.values();
        for (int i = 0; i < columns.length; i++) {
            int ordinal = tag.contains("columnType" + i) ? tag.getByte("columnType" + i) : -1;
            if (ordinal < 0 || ordinal >= columnTypes.length) {
                columns[i] = null;
            } else {
                columns[i] = new RBMKConsolePlanner.ColumnSnapshot(
                        columnTypes[ordinal], tag.getCompound("columnData" + i));
            }
        }
    }

    private static void writeLegacyColumns(FriendlyByteBuf data, RBMKConsolePlanner.ColumnSnapshot[] columns) {
        RBMKConsolePlanner.ColumnSnapshot[] safeColumns = columns == null
                ? new RBMKConsolePlanner.ColumnSnapshot[0] : columns;
        for (int i = 0; i < RBMKConsolePlanner.CONSOLE_GRID_SIZE * RBMKConsolePlanner.CONSOLE_GRID_SIZE; i++) {
            RBMKConsolePlanner.ColumnSnapshot column = i < safeColumns.length ? safeColumns[i] : null;
            if (column == null || column.type() == null) {
                data.writeByte(-1);
            } else {
                data.writeByte((byte) column.type().ordinal());
                BufferUtil.writeNBT(data, column.data());
            }
        }
    }

    private void readLegacyColumns(FriendlyByteBuf data) {
        RBMKConsolePlanner.ColumnType[] columnTypes = RBMKConsolePlanner.ColumnType.values();
        RBMKConsolePlanner.ColumnSnapshot[] nextColumns =
                new RBMKConsolePlanner.ColumnSnapshot[RBMKConsolePlanner.CONSOLE_GRID_SIZE
                        * RBMKConsolePlanner.CONSOLE_GRID_SIZE];
        for (int i = 0; i < nextColumns.length; i++) {
            int ordinal = data.readByte();
            if (ordinal < 0 || ordinal >= columnTypes.length) {
                nextColumns[i] = null;
            } else {
                nextColumns[i] = new RBMKConsolePlanner.ColumnSnapshot(
                        columnTypes[ordinal], BufferUtil.readNBT(data));
            }
        }
        columns = nextColumns;
    }

    private void setChangedAndSync() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            if (!level.isClientSide) {
                networkPackNT(RBMKConsolePlanner.NETWORK_RANGE);
            }
        }
    }

    private boolean hasCompleteLayout() {
        return HbmRegistryUtil.isCurrentBlockEntity(this)
                && MultiblockHelper.isOperationalCoreLayoutComplete(level, worldPosition);
    }
}
