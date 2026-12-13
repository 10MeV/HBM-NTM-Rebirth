package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.explosion.ExplosionBalefire;
import com.hbm.ntm.explosion.ExplosionNukeGeneric;
import com.hbm.ntm.explosion.NukeEnvironmentalEffect;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class NuclearConversionGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "balefireRegression")
    public static void balefireColumnsRespectModernHeightAndSourceRim(GameTestHelper helper) {
        var level = helper.getLevel();
        int bottom = level.getMinBuildHeight();
        check(bottom < 0, "exercise a modern negative world bottom");
        // Surface is the first air block. Cover a shallow rim, a negative-Y
        // surface and the recorded modern strong-core-to-bottom behavior.
        int[] surfaces = {80, -16, 80};
        int[] offsets = {15, 10, 0};
        int[] floors = {79, bottom, bottom};
        var original = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        try {
            for (int sample = 0; sample < surfaces.length; sample++) {
                int x = -12001 - sample * 32;
                int z = -12001;
                for (int y = bottom; y < level.getMaxBuildHeight(); y++) {
                    var pos = new BlockPos(x, y, z);
                    original.put(pos, level.getBlockState(pos));
                    level.setBlock(pos, (y == bottom ? Blocks.BEDROCK
                            : y < surfaces[sample] ? Blocks.COBBLESTONE : Blocks.AIR).defaultBlockState(), Block.UPDATE_NONE);
                }
                var explosion = new ExplosionBalefire(x - offsets[sample], 64, z, level, 16);
                explosion.lastposX = offsets[sample];
                explosion.update();
                check(level.getBlockState(new BlockPos(x, floors[sample], z))
                        .is(floors[sample] == bottom ? Blocks.BEDROCK : Blocks.COBBLESTONE), "floor remains sample=" + sample);
                for (int y = floors[sample] + 1; y <= surfaces[sample]; y++) {
                    var state = level.getBlockState(new BlockPos(x, y, z));
                    check(state.isAir() || state.is(ModBlocks.BALEFIRE.get()), "column clears sample=" + sample + " y=" + y);
                }
            }
        } finally {
            original.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_NONE));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "balefireRegression")
    public static void balefireNegativeCoordinatesUseContainingBlock(GameTestHelper helper) throws Exception {
        var entity = com.hbm.ntm.entity.logic.BalefireExplosionEntity.create(helper.getLevel(), -16.5D, -12.5D, -0.5D, 16);
        var initialize = entity.getClass().getDeclaredMethod("initializeExplosion", boolean.class);
        initialize.setAccessible(true);
        initialize.invoke(entity, false);
        var field = entity.getClass().getDeclaredField("explosion");
        field.setAccessible(true);
        var explosion = (ExplosionBalefire) field.get(entity);
        check(explosion.posX == -17 && explosion.posY == -13 && explosion.posZ == -1,
                "negative coordinates must floor, rather than truncate toward zero");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void barrelExplosionConsumesShellWithoutDuplicateDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(0, 80, 0));
        var bounds = new net.minecraft.world.phys.AABB(pos).inflate(8);
        for (Block barrel : new Block[]{ModBlocks.RED_BARREL.get(), ModBlocks.PINK_BARREL.get(),
                ModBlocks.LOX_BARREL.get(), ModBlocks.TAINT_BARREL.get(), ModBlocks.YELLOW_BARREL.get(),
                ModBlocks.VITRIFIED_BARREL.get()}) {
            try {
                level.setBlock(pos, barrel.defaultBlockState(), Block.UPDATE_ALL);
                var explosion = new net.minecraft.world.level.Explosion(level, null,
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 4.0F, false,
                        net.minecraft.world.level.Explosion.BlockInteraction.DESTROY);
                explosion.explode();
                explosion.finalizeExplosion(false);
                check(level.getBlockState(pos).isAir(), "explosion consumes " + barrel);
                var shells = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds,
                        item -> item.getItem().is(barrel.asItem()));
                check(shells.isEmpty(), "exploded barrel must not also drop a reusable shell: " + barrel
                        + " drops=" + shells.stream().map(item -> item.getItem().toString()).toList());
                var primed = level.getEntitiesOfClass(com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity.class, bounds);
                check(primed.size() == (barrel == ModBlocks.VITRIFIED_BARREL.get() ? 0 : 1),
                        "only vitrified waste suppresses the chain reaction: " + barrel);
                if (!primed.isEmpty()) check(primed.get(0).fuse() >= 50 && primed.get(0).fuse() <= 149,
                        "barrel chain fuse keeps the source 50..149 range");
            } finally {
                level.getEntities(null, bounds).forEach(net.minecraft.world.entity.Entity::discard);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void loxBarrelChainFreezesLivingEntitiesWithoutTerrainBlast(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(25, 80, 0));
        var pig = net.minecraft.world.entity.EntityType.PIG.create(level);
        check(pig != null, "pig fixture exists");
        pig.setPos(pos.getX() + 4.5D, pos.getY(), pos.getZ() + 0.5D);
        pig.setInvulnerable(true);
        level.addFreshEntity(pig);
        var stone = pos.west(2);
        var primed = com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity.createFixedFuse(level,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                ModBlocks.LOX_BARREL.get(), 0, true);
        try {
            level.setBlock(stone, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            primed.tick();
            check(primed.isRemoved(), "expired chain entity detonates");
            check(pig.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
                            && pig.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                            && pig.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),
                    "LOX applies all three source freezing effects");
            check(level.getBlockState(pos.east(4)).is(Blocks.ICE), "LOX creates the source ice cage");
            check(level.getBlockState(stone).is(Blocks.STONE), "LOX small blast preserves terrain");
        } finally {
            pig.discard();
            primed.discard();
            for (var cursor : BlockPos.betweenClosed(pos.offset(2, 0, -1), pos.offset(4, 2, 1)))
                level.removeBlock(cursor, false);
            level.removeBlock(stone, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void barrelFluidRecipesRequireTenBucketsAndReturnSteelTank(GameTestHelper helper) {
        var fluids = new com.hbm.ntm.fluid.FluidType[]{com.hbm.ntm.fluid.HbmFluids.DIESEL,
                com.hbm.ntm.fluid.HbmFluids.KEROSENE, com.hbm.ntm.fluid.HbmFluids.OXYGEN};
        var barrels = new Block[]{ModBlocks.RED_BARREL.get(), ModBlocks.PINK_BARREL.get(), ModBlocks.LOX_BARREL.get()};
        for (int i = 0; i < fluids.length; i++) {
            var tank = new com.hbm.ntm.fluid.HbmFluidTank(fluids[i], 10000);
            var slots = new net.minecraftforge.items.ItemStackHandler(2);
            slots.setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("tank_steel").get()));
            tank.setFill(9999);
            check(!com.hbm.ntm.fluid.HbmFluidItemTransfer.unloadTankToSlot(slots, 0, 1, tank),
                    "a partial ten-bucket fill must not consume the steel tank");
            check(tank.getFill() == 9999 && slots.getStackInSlot(0).getCount() == 1 && slots.getStackInSlot(1).isEmpty(),
                    "failed fill conserves fluid and items");
            tank.setFill(10000);
            check(com.hbm.ntm.fluid.HbmFluidItemTransfer.unloadTankToSlot(slots, 0, 1, tank), "full barrel fills");
            check(tank.getFill() == 0 && slots.getStackInSlot(0).isEmpty()
                    && slots.getStackInSlot(1).is(barrels[i].asItem()), "ten buckets produce the matching barrel");
            slots.setStackInSlot(0, slots.getStackInSlot(1));
            slots.setStackInSlot(1, net.minecraft.world.item.ItemStack.EMPTY);
            check(com.hbm.ntm.fluid.HbmFluidItemTransfer.loadTankFromSlot(slots, 0, 1, tank), "barrel drains");
            check(tank.getFill() == 10000 && slots.getStackInSlot(0).isEmpty()
                    && slots.getStackInSlot(1).is(com.hbm.ntm.registry.ModItems.legacyItem("tank_steel").get()),
                    "draining returns all ten buckets and the steel tank");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelRegression")
    public static void barrelChainFuseSurvivesSaveAboveSignedByteRange(GameTestHelper helper) {
        var level = helper.getLevel();
        var original = com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity.createFixedFuse(level,
                0, 200, 0, ModBlocks.LOX_BARREL.get(), 149, true);
        var saved = new net.minecraft.nbt.CompoundTag();
        original.saveWithoutId(saved);
        var restored = new com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity(level);
        restored.load(saved);
        check(restored.fuse() == 149 && restored.getBlock() == ModBlocks.LOX_BARREL.get(),
                "save/load preserves the full chain fuse and barrel kind");
        restored.tick();
        check(!restored.isRemoved(), "a long fuse must not detonate immediately after loading");
        original.discard();
        restored.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion", timeoutTicks = 400)
    public static void yellowBarrelActualExplosionConvertsAllInputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(0, 100, 0));
        var barrel = (com.hbm.ntm.block.LegacyRadiationBarrelBlock) ModBlocks.YELLOW_BARREL.get();
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> saved = new java.util.LinkedHashMap<>();
        for (var cursor : BlockPos.betweenClosed(center.offset(-36, -36, -36), center.offset(36, 36, 36))) {
            var state = level.getBlockState(cursor);
            if (!state.isAir()) saved.put(cursor.immutable(), state);
            level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        }
        Block[] inputs = {block("ore_uranium"), block("ore_nether_uranium"), block("ore_gneiss_uranium"),
                Blocks.COAL_ORE, Blocks.SAND, Blocks.RED_SAND, Blocks.CLAY, Blocks.MOSSY_COBBLESTONE,
                Blocks.END_STONE, block("ore_nether_plutonium"), block("ore_uranium_scorched"),
                Blocks.GRASS_BLOCK, Blocks.MYCELIUM, Blocks.OAK_LOG, Blocks.OAK_PLANKS};
        try {
            for (boolean leak : new boolean[]{true, false}) {
                java.util.Map<BlockPos, Block> originals = new java.util.LinkedHashMap<>();
                int index = 0;
                for (int x = -14; x <= 14; x++) for (int y = -6; y <= 6; y++) for (int z = -14; z <= 14; z++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    var pos = center.offset(x, y, z);
                    Block input = inputs[index++ % inputs.length];
                    originals.put(pos, input);
                    level.setBlock(pos, input.defaultBlockState(), Block.UPDATE_NONE);
                }
                long seed = leak ? 34517L : 75163L;
                while ((RandomSource.create(seed).nextInt(3) == 0) != leak) seed++;
                // Calculate each original one-pass recipe independently of the barrel call.
                java.util.Map<BlockPos, Block> expected = new java.util.HashMap<>(originals);
                if (leak) {
                    var random = RandomSource.create(seed); random.nextInt(3);
                    for (int x = -35; x < 35; x++) for (int y = -35; y < 35; y++) for (int z = -35; z < 35; z++) {
                        int threshold = 612 + random.nextInt(122);
                        if (x * x + y * y + z * z >= threshold) continue;
                        var pos = center.offset(x, y, z);
                        Block input = originals.get(pos);
                        if (input != null) expected.put(pos, barrelRecipe(input, random));
                    }
                }
                level.random.setSeed(seed);
                barrel.explodeEntity(level, new net.minecraft.world.phys.Vec3(center.getX() + 0.5D,
                        center.getY() + 0.5D, center.getZ() + 0.5D), null);
                for (Block input : inputs) {
                    var counts = new java.util.TreeMap<String, Integer>();
                    int total = 0;
                    for (var sample : originals.entrySet()) if (sample.getValue() == input) {
                        var actual = level.getBlockState(sample.getKey());
                        if (leak) check(actual.is(expected.get(sample.getKey())), "actual barrel recipe " + input + " at " + sample.getKey());
                        counts.merge(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(actual.getBlock()).toString(), 1, Integer::sum);
                        total++;
                    }
                    HbmNtm.LOGGER.info("BARREL_CONVERSION branch={} seed={} input={} total={} outputs={}",
                            leak ? "leak" : "explosion", seed,
                            net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(input), total, counts);
                }
                // Neither branch may turn already scorched ore, end stone or nether plutonium into SA326/Tikite.
                for (var sample : originals.entrySet()) {
                    Block input = sample.getValue();
                    if (input == Blocks.END_STONE || input == block("ore_nether_plutonium") || input == block("ore_uranium_scorched")) {
                        var actual = level.getBlockState(sample.getKey());
                        check(actual.is(input) || actual.isAir() || actual.is(Blocks.FIRE) || actual.is(ModBlocks.GAS_RADON_DENSE.get()), "barrel must not borrow deprecated environment recipes");
                    }
                }
                for (var cursor : BlockPos.betweenClosed(center.offset(-36, -36, -36), center.offset(36, 36, 36)))
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(center).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            for (var cursor : BlockPos.betweenClosed(center.offset(-36, -36, -36), center.offset(36, 36, 36)))
                level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
            saved.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_NONE));
        }
        helper.succeed();
    }

    private static Block barrelRecipe(Block input, RandomSource random) {
        if (input == Blocks.SAND || input == Blocks.RED_SAND)
            return random.nextInt(20) == 1 ? block(input == Blocks.SAND ? "waste_trinitite" : "waste_trinitite_red") : input;
        if (input == Blocks.COAL_ORE) {
            int draw = random.nextInt(10);
            return draw >= 1 && draw <= 3 ? Blocks.DIAMOND_ORE : draw == 9 ? Blocks.EMERALD_ORE : input;
        }
        for (String prefix : new String[]{"ore_", "ore_nether_", "ore_gneiss_"})
            if (input == block(prefix + "uranium")) return block(prefix + (random.nextInt(100) == 1 ? "schrabidium" : "uranium_scorched"));
        if (input == Blocks.CLAY) return Blocks.TERRACOTTA;
        if (input == Blocks.MOSSY_COBBLESTONE) return Blocks.COAL_ORE;
        if (input == Blocks.GRASS_BLOCK) return ModBlocks.WASTE_EARTH.get();
        if (input == Blocks.MYCELIUM) return ModBlocks.WASTE_MYCELIUM.get();
        if (input == Blocks.OAK_LOG) return ModBlocks.WASTE_LOG.get();
        if (input == Blocks.OAK_PLANKS) return ModBlocks.WASTE_PLANKS.get();
        return input;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion")
    public static void mk5DefaultOreOutcomesKeepOriginalEffectiveRates(GameTestHelper helper) throws Exception {
        var owner = com.hbm.ntm.radiation.LegacyFalloutConversions.class;
        var entries = owner.getDeclaredField("entries"); entries.setAccessible(true);
        var defaults = owner.getDeclaredField("DEFAULT_ENTRIES"); defaults.setAccessible(true);
        var previous = entries.get(null);
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var old = level.getBlockState(pos);
        entries.set(null, defaults.get(null));
        try {
            for (String input : new String[]{"ore_uranium", "ore_gneiss_uranium", "ore_nether_uranium"}) {
                int bound = input.equals("ore_nether_uranium") ? 100 : 10;
                int converted = 0;
                for (int draw = 0; draw < bound; draw++) {
                    long seed = 0;
                    while (new java.util.Random(seed).nextInt(bound) != draw) seed++;
                    level.setBlock(pos, block(input).defaultBlockState(), Block.UPDATE_NONE);
                    com.hbm.ntm.radiation.LegacyFalloutConversions.legacySelectionRandom().setSeed(seed);
                    var result = com.hbm.ntm.radiation.LegacyFalloutConversions.apply(level, pos, level.getBlockState(pos), 1D);
                    String output = bound == 100 ? "ore_nether_" : "ore_sellafield_";
                    boolean success = level.getBlockState(pos).is(block(output + "schrabidium"));
                    check(result.matched(), "MK5 rule matches " + input);
                    check(success || level.getBlockState(pos).is(block(output + "uranium_scorched")), "only SA326 or scorched output");
                    check(success == (draw < 2), "original first weight owns draws 0 and 1: " + input + " draw=" + draw);
                    if (success) converted++;
                }
                check(converted == 2, "2 of " + bound + " equally likely draws convert " + input);
            }
        } finally {
            entries.set(null, previous);
            level.setBlock(pos, old, Block.UPDATE_NONE);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion")
    public static void balefireClusterKeepsAxisAndFailedInputs(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var old = level.getBlockState(pos);
        var above = level.getBlockState(pos.above());
        var method = ExplosionBalefire.class.getDeclaredMethod("transmuteSchrabidiumCluster", BlockPos.class);
        method.setAccessible(true);
        var explosion = new ExplosionBalefire(pos.getX(), pos.getY(), pos.getZ(), level, 16);
        try {
            int successes = 0;
            for (Direction.Axis axis : Direction.Axis.values()) for (long seed = 0; seed < 256; seed++) {
                var input = block("block_schrabidium_cluster").defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
                level.setBlock(pos, input, Block.UPDATE_NONE);
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                level.random.setSeed(seed);
                boolean success = RandomSource.create(seed).nextInt(10) == 0;
                method.invoke(explosion, pos);
                var actual = level.getBlockState(pos);
                check(actual.is(block(success ? "block_euphemium_cluster" : "block_schrabidium_cluster")), "cluster success/retention seed=" + seed);
                check(actual.getValue(RotatedPillarBlock.AXIS) == axis, "cluster axis " + axis);
                check(level.getBlockState(pos.above()).is(success ? ModBlocks.BALEFIRE.get() : Blocks.AIR), "fire follows successful conversion");
                if (success) successes++;
            }
            check(successes > 0 && successes < 768, "both outcomes exercised");
        } finally {
            level.setBlock(pos, old, Block.UPDATE_NONE);
            level.setBlock(pos.above(), above, Block.UPDATE_NONE);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuclearConversion")
    public static void genericWasteAndDeprecatedEnvironmentUseDifferentFailureRules(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 3, 1));
        var old = level.getBlockState(pos);
        try {
            for (String prefix : new String[]{"ore_", "ore_nether_", "ore_gneiss_"}) {
                var input = block(prefix + "uranium").defaultBlockState();
                for (long seed = 0; seed < 512; seed++) {
                    level.setBlock(pos, input, Block.UPDATE_NONE);
                    level.random.setSeed(seed);
                    ExplosionNukeGeneric.wasteDest(level, pos);
                    boolean converted = RandomSource.create(seed).nextInt(100) == 1;
                    check(level.getBlockState(pos).is(block(prefix + (converted ? "schrabidium" : "uranium_scorched"))), "generic 1%/99% " + prefix);
                    level.setBlock(pos, input, Block.UPDATE_NONE);
                    ExplosionNukeGeneric.wasteDestNoSchrab(level, pos);
                    check(level.getBlockState(pos).equals(input), "noSchrab preserves ore");
                }
            }
            for (long seed = 0; seed < 512; seed++) {
                level.setBlock(pos, block("ore_uranium").defaultBlockState(), Block.UPDATE_NONE);
                level.random.setSeed(seed);
                NukeEnvironmentalEffect.applyStandardEffect(level, pos);
                boolean converted = RandomSource.create(seed).nextInt(1000) < 10;
                check(level.getBlockState(pos).is(block(converted ? "ore_schrabidium" : "ore_uranium")), "deprecated 1% preserves failed ore");
            }
        } finally { level.setBlock(pos, old, Block.UPDATE_NONE); }
        helper.succeed();
    }

    private static Block block(String name) { return ModBlocks.legacyBlock(name).get(); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
