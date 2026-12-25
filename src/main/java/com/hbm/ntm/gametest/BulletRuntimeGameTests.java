package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.bullet.BulletBehaviorTag;
import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.BulletLaunchUtil;
import com.hbm.ntm.bullet.BulletProjectileTickUtil;
import com.hbm.ntm.bullet.BulletRicochetUtil;
import com.hbm.ntm.bullet.BulletRuntimeUtil;
import com.hbm.ntm.bullet.BulletSpecialSpawnUtil;
import com.hbm.ntm.bullet.LegacySednaGunConfigs;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.bullet.SednaDamageScaling;
import com.hbm.ntm.bullet.SednaWeaponModEvaluator;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.item.SednaGunItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source contracts for shared NT/MK4 flight and impact handling. */
@PrefixGameTestTemplate(false)
public final class BulletRuntimeGameTests {
    private BulletRuntimeGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void rebalancedGunDamageRoundsPelletsBeforeWearForPlayersAndNpcs(GameTestHelper helper)
            throws Exception {
        record Shot(String owner, String ammo, int count, float damage) {}
        var cases = new Shot[] {
                new Shot("gun_double_barrel", "g10", 10, 5),
                new Shot("gun_double_barrel_sacred_dragon", "g10", 10, 7),
                new Shot("gun_double_barrel", "g10_du", 10, 12),
                new Shot("gun_autoshotgun_heretic", "g10_explosive", 10, 38),
                new Shot("gun_spas12", "g12", 8, 6),
                new Shot("gun_spas12", "g12_bp", 8, 5),
                new Shot("gun_pepperbox", "shot", 6, 2),
                new Shot("gun_flamer_topaz", "flame_topaz_diesel", 2, 2),
                new Shot("gun_light_revolver_atlas", "m357_sp", 1, 12.5F),
                new Shot("gun_laser_pistol_pew_pew", "energy_las", 1, 40),
                new Shot("gun_m2", "bmg50_sp", 1, 40),
                new Shot("gun_m2", "bmg50_fmj", 1, 32),
                new Shot("gun_m2", "bmg50_jhp", 1, 60),
                new Shot("gun_m2", "bmg50_ap", 1, 50),
                new Shot("gun_m2", "bmg50_du", 1, 60),
                new Shot("gun_m2", "bmg50_he", 1, 70)
        };
        var shooter = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        for (var shot : cases) {
            var stack = legacyItem(shot.owner());
            var gun = (SednaGunItem) stack.getItem();
            var config = LegacySednaRuntimeBulletConfigs.byName(shot.ammo()).orElseThrow();
            var tag = stack.getOrCreateTag();
            tag.putString("magtype0", shot.ammo());
            tag.putInt("magcount0", 2);
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
            for (boolean npc : new boolean[] {true, false}) {
                var before = projectileIds(helper);
                try {
                    if (npc) {
                        gunMethod("fireNpcRounds").invoke(gun, shooter, stack, parts, 1, false);
                    } else {
                        tag.putFloat("wear_0", gun.gunConfig().configs().get(0).durability() * 0.875F);
                        gunMethod("fireLimited").invoke(gun, helper.getLevel(), shooter, stack, parts,
                                new SednaGunItem.LoadedRound(config, 1), 1, false);
                    }
                    var spawned = newProjectiles(helper, before);
                    if (spawned.size() != shot.count()) throw new AssertionError("Wrong projectile count for " + shot);
                    if ("gun_m2".equals(shot.owner()) && (tag.getInt("m2FeedStart") != (npc ? 2 : 1)
                            || tag.getInt("magcount0") != (npc ? 1 : 0))) {
                        throw new AssertionError("M2 feed must retain the count before consumption " + tag);
                    }
                    // Heretic uses the no-wear fire handler, even on the player path.
                    float wearFactor = npc || shot.owner().equals("gun_autoshotgun_heretic") ? 1 : 0.75F;
                    for (var bullet : spawned) {
                        assertNear(bullet.overrideDamage, shot.damage() * wearFactor,
                                "Damage per projectile before and after wear for " + shot);
                    }
                } finally {
                    newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void rebalancedCalibersChargeAndDamageModsFollowNewBase(GameTestHelper helper) {
        var owners = new String[] {"gun_henry", "gun_uzi", "gun_uzi_akimbo", "gun_g3", "gun_minigun_dual", "gun_carbine"};
        var modIds = new int[] {300, 312, 313, 361, 352, 351};
        var expected = new float[] {20, 9, 8, 8, 12, 17};
        for (int i = 0; i < owners.length; i++) {
            var config = LegacySednaGunConfigs.byName(owners[i]).orElseThrow();
            var stack = legacyItem(owners[i]);
            for (var mode : config.configs()) {
                int index = mode.configIndex();
                stack.getOrCreateTag().putIntArray("KEY_MOD_LIST_" + index, new int[] {modIds[i]});
                for (var receiver : mode.receivers()) {
                    var actual = SednaWeaponModEvaluator.effectiveReceiver(stack, owners[i], index, receiver);
                    assertNear(actual.baseDamage(), expected[i], "Caliber replacement " + owners[i] + " config " + index);
                }
            }
        }
        var scaling = LegacySednaGunConfigs.GUN_TAU.configs().get(0).receivers().get(0).baseDamage();
        var m2 = legacyItem("gun_m2");
        m2.getOrCreateTag().putIntArray("KEY_MOD_LIST_0", new int[] {SednaWeaponModEvaluator.ID_FERRO_DAMAGE});
        assertNear(SednaWeaponModEvaluator.effectiveReceiver(m2, "gun_m2", 0,
                LegacySednaGunConfigs.GUN_M2.configs().get(0).receivers().get(0)).baseDamage(), 46,
                "M2 damage mod follows its rebalanced base");
        assertNear(SednaDamageScaling.tauChargeDamage(scaling, 2, 1), 20, "Tau minimum charge");
        assertNear(SednaDamageScaling.tauChargeDamage(scaling, 13, 1), 130, "Tau full charge");
        assertNear(SednaDamageScaling.tauChargeDamage(scaling, 13, 0.5F), 65, "Tau worn charge");
        for (var owner : new String[] {"gun_greasegun", "gun_uzi", "gun_uzi_akimbo"}) {
            var config = LegacySednaGunConfigs.byName(owner).orElseThrow();
            var stack = legacyItem(owner);
            for (var mode : config.configs()) {
                int index = mode.configIndex();
                stack.getOrCreateTag().putIntArray("KEY_MOD_LIST_" + index,
                        new int[] {owner.equals("gun_greasegun") ? SednaWeaponModEvaluator.ID_GREASEGUN_CLEAN
                                : SednaWeaponModEvaluator.ID_UZI_SATURN});
                var receiver = mode.receivers().get(0);
                float damage = SednaWeaponModEvaluator.effectiveReceiver(stack, owner, index, receiver).baseDamage();
                assertNear(damage, receiver.baseDamage() * (owner.equals("gun_greasegun") ? 5.0F / 3.0F : 2),
                        "Fixed damage bonus must retain its original proportion");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void rebalancedShredderRoundsSplitChildrenAndPreservesSlugs(GameTestHelper helper) {
        for (boolean slug : new boolean[] {false, true}) {
            var config = slug ? LegacySednaRuntimeBulletConfigs.G12_SHREDDER_SLUG
                    : LegacySednaRuntimeBulletConfigs.G12_SHREDDER;
            var children = BulletSpecialSpawnUtil.collectImpactSpawnRequests(config,
                    helper.getLevel(), null, Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO)),
                    RandomSource.create(42), Direction.UP, 84.0F);
            if (children.size() != (slug ? 1 : 8)) throw new AssertionError("Shredder child count changed");
            for (var child : children) assertNear(child.overrideDamage(), slug ? 84 : 11, "Split child ceiling");
        }
        helper.succeed();
    }


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void sharedTemperatureEffectsDealDamageAndExpireThroughLivingTick(GameTestHelper helper) {
        var level = helper.getLevel();
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        cow.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 4, 1))));
        try {
            for (int kind = 0; kind < 4; kind++) {
                com.hbm.ntm.player.HbmLivingProperties.clearFire(cow);
                com.hbm.ntm.player.HbmLivingProperties.clearPhosphorus(cow);
                com.hbm.ntm.player.HbmLivingProperties.clearBalefire(cow);
                com.hbm.ntm.player.HbmLivingProperties.clearBlackFire(cow);
                switch (kind) {
                    case 0 -> com.hbm.ntm.player.HbmLivingProperties.setFire(cow, 40);
                    case 1 -> com.hbm.ntm.player.HbmLivingProperties.setPhosphorus(cow, 40);
                    case 2 -> com.hbm.ntm.player.HbmLivingProperties.setBalefire(cow, 40);
                    case 3 -> com.hbm.ntm.player.HbmLivingProperties.setBlackFire(cow, 40);
                }
                cow.setHealth(1000);
                for (int tick = 0; tick < 40; tick++) {
                    // Isolate temperature damage from the cow-to-mooshroom radiation transformation.
                    com.hbm.ntm.radiation.RadiationData.setRadiation(cow, 0);
                    cow.tickCount = tick - cow.getId();
                    cow.invulnerableTime = 0;
                    com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                            new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
                }
                float expected = new float[] {2, 5, 10, 40}[kind];
                assertNear(1000 - cow.getHealth(), expected, "actual temperature HP damage " + kind);
                if (com.hbm.ntm.player.HbmLivingProperties.hasTemperatureEffects(cow)) {
                    throw new AssertionError("temperature duration did not expire");
                }
            }
        } finally { cow.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void whitePhosphorusGrenadeAreaIgnitesTargetsAfterTheExplosion(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 4, 2)));
        var grenadeItem = (com.hbm.ntm.item.UniversalGrenadeItem) com.hbm.ntm.registry.ModItems.GRENADE_UNIVERSAL.get();
        var stack = com.hbm.ntm.item.UniversalGrenadeItem.make(
                com.hbm.ntm.item.UniversalGrenadeItem.Shell.FRAG,
                com.hbm.ntm.item.UniversalGrenadeItem.Filling.WP,
                com.hbm.ntm.item.UniversalGrenadeItem.Fuze.S3);
        var thrower = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var grenade = new com.hbm.ntm.entity.projectile.DynamiteStickEntity(level, thrower);
        grenade.setPos(center);
        grenade.setItem(stack);
        var fires = new java.util.ArrayList<com.hbm.ntm.entity.effect.FireLingeringEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && event.getEntity()
                    instanceof com.hbm.ntm.entity.effect.FireLingeringEntity fire) fires.add(fire);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.setNoAi(true); cow.setNoGravity(true);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        try {
            grenadeItem.explode(grenade, thrower, level, center.x, center.y, center.z, stack);
            if (fires.size() != 1) throw new AssertionError("WP grenade did not spawn one fire area");
            var fire = fires.get(0);
            cow.setPos(center.add(1, 0, 0));
            level.addFreshEntity(cow);
            fire.tick();
            if (com.hbm.ntm.player.HbmLivingProperties.getFire(cow) != 300)
                throw new AssertionError("post-explosion entrant missed shared WP area");
            if (com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != 0)
                throw new AssertionError("source WP area uses fire300, not phosphorus");
            cow.setPos(center.add(20, 0, 0));
            cow.setHealth(1000);
            for (int tick = 0; tick < 80; tick++) {
                cow.tickCount = tick - cow.getId();
                cow.invulnerableTime = 0;
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                        new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
            }
            assertNear(1000 - cow.getHealth(), 4, "WP area burn persists after leaving");
        } finally {
            fires.forEach(net.minecraft.world.entity.Entity::discard);
            cow.discard(); grenade.discard();
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);
        }
        helper.succeed();
    }


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void artilleryWhitePhosphorusUsesUncurablePotionForBothPayloadFamilies(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var center = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 5, 1)));
        var source = new com.hbm.ntm.entity.projectile.ArtilleryShellEntity(level);
        source.setPos(center);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000); cow.setNoAi(true); cow.setNoGravity(true);
        cow.setPos(center.add(5, 0, 0));
        level.addFreshEntity(cow);
        var payloads = java.util.List.of(
                com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_ARTY_PHOSPHORUS,
                com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_HIMARS_STANDARD_WP,
                com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_ARTY_PHOSPHORUS_MULTI);
        java.util.function.Consumer<net.minecraftforge.event.entity.living.LivingHurtEvent> noBlast = event -> {
            if (event.getEntity() == cow) event.setCanceled(true);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(noBlast);
        try {
            for (var payload : payloads) {
                cow.removeAllEffects(); cow.clearFire();
                com.hbm.ntm.player.HbmLivingProperties.clearPhosphorus(cow);
                // Exercise the same public impact executor used by shell and rocket entities.
                if (payload == com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.AMMO_ARTY_PHOSPHORUS_MULTI) {
                    source.setType(com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.artyShells().indexOf(payload));
                    var impact = source.getClass().getDeclaredMethod("onImpact", net.minecraft.world.phys.HitResult.class);
                    impact.setAccessible(true);
                    impact.invoke(source, net.minecraft.world.phys.BlockHitResult.miss(center, Direction.UP,
                            BlockPos.containing(center)));
                } else {
                    com.hbm.ntm.artillery.LegacyArtilleryImpactExecutor.applyImpact(level, center, Vec3.ZERO, source, payload);
                }
                var effect = cow.getEffect(com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get());
                if (effect == null || effect.getDuration() != 600 || effect.getAmplifier() != 0 || !effect.isAmbient())
                    throw new AssertionError("artillery phosphorus must use 600-tick ambient potion");
                if (!effect.getCurativeItems().isEmpty()) throw new AssertionError("source artillery phosphorus rejects milk");
                cow.curePotionEffects(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MILK_BUCKET));
                if (!cow.hasEffect(com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get()))
                    throw new AssertionError("milk cleared artillery phosphorus");
                if (com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != 0)
                    throw new AssertionError("artillery cannot write the unrelated temperature counter");
                cow.clearFire();
                effect.getEffect().applyEffectTick(cow, effect.getAmplifier());
                if (cow.getRemainingFireTicks() < 20) throw new AssertionError("phosphorus potion failed to relight fire");
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(noBlast);
            cow.discard(); source.discard();
            for (var entity : level.getEntities(source, new net.minecraft.world.phys.AABB(center, center).inflate(30),
                    e -> e instanceof com.hbm.ntm.entity.projectile.ShrapnelEntity)) entity.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire", timeoutTicks = 140)
    public static void whitePhosphorusGrenadeFireBurnsInNaturalWorldTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 4, 1)));
        var thrower = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var grenade = new com.hbm.ntm.entity.projectile.DynamiteStickEntity(level, thrower);
        grenade.setPos(center);
        grenade.setItem(com.hbm.ntm.item.UniversalGrenadeItem.make(
                com.hbm.ntm.item.UniversalGrenadeItem.Shell.FRAG,
                com.hbm.ntm.item.UniversalGrenadeItem.Filling.WP,
                com.hbm.ntm.item.UniversalGrenadeItem.Fuze.S3));
        var fires = new java.util.ArrayList<com.hbm.ntm.entity.effect.FireLingeringEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && event.getEntity()
                    instanceof com.hbm.ntm.entity.effect.FireLingeringEntity fire) fires.add(fire);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        try { grenade.explode(); }
        finally { net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe); }
        if (fires.size() != 1) throw new AssertionError("real grenade carrier lost phosphorus area");
        var area = fires.get(0);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.setNoAi(true); cow.setNoGravity(true);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000); cow.setPos(center.add(1, 0, 0));
        level.addFreshEntity(cow);
        helper.runAtTickTime(10, () -> {
            if (com.hbm.ntm.player.HbmLivingProperties.getFire(cow) < 290)
                throw new AssertionError("normal ticking area did not ignite entrant");
            if (!syncedFireFlag(cow) || cow.getRemainingFireTicks() > 0)
                throw new AssertionError("WP area must show synced flames without vanilla fire damage");
        });
        helper.runAtTickTime(90, () -> {
            if (!(cow.getHealth() <= 996)) throw new AssertionError("normal WP fire caused no sustained HP loss: " + cow.getHealth());
            if (!syncedFireFlag(cow)) throw new AssertionError("natural world ticks lost the fire visual");
            if (area.isRemoved()) throw new AssertionError("WP area disappeared before 600 ticks");
            cow.setPos(center.add(20, 0, 0));
        });
        helper.runAtTickTime(130, () -> {
            try {
                if (cow.getHealth() >= 1000) throw new AssertionError("ordinary naked creature was immune to lingering fire");
                if (com.hbm.ntm.player.HbmLivingProperties.getFire(cow) < 240)
                    throw new AssertionError("burn did not persist after leaving area");
                helper.succeed();
            } finally { cow.discard(); area.discard(); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void temperatureFireVisualsSyncWithoutVanillaDamageAndClearOnExpiry(GameTestHelper helper)
            throws Exception {
        var level = helper.getLevel();
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.setNoAi(true); cow.setNoGravity(true);
        cow.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 4, 1))));
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        level.addFreshEntity(cow);
        var packets = new java.util.ArrayList<net.minecraft.network.protocol.Packet<?>>();
        var tracker = new net.minecraft.server.level.ServerEntity(level, cow, 1, false, packets::add);
        var end = new net.minecraftforge.event.TickEvent.LevelTickEvent(net.minecraftforge.fml.LogicalSide.SERVER,
                net.minecraftforge.event.TickEvent.Phase.END, level, () -> true);
        try {
            com.hbm.ntm.player.HbmLivingProperties.setFire(cow, 40);
            for (int tick = 0; tick < 40; tick++) {
                cow.tickCount = tick - cow.getId();
                cow.invulnerableTime = 0;
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                        new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
                // LivingTick precedes baseTick, which rewrites vanilla's shared fire flag.
                cow.baseTick();
                com.hbm.ntm.event.CommonForgeEvents.onEntityTick(end);
                if (syncedFireFlag(cow) != (tick < 39)) throw new AssertionError("fire visual duration mismatch");
                if (cow.getRemainingFireTicks() > 0) throw new AssertionError("visual added vanilla fire damage timer");
                packets.clear();
                tracker.sendChanges();
                if (tick == 0 || tick == 39) {
                    boolean expected = tick == 0;
                    boolean sent = packets.stream()
                            .filter(p -> p instanceof net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket)
                            .map(p -> (net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket) p)
                            .flatMap(p -> p.packedItems().stream())
                            .anyMatch(v -> v.id() == 0 && (((Byte) v.value() & 1) != 0) == expected);
                    if (!sent) throw new AssertionError("fire visual missing from tracking packet: " + expected);
                }
            }
            assertNear(1000 - cow.getHealth(), 2, "visual does not add damage over 40 actual base ticks");
            com.hbm.ntm.player.HbmLivingProperties.setPhosphorus(cow, 3);
            com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                    new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
            cow.baseTick();
            com.hbm.ntm.event.CommonForgeEvents.onEntityTick(end);
            if (!syncedFireFlag(cow)) throw new AssertionError("phosphorus counter has no flame visual");
            com.hbm.ntm.player.HbmLivingProperties.clearPhosphorus(cow);
            cow.setSecondsOnFire(2);
            com.hbm.ntm.event.CommonForgeEvents.onEntityTick(end);
            if (!syncedFireFlag(cow) || cow.getRemainingFireTicks() != 40)
                throw new AssertionError("removing custom fire erased existing vanilla fire");
            cow.clearFire(); cow.baseTick();
            com.hbm.ntm.player.HbmLivingProperties.setBalefire(cow, 3);
            com.hbm.ntm.player.HbmLivingProperties.setBlackFire(cow, 3);
            com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                    new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
            cow.baseTick();
            com.hbm.ntm.event.CommonForgeEvents.onEntityTick(end);
            if (syncedFireFlag(cow)) throw new AssertionError("colored fire acquired ordinary orange flames");
        } finally { cow.discard(); }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static boolean syncedFireFlag(net.minecraft.world.entity.Entity entity) {
        try {
            var field = net.minecraft.world.entity.Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID");
            field.setAccessible(true);
            var accessor = (net.minecraft.network.syncher.EntityDataAccessor<Byte>) field.get(null);
            return (entity.getEntityData().get(accessor) & 1) != 0;
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("cannot inspect vanilla synced fire flag", exception);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void everyThermalBulletVariantUsesItsSourceStatusAndSharedVisual(GameTestHelper helper) {
        var level = helper.getLevel();
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.setNoAi(true); cow.setNoGravity(true);
        cow.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 4, 1))));
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000); level.addFreshEntity(cow);
        int checked = 0;
        try {
            for (var config : LegacySednaRuntimeBulletConfigs.all()) {
                boolean phosphorus = config.hasBehavior(BulletBehaviorTag.INCENDIARY_PHOSPHORUS);
                boolean infrared = config.hasBehavior(BulletBehaviorTag.INFRARED_BEAM_HIT);
                boolean ignite = config.hasBehavior(BulletBehaviorTag.ENTITY_IGNITE);
                boolean black = config.hasBehavior(BulletBehaviorTag.BLACK_FIRE_BEAM_HIT);
                if (!phosphorus && !infrared && !ignite && !black) continue;
                String name = config.legacyName();
                com.hbm.ntm.player.HbmLivingProperties.clearTemperatureEffects(cow);
                com.hbm.ntm.radiation.RadiationData.setRadiation(cow, 0);
                cow.removeAllEffects(); cow.clearFire(); cow.setHealth(1000);
                com.hbm.ntm.bullet.BulletImpactUtil.applyEntityHurtEffects(config, cow);
                boolean balefire = ignite && (config.hasBehavior(BulletBehaviorTag.BALEFIRE_VISUAL)
                        || config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_BALEFIRE));
                boolean daybreaker = name.startsWith("flame_daybreaker_");
                int fireTicks = infrared ? 100 : !ignite || daybreaker || balefire ? 0
                        : name.startsWith("g26_flare") ? 200 : 100;
                if (com.hbm.ntm.player.HbmLivingProperties.getFire(cow) != fireTicks
                        || com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != (phosphorus ? 300 : 0)
                        || com.hbm.ntm.player.HbmLivingProperties.getBalefire(cow) != (balefire && !daybreaker ? 200 : 0)
                        || com.hbm.ntm.player.HbmLivingProperties.getBlackFire(cow) != (black ? 200 : 0))
                    throw new AssertionError("wrong source temperature status: " + name);
                if (cow.hasEffect(com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get()))
                    throw new AssertionError("ordinary bullet incorrectly applies artillery potion: " + name);
                cow.tickCount = 1 - cow.getId();
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                        new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
                cow.baseTick(); syncTemperatureVisuals(helper);
                if (syncedFireFlag(cow) != (fireTicks > 0 || phosphorus) || cow.getRemainingFireTicks() > 0)
                    throw new AssertionError("wrong shared fire visual or extra vanilla timer: " + name);
                assertNear(cow.getHealth(), 1000, "no additional off-cycle burn damage: " + name);
                checked++;
            }
            if (checked < 25) throw new AssertionError("thermal variant audit unexpectedly lost coverage: " + checked);
            HbmNtm.LOGGER.info("Verified source temperature status and shared fire visual for {} bullet variants", checked);
        } finally { cow.discard(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void temperatureVisualsRespectWaterImmunityDeathAndAllExtinguishers(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int scenario = 0; scenario < 4; scenario++) {
            final int kind = scenario;
            var cow = new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW, level) {
                @Override public boolean isInWaterOrRain() { return kind == 1; }
                @Override public boolean fireImmune() { return kind == 2; }
            };
            cow.setNoAi(true); cow.setNoGravity(true);
            cow.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 4, 1))));
            level.addFreshEntity(cow);
            try {
                com.hbm.ntm.player.HbmLivingProperties.setFire(cow, 40);
                com.hbm.ntm.player.HbmLivingProperties.setPhosphorus(cow, 40);
                if (kind == 3) cow.setHealth(0);
                cow.tickCount = 1 - cow.getId();
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                        new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
                cow.baseTick(); syncTemperatureVisuals(helper);
                if (syncedFireFlag(cow) != (kind < 2)) throw new AssertionError("water/immunity/death visual gate " + kind);
                if (kind == 1 && (com.hbm.ntm.player.HbmLivingProperties.getFire(cow) != 0
                        || com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != 39))
                    throw new AssertionError("water must clear ordinary fire but preserve phosphorus");
                if (kind == 2 && com.hbm.ntm.player.HbmLivingProperties.hasTemperatureEffects(cow))
                    throw new AssertionError("immune mob retained ordinary temperature fire");
                if (kind < 2) {
                    for (String extinguisher : new String[] {"fext_water", "fext_foam", "fext_sand"}) {
                        com.hbm.ntm.player.HbmLivingProperties.setFire(cow, 40);
                        com.hbm.ntm.player.HbmLivingProperties.setPhosphorus(cow, 40);
                        com.hbm.ntm.player.HbmLivingProperties.setBalefire(cow, 40);
                        com.hbm.ntm.player.HbmLivingProperties.setBlackFire(cow, 40);
                        cow.setSecondsOnFire(2);
                        cow.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get(), 600, 0));
                        com.hbm.ntm.bullet.BulletImpactUtil.applyEntityHurtEffects(
                                LegacySednaRuntimeBulletConfigs.byName(extinguisher).orElseThrow(), cow);
                        syncTemperatureVisuals(helper);
                        if (cow.getRemainingFireTicks() > 0 || !syncedFireFlag(cow)
                                || com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != 40
                                || com.hbm.ntm.player.HbmLivingProperties.getBalefire(cow) != 40
                                || com.hbm.ntm.player.HbmLivingProperties.getBlackFire(cow) != 40
                                || !cow.hasEffect(com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get()))
                            throw new AssertionError("extinguisher must only clear vanilla fire: " + extinguisher);
                        cow.setSecondsOnFire(2);
                        var projectile = new BulletProjectileEntity(level);
                        try {
                            var result = com.hbm.ntm.bullet.BulletDamageUtil.applyEntityHit(
                                    LegacySednaRuntimeBulletConfigs.byName(extinguisher).orElseThrow(),
                                    projectile, null, cow, cow.position(), RandomSource.create(42), 0);
                            syncTemperatureVisuals(helper);
                            if (cow.getRemainingFireTicks() > 0 || !syncedFireFlag(cow)
                                    || com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != 40
                                    || com.hbm.ntm.player.HbmLivingProperties.getBalefire(cow) != 40
                                    || com.hbm.ntm.player.HbmLivingProperties.getBlackFire(cow) != 40
                                    || !cow.hasEffect(com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get()))
                                throw new AssertionError("real extinguisher disagrees with source callback: " + extinguisher);
                        } finally { projectile.discard(); }
                    }
                    cow.removeAllEffects();
                    com.hbm.ntm.player.HbmLivingProperties.clearTemperatureEffects(cow);
                    syncTemperatureVisuals(helper);
                    if (syncedFireFlag(cow)) throw new AssertionError("cleared temperature fire left a flame visual");
                }
            } finally { cow.discard(); }
        }
        helper.succeed();
    }

    private static void syncTemperatureVisuals(GameTestHelper helper) {
        com.hbm.ntm.event.CommonForgeEvents.onEntityTick(new net.minecraftforge.event.TickEvent.LevelTickEvent(
                net.minecraftforge.fml.LogicalSide.SERVER, net.minecraftforge.event.TickEvent.Phase.END,
                helper.getLevel(), () -> true));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "phosphorusFire")
    public static void allIncendiaryAndPhosphorusExplosiveVariantsKeepWorkingFireAreas(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 5, 1)));
        var fires = new java.util.ArrayList<com.hbm.ntm.entity.effect.FireLingeringEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && event.getEntity()
                    instanceof com.hbm.ntm.entity.effect.FireLingeringEntity fire) fires.add(fire);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.setNoAi(true); cow.setNoGravity(true);
        cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000); cow.setPos(center.add(20, 0, 0)); level.addFreshEntity(cow);
        int checked = 0;
        try {
            for (var config : LegacySednaRuntimeBulletConfigs.all()) {
                boolean phosphorus = config.hasBehavior(BulletBehaviorTag.PHOSPHORUS_EXPLODE);
                if (!phosphorus && !config.hasBehavior(BulletBehaviorTag.INCENDIARY_EXPLODE)) continue;
                boolean rocket = config.legacyName().startsWith("rocket_");
                cow.setPos(center.add(20, 0, 0));
                com.hbm.ntm.player.HbmLivingProperties.clearTemperatureEffects(cow);
                cow.clearFire();
                com.hbm.ntm.bullet.BulletImpactUtil.applyBlockImpactEffects(config, level, center, null, null, false);
                if (fires.size() != 1) throw new AssertionError("missing explosive fire area: " + config.legacyName());
                var area = fires.get(0);
                if (area.getMaxAge() != (rocket ? phosphorus ? 600 : 300 : phosphorus ? 400 : 200)
                        || area.getAreaWidth() != (rocket ? 6 : 5) || area.getAreaHeight() != 2)
                    throw new AssertionError("explosive fire area source dimensions/duration: " + config.legacyName());
                cow.setPos(center); area.tick();
                if (com.hbm.ntm.player.HbmLivingProperties.getFire(cow) != (phosphorus ? 300 : 60)
                        || com.hbm.ntm.player.HbmLivingProperties.getPhosphorus(cow) != 0
                        || cow.hasEffect(com.hbm.ntm.registry.ModEffects.PHOSPHORUS.get()))
                    throw new AssertionError("fire area mixed up temperature and potion: " + config.legacyName());
                cow.tickCount = 1 - cow.getId();
                com.hbm.ntm.event.CommonForgeEvents.onLivingTick(
                        new net.minecraftforge.event.entity.living.LivingEvent.LivingTickEvent(cow));
                cow.baseTick(); syncTemperatureVisuals(helper);
                if (!syncedFireFlag(cow) || cow.getRemainingFireTicks() > 0)
                    throw new AssertionError("fire area missing visual or adds vanilla damage: " + config.legacyName());
                area.discard(); fires.clear(); checked++;
            }
            if (checked != 14) throw new AssertionError("expected all 14 explosive thermal variants, got " + checked);
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);
            fires.forEach(net.minecraft.world.entity.Entity::discard); cow.discard();
        }
        helper.succeed();
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(BulletRuntimeGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void heavyChargeDebrisOnlyReplacesDestroyedBlocks(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos destroyed = helper.absolutePos(new BlockPos(4, 4, 4));
        BlockPos originalAir = destroyed.east();
        BlockPos outsideHeight = new BlockPos(destroyed.getX(), level.getMaxBuildHeight(), destroyed.getZ());
        level.setBlockAndUpdate(destroyed.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(originalAir.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(destroyed, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(originalAir, Blocks.AIR.defaultBlockState());

        var affected = new java.util.LinkedHashSet<BlockPos>(java.util.List.of(destroyed, originalAir, outsideHeight));
        var explosion = new com.hbm.ntm.explosion.vnt.ExplosionVnt(level,
                destroyed.getX(), destroyed.getY(), destroyed.getZ(), 15.0F, null);
        var processor = new com.hbm.ntm.explosion.vnt.standard.BlockProcessorStandard().setNoDrop()
                .withBlockEffect(new com.hbm.ntm.explosion.vnt.standard.BlockMutatorDebris(
                        com.hbm.ntm.registry.ModBlocks.legacyBlock("block_slag").get(), 1));
        processor.process(explosion, level, Vec3.atCenterOf(destroyed), affected);

        if (!level.getBlockState(destroyed).is(com.hbm.ntm.registry.ModBlocks.BLOCK_SLAG_BROKEN.get())) {
            throw new AssertionError("Heavy charge must retain the legacy broken-slag crater lining");
        }
        if (!level.getBlockState(originalAir).isAir()) {
            throw new AssertionError("Heavy charge must not build debris in positions that were already air");
        }
        if (affected.contains(originalAir) || affected.contains(outsideHeight) || !affected.contains(destroyed)) {
            throw new AssertionError("Post effects must use the affected set pruned during destruction");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void sednaRicochetsAtGrazingAnglesOnly(GameTestHelper helper) {
        BulletConfig config = LegacySednaRuntimeBulletConfigs.P9_SP;
        RandomSource random = RandomSource.create(71);
        for (Direction side : Direction.values()) {
            Vec3 normal = Vec3.atLowerCornerOf(side.getNormal());
            Vec3 tangent = side.getAxis() == Direction.Axis.Y ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            for (double degrees : new double[] {1, 4, 6, 45, 90}) {
                Vec3 motion = tangent.scale(Math.cos(Math.toRadians(degrees)))
                        .add(normal.scale(-Math.sin(Math.toRadians(degrees))));
                var result = BulletRuntimeUtil.rollRicochet(config, motion, side, random);
                if (result.ricochet() != (degrees < 5)) {
                    throw new AssertionError("MK4 grazing angle " + degrees + " against " + side + ": " + result);
                }
                if (result.ricochet()) {
                    assertNear(result.motion().length(), motion.length(), "reflection preserves speed");
                    assertNear(result.motion().dot(normal), -motion.dot(normal), "reflection reverses normal");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void genericNtRicochetsRetainProbabilityAndBounce(GameTestHelper helper) {
        BulletConfig config = BulletConfig.builder("nt_contract_check")
                .ricochet(true, 5, 100, 100, 0.8).build();
        Vec3 motion = new Vec3(1, 0, 0);
        var result = BulletRuntimeUtil.rollRicochet(config, motion, Direction.WEST, RandomSource.create(1));
        if (!result.ricochet()) {
            throw new AssertionError("NT HBRC=100 still reflects a head-on hit");
        }
        assertNear(result.motion().x, -0.8, "NT bounce modifier");
        config = config.toBuilder().ricochet(true, 5, 100, 0, 0.8).build();
        if (BulletRuntimeUtil.rollRicochet(config, motion, Direction.WEST, RandomSource.create(1)).ricochet()) {
            throw new AssertionError("NT HBRC=0 cannot ricochet");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void standardBulletStopsAtWallAndContinuesThroughGlass(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos wall = helper.absolutePos(new BlockPos(4, 4, 4));
        Vec3 start = Vec3.atCenterOf(wall).add(0, 0, -2);
        BulletConfig config = LegacySednaRuntimeBulletConfigs.P9_SP;
        var plan = BulletLaunchUtil.directedMk4LaunchPlan(config, start, new Vec3(0, 0, 1), 1, 0,
                RandomSource.create(1));
        var bullet = BulletProjectileEntity.fromLaunchPlan(level, plan, null);
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        var solid = tick(bullet, config, start);
        if (!solid.discardProjectile()) {
            throw new AssertionError("A standard head-on wall hit must discard the bullet");
        }
        assertNear(solid.nextPosition().z, wall.getZ() + config.velocity(),
                "throwable movement continues after the terminal teleport at the wall face");
        bullet = BulletProjectileEntity.fromLaunchPlan(level, plan, null);
        level.setBlockAndUpdate(wall, Blocks.GLASS.defaultBlockState());
        var glass = tick(bullet, config, start);
        if (glass.discardProjectile() || !level.getBlockState(wall).isAir()) {
            throw new AssertionError("Standard bullets break glass and survive");
        }
        assertNear(glass.nextPosition().z, wall.getZ() + config.velocity(), "glass hit resumes from impact");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void explosiveImpactRunsBeforeGrazingRicochet(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos wall = helper.absolutePos(new BlockPos(4, 4, 4));
        level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        BulletConfig config = LegacySednaRuntimeBulletConfigs.R762_HE;
        if (!config.hasBehavior(BulletBehaviorTag.STANDARD_RICOCHET)) {
            throw new AssertionError("Source HE ammo retains the standard ricochet callback");
        }
        var result = BulletRicochetUtil.applyBlockHit(config, level, Vec3.atCenterOf(wall),
                new Vec3(-0.01, 0, 1), Direction.EAST, RandomSource.create(1), null, wall);
        if (result.ricocheted() || !result.blockImpact().discardProjectile() || !result.blockImpact().explosion()) {
            throw new AssertionError("HE onImpact must explode and terminate before the ricochet callback");
        }
        helper.succeed();
    }

    private static BulletProjectileTickUtil.TickResult tick(BulletProjectileEntity bullet, BulletConfig config,
            Vec3 previousPosition) {
        return BulletProjectileTickUtil.applyEntityTick(config, bullet, null, null, 1, 1, false,
                previousPosition, RandomSource.create(1), 10, false, 0, 0);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void mk4ClientTracerFollowsInterpolatedDisplacement(GameTestHelper helper) throws Exception {
        // Exercise the actual common-side client interpolation method without requiring a graphical client.
        // Its particle presenters already reject a ServerLevel; no collision/impact path is invoked here.
        var clientTick = BulletProjectileEntity.class.getDeclaredMethod("tickClientServerInterpolationOnly",
                BulletConfig.class, Vec3.class);
        clientTick.setAccessible(true);
        for (BulletConfig config : new BulletConfig[] {LegacySednaRuntimeBulletConfigs.P9_SP,
                LegacySednaRuntimeBulletConfigs.CT_HOOK, LegacySednaRuntimeBulletConfigs.ENERGY_LAS}) {
            var bullet = new BulletProjectileEntity(helper.getLevel());
            bullet.setConfig(config);
            Vec3 start = Vec3.atCenterOf(helper.absolutePos(BlockPos.ZERO));
            bullet.setPos(start);
            bullet.lerpTo(start.x + 2, start.y + 2, start.z + 2, 0, 0, 2, false);
            clientTick.invoke(bullet, config, start);
            if (config == LegacySednaRuntimeBulletConfigs.P9_SP) {
                if (Math.abs(bullet.getYRot() - 45) > 0.001) {
                    throw new AssertionError("MK4 tracer yaw follows displacement: " + bullet.getYRot());
                }
                if (Math.abs(bullet.getXRot() - 35.2643897) > 0.001) {
                    throw new AssertionError("MK4 tracer pitch follows displacement: " + bullet.getXRot());
                }
            } else {
                assertNear(bullet.getYRot(), 0, "hook/beam keeps network orientation");
                assertNear(bullet.getXRot(), 0, "hook/beam keeps network pitch");
            }
            assertNear(bullet.legacyInterpolatedClientVisualSpeed(1), Math.sqrt(3), "tracer uses approached distance");
            Vec3 previous = bullet.position();
            clientTick.invoke(bullet, config, previous);
            previous = bullet.position();
            clientTick.invoke(bullet, config, previous);
            assertNear(bullet.position().distanceTo(previous), 0, "no client ballistics between corrections");
        }
        helper.succeed();
    }

    private static void assertNear(double actual, double expected, String message) {
        if (Math.abs(actual - expected) > 1.0E-6) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void sprayerEntityTicksKeepLegacyGravityAndSpeed(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(4, 0, 4));
        Vec3 start = new Vec3(anchor.getX() + 0.5D, level.getMaxBuildHeight() - 64.0D, anchor.getZ() + 0.5D);
        if (!level.getBlockState(BlockPos.containing(start)).isAir()) throw new AssertionError("Spray fixture must start in air");
        int configs = 0;
        int steps = 0;
        for (BulletConfig config : LegacySednaRuntimeBulletConfigs.all()) {
            String name = config.legacyName();
            if (!name.startsWith("flame_") && !name.startsWith("fext_")) continue;
            double gravity = name.startsWith("fext_") ? 0.04D
                    : name.startsWith("flame_daybreaker_") ? 0.035D
                    : name.equals("flame_diesel") || name.equals("flame_napalm")
                            || name.equals("flame_balefire") ? 0.02D : 0.0D;
            double speed = name.startsWith("fext_") ? 0.75D
                    : name.startsWith("flame_daybreaker_") ? 2.0D : 1.0D;
            assertNear(config.gravity(), gravity, name + " source gravity");
            assertNear(config.velocity(), speed, name + " source movement multiplier");
            for (float pitch : new float[] {-25.0F, 0.0F, 25.0F}) {
                var plan = BulletLaunchUtil.sednaBulletLaunchPlan(config, start, 37.0F, pitch,
                        0.0F, 0.0D, 0.0D, 0.0D, RandomSource.create(42));
                var bullet = BulletProjectileEntity.fromLaunchPlan(level, plan, null);
                Vec3 expectedPosition = plan.position();
                Vec3 expectedMotion = plan.motion();
                for (int tick = 0; tick < Math.min(20, config.maxAge()); tick++) {
                    bullet.tickCount = tick + 1;
                    expectedPosition = expectedPosition.add(expectedMotion.scale(speed));
                    expectedMotion = expectedMotion.add(0.0D, -gravity, 0.0D);
                    bullet.tick();
                    if (bullet.isRemoved()) throw new AssertionError(name + " disappeared in clear air tick=" + tick + " start=" + start + " position=" + bullet.position() + " reason=" + bullet.getRemovalReason());
                    assertNear(bullet.position().distanceTo(expectedPosition), 0.0D, name + " actual tick position");
                    assertNear(bullet.getDeltaMovement().distanceTo(expectedMotion), 0.0D, name + " actual tick motion");
                    steps++;
                }
                bullet.discard();
            }
            configs++;
        }
        if (configs != 17 || steps != 960) throw new AssertionError("Missing spray cases: " + configs + "/" + steps);
        com.hbm.ntm.HbmNtm.LOGGER.info("Sprayer audit: {} source-backed configs, {} full entity ticks passed.", configs, steps);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void chemicalEntityTicksKeepSourceStyleGravity(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(4, 0, 4));
        Vec3 start = new Vec3(anchor.getX() + 0.5D, level.getMaxBuildHeight() - 64.0D, anchor.getZ() + 0.5D);
        if (!level.getBlockState(BlockPos.containing(start)).isAir()) throw new AssertionError("Spray fixture must start in air");
        var styles = java.util.EnumSet.noneOf(com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.ChemicalStyle.class);
        int ticks = 0;
        for (var fluid : com.hbm.ntm.fluid.HbmFluids.all()) {
            var style = com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.styleFromType(fluid);
            if (!styles.add(style)) continue;
            double gravity = switch (style) {
                case AMAT, LIGHTNING, GAS -> 0.0D;
                case GASFLAME -> -0.01D;
                default -> 0.03D;
            };
            float drag = switch (style) {
                case AMAT, LIGHTNING -> 1.0F;
                case GAS -> 0.95F;
                default -> 0.99F;
            };
            var chemical = new com.hbm.ntm.entity.projectile.ChemicalProjectileEntity(level).setFluid(fluid);
            if (!chemical.noCulling) throw new AssertionError("Chemical cloud clipped by projectile-sized frustum box");
            chemical.setPos(start);
            Vec3 expectedPosition = start;
            Vec3 expectedMotion = new Vec3(0.5D, 0.0D, 0.5D);
            chemical.setDeltaMovement(expectedMotion);
            for (int tick = 0; tick < Math.min(20, chemical.maxAge()); tick++) {
                chemical.tickCount = tick + 1;
                expectedPosition = expectedPosition.add(expectedMotion);
                expectedMotion = expectedMotion.scale(drag).add(0.0D, -gravity, 0.0D);
                chemical.tick();
                if (chemical.isRemoved()) throw new AssertionError(style + " disappeared in clear air tick=" + tick + " start=" + start + " position=" + chemical.position() + " reason=" + chemical.getRemovalReason());
                assertNear(chemical.position().distanceTo(expectedPosition), 0.0D, style + " actual chemical position");
                assertNear(chemical.getDeltaMovement().distanceTo(expectedMotion), 0.0D, style + " actual chemical motion");
                ticks++;
            }
            chemical.discard();
        }
        if (styles.size() != 7) throw new AssertionError("Missing chemical styles: " + styles);
        com.hbm.ntm.HbmNtm.LOGGER.info("Chemical audit: {} source-backed styles, {} full entity ticks passed.", styles.size(), ticks);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void chemthrowerHudKeepsEveryFluidTypeAndColor(GameTestHelper helper) {
        var gun = (com.hbm.ntm.item.ChemthrowerItem) com.hbm.ntm.registry.ModItems.GUN_CHEMTHROWER.get();
        var mode = gun.gunConfig().configs().get(0);
        var scratch = new com.hbm.ntm.item.SednaGunItem.LegacyHudAmmoScratch();
        int cases = 0;
        for (var fluid : com.hbm.ntm.fluid.HbmFluids.all()) {
            for (int fill : new int[] {0, 3, 3000}) {
                var stack = new net.minecraft.world.item.ItemStack(gun);
                stack.getOrCreateTag().putInt("magtype0", fluid.getId());
                stack.getOrCreateTag().putInt("magcount0", fill);
                if (!gun.fillLegacyHudAmmo(stack, null, mode, 0, scratch)) throw new AssertionError("Missing fluid HUD");
                if (com.hbm.ntm.item.FluidIconItem.getFluidType(scratch.ammoIcon()) != fluid)
                    throw new AssertionError("HUD lost " + fluid.getName());
                int expectedColor = fluid == com.hbm.ntm.fluid.HbmFluids.NONE ? 0xFFFFFF : fluid.getColor();
                if (com.hbm.ntm.item.FluidIconItem.getTintColor(scratch.ammoIcon(), 0) != expectedColor
                        || !scratch.ammoText().equals(fill + "mB")) throw new AssertionError("Wrong fluid HUD " + fluid.getName());
                cases++;
            }
        }
        for (var fluid : java.util.List.of(com.hbm.ntm.fluid.HbmFluids.HYDROGEN,
                com.hbm.ntm.fluid.HbmFluids.DEUTERIUM, com.hbm.ntm.fluid.HbmFluids.TRITIUM)) {
            if (com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.styleFromType(fluid)
                    != com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.ChemicalStyle.GASFLAME)
                throw new AssertionError("Missing source gas flame " + fluid.getName());
            if (fluid.getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class).getHeatEnergyPerBucket() != 5000
                    || fluid.getTrait(com.hbm.ntm.fluid.trait.CombustibleFluidTrait.class).getCombustionEnergyPerBucket() != 10000)
                throw new AssertionError("Wrong hydrogen-isotope source fuel energy");
        }
        assertNear(com.hbm.ntm.fluid.HbmFluids.TRITIUM
                .getTrait(com.hbm.ntm.fluid.trait.VentRadiationFluidTrait.class).getRadiationPerMb(),
                (double) 0.001F, "source tritium radiation");
        HbmNtm.LOGGER.info("Chemical HUD audit: {} actual registered-fluid cases passed.", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void fluidMistAndChemicalContactKeepDistinctSourceEffects(GameTestHelper helper) {
        var level = helper.getLevel();
        int cases = 0;
        for (var fluid : com.hbm.ntm.fluid.HbmFluids.all()) {
            if (fluid == com.hbm.ntm.fluid.HbmFluids.NONE) continue;
            var style = com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.styleFromType(fluid);
            for (boolean mist : new boolean[] {false, true}) {
                if (!mist && (style == com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.ChemicalStyle.AMAT
                        || style == com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.ChemicalStyle.LIGHTNING)) continue;
                var target = net.minecraft.world.entity.EntityType.PIG.create(level);
                if (target == null) throw new AssertionError("No contact target");
                target.setPos(helper.absolutePos(new BlockPos(1, 2, 1)).getCenter());
                com.hbm.ntm.player.HbmLivingProperties.setOil(target, 600);
                var report = mist ? com.hbm.ntm.fluid.HbmFluidContactEffects.affectMist(fluid, target, 0.375D)
                        : com.hbm.ntm.fluid.HbmFluidContactEffects.affectChemicalProjectile(fluid, target, 0.375D,
                                com.hbm.ntm.fluid.HbmFluidContactEffects.ChemicalContactStyle.valueOf(style.name()), null, null);
                int temperature = fluid.getTemperature();
                float heatDamage = temperature >= 100 ? mist ? 0.2F + (temperature - 100) * 0.02F
                        : Math.min(0.25F + (temperature - 100) * 0.001F, 15.0F) : 0;
                float actualHeat = report.getDirectDamage().stream().filter(d -> d.source().equals("temperature_hot"))
                        .map(com.hbm.ntm.fluid.HbmFluidContactEffects.DamageApplication::amount).findFirst().orElse(0.0F);
                assertNear(actualHeat, heatDamage, fluid.getName() + " mist=" + mist + " heat");
                boolean oil = fluid.hasTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class)
                        && fluid.hasTrait(com.hbm.ntm.fluid.trait.SimpleFluidTraits.Liquid.class)
                        && (mist || style == com.hbm.ntm.entity.projectile.ChemicalProjectileEntity.ChemicalStyle.LIQUID);
                int oilTicks = oil ? mist ? 200 : 300 : 0;
                if (report.getOilTicks() != oilTicks) throw new AssertionError("Wrong oil duration " + fluid.getName());
                if (oil && com.hbm.ntm.player.HbmLivingProperties.getOil(target) != oilTicks)
                    throw new AssertionError("Oil duration incorrectly preserved longer old coating");
                var acid = fluid.getTrait(com.hbm.ntm.fluid.trait.CorrosiveFluidTrait.class);
                float acidDamage = acid == null ? 0.0F : acid.getRating() / (mist ? 60.0F : 50.0F);
                float actualAcid = report.getDirectDamage().stream().filter(d -> d.source().equals("acid"))
                        .map(com.hbm.ntm.fluid.HbmFluidContactEffects.DamageApplication::amount).findFirst().orElse(0.0F);
                assertNear(actualAcid, acidDamage, fluid.getName() + " acid");
                var radiation = fluid.getTrait(com.hbm.ntm.fluid.trait.VentRadiationFluidTrait.class);
                assertNear(report.getRadiation(), radiation == null ? 0.0F : radiation.getRadiationPerMb() * 5,
                        fluid.getName() + " contact radiation");
                target.discard();
                cases++;
            }
        }
        var center = helper.absolutePos(new BlockPos(8, 3, 8));
        var mist = com.hbm.ntm.entity.effect.MistEntity.create(level, center.getX(), center.getY(), center.getZ(),
                com.hbm.ntm.fluid.HbmFluids.MUG, 6, 3, 100);
        assertNear(mist.getBoundingBox().getXsize(), 6, "mist actual width");
        assertNear(mist.getBoundingBox().getYsize(), 3, "mist actual height");
        var inside = net.minecraft.world.entity.EntityType.PIG.create(level);
        var outside = net.minecraft.world.entity.EntityType.PIG.create(level);
        if (inside == null || outside == null) throw new AssertionError("No area targets");
        inside.setPos(center.getX() - 2, center.getY(), center.getZ() - 2);
        outside.setPos(center.getX() + 2, center.getY(), center.getZ() + 2);
        inside.setHealth(4); outside.setHealth(4);
        level.addFreshEntity(inside); level.addFreshEntity(outside);
        mist.tickCount = 1; mist.tick();
        if (inside.getHealth() <= 4 || outside.getHealth() != 4)
            throw new AssertionError("Mist source offset area: inside=" + inside.getHealth() + " outside=" + outside.getHealth());
        inside.discard(); outside.discard(); mist.discard();
        HbmNtm.LOGGER.info("Chemical/mist contact audit: {} actual entity contact cases and source offset area passed.", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void akimboTooltipReportsBothMagazinesWithAmmoNames(GameTestHelper helper) {
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_UZI_AKIMBO.get());
        stack.getOrCreateTag().putInt("magcount0", 7);
        stack.getOrCreateTag().putInt("magcount1", 19);
        stack.getOrCreateTag().putString("magtype0", "p9_sp");
        stack.getOrCreateTag().putString("magtype1", "p9_fmj");
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        // Also checks dedicated-server class loading: the tooltip player bridge must never load client classes here.
        stack.getItem().appendHoverText(stack, helper.getLevel(), tooltip,
                net.minecraft.world.item.TooltipFlag.Default.NORMAL);
        var ammo = tooltip.stream().filter(line -> line.getContents()
                instanceof net.minecraft.network.chat.contents.TranslatableContents translated
                && translated.getKey().equals("gui.weapon.ammo")).toList();
        if (ammo.size() != 2 || !ammo.get(0).getString().contains("7 / 30")
                || !ammo.get(1).getString().contains("19 / 30")) {
            throw new AssertionError("Akimbo tooltip must report each receiver's magazine: " + tooltip);
        }
        String sp = com.hbm.ntm.registry.ModItems.AMMO_STANDARD_P9_SP.get().getDefaultInstance()
                .getHoverName().getString();
        String fmj = com.hbm.ntm.registry.ModItems.AMMO_STANDARD_P9_FMJ.get().getDefaultInstance()
                .getHoverName().getString();
        if (!ammo.get(0).getString().contains(sp) || !ammo.get(1).getString().contains(fmj)) {
            throw new AssertionError("Tooltip ammo names must follow the two stored types: " + ammo);
        }
        if (tooltip.stream().anyMatch(line -> line.getString().contains("default_ammo"))) {
            throw new AssertionError("Internal default-ammo metadata is not a source tooltip line");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void carriedGunsDoNotTriggerAnimationsEveryTick(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_UZI_AKIMBO.get());
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        for (int index = 0; index < 2; index++) {
            stack.getOrCreateTag().putLong("animseq_" + index, 71);
            stack.getOrCreateTag().putInt("animtimer_" + index, 37);
        }
        gun.inventoryTick(stack, helper.getLevel(), player, 10, false);
        var settled = stack.getTag().copy();
        for (int tick = 0; tick < 40; tick++) {
            gun.inventoryTick(stack, helper.getLevel(), player, 10, false);
            if (!settled.equals(stack.getTag())) {
                throw new AssertionError("Unselected gun changes NBT on every tick: " + stack.getTag());
            }
        }
        for (int index = 0; index < 2; index++) {
            if (stack.getTag().getLong("animseq_" + index) != 71
                    || stack.getTag().getInt("animtimer_" + index) != 37) {
                throw new AssertionError("Unselected CYCLE is a state reset, never playAnimation");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void allGunLaunchOriginsFollowMainArmAndSourceAxes(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var parts = gunMethod("partsForReceiver");
        // Reflection declaration order is unspecified; select the stack-based
        // overload rather than the equally named config/offset overload.
        var launch = java.util.Arrays.stream(com.hbm.ntm.item.SednaGunItem.class.getDeclaredMethods())
                .filter(method -> method.getName().equals("launchPlan") && method.getParameterCount() == 4
                        && method.getParameterTypes()[1] == net.minecraft.world.item.ItemStack.class)
                .findFirst().orElseThrow();
        launch.setAccessible(true);
        var previousArm = player.getMainArm();
        int guns = 0;
        int cases = 0;
        try {
            player.setPos(113, 157, -91);
            for (var config : com.hbm.ntm.bullet.LegacySednaGunConfigs.all()) {
                var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                        new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, config.legacyName()));
                if (!(item instanceof com.hbm.ntm.item.SednaGunItem gun)) {
                    throw new AssertionError("Missing registered gun: " + config.legacyName());
                }
                guns++;
                var stack = new net.minecraft.world.item.ItemStack(gun);
                for (var mode : config.configs()) for (var receiver : mode.receivers()) {
                    var gunParts = ((java.util.Optional<?>) parts.invoke(gun, stack,
                            mode.configIndex(), receiver.receiverIndex())).orElseThrow();
                    for (var arm : net.minecraft.world.entity.HumanoidArm.values()) {
                        player.setMainArm(arm);
                        for (boolean aim : new boolean[] {false, true}) {
                            stack.getOrCreateTag().putBoolean("aiming", aim);
                            var offset = aim ? receiver.projectileOffsetScoped() : receiver.projectileOffset();
                            for (float yaw : new float[] {-179, -90, 0, 73, 180}) {
                                for (float pitch : new float[] {-89, -45, 0, 31, 89}) {
                                    player.setYRot(yaw);
                                    player.setXRot(pitch);
                                    var plan = (BulletLaunchUtil.LaunchPlan) launch.invoke(gun, player, stack,
                                            LegacySednaRuntimeBulletConfigs.P9_SP, gunParts);
                                    double side = arm == net.minecraft.world.entity.HumanoidArm.LEFT
                                            ? -offset.side() : offset.side();
                                    // Independent source Vec3.rotateAroundX then rotateAroundY formula.
                                    float px = -pitch * net.minecraft.util.Mth.DEG_TO_RAD;
                                    float py = -yaw * net.minecraft.util.Mth.DEG_TO_RAD;
                                    double localY = offset.up() * net.minecraft.util.Mth.cos(px)
                                            + offset.forward() * net.minecraft.util.Mth.sin(px);
                                    double localZ = offset.forward() * net.minecraft.util.Mth.cos(px)
                                            - offset.up() * net.minecraft.util.Mth.sin(px);
                                    Vec3 expected = player.getEyePosition().add(
                                            side * net.minecraft.util.Mth.cos(py) + localZ * net.minecraft.util.Mth.sin(py), localY,
                                            localZ * net.minecraft.util.Mth.cos(py) - side * net.minecraft.util.Mth.sin(py));
                                    if (!plan.valid() || plan.position().distanceTo(expected) > 1.0E-5) {
                                        throw new AssertionError(config.legacyName() + " " + arm + " aim=" + aim
                                                + " at " + yaw + "/" + pitch + ": " + plan.position() + " != " + expected);
                                    }
                                    cases++;
                                }
                            }
                        }
                    }
                }
            }
            if (guns != 68 || cases < 6800) {
                throw new AssertionError("Incomplete gun origin coverage: " + guns + " guns / " + cases + " cases");
            }
        } finally {
            player.setMainArm(previousArm);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void singleReloadKeepsOriginalEmptyStateThroughEveryCycle(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = player.getInventory();
        inventory.clearContent();
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_HENRY.get());
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        inventory.setItem(0, stack);
        inventory.selected = 0;
        inventory.setItem(1, new net.minecraft.world.item.ItemStack(
                com.hbm.ntm.registry.ModItems.AMMO_STANDARD_M44_FMJ.get(), 64));
        var tag = stack.getOrCreateTag();
        tag.putBoolean("eqipped", true);
        tag.putString("magtype0", "m44_fmj");
        // Use the real enum serialization instead of relying on its storage representation.
        gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
        var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
        com.hbm.ntm.network.HbmServerKeybinds.handle(player, com.hbm.ntm.network.HbmKeybind.RELOAD, true);
        com.hbm.ntm.network.HbmServerKeybinds.handle(player, com.hbm.ntm.network.HbmKeybind.RELOAD, false);
        for (int tick = 0; tick < 240; tick++) {
            gunMethod("tickLegacyGunRuntime").invoke(gun, player, stack, parts);
            if (tag.getInt("magprev0") != 0) {
                throw new AssertionError("Single reload overwrote original empty-mag state at tick " + tick);
            }
        }
        if (tag.getInt("magcount0") != 14 || tag.getInt("magafter0") != 14
                || inventory.getItem(1).getCount() != 50
                || gunMethod("gunState").invoke(gun, stack, 0) != com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE) {
            throw new AssertionError("Henry must finish its single reload cycles at 14 and return IDLE: " + tag);
        }
        inventory.clearContent();
        com.hbm.ntm.network.HbmServerKeybinds.clear(player);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void m2SightFollowsTheSelectedTrackAndLatchesOnce(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var stack = legacyItem("gun_m2");
        var gun = (SednaGunItem) stack.getItem();
        var tag = stack.getOrCreateTag();
        var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
        var toggle = gunMethod("toggleSight");
        var advance = gunMethod("tickM2Sight");
        var tick = gunMethod("tickLegacyGunRuntime");
        var sounds = new java.util.ArrayList<String>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = event ->
                sounds.add(event.getSound().value().getLocation().getPath());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            gunMethod("handleEquipped").invoke(gun, stack);
            toggle.invoke(gun, player, stack, 0);
            if (tag.getBoolean("aiming") || !sounds.isEmpty()) throw new AssertionError("Sight moved during draw");
            gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
            tag.putInt("timer_0", 0);
            tag.putInt("lastanim_0", 10);
            tag.putInt("animtimer_0", 24);
            toggle.invoke(gun, player, stack, 0);
            if (tag.getInt("m2InspectStop") != 24 || tag.getInt("animtimer_0") != 64)
                throw new AssertionError("M2 did not cancel its inspection at the current pose " + tag);
            for (int i = 1; i <= 16; ++i) {
                advance.invoke(gun, player, stack);
                tick.invoke(gun, player, stack, parts);
                if (tag.getFloat("m2Sight") != i / 16.0F || tag.contains("m2InspectStop") != (i < 8)
                        || sounds.size() != (i < 12 ? 1 : 2))
                    throw new AssertionError("M2 raising or inspection interruption at " + i + ": " + tag + sounds);
            }
            toggle.invoke(gun, player, stack, 0);
            for (int i = 1; i <= 13; ++i) {
                advance.invoke(gun, player, stack);
                if (tag.getFloat("m2Sight") != (13 - i) / 13.0F || tag.getBoolean("m2SightLowering") != (i < 13)
                        || sounds.size() != (i < 10 ? 3 : 4))
                    throw new AssertionError("M2 lowering at " + i + ": " + tag + sounds);
            }
            if (!sounds.equals(java.util.List.of("weapon.reload.m2_shift", "weapon.reload.m2_sight",
                    "weapon.reload.m2_shift", "weapon.reload.m2_sight")))
                throw new AssertionError("Incorrect M2 handling sounds " + sounds);
            sounds.clear();
            toggle.invoke(gun, player, stack, 0);
            for (int i = 0; i < 3; ++i) advance.invoke(gun, player, stack);
            toggle.invoke(gun, player, stack, 0);
            for (int i = 0; i < 4; ++i) advance.invoke(gun, player, stack);
            if (tag.contains("m2Sight") || sounds.contains("weapon.reload.m2_sight"))
                throw new AssertionError("M2 played a latch before reaching it " + tag + sounds);
            toggle.invoke(gun, player, stack, 0);
            for (int i = 0; i < 16; ++i) advance.invoke(gun, player, stack);
            toggle.invoke(gun, player, stack, 0);
            for (int i = 0; i < 6; ++i) advance.invoke(gun, player, stack);
            toggle.invoke(gun, player, stack, 0);
            advance.invoke(gun, player, stack);
            if (!tag.getBoolean("m2SightLowering")) throw new AssertionError("M2 jumped to another sight track");
            gun.inventoryTick(stack, helper.getLevel(), player, 0, false);
            if (tag.contains("m2Sight") || tag.contains("m2SightLowering") || tag.contains("m2InspectStop"))
                throw new AssertionError("M2 retained sight progress on holster " + tag);
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void m2ReloadUsesTheBeltAtTheBoxRim(GameTestHelper helper) throws Exception {
        var mode = LegacySednaGunConfigs.GUN_M2.configs().get(0);
        if (mode.drawDuration() != 30 || mode.inspectDuration() != 64 || !mode.inspectCancel()
                || mode.receivers().get(0).reloadBeginDuration() != 145)
            throw new AssertionError("M2 needs a full draw, interruptible inspection and timed box change");
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = player.getInventory();
        var ammo = LegacySednaRuntimeBulletConfigs.byName("bmg50_fmj").orElseThrow();
        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(ammo.ammo().itemId());
        var idle = com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE;
        var tick = gunMethod("tickLegacyGunRuntime");
        var sounds = new java.util.ArrayList<String>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = event ->
                sounds.add(event.getSound().value().getLocation().getPath());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            for (int before : new int[] {199, 10, 9, 8, 7, 6, 5, 1, 0}) {
                inventory.clearContent();
                var stack = legacyItem("gun_m2");
                var gun = (SednaGunItem) stack.getItem();
                inventory.selected = 0;
                inventory.setItem(0, stack);
                for (int slot = 1; slot <= 4; slot++) {
                    inventory.setItem(slot, new net.minecraft.world.item.ItemStack(item, 64));
                }
                var tag = stack.getOrCreateTag();
                tag.putBoolean("eqipped", true);
                tag.putString("magtype0", "bmg50_fmj");
                tag.putInt("magcount0", before);
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                gunMethod("setGunState").invoke(gun, stack, 0, idle);
                gunMethod("beginReloadOrInspect").invoke(gun, player, stack, parts);
                // At the 7-round stop the bottom of Round_09 is below the lip. At 6 it has cleared.
                int ticks = before >= 7 ? 145 : 132;
                if (tag.getInt("timer_0") != ticks || tag.getInt("magprev0") != before)
                    throw new AssertionError("Incorrect M2 reload start " + tag);
                sounds.clear();
                for (int step = 1; step < ticks; step++) tick.invoke(gun, player, stack, parts);
                if (tag.getInt("magcount0") != before || inventory.countItem(item) != 256)
                    throw new AssertionError("M2 changed ammo during service " + tag);
                if (java.util.Collections.frequency(sounds, "weapon.reload.m2_withdraw") != (before >= 7 ? 1 : 0)
                        || java.util.Collections.frequency(sounds, "weapon.reload.m2_thread") != 1
                        || java.util.Collections.frequency(sounds, "weapon.reload.m2_handle") != 1)
                    throw new AssertionError("M2 service sounds with " + before + " rounds " + sounds);
                tick.invoke(gun, player, stack, parts);
                if (tag.getInt("magcount0") != 200 || tag.getInt("magafter0") != 200
                        || inventory.countItem(item) != 56 + before || !"bmg50_fmj".equals(tag.getString("magtype0")))
                    throw new AssertionError("M2 did not conserve ammo at " + before + " rounds " + tag);
                tick.invoke(gun, player, stack, parts);
                gunMethod("beginReloadOrInspect").invoke(gun, player, stack, parts);
                if (tag.getInt("lastanim_0") != 10) throw new AssertionError("Full M2 should inspect");
            }
            var stack = inventory.getItem(0);
            var gun = (SednaGunItem) stack.getItem();
            var tag = stack.getOrCreateTag();
            tag.putInt("magcount0", 6);
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
            gunMethod("setGunState").invoke(gun, stack, 0, idle);
            gunMethod("beginReloadOrInspect").invoke(gun, player, stack, parts);
            if (tag.getInt("timer_0") != 132 || tag.getInt("lastanim_0") != 0)
                throw new AssertionError("M2 should be reloading before switching slots " + tag);
            for (int step = 0; step < 110; step++) tick.invoke(gun, player, stack, parts);
            gun.inventoryTick(stack, helper.getLevel(), player, 0, false);
            if (tag.getInt("magcount0") != 6 || inventory.countItem(item) != 56 || tag.getBoolean("eqipped"))
                throw new AssertionError("Interrupted M2 reload changed inventory " + tag);

            gunMethod("handleEquipped").invoke(gun, stack);
            if (tag.getInt("lastanim_0") != 9 || tag.getInt("timer_0") != 30)
                throw new AssertionError("M2 re-equip must begin a complete draw " + tag);
            for (int step = 1; step < 30; step++) tick.invoke(gun, player, stack, parts);
            gunMethod("clickReceiver").invoke(gun, player, stack, parts);
            if (tag.getInt("timer_0") != 1 || tag.getInt("magcount0") != 6)
                throw new AssertionError("M2 fired before the bipod settled " + tag);
            tick.invoke(gun, player, stack, parts);
            if (gunMethod("gunState").invoke(gun, stack, 0) != idle || tag.getInt("timer_0") != 0)
                throw new AssertionError("M2 must be ready on the final draw tick " + tag);

            // Cross from the ordinary loop to all nine terminal feeds, stopping at both sides of the lip.
            inventory.clearContent();
            inventory.setItem(0, stack);
            tag.putInt("magcount0", 10);
            var shots = projectileIds(helper);
            try {
                var fire = gunMethod("clickReceiver");
                for (int n = 10; n > 0; n--) {
                    long sequence = tag.getLong("animseq_0");
                    fire.invoke(gun, player, stack, parts);
                    if (tag.getInt("m2FeedStart") != n || tag.getInt("magcount0") != n - 1
                            || tag.getLong("animseq_0") != sequence + 1 || tag.getInt("timer_0") != 2)
                        throw new AssertionError("M2 did not advance a single feed " + tag);
                    if (n == 1) break;
                    int pause = n == 8 || n == 7 ? 18 : 2;
                    for (int step = 0; step < pause; step++) tick.invoke(gun, player, stack, parts);
                    if (tag.getInt("magcount0") != n - 1 || tag.getLong("animseq_0") != sequence + 1)
                        throw new AssertionError("M2 advanced with the trigger released " + tag);
                }
            } finally {
                newProjectiles(helper, shots).forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            inventory.clearContent();
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void ordinaryGunMagazinesReloadThroughTheirRuntime(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = player.getInventory();
        int checked = 0;
        try {
            for (var config : com.hbm.ntm.bullet.LegacySednaGunConfigs.all()) {
                var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                        new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, config.legacyName()));
                var gun = (com.hbm.ntm.item.SednaGunItem) item;
                for (var mode : config.configs()) {
                    if (!mode.pressReloadHandlerName().equals("Lego.LAMBDA_STANDARD_RELOAD")) continue;
                    var receiver = mode.receivers().get(0);
                    var magazine = receiver.magazine().orElseThrow();
                    if (magazine.kind() != com.hbm.ntm.bullet.SednaMagazineConfig.Kind.SINGLE_RELOAD
                            && magazine.kind() != com.hbm.ntm.bullet.SednaMagazineConfig.Kind.FULL_RELOAD) continue;
                    var bullet = magazine.acceptedBulletConfigNames().stream()
                            .map(LegacySednaRuntimeBulletConfigs::byName).flatMap(java.util.Optional::stream)
                            .filter(candidate -> candidate.ammo().itemId().getPath().startsWith("ammo_standard_"))
                            .findFirst().orElse(null);
                    if (bullet == null) continue;
                    var ammoItem = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(bullet.ammo().itemId());
                    if (ammoItem == null || ammoItem == net.minecraft.world.item.Items.AIR) {
                        throw new AssertionError("Missing ammo " + bullet.ammo().itemId());
                    }
                    inventory.clearContent();
                    var stack = new net.minecraft.world.item.ItemStack(gun);
                    inventory.setItem(0, stack);
                    inventory.selected = 0;
                    // A dedicated ammo slot is enough for all ordinary magazines in this test.
                    inventory.setItem(1, new net.minecraft.world.item.ItemStack(ammoItem, 64));
                    var tag = stack.getOrCreateTag();
                    tag.putBoolean("eqipped", true);
                    tag.putString(magazine.nbtTypeKey(), bullet.legacyName());
                    gunMethod("setGunState").invoke(gun, stack, mode.configIndex(),
                            com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                    var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack,
                            mode.configIndex())).orElseThrow();
                    gunMethod("beginReloadOrInspect").invoke(gun, player, stack, parts);
                    int sourceItems = (int) Math.ceil((double) magazine.capacity() / bullet.ammoCount());
                    int expected = Math.min(magazine.capacity(), 64 * bullet.ammoCount());
                    for (int tick = 0; tick < 3000; tick++) {
                        gunMethod("tickLegacyGunRuntime").invoke(gun, player, stack, parts);
                        if (gunMethod("gunState").invoke(gun, stack, mode.configIndex())
                                == com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE) break;
                    }
                    if (tag.getInt(magazine.nbtCountKey()) != expected
                            || tag.getInt(magazine.nbtBeforeReloadKey()) != 0
                            || inventory.getItem(1).getCount() != Math.max(0, 64 - sourceItems)) {
                        throw new AssertionError(config.legacyName() + " config " + mode.configIndex()
                                + " reload failed: " + tag + "; inventory=" + inventory.getItem(1));
                    }
                    checked++;
                }
            }
            if (checked < 40) throw new AssertionError("Insufficient ordinary reload coverage: " + checked);
        } finally {
            inventory.clearContent();
            com.hbm.ntm.network.HbmServerKeybinds.clear(player);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void akimboTriggersConsumeOnlyTheirOwnMagazine(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = player.getInventory();
        inventory.clearContent();
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_UZI_AKIMBO.get());
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        inventory.setItem(0, stack);
        inventory.selected = 0;
        player.setPos(helper.absoluteVec(new Vec3(1, 2, 1)));
        player.setXRot(-45);
        var tag = stack.getOrCreateTag();
        tag.putBoolean("eqipped", true);
        for (int index = 0; index < 2; index++) {
            tag.putString("magtype" + index, "p9_sp");
            tag.putInt("magcount" + index, 30);
            gunMethod("setGunState").invoke(gun, stack, index, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
        }
        com.hbm.ntm.network.HbmServerKeybinds.handle(player, com.hbm.ntm.network.HbmKeybind.GUN_PRIMARY, true);
        com.hbm.ntm.network.HbmServerKeybinds.handle(player, com.hbm.ntm.network.HbmKeybind.GUN_PRIMARY, false);
        if (tag.getInt("magcount0") != 29 || tag.getInt("magcount1") != 30) {
            throw new AssertionError("Primary akimbo trigger consumed wrong magazine: " + tag);
        }
        com.hbm.ntm.network.HbmServerKeybinds.handle(player, com.hbm.ntm.network.HbmKeybind.GUN_SECONDARY, true);
        com.hbm.ntm.network.HbmServerKeybinds.handle(player, com.hbm.ntm.network.HbmKeybind.GUN_SECONDARY, false);
        if (tag.getInt("magcount0") != 29 || tag.getInt("magcount1") != 29) {
            throw new AssertionError("Secondary akimbo trigger consumed wrong magazine: " + tag);
        }
        inventory.clearContent();
        com.hbm.ntm.network.HbmServerKeybinds.clear(player);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void carriedGunsDoNotStopHeldGunLoop(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var field = com.hbm.ntm.item.SednaGunItem.class.getDeclaredField("LEGACY_CONTINUOUS_FIRE_SOUNDS");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var sounds = (java.util.Map<Integer, com.hbm.ntm.sound.AudioWrapper>) field.get(null);
        class ProbeAudio extends com.hbm.ntm.sound.AudioWrapper {
            int queries;
            int stops;
            @Override public boolean isPlaying() { queries++; return stops == 0; }
            @Override public void stopSound() { stops++; }
        }
        var probe = new ProbeAudio();
        var previous = sounds.put(player.getId(), probe);
        try {
            int checked = 0;
            for (var config : com.hbm.ntm.bullet.LegacySednaGunConfigs.all()) {
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, config.legacyName()));
                if (!(item instanceof com.hbm.ntm.item.SednaGunItem gun)) {
                    throw new AssertionError("Missing registered gun " + config.legacyName());
                }
                var stack = new net.minecraft.world.item.ItemStack(item);
                gunMethod("tickLegacyContinuousFireSound").invoke(gun, stack, helper.getLevel(), player, false);
                if (probe.queries != 0 || probe.stops != 0 || sounds.get(player.getId()) != probe) {
                    throw new AssertionError("Carried gun interfered with held gun loop: " + config.legacyName());
                }
                checked++;
            }
            if (checked < 60) throw new AssertionError("Insufficient carried gun coverage: " + checked);
            var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_GREASEGUN.get());
            gunMethod("tickLegacyContinuousFireSound").invoke(stack.getItem(), stack, helper.getLevel(), player, true);
            if (probe.stops != 1 || sounds.containsKey(player.getId())) {
                throw new AssertionError("Selected ordinary gun no longer stops previous loop");
            }
        } finally {
            sounds.remove(player.getId());
            if (previous != null) sounds.put(player.getId(), previous);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void carriedTauDoesNotStopHeldTauChargeLoop(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var field = com.hbm.ntm.item.TauCannonItem.class.getDeclaredField("TAU_CHARGE_SOUNDS");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var sounds = (java.util.Map<Integer, com.hbm.ntm.sound.AudioWrapper>) field.get(null);
        class ProbeAudio extends com.hbm.ntm.sound.AudioWrapper {
            int stops;
            @Override public void stopSound() { stops++; }
        }
        var probe = new ProbeAudio();
        var previous = sounds.put(player.getId(), probe);
        try {
            var tau = (com.hbm.ntm.item.TauCannonItem) com.hbm.ntm.registry.ModItems.GUN_TAU.get();
            var tick = com.hbm.ntm.item.TauCannonItem.class.getDeclaredMethod("tickTauChargeSound",
                    net.minecraft.world.item.ItemStack.class, net.minecraft.world.level.Level.class,
                    net.minecraft.world.entity.Entity.class, boolean.class);
            tick.setAccessible(true);
            var carried = new net.minecraft.world.item.ItemStack(tau);
            tick.invoke(tau, carried, helper.getLevel(), player, false);
            if (probe.stops != 0 || sounds.get(player.getId()) != probe) {
                throw new AssertionError("Carried Tau interrupted the selected Tau charge loop");
            }
            tick.invoke(tau, carried, helper.getLevel(), player, true);
            if (probe.stops != 1 || sounds.containsKey(player.getId())) {
                throw new AssertionError("Selected idle Tau did not stop the previous charge loop");
            }
        } finally {
            sounds.remove(player.getId());
            if (previous != null) sounds.put(player.getId(), previous);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void durabilityHudUsesSourceModMultipliersPerConfig(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        Object[][] cases = {
                {com.hbm.ntm.registry.ModItems.GUN_PEPPERBOX.get(), new int[0], 1.0F},
                {com.hbm.ntm.registry.ModItems.GUN_PEPPERBOX.get(), new int[] {101}, 2.0F},
                {com.hbm.ntm.registry.ModItems.GUN_GREASEGUN.get(), new int[] {206}, 3.0F},
                {com.hbm.ntm.registry.ModItems.GUN_GREASEGUN.get(), new int[] {103, 206}, 6.0F},
                {com.hbm.ntm.registry.ModItems.GUN_UZI.get(), new int[] {215}, 5.0F},
                {com.hbm.ntm.registry.ModItems.GUN_UZI_AKIMBO.get(), new int[] {215}, 5.0F}
        };
        for (Object[] row : cases) {
            var stack = new net.minecraft.world.item.ItemStack((net.minecraft.world.item.Item) row[0]);
            var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
            var tag = stack.getOrCreateTag();
            for (var mode : gun.gunConfig().configs()) {
                int index = mode.configIndex();
                // Distinct source mods on each hand expose accidental reuse of the primary config.
                int[] mods = index == 0 ? (int[]) row[1] : new int[] {107};
                float multiplier = index == 0 ? (Float) row[2] : 2.0F;
                tag.putIntArray("KEY_MOD_LIST_" + index, mods);
                for (float fraction : new float[] {0.0F, 0.26F, 0.5F, 0.76F, 1.0F}) {
                    tag.putFloat("wear_" + index, mode.durability() * multiplier * fraction);
                    // Source casts after float wear / evaluated durability, not after the idealized fraction.
                    int expected = (int) (50.0F * tag.getFloat("wear_" + index)
                            / (mode.durability() * multiplier));
                    if (gun.legacyHudDurabilityLoss(stack, mode) != expected) {
                        throw new AssertionError("Wrong modified HUD durability for " + gun.gunConfig().legacyName()
                                + " config " + index + " at " + fraction);
                    }
                    var component = gun.legacyHudComponents(stack, player).stream()
                            .filter(value -> value.configIndex() == index
                                    && value.componentName().contains("DURABILITY")).findFirst().orElseThrow();
                    if (component.durabilityLoss() != expected) {
                        throw new AssertionError("List HUD and scalar HUD disagree for config " + index);
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void refurbishedGreasegunUsesItsSourceCasingTick(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_GREASEGUN.get());
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        var tag = stack.getOrCreateTag();
        tag.putString("magtype0", "p9_sp");
        tag.putInt("magcount0", 20);
        for (boolean refurbished : new boolean[] {false, true}) {
            tag.putIntArray("KEY_MOD_LIST_0", refurbished ? new int[] {206} : new int[0]);
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
            gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.COOLDOWN);
            tag.putInt("lastanim_0", 3);
            for (boolean aiming : new boolean[] {false, true}) {
                tag.putBoolean("aiming", aiming);
                for (int elapsed = 0; elapsed <= 3; elapsed++) {
                    tag.putInt("animtimer_0", elapsed);
                    player.getRandom().setSeed(710L);
                    var expected = RandomSource.create(710L);
                    // Actual casing creation draws two spin and three motion Gaussians.
                    if (elapsed == (refurbished ? 1 : 2)) {
                        for (int draw = 0; draw < 5; draw++) expected.nextGaussian();
                    }
                    gunMethod("playLegacyCycleOrchestra").invoke(gun, player, stack, parts);
                    if (player.getRandom().nextLong() != expected.nextLong()) {
                        throw new AssertionError("Wrong casing dispatch at " + elapsed + ", refurbished="
                                + refurbished + ", aiming=" + aiming);
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void engineChangesPreserveOnlyMatchingFuelOrEnergy(GameTestHelper helper) {
        String[] engines = {"", "diesel", "aviation", "electric", "turbo"};
        for (int before = 0; before < engines.length; before++) {
            for (int after = 0; after < engines.length; after++) {
                for (boolean canistersBefore : new boolean[] {false, true}) {
                    for (boolean canistersAfter : new boolean[] {false, true}) {
                        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_DRILL.get());
                        installEngineMods(stack, engines[before], canistersBefore);
                        // Empty selection returns before restore in the source. Keep a
                        // source-backed drill bit installed so engine removal takes restore.
                        stack.getOrCreateTag().putInt("magcount0", before == 3 ? 1_200_000 : 7000);
                        stack.getOrCreateTag().putInt("magcount1", 73);
                        // A stale NBT type must never define an engine's actual type.
                        stack.getOrCreateTag().putString("magtype0", "DIESEL");
                        installEngineMods(stack, engines[after], canistersAfter);
                        int capacity = (after == 3 ? 1_000_000 : 4000) * (canistersAfter ? 3 : 1);
                        int expected = before == after ? Math.min(before == 3 ? 1_200_000 : 7000, capacity) : 0;
                        if (before == 0 && after == 0 && !canistersBefore && !canistersAfter) expected = 7000;
                        if (stack.getOrCreateTag().getInt("magcount0") != expected
                                || stack.getOrCreateTag().getInt("magcount1") != 73) {
                            throw new AssertionError("Engine " + before + " -> " + after + ", canisters "
                                    + canistersBefore + " -> " + canistersAfter + ": " + stack.getTag());
                        }
                    }
                }
            }
        }
        // A source changedMagState hook clamps negative amounts too.
        var negative = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_DRILL.get());
        negative.getOrCreateTag().putInt("magcount0", -4);
        installEngineMods(negative, "", true);
        if (negative.getTag().getInt("magcount0") != 0) throw new AssertionError("Negative engine amount survived");
        helper.succeed();
    }

    private static void installEngineMods(net.minecraft.world.item.ItemStack gun, String engine, boolean canisters) {
        var mods = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
        mods.add(legacyItem("weapon_mod_special_drill_hss"));
        if (!engine.isEmpty()) mods.add(legacyItem("weapon_mod_special_engine_" + engine));
        if (canisters) mods.add(legacyItem("weapon_mod_special_canisters"));
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(gun, 0,
                mods.toArray(net.minecraft.world.item.ItemStack[]::new));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void magazineModsKeepSourceTypeAndConfigOwnership(GameTestHelper helper) {
        var stack = new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.GUN_UZI_AKIMBO.get());
        var tag = stack.getOrCreateTag();
        tag.putString("magtype0", "p9_sp");
        tag.putString("magtype1", "p9_sp");
        tag.putInt("magcount0", 40);
        tag.putInt("magcount1", 17);
        var silencer = legacyItem("weapon_mod_special_silencer");
        var stackMag = legacyItem("weapon_mod_special_stack_mag");
        // No source changedMagState hook: cosmetic installs must leave amount alone.
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 0, silencer);
        assertMagazineCounts(stack, 40, 17);
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 0, silencer, stackMag);
        assertMagazineCounts(stack, 40, 17); // 30 * 3 / 2 = 45.
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 0, silencer);
        assertMagazineCounts(stack, 30, 17); // Removing StackMag triggers restore.
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 1, legacyItem("weapon_mod_caliber_p45"));
        assertMagazineCounts(stack, 30, 0); // 9mm cannot become .45 rounds.
        tag.putString("magtype1", "p45_fmj");
        tag.putInt("magcount1", 23);
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 1,
                legacyItem("weapon_mod_caliber_p45"), silencer, stackMag);
        assertMagazineCounts(stack, 30, 23);
        tag.putInt("magcount1", 35);
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 1,
                legacyItem("weapon_mod_caliber_p45"), silencer);
        assertMagazineCounts(stack, 30, 24);
        // Source early return when nothing remains installed, and direct
        // uninstall, do not invent a restore operation.
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 1);
        assertMagazineCounts(stack, 30, 24);
        com.hbm.ntm.bullet.SednaWeaponModInstallManager.uninstall(stack, 0);
        assertMagazineCounts(stack, 30, 24);
        helper.succeed();
    }

    private static void assertMagazineCounts(net.minecraft.world.item.ItemStack stack, int primary, int secondary) {
        if (stack.getOrCreateTag().getInt("magcount0") != primary || stack.getTag().getInt("magcount1") != secondary) {
            throw new AssertionError("Expected independent magazines " + primary + "/" + secondary + ": " + stack.getTag());
        }
    }

    private static net.minecraft.world.item.ItemStack legacyItem(String name) {
        var item = com.hbm.ntm.registry.ModItems.legacyItem(name);
        if (item == null) throw new AssertionError("Missing source item " + name);
        return new net.minecraft.world.item.ItemStack(item.get());
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void bayonetInspectUsesAnimationTickAndOverridesBaseSounds(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var previous = player.position();
        var origin = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, 4, 4)));
        var target = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        if (target == null) throw new AssertionError("Missing zombie");
        target.setNoAi(true);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target.moveTo(origin.x, origin.y, origin.z + 2, 0, 0);
        helper.getLevel().addFreshEntity(target);
        var sounds = new java.util.ArrayList<String>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = event ->
                sounds.add(event.getSound().value().getLocation().toString());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            player.moveTo(origin.x, origin.y, origin.z, 0, 0);
            for (String name : new String[] {"gun_carbine", "gun_mas36"}) {
                var stack = legacyItem(name);
                var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                var tag = stack.getOrCreateTag();
                var plainParts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                tag.putInt("lastanim_0", 10);
                sounds.clear();
                for (int elapsed = 0; elapsed <= 31; elapsed++) {
                    tag.putInt("animtimer_0", elapsed);
                    gunMethod("playLegacyInspectOrchestra").invoke(gun, player.level(), player, stack, plainParts);
                }
                var plainSounds = new java.util.HashSet<>(sounds);
                if (plainSounds.isEmpty()) throw new AssertionError("Ordinary inspect must play source sounds");
                com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 0, legacyItem("weapon_mod_special_bayonet"));
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                for (boolean reloadInspect : new boolean[] {false, true}) {
                    player.setYRot(0);
                    player.setXRot(0);
                    player.getInventory().clearContent();
                    player.getInventory().setItem(0, stack);
                    player.getInventory().selected = 0;
                    tag.putBoolean("eqipped", true);
                    tag.putInt("magcount0", 64); // Full: R enters INSPECT rather than reload.
                    tag.putInt("lastanim_0", 3);
                    tag.putBoolean("aiming", true);
                    gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                    if (reloadInspect) {
                        gunMethod("beginReloadOrInspect").invoke(gun, player, stack, parts);
                    } else {
                        tag.putBoolean("mouse2_0", false);
                        gunMethod("handleSecondaryKey").invoke(gun, player, stack, parts, 0, true);
                    }
                    if (tag.getBoolean("aiming") || tag.getInt("lastanim_0") != 10) {
                        throw new AssertionError("Bayonet must start INSPECT and clear aim: " + tag);
                    }
                    // Decouple countdown from animation to prove orchestra timing,
                    // not the old pending/countdown condition, owns the hit.
                    tag.putInt("timer_0", 100);
                    target.setHealth(40);
                    target.invulnerableTime = 0;
                    target.setDeltaMovement(0.1, 0.2, 0.3);
                    sounds.clear();
                    for (int elapsed = 0; elapsed <= 31; elapsed++) {
                        if (elapsed == 15) {
                            var hit = com.hbm.ntm.util.RayTraceUtil.getMouseOver(player, 3.0D);
                            if (!(hit instanceof net.minecraft.world.phys.EntityHitResult entityHit)
                                    || entityHit.getEntity() != target) {
                                throw new AssertionError("Bayonet fixture misses target: " + hit.getType()
                                        + " at " + hit.getLocation() + ", eyes="
                                        + player.getEyePosition() + ", view=" + player.getViewVector(1)
                                        + ", target=" + target.getBoundingBox() + ", alive=" + target.isAlive()
                                        + ", pickable=" + target.isPickable());
                            }
                        }
                        gunMethod("tickLegacyGunRuntime").invoke(gun, player, stack, parts);
                        assertNear(target.getHealth(), elapsed < 15 ? 40 : 25,
                                name + " source bayonet damage at animation tick " + elapsed);
                        if (elapsed == 15) {
                            assertNear(target.getDeltaMovement().x, 0.2, "bayonet horizontal X momentum");
                            assertNear(target.getDeltaMovement().z, 0.6, "bayonet horizontal Z momentum");
                            assertNear(target.getDeltaMovement().y, 0.2, "bayonet vertical momentum");
                        }
                    }
                    if (sounds.isEmpty() || sounds.stream().anyMatch(plainSounds::contains)) {
                        throw new AssertionError("Bayonet delegated ordinary inspection audio: " + sounds);
                    }
                }
            }
            // Hangman's source orchestra, separately from SMACK_A_FUCKER,
            // owns its 10-damage gunstock hit one tick after a bayonet.
            var hangman = legacyItem("gun_hangman");
            var gun = (com.hbm.ntm.item.SednaGunItem) hangman.getItem();
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, hangman, 0)).orElseThrow();
            target.setHealth(40);
            target.invulnerableTime = 0;
            player.setYRot(0);
            player.setXRot(0);
            player.getInventory().setItem(0, hangman);
            sounds.clear();
            hangman.getOrCreateTag().putInt("lastanim_0", 10);
            for (int elapsed = 0; elapsed <= 40; elapsed++) {
                hangman.getOrCreateTag().putInt("animtimer_0", elapsed);
                gunMethod("playLegacyInspectOrchestra").invoke(gun, player.level(), player, hangman, parts);
                assertNear(target.getHealth(), elapsed < 16 ? 40 : 30, "Hangman source gunstock hit tick " + elapsed);
            }
            if (!sounds.stream().filter(sound -> sound.startsWith(HbmNtm.MOD_ID + ":"))
                    .toList().equals(java.util.List.of(HbmNtm.MOD_ID + ":weapon.fire.smack"))) {
                throw new AssertionError("Hangman must use its source smack sound: " + sounds);
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
            target.discard();
            player.getInventory().clearContent();
            player.moveTo(previous.x, previous.y, previous.z);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void bayonetSecondaryUsesSourceLastAnimationGuard(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        for (String name : new String[] {"gun_carbine", "gun_mas36", "gun_hangman"}) {
            var stack = legacyItem(name);
            if (!name.equals("gun_hangman")) {
                com.hbm.ntm.bullet.SednaWeaponModInstallManager.install(stack, 0, legacyItem("weapon_mod_special_bayonet"));
            }
            var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
            for (var state : com.hbm.ntm.bullet.SednaGunConfig.GunState.values()) {
                for (int lastAnimation : new int[] {0, 3, 5, 10}) {
                    var tag = stack.getOrCreateTag();
                    gunMethod("setGunState").invoke(gun, stack, 0, state);
                    tag.putInt("lastanim_0", lastAnimation);
                    tag.putInt("animtimer_0", 77);
                    tag.putBoolean("mouse2_0", false);
                    gunMethod("handleSecondaryKey").invoke(gun, player, stack, parts, 0, true);
                    boolean expected = state == com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE || lastAnimation == 3;
                    if ((tag.getInt("animtimer_0") == 0) != expected) {
                        throw new AssertionError(name + " incorrect secondary guard for " + state + "/" + lastAnimation);
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void orchestraSoundsMatchSourcePhaseTickVolumeAndPitch(GameTestHelper helper) throws Exception {
        record Sound(int tick, String name, float volume, float pitch) {}
        record Sample(String owner, int animation, String method, java.util.List<Sound> expected) {}
        var reloadSounds = java.util.List.of(new Sound(15, "GUN_LATCH_OPEN", 1, 1),
                new Sound(35, "GUN_IMPACT", .5F, 1), new Sound(60, "GUN_REVOLVER_CLOSE", 1, .75F),
                new Sound(70, "GUN_CANISTER_INSERT", 1, 1), new Sound(85, "GUN_VALVE", 1, 1));
        var samples = java.util.List.of(
                new Sample("gun_carbine", 10, "playLegacyInspectOrchestra", java.util.List.of(
                        new Sound(6, "GUN_REVOLVER_CLOSE", 1, 1), new Sound(30, "GUN_REVOLVER_CLOSE", 1, .9F))),
                new Sample("gun_amat", 9, "playLegacyEquipOrchestra", java.util.List.of(
                        new Sound(10, "GUN_REVOLVER_COCK", .5F, 1.25F), new Sound(15, "GUN_REVOLVER_CLOSE", .5F, 1.25F))),
                new Sample("gun_mk108", 9, "playLegacyEquipOrchestra", java.util.List.of()),
                new Sample("gun_bolter", 10, "playLegacyInspectOrchestra", java.util.List.of()),
                new Sample("gun_m2", 10, "playLegacyInspectOrchestra", java.util.List.of(
                        new Sound(3, "hbm:weapon.reload.m2_shift", .5F, .92F),
                        new Sound(16, "GUN_LATCH_OPEN", .45F, 1.12F),
                        new Sound(25, "hbm:weapon.reload.m2_cover", .38F, 1.15F),
                        new Sound(29, "hbm:weapon.reload.m2_shift", .55F, 1.05F),
                        new Sound(42, "hbm:weapon.reload.m2_check", .57F, 1),
                        new Sound(56, "hbm:weapon.reload.m2_shift", .45F, .85F))),
                new Sample("gun_m2", 9, "playLegacyEquipOrchestra", java.util.List.of(
                        new Sound(0, "hbm:weapon.reload.m2_equip", .83F, 1),
                        new Sound(8, "GUN_LATCH_OPEN", .55F, .87F),
                        new Sound(16, "hbm:weapon.reload.m2_bipod", .84F, 1))),
                new Sample("gun_missile_launcher", 10, "playLegacyInspectOrchestra", java.util.List.of(
                        new Sound(0, "GUN_BOLT_OPEN", 1, .9F), new Sound(27, "GUN_BOLT_CLOSE", 1, .9F))),
                new Sample("gun_spas12", 6, "playLegacyCycleOrchestra", java.util.List.of(
                        new Sound(8, "GUN_SHOTGUN_COCK", 1, 1))),
                new Sample("gun_congolake", 1, "playLegacyReloadOrchestra", java.util.List.of(
                        new Sound(0, "GUN_GRENADE_RELOAD", 1, 1))),
                new Sample("gun_am180", 0, "playLegacyReloadOrchestra", java.util.List.of(
                        new Sound(6, "GUN_MAG_REMOVE", 1, 1), new Sound(26, "GUN_IMPACT", .25F, 1),
                        new Sound(48, "GUN_MAG_INSERT", 1, 1), new Sound(54, "GUN_PISTOL_COCK", 1, .9F))),
                new Sample("gun_am180", 11, "playLegacyJammedOrchestra", java.util.List.of(
                        new Sound(6, "GUN_PISTOL_COCK", 1, .8F), new Sound(20, "GUN_PISTOL_COCK", 1, 1))),
                new Sample("gun_am180", 10, "playLegacyInspectOrchestra", java.util.List.of(
                        new Sound(6, "GUN_MAG_REMOVE", 1, 1), new Sound(53, "GUN_MAG_INSERT", 1, 1))),
                new Sample("gun_stg77", 0, "playLegacyReloadOrchestra", java.util.List.of(
                        new Sound(0, "GUN_REVOLVER_CLOSE", 1, .9F), new Sound(16, "GUN_MAG_REMOVE", 1, 1),
                        new Sound(32, "GUN_IMPACT", .25F, 1.25F), new Sound(38, "GUN_MAG_INSERT", 1, 1),
                        new Sound(43, "GUN_REVOLVER_CLOSE", 1, 1))),
                new Sample("gun_stg77", 10, "playLegacyInspectOrchestra", java.util.List.of(
                        new Sound(0, "GUN_REVOLVER_CLOSE", 1, .9F), new Sound(11, "GUN_MAG_SMALL_REMOVE", 1, 1),
                        new Sound(72, "GUN_MAG_SMALL_INSERT", 1, 1), new Sound(84, "GUN_REVOLVER_CLOSE", 1, 1))),
                new Sample("gun_flamer", 0, "playLegacyReloadOrchestra", reloadSounds),
                new Sample("gun_flamer_daybreaker", 0, "playLegacyReloadOrchestra", reloadSounds),
                new Sample("gun_drill", 0, "playLegacyReloadOrchestra", reloadSounds));
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var actual = new java.util.ArrayList<Sound>();
        var currentTick = new java.util.concurrent.atomic.AtomicInteger();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = event ->
                actual.add(new Sound(currentTick.get(), event.getSound().value().getLocation().toString(),
                        event.getNewVolume(), event.getNewPitch()));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            for (var sample : samples) {
                var stack = legacyItem(sample.owner());
                var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                var tag = stack.getOrCreateTag();
                tag.putInt("lastanim_0", sample.animation());
                gunMethod("setGunState").invoke(gun, stack, 0, sample.animation() == 11
                        ? com.hbm.ntm.bullet.SednaGunConfig.GunState.JAMMED
                        : sample.animation() == 6 ? com.hbm.ntm.bullet.SednaGunConfig.GunState.COOLDOWN
                        : com.hbm.ntm.bullet.SednaGunConfig.GunState.RELOADING);
                actual.clear();
                for (int elapsed = 0; elapsed <= 130; elapsed++) {
                    currentTick.set(elapsed);
                    tag.putInt("animtimer_0", elapsed);
                    if (sample.method().equals("playLegacyCycleOrchestra")) {
                        gunMethod(sample.method()).invoke(gun, player, stack, parts);
                    } else {
                        gunMethod(sample.method()).invoke(gun, player.level(), player, stack, parts);
                    }
                }
                var expected = sample.expected().stream().map(sound -> new Sound(sound.tick(),
                        com.hbm.ntm.sound.LegacySoundIds.resolveEvent(sound.name()).getLocation().toString(),
                        sound.volume(), sound.pitch())).toList();
                if (!actual.equals(expected)) {
                    throw new AssertionError(sample.owner() + " " + sample.animation() + " source sounds "
                            + expected + ", actual " + actual);
                }
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void multiRoundBeltsReevaluateAmmoAfterEachShot(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = player.getInventory();
        try {
            for (int storage = 0; storage < 3; storage++) {
                inventory.clearContent();
                var stack = legacyItem("gun_minigun");
                stack.getOrCreateTag().putIntArray("KEY_MOD_LIST_0", new int[] {208});
                inventory.setItem(0, stack);
                inventory.selected = 0;
                var ammo = new net.minecraft.world.item.ItemStack[] {
                        legacyItem("ammo_standard_r762_sp"), legacyItem("ammo_standard_r762_fmj"),
                        legacyItem("ammo_standard_r762_ap")};
                net.minecraft.world.item.ItemStack bag = net.minecraft.world.item.ItemStack.EMPTY;
                if (storage == 0) {
                    for (int i = 0; i < ammo.length; i++) inventory.setItem(i + 1, ammo[i]);
                } else {
                    bag = legacyItem(storage == 1 ? "ammo_bag" : "ammo_bag_infinite");
                    com.hbm.ntm.util.HbmItemStackUtil.setStacksToNbt(bag, ammo, false);
                    inventory.setItem(1, bag);
                }
                var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                var before = projectileIds(helper);
                gunMethod("clickReceiver").invoke(gun, player, stack, parts);
                var spawned = newProjectiles(helper, before);
                try {
                    var expected = storage == 2 ? java.util.List.of("r762_sp", "r762_sp", "r762_sp")
                            : java.util.List.of("r762_sp", "r762_fmj", "r762_ap");
                    var actual = spawned.stream().map(bullet -> bullet.config().legacyName()).toList();
                    if (!actual.equals(expected)) {
                        throw new AssertionError("Mixed belt storage " + storage + " expected " + expected + ", got " + actual);
                    }
                    float expectedWear = 0;
                    for (var bullet : spawned) expectedWear += bullet.config().wear();
                    assertNear(stack.getTag().getFloat("wear_0"), expectedWear, "Mixed belt wear uses actual ammo");
                    if (storage == 0) {
                        for (int i = 1; i <= 3; i++) if (!inventory.getItem(i).isEmpty()) throw new AssertionError("Belt round not consumed");
                    } else {
                        var slots = com.hbm.ntm.util.HbmItemStackUtil.readStacksFromNbt(bag, com.hbm.ntm.item.AmmoBagItem.SLOT_COUNT);
                        for (int i = 0; i < 3; i++) {
                            if ((storage == 2 && slots.get(i).getCount() != 1)
                                    || (storage == 1 && !slots.get(i).isEmpty())) throw new AssertionError("Incorrect bag consumption");
                        }
                    }
                    if (storage != 2 && !stack.getTag().getString("magtype").equals("r762_ap")) {
                        throw new AssertionError("Belt type cache did not follow last source round: " + stack.getTag());
                    }
                } finally {
                    spawned.forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
        } finally {
            inventory.clearContent();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void burstRechecksLastRoundAfterAmmoConservation(GameTestHelper helper) throws Exception {
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = player.getInventory();
        boolean observedConservation = false;
        try {
            inventory.clearContent();
            for (boolean armor : new boolean[] {false, true}) {
                if (armor) {
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, legacyItem("trenchmaster_helmet"));
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, legacyItem("trenchmaster_plate"));
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, legacyItem("trenchmaster_legs"));
                    player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, legacyItem("trenchmaster_boots"));
                    if (!com.hbm.ntm.item.TrenchmasterArmorItem.hasTrenchmasterFullSet(player)) throw new AssertionError("Armor fixture incomplete");
                }
                for (int seed = 0; seed < (armor ? 24 : 1); seed++) {
                    var stack = legacyItem("gun_uzi");
                    inventory.setItem(0, stack);
                    inventory.selected = 0;
                    var tag = stack.getOrCreateTag();
                    tag.putString("magtype0", "p9_sp");
                    tag.putInt("magcount0", 1);
                    tag.putIntArray("KEY_MOD_LIST_0", new int[] {2}); // Source test multi: rounds * 3.
                    var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                    var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                    gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                    player.getRandom().setSeed(seed);
                    var before = projectileIds(helper);
                    gunMethod("clickReceiver").invoke(gun, player, stack, parts);
                    var spawned = newProjectiles(helper, before);
                    try {
                        if (spawned.size() < 1 || spawned.size() > 3 || (!armor && spawned.size() != 1)
                                || tag.getInt("magcount0") < 0 || tag.getInt("magcount0") > 1) {
                            throw new AssertionError("Burst consumed phantom rounds or ignored source conservation: " + tag);
                        }
                        assertNear(tag.getFloat("wear_0"), spawned.size() * LegacySednaRuntimeBulletConfigs.P9_SP.wear(),
                                "Every conserved shot still wears the gun");
                        if (armor && spawned.size() > 1) observedConservation = true;
                    } finally {
                        spawned.forEach(net.minecraft.world.entity.Entity::discard);
                    }
                }
            }
            if (!observedConservation) throw new AssertionError("Burst stayed capped at initial count despite source ammo conservation");
        } finally {
            inventory.clearContent();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void zeroProjectileRoundStillConsumesAndWears(GameTestHelper helper) throws Exception {
        var awards = new java.util.concurrent.atomic.AtomicInteger();
        // Forge FakePlayer.awardStat is intentionally a no-op; observe the
        // production award call instead of expecting its statistics file to change.
        var player = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[GunRoundCheck]")) {
            @Override
            @SuppressWarnings("rawtypes")
            public void awardStat(net.minecraft.stats.Stat stat, int amount) {
                if (stat == com.hbm.ntm.registry.LegacyHbmStatistics.bulletsFired()) awards.addAndGet(amount);
            }
        };
        var stack = legacyItem("gun_uzi");
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        var tag = stack.getOrCreateTag();
        tag.putString("magtype0", "p9_sp");
        tag.putInt("magcount0", 2);
        var source = LegacySednaRuntimeBulletConfigs.P9_SP;
        var empty = source.toBuilder().ballistics(source.velocity(), source.spread(), source.wear(), 0, 0).build();
        var roundClass = Class.forName("com.hbm.ntm.item.SednaGunItem$LoadedRound");
        var ctor = roundClass.getDeclaredConstructor(BulletConfig.class, int.class);
        ctor.setAccessible(true);
        var round = ctor.newInstance(empty, 2);
        var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
        var before = projectileIds(helper);
        int shots = (int) gunMethod("fireLimited").invoke(gun, player.level(), player, stack, parts, round, 1, false);
        if (shots != 1 || tag.getInt("magcount0") != 1 || !newProjectiles(helper, before).isEmpty()
                || awards.get() != 1) {
            throw new AssertionError("Source consumption/statistics must be outside the projectile loop: " + tag
                    + ", shots=" + shots + ", statistics calls=" + awards.get()
                    + ", projectile count=" + newProjectiles(helper, before).size());
        }
        assertNear(tag.getFloat("wear_0"), source.wear(), "Zero-projectile source round still wears gun");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void eachRoundSendsCycleBeforeProjectilesWithoutTickDuplicate(GameTestHelper helper) throws Exception {
        var player = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[GunPacketCheck]"));
        var actual = new java.util.ArrayList<String>();
        var before = projectileIds(helper);
        var wire = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket payload) {
                    var data = new net.minecraft.network.FriendlyByteBuf(payload.getData().copy());
                    try {
                        // Forge's SimpleChannel prefixes its registered message discriminator.
                        data.readVarInt();
                        var decoded = com.hbm.ntm.network.packet.LegacyItemAnimationPacket.decode(data);
                        if (data.isReadable()) throw new AssertionError("Unexpected animation payload suffix");
                        actual.add(decoded.animationType() + ":" + decoded.receiverIndex() + ":" + decoded.itemIndex()
                                + ":" + newProjectiles(helper, before).size());
                    } finally {
                        data.release();
                    }
                }
            }
        };
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(helper.getLevel().getServer(), wire, player);
        var inventory = player.getInventory();
        var soundProjectileCounts = new java.util.ArrayList<Integer>();
        var soundPitches = new java.util.ArrayList<Float>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> soundListener = event -> {
            soundProjectileCounts.add(newProjectiles(helper, before).size());
            soundPitches.add(event.getNewPitch());
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(soundListener);
        try {
            var stack = legacyItem("gun_uzi_akimbo");
            inventory.setItem(0, stack);
            inventory.selected = 0;
            var tag = stack.getOrCreateTag();
            tag.putString("magtype1", "p9_sp");
            tag.putInt("magcount1", 3);
            tag.putIntArray("KEY_MOD_LIST_1", new int[] {2});
            var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 1)).orElseThrow();
            gunMethod("setGunState").invoke(gun, stack, 1, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
            gunMethod("clickReceiver").invoke(gun, player, stack, parts);
            var expected = java.util.List.of("3:0:1:0", "3:0:1:1", "3:0:1:2");
            if (!actual.equals(expected) || tag.getInt("magcount1") != 0 || tag.getLong("animseq_1") != 3) {
                throw new AssertionError("Every round must send source rail before projectile spawn: " + actual + " " + tag);
            }
            if (!soundProjectileCounts.equals(java.util.List.of(1))) {
                throw new AssertionError("Normal burst sound must play once after first round: " + soundProjectileCounts);
            }
            gunMethod("syncLegacyClientAnimation").invoke(gun, player, stack, 0);
            if (!actual.equals(expected)) throw new AssertionError("Tick snapshot duplicated the last immediate round: " + actual);
            gunMethod("playLegacyAnimation").invoke(gun, stack, 1, 5);
            gunMethod("syncLegacyClientAnimation").invoke(gun, player, stack, 0);
            if (actual.size() != 4 || !actual.get(3).equals("5:0:1:3")) {
                throw new AssertionError("Non-fire animation after burst must still synchronize: " + actual);
            }
            for (int available : new int[] {2, 1}) {
                newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
                actual.clear();
                soundProjectileCounts.clear();
                soundPitches.clear();
                inventory.clearContent();
                com.hbm.ntm.item.SednaGunItem.clearServerRuntimeState(player.getUUID());
                stack = legacyItem("gun_spas12");
                inventory.setItem(0, stack);
                tag = stack.getOrCreateTag();
                tag.putString("magtype0", "g12_slug");
                tag.putInt("magcount0", available);
                gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                gunMethod("clickSpasSecondary").invoke(gun, player, stack, parts);
                expected = available == 2 ? java.util.List.of("3:0:0:0", "3:0:0:1") : java.util.List.of("3:0:0:0");
                if (!actual.equals(expected) || tag.getInt("magcount0") != 0
                        || !soundProjectileCounts.equals(java.util.List.of(available))) {
                    throw new AssertionError("SPAS secondary must send per round and sound once after burst: "
                            + actual + " sounds=" + soundProjectileCounts + " " + tag);
                }
                assertNear(soundPitches.get(0), available == 2 ? .9F : 1F, "Source SPAS pitch by actual rounds");
                gunMethod("syncLegacyClientAnimation").invoke(gun, player, stack, 0);
                if (!actual.equals(expected)) throw new AssertionError("SPAS tick duplicated last round: " + actual);
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(soundListener);
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
            inventory.clearContent();
            com.hbm.ntm.item.SednaGunItem.clearServerRuntimeState(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void noShieldFireCallbackRunsPerRoundWithSourceDamage(GameTestHelper helper) throws Exception {
        var sources = new java.util.ArrayList<net.minecraft.world.damagesource.DamageSource>();
        var amounts = new java.util.ArrayList<Float>();
        var spawnCounts = new java.util.ArrayList<Integer>();
        var before = projectileIds(helper);
        var player = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[NoShieldCheck]")) {
            @Override
            public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return true; }
            @Override
            public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
                sources.add(source); amounts.add(amount);
                spawnCounts.add(newProjectiles(helper, before).size());
                if (invulnerableTime != 0 || com.hbm.ntm.damage.EntityDamageUtil.allowSpecialCancel()) {
                    throw new AssertionError("Source self-fire must bypass i-frames and special cancellation");
                }
                return true;
            }
        };
        var inventory = player.getInventory();
        try {
            for (int scenario = 0; scenario < 3; scenario++) {
                sources.clear(); amounts.clear(); spawnCounts.clear();
                player.invulnerableTime = 10;
                com.hbm.ntm.player.HbmLivingProperties.setFire(player, 0);
                var stack = legacyItem("gun_panzerschreck");
                inventory.setItem(0, stack); inventory.selected = 0;
                var tag = stack.getOrCreateTag();
                int rounds = scenario == 2 ? 3 : 1;
                tag.putString("magtype0", "rocket_rpzb_he"); tag.putInt("magcount0", rounds);
                tag.putIntArray("KEY_MOD_LIST_0", scenario == 0 ? new int[] {2} : new int[] {204, 2});
                var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                // The shipped source RPZB magazine is capacity 1 and cannot conserve ammo.
                // A test-only capacity override exercises the shared per-round callback contract.
                if (scenario == 2) parts = testMagazineCapacity(parts, 3);
                gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                gunMethod("clickReceiver").invoke(gun, player, stack, parts);
                var spawned = newProjectiles(helper, before);
                int expectedDamageCalls = scenario == 0 ? 0 : rounds;
                if (spawned.size() != rounds || sources.size() != expectedDamageCalls || tag.getInt("magcount0") != 0
                        || com.hbm.ntm.player.HbmLivingProperties.getFire(player) != 100 * expectedDamageCalls) {
                    throw new AssertionError("No-shield callback count differs: rounds=" + spawned.size()
                            + ", calls=" + sources.size() + " " + tag);
                }
                for (int i = 0; i < sources.size(); i++) {
                    var source = sources.get(i);
                    if (!com.hbm.ntm.radiation.ModDamageSources.is(source, com.hbm.ntm.damage.DamageClass.FIRE)
                            || source.getDirectEntity() != player || source.getEntity() != player
                            || amounts.get(i) != 4F || spawnCounts.get(i) != i + 1) {
                        throw new AssertionError("No-shield source FIRE/attacker/amount/order mismatch: " + source);
                    }
                }
                spawned.forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
            inventory.clearContent();
            com.hbm.ntm.item.SednaGunItem.clearServerRuntimeState(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void follyRechecksSpinupAfterFirstRound(GameTestHelper helper) throws Exception {
        var player = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[FollyGateCheck]"));
        var inventory = player.getInventory();
        var before = projectileIds(helper);
        try {
            for (int scenario = 0; scenario < 6; scenario++) {
                var stack = legacyItem("gun_folly");
                inventory.setItem(0, stack); inventory.selected = 0;
                var tag = stack.getOrCreateTag();
                int amount = scenario == 5 ? 2 : 1;
                tag.putString("magtype0", "folly_sm"); tag.putInt("magcount0", amount);
                tag.putIntArray("KEY_MOD_LIST_0", new int[] {2});
                tag.putBoolean("aiming", scenario != 0);
                tag.putInt("lastanim_0", scenario == 1 ? 3 : 7);
                tag.putInt("animtimer_0", scenario == 2 ? 99 : 100);
                var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                if (scenario == 5) parts = testMagazineCapacity(parts, 2);
                gunMethod("setGunState").invoke(gun, stack, 0, scenario == 3
                        ? com.hbm.ntm.bullet.SednaGunConfig.GunState.RELOADING
                        : com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                gunMethod("clickReceiver").invoke(gun, player, stack, parts);
                var spawned = newProjectiles(helper, before);
                if (scenario < 4) {
                    if (!spawned.isEmpty() || tag.getInt("magcount0") != 1 || tag.getLong("animseq_0") != 0) {
                        throw new AssertionError("Folly bypassed aiming/SPINUP/100-tick/state gate: " + scenario + " " + tag);
                    }
                    if (scenario == 3 && !tag.getBoolean("cancel")) throw new AssertionError("Folly must still cancel reload");
                } else if (spawned.size() != 1 || tag.getLong("animseq_0") != 1 || tag.getInt("lastanim_0") != 3
                        || tag.getFloat("wear_0") != 0F || tag.getInt("magcount0") != amount - 1) {
                    throw new AssertionError("Folly must stop after first source CYCLE even with more ammo: " + tag
                            + ", projectiles=" + spawned.size());
                }
                spawned.forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
            inventory.clearContent();
            com.hbm.ntm.item.SednaGunItem.clearServerRuntimeState(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void lagInspectCallbackRepeatsPerRoundAndKeepsSourceWindow(GameTestHelper helper) throws Exception {
        var damageSources = new java.util.ArrayList<net.minecraft.world.damagesource.DamageSource>();
        var amounts = new java.util.ArrayList<Float>();
        var player = new net.minecraftforge.common.util.FakePlayer(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[LagCallbackCheck]")) {
            @Override
            public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return true; }
            @Override
            public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
                damageSources.add(source); amounts.add(amount);
                if (invulnerableTime != 0 || com.hbm.ntm.damage.EntityDamageUtil.allowSpecialCancel()) {
                    throw new AssertionError("LAG source self-hit must bypass i-frames/special cancel");
                }
                return true;
            }
        };
        var sounds = new java.util.ArrayList<Float>();
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = e -> sounds.add(e.getNewPitch());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        var before = projectileIds(helper);
        try {
            for (int elapsed : new int[] {20, 21, 59, 60}) {
                sounds.clear(); damageSources.clear(); amounts.clear();
                var stack = legacyItem("gun_lag");
                player.getInventory().setItem(0, stack);player.getInventory().selected = 0;
                var tag = stack.getOrCreateTag();
                tag.putString("magtype0", "p9_sp");tag.putInt("magcount0", 3);
                tag.putIntArray("KEY_MOD_LIST_0", new int[] {2});
                tag.putInt("lastanim_0", 10);tag.putInt("animtimer_0", elapsed);
                player.invulnerableTime = 10;
                var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
                var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
                gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                gunMethod("clickReceiver").invoke(gun, player, stack, parts);
                boolean selfHit = elapsed > 20 && elapsed < 60;
                var spawned = newProjectiles(helper, before);
                if (tag.getInt("magcount0") != 0 || tag.getFloat("wear_0") != 3F
                        || spawned.size() != (selfHit ? 0 : 3) || sounds.size() != (selfHit ? 4 : 1)
                        || damageSources.size() != (selfHit ? 3 : 0)
                        || tag.getLong("animseq_0") != (selfHit ? 0L : 3L)) {
                    throw new AssertionError("LAG callback window/burst mismatch @" + elapsed + " " + tag
                            + " spawned=" + spawned.size() + " damage=" + damageSources.size() + " sounds=" + sounds.size());
                }
                for (int i = 0; i < damageSources.size(); i++) {
                    var source = damageSources.get(i);
                    if (!com.hbm.ntm.radiation.ModDamageSources.is(source, com.hbm.ntm.damage.DamageClass.PHYSICAL)
                            || source.getEntity() != player || source.getDirectEntity() != player || amounts.get(i) != 1000F) {
                        throw new AssertionError("LAG self-hit lost source attacker/damage: " + source);
                    }
                }
                spawned.forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
            player.getInventory().clearContent();
            com.hbm.ntm.item.SednaGunItem.clearServerRuntimeState(player.getUUID());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void npcShotsFollowHeldPoseInsteadOfRetargeting(GameTestHelper helper) throws Exception {
        var shooter = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        var target = net.minecraft.world.entity.EntityType.PIG.create(helper.getLevel());
        shooter.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(4, 4, 4))));
        var stack = legacyItem("gun_uzi");
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        var before = projectileIds(helper);
        try {
            for (boolean left : new boolean[] {false, true}) for (boolean aim : new boolean[] {false, true}) {
                shooter.setLeftHanded(left);
                for (float yaw : new float[] {0, 90, -135}) for (float pitch : new float[] {-35, 0, 30}) {
                    shooter.setYRot(yaw); shooter.setXRot(pitch);
                    Vec3 firstOrigin = null;
                    for (int side : new int[] {-1, 1}) {
                        target.setPos(shooter.position().add(side * 15, 2, -side * 15));
                        var tag = stack.getOrCreateTag();
                        tag.putString("magtype0", "p9_sp");tag.putInt("magcount0", 1);
                        gunMethod("setAiming").invoke(gun, stack, aim);
                        gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                        shooter.getRandom().setSeed(681);
                        if (!gun.npcPressPrimary(shooter, target, stack)) throw new AssertionError("NPC did not fire");
                        var spawned = newProjectiles(helper, before);
                        if (spawned.size() != 1) throw new AssertionError("Expected one NPC projectile");
                        var bullet = spawned.get(0);
                        Vec3 direction = new Vec3(-Math.sin(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)),
                                -Math.sin(Math.toRadians(pitch)), Math.cos(Math.toRadians(yaw)) * Math.cos(Math.toRadians(pitch)));
                        if (bullet.getDeltaMovement().normalize().dot(direction) < .98) {
                            throw new AssertionError("NPC shot deviated from its held yaw/pitch toward the target");
                        }
                        // Source MK4 constructors own fresh projectile RNGs: shooter
                        // seeding does not make two shots' spread identical.
                        if (firstOrigin != null && !firstOrigin.equals(bullet.position())) {
                            throw new AssertionError("Moving target changed the held-pose muzzle origin");
                        }
                        firstOrigin = bullet.position();
                        spawned.forEach(net.minecraft.world.entity.Entity::discard);
                    }
                }
            }
        } finally {
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bulletRuntime")
    public static void npcNullInventoryReloadFillsAndPreservesType(GameTestHelper helper) throws Exception {
        var shooter = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        var target = net.minecraft.world.entity.EntityType.PIG.create(helper.getLevel());
        for (String name : new String[] {"gun_heavy_revolver", "gun_uzi"}) {
            var stack = legacyItem(name);
            var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
            if (!gun.supportsNpcGunRuntime(stack)) throw new AssertionError("Fixture is outside existing NPC support: " + name);
            var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
            var accessor = parts.getClass().getDeclaredMethod("magazine");accessor.setAccessible(true);
            var mag = (com.hbm.ntm.bullet.SednaMagazineConfig) accessor.invoke(parts);
            String second = mag.acceptedBulletConfigNames().get(1);
            for (int count : new int[] {0, 1}) {
                var tag = stack.getOrCreateTag();
                tag.putString(mag.nbtTypeKey(), second);tag.putInt(mag.nbtCountKey(), count);
                gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
                gunMethod("setAiming").invoke(gun, stack, true);
                gunMethod("setReloadCancel").invoke(gun, stack, true);
                if (!gun.npcBeginReload(stack)) throw new AssertionError("NPC reload failed");
                if (gun.legacyIsAiming(stack)) throw new AssertionError("Source reload clears NPC aiming");
                int duration = (int) gunMethod("timer").invoke(gun, stack, 0);
                for (int tick = 0; tick < duration; tick++) gun.tickNpcGunRuntime(shooter, target, stack, false);
                if (tag.getInt(mag.nbtCountKey()) != mag.capacity()
                        || !tag.getString(mag.nbtTypeKey()).equals(second)
                        || tag.getInt(mag.nbtBeforeReloadKey()) != count
                        || tag.getInt(mag.nbtAfterReloadKey()) != mag.capacity()
                        || (boolean) gunMethod("reloadCancel").invoke(gun, stack)
                        || gunMethod("gunState").invoke(gun, stack, 0) != com.hbm.ntm.bullet.SednaGunConfig.GunState.DRAWING) {
                    throw new AssertionError("Null-inventory reload did not fill/retain source state: " + tag);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void npcZeroProjectileRoundConsumesAndAnimatesEachRound(GameTestHelper helper) throws Exception {
        var shooter = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        var stack = legacyItem("gun_uzi");
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        var tag = stack.getOrCreateTag();
        tag.putString("magtype0", "p9_sp");tag.putInt("magcount0", 2);
        var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
        var accessor = parts.getClass().getDeclaredMethod("receiver");accessor.setAccessible(true);
        Object receiver = accessor.invoke(parts);
        receiver = testRecordField(receiver, "roundsPerCycle", 3);
        receiver = testRecordField(receiver, "splitProjectiles", .1F);
        parts = testRecordField(parts, "receiver", receiver);
        var before = projectileIds(helper);
        if (!(boolean) gunMethod("fireNpc").invoke(gun, shooter, stack, parts)
                || !newProjectiles(helper, before).isEmpty() || tag.getInt("magcount0") != 0
                || tag.getLong("animseq_0") != 2) {
            throw new AssertionError("NPC zero-projectile callbacks must consume/animate each available round: " + tag);
        }
        assertNear(tag.getFloat("wear_0"), 2 * LegacySednaRuntimeBulletConfigs.P9_SP.wear(), "NPC round wear");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void npcAiUsesSourceAccuracyAndInputEdgesEveryTick(GameTestHelper helper) throws Exception {
        var shooter = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        var target = net.minecraft.world.entity.EntityType.PIG.create(helper.getLevel());
        var stack = legacyItem("gun_uzi");
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        shooter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, stack);
        var goal = new com.hbm.ntm.entity.ai.SednaGunMobAttackGoal(shooter);
        if (!goal.requiresUpdateEveryTick()) throw new AssertionError("Source AI timers must run every tick");
        var press = goal.getClass().getDeclaredMethod("pressPrimary", com.hbm.ntm.item.SednaGunItem.class,
                net.minecraft.world.entity.LivingEntity.class, net.minecraft.world.item.ItemStack.class);
        press.setAccessible(true);
        var before = projectileIds(helper);
        try {
            var tag = stack.getOrCreateTag();tag.putString("magtype0", "p9_sp");tag.putInt("magcount0", 3);
            gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
            shooter.setYHeadRot(90);shooter.setXRot(12);shooter.getRandom().setSeed(173);
            var expected = RandomSource.create(173);
            float accuracy = 30F * (gun.npcHipfireSpread(stack) * 20F);
            float yaw = 90 + (expected.nextFloat() - .5F) * accuracy;
            float pitch = 12 + (expected.nextFloat() - .5F) * accuracy;
            press.invoke(goal, gun, target, stack);
            assertNear(shooter.getYRot(), yaw, "AI body yaw follows perturbed head");
            assertNear(shooter.getYHeadRot(), yaw, "AI source head accuracy");
            assertNear(shooter.getXRot(), pitch, "AI source pitch accuracy");
            gunMethod("setGunState").invoke(gun, stack, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
            press.invoke(goal, gun, target, stack);
            if (newProjectiles(helper, before).size() != 1 || tag.getInt("magcount0") != 2) {
                throw new AssertionError("Holding primary generated another press edge");
            }
            var second = legacyItem("gun_uzi");
            second.getOrCreateTag().putString("magtype0", "p9_sp");second.getOrCreateTag().putInt("magcount0", 2);
            gunMethod("setGunState").invoke(gun, second, 0, com.hbm.ntm.bullet.SednaGunConfig.GunState.IDLE);
            shooter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, second);
            press.invoke(goal, gun, target, second);
            if (newProjectiles(helper, before).size() != 2 || !gun.npcPrimaryHeld(stack) || !gun.npcPrimaryHeld(second)) {
                throw new AssertionError("NPC input state must be owned by each gun stack");
            }
            shooter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, stack);
            press.invoke(goal, gun, target, stack);
            if (newProjectiles(helper, before).size() != 2) throw new AssertionError("Returning to a held stack lost its input edge");
            goal.stop();
            press.invoke(goal, gun, target, stack);
            if (newProjectiles(helper, before).size() != 3) throw new AssertionError("Stop must release the NPC input edge");
        } finally {
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "bulletRuntime")
    public static void npcCooldownHonorsModeDryAutoAndReloadBranch(GameTestHelper helper) throws Exception {
        var shooter = net.minecraft.world.entity.EntityType.ZOMBIE.create(helper.getLevel());
        var target = net.minecraft.world.entity.EntityType.PIG.create(helper.getLevel());
        var stack = legacyItem("gun_uzi");
        var gun = (com.hbm.ntm.item.SednaGunItem) stack.getItem();
        var parts = ((java.util.Optional<?>) gunMethod("partsForMode").invoke(gun, stack, 0)).orElseThrow();
        var accessor = parts.getClass().getDeclaredMethod("receiver");accessor.setAccessible(true);
        Object receiver = accessor.invoke(parts);
        receiver = testRecordField(receiver, "reloadOnEmpty", true);
        receiver = testRecordField(receiver, "doesDryFireAfterAuto", false);
        parts = testRecordField(parts, "receiver", receiver);
        var before = projectileIds(helper);
        try {
            var tag = stack.getOrCreateTag();tag.putString("magtype0", "p9_sp");
            for (int mode : new int[] {0, 1}) {
                tag.putInt("magcount0", 1);
                gunMethod("setGunMode").invoke(gun, stack, 0, mode);
                tag.putBoolean("mouse1_0", true);
                gunMethod("setGunState").invoke(gun, stack, 0,
                        com.hbm.ntm.bullet.SednaGunConfig.GunState.COOLDOWN);
                gunMethod("setTimer").invoke(gun, stack, 0, 0);
                // Exercise the real caller that owns the source mode gate.
                gun.tickNpcGunRuntime(shooter, target, stack);
                var spawned = newProjectiles(helper, before);
                if (spawned.size() != (mode == 0 ? 1 : 0) || tag.getInt("magcount0") != mode) {
                    throw new AssertionError("NPC held auto fire must respect source mode=0 gate");
                }
                spawned.forEach(net.minecraft.world.entity.Entity::discard);
            }
            gunMethod("setGunMode").invoke(gun, stack, 0, 0);tag.putInt("magcount0", 0);
            gunMethod("finishNpcCooldown").invoke(gun, shooter, target, stack, parts, true);
            if (!gun.npcIsIdle(stack)) throw new AssertionError("Empty held auto with dry disabled must go IDLE before reload");
            gunMethod("finishNpcCooldown").invoke(gun, shooter, target, stack, parts, false);
            if (gunMethod("gunState").invoke(gun, stack, 0) != com.hbm.ntm.bullet.SednaGunConfig.GunState.RELOADING) {
                throw new AssertionError("Source non-refire branch must reload on empty");
            }
            receiver = testRecordField(receiver, "doesDryFireAfterAuto", true);
            receiver = testRecordField(receiver, "refireAfterDry", false);
            parts = testRecordField(parts, "receiver", receiver);
            gunMethod("finishNpcCooldown").invoke(gun, shooter, target, stack, parts, true);
            if (gunMethod("gunState").invoke(gun, stack, 0) != com.hbm.ntm.bullet.SednaGunConfig.GunState.DRAWING
                    || (int) gunMethod("timer").invoke(gun, stack, 0)
                    != ((com.hbm.ntm.bullet.SednaReceiverConfig) receiver).delayAfterDryFire()) {
                throw new AssertionError("Empty held auto must use source dry cooldown/state");
            }
        } finally {
            newProjectiles(helper, before).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    private static Object testRecordField(Object source, String field, Object value) throws Exception {
        var components = source.getClass().getRecordComponents();
        var types = new Class<?>[components.length];var values = new Object[components.length];
        for (int i = 0; i < components.length; i++) {
            var access = components[i].getAccessor();access.setAccessible(true);
            types[i] = components[i].getType();values[i] = components[i].getName().equals(field) ? value : access.invoke(source);
        }
        var ctor = source.getClass().getDeclaredConstructor(types);ctor.setAccessible(true);
        return ctor.newInstance(values);
    }

    /** Test-only altered capacity; never registered or available as a gameplay item. */
    private static Object testMagazineCapacity(Object parts, int capacity) throws Exception {
        var components = parts.getClass().getRecordComponents();
        var values = new Object[components.length];
        var types = new Class<?>[components.length];
        for (int i = 0; i < components.length; i++) {
            var access = components[i].getAccessor();access.setAccessible(true);
            values[i] = access.invoke(parts);types[i] = components[i].getType();
            if (values[i] instanceof com.hbm.ntm.bullet.SednaMagazineConfig mag) {
                values[i] = com.hbm.ntm.bullet.SednaMagazineConfig.singleReload(mag.legacyKey(), mag.legacyOwnerName(),
                        mag.sourceClassName(), mag.index(), capacity, mag.acceptedBulletConfigNames());
            }
        }
        var ctor = parts.getClass().getDeclaredConstructor(types);ctor.setAccessible(true);
        return ctor.newInstance(values);
    }

    private static java.util.Set<Integer> projectileIds(GameTestHelper helper) {
        var ids = new java.util.HashSet<Integer>();
        for (var entity : helper.getLevel().getAllEntities()) if (entity instanceof BulletProjectileEntity) ids.add(entity.getId());
        return ids;
    }

    private static java.util.List<BulletProjectileEntity> newProjectiles(GameTestHelper helper, java.util.Set<Integer> before) {
        var result = new java.util.ArrayList<BulletProjectileEntity>();
        for (var entity : helper.getLevel().getAllEntities()) {
            if (entity instanceof BulletProjectileEntity bullet && !before.contains(entity.getId())) result.add(bullet);
        }
        result.sort(java.util.Comparator.comparingInt(net.minecraft.world.entity.Entity::getId));
        return result;
    }

    private static java.lang.reflect.Method gunMethod(String name) {
        for (var method : com.hbm.ntm.item.SednaGunItem.class.getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                method.setAccessible(true);
                return method;
            }
        }
        throw new AssertionError("Missing production gun method: " + name);
    }
}
