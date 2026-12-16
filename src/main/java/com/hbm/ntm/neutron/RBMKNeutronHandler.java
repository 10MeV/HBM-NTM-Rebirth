package com.hbm.ntm.neutron;

import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class RBMKNeutronHandler {
    public static final String DATA_HAS_LID = "hasLid";
    public static final String DATA_TYPE = "type";
    public static final String DATA_MODERATED = "moderated";
    private static RBMKNeutronSettings settings = RBMKNeutronSettings.legacyDefaults();

    private RBMKNeutronHandler() {
    }

    public static RBMKNeutronSettings settings() {
        return settings;
    }

    public static void setSettings(RBMKNeutronSettings settings) {
        RBMKNeutronHandler.settings = settings == null ? RBMKNeutronSettings.legacyDefaults() : settings;
    }

    public static RBMKNeutronNode makeNode(NeutronNodeWorld.StreamWorld streamWorld, BlockEntity blockEntity) {
        if (!(blockEntity instanceof RBMKNeutronColumn column)) {
            throw new IllegalArgumentException("RBMK neutron nodes require an RBMKNeutronColumn block entity");
        }
        BlockPos pos = blockEntity.getBlockPos();
        NeutronNode node = streamWorld.getNode(pos);
        return node instanceof RBMKNeutronNode rbmkNode && node.getBlockEntity() == blockEntity && node.isValid()
                ? rbmkNode : new RBMKNeutronNode(blockEntity, column);
    }

    public static void spreadCardinalFlux(BlockEntity blockEntity, double fluxQuantity, double fluxRatio) {
        RBMKNeutronNode node = prepareSource(blockEntity, fluxQuantity);
        if (node == null) return;

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Vec3 vector = new Vec3(direction.getStepX(), 0.0D, direction.getStepZ());
            new RBMKNeutronStream(node, vector, fluxQuantity, fluxRatio);
        }
    }

    public static void spreadReaSimFlux(BlockEntity blockEntity, double fluxQuantity, double fluxRatio) {
        RBMKNeutronNode node = prepareSource(blockEntity, fluxQuantity);
        if (node == null) return;
        Level level = blockEntity.getLevel();

        Vec3 vector = rotateY(new Vec3(1.0D, 0.0D, 0.0D), level.random.nextInt(4) * 9.0D * Mth.DEG_TO_RAD);
        for (int i = 0; i < 8; i++) {
            new RBMKNeutronStream(node, vector, fluxQuantity * 0.75D, fluxRatio);
            vector = rotateY(vector, 45.0D * Mth.DEG_TO_RAD);
        }
    }

    private static RBMKNeutronNode prepareSource(BlockEntity blockEntity, double fluxQuantity) {
        if (!(blockEntity instanceof RBMKNeutronColumn) || !isLiveSource(blockEntity)) return null;
        Level level = blockEntity.getLevel();
        BlockPos pos = blockEntity.getBlockPos();
        if (fluxQuantity == 0.0D || !isOperationalColumn(level, pos)) {
            NeutronNodeWorld.removeNode(level, pos);
            return null;
        }
        NeutronNodeWorld.StreamWorld streamWorld = NeutronNodeWorld.getOrAddWorld(level);
        RBMKNeutronNode node = makeNode(streamWorld, blockEntity);
        streamWorld.addNode(node);
        return node;
    }

    private static boolean isLiveSource(BlockEntity source) {
        Level level = source.getLevel();
        return level != null && !level.isClientSide && HbmRegistryUtil.isCurrentBlockEntity(source);
    }

    private static boolean canRunQueuedStream(BlockEntity source) {
        // The source may have lost a segment since the previous tile tick.
        // Deferred work must never rebuild a column the player just changed.
        return isLiveSource(source)
                && MultiblockHelper.isOperationalCoreLayoutComplete(source.getLevel(), source.getBlockPos());
    }

    private static Vec3 rotateY(Vec3 vector, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(vector.x * cos + vector.z * sin, vector.y, vector.z * cos - vector.x * sin);
    }

    private static boolean isOperationalColumn(Level level, BlockPos pos) {
        MultiblockHelper.CoreLookup core = MultiblockHelper.findCore(level, pos);
        return core != null
                && core.state().getBlock() instanceof RBMKColumnBlock
                && MultiblockHelper.ensureOperationalCoreLayoutComplete(level, core.pos());
    }

    public enum RBMKType {
        ROD,
        MODERATOR,
        CONTROL_ROD,
        REFLECTOR,
        ABSORBER,
        OUTGASSER,
        OTHER
    }

    public static class RBMKNeutronNode extends NeutronNode {
        public RBMKNeutronNode(BlockEntity blockEntity, RBMKNeutronColumn column) {
            super(blockEntity, NeutronType.RBMK);
            getData().put(DATA_HAS_LID, column.hasRBMKLid());
            getData().put(DATA_TYPE, column.getRBMKType());
            getData().put(DATA_MODERATED, column.isRBMKModerated());
        }

        public void addLid() {
            getData().put(DATA_HAS_LID, true);
        }

        public void removeLid() {
            getData().put(DATA_HAS_LID, false);
        }

        public boolean hasLid() {
            // Legacy metadata was the source of truth. Modern blockstate writes
            // can bypass the item/tool callback while the neutron node is cached.
            boolean covered = ((RBMKNeutronColumn) getBlockEntity()).hasRBMKLid();
            getData().put(DATA_HAS_LID, covered);
            return covered;
        }

        public RBMKType rbmkType() {
            Object type = getData().get(DATA_TYPE);
            return type instanceof RBMKType rbmkType ? rbmkType : RBMKType.OTHER;
        }

        public boolean isModerated() {
            return Boolean.TRUE.equals(getData().get(DATA_MODERATED));
        }

        public Iterable<BlockPos> getReaSimNodes() {
            int range = settings.fluxRange();
            BlockPos origin = getPos();
            // Cleanup usually finds an active rod early. Do not allocate the
            // entire disk before the first lookup (once per cached node).
            return () -> new Iterator<>() {
                private int x = -range;
                private int z = -range;
                private BlockPos next;

                @Override
                public boolean hasNext() {
                    while (next == null && x <= range) {
                        int currentX = x;
                        int currentZ = z++;
                        if (z > range) {
                            z = -range;
                            x++;
                        }
                        if ((long) currentX * currentX + (long) currentZ * currentZ <= (long) range * range) {
                            next = origin.offset(currentX, 0, currentZ);
                        }
                    }
                    return next != null;
                }

                @Override
                public BlockPos next() {
                    if (!hasNext()) {
                        throw new java.util.NoSuchElementException();
                    }
                    BlockPos result = next;
                    next = null;
                    return result;
                }
            };
        }

        @Override
        public List<BlockPos> collectStaleNodePositions(NeutronNodeWorld.StreamWorld streamWorld) {
            if (!canRunQueuedStream(getBlockEntity())) return List.of(getPos());
            List<BlockPos> stale = new ArrayList<>();
            // All modern column kinds share the rod interface. Only actual fuel
            // columns may invalidate the nodes reached by an inactive rod.
            if (rbmkType() == RBMKType.ROD && getBlockEntity() instanceof RBMKRodColumn rod
                    && (!rod.hasFuelRod() || rod.lastFluxQuantity() == 0.0D)) {
                if (rod instanceof RBMKReaSimRodColumn) {
                    for (BlockPos pos : getReaSimNodes()) {
                        stale.add(pos);
                    }
                    return stale;
                }
                for (Direction direction : Direction.Plane.HORIZONTAL) {
                    RBMKNeutronStream stream = new RBMKNeutronStream(this, new Vec3(direction.getStepX(), 0.0D, direction.getStepZ()));
                    for (NeutronNode node : stream.getNodes(streamWorld, false)) {
                        if (node != null) {
                            stale.add(node.getPos());
                        }
                    }
                }
                return stale;
            }

            boolean hasActiveRod = false;
            for (BlockPos pos : getReaSimNodes()) {
                NeutronNode node = streamWorld.getNode(pos);
                if (node instanceof RBMKNeutronNode rbmkNode && rbmkNode.rbmkType() == RBMKType.ROD
                        && node.getBlockEntity() instanceof RBMKRodColumn rod
                        && rod.hasFuelRod()
                        && rod.lastFluxQuantity() > 0.0D) {
                    hasActiveRod = true;
                    break;
                }
            }
            if (!hasActiveRod && rbmkType() != RBMKType.ROD) {
                stale.add(getPos());
            }
            return stale;
        }
    }

    public static class RBMKNeutronStream extends NeutronStream {
        public RBMKNeutronStream(NeutronNode origin, Vec3 vector) {
            super(origin, vector);
        }

        public RBMKNeutronStream(NeutronNode origin, Vec3 vector, double fluxQuantity, double fluxRatio) {
            super(origin, vector, fluxQuantity, fluxRatio, NeutronType.RBMK);
        }

        public NeutronNode[] getNodes(NeutronNodeWorld.StreamWorld streamWorld, boolean addNode) {
            int fluxRange = settings.fluxRange();
            NeutronNode[] nodes = new NeutronNode[fluxRange];
            Level level = getOrigin().getBlockEntity().getLevel();
            if (!canRunQueuedStream(getOrigin().getBlockEntity())) {
                return nodes;
            }

            Iterator<BlockPos> positions = getBlocks(fluxRange);
            for (int i = 0; i < fluxRange && positions.hasNext(); i++) {
                BlockPos pos = positions.next();
                RBMKNeutronNode node = resolveNode(level, streamWorld, pos, addNode);
                if (node != null) {
                    nodes[i] = node;
                }
            }
            return nodes;
        }

        @Override
        public void runStreamInteraction(Level level, NeutronNodeWorld.StreamWorld streamWorld) {
            if (getFluxQuantity() == 0.0D || getOrigin().getBlockEntity().getLevel() != level
                    || !(getOrigin().getBlockEntity() instanceof RBMKNeutronColumn originColumn)) {
                return;
            }

            RBMKNeutronNode originNode = ensureOriginNode(streamWorld);
            if (originNode == null) {
                return;
            }

            int moderatedCount = 0;
            Iterator<BlockPos> iterator = getBlocks(settings.fluxRange());
            while (iterator.hasNext()) {
                BlockPos targetPos = iterator.next();
                if (getFluxQuantity() == 0.0D) {
                    return;
                }

                RBMKNeutronNode targetNode = resolveNode(level, streamWorld, targetPos, true);
                if (targetNode == null) {
                    int hits = getHits(level, targetPos);
                    if (hits == settings.columnHeight()) {
                        return;
                    }
                    leakFromFlux(level, getOrigin().getPos(), hits);
                    if (hits > 0) {
                        setFluxQuantity(getFluxQuantity() * (1.0D - (double) hits / settings.columnHeight()));
                    }
                    continue;
                }

                BlockEntity targetBlockEntity = targetNode.getBlockEntity();
                if (!(targetBlockEntity instanceof RBMKNeutronColumn targetColumn)) {
                    continue;
                }

                RBMKType type = targetNode.rbmkType();
                if (type == RBMKType.OTHER) {
                    continue;
                }

                if (!targetNode.hasLid()) {
                    leak(level, targetNode.getPos(), (float) (getFluxQuantity() * 0.05D));
                }

                if (type == RBMKType.MODERATOR || targetNode.isModerated()) {
                    moderatedCount++;
                    moderateStream();
                }

                // The legacy RBMK columns used separate tile classes, so only
                // fuel rods and outgassers implemented IRBMKFluxReceiver. The
                // modern shared column BE implements every column interface;
                // dispatch by the node's actual legacy type before testing
                // interfaces or control/reflector/absorber columns are hidden
                // behind the shared flux-receiver identity.
                if (type == RBMKType.ROD
                        && targetColumn instanceof RBMKFluxReceiver receiver
                        && targetColumn instanceof RBMKRodColumn rod) {
                    if (rod.hasFuelRod()) {
                        receiver.receiveFlux(this);
                        return;
                    }
                } else if (type == RBMKType.OUTGASSER
                        && targetColumn instanceof RBMKFluxReceiver receiver
                        && targetColumn instanceof RBMKOutgasserColumn outgasser) {
                    if (outgasser.canProcessFlux()) {
                        receiver.receiveFlux(this);
                        return;
                    }
                } else if (type == RBMKType.CONTROL_ROD && targetColumn instanceof RBMKControlColumn control) {
                    if (control.controlLevel() > 0.0D) {
                        setFluxQuantity(getFluxQuantity() * control.controlMultiplier());
                        continue;
                    }
                    return;
                } else if (type == RBMKType.REFLECTOR) {
                    handleReflector(originColumn, moderatedCount);
                    if (settings.reflectorEfficiency() != 1.0D) {
                        setFluxQuantity(getFluxQuantity() * settings.reflectorEfficiency());
                        continue;
                    }
                    if (originColumn instanceof RBMKFluxReceiver receiver) {
                        receiver.receiveFlux(this);
                    }
                    return;
                } else if (type == RBMKType.ABSORBER && targetColumn instanceof RBMKAbsorberColumn absorber) {
                    absorber.addAbsorberHeat(settings.absorberHeatConversion() * getFluxQuantity());
                    if (settings.absorberEfficiency() == 1.0D) {
                        return;
                    }
                    setFluxQuantity(getFluxQuantity() * settings.absorberEfficiency());
                }
            }

            handleEscapedFlux(level, streamWorld);
        }

        public int getHits(Level level, BlockPos pos) {
            int hits = 0;
            for (int h = 0; h < settings.columnHeight(); h++) {
                BlockPos hitPos = pos.above(h);
                if (isFluxBlockingColumnSegment(level, hitPos)) {
                    hits++;
                }
            }
            return hits;
        }

        private boolean isFluxBlockingColumnSegment(Level level, BlockPos pos) {
            if (!HbmRegistryUtil.isBlockLoaded(level, pos)) {
                return false;
            }
            MultiblockHelper.CoreLookup core = MultiblockHelper.findCore(level, pos);
            if (core != null && core.state().getBlock() instanceof RBMKColumnBlock) {
                return true;
            }
            BlockState state = level.getBlockState(pos);
            return state.isSolidRender(level, pos);
        }

        public void moderateStream() {
            setFluxRatio(getFluxRatio() * (1.0D - settings.moderatorEfficiency()));
        }

        private RBMKNeutronNode ensureOriginNode(NeutronNodeWorld.StreamWorld streamWorld) {
            BlockEntity origin = getOrigin().getBlockEntity();
            if (!canRunQueuedStream(origin)) {
                return null;
            }
            NeutronNode node = streamWorld.getNode(getOrigin().getPos());
            if (node instanceof RBMKNeutronNode rbmkNode && node.getBlockEntity() == origin && node.isValid()) {
                return rbmkNode;
            }
            if (getOrigin().getBlockEntity() instanceof RBMKNeutronColumn) {
                RBMKNeutronNode rbmkNode = makeNode(streamWorld, getOrigin().getBlockEntity());
                streamWorld.addNode(rbmkNode);
                return rbmkNode;
            }
            return null;
        }

        private RBMKNeutronNode resolveNode(Level level, NeutronNodeWorld.StreamWorld streamWorld, BlockPos pos, boolean addNode) {
            if (!HbmRegistryUtil.isBlockLoaded(level, pos)) {
                return null;
            }
            BlockPos corePos = pos;
            MultiblockHelper.CoreLookup core = MultiblockHelper.findCore(level, pos);
            if (core != null) {
                corePos = core.pos();
                // cleanNodes iterates the live cache. A read-only scan must
                // neither repair the world nor remove entries mid-iteration.
                if (addNode && !corePos.equals(pos)) {
                    streamWorld.removeNode(pos);
                }
                if (core.state().getBlock() instanceof RBMKColumnBlock) {
                    boolean complete = addNode
                            ? MultiblockHelper.ensureOperationalCoreLayoutComplete(level, corePos)
                            : MultiblockHelper.isOperationalCoreLayoutComplete(level, corePos);
                    if (!complete) {
                        if (addNode) streamWorld.removeNode(corePos);
                        return null;
                    }
                }
            }

            BlockEntity blockEntity = level.getBlockEntity(corePos);
            if (!(blockEntity instanceof RBMKNeutronColumn) || blockEntity.isRemoved()) {
                return null;
            }
            // makeNode reuses an entry only for the live entity at this core.
            RBMKNeutronNode rbmkNode = makeNode(streamWorld, blockEntity);
            if (addNode && streamWorld.getNode(corePos) != rbmkNode) {
                streamWorld.addNode(rbmkNode);
            }
            return rbmkNode;
        }

        private void handleReflector(RBMKNeutronColumn originColumn, int moderatedCount) {
            int count = moderatedCount;
            if (originColumn.isRBMKModerated()) {
                count++;
            }
            if (getFluxRatio() > 0.0D && count > 0) {
                for (int i = 0; i < count; i++) {
                    moderateStream();
                }
            }
        }

        private void handleEscapedFlux(Level level, NeutronNodeWorld.StreamWorld streamWorld) {
            NeutronNode[] nodes = getNodes(streamWorld, true);
            NeutronNode lastNode = nodes.length == 0 ? null : nodes[nodes.length - 1];
            if (!(lastNode instanceof RBMKNeutronNode rbmkNode)) {
                leakFromFlux(level, nextBlockAfter(getOrigin().getPos()), getHits(level, nextBlockAfter(getOrigin().getPos())));
                return;
            }

            if (rbmkNode.rbmkType() == RBMKType.CONTROL_ROD
                    && rbmkNode.getBlockEntity() instanceof RBMKControlColumn control
                    && control.controlMultiplier() > 0.0D) {
                setFluxQuantity(getFluxQuantity() * control.controlMultiplier());
                BlockPos posAfter = nextBlockAfter(rbmkNode.getPos());
                if (resolveNode(level, streamWorld, posAfter, true) == null) {
                    leakFromFlux(level, posAfter, getHits(level, posAfter));
                }
            }
        }

        private BlockPos nextBlockAfter(BlockPos pos) {
            int x = Mth.floor(0.5D + getVector().x);
            int y = Mth.floor(0.5D + getVector().y);
            int z = Mth.floor(0.5D + getVector().z);
            return pos.offset(x, y, z);
        }

        private void leakFromFlux(Level level, BlockPos pos, int hits) {
            leak(level, pos, (float) (getFluxQuantity() * 0.05D * (1.0D - (double) hits / settings.columnHeight())));
        }

        private void leak(Level level, BlockPos pos, float radiation) {
            if (radiation > 0.0F) {
                settings.leakHandler().leak(level, pos, radiation);
            }
        }
    }
}
