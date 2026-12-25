package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.ntl.PneumaticConnector;
import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.client.ClientGeometryInvalidationBridge;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnectionUtil;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.menu.PneumaticTubeMenu;
import com.hbm.ntm.network.HbmLegacyControlReceiver;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticEndpoint;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticItemAccess;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNetwork;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil;
import com.hbm.ntm.util.HbmItemStackUtil;
import com.hbm.ntm.util.LegacyPatternMatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class PneumaticTubeBlockEntity extends PneumaticAirBlockEntity
        implements MenuProvider, PneumaticEndpoint, HbmLegacyControlReceiver, PneumaticFilterSettings {
    public static final ModelProperty<PneumaticTubeRenderData> RENDER_DATA_PROPERTY = new ModelProperty<>();
    public static final int FILTER_SLOTS = 15;
    public static final int AIR_COST_PER_SEND = 50;
    public static final int SEND_INTERVAL_TICKS = 5;
    public static final int RECEIVER_INTERVAL_TICKS = 10;

    private static final String TAG_FILTER = "Filter";
    private static final String TAG_FILTER_SLOT = "Slot";
    private static final String TAG_INSERTION = "insertionDir";
    private static final String TAG_EJECTION = "ejectionDir";
    private static final String TAG_WHITELIST = "whitelist";
    private static final String TAG_REDSTONE = "redstone";
    private static final String TAG_SEND_ORDER = "sendOrder";
    private static final String TAG_RECEIVE_ORDER = "receiveOrder";
    private static final String TAG_SEND_COUNTER = "sendCounter";

    private final LegacyPatternMatcher pattern = new LegacyPatternMatcher(FILTER_SLOTS);
    private final ItemStackHandler filter = new ItemStackHandler(FILTER_SLOTS) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChangedAndUpdate();
        }
    };
    private Direction insertionDirection;
    private Direction ejectionDirection;
    private boolean whitelist;
    private boolean redstone;
    private byte sendOrder = PneumaticNetwork.SEND_FIRST;
    private byte receiveOrder = PneumaticNetwork.RECEIVE_ROBIN;
    private int sendCounter;
    private int soundDelay;

    public PneumaticTubeBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.PNEUMATIC_TUBE.get(), pos, state);
    }

    protected PneumaticTubeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PneumaticTubeBlockEntity tube) {
        if (level.isClientSide || !tube.isLoaded()) return;
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, tube);
        tube.serverTick();
        tube.networkPackNT(15);
    }

    private void serverTick() {
        refreshPneumaticNode();
        if (soundDelay > 0) {
            soundDelay--;
        }

        var network = getPneumaticNet();
        if (network == null) {
            return;
        }

        // Legacy TileEntityPneumoTube runs all compressor work before its
        // independent endpoint-registration pass.  In particular, a failed
        // compressor send never suppresses receiver registration below.
        if (isCompressor() && !isRedstoneBlocked()
                && isLegacyCompressorSendTick(level.getGameTime(), worldPosition)
                && compair().getFill() >= AIR_COST_PER_SEND) {
            Optional<PneumaticItemAccess> source = PneumaticUtil.sourceAccess(level, worldPosition, insertionDirection);
            if (source.isPresent()) {
                boolean sent = network.send(
                        source.get(),
                        this,
                        sendOrder,
                        receiveOrder,
                        PneumaticUtil.rangeForPressure(compair().getPressure()),
                        sendCounter);
                sendCounter++;
                if (sent) {
                    compair().drain(AIR_COST_PER_SEND, false);
                    setChanged();
                    if (soundDelay <= 0 && !isMuffled()) {
                        LegacySoundPlayer.playLegacyTubeFwoomp(level, worldPosition, 0.25F, 0.9F, 0.2F);
                        soundDelay = 20;
                    }
                }
            }
        }

        if (network.isValid() && isEndpoint() && level.getGameTime() % RECEIVER_INTERVAL_TICKS == 0L) {
            PneumaticUtil.receiver(level, worldPosition, ejectionDirection, this)
                    .ifPresent(network::addReceiver);
        }
    }

    public Direction getInsertionDirection() {
        return insertionDirection;
    }

    public Direction getEjectionDirection() {
        return ejectionDirection;
    }

    /**
     * A client-side snapshot of the exact connection categories used by the legacy tube renderer.
     */
    public record PneumaticTubeRenderData(int pneumaticMask, int airMask, @Nullable Direction insertion,
                                          @Nullable Direction ejection) {
        public boolean hasEndpoint() {
            return insertion != null || ejection != null;
        }
    }

    /**
     * Keeps TileEntityPneumoTube's signed-int send phase exactly: the legacy
     * code narrowed {@code worldTime + identifier} before taking its absolute
     * value. Moving {@code abs} onto the identifier changes the five-tick
     * cadence for negative coordinates and at int wraparound.
     */
    private static boolean isLegacyCompressorSendTick(long gameTime, BlockPos pos) {
        int randTime = Math.abs((int) (gameTime + PneumaticUtil.identifier(pos)));
        return randTime % SEND_INTERVAL_TICKS == 0;
    }

    @Override
    public @NotNull ModelData getModelData() {
        return tubeModelData().build();
    }

    protected ModelData.Builder tubeModelData() {
        return ModelData.builder().with(RENDER_DATA_PROPERTY, new PneumaticTubeRenderData(
                collectPneumaticConnectionMask(), collectAirConnectionMask(), insertionDirection, ejectionDirection));
    }

    public boolean isRedstoneEnabled() {
        return redstone;
    }

    public int getSendOrder() {
        return sendOrder;
    }

    public int getReceiveOrder() {
        return receiveOrder;
    }

    public void cycleInsertionDirection() {
        insertionDirection = nextValidInventoryDirection(insertionDirection, ejectionDirection);
        onEndpointDirectionChanged();
    }

    public void cycleEjectionDirection() {
        ejectionDirection = nextValidInventoryDirection(ejectionDirection, insertionDirection);
        onEndpointDirectionChanged();
    }

    public void setWhitelist(boolean whitelist) {
        this.whitelist = whitelist;
        setChanged();
    }

    public void setRedstone(boolean redstone) {
        this.redstone = redstone;
        setChanged();
    }

    public void setSendOrder(byte sendOrder) {
        this.sendOrder = (byte) Math.floorMod(sendOrder, 3);
        setChanged();
    }

    public void setReceiveOrder(byte receiveOrder) {
        this.receiveOrder = (byte) Math.floorMod(receiveOrder, 2);
        setChanged();
    }

    public ItemStack getFilterStack(int slot) {
        return slot >= 0 && slot < FILTER_SLOTS ? filter.getStackInSlot(slot) : ItemStack.EMPTY;
    }

    public ItemStackHandler getFilterItems() {
        return filter;
    }

    public void setFilterStack(int slot, ItemStack stack) {
        if (slot < 0 || slot >= FILTER_SLOTS) {
            return;
        }
        filter.setStackInSlot(slot, HbmItemStackUtil.carefulCopyWithSize(stack, 1));
    }

    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        return PneumaticFilterSettings.copy(filter);
    }

    @Override
    public void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) {
        PneumaticFilterSettings.paste(tag, index, FILTER_SLOTS, (slot, pattern) -> {
            setFilterStack(slot, pattern);
            // The target advances its own mode instead of copying the source mode.
            nextMode(slot);
        });
    }

    public int getModeIndex(int slot) {
        return pattern.getModeIndex(getFilterStack(slot), slot);
    }

    public void nextMode(int slot) {
        pattern.nextMode(getFilterStack(slot), slot);
        setChangedAndUpdate();
    }

    public void updatePatternSlot(int slot, ItemStack stack) {
        pattern.initPatternSmart(stack, slot);
        setChangedAndUpdate();
    }

    public boolean isCompressor() {
        return insertionDirection != null;
    }

    public boolean isEndpoint() {
        return ejectionDirection != null;
    }

    @Override
    public boolean matchesFilter(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        for (int slot = 0; slot < FILTER_SLOTS; slot++) {
            ItemStack filterStack = filter.getStackInSlot(slot);
            if (!filterStack.isEmpty() && pattern.isValidForFilter(filterStack, slot, stack)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isWhitelist() {
        return whitelist;
    }

    @Override
    public BlockPos getPneumaticPos() {
        return worldPosition;
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return type == HbmFluids.AIR && pressure == compair().getPressure()
                ? Math.max(1L, Math.min(100L, compair().getSpace() / 25L))
                : 0L;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return isCompressor();
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return isCompressor()
                && side != null
                && side != insertionDirection
                && side != ejectionDirection
                && type == HbmFluids.AIR;
    }

    public boolean hasPneumaticConnection(Direction side) {
        return side != null
                && com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, worldPosition.relative(side))
                && level.getBlockEntity(worldPosition.relative(side)) instanceof PneumaticConnector connector
                && connector.canConnectPneumatic(side.getOpposite());
    }

    public boolean hasAirConnection(Direction side) {
        return side != null
                && isCompressor()
                && side != insertionDirection
                && side != ejectionDirection
                && com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, worldPosition.relative(side))
                && !(level.getBlockEntity(worldPosition.relative(side)) instanceof PneumaticTubeBlockEntity)
                && HbmFluidConnectionUtil.canConnect(level, worldPosition, HbmFluids.AIR, this, side);
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return canConnectFluid(HbmFluids.AIR, side) ? HbmFluidSideMode.INPUT : HbmFluidSideMode.NONE;
    }

    @Override
    protected int getInputPressure(@Nullable Direction side) {
        return compair().getPressure();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putByte(TAG_INSERTION, directionToByte(insertionDirection));
        tag.putByte(TAG_EJECTION, directionToByte(ejectionDirection));
        tag.putBoolean(TAG_WHITELIST, whitelist);
        tag.putBoolean(TAG_REDSTONE, redstone);
        tag.putByte(TAG_SEND_ORDER, sendOrder);
        tag.putByte(TAG_RECEIVE_ORDER, receiveOrder);
        tag.putInt(TAG_SEND_COUNTER, sendCounter);
        HbmItemStackUtil.saveSlottedItemsToTag(tag, TAG_FILTER, TAG_FILTER_SLOT, filter);
        pattern.writeToNbt(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        insertionDirection = byteToDirection(tag.getByte(TAG_INSERTION));
        ejectionDirection = byteToDirection(tag.getByte(TAG_EJECTION));
        invalidateFluidHandlers();
        whitelist = tag.getBoolean(TAG_WHITELIST);
        redstone = tag.getBoolean(TAG_REDSTONE);
        sendOrder = tag.getByte(TAG_SEND_ORDER);
        receiveOrder = tag.getByte(TAG_RECEIVE_ORDER);
        sendCounter = tag.getInt(TAG_SEND_COUNTER);
        soundDelay = 0;
        HbmItemStackUtil.loadSlottedItems(tag, TAG_FILTER, TAG_FILTER_SLOT, filter);
        pattern.readFromNbt(tag);
        refreshTubeModelData();
    }

    /**
     * Legacy TileEntityPneumoTube sent its live control state through networkPackNT and
     * sent the endpoint directions in its description packet.  Both are needed by the
     * modern baked model and collision shape as soon as a client starts tracking a chunk.
     */
    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeRuntimeState(tag);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readRuntimeState(tag);
        refreshTubeModelData();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.pneumoTube");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PneumaticTubeMenu(containerId, inventory, this);
    }

    @Override
    public boolean hasPermission(ServerPlayer player) {
        return com.hbm.ntm.network.HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, this);
    }

    @Override
    public void receiveControl(ServerPlayer player, CompoundTag data) {
        if (data.contains("whitelist")) {
            whitelist = !whitelist;
        }
        if (data.contains("redstone")) {
            redstone = !redstone;
        }
        if (data.contains("pressure")) {
            int pressure = compair().getPressure() + 1;
            if (pressure > 5) {
                pressure = 1;
            }
            compair().withPressure(pressure);
        }
        if (data.contains("send")) {
            setSendOrder((byte) (sendOrder + 1));
        }
        if (data.contains("receive")) {
            setReceiveOrder((byte) (receiveOrder + 1));
        }
        setChangedAndUpdate();
    }

    private void setChangedAndUpdate() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        refreshTubeModelData();
    }

    private Direction nextValidInventoryDirection(@Nullable Direction current, @Nullable Direction other) {
        Direction[] values = Direction.values();
        int start = current == null ? -1 : current.ordinal();
        for (int i = 0; i <= values.length; i++) {
            int next = (start + 1 + i) % (values.length + 1);
            Direction candidate = next == values.length ? null : values[next];
            if (candidate == null) {
                return null;
            }
            if (candidate == other) {
                continue;
            }
            if (level == null || PneumaticUtil.itemAccess(level, worldPosition.relative(candidate), candidate.getOpposite()).isPresent()) {
                return candidate;
            }
        }
        return null;
    }

    private boolean isRedstoneBlocked() {
        return level != null && NetworkBlockUpdates.hasNeighborSignal(level, worldPosition) != redstone;
    }

    private void onEndpointDirectionChanged() {
        invalidateFluidHandlers();
        // Inventory endpoint configuration does not change the tube's fixed
        // six-way pneumatic topology. Retain its network and live caches.
        refreshPneumaticNode();
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
            notifyFluidNeighbors();
        }
    }

    private int collectPneumaticConnectionMask() {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (hasPneumaticConnection(direction)) {
                mask |= directionMask(direction);
            }
        }
        return mask;
    }

    private int collectAirConnectionMask() {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (hasAirConnection(direction)) {
                mask |= directionMask(direction);
            }
        }
        return mask;
    }

    private void refreshTubeModelData() {
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            ClientGeometryInvalidationBridge.scheduleWithNeighbors(worldPosition);
        }
    }

    private static int directionMask(Direction direction) {
        return switch (direction) {
            case EAST -> 32;
            case WEST -> 16;
            case UP -> 8;
            case DOWN -> 4;
            case SOUTH -> 2;
            case NORTH -> 1;
        };
    }

    private static byte directionToByte(@Nullable Direction direction) {
        return direction == null ? (byte) -1 : (byte) direction.ordinal();
    }

    @Nullable
    private static Direction byteToDirection(byte value) {
        Direction[] values = Direction.values();
        return value >= 0 && value < values.length ? values[value] : null;
    }

    private void writeRuntimeState(CompoundTag tag) {
        tag.putByte(TAG_INSERTION, directionToByte(insertionDirection));
        tag.putByte(TAG_EJECTION, directionToByte(ejectionDirection));
        tag.putBoolean(TAG_WHITELIST, whitelist);
        tag.putBoolean(TAG_REDSTONE, redstone);
        tag.putByte(TAG_SEND_ORDER, sendOrder);
        tag.putByte(TAG_RECEIVE_ORDER, receiveOrder);
        pattern.writeToNbt(tag);
    }

    private void readRuntimeState(CompoundTag tag) {
        insertionDirection = byteToDirection(tag.getByte(TAG_INSERTION));
        ejectionDirection = byteToDirection(tag.getByte(TAG_EJECTION));
        whitelist = tag.getBoolean(TAG_WHITELIST);
        redstone = tag.getBoolean(TAG_REDSTONE);
        sendOrder = tag.getByte(TAG_SEND_ORDER);
        receiveOrder = tag.getByte(TAG_RECEIVE_ORDER);
        pattern.readFromNbt(tag);
    }
}
