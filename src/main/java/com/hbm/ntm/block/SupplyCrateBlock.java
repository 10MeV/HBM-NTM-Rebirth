package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.SupplyCrateBlockEntity;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import java.util.List;

/** Source BlockSupplyCrate: retain its contents when broken, crowbar releases them, never opens a GUI. */
public class SupplyCrateBlock extends Block implements EntityBlock {
    public SupplyCrateBlock(Properties properties) { super(properties); }
    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SupplyCrateBlockEntity(pos, state); }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).is(ModItems.CROWBAR.get())) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity crate) {
                crate.items().forEach(stack -> Block.popResource(level, pos, stack));
            }
            level.destroyBlock(pos, false);
            LegacySoundPlayer.playSoundEffect(level, pos.getX(), pos.getY(), pos.getZ(),
                    "hbm:block.crateBreak", 0.5F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        SupplyCrateBlockEntity crate = (SupplyCrateBlockEntity) level.getBlockEntity(pos);
        if (crate != null) crate.loadFromPlacedStack(stack);
        super.setPlacedBy(level, pos, state, placer, stack);
    }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            boolean willHarvest, FluidState fluidState) {
        if (!level.isClientSide() && !player.getAbilities().instabuild && willHarvest) {
            SupplyCrateBlockEntity crate = (SupplyCrateBlockEntity) level.getBlockEntity(pos);
            ItemStack drop = crate == null ? new ItemStack(this) : crate.createDroppedStack();
            HbmItemStackUtil.dropStack(level, pos, drop);
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluidState);
    }
    @Override public List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder builder) { return List.of(); }
}
