package com.hbm.ntm.item;

import com.hbm.ntm.util.HbmTextUtil;
import com.hbm.ntm.util.BobMathUtil;
import com.hbm.ntm.util.RtgPelletRuntime;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class RtgPelletItem extends Item {
    private static final String[] FACTS = {
            "text.hbm_ntm_rebirth.51768fbc1cbd",
            "text.hbm_ntm_rebirth.fe7c01b9be2c",
            "text.hbm_ntm_rebirth.74f91a4861ed",
            "text.hbm_ntm_rebirth.3b307f51b528",
            "text.hbm_ntm_rebirth.063f2f4abbc7",
            "text.hbm_ntm_rebirth.abb42eb2811b",
            "text.hbm_ntm_rebirth.8fad38861e35",
            "text.hbm_ntm_rebirth.eed55fceb630",
            "text.hbm_ntm_rebirth.2504aa70af41",
            "text.hbm_ntm_rebirth.c890fbdac93f",
            "text.hbm_ntm_rebirth.6a1ac3e85f03",
            "text.hbm_ntm_rebirth.e5153fe9bfe9",
            "text.hbm_ntm_rebirth.4e4b2161941c",
            "text.hbm_ntm_rebirth.23ea54c260cd",
            "text.hbm_ntm_rebirth.fc19a389cb11",
            "text.hbm_ntm_rebirth.dbea8aa6c5dd"
    };

    public RtgPelletItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!RtgPelletRuntime.isRegularPellet(stack)) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            player.sendSystemMessage(Component.translatable(FACTS[level.random.nextInt(FACTS.length)])
                    .withStyle(ChatFormatting.YELLOW));
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return RtgPelletRuntime.doesDecay(stack)
                && RtgPelletRuntime.lifespan(stack) != RtgPelletRuntime.maxLifespan(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * (float) (1.0D - RtgPelletRuntime.durabilityForDisplay(stack)));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        // Vanilla recipe-book search also supplies the shared recipe result to tooltips.
        stack = stack.copy();
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable(getDescriptionId(stack) + ".desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("desc.item.rtgHeat", tooltipHeat(stack)).withStyle(ChatFormatting.GRAY));
        if (RtgPelletRuntime.doesDecay(stack)) {
            ItemStack decayItem = RtgPelletRuntime.decayItem(stack);
            tooltip.add(Component.translatable("desc.item.rtgDecay", decayItem.getHoverName(), decayItem.getCount())
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal(BobMathUtil.toPercentage(
                    RtgPelletRuntime.lifespan(stack), RtgPelletRuntime.maxLifespan(stack)))
                    .withStyle(ChatFormatting.GRAY));
            if (flag.isAdvanced()) {
                long lifespan = RtgPelletRuntime.lifespan(stack);
                long maxLifespan = RtgPelletRuntime.maxLifespan(stack);
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.bbd75a57f929").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.0f02736037c1", lifespan, maxLifespan)
                        .withStyle(ChatFormatting.GRAY));
                String[] timeLeft = BobMathUtil.ticksToDate(lifespan);
                String[] maxLife = BobMathUtil.ticksToDate(maxLifespan);
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.c79814444741", timeLeft[0], timeLeft[1], timeLeft[2]).withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.b2bd876aeffb", maxLife[0], maxLife[1], maxLife[2]).withStyle(ChatFormatting.GRAY));
            }
        }
    }

    public short getHeat(ItemStack stack) {
        return (short) RtgPelletRuntime.baseHeat(stack);
    }

    public boolean getDoesDecay(ItemStack stack) {
        return RtgPelletRuntime.doesDecay(stack);
    }

    public long getMaxLifespan(ItemStack stack) {
        return RtgPelletRuntime.maxLifespan(stack);
    }

    public long getLifespan(ItemStack stack) {
        return RtgPelletRuntime.lifespan(stack);
    }

    public ItemStack getDecayItem(ItemStack stack) {
        return RtgPelletRuntime.decayItem(stack);
    }

    public void decay(ItemStack stack) {
        RtgPelletRuntime.decay(stack);
    }

    public double getDurabilityForDisplay(ItemStack stack) {
        return RtgPelletRuntime.durabilityForDisplay(stack);
    }

    public String getData(ItemStack stack) {
        return String.format(Locale.US, "%s (%s) %s",
                stack.getHoverName().getString(),
                HbmTextUtil.formatEnergyPerSecond(RtgPelletRuntime.baseHeat(stack)),
                RtgPelletRuntime.doesDecay(stack) ? " (decays)" : "");
    }

    public static ItemStack handleDecay(ItemStack stack, RtgPelletItem instance) {
        return RtgPelletRuntime.handleDecay(stack);
    }

    public static short getScaledPower(RtgPelletItem fuel, ItemStack stack) {
        return (short) RtgPelletRuntime.scaledHeat(stack);
    }

    private static int tooltipHeat(ItemStack stack) {
        return RtgPelletRuntime.doesDecay(stack)
                && com.hbm.ntm.config.RtgConfig.scaleRtgPower()
                ? RtgPelletRuntime.scaledHeat(stack)
                : RtgPelletRuntime.baseHeat(stack);
    }
}
