package com.hbm.ntm.blockentity;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Topology cache and atomic inventory operations; no ticking tank-to-tank transfer or global owner. */
public final class FoundryTankReservoir {
    private final List<FoundryTankBlockEntity> members;
    private long lastTick = Long.MIN_VALUE;
    private boolean syncNeeded = true;
    private FoundryTankReservoir(List<FoundryTankBlockEntity> members) {
        this.members = List.copyOf(members);
        for (var member : members) member.reservoir = this;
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
    public int amount() { return members.stream().mapToInt(FoundryTankBlockEntity::localAmount).sum(); }
    public List<MaterialStack> materials() {
        Map<Integer, Integer> total = new TreeMap<>();
        for (var member : members) member.stored.forEach((id, amount) -> total.merge(id, amount, Integer::sum));
        return total.entrySet().stream().map(entry -> new MaterialStack(Mats.matById.get(entry.getKey()), entry.getValue()))
                .filter(stack -> !stack.isEmpty()).toList();
    }
    public void invalidate() { for (var member : members) if (member.reservoir == this) member.reservoir = null; }
    public MaterialStack insert(MaterialStack stack) {
        int remaining = stack.amount;
        for (var member : members) {
            int transfer = Math.min(remaining, FoundryTankBlockEntity.CELL_CAPACITY - member.localAmount());
            if (transfer > 0) { member.stored.merge(stack.material.id, transfer, Integer::sum); remaining -= transfer; }
            if (remaining == 0) break;
        }
        if (remaining != stack.amount) changed();
        return remaining == 0 ? null : new MaterialStack(stack.material, remaining);
    }
    private void remove(NTMMaterial material, int amount) {
        for (var member : members) {
            int stored = member.stored.getOrDefault(material.id, 0); int transfer = Math.min(stored, amount);
            if (transfer > 0) {
                if (transfer == stored) member.stored.remove(material.id); else member.stored.put(material.id, stored - transfer);
                amount -= transfer;
            }
            if (amount == 0) break;
        }
        changed();
    }
    public void clear() { for (var member : members) member.stored.clear(); changed(); }
    public int renderAmount(int y) {
        long below = members.stream().filter(member -> member.getBlockPos().getY() < y).count();
        long layer = members.stream().filter(member -> member.getBlockPos().getY() == y).count();
        return (int) Math.min(FoundryTankBlockEntity.CELL_CAPACITY,
                Math.max(0L, amount() - below * FoundryTankBlockEntity.CELL_CAPACITY) / Math.max(1L, layer));
    }
    public void changed() { syncNeeded = true; for (var member : members) member.setChanged(); }
    public void tick(Level level) {
        if (lastTick == level.getGameTime()) return;
        lastTick = level.getGameTime();
        if (lastTick % 5 == 0 && amount() > 0) {
            var visited = new HashSet<BlockPos>();
            for (var member : members) for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos target = member.getBlockPos().relative(side);
                if (!level.hasChunkAt(target)
                        || !(level.getBlockEntity(target) instanceof FoundryOutletBlockEntity outlet)
                        || outlet.getBlockState().getValue(com.hbm.ntm.block.FoundryOutletBlock.FACING) != side
                        || !visited.add(target)) continue;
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
