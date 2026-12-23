package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.armor.FsbPoweredArmor;
import com.hbm.ntm.damage.DamageResistanceHandler;
import com.hbm.ntm.item.FsbFueledArmorItem;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Real Player fall/hurt entry points; equipment has no tick-applied potion effects. */
@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArmorFallGameTests {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };
    private static final String[] SUFFIXES = {"boots", "legs", "plate", "helmet"};

    private ArmorFallGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorFall")
    public static void armorRpaResistanceUsesCurrentSourceValues(GameTestHelper helper) {
        Player player = suitedPlayer(helper, "rpa");
        var fall = player.damageSources().fall();
        close(0F, DamageResistanceHandler.calculateDamage(player, fall, 100F), "RPA keeps fall immunity");
        close(12.5F, DamageResistanceHandler.calculateDamage(player,
                player.damageSources().arrow(new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), 0, 0, 0), null),
                100F), "RPA physical DT50/DR75% from current legacy source");
        close(2.5F, DamageResistanceHandler.calculateDamage(player, player.damageSources().inFire(), 50F),
                "RPA fire DT25/DR90%");
        var laser = com.hbm.ntm.radiation.ModDamageSources.source(helper.getLevel(),
                com.hbm.ntm.radiation.ModDamageSources.LASER);
        close(2F, DamageResistanceHandler.calculateDamage(player, laser, 40F), "RPA energy DT30/DR80%");
        close(11F, DamageResistanceHandler.calculateDamage(player, player.damageSources().drown(), 35F),
                "RPA other DT15/DR45% applies through HBM all-damage compatibility");
        for (EquipmentSlot slot : SLOTS) {
            player.getAttributes().addTransientAttributeModifiers(player.getItemBySlot(slot).getAttributeModifiers(slot));
        }
        var arrow = new net.minecraft.world.damagesource.DamageSource(helper.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(net.minecraft.world.damagesource.DamageTypes.ARROW));
        player.hurt(arrow, 100F);
        close(11.5F, player.getHealth(), "native hurt applies vanilla armor then current RPA resistance exactly once");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorFall")
    public static void armorHevFallThresholdAndWearUseNativeLanding(GameTestHelper helper) {
        Player safe = suitedPlayer(helper, "hev");
        long[] charge = energy(safe);
        land(safe, 13F);
        close(20F, safe.getHealth(), "ten points of fall damage are fully absorbed");
        sameEnergy(charge, safe, "fully absorbed landing has no ordinary armor wear");

        Player damaged = suitedPlayer(helper, "hev");
        close(1F, DamageResistanceHandler.calculateDamage(damaged, damaged.damageSources().fall(), 11F),
                "HEV's source-backed fall threshold is ten damage points");
        charge = energy(damaged);
        land(damaged, 14F);
        close(20F - baseArmor(1F, 20), damaged.getHealth(),
                "the residual point receives the recorded HBM bypass-armor protection once");
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = damaged.getItemBySlot(SLOTS[i]);
            FsbPoweredArmor armor = (FsbPoweredArmor) stack.getItem();
            check(armor.getCharge(stack) == charge[i] - armor.getConsumption(stack),
                    "a residual landing consumes exactly one wear point at " + SLOTS[i]);
        }

        Player direct = suitedPlayer(helper, "hev");
        direct.hurt(direct.damageSources().fall(), 11F);
        close(damaged.getHealth(), direct.getHealth(), "direct fall hurt and physical landing share protection");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorFall")
    public static void armorHevFallRequiresAllPiecesButKeepsUnpoweredResistance(GameTestHelper helper) {
        for (EquipmentSlot missing : SLOTS) {
            Player player = suitedPlayer(helper, "hev");
            player.setItemSlot(missing, ItemStack.EMPTY);
            close(10F, DamageResistanceHandler.calculateDamage(player, player.damageSources().fall(), 10F),
                    "a missing " + missing + " disables the registered full-set threshold");
            land(player, 13F);
            int defense = 0;
            for (EquipmentSlot slot : SLOTS) {
                if (player.getItemBySlot(slot).getItem() instanceof ArmorItem armor) defense += armor.getDefense();
            }
            close(20F - baseArmor(10F, defense), player.getHealth(),
                    "incomplete HEV keeps only the equipped pieces' basic armor");
        }
        Player empty = suitedPlayer(helper, "hev");
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = empty.getItemBySlot(slot);
            ((FsbPoweredArmor) stack.getItem()).setCharge(stack, 0L);
        }
        land(empty, 13F);
        close(20F, empty.getHealth(), "legacy registered DT remains active without FSB charge");
        sameEnergy(new long[4], empty, "empty charge cannot become negative or refill on a fall");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorFall")
    public static void armorFallResistanceSetsUseActualLanding(GameTestHelper helper) {
        for (String id : List.of("t51", "ajr", "ajro", "rpa", "ncrpa", "bj", "bismuth", "fau")) {
            Player player = suitedPlayer(helper, id);
            long[] before = energy(player);
            land(player, 103F);
            close(20F, player.getHealth(), id + " retains full fall resistance");
            sameEnergy(before, player, id + " does not wear after full immunity");
        }
        Player jetpack = suitedPlayer(helper, "bj");
        jetpack.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.legacyItem("bj_plate_jetpack").get()));
        long[] before = energy(jetpack);
        land(jetpack, 103F);
        close(20F, jetpack.getHealth(), "BJ jetpack chest uses the registered alternate armor set");
        sameEnergy(before, jetpack, "BJ jetpack immune landing has no wear");

        // Values are independently copied from the 1.7.10 default fall registrations.
        String[] partialSets = {"steamsuit", "envsuit", "taurun", "trenchmaster"};
        float[] residuals = {4.5F, 1.5F, 3.5F, .5F};
        for (int i = 0; i < partialSets.length; i++) {
            Player player = suitedPlayer(helper, partialSets[i]);
            if (partialSets[i].equals("trenchmaster")) {
                // Its independent one-in-three dodge precedes DT/DR. Select a real hit
                // deterministically so this assertion measures the fall resistance.
                long seed = 0L;
                do {
                    player.getRandom().setSeed(seed++);
                } while (player.getRandom().nextInt(3) == 0);
                player.getRandom().setSeed(seed - 1L);
            }
            land(player, 14F);
            close(20F - baseArmor(residuals[i], 20), player.getHealth(),
                    partialSets[i] + " uses its own exact fall DT/DR instead of a physical/other fallback");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorFall")
    public static void armorHevFallComposesWithFeatherFallingAbsorptionAndShield(GameTestHelper helper) {
        Player enchanted = suitedPlayer(helper, "hev");
        enchanted.getItemBySlot(EquipmentSlot.FEET).enchant(Enchantments.FALL_PROTECTION, 4);
        long[] before = energy(enchanted);
        land(enchanted, 14F);
        close(20F, enchanted.getHealth(), "Feather Falling reduces the input before HEV's final threshold");
        sameEnergy(before, enchanted, "enchanted full absorption does not consume charge");

        Player absorbed = suitedPlayer(helper, "hev");
        absorbed.setAbsorptionAmount(2F);
        before = energy(absorbed);
        land(absorbed, 14F);
        close(20F, absorbed.getHealth(), "vanilla absorption precedes the recorded final armor settlement");
        close(0F, absorbed.getAbsorptionAmount(), "vanilla absorption is still consumed normally");
        sameEnergy(before, absorbed, "absorption plus threshold has no ordinary wear");

        Player shielded = suitedPlayer(helper, "hev");
        HbmPlayerProperties.setShield(shielded, 2F);
        before = energy(shielded);
        land(shielded, 15F);
        close(20F, shielded.getHealth(), "HBM shield and threshold absorb twelve points together");
        close(0F, HbmPlayerProperties.getShield(shielded), "HBM shield consumes exactly two points");
        sameEnergy(before, shielded, "shield plus threshold has no ordinary wear");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorFall")
    public static void armorFallKeepsPiercingKillAndVanillaBoundaries(GameTestHelper helper) {
        Player pierced = suitedPlayer(helper, "hev");
        var previous = DamageResistanceHandler.capturePiercing();
        try {
            DamageResistanceHandler.setup(10F, 1F);
            land(pierced, 13F);
            close(10F, pierced.getHealth(), "full threshold and basic-armor penetration still pass through HEV");
        } finally {
            DamageResistanceHandler.restorePiercing(previous);
        }
        Player killed = suitedPlayer(helper, "hev");
        HbmPlayerProperties.setShield(killed, 100F);
        long[] before = energy(killed);
        ItemStack[] killedArmor = java.util.Arrays.stream(SLOTS).map(killed::getItemBySlot).toArray(ItemStack[]::new);
        killed.hurt(killed.damageSources().genericKill(), Float.MAX_VALUE);
        check(killed.isDeadOrDying(), "generic kill is never intercepted by HEV");
        close(100F, HbmPlayerProperties.getShield(killed), "kill leaves the shield untouched");
        for (int i = 0; i < killedArmor.length; i++) {
            ItemStack stack = killedArmor[i];
            check(((FsbPoweredArmor) stack.getItem()).getCharge(stack) == before[i],
                    "kill has no ordinary armor wear at " + SLOTS[i]);
        }

        Player vanilla = nativePlayer(helper);
        vanilla.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        land(vanilla, 13F);
        close(10F, vanilla.getHealth(), "vanilla armor gains no HBM fall protection");
        check(vanilla.getItemBySlot(EquipmentSlot.FEET).getDamageValue() == 0,
                "ordinary fall damage does not wear vanilla boots");
        helper.succeed();
    }

    private static Player nativePlayer(GameTestHelper helper) {
        // FakePlayer is permanently invulnerable; detached native Players exercise real damage.
        return new Player(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), 0F,
                new GameProfile(UUID.randomUUID(), "armor_fall")) {
            @Override public boolean isSpectator() { return false; }
            @Override public boolean isCreative() { return false; }
        };
    }

    private static Player suitedPlayer(GameTestHelper helper, String prefix) {
        Player player = nativePlayer(helper);
        for (int i = 0; i < SLOTS.length; i++) {
            player.setItemSlot(SLOTS[i], new ItemStack(ModItems.legacyItem(prefix + "_" + SUFFIXES[i]).get()));
        }
        return player;
    }

    private static void land(Player player, float distance) {
        player.causeFallDamage(distance, 1F, player.damageSources().fall());
    }

    private static float baseArmor(float amount, int defense) {
        return CombatRules.getDamageAfterAbsorb(amount, defense, 0F);
    }

    private static long[] energy(Player player) {
        long[] result = new long[SLOTS.length];
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = player.getItemBySlot(SLOTS[i]);
            if (stack.getItem() instanceof FsbPoweredArmor powered) result[i] = powered.getCharge(stack);
            else if (stack.getItem() instanceof FsbFueledArmorItem fueled) result[i] = fueled.getFill(stack);
            else result[i] = -stack.getDamageValue();
        }
        return result;
    }

    private static void sameEnergy(long[] expected, Player player, String message) {
        long[] actual = energy(player);
        for (int i = 0; i < SLOTS.length; i++) check(expected[i] == actual[i], message + " at " + SLOTS[i]);
    }

    private static void close(float expected, float actual, String message) {
        check(Math.abs(expected - actual) < .00001F, message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
