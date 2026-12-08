package com.hbm.ntm.blockentity;

import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.block.FoundryTankBlock;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.menu.FoundryTankMenu;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** One physical, persistently owned share of a connected multi-material reservoir. */
public class FoundryTankBlockEntity extends FoundryBaseBlockEntity implements MenuProvider {
    public static final int CELL_CAPACITY = MaterialShapes.BLOCK.q(4);
    final Map<Integer, Integer> stored = new TreeMap<>();
    FoundryTankReservoir reservoir;
    private List<MaterialStack> clientMaterials = List.of();
    private int clientSize = 1;
    private int clientRenderAmount;

    public FoundryTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FOUNDRY_TANK.get(), pos, state);
    }
    public FoundryTankReservoir reservoir() { return FoundryTankReservoir.of(this); }
    public void invalidateReservoir() {
        if (reservoir != null) reservoir.invalidate();
        if (level != null && !level.isClientSide) for (Direction side : Direction.values()) {
            BlockPos neighbor = worldPosition.relative(side);
            if (level.hasChunkAt(neighbor) && level.getBlockEntity(neighbor) instanceof FoundryTankBlockEntity tank
                    && tank.reservoir != null) tank.reservoir.invalidate();
        }
    }
    @Override public void onLoad() {
        super.onLoad(); invalidateReservoir();
        if (level != null && !level.isClientSide && getBlockState().getBlock() instanceof FoundryTankBlock block)
            block.refreshConnectionState(level, worldPosition, getBlockState());
    }
    @Override public void setRemoved() { invalidateReservoir(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { invalidateReservoir(); super.onChunkUnloaded(); }
    public static void serverTick(Level level, BlockPos pos, BlockState state, FoundryTankBlockEntity tank) {
        if (!level.isClientSide && !tank.isRemoved()) tank.reservoir().tick(level);
    }
    public List<MaterialStack> getMaterials() {
        return level != null && level.isClientSide ? clientMaterials.stream().map(MaterialStack::copy).toList()
                : reservoir().materials();
    }
    public int getPoolSize() { return level != null && level.isClientSide ? clientSize : reservoir().size(); }
    @Override public int getCapacity() { return Math.multiplyExact(getPoolSize(), CELL_CAPACITY); }
    @Override public int getAmount() {
        return level != null && level.isClientSide ? clientMaterials.stream().mapToInt(stack -> stack.amount).sum() : reservoir().amount();
    }
    @Override public NTMMaterial getMaterialType() {
        List<MaterialStack> materials = getMaterials();
        return materials.isEmpty() ? null : materials.get(0).material;
    }
    @Override public int getMoltenColor() {
        NTMMaterial material = getMaterialType();
        return material == null ? 0xFFFFFF : material.moltenColor;
    }
    @Override public boolean isEmpty() { return getAmount() == 0; }
    public int getRenderAmount() {
        return level != null && level.isClientSide ? clientRenderAmount : reservoir().renderAmount(worldPosition.getY());
    }
    @Override public boolean canAcceptPartialPour(Level level, BlockPos pos, Vec3 hit, Direction side, MaterialStack stack) {
        return side == Direction.UP && canStore(stack);
    }
    @Override public MaterialStack pour(Level level, BlockPos pos, Vec3 hit, Direction side, MaterialStack stack) {
        return canAcceptPartialPour(level, pos, hit, side, stack) ? reservoir().insert(stack) : stack;
    }
    @Override public boolean canAcceptPartialFlow(Level level, BlockPos pos, Direction side, MaterialStack stack) { return canStore(stack); }
    @Override public MaterialStack flow(Level level, BlockPos pos, Direction side, MaterialStack stack) {
        return canStore(stack) ? reservoir().insert(stack) : stack;
    }
    private boolean canStore(MaterialStack stack) {
        return !isRemoved() && stack != null && !stack.isEmpty()
                && (stack.material.smeltable == NTMMaterial.SmeltingBehavior.SMELTABLE
                    || stack.material.smeltable == NTMMaterial.SmeltingBehavior.ADDITIVE)
                && getAmount() < getCapacity();
    }
    @Override public List<ItemStack> getScrapDrops() { return scraps(getMaterials()); }
    @Override public List<ItemStack> drainScrapDrops() {
        List<ItemStack> drops = getScrapDrops(); clearMaterial(); return drops;
    }
    public List<ItemStack> drainLocalScrapDrops() {
        List<ItemStack> drops = scraps(localMaterials()); stored.clear();
        if (reservoir != null) reservoir.changed();
        setChanged(); return drops;
    }
    private List<ItemStack> scraps(List<MaterialStack> materials) {
        List<ItemStack> drops = new ArrayList<>();
        if (level instanceof ServerLevel server) for (MaterialStack material : materials)
            drops.addAll(HbmItemPoolRegistry.rollFoundryScrapTable(server, this, material));
        return drops;
    }
    @Override public void clearMaterial() { reservoir().clear(); }
    List<MaterialStack> localMaterials() {
        return stored.entrySet().stream().map(entry -> new MaterialStack(Mats.matById.get(entry.getKey()), entry.getValue()))
                .filter(stack -> !stack.isEmpty()).toList();
    }
    int localAmount() { return stored.values().stream().mapToInt(Integer::intValue).sum(); }
    @Override protected void cleanupMaterial() { /* Per-cell list is validated by load, not the old single type. */ }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag); tag.put("reservoirMaterials", Mats.writeList(localMaterials()));
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag); invalidateReservoir(); stored.clear();
        List<MaterialStack> materials = tag.contains("reservoirMaterials", Tag.TAG_LIST)
                ? Mats.readList(tag.getList("reservoirMaterials", Tag.TAG_COMPOUND))
                : type != null && amount > 0 ? List.of(new MaterialStack(type, amount)) : List.of();
        for (MaterialStack stack : materials) {
            if (stack == null || stack.isEmpty()) continue;
            int accepted = Math.min(stack.amount, CELL_CAPACITY - localAmount());
            if (accepted > 0) stored.merge(stack.material.id, accepted, Integer::sum);
        }
        type = null; amount = 0;
        if (tag.contains("poolView", Tag.TAG_LIST)) {
            clientMaterials = Mats.readList(tag.getList("poolView", Tag.TAG_COMPOUND));
            clientSize = Math.max(1, tag.getInt("poolSize"));
            clientRenderAmount = Math.max(0, Math.min(CELL_CAPACITY, tag.getInt("poolRenderAmount")));
        }
    }
    @Override public CompoundTag getUpdateTag() {
        CompoundTag tag = saveWithoutMetadata(); tag.put("poolView", Mats.writeList(getMaterials()));
        tag.putInt("poolSize", getPoolSize()); tag.putInt("poolRenderAmount", getRenderAmount()); return tag;
    }
    @Override public Component getDisplayName() { return Component.translatable(getBlockState().getBlock().getDescriptionId()); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new FoundryTankMenu(id, inventory, this);
    }
}
