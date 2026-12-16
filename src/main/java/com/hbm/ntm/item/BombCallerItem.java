package com.hbm.ntm.item;

import com.hbm.ntm.entity.logic.AirstrikeBomberEntity;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.RayTraceUtil;
import com.hbm.ntm.world.WorldUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Modern metadata split of the 1.7.10 Airstrike Designator (damage values 0 through 4). */
public class BombCallerItem extends Item {
    private final int type;

    public BombCallerItem(Properties properties, int type) {
        super(properties.stacksTo(1));
        this.type = type;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            BlockHitResult hit = RayTraceUtil.rayTrace(player, 500.0D, 1.0F);
            if (hit.getType() != HitResult.Type.BLOCK) {
                return InteractionResultHolder.fail(stack);
            }
            BlockPos pos = hit.getBlockPos();
            AirstrikeBomberEntity bomber = AirstrikeBomberEntity.create(level, pos.getX(), pos.getY(), pos.getZ(), type);
            if (!WorldUtil.loadAndSpawnEntityInWorld(bomber)) {
                bomber.discard();
                return InteractionResultHolder.fail(stack);
            }
            player.displayClientMessage(Component.translatable("text.hbm_ntm_rebirth.0730c3c3acfd"), false);
            LegacySoundPlayer.playLegacyTechBleep(player, 1.0F, 1.0F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.7223104decb5"));
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.da985348c548", typeName()));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return type >= AirstrikeBomberEntity.TYPE_ATOMIC;
    }

    private String typeName() {
        return switch (type) {
            case AirstrikeBomberEntity.TYPE_CARPET -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.bae4dfd43e3f").getString();
            case AirstrikeBomberEntity.TYPE_NAPALM -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.70ca827399e7").getString();
            case AirstrikeBomberEntity.TYPE_CHLORINE -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.18d78ed99638").getString();
            case AirstrikeBomberEntity.TYPE_ORANGE -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.419c68e27663").getString();
            case AirstrikeBomberEntity.TYPE_ATOMIC -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.f73638102f88").getString();
            default -> throw new IllegalStateException("Unexpected airstrike type " + type);
        };
    }
}
