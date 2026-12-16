package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.block.PWRAssembledBlock;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnector;
import com.hbm.ntm.fluid.HbmFluidReceiver;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.util.NonNullConsumer;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class PWRAssembledBlockEntity extends BlockEntity
        implements HbmFluidConnector, HbmFluidReceiver, RORValueProvider, RORInteractive {
    private static final int SIDE_COUNT = Direction.values().length + 1;
    private ResourceLocation originalBlockId;
    private BlockState originalState;
    private BlockPos corePos;
    @Nullable
    private BlockState portState;
    /**
     * This position owns the optionals it exposes. A controller-owned optional
     * must never escape through an assembled port, because automation caches
     * capabilities by the port position rather than by the controller.
     */
    @Nullable
    private LazyOptional<?>[] forwardedCapabilities;
    private boolean retiringCapabilities;

    public PWRAssembledBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PWR_BLOCK.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PWRAssembledBlockEntity blockEntity) {
        if (level.getGameTime() % 20L != 0L || blockEntity.corePos == null || blockEntity.isRemoved()) {
            return;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(
                blockEntity.corePos.getX() >> 4, blockEntity.corePos.getZ() >> 4);
        if (chunk == null) {
            return;
        }
        BlockEntity core = chunk.getBlockEntity(blockEntity.corePos, LevelChunk.EntityCreationType.IMMEDIATE);
        if (!(core instanceof PWRControllerBlockEntity controller) || !controller.isAssembled()
                || (blockEntity.isPort() && !controller.ownsPort(pos))) {
            blockEntity.restoreOriginalBlock();
        }
    }

    public void setOriginal(BlockState state, BlockPos corePos, boolean port) {
        invalidateForwardedCapabilities();
        this.originalState = state;
        this.originalBlockId = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        this.corePos = corePos.immutable();
        setPortState(port);
        setChanged();
    }

    private void setPortState(boolean port) {
        // Block states are canonical. Validate the saved component once, but still compare
        // the live block state on every access in case a neighbor changes the port bit.
        portState = port && ModBlocks.PWR_PORT.getId().equals(originalBlockId)
                ? ModBlocks.PWR_BLOCK.get().defaultBlockState().setValue(PWRAssembledBlock.PORT, true)
                : null;
    }

    public boolean isPort() {
        return portState != null;
    }

    boolean isUnclaimed() {
        return !isRemoved() && corePos == null && !hasOriginalBlock();
    }

    boolean isLinkedTo(BlockPos controller) {
        return controller.equals(corePos) && hasOriginalBlock();
    }

    @Override
    public boolean canConnectFluid(FluidType type, @Nullable Direction side) {
        // Like metadata 1 in BlockPWR, the block state is also available to
        // client-side duct rendering without synchronizing the saved core position.
        BlockState state = getBlockState();
        return !isRemoved() && state.hasProperty(PWRAssembledBlock.PORT) && state.getValue(PWRAssembledBlock.PORT);
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        PWRControllerBlockEntity core = getPortCore();
        return core == null ? List.of() : core.getAllTanks();
    }

    @Override
    public long getDemand(FluidType type, int pressure) {
        PWRControllerBlockEntity core = getPortCore();
        return core == null ? 0L : core.getDemand(type, pressure);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        PWRControllerBlockEntity core = getPortCore();
        return core == null ? amount : core.transferFluid(type, pressure, amount);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            PWRAssembledBlock.refreshConnectedTextureNeighborhood(level, worldPosition);
        }
    }

    @Nullable
    public BlockState getOriginalState() {
        return originalState;
    }

    public void invalidateController() {
        if (level != null && corePos != null
                && level.getBlockEntity(corePos) instanceof PWRControllerBlockEntity controller
                && (!isPort() || controller.ownsPort(worldPosition))) {
            controller.setAssembled(false);
        }
    }

    public void suppressRestore() {
        invalidateForwardedCapabilities();
        originalBlockId = null;
        originalState = null;
        corePos = null;
        portState = null;
        setChanged();
    }

    public void restoreOriginalBlock() {
        if (level == null || level.isClientSide || originalBlockId == null) {
            return;
        }
        Block original = ForgeRegistries.BLOCKS.getValue(originalBlockId);
        if (original == null || original == ModBlocks.PWR_BLOCK.get()) {
            return;
        }
        BlockState restored = originalState != null && originalState.is(original)
                ? originalState
                : original.defaultBlockState();
        suppressRestore();
        level.setBlock(worldPosition, restored, Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (originalBlockId != null) {
            tag.putString("block", originalBlockId.toString());
        }
        if (originalState != null) {
            tag.put("state", NbtUtils.writeBlockState(originalState));
        }
        if (corePos != null) {
            tag.putInt("cX", corePos.getX());
            tag.putInt("cY", corePos.getY());
            tag.putInt("cZ", corePos.getZ());
        }
        tag.putBoolean("port", isPort());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        invalidateForwardedCapabilities();
        originalBlockId = null;
        originalState = null;
        corePos = null;
        if (tag.contains("block", Tag.TAG_STRING)) {
            originalBlockId = ResourceLocation.tryParse(tag.getString("block"));
        } else if (tag.contains("block", Tag.TAG_INT) && tag.getInt("block") == 0) {
            originalBlockId = null;
        }
        if (tag.contains("state", Tag.TAG_COMPOUND)) {
            originalState = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("state"));
            originalBlockId = ForgeRegistries.BLOCKS.getKey(originalState.getBlock());
        }
        if (tag.contains("cX")) {
            corePos = new BlockPos(tag.getInt("cX"), tag.getInt("cY"), tag.getInt("cZ"));
        }
        setPortState(tag.contains("port") ? tag.getBoolean("port") : getBlockState().hasProperty(PWRAssembledBlock.PORT)
                && getBlockState().getValue(PWRAssembledBlock.PORT));
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER || capability == ForgeCapabilities.FLUID_HANDLER) {
            PWRControllerBlockEntity core = getPortCore();
            return core == null ? LazyOptional.empty() : forwardedCapability(core, capability, side);
        }
        return super.getCapability(capability, side);
    }

    private <T> LazyOptional<T> forwardedCapability(PWRControllerBlockEntity core, Capability<T> capability,
            @Nullable Direction side) {
        // Each capability has six faces plus the unsided view. Casings need no cache.
        int index = (side == null ? 0 : side.ordinal() + 1)
                + (capability == ForgeCapabilities.ITEM_HANDLER ? 0 : SIDE_COUNT);
        if (forwardedCapabilities == null) {
            forwardedCapabilities = new LazyOptional<?>[2 * SIDE_COUNT];
        }
        LazyOptional<?>[] views = forwardedCapabilities;
        LazyOptional<?> cached = views[index];
        if (cached != null && cached.isPresent()) {
            return cached.cast();
        }
        LazyOptional<T> controllerCapability = core.getCapability(capability, side);
        if (!controllerCapability.isPresent()) {
            return LazyOptional.empty();
        }
        LazyOptional<T> forwarded = capability == ForgeCapabilities.ITEM_HANDLER
                ? new PortItemHandler(side).view.cast()
                : new PortFluidHandler(side).view.cast();
        views[index] = forwarded;
        NonNullConsumer<LazyOptional<T>> onControllerRemoved = ignored -> {
            if (views[index] == forwarded) {
                views[index] = null;
            }
            forwarded.invalidate();
        };
        controllerCapability.addListener(onControllerRemoved);
        forwarded.addListener(ignored -> {
            // Only detach on port-side retirement. Forge is iterating its listeners during core invalidation.
            if (controllerCapability.isPresent()) {
                controllerCapability.removeListener(onControllerRemoved);
            }
        });
        return forwarded;
    }

    private void invalidateForwardedCapabilities() {
        LazyOptional<?>[] previous = forwardedCapabilities;
        if (previous == null) {
            return;
        }
        forwardedCapabilities = null;
        retiringCapabilities = true;
        try {
            for (LazyOptional<?> view : previous) {
                if (view != null) {
                    view.invalidate();
                }
            }
        } finally {
            retiringCapabilities = false;
        }
    }

    @Override
    public void invalidateCaps() {
        invalidateForwardedCapabilities();
        super.invalidateCaps();
    }

    @Override
    public void setRemoved() {
        invalidateForwardedCapabilities();
        super.setRemoved();
        if (level != null && level.isClientSide) {
            PWRAssembledBlock.refreshConnectedTextureNeighborhood(level, worldPosition);
        }
    }

    @Override
    public void onChunkUnloaded() {
        invalidateForwardedCapabilities();
        super.onChunkUnloaded();
    }

    @Override
    public String[] getFunctionInfo() {
        return PWRControllerBlockEntity.ROR;
    }

    @Override
    public String provideRORValue(String name) {
        if (!isPort()) {
            return "";
        }
        PWRControllerBlockEntity core = getPortCore();
        return core != null ? core.provideRORValue(name) : null;
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        if (!isPort()) {
            return "";
        }
        PWRControllerBlockEntity core = getPortCore();
        return core != null ? core.runRORFunction(name, params) : null;
    }

    @Nullable
    private PWRControllerBlockEntity getPortCore() {
        if (!isActivePort() || level == null || corePos == null || level.isOutsideBuildHeight(corePos)) {
            return null;
        }
        var chunks = level.getChunkSource();
        int cx = corePos.getX() >> 4;
        int cz = corePos.getZ() >> 4;
        LevelChunk chunk = chunks.getChunkNow(cx, cz);
        if (chunk == null) {
            return null;
        }
        // A distant port can be inaccessible for many ticks before Forge actually removes its BE.
        int px = worldPosition.getX() >> 4;
        int pz = worldPosition.getZ() >> 4;
        if ((cx != px || cz != pz) && chunks.getChunkNow(px, pz) == null) {
            return null;
        }
        return chunk.getBlockEntity(corePos, LevelChunk.EntityCreationType.IMMEDIATE)
                instanceof PWRControllerBlockEntity core && core.ownsPort(worldPosition) ? core : null;
    }

    private boolean isActivePort() {
        return portState != null && getBlockState() == portState && !retiringCapabilities && !isRemoved();
    }

    private boolean hasOriginalBlock() {
        return originalBlockId != null || originalState != null;
    }

    private final class PortItemHandler implements IItemHandler {
        private final LazyOptional<IItemHandler> view = LazyOptional.of(() -> this);
        private final Direction side;

        private PortItemHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Nullable
        private IItemHandler current() {
            // A resolved handler can outlive the port or the controller that supplied this view.
            PWRControllerBlockEntity core = view.isPresent() ? getPortCore() : null;
            return core == null ? null : core.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
        }

        @Override
        public int getSlots() {
            IItemHandler handler = current();
            return handler == null ? 0 : handler.getSlots();
        }

        @Override
        public @NotNull net.minecraft.world.item.ItemStack getStackInSlot(int slot) {
            IItemHandler handler = current();
            return handler == null ? net.minecraft.world.item.ItemStack.EMPTY : handler.getStackInSlot(slot);
        }

        @Override
        public @NotNull net.minecraft.world.item.ItemStack insertItem(int slot,
                @NotNull net.minecraft.world.item.ItemStack stack, boolean simulate) {
            IItemHandler handler = current();
            return handler == null ? stack : handler.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull net.minecraft.world.item.ItemStack extractItem(int slot, int amount, boolean simulate) {
            IItemHandler handler = current();
            return handler == null ? net.minecraft.world.item.ItemStack.EMPTY : handler.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            IItemHandler handler = current();
            return handler == null ? 0 : handler.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull net.minecraft.world.item.ItemStack stack) {
            IItemHandler handler = current();
            return handler != null && handler.isItemValid(slot, stack);
        }
    }

    private final class PortFluidHandler implements IFluidHandler {
        private final LazyOptional<IFluidHandler> view = LazyOptional.of(() -> this);
        private final Direction side;

        private PortFluidHandler(@Nullable Direction side) {
            this.side = side;
        }

        @Nullable
        private IFluidHandler current() {
            PWRControllerBlockEntity core = view.isPresent() ? getPortCore() : null;
            return core == null ? null : core.getCapability(ForgeCapabilities.FLUID_HANDLER, side).orElse(null);
        }

        @Override
        public int getTanks() {
            IFluidHandler handler = current();
            return handler == null ? 0 : handler.getTanks();
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            IFluidHandler handler = current();
            return handler == null ? FluidStack.EMPTY : handler.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler handler = current();
            return handler == null ? 0 : handler.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            IFluidHandler handler = current();
            return handler != null && handler.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler handler = current();
            return handler == null ? 0 : handler.fill(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            IFluidHandler handler = current();
            return handler == null ? FluidStack.EMPTY : handler.drain(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            IFluidHandler handler = current();
            return handler == null ? FluidStack.EMPTY : handler.drain(maxDrain, action);
        }
    }
}
