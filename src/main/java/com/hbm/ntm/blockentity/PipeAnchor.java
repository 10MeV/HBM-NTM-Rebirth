package com.hbm.ntm.blockentity;

import com.hbm.ntm.uninos.HbmNetworkNode.NodeConnection;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/** Shared TileEntityPipelineBase contract. Physical and remote links use the owner's own nodespace. */
public interface PipeAnchor {
    int MAX_LENGTH = 10;

    BlockPos getBlockPos();

    Level getLevel();

    Links links();

    default Set<BlockPos> getRemoteConnections() {
        return Set.copyOf(getRemoteConnectionsView());
    }

    default Set<BlockPos> getRemoteConnectionsView() {
        return links().view;
    }

    default boolean hasRemoteConnections() {
        return !getRemoteConnectionsView().isEmpty();
    }

    default boolean hasRemoteConnection(BlockPos pos) {
        return getRemoteConnectionsView().contains(pos);
    }

    static LinkResult link(PipeAnchor first, PipeAnchor second) {
        if (!(first instanceof BlockEntity a) || !(second instanceof BlockEntity b)
                || a.getLevel() != b.getLevel() || a.getLevel() == null || a.getLevel().isClientSide
                || !HbmRegistryUtil.isCurrentBlockEntity(a) || !HbmRegistryUtil.isCurrentBlockEntity(b)) {
            return LinkResult.INCOMPATIBLE;
        }
        LinkResult result = canLink(first, second);
        if (result == LinkResult.CONNECTED) {
            first.links().add(second.getBlockPos());
            second.links().add(first.getBlockPos());
        }
        return result;
    }

    static LinkResult canLink(PipeAnchor first, PipeAnchor second) {
        if (first == null || second == null || first.getClass() != second.getClass()) {
            return LinkResult.INCOMPATIBLE;
        }
        if (first.getBlockPos().equals(second.getBlockPos())) {
            return LinkResult.SAME_BLOCK;
        }
        // Only the fluid network has a type to inherit, and the source checks it before distance.
        if (first instanceof FluidPipeAnchorBlockEntity a && second instanceof FluidPipeAnchorBlockEntity b
                && !a.matchFluidType(b)) {
            return LinkResult.FLUID_MISMATCH;
        }
        return first.getBlockPos().distSqr(second.getBlockPos()) <= MAX_LENGTH * MAX_LENGTH
                ? LinkResult.CONNECTED : LinkResult.TOO_FAR;
    }

    enum LinkResult {
        CONNECTED, INCOMPATIBLE, SAME_BLOCK, TOO_FAR, FLUID_MISMATCH
    }

    /** The fluid pipe already has a base class, so both kinds own the same connection state by composition. */
    final class Links {
        private final Set<BlockPos> positions = new LinkedHashSet<>();
        private final Set<BlockPos> view = Collections.unmodifiableSet(positions);
        private final Runnable changed;

        Links(Runnable changed) {
            this.changed = changed;
        }

        private void add(BlockPos pos) {
            if (positions.add(pos.immutable())) {
                changed.run();
            }
        }

        boolean remove(BlockPos pos) {
            if (!positions.remove(pos)) {
                return false;
            }
            changed.run();
            return true;
        }

        void disconnect(PipeAnchor owner) {
            Level level = owner.getLevel();
            if (level == null || level.isClientSide) {
                return;
            }
            for (BlockPos remote : positions) {
                if (HbmRegistryUtil.isBlockLoaded(level, remote)
                        && level.getBlockEntity(remote) instanceof PipeAnchor other
                        && owner.getClass() == other.getClass()) {
                    other.links().remove(owner.getBlockPos());
                }
            }
            positions.clear();
        }

        Set<NodeConnection> points(BlockPos origin, Direction side) {
            Set<NodeConnection> points = new LinkedHashSet<>();
            points.add(NodeConnection.point(origin));
            points.add(new NodeConnection(origin.relative(side), side));
            for (BlockPos remote : positions) {
                points.add(NodeConnection.direct(remote, origin));
            }
            return points;
        }

        AABB bounds(BlockPos origin) {
            int minX = origin.getX(), minY = origin.getY(), minZ = origin.getZ();
            int maxX = minX, maxY = minY, maxZ = minZ;
            for (BlockPos pos : positions) {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }
            return new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
        }

        void read(CompoundTag tag, BlockPos origin) {
            positions.clear();
            int count = Math.min(tag.getInt("conCount"), tag.size());
            for (int i = 0; i < count; i++) {
                int[] coords = tag.getIntArray("con" + i);
                if (coords.length >= 3) {
                    positions.add(new BlockPos(coords[0], coords[1], coords[2]));
                }
            }
            ListTag connections = tag.getList("remoteConnections", Tag.TAG_COMPOUND);
            for (int i = 0; i < connections.size(); i++) {
                CompoundTag entry = connections.getCompound(i);
                if (entry.contains("pos", Tag.TAG_LONG)) {
                    positions.add(BlockPos.of(entry.getLong("pos")));
                }
            }
            positions.remove(origin);
        }

        void write(CompoundTag tag, boolean persistent) {
            if (persistent) {
                tag.putInt("conCount", positions.size());
            }
            ListTag connections = new ListTag();
            int index = 0;
            for (BlockPos pos : positions) {
                if (persistent) {
                    tag.putIntArray("con" + index++, new int[] {pos.getX(), pos.getY(), pos.getZ()});
                }
                CompoundTag entry = new CompoundTag();
                entry.putLong("pos", pos.asLong());
                connections.add(entry);
            }
            tag.put("remoteConnections", connections);
        }
    }
}
