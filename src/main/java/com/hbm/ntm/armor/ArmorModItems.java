package com.hbm.ntm.armor;

import com.google.common.collect.Multimap;
import com.hbm.items.armor.ItemArmorMod;
import com.hbm.ntm.api.fluid.IFillableItem;
import com.hbm.ntm.api.item.ArmorDashProvider;
import com.hbm.ntm.blockentity.TeslaBlockEntity;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFillableItemCapabilityProvider;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.radiation.ArmorUtil;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.radiation.RadiationUtil;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModEffects;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.satellite.ISatelliteChip;
import com.hbm.ntm.satellite.Satellite;
import com.hbm.ntm.satellite.SatelliteSavedData;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.AchievementHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ArmorModItems {
    public static class Cladding extends ArmorModItem {
        private final double radiationResistance;

        public Cladding(Item.Properties properties, double radiationResistance) {
            super(properties, ArmorModHandler.ArmorModSlot.CLADDING, true, true, true, true);
            this.radiationResistance = radiationResistance;
        }

        public double radiationResistance() {
            return radiationResistance;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.ece40299577a", radiationResistance).withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.YELLOW,
                    " (+" + radiationResistance + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.264890157a87").getString()));
        }
    }

    public static class IronCladding extends ArmorModItem {
        public IronCladding(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.CLADDING, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.069ea82a60ca").withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.WHITE, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.0de446ae04dc").getString()));
        }

        @Override
        public void addArmorModAttributeModifiers(ItemStack armor, ItemStack mod,
                                                  Multimap<Attribute, AttributeModifier> modifiers) {
            if (armor.getItem() instanceof ArmorItem armorItem) {
                modifiers.put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(
                        ArmorModHandler.modifierUuidFor(armorItem.getType()),
                        "NTM Armor Mod Knockback",
                        0.5D,
                        AttributeModifier.Operation.ADDITION));
            }
        }
    }

    public static class ObsidianCladding extends ArmorModItem {
        public ObsidianCladding(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.CLADDING, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.db867f42daf5").withStyle(ChatFormatting.DARK_PURPLE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.DARK_PURPLE, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.eb32020e5f01").getString()));
        }
    }

    public static class Health extends ArmorModItem {
        private final float health;
        private final boolean nostalgia;

        public Health(Item.Properties properties, float health, boolean nostalgia) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, false, true, false, false);
            this.health = health;
            this.nostalgia = nostalgia;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.da3c3bf6abc2", Math.round(health * 10.0F) * 0.1F)
                    .withStyle(ChatFormatting.RED));
            tooltip.add(Component.empty());
            if (nostalgia) {
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.ad35efae4cd0").withStyle(ChatFormatting.DARK_GRAY));
                tooltip.add(Component.empty());
            }
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, blink(ChatFormatting.RED, ChatFormatting.LIGHT_PURPLE),
                    " (+" + Math.round(health * 10.0F) * 0.1F + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.94164980205d").getString()));
        }

        @Override
        public void addArmorModAttributeModifiers(ItemStack armor, ItemStack mod,
                                                  Multimap<Attribute, AttributeModifier> modifiers) {
            if (armor.getItem() instanceof ArmorItem armorItem) {
                modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(
                        ArmorModHandler.modifierUuidFor(armorItem.getType()),
                        "NTM Armor Mod Health",
                        health,
                        AttributeModifier.Operation.ADDITION));
            }
        }
    }

    public static class Servos extends ArmorModItem {
        private final boolean desh;

        public Servos(Item.Properties properties, boolean desh) {
            super(properties, ArmorModHandler.ArmorModSlot.SERVOS, false, true, true, false);
            this.desh = desh;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            if (desh) {
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.c0d2b0784584")
                        .withStyle(ChatFormatting.DARK_PURPLE));
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.e833bc520397")
                        .withStyle(ChatFormatting.DARK_PURPLE));
            } else {
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8f5afd77968a")
                        .withStyle(ChatFormatting.DARK_PURPLE));
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.399d2dc2ffa0")
                        .withStyle(ChatFormatting.DARK_PURPLE));
            }
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            if (!(armor.getItem() instanceof ArmorItem armorItem)) {
                return;
            }
            if (armorItem.getType() == ArmorItem.Type.CHESTPLATE) {
                tooltip.add(installedLine(mod, ChatFormatting.DARK_PURPLE,
                        desh ? net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.bc153f386921").getString() : net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.62778bdeb7e6").getString()));
            } else if (armorItem.getType() == ArmorItem.Type.LEGGINGS) {
                tooltip.add(installedLine(mod, ChatFormatting.DARK_PURPLE,
                        desh ? net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.70f2525353c1").getString() : net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.8b1ea6dfd25f").getString()));
            }
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (!(armor.getItem() instanceof ArmorItem armorItem)) {
                return;
            }
            if (armorItem.getType() == ArmorItem.Type.CHESTPLATE) {
                entity.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, desh ? 2 : 0));
            } else if (armorItem.getType() == ArmorItem.Type.LEGGINGS) {
                entity.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, desh ? 2 : 1));
            }
        }

        @Override
        public void addArmorModAttributeModifiers(ItemStack armor, ItemStack mod,
                                                  Multimap<Attribute, AttributeModifier> modifiers) {
            if (!(armor.getItem() instanceof ArmorItem armorItem)) {
                return;
            }
            UUID id = ArmorModHandler.modifierUuidFor(armorItem.getType());
            if (armorItem.getType() == ArmorItem.Type.CHESTPLATE) {
                modifiers.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(
                        id,
                        "NTM Armor Mod Servos",
                        desh ? 1.5D : 0.5D,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            } else if (armorItem.getType() == ArmorItem.Type.LEGGINGS) {
                modifiers.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                        id,
                        "NTM Armor Mod Servos",
                        desh ? 0.5D : 0.25D,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }

    public static class Wd40 extends ArmorModItem {
        public Wd40(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.a7f73df97d78")
                    .withStyle(ChatFormatting.BLUE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, blink(ChatFormatting.BLUE, ChatFormatting.YELLOW),
                    net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.c0eeba5435c8").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            if (armor.getDamageValue() > 0 && event.getEntity().getRandom().nextInt(5) != 0) {
                armor.setDamageValue(armor.getDamageValue() - 1);
            }
        }

        @Override
        public void onClientArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity.hurtTime <= 0) {
                return;
            }
            double x = entity.getX() + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 2.0D;
            double y = entity.getY() + entity.getRandom().nextDouble() * entity.getBbHeight();
            double z = entity.getZ() + (entity.getRandom().nextDouble() - 0.5D) * entity.getBbWidth() * 2.0D;
            ParticleUtil.spawnVanillaExtRedDust(entity.level(), x, y, z, 0.01D, 0.5D, 0.8D);
        }

        @Override
        public void addArmorModAttributeModifiers(ItemStack armor, ItemStack mod,
                                                  Multimap<Attribute, AttributeModifier> modifiers) {
            if (armor.getItem() instanceof ArmorItem armorItem) {
                modifiers.put(Attributes.MAX_HEALTH, new AttributeModifier(
                        ArmorModHandler.modifierUuidFor(armorItem.getType()),
                        "NTM Armor Mod Health",
                        4.0D,
                        AttributeModifier.Operation.ADDITION));
            }
        }
    }

    public static class BottledCloud extends ArmorModItem implements ArmorDashProvider {
        public static final UUID SPEED_UUID = UUID.fromString("1d11e63e-28c4-4e14-b09f-fe0bd1be708f");
        public static final int DASHES = 3;

        public BottledCloud(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.PLATE_ONLY, false, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.db315b79f037").withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.RED, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.4259fa1f72ac").getString()));
        }

        @Override
        public void addArmorModAttributeModifiers(ItemStack armor, ItemStack mod,
                                                  Multimap<Attribute, AttributeModifier> modifiers) {
            modifiers.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                    SPEED_UUID,
                    "CLOUD SPEED",
                    0.125D,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        public int getDashes() {
            return DASHES;
        }
    }

    public static class Jetpack extends ArmorModItem implements IFillableItem {
        private static final String FUEL_TAG = "fuel";

        private final Type type;
        private final FluidType fuelType;
        private final int maxFuel;

        public Jetpack(Item.Properties properties, Type type, FluidType fuelType, int maxFuel) {
            super(properties, ArmorModHandler.ArmorModSlot.PLATE_ONLY, false, true, false, false);
            this.type = type;
            this.fuelType = fuelType;
            this.maxFuel = maxFuel;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            for (Component description : type.descriptions()) {
                tooltip.add(description.copy().withStyle(ChatFormatting.GOLD));
            }
            tooltip.add(fuelType.getDisplayName().copy()
                    .append(": " + getFuel(stack) + "mB / " + maxFuel + "mB")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8c4dde49f137").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.RED,
                    " (" + fuelType.getDisplayName().getString() + ": " + getFuel(mod) + "mB / " + maxFuel + "mB)"));
        }

        @Override
        public @Nullable ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
            return new HbmFillableItemCapabilityProvider(stack, this, maxFuel);
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (!(entity instanceof Player player)) {
                return;
            }

            if (tickJetpack(player, mod)) {
                ArmorModHandler.applyMod(armor, mod);
            }
        }

        @Override
        public void onClientArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity instanceof Player player && tickJetpack(player, mod, false)) {
                // JetpackBase#modUpdate wrote its client-side fuel stack back through the same armor-mod NBT path.
                ArmorModHandler.applyMod(armor, mod);
            }
        }

        public boolean tickJetpack(Player player, ItemStack stack) {
            return tickJetpack(player, stack, true);
        }

        /**
         * Replays the legacy direct-wear {@code JetpackBase#onArmorTick} movement branch for the
         * local client. Legacy particles were server-originated, so this deliberately shares the
         * same runtime without submitting a second client particle path.
         */
        public boolean tickClientJetpack(Player player, ItemStack stack) {
            return tickJetpack(player, stack, false);
        }

        private boolean tickJetpack(Player player, ItemStack stack, boolean sendParticles) {
            if (getFuel(stack) <= 0) {
                return false;
            }
            boolean changed = switch (type) {
                case REGULAR -> regular(player, stack, sendParticles);
                case HOVER -> hover(player, stack, sendParticles);
                case VECTORED -> vector(player, stack, 2.0D, 0.4D, 0.1D, 0.1D, 3, 1.5F, sendParticles);
                case BOOST -> vector(player, stack, 5.0D, 0.6D, 0.1D, 0.25D, 1, 1.0F, sendParticles);
            };
            // JetpackBreak resets the server's floating-tick counter whenever it has fuel; the
            // other three legacy variants do so while their active movement branch is running.
            if (type == Type.HOVER || changed) {
                com.hbm.ntm.util.ArmorUtil.resetFlightTime(player);
            }
            return changed && !stack.isEmpty();
        }

        @Override
        public boolean canEquip(ItemStack stack, EquipmentSlot armorType, Entity entity) {
            return armorType == EquipmentSlot.CHEST;
        }

        @Override
        public @Nullable EquipmentSlot getEquipmentSlot(ItemStack stack) {
            return EquipmentSlot.CHEST;
        }

        public static int getFuel(ItemStack stack) {
            if (stack.isEmpty() || stack.getTag() == null) {
                return 0;
            }
            return stack.getTag().getInt(FUEL_TAG);
        }

        public int getMaxFuel() {
            return maxFuel;
        }

        public Type type() {
            return type;
        }

        public int getFuelColor() {
            return fuelType.getColor();
        }

        public float getFuelFraction(ItemStack stack) {
            if (maxFuel <= 0) {
                return 0.0F;
            }
            return Mth.clamp((float) getFuel(stack) / (float) maxFuel, 0.0F, 1.0F);
        }

        public void setFuel(ItemStack stack, int fuel) {
            stack.getOrCreateTag().putInt(FUEL_TAG, Math.max(0, Math.min(maxFuel, fuel)));
        }

        @Override
        public boolean acceptsFluid(FluidType type, ItemStack stack) {
            // JetpackFueledBase treated this as a type-compatibility query.  Fullness is
            // resolved by tryFill so refuelers and fluid capabilities keep recognizing a
            // full compatible jetpack as a valid kerosene target.
            return type == fuelType;
        }

        @Override
        public int tryFill(FluidType type, int amount, ItemStack stack) {
            if (amount <= 0 || !acceptsFluid(type, stack)) {
                return Math.max(0, amount);
            }
            int moved = Math.min(amount, maxFuel - getFuel(stack));
            setFuel(stack, getFuel(stack) + moved);
            return amount - moved;
        }

        @Override
        public boolean providesFluid(FluidType type, ItemStack stack) {
            return false;
        }

        @Override
        public int tryEmpty(FluidType type, int amount, ItemStack stack) {
            return 0;
        }

        @Override
        public FluidType getFirstFluidType(ItemStack stack) {
            return HbmFluids.NONE;
        }

        @Override
        public int getFill(ItemStack stack) {
            return getFuel(stack);
        }

        private boolean regular(Player player, ItemStack stack, boolean sendParticles) {
            if (!HbmPlayerProperties.isJetpackActive(player)) {
                return false;
            }
            Vec3 movement = player.getDeltaMovement();
            if (movement.y < 0.4D) {
                player.setDeltaMovement(movement.x, movement.y + 0.1D, movement.z);
                player.hasImpulse = true;
            }
            player.fallDistance = 0.0F;
            play(player, 1.5F);
            if (sendParticles) {
                ParticleUtil.spawnJetpack(player.level(), player, 0);
            }
            useUpFuel(player, stack, 5);
            return true;
        }

        private boolean hover(Player player, ItemStack stack, boolean sendParticles) {
            boolean active = HbmPlayerProperties.isJetpackActive(player);
            boolean triesToHover = player.isShiftKeyDown() && active;
            boolean shouldHover = triesToHover || !player.isShiftKeyDown();
            if (active && !triesToHover) {
                Vec3 movement = player.getDeltaMovement();
                if (movement.y < 0.4D) {
                    player.setDeltaMovement(movement.x, movement.y + 0.1D, movement.z);
                    player.hasImpulse = true;
                }
                player.fallDistance = 0.0F;
                play(player, 1.5F);
                if (sendParticles) {
                    ParticleUtil.spawnJetpack(player.level(), player, 0);
                }
                useUpFuel(player, stack, 5);
                return true;
            }
            if (shouldHover && !player.onGround() && HbmPlayerProperties.isBackpackEnabled(player)) {
                Vec3 movement = player.getDeltaMovement();
                double y = movement.y;
                if (y < -1.0D) {
                    y += 0.2D;
                } else if (y < -0.1D) {
                    y += 0.1D;
                } else if (y < 0.0D) {
                    y = 0.0D;
                }
                player.setDeltaMovement(movement.x * 1.025D, y, movement.z * 1.025D);
                player.hasImpulse = true;
                player.fallDistance = 0.0F;
                play(player, 1.5F);
                if (sendParticles) {
                    ParticleUtil.spawnJetpack(player.level(), player, 0);
                }
                useUpFuel(player, stack, 10);
                return true;
            }
            return false;
        }

        private boolean vector(Player player, ItemStack stack, double speedLimit, double verticalLimit,
                               double verticalThrust, double lookThrust, int fuelRate, float pitch,
                               boolean sendParticles) {
            if (!HbmPlayerProperties.isJetpackActive(player)) {
                return false;
            }
            Vec3 movement = player.getDeltaMovement();
            double y = movement.y;
            if (y < verticalLimit) {
                y += verticalThrust;
            }
            Vec3 look = player.getLookAngle();
            double x = movement.x;
            double z = movement.z;
            double speedLimitSqr = speedLimit * speedLimit;
            double speedSqr = movement.x * movement.x + y * y + movement.z * movement.z;
            if (speedSqr < speedLimitSqr) {
                x += look.x * lookThrust;
                y += look.y * lookThrust;
                z += look.z * lookThrust;
                if (look.y > 0.0D) {
                    player.fallDistance = 0.0F;
                }
            }
            player.setDeltaMovement(x, y, z);
            player.hasImpulse = true;
            play(player, pitch);
            if (sendParticles) {
                ParticleUtil.spawnJetpack(player.level(), player, 1);
            }
            useUpFuel(player, stack, fuelRate);
            return true;
        }

        private void play(Player player, float pitch) {
            LegacySoundPlayer.playLegacyFlamethrowerShoot(player, 0.25F, pitch);
        }

        private void useUpFuel(Player player, ItemStack stack, int rate) {
            if (player.tickCount % rate == 0) {
                setFuel(stack, getFuel(stack) - 1);
            }
        }

        public enum Type {
            REGULAR(Component.translatable("text.hbm_ntm_rebirth.61b1cc1f0866")),
            HOVER(Component.translatable("text.hbm_ntm_rebirth.b94fa180529d"),
                    Component.translatable("text.hbm_ntm_rebirth.5f8777ea28d4"),
                    Component.translatable("text.hbm_ntm_rebirth.facf9a2141b4")),
            VECTORED(Component.translatable("text.hbm_ntm_rebirth.7510c51fb820"),
                    Component.translatable("text.hbm_ntm_rebirth.4762f324166d")),
            BOOST(Component.translatable("text.hbm_ntm_rebirth.e607c9ff77fb"),
                    Component.translatable("text.hbm_ntm_rebirth.86a9d85b57bd"));

            private final List<Component> descriptions;

            Type(Component... descriptions) {
                this.descriptions = List.of(descriptions);
            }

            public List<Component> descriptions() {
                return descriptions;
            }
        }
    }

    public static class Wings extends ArmorModItem {
        private final boolean murky;

        public Wings(Item.Properties properties, boolean murky) {
            super(properties, ArmorModHandler.ArmorModSlot.PLATE_ONLY, false, true, false, false);
            this.murky = murky;
        }

        public boolean isMurky() {
            return murky;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8c4dde49f137").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity instanceof Player player) {
                tickWings(player);
            }
        }

        @Override
        public void onClientArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            // JetpackBase.modUpdate also dispatched WingsMurk.onArmorTick on the client.
            // Direct chest wear and installation in armor need the same local movement.
            if (entity instanceof Player player) {
                tickWings(player);
            }
        }

        @Override
        public boolean canEquip(ItemStack stack, EquipmentSlot armorType, Entity entity) {
            return armorType == EquipmentSlot.CHEST;
        }

        @Override
        public @Nullable EquipmentSlot getEquipmentSlot(ItemStack stack) {
            return EquipmentSlot.CHEST;
        }

        public boolean tickWings(Player player) {
            if (player.onGround()) {
                return false;
            }

            com.hbm.ntm.util.ArmorUtil.resetFlightTime(player);
            if (player.fallDistance > 0.0F) {
                player.fallDistance = 0.0F;
            }

            if (murky) {
                tickMurkyWings(player);
            } else {
                tickLimpWings(player);
            }
            return true;
        }

        private static void tickLimpWings(Player player) {
            Vec3 movement = player.getDeltaMovement();
            double x = movement.x;
            double y = movement.y;
            double z = movement.z;

            if (y < -0.4D) {
                y = -0.4D;
            }
            if (player.isShiftKeyDown() && y < -0.08D) {
                double lift = y * -0.2D;
                Vec3 look = player.getLookAngle().scale(lift);
                x += look.x;
                y += lift + look.y;
                z += look.z;
            }
            player.setDeltaMovement(x, y, z);
            player.hasImpulse = true;
        }

        private static void tickMurkyWings(Player player) {
            Vec3 movement = player.getDeltaMovement();
            double x = movement.x;
            double y = movement.y;
            double z = movement.z;

            if (HbmPlayerProperties.isJetpackActive(player)) {
                if (player.isShiftKeyDown()) {
                    if (y < -1.0D) {
                        y += 0.4D;
                    } else if (y < -0.1D) {
                        y += 0.2D;
                    } else if (y < 0.0D) {
                        y = 0.0D;
                    } else if (y > 1.0D) {
                        y -= 0.4D;
                    } else if (y > 0.1D) {
                        y -= 0.2D;
                    } else if (y > 0.0D) {
                        y = 0.0D;
                    }
                } else if (y < 0.6D) {
                    y += 0.2D;
                } else {
                    y = 0.8D;
                }
            } else if (HbmPlayerProperties.isBackpackEnabled(player) && !player.isShiftKeyDown()) {
                if (y < -1.0D) {
                    y += 0.4D;
                } else if (y < -0.1D) {
                    y += 0.2D;
                } else if (y < 0.0D) {
                    y = 0.0D;
                }
            }

            if (HbmPlayerProperties.isBackpackEnabled(player)) {
                Vec3 look = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
                if (look.lengthSqr() > 1.0E-7D) {
                    look = look.normalize();
                    double modifier = player.isSprinting() ? 1.0D : 0.25D;
                    if (player.zza != 0.0F) {
                        x += look.x * 0.35D * player.zza * modifier;
                        z += look.z * 0.35D * player.zza * modifier;
                    }
                    if (player.xxa != 0.0F) {
                        Vec3 strafe = look.yRot((float) Math.PI * 0.5F);
                        x += strafe.x * 0.15D * player.xxa * modifier;
                        z += strafe.z * 0.15D * player.xxa * modifier;
                    }
                }
            }

            player.setDeltaMovement(x, y, z);
            player.hasImpulse = true;
        }
    }

    public static class Shield extends ArmorModItem {
        private final float shield;

        public Shield(Item.Properties properties, float shield) {
            super(properties, ArmorModHandler.ArmorModSlot.KEVLAR, false, true, false, false);
            this.shield = shield;
        }

        public float shield() {
            return shield;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.879b277537be", Math.round(shield * 10.0F) * 0.1F)
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, blink(ChatFormatting.YELLOW, ChatFormatting.GOLD),
                    " (+" + Math.round(shield * 10.0F) * 0.1F + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.94164980205d").getString()));
        }
    }

    public static class Pads extends ArmorModItem {
        private final float damageMod;
        private final boolean staticCharge;

        public Pads(Item.Properties properties, float damageMod, boolean staticCharge) {
            super(properties, ArmorModHandler.ArmorModSlot.BOOTS_ONLY, false, false, false, true);
            this.damageMod = damageMod;
            this.staticCharge = staticCharge;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.d2f5f9f68f03", Math.round((1.0F - damageMod) * 100.0F))
                    .withStyle(ChatFormatting.RED));
            if (staticCharge) {
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.c5cec0cef430")
                        .withStyle(ChatFormatting.DARK_PURPLE));
            }
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.DARK_PURPLE,
                    " (-" + Math.round((1.0F - damageMod) * 100.0F)
                            + (staticCharge ? net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.bd4a81d10399").getString() : net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.7acc3b17f167").getString())));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            if (event.getSource().is(DamageTypes.FALL)) {
                event.setAmount(event.getAmount() * damageMod);
            }
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (!staticCharge || !(entity instanceof Player player) || !FsbPoweredArmor.hasFullPoweredSetIgnoreCharge(player)) {
                return;
            }
            if (player.walkDist == player.walkDistO) {
                return;
            }
            for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
                ItemStack equipped = player.getItemBySlot(slot);
                if (equipped.getItem() instanceof FsbPoweredArmor powered) {
                    long charge = powered.getDrain(equipped) / 2L;
                    if (charge == 0L) {
                        charge = powered.getConsumption(equipped) / 40L;
                    }
                    if (charge > 0L) {
                        powered.setCharge(equipped, Math.min(powered.getMaxCharge(equipped), powered.getCharge(equipped) + charge));
                    }
                }
            }
        }
    }

    public static class Polish extends ArmorModItem {
        public Polish(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.61ccc19f8fca").withStyle(ChatFormatting.BLUE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.BLUE, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.a11da616719f").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            if (event.getEntity().getRandom().nextInt(20) == 0) {
                event.setAmount(0.0F);
            }
        }
    }

    public static class Bandaid extends ArmorModItem {
        public Bandaid(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.6175002190a0").withStyle(ChatFormatting.RED));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.RED, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.60c2934f5394").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            LivingEntity entity = event.getEntity();
            if (entity.getRandom().nextInt(100) < 3) {
                event.setAmount(0.0F);
                entity.heal(entity.getMaxHealth());
            }
        }
    }

    public static class Serum extends ArmorModItem {
        public Serum(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8504eacc8641").withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.BLUE, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.13794227e1c5").getString()));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity.hasEffect(MobEffects.POISON)) {
                entity.removeEffect(MobEffects.POISON);
                entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 4));
            }
        }
    }

    private static void removeRadiation(LivingEntity entity, float dose) {
        if (!entity.level().isClientSide && !RadiationUtil.isPlayerRadiationImmune(entity)) {
            // Both callbacks used the direct setter, with only a lower bound.
            HbmLivingProperties.setRadiation(entity, Math.max(0.0F, HbmLivingProperties.getRadiation(entity) - dose));
        }
    }

    public static class Quartz extends ArmorModItem {
        public Quartz(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.3b9b3b850596").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.DARK_GRAY, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.cdfc5daa2400").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            removeRadiation(event.getEntity(), 10.0F);
        }
    }

    public static class MorningGlory extends ArmorModItem {
        public MorningGlory(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.942feb963c55")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.LIGHT_PURPLE,
                    net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.5e8da3bdc98a").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            LivingEntity entity = event.getEntity();
            if (entity.getRandom().nextInt(20) == 0) {
                entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4));
            }
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity.hasEffect(MobEffects.WITHER)) {
                entity.removeEffect(MobEffects.WITHER);
            }
        }
    }

    public static class Lodestone extends ArmorModItem {
        private final int range;

        public Lodestone(Item.Properties properties, int range) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
            this.range = range;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.4e055ba6983a").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.9543cc6fcf22", range).withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.DARK_GRAY, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.cbb67a2bdb4a").getString() + range + ")"));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity instanceof Player player && !HbmPlayerProperties.isMagnetActive(player)) {
                return;
            }
            List<ItemEntity> items = entity.level().getEntitiesOfClass(ItemEntity.class,
                    entity.getBoundingBox().inflate(range, range, range));
            for (ItemEntity item : items) {
                Vec3 pull = entity.position().subtract(item.position()).normalize();
                Vec3 motion = item.getDeltaMovement().add(pull.scale(0.05D));
                if (pull.y > 0.0D && motion.y < 0.04D) {
                    motion = motion.add(0.0D, 0.2D, 0.0D);
                }
                item.setDeltaMovement(motion);
                item.hasImpulse = true;
            }
        }
    }

    public static class Bathwater extends ArmorModItem {
        private final boolean wither;

        public Bathwater(Item.Properties properties, boolean wither) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
            this.wither = wither;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.4c7806da4bbe")
                    .withStyle(wither ? ChatFormatting.GREEN : ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod,
                    wither ? blink(ChatFormatting.GREEN, ChatFormatting.YELLOW)
                            : blink(ChatFormatting.BLUE, ChatFormatting.LIGHT_PURPLE),
                    net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.acd91007b463").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            Entity attacker = event.getSource().getEntity();
            if (attacker instanceof LivingEntity livingAttacker) {
                livingAttacker.addEffect(new MobEffectInstance(wither ? MobEffects.WITHER : MobEffects.POISON,
                        200, wither ? 4 : 2));
            }
        }
    }

    public static class Milk extends ArmorModItem {
        public Milk(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8719122bfe5f").withStyle(ChatFormatting.WHITE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.WHITE, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.8e688d3a2bc1").getString()));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            List<MobEffect> harmfulEffects = new ArrayList<>();
            for (MobEffectInstance effect : entity.getActiveEffects()) {
                if (effect.getEffect().getCategory() == MobEffectCategory.HARMFUL) {
                    harmfulEffects.add(effect.getEffect());
                }
            }
            harmfulEffects.forEach(entity::removeEffect);
        }
    }

    public static class Ink extends ArmorModItem {
        public Ink(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.31099de0c1da").withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.1b62313f2402").withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.LIGHT_PURPLE, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.781bf12138b5").getString()));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            LivingEntity entity = event.getEntity();
            if (entity.getRandom().nextInt(10) != 0) {
                return;
            }
            event.setAmount(0.0F);
            if (entity.level() instanceof ServerLevel level) {
                com.hbm.ntm.itempool.HbmItemPoolRegistry.rollEntityActionTable(level,
                        new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                                "entities/actions/armor_ink"), entity, event.getSource())
                        .forEach(stack -> entity.spawnAtLocation(stack, 1.0F));
            }
        }
    }

    public static class AutoInjector extends ArmorModItem {
        public AutoInjector(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, false, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.ea5e70f588f4").withStyle(ChatFormatting.BLUE));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.BLUE, ""));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (HbmLivingProperties.getDigamma(entity) < 5.0F) {
                return;
            }
            ArmorModHandler.removeMod(armor, ArmorModHandler.extra);
            LegacySoundPlayer.playLegacySyringe(entity);
            HbmLivingProperties.incrementDigamma(entity, -5.0F);
            entity.addEffect(new MobEffectInstance(ModEffects.STABILITY.get(), 60 * 20, 0));
            entity.heal(20.0F);
        }
    }

    public static class InjectorKnife extends ArmorModItem {
        public static final UUID TRIGAMMA_UUID = UUID.fromString("86d44ca9-44f1-4ca6-bdbb-d9d33bead251");

        public InjectorKnife(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, false, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.398f2ee2fe77").withStyle(ChatFormatting.RED));
            tooltip.add(Component.empty());
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.7e1bba19657f").withStyle(ChatFormatting.RED));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.RED, ""));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (entity.level().isClientSide || entity.tickCount % 50 != 0 || entity.getMaxHealth() <= 2.0F) {
                return;
            }

            AttributeInstance maxHealth = entity.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth == null) {
                return;
            }

            LegacySoundPlayer.playLegacySlicer(entity);
            ParticleUtil.spawnVomit(entity, ParticleUtil.VOMIT_BLOOD, 25);

            double currentMax = entity.getMaxHealth();
            maxHealth.removeModifier(TRIGAMMA_UUID);
            double restoredMax = entity.getMaxHealth();
            double modifier = -(restoredMax - currentMax + 2.0D);
            maxHealth.addPermanentModifier(new AttributeModifier(TRIGAMMA_UUID, "digamma",
                    modifier, AttributeModifier.Operation.ADDITION));
            if (entity.getHealth() > entity.getMaxHealth()) {
                entity.setHealth(entity.getMaxHealth());
            }

            if (entity instanceof ServerPlayer player) {
                CompoundTag data = new CompoundTag();
                data.putString("type", ParticleUtil.TYPE_PROPER_JOLT);
                if (entity.getMaxHealth() > 2.0F) {
                    data.putInt("time", 10_000 + entity.getRandom().nextInt(10_000));
                    data.putInt("maxTime", 10_000);
                } else {
                    data.putInt("time", 0);
                    data.putInt("maxTime", 0);
                    AchievementHandler.award(player, AchievementHandler.SOME_WOUNDS);
                }
                ModMessages.sendAuxParticle(player, 0.0D, 0.0D, 0.0D, data);
            }
        }
    }

    public static class Defuser extends ArmorModItem {
        private static final String DEFUSED_TAG = "hfr_defused";
        @Nullable
        private static final Field GOAL_SELECTOR_FIELD = findGoalSelectorField();
        private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> POWERED = poweredAccessor();

        @SuppressWarnings("unchecked")
        private static net.minecraft.network.syncher.EntityDataAccessor<Boolean> poweredAccessor() {
            try {
                return (net.minecraft.network.syncher.EntityDataAccessor<Boolean>)
                        net.minecraftforge.fml.util.ObfuscationReflectionHelper.findField(Creeper.class, "f_32274_").get(null);
            } catch (IllegalAccessException exception) { throw new ExceptionInInitializerError(exception); }
        }

        public Defuser(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.fd2b8f4a6f91").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.YELLOW, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.b96c5fe32c2b").getString()));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            Level level = entity.level();
            if (level.isClientSide || level.getGameTime() % 20 != 0) {
                return;
            }
            for (Creeper creeper : level.getEntitiesOfClass(Creeper.class, entity.getBoundingBox().inflate(5.0D))) {
                defuse(creeper, entity, true);
            }
        }

        public static boolean defuse(Creeper creeper, LivingEntity entity, boolean dropItem) {
            creeper.setSwellDir(-1);
            // ItemModDefuser cleared datawatcher 18 before looking for the swell task.
            creeper.getEntityData().set(POWERED, false);
            if (creeper.level().isClientSide) {
                return false;
            }

            GoalSelector selector = goalSelector(creeper);
            if (selector == null) {
                return false;
            }

            List<Goal> swellGoals = selector.getAvailableGoals().stream()
                    .map(WrappedGoal::getGoal)
                    .filter(SwellGoal.class::isInstance)
                    .toList();
            if (swellGoals.isEmpty()) {
                return false;
            }

            selector.removeGoal(swellGoals.get(0));

            if (dropItem) {
                LegacySoundPlayer.playLegacyPinBreak(creeper);
                var source = entity == null ? creeper.damageSources().magic() : creeper.damageSources().mobAttack(entity);
                com.hbm.ntm.itempool.HbmItemPoolRegistry.rollEntityActionTable((ServerLevel) creeper.level(),
                        new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                                "entities/actions/armor_defuse"), creeper, source).forEach(creeper::spawnAtLocation);
                creeper.hurt(source, 1.0F);
                creeper.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 0, 200));
            }
            creeper.getPersistentData().putBoolean(DEFUSED_TAG, true);
            return true;
        }

        @Nullable
        private static GoalSelector goalSelector(Mob mob) {
            if (GOAL_SELECTOR_FIELD == null) {
                return null;
            }
            try {
                Object value = GOAL_SELECTOR_FIELD.get(mob);
                return value instanceof GoalSelector selector ? selector : null;
            } catch (IllegalAccessException ignored) {
                return null;
            }
        }

        @Nullable
        private static Field findGoalSelectorField() {
            for (String name : List.of("goalSelector", "f_21345_")) {
                try {
                    Field field = Mob.class.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                }
            }
            return null;
        }
    }

    public static class NeutrinoLens extends ArmorModItem implements ISatelliteChip {
        private static final int SCANNER_RANGE_CHUNKS = 3;
        private static final int SCANNER_MAX_HITS = 100;
        private static final List<ScannerTarget> SCANNER_TARGETS = List.of(
                ScannerTarget.legacy("ore_alexandrite", 1, "item.hbm_ntm_rebirth.gem_alexandrite", 0x00ffff),
                ScannerTarget.legacy("ore_oil", 300, "text.hbm_ntm_rebirth.2378bdd2cf4f", 0xa0a0a0),
                ScannerTarget.legacy("ore_bedrock_oil", 300, "text.hbm_ntm_rebirth.54b92329c14b", 0xa0a0a0),
                ScannerTarget.legacy("ore_coltan", 5, "hbmmat.coltan", 0xa0a000),
                ScannerTarget.legacy("stone_gneiss", 5000, "text.hbm_ntm_rebirth.25e5de74652e", 0x8080ff),
                ScannerTarget.legacy("ore_australium", 1000, "text.hbm_ntm_rebirth.6b4897987f22", 0xffff00),
                ScannerTarget.vanilla(Blocks.END_PORTAL_FRAME, 1, "text.hbm_ntm_rebirth.0fda1699f6cb", 0x40b080),
                ScannerTarget.legacy("volcano_core", 1, "block.hbm_ntm_rebirth.volcano_core", 0xff4000),
                ScannerTarget.legacy("bobblehead", 1, "text.hbm_ntm_rebirth.b5edeedde05d", 0xff0000),
                ScannerTarget.legacy("ore_bedrock", 1, "item.hbm_ntm_rebirth.bedrock_ore", 0xff0000)
        );

        public NeutrinoLens(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, false, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            // Keep frequency lazy initialization off the recipe-book result template.
            stack = stack.copy();
            tooltip.add(Component.translatable("satchip.frequency")
                    .append(": " + getFrequency(stack))
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.AQUA, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.37f1e2673139").getString() + getFrequency(mod) + ")"));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (!(entity instanceof ServerPlayer player) || !(entity.level() instanceof ServerLevel level)) {
                return;
            }

            Satellite satellite = SatelliteSavedData.get(level).getSatellite(getFrequency(mod));
            // ItemModLens#modUpdate used the legacy concrete Scanner class,
            // not the broader satellite type enum.  The normal SavedData
            // factory returns this old-package facade; retain that exact
            // authorization boundary for direct SavedData callers as well.
            if (!(satellite instanceof com.hbm.saveddata.satellites.SatelliteScanner)) {
                return;
            }

            scanAndMark(level, player);
        }

        private void scanAndMark(ServerLevel level, ServerPlayer player) {
            BlockPos playerPos = player.blockPosition();
            int minY = level.getMinBuildHeight();
            int maxSpan = Math.max(1, level.getMaxBuildHeight() - minY);
            int heightSpan = Mth.clamp(playerPos.getY() - minY + 10, 64, maxSpan);
            int segY = minY + (int) (level.getGameTime() % heightSpan);
            int centerChunkX = playerPos.getX() >> 4;
            int centerChunkZ = playerPos.getZ() >> 4;
            int hits = 0;
            BlockPos.MutableBlockPos scanPos = new BlockPos.MutableBlockPos();

            for (int chunkX = centerChunkX - SCANNER_RANGE_CHUNKS; chunkX <= centerChunkX + SCANNER_RANGE_CHUNKS; chunkX++) {
                for (int chunkZ = centerChunkZ - SCANNER_RANGE_CHUNKS; chunkZ <= centerChunkZ + SCANNER_RANGE_CHUNKS; chunkZ++) {
                    LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                    for (int ix = 0; ix < 16; ix++) {
                        for (int iz = 0; iz < 16; iz++) {
                            scanPos.set((chunkX << 4) + ix, segY, (chunkZ << 4) + iz);
                            Block block = chunk.getBlockState(scanPos).getBlock();
                            for (ScannerTarget target : SCANNER_TARGETS) {
                                if (target.tryMark(block, scanPos, player)) {
                                    hits++;
                                    if (hits > SCANNER_MAX_HITS) {
                                        return;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        private record ScannerTarget(@Nullable String legacyName, @Nullable Block vanillaBlock, int chance,
                                     @Nullable String label, int color) {
            private static ScannerTarget legacy(String legacyName, int chance, @Nullable String label, int color) {
                return new ScannerTarget(legacyName, null, chance, label, color);
            }

            private static ScannerTarget vanilla(Block block, int chance, @Nullable String label, int color) {
                return new ScannerTarget(null, block, chance, label, color);
            }

            private boolean tryMark(Block block, BlockPos pos, ServerPlayer player) {
                Block target = targetBlock();
                if (target != block || player.getRandom().nextInt(chance) != 0) {
                    return false;
                }
                CompoundTag data = new CompoundTag();
                data.putString("type", ParticleUtil.TYPE_MARKER);
                data.putInt("color", color);
                data.putInt("expires", 15_000);
                data.putDouble("dist", 300.0D);
                if (label != null) {
                    data.putString("label", label);
                }
                ModMessages.sendAuxParticle(player, pos.getX(), pos.getY(), pos.getZ(), data);
                return true;
            }

            @Nullable
            private Block targetBlock() {
                if (vanillaBlock != null) {
                    return vanillaBlock;
                }
                RegistryObject<? extends Block> object = ModBlocks.legacyBlock(legacyName);
                return object == null ? null : object.get();
            }
        }
    }

    public static class NightVision extends ArmorModItem {
        private static final String NIGHT_VISION_ACTIVE_NBT_KEY = "ITEM_MOD_NV_ACTIVE";

        public NightVision(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.HELMET_ONLY, true, false, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.e390e3d85e17")
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.YELLOW, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.00ebcaa732f8").getString()));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            if (!(entity instanceof Player player) || !(armor.getItem() instanceof FsbPoweredArmor)
                    || !FsbPoweredArmor.hasFullPoweredSet(player)) {
                return;
            }

            CompoundTag tag = armor.getOrCreateTag();
            if (HbmPlayerProperties.isHudEnabled(player)) {
                entity.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 15 * 20, 0));
                tag.putBoolean(NIGHT_VISION_ACTIVE_NBT_KEY, true);
                if (entity.getRandom().nextInt(200) == 0) {
                    ArmorUtil.damageArmorStack(entity, EquipmentSlot.HEAD, armor, 1);
                }
            } else if (tag.contains(NIGHT_VISION_ACTIVE_NBT_KEY)) {
                entity.removeEffect(MobEffects.NIGHT_VISION);
                tag.remove(NIGHT_VISION_ACTIVE_NBT_KEY);
            }
        }
    }

    public static class BackTesla extends ItemArmorMod {
        public BackTesla(Item.Properties properties) {
            super(properties, ArmorModHandler.plate_only, false, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.f2867096a386")
                    .withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(noIndentInstalledLine(mod, ChatFormatting.YELLOW, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e8b12bef0283").getString()));
        }

        @Override
        public void modUpdate(LivingEntity entity, ItemStack armor) {
            if (!(entity instanceof Player player) || !(entity.level() instanceof ServerLevel level)
                    || !(armor.getItem() instanceof FsbPoweredArmor)
                    || !FsbPoweredArmor.hasFullPoweredSet(player)) {
                return;
            }

            Vec3 origin = new Vec3(entity.getX(), entity.getY() + 1.25D, entity.getZ());
            if (!TeslaBlockEntity.zap(level, origin, 5.0D, entity).isEmpty()
                    && entity.getRandom().nextInt(5) == 0) {
                ArmorUtil.damageArmorStack(entity, EquipmentSlot.CHEST, armor, 1);
            }
        }
    }

    public static class Medal extends ArmorModItem {
        public Medal(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.PLATE_ONLY, true, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.literal("-10 RAD/s").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.GOLD, " (-10 RAD/s)"));
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            removeRadiation(entity, 0.5F);
        }
    }

    public static class BallisticGauntlet extends ArmorModItem {
        public BallisticGauntlet(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.SERVOS, false, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.dd90113e630a").withStyle(ChatFormatting.ITALIC));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.e50144721576").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.YELLOW, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.da52d4890b6b").getString()));
        }
    }

    public static class Card extends ArmorModItem {
        private final boolean queenOfSpades;

        public Card(Item.Properties properties, boolean queenOfSpades) {
            super(properties, ArmorModHandler.ArmorModSlot.HELMET_ONLY, true, true, false, false);
            this.queenOfSpades = queenOfSpades;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            if (queenOfSpades) {
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.2fda886feb40").withStyle(ChatFormatting.RED));
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.44bbc9c6a176").withStyle(ChatFormatting.RED));
            } else {
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.72728266aa0d").withStyle(ChatFormatting.RED));
                tooltip.add(Component.translatable("text.hbm_ntm_rebirth.b54b5b0580fc")
                        .withStyle(ChatFormatting.RED));
            }
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(noIndentInstalledLine(mod, ChatFormatting.RED, ""));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            LivingEntity entity = event.getEntity();
            if (!queenOfSpades || !(entity instanceof Player player) || entity.getRandom().nextInt(3) != 0) {
                return;
            }
            HbmPlayerProperties.plink(player, SoundEvents.ITEM_BREAK, 0.5F,
                    1.0F + entity.getRandom().nextFloat() * 0.5F);
            event.setAmount(0.0F);
            event.setCanceled(true);
        }
    }

    public static class Charm extends ArmorModItem {
        private final boolean negateBroadcastDamage;

        public Charm(Item.Properties properties) {
            this(properties, false);
        }

        public Charm(Item.Properties properties, boolean negateBroadcastDamage) {
            super(properties, ArmorModHandler.ArmorModSlot.HELMET_ONLY, true, true, false, false);
            this.negateBroadcastDamage = negateBroadcastDamage;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.ff151c8342c6").withStyle(ChatFormatting.AQUA));
            tooltip.add((negateBroadcastDamage ? Component.translatable("text.hbm_ntm_rebirth.62503e3a3247") : Component.translatable("text.hbm_ntm_rebirth.f0f1cbf1cbf2")).withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.GOLD, ""));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            if (!event.getSource().is(ModDamageSources.BROADCAST)) {
                return;
            }
            event.setAmount(negateBroadcastDamage ? 0.0F : event.getAmount() * 0.5F);
        }
    }

    public static class GasSensor extends ArmorModItem {
        private static final int RANGE = 3;

        public GasSensor(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, true, true, true, true);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.212e66ef9f2c").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.e4bf8dc967e7").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.YELLOW, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.60efedd7e6cb").getString()));
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
            if (entity instanceof LivingEntity living) {
                scanForGas(living);
            }
        }

        @Override
        public void onArmorModTick(LivingEntity entity, ItemStack armor, ItemStack mod) {
            scanForGas(entity);
        }

        private void scanForGas(LivingEntity entity) {
            Level level = entity.level();
            if (level.isClientSide || level.getGameTime() % 20 != 0) {
                return;
            }

            BlockPos center = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
            boolean poison = false;
            boolean explosive = false;
            for (int i = -RANGE; i <= RANGE; i++) {
                for (int j = -1; j <= 1; j++) {
                    for (int k = -RANGE; k <= RANGE; k++) {
                        Block block = level.getBlockState(center.offset(i * 2, j * 2, k * 2)).getBlock();
                        if (isPoisonGas(block)) {
                            poison = true;
                        }
                        if (isExplosiveGas(block)) {
                            explosive = true;
                        }
                    }
                }
            }

            if (explosive) {
                // The old source calls this event even though its legacy resource pack has no entry for it.
                LegacySoundPlayer.playSoundAtEntity(entity, "hbm:weapon.follyAquired", 0.5F, 1.0F);
            } else if (poison) {
                LegacySoundPlayer.playLegacyTechBoop(entity, 2.0F, 1.5F);
            }
        }

        private boolean isPoisonGas(Block block) {
            return block == ModBlocks.GAS_ASBESTOS.get()
                    || block == ModBlocks.GAS_COAL.get()
                    || block == ModBlocks.GAS_RADON.get()
                    || block == ModBlocks.GAS_MONOXIDE.get()
                    || block == ModBlocks.GAS_RADON_DENSE.get()
                    || block == ModBlocks.CHLORINE_GAS.get();
        }

        private boolean isExplosiveGas(Block block) {
            return block == ModBlocks.GAS_FLAMMABLE.get()
                    || block == ModBlocks.GAS_EXPLOSIVE.get();
        }
    }

    public static class ArmorBattery extends ArmorModItem {
        private final double multiplier;

        public ArmorBattery(Item.Properties properties, double multiplier) {
            super(properties, ArmorModHandler.ArmorModSlot.BATTERY, true, true, true, true);
            this.multiplier = multiplier;
        }

        public double multiplier() {
            return multiplier;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.34cd405fee83", multiplier).withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }
    }

    public static class Revive extends ArmorModItem {
        public Revive(Item.Properties properties, int revives) {
            super(properties.durability(revives), ArmorModHandler.ArmorModSlot.EXTRA,
                    false, false, true, false, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8f347fbfd040", ((stack.getMaxDamage() - stack.getDamageValue())))
                    .withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.GOLD,
                    " (" + (mod.getMaxDamage() - mod.getDamageValue()) + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.c61b3d134a97").getString()));
        }

        public void handleDeath(LivingDeathEvent event, ItemStack armor, ItemStack mod) {
            damageInstalledRevive(armor, mod);
            revive(event.getEntity());
            event.setCanceled(true);
        }

        private void damageInstalledRevive(ItemStack armor, ItemStack mod) {
            mod.setDamageValue(mod.getDamageValue() + 1);
            if (mod.getDamageValue() >= mod.getMaxDamage()) {
                ArmorModHandler.removeMod(armor, ArmorModHandler.extra);
            } else {
                ArmorModHandler.applyMod(armor, mod);
            }
        }
    }

    public static class Shackles extends ArmorModItem {
        private static final String REVIVE_COUNT_TAG = "hfr_shackle_revives";

        public Shackles(Item.Properties properties) {
            super(properties, ArmorModHandler.ArmorModSlot.EXTRA, false, false, true, false);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.b2755775e194").withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.203640aa432a").withStyle(ChatFormatting.RED));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.8405ff041207")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            tooltip.add(Component.translatable("text.hbm_ntm_rebirth.bcaccac91704").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            tooltip.add(installedLine(mod, ChatFormatting.GOLD, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.624bdaf4e372").getString()));
        }

        public void handleDeath(LivingDeathEvent event, ItemStack armor, ItemStack mod) {
            LivingEntity entity = event.getEntity();
            if (HbmLivingProperties.getRadiation(entity) >= 1000.0F) {
                return;
            }
            int count = mod.getOrCreateTag().getInt(REVIVE_COUNT_TAG) + 1;
            mod.getOrCreateTag().putInt(REVIVE_COUNT_TAG, count);
            ArmorModHandler.applyMod(armor, mod);
            // Unlike ItemModRevive, the legacy shackles branch granted no resistance.
            entity.setHealth(entity.getMaxHealth());
            HbmLivingProperties.incrementRadiation(entity, count * count);
            event.setCanceled(true);
        }
    }

    private static void revive(LivingEntity entity) {
        entity.setHealth(entity.getMaxHealth());
        entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 99));
    }

    public static class Insert extends ArmorModItem {
        private final float damageMod;
        private final float projectileMod;
        private final float explosionMod;
        private final float speed;
        private final boolean polonium;
        private final boolean explosiveReactiveArmor;

        public Insert(Item.Properties properties, int durability, float damageMod, float projectileMod,
                      float explosionMod, float speed, boolean polonium, boolean explosiveReactiveArmor) {
            super(properties.durability(durability), ArmorModHandler.ArmorModSlot.KEVLAR, false, true, false, false, false);
            this.damageMod = damageMod;
            this.projectileMod = projectileMod;
            this.explosionMod = explosionMod;
            this.speed = speed;
            this.polonium = polonium;
            this.explosiveReactiveArmor = explosiveReactiveArmor;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            if (damageMod != 1.0F) {
                tooltip.add(Component.literal(percentLine(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.6f5a5c61ccdb").getString(), damageMod)).withStyle(ChatFormatting.RED));
            }
            if (projectileMod != 1.0F) {
                tooltip.add(Component.literal(percentLine(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.0d614978529b").getString(), projectileMod)).withStyle(ChatFormatting.YELLOW));
            }
            if (explosionMod != 1.0F) {
                tooltip.add(Component.literal(percentLine(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.d7f1ff8a42cc").getString(), explosionMod)).withStyle(ChatFormatting.YELLOW));
            }
            if (speed != 1.0F) {
                tooltip.add(Component.literal(percentLine(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.bbccb9c002d5").getString(), speed)).withStyle(ChatFormatting.BLUE));
            }
            if (polonium) {
                tooltip.add(Component.literal("+100 RAD/s").withStyle(ChatFormatting.DARK_RED));
            }
            tooltip.add(Component.literal((stack.getMaxDamage() - stack.getDamageValue()) + "/" + stack.getMaxDamage() + "HP"));
            tooltip.add(Component.empty());
            super.appendHoverText(stack, level, tooltip, flag);
        }

        @Override
        public void appendInstalledArmorModTooltip(ItemStack mod, ItemStack armor, List<Component> tooltip,
                                                   TooltipFlag flag) {
            List<String> desc = new ArrayList<>();
            if (damageMod != 1.0F) {
                desc.add((damageMod < 1.0F ? "-" : "+")
                        + Math.abs(Math.round((1.0F - damageMod) * 100.0F)) + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.2d8f1f89395a").getString());
            }
            if (projectileMod != 1.0F) {
                desc.add("-" + Math.round((1.0F - projectileMod) * 100.0F) + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e1dcddff56a6").getString());
            }
            if (explosionMod != 1.0F) {
                desc.add("-" + Math.round((1.0F - explosionMod) * 100.0F) + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.94fb92a3ed79").getString());
                desc.add("-" + Math.round((1.0F - speed) * 100.0F) + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.18bfa0eab1b2").getString());
            }
            if (polonium) {
                desc.add("+100 RAD/s");
            }
            tooltip.add(installedLine(mod, ChatFormatting.DARK_PURPLE,
                    " (" + String.join(" / ", desc) + " / "
                            + (mod.getMaxDamage() - mod.getDamageValue()) + "HP)"));
        }

        @Override
        public void onArmorModHurt(LivingHurtEvent event, ItemStack armor, ItemStack mod) {
            float amount = event.getAmount() * damageMod;
            if (event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
                amount *= projectileMod;
            }
            if (event.getSource().is(DamageTypeTags.IS_EXPLOSION)) {
                amount *= explosionMod;
            }
            event.setAmount(amount);

            if (!event.getEntity().level().isClientSide && explosiveReactiveArmor) {
                LivingEntity entity = event.getEntity();
                entity.level().explode(entity, entity.getX(),
                        entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ(),
                        0.05F, false, Level.ExplosionInteraction.NONE);
            }

            damageInstalledInsert(armor, mod);
        }

        @Override
        public void addArmorModAttributeModifiers(ItemStack armor, ItemStack mod,
                                                  Multimap<Attribute, AttributeModifier> modifiers) {
            if (speed == 1.0F || !(armor.getItem() instanceof ArmorItem armorItem)) {
                return;
            }
            modifiers.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(
                    ArmorModHandler.modifierUuidFor(armorItem.getType()),
                    "NTM Armor Mod Speed",
                    -1.0F + speed,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }

        private void damageInstalledInsert(ItemStack armor, ItemStack mod) {
            mod.setDamageValue(mod.getDamageValue() + 1);
            if (mod.getDamageValue() >= mod.getMaxDamage()) {
                ArmorModHandler.removeMod(armor, ArmorModHandler.kevlar);
            } else {
                ArmorModHandler.applyMod(armor, mod);
            }
        }

        private static String percentLine(String label, float modifier) {
            int percent = Math.abs(Math.round((1.0F - modifier) * 100.0F));
            return (modifier < 1.0F ? "-" : "+") + percent + "% " + label;
        }
    }

    private static ChatFormatting blink(ChatFormatting first, ChatFormatting second) {
        return System.currentTimeMillis() % 1000L < 500L ? first : second;
    }

    private static Component installedLine(ItemStack stack, ChatFormatting color, String suffix) {
        return Component.literal("  ")
                .append(stack.getHoverName())
                .append(Component.literal(suffix))
                .withStyle(color);
    }

    private static Component noIndentInstalledLine(ItemStack stack, ChatFormatting color, String suffix) {
        return stack.getHoverName().copy()
                .append(Component.literal(suffix))
                .withStyle(color);
    }

    private ArmorModItems() {
    }
}
