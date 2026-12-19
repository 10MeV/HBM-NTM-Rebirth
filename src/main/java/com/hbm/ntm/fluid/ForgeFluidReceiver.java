package com.hbm.ntm.fluid;

import com.hbm.ntm.api.tile.LoadedTile;
import com.hbm.ntm.network.LoadedTileAccessCache;
import com.hbm.ntm.uninos.HbmNetworkNode.NodeConnection;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

/** A physical Forge face. Only a typed pipe may also draw from this face for MK2 receivers. */
final class ForgeFluidReceiver implements HbmFluidReceiver, LoadedTile {
    // Direct and network ports can belong to the same machine. Hold a source
    // by identity only until its Forge callbacks and corresponding debit finish.
    private static final ThreadLocal<PendingOutputs> PENDING = ThreadLocal.withInitial(PendingOutputs::new);
    // Faces in the same chunk can share a weak reference. Neither side of
    // this index keeps a chunk alive. The ticket status is never cached.
    private static final ThreadLocal<WeakHashMap<LevelChunk, WeakReference<LevelChunk>>> CHUNKS =
            ThreadLocal.withInitial(WeakHashMap::new);

    static PendingOutputs pendingOutputs() {
        return PENDING.get();
    }

    static final class PendingOutputs {
        private HbmFluidProvider[] sources = new HbmFluidProvider[4];
        private int size;

        boolean contains(HbmFluidProvider source) {
            for (int i = 0; i < size; ++i) {
                if (sources[i] == source) return true;
            }
            return size > 0 && overlaps(source.getAllTanks());
        }

        // Different sides and multiblock proxies can wrap the same inventory.
        // Inspect tanks only for calls nested inside a pending Forge transfer.
        boolean overlaps(List<HbmFluidTank> tanks) {
            if (size == 0 || tanks == null || tanks.isEmpty()) return false;
            for (int i = 0; i < size; ++i) {
                List<HbmFluidTank> held = sources[i].getAllTanks();
                if (held == null) continue;
                for (HbmFluidTank tank : held) {
                    if (tank == null) continue;
                    for (HbmFluidTank candidate : tanks) {
                        if (candidate == tank) return true;
                    }
                }
            }
            return false;
        }

        int size() {
            return size;
        }

        void hold(HbmFluidProvider source) {
            if (size == sources.length) {
                sources = Arrays.copyOf(sources, size * 2);
            }
            sources[size++] = source;
        }

        void release(int depth) {
            while (size > depth) {
                sources[--size] = null;
            }
        }
    }

    // Inputs are created on the server thread. Assign adjacent hashes so the
    // legacy HashMap visits nearby ports together rather than in random order.
    private static int nextInputId;
    private final int inputId = nextInputId++;
    private final HbmFluidNode node;
    private final HbmFluidConnector host;
    private final BlockEntity hostTile;
    private final Direction direction;
    private final FluidType type;
    private final HbmFluidForgeMappings.ExportTemplate template;
    private final int exportRevision = HbmFluidForgeMappings.exportRevision();
    private BlockEntity target;
    private LazyOptional<IFluidHandler> capability = LazyOptional.empty();
    private IFluidHandler handler;
    private FluidStack demandProbe;
    private FluidStack drainProbe;
    private WeakReference<LevelChunk> targetChunk;
    private WeakReference<LevelChunk> sourceChunk;
    private WeakReference<LevelChunk> originChunk;
    private final BlockPos origin;
    private final BlockPos destination;
    private final BlockPos source;
    private final boolean remote;
    private final boolean crossesChunk;
    private LazyOptional<IFluidHandler> pipeOutput;
    private boolean retired;
    private boolean pipeFace;

    ForgeFluidReceiver(HbmFluidNode node, HbmFluidConnector host, NodeConnection point) {
        this.node = node;
        this.host = host;
        this.hostTile = host instanceof BlockEntity tile ? tile : null;
        this.direction = point.direction();
        this.type = node.getFluidType();
        template = HbmFluidForgeMappings.exportTemplate(type);
        origin = node.getPos();
        destination = point.pos();
        source = destination.relative(direction.getOpposite());
        remote = ChunkPos.asLong(origin) != ChunkPos.asLong(destination)
                && ChunkPos.asLong(origin) != ChunkPos.asLong(source);
        crossesChunk = ChunkPos.asLong(source) != ChunkPos.asLong(destination);
    }

    @Override
    public int hashCode() {
        return inputId;
    }

    private static boolean external(BlockEntity target) {
        // Native endpoints subscribe themselves. A rejected face or a multiblock proxy
        // must not gain a second route to the same inventory via its Forge view.
        return target != null && !target.isRemoved() && !(target instanceof HbmFluidConnector)
                && !(target instanceof HbmFluidUser)
                && !(target.getBlockState().getBlock() instanceof HbmFluidConnectorBlock);
    }

    static boolean canConnect(BlockEntity target, Direction side, FluidType type) {
        if (!external(target) || side == null || !HbmFluidForgeMappings.canExport(type)) {
            return false;
        }
        IFluidHandler view = target.getCapability(ForgeCapabilities.FLUID_HANDLER, side).orElse(null);
        // Rendering must never simulate a transfer into a client-side inventory.
        boolean visualOnly = target.getLevel() != null && target.getLevel().isClientSide;
        return acceptsType(view, type, visualOnly, null) || offersType(view, type, visualOnly);
    }

    private static boolean acceptsType(IFluidHandler handler, FluidType type, boolean knownVirtualInput,
            HbmFluidForgeMappings.ExportTemplate template) {
        if (handler == null || handler instanceof ForgeFluidHandlerAdapter) {
            return false;
        }
        // isFluidValid describes the filter independently of current fill. A
        // zero-tank inventory cannot report a filter. Once it has accepted this
        // type, keep the same live capability attached even when completely full.
        int tanks = handler.getTanks();
        if (tanks == 0 && knownVirtualInput) {
            return true;
        }
        FluidStack sample = template == null ? HbmFluidForgeMappings.toForge(type, 1) : template.offer(1);
        if (sample.isEmpty()) {
            return false;
        }
        for (int i = 0; i < tanks; i++) {
            if (handler.isFluidValid(i, sample)) {
                return true;
            }
        }
        return tanks == 0 && handler.fill(sample, FluidAction.SIMULATE) > 0;
    }

    // An output-only tank may reject every fill. Check its advertised contents
    // without executing anything, even on the client. Virtual handlers have no slots.
    private static boolean offersType(IFluidHandler view, FluidType type, boolean visualOnly) {
        if (view == null || view instanceof ForgeFluidHandlerAdapter) return false;
        int tanks = view.getTanks();
        for (int i = 0; i < tanks; i++) {
            if (HbmFluidForgeMappings.fromForge(view.getFluidInTank(i)) == type) return true;
        }
        if (tanks != 0 || visualOnly) return false;
        FluidStack sample = HbmFluidForgeMappings.toForge(type, 1);
        return !sample.isEmpty() && HbmFluidForgeMappings.fromForge(view.drain(sample, FluidAction.SIMULATE)) == type;
    }

    boolean refresh(Level level, HbmFluidNet net, boolean pipe) {
        boolean connected = handler != null;
        BlockEntity current = loadedTarget(level);
        if (retired) {
            return false;
        }
        boolean sameView = current == target && capability.isPresent();
        if (connected && !sameView) {
            // A simulation or another receiver's callback can cause a rebind.
            // An in-flight allocation must never follow it to the new handler.
            ForgeFluidReceiver fresh = disconnect(net);
            if (!fresh.retired) {
                fresh.refresh(level, net, pipe);
            }
            return true;
        }
        LazyOptional<IFluidHandler> next = sameView ? capability : external(current)
                ? current.getCapability(ForgeCapabilities.FLUID_HANDLER, direction.getOpposite())
                : LazyOptional.empty();
        IFluidHandler view = sameView && connected ? handler : next.orElse(null);
        boolean accepts = acceptsType(view, type, connected && sameView, template)
                || (pipe && !retired && offersType(view, type, false));
        // Forge callbacks (including a zero-tank discovery probe) can detach this
        // very face. Publish only after all callbacks have returned.
        if (retired || node.getNet() != net || net.getFluidType() != type || !net.isValid() || node.isExpired()
                || exportRevision != HbmFluidForgeMappings.exportRevision()) {
            return false;
        }
        if (!connected) {
            if (current != target || next != capability) invalidatePipeOutput();
            pipeFace = pipe;
            target = current;
            capability = next;
        }
        if (!accepts || !next.isPresent() || current.isRemoved()) {
            if (connected) disconnect(net);
            return connected;
        }
        if (!connected) handler = view;
        net.addReceiver(this);
        if (pipe && !connected && hostTile != null) {
            // The neighbour may have checked the pipe before its first network tick.
            level.neighborChanged(destination, hostTile.getBlockState().getBlock(), source);
        }
        return connected != (handler != null);
    }

    private ForgeFluidReceiver disconnect(HbmFluidNet net) {
        ForgeFluidReceiver fresh = new ForgeFluidReceiver(node, host, new NodeConnection(destination, direction));
        node.replaceExternalInput(this, fresh);
        net.removeReceiver(this);
        retire();
        return fresh;
    }

    private BlockEntity loadedTarget(Level level) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()
                || server.isOutsideBuildHeight(destination)) {
            return null;
        }
        // Remote ports can span three chunks. Resolve only distinct positions
        // and never retain an unloaded chunk through an idle conductor.
        if (crossesChunk) {
            sourceChunk = bindChunk(server, source, sourceChunk);
            if (sourceChunk == null) return null;
        }
        if (remote) {
            originChunk = bindChunk(server, origin, originChunk);
            if (originChunk == null) return null;
        }
        targetChunk = bindChunk(server, destination, targetChunk);
        LevelChunk chunk = targetChunk == null ? null : targetChunk.get();
        return chunk == null ? null : chunk.getBlockEntity(destination);
    }

    private static WeakReference<LevelChunk> bindChunk(ServerLevel level, BlockPos pos, WeakReference<LevelChunk> cached) {
        if (cached != null && resident(cached, level)) {
            return cached;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : CHUNKS.get().computeIfAbsent(chunk, WeakReference::new);
    }

    // LevelChunk reports the live ticket status of its holder. Avoid resolving the
    // same chunk future for every face on large networks spanning many chunks.
    private static boolean resident(WeakReference<LevelChunk> reference, Level level) {
        LevelChunk chunk = reference.get();
        return chunk != null && chunk.getLevel() == level && chunk.getFullStatus() != FullChunkStatus.INACCESSIBLE;
    }

    private static boolean resident(WeakReference<LevelChunk> reference) {
        // The additional chunks are always bound in the target's world. Their
        // ticket status can change independently, their world cannot.
        LevelChunk chunk = reference.get();
        return chunk != null && chunk.getFullStatus() != FullChunkStatus.INACCESSIBLE;
    }

    boolean connectsTo(BlockEntity neighbor, Direction direction) {
        return target == neighbor && this.direction == direction && active(node.getFluidNet());
    }

    boolean isCurrentTarget(Level level, BlockPos pos) {
        return destination.equals(pos) && active(node.getFluidNet())
                && HbmFluidUtil.isLoadedBlock(level, pos) && level.getBlockEntity(pos) == target;
    }

    LazyOptional<IFluidHandler> pipeOutput(Direction side) {
        if (side != direction || !canPush()) return LazyOptional.empty();
        if (pipeOutput == null) {
            PipeInput input = new PipeInput();
            pipeOutput = LazyOptional.of(() -> input);
        }
        return pipeOutput;
    }

    // Export buses may push without exposing a tank on the sending side.
    private boolean canPush() {
        if (!pipeFace || retired || !external(target)) return false;
        if (handler != null) return active(node.getFluidNet());
        HbmFluidNet net = node.getFluidNet();
        return !capability.isPresent() && net != null && net.isValid() && !node.isExpired()
                && net.getFluidType() == type && exportRevision == HbmFluidForgeMappings.exportRevision()
                && host.canConnectFluid(type, direction);
    }

    private final class PipeInput implements IFluidHandler {
        @Override public int getTanks() { return 0; }
        @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public FluidStack drain(FluidStack stack, FluidAction action) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int amount, FluidAction action) { return FluidStack.EMPTY; }

        @Override public int fill(FluidStack stack, FluidAction action) {
            if (pipeOutput == null || pipeOutput.orElse(null) != this || !canPush()
                    || HbmFluidForgeMappings.fromForge(stack) != type
                    || !(target.getLevel() instanceof ServerLevel server) || !server.getServer().isSameThread()
                    || !resident(targetChunk, server) || (crossesChunk && !resident(sourceChunk))
                    || (remote && !resident(originChunk))) return 0;
            return node.getFluidNet().receiveFromPipe(stack.getAmount(), action.simulate());
        }
    }

    private void invalidatePipeOutput() {
        if (pipeOutput != null) {
            var retired = pipeOutput;
            pipeOutput = null;
            retired.invalidate();
        }
    }

    void retire() {
        retired = true;
        handler = null;
        target = null;
        targetChunk = sourceChunk = originChunk = null;
        capability = LazyOptional.empty();
        invalidatePipeOutput();
    }

    private boolean active(HbmFluidNet net) {
        return handler != null && capability.isPresent() && !target.isRemoved()
                && exportRevision == HbmFluidForgeMappings.exportRevision()
                && net != null && node.getNet() == net && net.getFluidType() == type && net.isValid() && !node.isExpired()
                && (hostTile == null || !hostTile.isRemoved())
                && host.canSupplyExternalInput(type, direction);
    }

    @Override
    public boolean isLoaded() {
        return isLoaded(node.getFluidNet());
    }

    boolean isLoaded(HbmFluidNet net) {
        if (!active(net)) {
            // A configuration switch can replace a capability without sending a
            // block update. Rebind on the next conductor tick, not after 20 ticks.
            if (handler != null) {
                node.requestExternalInputCheck();
            }
            return false;
        }
        Level level = target.getLevel();
        return level instanceof ServerLevel server && server.getServer().isSameThread()
                && resident(targetChunk, level)
                && (!crossesChunk || resident(sourceChunk))
                && (!remote || resident(originChunk));
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return List.of();
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return Integer.MAX_VALUE;
    }

    @Override
    public long getDemand(FluidType requested, int pressure) {
        return requested == type && pressure == 0 && handler != null ? simulateDemand() : 0L;
    }

    boolean isPipeFace() {
        return pipeFace;
    }

    int simulateDrain(HbmFluidNet net, int limit) {
        if (!pipeFace || !isLoaded(net)) return 0;
        // Keep the simulation argument private to this face. Never reuse an
        // executed stack or a simulation result owned by a third-party tank.
        FluidStack request = drainProbe;
        if (request == null || request.getAmount() != limit || request.hasTag()) {
            drainProbe = request = template.offer(limit);
        }
        FluidStack sample = handler.drain(request, FluidAction.SIMULATE);
        return matches(sample) && active(net) ? Math.min(limit, sample.getAmount()) : 0;
    }

    private boolean matches(FluidStack stack) {
        return !stack.isEmpty() && !stack.hasTag() && stack.getFluid() == template.getFluid()
                && HbmFluidForgeMappings.fromForge(stack) == type;
    }

    // A Forge extraction is not an MK2 promise. Only the actual response can be
    // delivered. Keep the original handler local in case a callback rebinds the face.
    int drawInto(HbmFluidNet net, HbmFluidReceiver receiver, int limit) {
        if (!isLoaded(net) || !net.isSubscribed(this)) return 0;
        IFluidHandler source = handler;
        FluidStack actual = source.drain(template.offer(limit), FluidAction.EXECUTE);
        if (actual.isEmpty()) return 0;
        int amount = actual.getAmount();
        int accepted = 0;
        if (matches(actual) && net.isValid() && net.isSubscribed(receiver) && net.isValidReceiver(receiver)) {
            int offer = Math.min(amount, limit);
            long remainder = receiver.transferFluid(type, 0, offer);
            accepted = offer - (int) Math.max(0, Math.min(offer, remainder));
        }
        if (accepted < amount) {
            FluidStack refund = actual.copy();
            refund.setAmount(amount - accepted);
            int restored = Math.max(0, source.fill(refund, FluidAction.EXECUTE));
            if (restored < amount - accepted && matches(actual)) {
                net.deferExtractedFluid(amount - accepted - restored);
            } else if (restored < amount - accepted) {
                com.hbm.ntm.HbmNtm.LOGGER.warn("Fluid handler at {} refused to restore {} mB of {} after interrupted extraction",
                        destination, amount - accepted - restored, type.getName());
            }
        }
        return accepted;
    }

    /** Called after the network has verified the type and live input at 0 PU. */
    int simulateDemand() {
        // Multiple receivers need their relative demand. Their eventual shares
        // use separate stacks. Discard the probe if a handler changed it.
        FluidStack probe = demandProbe;
        if (probe == null || probe.getAmount() != Integer.MAX_VALUE || probe.hasTag()) {
            demandProbe = probe = template.offer(Integer.MAX_VALUE);
        }
        return Math.max(0, handler.fill(probe, FluidAction.SIMULATE));
    }

    @Override
    public long transferFluid(FluidType requested, int pressure, long amount) {
        if (requested != type || pressure != 0 || amount <= 0 || !isLoaded()) {
            return amount;
        }
        return amount - acceptShare(node.getFluidNet(), (int) Math.min(Integer.MAX_VALUE, amount));
    }

    // Chunk residency was checked while collecting demand in this server tick.
    // Recheck invalidation and mode changes caused by other receivers' callbacks.
    int acceptShare(HbmFluidNet net, int amount) {
        return amount > 0 && active(net) ? commit(handler, template.offer(amount), amount) : 0;
    }

    int acceptShare(HbmFluidNet net, HbmFluidForgeMappings.ExportTemplate prototype, int share) {
        return active(net) ? commit(handler, prototype.duplicate(), share) : 0;
    }

    /** A handler may call back into the same machine before its pending debit. */
    static int insert(BlockEntity target, LazyOptional<IFluidHandler> capability, FluidType type,
            HbmFluidProvider source, int pressure, int amount, boolean simulate) {
        return insert(target, capability, type, source, pressure, amount, simulate, null);
    }

    static int insert(BlockEntity target, LazyOptional<IFluidHandler> capability, FluidType type,
            HbmFluidProvider source, int pressure, int amount, boolean simulate,
            LoadedTileAccessCache.Entry.FluidFace face) {
        IFluidHandler handler = capability.orElse(null);
        if (handler == null || target == null || target.isRemoved() || amount <= 0 || target == source) {
            return 0;
        }
        var template = HbmFluidForgeMappings.exportTemplate(type);
        if (template == null) {
            return 0;
        }
        var outputs = pendingOutputs();
        if (outputs.contains(source)) return 0;
        int depth = outputs.size();
        outputs.hold(source);
        try {
            int revision = HbmFluidForgeMappings.exportRevision();
            FluidStack probe = face == null ? null : face.takeProbe();
            if (probe == null || probe.getAmount() != amount || probe.hasTag()
                    || probe.getFluid() != template.getFluid()) {
                probe = template.offer(amount);
            }
            FluidStack offer = simulate(handler, probe);
            if (offer.isEmpty() && face != null) {
                face.returnRejectedProbe(probe);
            }
            return simulate || offer.isEmpty() ? offer.getAmount()
                    : deliver(target, capability, handler, type, source, pressure, offer, revision);
        } finally {
            outputs.release(depth);
        }
    }

    private static int deliver(BlockEntity target, LazyOptional<IFluidHandler> capability, IFluidHandler handler,
            FluidType type, HbmFluidProvider source, int pressure, FluidStack offer, int revision) {
        // A callback can close a valve, change the selected fluid or consume
        // some of the offered inventory through a different API.
        if (source instanceof BlockEntity tile && tile.isRemoved()) return 0;
        long remaining = Math.min(source.getFluidAvailable(type, pressure), source.getProviderSpeed(type, pressure));
        if (remaining <= 0 || !capability.isPresent() || target.isRemoved()
                || revision != HbmFluidForgeMappings.exportRevision()) {
            return 0;
        }
        if (remaining < offer.getAmount()) {
            offer.setAmount((int) remaining);
        }
        int accepted = commit(handler, offer, offer.getAmount());
        if (accepted > 0) {
            source.useUpFluid(type, pressure, accepted);
        }
        return accepted;
    }

    private static int commit(IFluidHandler handler, FluidStack stack, int amount) {
        return Math.max(0, Math.min(amount, handler.fill(stack, FluidAction.EXECUTE)));
    }

    private static FluidStack simulate(IFluidHandler handler, FluidStack stack) {
        int amount = stack.getAmount();
        int demand = handler.fill(stack, FluidAction.SIMULATE);
        if (demand <= 0) {
            return FluidStack.EMPTY;
        }
        int accepted = Math.min(demand, amount);
        if (stack.getAmount() != accepted) {
            stack.setAmount(accepted);
        }
        if (stack.hasTag()) {
            stack.setTag(null);
        }
        return stack;
    }

    FluidStack simulate(long available) {
        int amount = (int) Math.min(Integer.MAX_VALUE, available);
        FluidStack probe = demandProbe;
        if (probe == null || probe.getAmount() != amount || probe.hasTag()) {
            probe = template.offer(amount);
        }
        // Reuse the argument of a rejected simulation, never its result.
        // A successful offer may be retained by the destination after commit.
        demandProbe = null;
        FluidStack offer = simulate(handler, probe);
        if (offer.isEmpty()) {
            demandProbe = probe;
        }
        return offer;
    }

    int acceptOffer(HbmFluidNet net, FluidStack offer) {
        return active(net) ? commit(handler, offer, offer.getAmount()) : 0;
    }
}
