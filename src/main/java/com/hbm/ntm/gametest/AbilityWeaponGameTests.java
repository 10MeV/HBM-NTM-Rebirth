package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.ability.WeaponAbilities;
import com.hbm.ntm.ability.WeaponHitContext;
import com.hbm.ntm.item.HbmAbilitySwordItem;
import com.hbm.ntm.item.HbmPoweredAbilitySwordItem;
import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.registry.ModEffects;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source-backed regressions for the existing weapon-ability runtime. */
@PrefixGameTestTemplate(false)
public final class AbilityWeaponGameTests {
    private AbilityWeaponGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityWeaponEffects")
    public static void weaponAbilitiesPreserveEveryEffectLevelAndLivingGate(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AbilityEffects"));
        var victim = EntityType.COW.create(level);
        victim.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0D);
        try {
            check(WeaponAbilities.ABILITIES.length == 9 && WeaponAbilities.NONE.sortOrder() == 200,
                    "all source weapon abilities are represented");
            for (int index = 0; index < WeaponAbilities.RADIATION.levels(); index++) {
                com.hbm.ntm.radiation.RadiationData.setRadiation(victim, 0);
                WeaponAbilities.RADIATION.onHit(index, new WeaponHitContext(level, player, victim, ItemStack.EMPTY));
                check(com.hbm.ntm.radiation.RadiationData.getRadiation(victim) == new float[] {15, 50, 500}[index],
                        "all source radiation levels use existing CREATIVE contamination");
            }
            for (int index = 0; index < WeaponAbilities.PHOSPHORUS.levels(); index++) {
                victim.removeAllEffects();
                WeaponAbilities.PHOSPHORUS.onHit(index, new WeaponHitContext(level, player, victim, ItemStack.EMPTY));
                var effect = victim.getEffect(ModEffects.PHOSPHORUS.get());
                check(effect != null && effect.getDuration() == new int[] {1200, 1800}[index]
                        && effect.getAmplifier() == 4, "phosphorus must be the original removable amplifier4 potion");
                check(HbmLivingProperties.getPhosphorus(victim) == 0, "weapon phosphorus cannot use flamethrower temperature damage");
                victim.removeAllEffects();
                check(!victim.hasEffect(ModEffects.PHOSPHORUS.get()), "ordinary effect removal clears weapon phosphorus");
            }
            for (int index = 0; index < WeaponAbilities.STUN.levels(); index++) {
                victim.removeAllEffects();
                WeaponAbilities.STUN.onHit(index, new WeaponHitContext(level, player, victim, ItemStack.EMPTY));
                for (var effect : new net.minecraft.world.effect.MobEffect[] {MobEffects.MOVEMENT_SLOWDOWN, MobEffects.WEAKNESS}) {
                    var instance = victim.getEffect(effect);
                    check(instance != null && instance.getDuration() == new int[] {40, 60, 100, 200, 300}[index]
                            && instance.getAmplifier() == 4, "stun levels and amplifier");
                }
            }
            for (int index = 0; index < WeaponAbilities.VAMPIRE.levels(); index++) {
                float amount = new float[] {2, 3, 5, 10, 50}[index];
                victim.setHealth(20); player.setHealth(1);
                WeaponAbilities.VAMPIRE.onHit(index, new WeaponHitContext(level, player, victim, ItemStack.EMPTY));
                check(victim.getHealth() == Math.max(0, 20 - amount) && player.getHealth() == Math.min(20, 1 + amount),
                        "vampire directly removes full source amount and heals full amount: level=" + index
                                + " victim=" + victim.getHealth() + " player=" + player.getHealth());
            }
            for (int index = 0; index < WeaponAbilities.FIRE.levels(); index++) {
                victim.clearFire();
                WeaponAbilities.FIRE.onHit(index, new WeaponHitContext(level, player, victim, ItemStack.EMPTY));
                check(victim.getRemainingFireTicks() == new int[] {100, 200}[index], "fire duration");
            }
            float beforeDeadHit = player.getHealth();
            victim.setHealth(0);
            WeaponAbilities.VAMPIRE.onHit(4, new WeaponHitContext(level, player, victim, ItemStack.EMPTY));
            check(player.getHealth() == beforeDeadHit, "vampire cannot drain an already dead victim");
            var item = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(Items.DIAMOND));
            item.clearFire();
            WeaponAbilities.FIRE.onHit(1, new WeaponHitContext(level, player, item, ItemStack.EMPTY));
            check(item.getRemainingFireTicks() <= 0, "fire rejects nonliving entities");
            item.discard();
        } finally { victim.discard(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityWeaponConsumption")
    public static void poweredSwordKeepsSourceHitMiningCreativeAndUnbreakingCosts(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AbilityEnergy"));
        var victim = EntityType.COW.create(level);
        var sword = (HbmPoweredAbilitySwordItem) ModItems.ELEC_SWORD.get();
        try {
            for (boolean creative : new boolean[] {false, true}) for (boolean unbreakable : new boolean[] {false, true}) {
                ItemStack stack = new ItemStack(sword);
                sword.setCharge(stack, 1000);
                player.getAbilities().instabuild = creative;
                stack.getOrCreateTag().putBoolean("Unbreakable", unbreakable);
                sword.hurtEnemy(stack, victim, player);
                check(sword.getCharge(stack) == (creative || unbreakable ? 1000 : 900), "source hit cost and exemptions");
                sword.mineBlock(stack, level, Blocks.STONE.defaultBlockState(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO), player);
                check(sword.getCharge(stack) == (creative || unbreakable ? 1000 : 700), "sword mining consumes two source durability points");
                sword.mineBlock(stack, level, Blocks.AIR.defaultBlockState(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO), player);
                check(sword.getCharge(stack) == (creative || unbreakable ? 1000 : 700), "zero hardness has no cost");
                check(stack.getDamageValue() == 0 && stack.getCount() == 1, "energy does not accumulate Damage or break sword");
            }
            player.getAbilities().instabuild = false;
            for (int seed = 0; seed < 32; seed++) {
                ItemStack stack = new ItemStack(sword); sword.setCharge(stack, 1000);
                stack.enchant(Enchantments.UNBREAKING, 3);
                player.getRandom().setSeed(seed);
                var expected = RandomSource.create(seed);
                int points = expected.nextInt(4) == 0 ? 1 : 0;
                sword.hurtEnemy(stack, victim, player);
                points += expected.nextInt(4) == 0 ? 1 : 0;
                points += expected.nextInt(4) == 0 ? 1 : 0;
                sword.mineBlock(stack, level, Blocks.STONE.defaultBlockState(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO), player);
                check(sword.getCharge(stack) == 1000 - points * 100L, "exact unbreaking draws and cost");
                check(player.getRandom().nextLong() == expected.nextLong(), "exact unbreaking caller random continuation");
            }
            ItemStack fresh = new ItemStack(sword);
            check(sword.isEnchantable(fresh) && sword.canApplyAtEnchantingTable(fresh, Enchantments.UNBREAKING),
                    "electric sword retains original enchanting eligibility");
            fresh.setTag(null);
            check(sword.chargeBattery(fresh, 7) == 7 && sword.getCharge(fresh) == 7,
                    "first explicit charge writes supplied amount without implicitly initializing full charge");
            sword.setCharge(fresh, 0); victim.removeAllEffects();
            sword.hurtEnemy(fresh, victim, player);
            check(!victim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "empty sword does not dispatch weapon ability");
            sword.setCharge(fresh, 100); sword.hurtEnemy(fresh, victim, player);
            check(victim.getEffect(MobEffects.MOVEMENT_SLOWDOWN).getDuration() == 100 && sword.getCharge(fresh) == 0,
                    "last exact charge dispatches before consumption");
        } finally { victim.discard(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityWeaponIntegration")
    public static void abilitySwordsKeepRegistrationAndCrucibleExhaustionContracts(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AbilitySword"));
        var victim = EntityType.COW.create(level);
        try {
            var desh = (HbmAbilitySwordItem) ModItems.DESH_SWORD.get();
            check(desh.legacyAttackDamage() == 12.5F && desh.legacyMovementModifier() == 0, "source desh sword has no movement penalty");
            var steel = (HbmAbilitySwordItem) ModItems.STEEL_SWORD.get();
            ItemStack ordinary = new ItemStack(steel);
            steel.hurtEnemy(ordinary, victim, player);
            check(ordinary.getDamageValue() == 1, "ordinary sword hit costs one durability");
            for (var item : new net.minecraft.world.item.Item[] {ModItems.BOTTLE_OPENER.get(), ModItems.WOOD_GAVEL.get(),
                    ModItems.LEAD_GAVEL.get(), ModItems.STOPSIGN.get(), ModItems.SOPSIGN.get(), ModItems.CHERNOBYLSIGN.get(),
                    ModItems.WRENCH_FLIPPED.get()}) {
                ItemStack special = new ItemStack(item);
                check(!item.hurtEnemy(special, victim, player) && special.getDamageValue() == 0,
                        "WeaponSpecial source returns false and does not inherit sword consumption: " + item);
            }
            ItemStack stack = new ItemStack(ModItems.CRUCIBLE.get());
            var crucible = stack.getItem();
            for (int hit = 0; hit < 3; hit++) crucible.hurtEnemy(stack, victim, player);
            check(!stack.isEmpty() && stack.getDamageValue() == 3, "third use retains depleted crucible");
            check(stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE).isEmpty()
                    && stack.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.MOVEMENT_SPEED).isEmpty(),
                    "depleted crucible removes original damage and movement attributes");
            var exempt = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DifferentProfile")) {
                @Override public Component getDisplayName() { return Component.literal("Tankish"); }
            };
            try {
                ItemStack special = new ItemStack(ModItems.CRUCIBLE.get());
                crucible.hurtEnemy(special, victim, exempt);
                check(special.getDamageValue() == 0, "source display-name exemption precedes ordinary sword consumption");
            } finally { exempt.discard(); }
        } finally { victim.discard(); player.discard(); }
        helper.succeed();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityToolConsumption")
    public static void abilityToolsKeepSourceHitMiningAndEnergyDurabilityCosts(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AbilityToolCost"));
        var victim = EntityType.COW.create(level);
        var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        try {
            ItemStack plain = new ItemStack(ModItems.STEEL_PICKAXE.get());
            plain.getItem().hurtEnemy(plain, victim, player);
            check(plain.getDamageValue() == 1, "source ordinary ability tool hit costs one durability, not DiggerItem two");
            for (var item : new net.minecraft.world.item.Item[] {ModItems.ELEC_PICKAXE.get(), ModItems.ELEC_AXE.get(),
                    ModItems.CHAINSAW.get()}) {
                var tool = (com.hbm.ntm.item.HbmAbilityToolItem) item;
                var powered = item instanceof com.hbm.ntm.item.HbmPoweredAbilityToolItem battery ? battery : null;
                var fueled = item instanceof com.hbm.ntm.item.HbmFueledAbilityToolItem tank ? tank : null;
                for (boolean creative : new boolean[] {false, true}) for (boolean unbreakable : new boolean[] {false, true}) {
                    player.getAbilities().instabuild = creative;
                    ItemStack stack = new ItemStack(item);
                    if (powered != null) powered.setCharge(stack, 1000); else fueled.setFill(stack, 1000);
                    stack.getOrCreateTag().putBoolean("Unbreakable", unbreakable);
                    int cost = creative || unbreakable ? 0 : 1;
                    long unit = powered != null ? 100 : 1;
                    tool.hurtEnemy(stack, victim, player);
                    check(toolEnergy(stack) == 1000 - unit * cost, "tool hit cost/exemptions: " + item);
                    tool.mineBlock(stack, level, Blocks.STONE.defaultBlockState(), pos, player);
                    check(toolEnergy(stack) == 1000 - unit * cost * 2, "tool mining costs one point: " + item);
                    tool.mineBlock(stack, level, Blocks.AIR.defaultBlockState(), pos, player);
                    check(toolEnergy(stack) == 1000 - unit * cost * 2, "zero-hardness mining is free: " + item);
                    check(stack.getCount() == 1 && stack.getDamageValue() == 0, "energy tools retain zero Damage and do not break");
                }
                player.getAbilities().instabuild = false;
                for (int seed = 0; seed < 32; seed++) {
                    ItemStack stack = new ItemStack(item);
                    if (powered != null) powered.setCharge(stack, 1000); else fueled.setFill(stack, 1000);
                    stack.enchant(Enchantments.UNBREAKING, 3);
                    player.getRandom().setSeed(seed);
                    var expected = RandomSource.create(seed);
                    int cost = expected.nextInt(4) == 0 ? 1 : 0;
                    tool.hurtEnemy(stack, victim, player);
                    cost += expected.nextInt(4) == 0 ? 1 : 0;
                    tool.mineBlock(stack, level, Blocks.STONE.defaultBlockState(), pos, player);
                    check(toolEnergy(stack) == 1000 - cost * (powered != null ? 100L : 1L),
                            "source per-point Unbreaking for powered/fueled hit and mining: " + item);
                    check(player.getRandom().nextLong() == expected.nextLong(), "tool uses exactly original caller random draws");
                }
                ItemStack stack = new ItemStack(item);
                if (powered != null) powered.setCharge(stack, 50); else fueled.setFill(stack, 0);
                check(!tool.canOperate(stack), "insufficient source charge cannot operate");
                tool.mineBlock(stack, level, Blocks.STONE.defaultBlockState(), pos, player);
                check(toolEnergy(stack) == 0, "fallback mining consumes final partial resource and clamps to zero");
                tool.hurtEnemy(stack, victim, player);
                check(toolEnergy(stack) == 0 && stack.getCount() == 1, "empty tool hit stays empty and cannot destroy energy tool");
                check(tool.isEnchantable(stack) && tool.canApplyAtEnchantingTable(stack, Enchantments.UNBREAKING),
                        "original energy/fuel enchanting eligibility remains available");
            }
        } finally { victim.discard(); player.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "abilityToolEnergyInitialization")
    public static void abilityToolEnergyInitializationPreservesWholeTagAbsenceContract(GameTestHelper helper) {
        for (var item : new net.minecraft.world.item.Item[] {ModItems.ELEC_PICKAXE.get(), ModItems.ELEC_AXE.get()}) {
            var powered = (com.hbm.ntm.item.HbmPoweredAbilityToolItem) item;
            ItemStack fresh = new ItemStack(item); fresh.setTag(null);
            check(powered.peekCharge(fresh) == 500000 && !fresh.hasTag(), "peek keeps absent-tag full default without creating NBT");
            check(powered.chargeBattery(fresh, 13) == 13 && powered.getCharge(fresh) == 13,
                    "first explicit charge stores exactly supplied value");
            fresh.setTag(null);
            check(powered.getCharge(fresh) == 500000, "ordinary first charge query initializes full source charge");
            fresh.setTag(null);
            var configuration = new com.hbm.ntm.ability.ToolAbilityConfiguration();
            configuration.presets().add(new com.hbm.ntm.ability.ToolPreset(com.hbm.ntm.ability.ToolAreaAbilities.NONE, 0,
                    com.hbm.ntm.ability.ToolHarvestAbilities.NONE, 0));
            powered.setConfiguration(fresh, configuration);
            check(fresh.hasTag() && powered.getCharge(fresh) == 0, "configuration-only NBT does not implicitly supply missing charge");
        }
        var fueled = (com.hbm.ntm.item.HbmFueledAbilityToolItem) ModItems.CHAINSAW.get();
        ItemStack stack = new ItemStack(fueled); stack.setTag(null);
        check(fueled.getFill(stack) == 5000, "whole absent NBT initializes full original fuel");
        stack.setTag(null);
        var configuration = new com.hbm.ntm.ability.ToolAbilityConfiguration();
        configuration.presets().add(new com.hbm.ntm.ability.ToolPreset(com.hbm.ntm.ability.ToolAreaAbilities.NONE, 0,
                com.hbm.ntm.ability.ToolHarvestAbilities.NONE, 0));
        fueled.setConfiguration(stack, configuration);
        check(stack.hasTag() && fueled.getFill(stack) == 0 && !fueled.canOperate(stack),
                "configuration-only NBT keeps source missing-fuel zero instead of granting full tank");
        check(fueled.tryFill(com.hbm.ntm.fluid.HbmFluids.DIESEL, 300, stack) == 50 && fueled.getFill(stack) == 250,
                "ordinary accepted fuel respects original fill rate after configuration");
        check(fueled.tryFill(com.hbm.ntm.fluid.HbmFluids.WATER, 100, stack) == 100 && fueled.getFill(stack) == 250,
                "rejected fluid leaves source fuel untouched");
        helper.succeed();
    }

    private static long toolEnergy(ItemStack stack) {
        if (stack.getItem() instanceof com.hbm.ntm.item.HbmPoweredAbilityToolItem powered) return powered.getCharge(stack);
        return ((com.hbm.ntm.item.HbmFueledAbilityToolItem) stack.getItem()).getFill(stack);
    }
}
