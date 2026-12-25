package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.armor.ArmorModEvents;
import com.hbm.ntm.armor.ArmorModHandler;
import com.hbm.ntm.armor.jetpack.JetpackMode;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JetpackLandingGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorRuntime")
    public static void jetpackHoverDescentUsesAcceptedMovement(GameTestHelper helper) {
        for (JetpackMode mode : new JetpackMode[] {JetpackMode.TILT_HOVER, JetpackMode.STABILIZER_HOVER}) {
            for (boolean installed : new boolean[] {false, true}) {
                LandingPlayer player = player(helper, mode, installed);
                try {
                    // The normal sneak-descent limit, followed by vanilla gravity/drag.
                    double step = (-0.3 - 0.08) * 0.98;
                    for (int i = 0; i < 45; i++) {
                        player.tickCount++;
                        player.setDeltaMovement(0, -2, 0); // deliberately different server motion
                        ArmorModEvents.onLivingTick(new LivingEvent.LivingTickEvent(player));
                        descend(player, step);
                        check(player.fallDistance < 0.4F, "controlled descent must not accumulate at " + mode);
                    }
                    player.doCheckFallDamage(0, -0.01, 0, true);
                    check(player.landingDistance > 0 && player.landingDistance < 3,
                            "native landing receives a harmless distance after >16 blocks of slow descent");
                } finally {
                    HbmPlayerProperties.clearRuntime(player);
                    HbmPlayerProperties.clearKeyStates(player);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorRuntime")
    public static void jetpackFastLandingCannotUseClippedOrIdleMovement(GameTestHelper helper) {
        LandingPlayer player = player(helper, JetpackMode.TILT_HOVER, false);
        try {
            for (int i = 0; i < 6; i++) {
                // Virtual server motion must not erase a real fast fall.
                player.setDeltaMovement(0, 0, 0);
                ArmorModEvents.onLivingTick(new LivingEvent.LivingTickEvent(player));
                descend(player, -1.5);
                player.doCheckFallDamage(0, 0, 0, false); // rotation-only/idle packet
            }
            check(player.fallDistance >= 9, "fast descent keeps its fall distance despite server hover motion");
            player.doCheckFallDamage(0, -0.01, 0, true);
            check(player.landingDistance >= 9, "a short clipped landing step must not erase a fast fall");
        } finally {
            HbmPlayerProperties.clearRuntime(player);
            HbmPlayerProperties.clearKeyStates(player);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "armorRuntime")
    public static void jetpackHoverLandingKeepsFuelToggleAndEquipmentBoundaries(GameTestHelper helper) {
        for (int boundary = 0; boundary < 5; boundary++) {
            LandingPlayer player = player(helper, JetpackMode.STABILIZER_HOVER, false);
            try {
                ItemStack pack = player.getItemBySlot(EquipmentSlot.CHEST);
                switch (boundary) {
                    case 0 -> pack.getOrCreateTag().putInt("fuel", 0);
                    case 1 -> ModularJetpackItem.setThrottle(pack, 0);
                    case 2 -> HbmPlayerProperties.setBackpackEnabled(player, false);
                    case 3 -> player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    case 4 -> pack.getOrCreateTag().putInt("mode", JetpackMode.STABILIZER.ordinal());
                    default -> throw new AssertionError();
                }
                for (int i = 0; i < 30; i++) descend(player, -0.3);
                check(player.fallDistance > 8.9F, "inactive/unsupported hover retains normal falling: " + boundary);
                player.doCheckFallDamage(0, -0.01, 0, true);
                check(player.landingDistance > 8.9F, "normal landing is preserved: " + boundary);
            } finally {
                HbmPlayerProperties.clearRuntime(player);
                HbmPlayerProperties.clearKeyStates(player);
            }
        }
        helper.succeed();
    }

    private static LandingPlayer player(GameTestHelper helper, JetpackMode mode, boolean installed) {
        LandingPlayer player = new LandingPlayer(helper.getLevel());
        BlockPos origin = helper.absolutePos(new BlockPos(1, 2, 1));
        player.setPos(origin.getX() + 0.5, origin.getY() + 30, origin.getZ() + 0.5);
        player.setOnGround(false);
        player.setShiftKeyDown(true);
        ItemStack pack = new ItemStack(ModItems.JETPACK_MODULAR.get());
        pack.getOrCreateTag().putBoolean("p1", true); // kerosene tank
        pack.getOrCreateTag().putBoolean("p4", true); // twin engines
        pack.getOrCreateTag().putBoolean("p6", true); // stabilizer
        pack.getOrCreateTag().putInt("mode", mode.ordinal());
        pack.getOrCreateTag().putInt("fuel", 1_000_000);
        ItemStack chest = installed ? new ItemStack(Items.IRON_CHESTPLATE) : pack;
        if (installed) ArmorModHandler.applyMod(chest, pack);
        player.setItemSlot(EquipmentSlot.CHEST, chest);
        HbmPlayerProperties.setBackpackEnabled(player, true);
        return player;
    }

    private static void descend(LandingPlayer player, double y) {
        player.setPos(player.getX(), player.getY() + y, player.getZ());
        player.doCheckFallDamage(0, y, 0, false);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new GameTestAssertException(message);
    }

    private static final class LandingPlayer extends FakePlayer {
        private float landingDistance = -1;

        private LandingPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "jetpack_landing"));
        }

        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
            // FakePlayer is invulnerable. Capture the actual distance passed by
            // vanilla Block.fallOn rather than claiming to verify its health.
            landingDistance = distance;
            return super.causeFallDamage(distance, multiplier, source);
        }
    }
}
