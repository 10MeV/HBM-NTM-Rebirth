package com.hbm.ntm.item;

import com.hbm.ntm.config.PotionConfig;
import com.hbm.ntm.config.HbmCommonConfig;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.registry.ModEffects;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class LegacySyringeItem extends Item {
    private final Kind kind;

    public LegacySyringeItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind == Kind.MKUNICORN) {
            return InteractionResultHolder.pass(stack);
        }
        return applyTo(level, stack, player, player, true);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (kind == Kind.MED_BAG) {
            return false;
        }
        applyTo(target.level(), stack, target, attacker, false);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        int lines = kind.tooltipLines;
        for (int i = 0; i < lines; i++) {
            tooltip.add(Component.translatable(getDescriptionId() + ".desc." + i));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return kind.foil || super.isFoil(stack);
    }

    private InteractionResultHolder<ItemStack> applyTo(Level level, ItemStack stack, LivingEntity target, LivingEntity source, boolean selfUse) {
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (kind.blocksPotionSickness && PotionConfig.hasPotionSickness(target)) {
            return InteractionResultHolder.fail(stack);
        }
        int metalSicknessSeconds = switch (kind) {
            case STIMPAK, MEDX, PSYCHO -> 5;
            case SUPER -> 15;
            default -> 0;
        };

        switch (kind) {
            case STIMPAK -> {
                target.heal(5.0F);
            }
            case MEDX -> {
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 4 * 60 * 20, 2));
            }
            case PSYCHO -> {
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 2 * 60 * 20, 0));
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 2 * 60 * 20, 0));
            }
            case SUPER -> {
                target.heal(25.0F);
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10 * 20, 0));
            }
            case MED_BAG -> {
                target.setHealth(target.getMaxHealth());
                target.removeEffect(MobEffects.BLINDNESS);
                target.removeEffect(MobEffects.CONFUSION);
                target.removeEffect(MobEffects.DIG_SLOWDOWN);
                target.removeEffect(MobEffects.HUNGER);
                target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                target.removeEffect(MobEffects.POISON);
                target.removeEffect(MobEffects.WEAKNESS);
                target.removeEffect(MobEffects.WITHER);
                target.removeEffect(ModEffects.RADIATION.get());
                PotionConfig.applyPotionSickness(target, 15);
            }
            case TAINT -> {
                target.addEffect(new MobEffectInstance(ModEffects.TAINT.get(), 60 * 20, 0));
                target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 5 * 20, 0));
            }
            case MKUNICORN -> HbmLivingProperties.applyMkuContagion(target);
            case ANTIDOTE -> {
                target.removeAllEffects();
                PotionConfig.applyPotionSickness(target, 5);
            }
            case POISON -> {
                if (target == source) {
                    target.hurt(ModDamageSources.source(level, target.getRandom().nextBoolean()
                            ? ModDamageSources.EUTHANIZED_SELF
                            : ModDamageSources.EUTHANIZED_SELF2), 30.0F);
                } else {
                    target.hurt(ModDamageSources.euthanized(level, source, source), 30.0F);
                }
            }
            case AWESOME -> {
                target.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 50 * 20, 9));
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50 * 20, 9));
                target.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 50 * 20, 0));
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 50 * 20, 24));
                target.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 50 * 20, 9));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 50 * 20, 6));
                target.addEffect(new MobEffectInstance(MobEffects.JUMP, 50 * 20, 9));
                target.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 50 * 20, 9));
                target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 50 * 20, 4));
                target.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 5 * 20, 4));
                target.addEffect(new MobEffectInstance(ModEffects.RADX.get(), 50 * 20, 9));
                PotionConfig.applyPotionSickness(target, 5);
            }
        }

        // Legacy hit applies sickness before consumption. Right-click instead
        // applies it after container delivery, unless the input was exhausted.
        if (!selfUse && metalSicknessSeconds > 0) {
            PotionConfig.applyPotionSickness(target, metalSicknessSeconds);
        }
        if (kind == Kind.MKUNICORN) {
            playSyringeSound(level, target);
        }
        ItemStack consumed = stack.copy();
        stack.shrink(1);
        boolean exhausted = stack.isEmpty();
        if (kind != Kind.MED_BAG && kind != Kind.MKUNICORN) {
            playSyringeSound(level, target);
        }
        ItemStack resultStack = stack;
        if (kind.returnsContainer && source instanceof Player player && level instanceof ServerLevel server) {
            List<ItemStack> outputs = HbmItemPoolRegistry.rollConsumptionTable(server, kind.containerAction(), consumed, source);
            // The four metal needles returned their replacement directly to
            // the used hand on the last right-click; TAINT used inventory delivery.
            if (selfUse && metalSicknessSeconds > 0 && exhausted && !outputs.isEmpty()) {
                resultStack = outputs.get(0);
                outputs = outputs.subList(1, outputs.size());
                if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                        && serverPlayer.gameMode.isCreative() && resultStack.getCount() > consumed.getCount()) {
                    // Native creative use resets the returned stack to the old
                    // input count. Deliver its excess first so datapack output
                    // is not truncated by that platform-level restoration.
                    var remaining = new java.util.ArrayList<ItemStack>();
                    remaining.add(resultStack.copyWithCount(resultStack.getCount() - consumed.getCount()));
                    remaining.addAll(outputs);
                    outputs = remaining;
                    resultStack = resultStack.copyWithCount(consumed.getCount());
                }
            }
            HbmItemStackUtil.giveOrDropAllAfterConsumption(player, stack, consumed,
                    outputs);
        }
        if (selfUse && metalSicknessSeconds > 0 && !exhausted) {
            PotionConfig.applyPotionSickness(target, metalSicknessSeconds);
        }
        if (kind == Kind.MKUNICORN && HbmCommonConfig.extendedLoggingEnabled()) {
            HbmNtm.LOGGER.info("[MKU] {} used an MKU syringe!", source.getName().getString());
        }
        return InteractionResultHolder.sidedSuccess(resultStack, false);
    }

    private static void playSyringeSound(Level level, LivingEntity target) {
        LegacySoundPlayer.playLegacySyringe(target);
    }

    public enum Kind {
        STIMPAK(true, 1),
        MEDX(true, 1),
        PSYCHO(true, 2),
        SUPER(true, 2),
        MED_BAG(true, 2, false, false, false),
        TAINT(false, 3),
        MKUNICORN(false, 1, false, false, false),
        ANTIDOTE(true, 1, true, false),
        POISON(false, 1, true, false),
        AWESOME(true, 1, true, true);

        private final boolean blocksPotionSickness;
        private final int tooltipLines;
        private final boolean ordinaryContainer;
        private final boolean foil;
        private final boolean returnsContainer;

        private String containerAction() {
            return switch (this) {
                case ANTIDOTE -> "syringe_antidote_use";
                case POISON -> "syringe_poison_use";
                case AWESOME -> "syringe_awesome_use";
                case TAINT -> "syringe_taint_use";
                default -> "syringe_metal_use";
            };
        }

        Kind(boolean blocksPotionSickness, int tooltipLines) {
            this(blocksPotionSickness, tooltipLines, false, false, true);
        }

        Kind(boolean blocksPotionSickness, int tooltipLines, boolean ordinaryContainer, boolean foil) {
            this(blocksPotionSickness, tooltipLines, ordinaryContainer, foil, true);
        }

        Kind(boolean blocksPotionSickness, int tooltipLines, boolean ordinaryContainer, boolean foil,
                boolean returnsContainer) {
            this.blocksPotionSickness = blocksPotionSickness;
            this.tooltipLines = tooltipLines;
            this.ordinaryContainer = ordinaryContainer;
            this.foil = foil;
            this.returnsContainer = returnsContainer;
        }
    }
}
