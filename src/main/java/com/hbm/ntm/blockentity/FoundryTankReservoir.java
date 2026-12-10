package com.hbm.ntm.blockentity;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Topology cache and atomic inventory operations; no ticking tank-to-tank transfer or global owner. */
public final class FoundryTankReservoir {
    private final List<FoundryTankBlockEntity> members;
    private final HashSet<BlockPos> memberPositions = new HashSet<>();
    private final Map<Integer, Layer> layers = new HashMap<>();
    private final List<FlowFace> flowFaces = new ArrayList<>();
    private final TreeMap<Integer, Integer> totals = new TreeMap<>();
    private int totalAmount;
    private int firstSpace;
    private long revision;
    private ListTag materialTag;
    private boolean valid = true;
    private long lastTick = Long.MIN_VALUE;
    private boolean syncNeeded = true;

    private record Layer(long below, int cells) { }
    private record FlowFace(BlockPos pos, Direction side) { }

    private FoundryTankReservoir(List<FoundryTankBlockEntity> members) {
        this.members = List.copyOf(members);
        var heights = new TreeMap<Integer, Integer>();
        for (var member : members) {
            member.reservoir = this;
            memberPositions.add(member.getBlockPos());
            heights.merge(member.getBlockPos().getY(), 1, Integer::sum);
            totalAmount += member.localAmount();
            member.stored.forEach((id, amount) -> totals.merge(id, amount, Integer::sum));
        }
        long below = 0;
        for (var entry : heights.entrySet()) {
            layers.put(entry.getKey(), new Layer(below, entry.getValue()));
            below += entry.getValue();
        }
        while (firstSpace < members.size() && members.get(firstSpace).localAmount() == FoundryTankBlockEntity.CELL_CAPACITY) firstSpace++;
        // Only exterior faces can ever lead to an outlet while this topology is valid.
        // Keep the original member/direction order; query actual blocks on every flow tick.
        for (var member : members) for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos target = member.getBlockPos().relative(side);
            if (!memberPositions.contains(target)) flowFaces.add(new FlowFace(target, side));
        }
    }
    public static FoundryTankReservoir of(FoundryTankBlockEntity start) {
        if (start.reservoir != null) return start.reservoir;
        Level level = start.getLevel();
        if (level == null || level.isClientSide || start.isRemoved()) return new FoundryTankReservoir(List.of(start));
        var queue = new ArrayDeque<FoundryTankBlockEntity>(); var seen = new HashSet<BlockPos>();
        var members = new ArrayList<FoundryTankBlockEntity>(); queue.add(start); seen.add(start.getBlockPos());
        while (!queue.isEmpty()) {
            var member = queue.removeFirst(); members.add(member);
            for (Direction direction : Direction.values()) {
                BlockPos pos = member.getBlockPos().relative(direction);
                if (seen.add(pos) && level.hasChunkAt(pos)
                        && level.getBlockEntity(pos) instanceof FoundryTankBlockEntity neighbor && !neighbor.isRemoved()) queue.add(neighbor);
            }
        }
        members.sort(Comparator.comparing(FoundryTankBlockEntity::getBlockPos));
        return new FoundryTankReservoir(members);
    }
    public int size() { return members.size(); }
    public int amount() { return totalAmount; }
    public long revision() { return revision; }
    public boolean contains(BlockPos pos) { return memberPositions.contains(pos); }
    public NTMMaterial firstMaterial() { return totals.isEmpty() ? null : Mats.matById.get(totals.firstKey()); }
    public List<MaterialStack> materials() {
        return totals.entrySet().stream().map(entry -> new MaterialStack(Mats.matById.get(entry.getKey()), entry.getValue()))
                .filter(stack -> !stack.isEmpty()).toList();
    }
    public ListTag materialTag() {
        if (materialTag == null) materialTag = Mats.writeList(materials());
        return materialTag.copy();
    }
    public void invalidate() {
        if (!valid) return;
        valid = false;
        for (var member : members) if (member.reservoir == this) member.reservoir = null;
    }
    public MaterialStack insert(MaterialStack stack) {
        int remaining = stack.amount;
        for (int index = firstSpace; index < members.size() && remaining > 0; index++) {
            var member = members.get(index);
            remaining -= member.insertLocal(stack.material, remaining);
            if (member.localAmount() == FoundryTankBlockEntity.CELL_CAPACITY) firstSpace = index + 1;
        }
        int inserted = stack.amount - remaining;
        if (inserted > 0) {
            totals.merge(stack.material.id, inserted, Integer::sum);
            totalAmount += inserted; changed();
        }
        return remaining == 0 ? null : new MaterialStack(stack.material, remaining);
    }
    private void remove(NTMMaterial material, int amount) {
        int remaining = amount;
        for (int index = 0; index < members.size() && remaining > 0; index++) {
            int transfer = members.get(index).removeLocal(material, remaining);
            if (transfer > 0) {
                firstSpace = Math.min(firstSpace, index);
                remaining -= transfer;
            }
        }
        subtract(material.id, amount - remaining);
        changed();
    }
    void clearLocal(FoundryTankBlockEntity member) {
        if (member.localAmount() == 0) return;
        member.stored.forEach(this::subtract);
        member.clearLocal(); firstSpace = Math.min(firstSpace, members.indexOf(member)); changed();
    }
    private void subtract(int id, int amount) {
        if (amount == 0) return;
        int remaining = totals.getOrDefault(id, 0) - amount;
        if (remaining > 0) totals.put(id, remaining); else totals.remove(id);
        totalAmount -= amount;
    }
    public void clear() {
        if (totalAmount == 0) return;
        for (var member : members) member.clearLocal();
        totals.clear(); totalAmount = 0; firstSpace = 0; changed();
    }
    public int renderAmount(int y) {
        Layer layer = layers.get(y);
        // All callers are members; retain the public query's result for an absent height, too.
        long below = layer == null ? members.stream().filter(member -> member.getBlockPos().getY() < y).count() : layer.below();
        int cells = layer == null ? 1 : layer.cells();
        return (int) Math.min(FoundryTankBlockEntity.CELL_CAPACITY,
                Math.max(0L, totalAmount - below * FoundryTankBlockEntity.CELL_CAPACITY) / cells);
    }
    private void changed() { syncNeeded = true; revision++; materialTag = null; }
    public void tick(Level level) {
        if (lastTick == level.getGameTime()) return;
        lastTick = level.getGameTime();
        if (lastTick % 5 == 0 && amount() > 0) {
            for (var face : flowFaces) {
                BlockPos target = face.pos(); Direction side = face.side();
                if (!level.hasChunkAt(target)
                        || !(level.getBlockEntity(target) instanceof FoundryOutletBlockEntity outlet)
                        || outlet.getBlockState().getValue(com.hbm.ntm.block.FoundryOutletBlock.FACING) != side) continue;
                for (MaterialStack stack : materials()) {
                    Direction inputSide = side.getOpposite();
                    if (!outlet.canAcceptPartialFlow(level, target, inputSide, stack)) continue;
                    int offered = stack.amount;
                    MaterialStack leftover = outlet.flow(level, target, inputSide, stack.copy());
                    int transferred = offered - (leftover == null ? 0 : leftover.amount);
                    if (transferred > 0) remove(stack.material, Math.min(offered, transferred));
                }
            }
        }
        if (syncNeeded) {
            syncNeeded = false;
            for (var member : members) level.sendBlockUpdated(member.getBlockPos(), member.getBlockState(),
                    member.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
