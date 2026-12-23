package com.hbm.ntm.item;

import com.hbm.ntm.energy.HbmBatteryItem;
import com.hbm.ntm.energy.HbmBatteryItemCapabilityProvider;
import com.hbm.ntm.energy.IBatteryItem;
import com.hbm.ntm.util.HbmTextUtil;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.DigDurabilityEnchantment;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

public class HbmPoweredAbilitySwordItem extends HbmAbilitySwordItem implements IBatteryItem {
    private final long maxCharge;
    private final long chargeRate;
    private final long consumption;

    public HbmPoweredAbilitySwordItem(Tier tier, float attackDamageModifier, double movementModifier,
                                      Properties properties, long maxCharge, long chargeRate, long consumption) {
        super(tier, attackDamageModifier, movementModifier, properties);
        this.maxCharge = Math.max(0L, maxCharge);
        this.chargeRate = Math.max(0L, chargeRate);
        this.consumption = Math.max(0L, consumption);
    }

    @Override
    public boolean canOperate(ItemStack stack) {
        return getCharge(stack) >= consumption;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, level, pos) != 0.0F) {
            consumeDurability(stack, 2, entity);
        }
        return true;
    }

    @Override
    protected void consumeDurability(ItemStack stack, int amount, LivingEntity entity) {
        if (entity.level().isClientSide || entity instanceof Player player && player.getAbilities().instabuild
                || stack.hasTag() && stack.getTag().getBoolean("Unbreakable")) {
            return;
        }
        int unbreaking = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, stack);
        for (int point = 0; point < amount; point++) {
            if (unbreaking <= 0 || !DigDurabilityEnchantment.shouldIgnoreDurabilityDrop(stack, unbreaking, entity.getRandom())) {
                dischargeBattery(stack, consumption);
            }
        }
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getMaxStackSize() == 1;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return enchantment == Enchantments.UNBREAKING || super.canApplyAtEnchantingTable(stack, enchantment);
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getCharge(stack) < getMaxCharge(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        if (getMaxCharge(stack) <= 0L) {
            return 0;
        }
        double fraction = Math.max(0.0D, Math.min(1.0D, (double) getCharge(stack) / (double) getMaxCharge(stack)));
        return Math.round(13.0F * (float) fraction);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        double fraction = getMaxCharge(stack) <= 0L ? 0.0D
                : Math.max(0.0D, Math.min(1.0D, (double) getCharge(stack) / (double) getMaxCharge(stack)));
        return Mth.hsvToRgb((float) fraction / 3.0F, 1.0F, 1.0F);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new HbmBatteryItemCapabilityProvider(stack, this);
    }

    @Override
    public long getMaxCharge(ItemStack stack) {
        return maxCharge;
    }

    @Override
    public long getChargeRate(ItemStack stack) {
        return chargeRate;
    }

    @Override
    public long getDischargeRate(ItemStack stack) {
        return 0L;
    }

    @Override
    public long getCharge(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0L;
        }
        if (stack.hasTag()) {
            return stack.getTag().getLong(HbmBatteryItem.DEFAULT_CHARGE_TAG);
        }
        stack.getOrCreateTag().putLong(HbmBatteryItem.DEFAULT_CHARGE_TAG, maxCharge);
        return maxCharge;
    }

    @Override
    public long peekCharge(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0L;
        }
        return stack.hasTag() ? stack.getTag().getLong(HbmBatteryItem.DEFAULT_CHARGE_TAG) : maxCharge;
    }

    @Override
    public void setCharge(ItemStack stack, long charge) {
        if (!stack.isEmpty()) {
            stack.getOrCreateTag().putLong(HbmBatteryItem.DEFAULT_CHARGE_TAG, charge);
        }
    }

    @Override
    public long chargeBattery(ItemStack stack, long amount) {
        long before = stack.hasTag() ? stack.getTag().getLong(HbmBatteryItem.DEFAULT_CHARGE_TAG) : 0L;
        setCharge(stack, before + amount);
        return getCharge(stack) - before;
    }

    @Override
    public long dischargeBattery(ItemStack stack, long amount) {
        long before = getCharge(stack);
        setCharge(stack, before - amount);
        if (getCharge(stack) < 0L) {
            setCharge(stack, 0L);
        }
        return before - getCharge(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        // Vanilla recipe-book search also supplies the shared recipe result to tooltips.
        stack = stack.copy();
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.806c3c8202dc", HbmTextUtil.shortNumber(getCharge(stack)), HbmTextUtil.shortNumber(getMaxCharge(stack))).withStyle(ChatFormatting.YELLOW));
        super.appendHoverText(stack, level, tooltip, flag);
    }

}
