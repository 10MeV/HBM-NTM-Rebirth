package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.ExcavatorBlockEntity;
import com.hbm.ntm.blockentity.MiningLaserBlockEntity;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipeRuntime;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source machine-specific getDrops contracts; deliberately separate from player harvest abilities. */
@PrefixGameTestTemplate(false)
public final class AutomaticMiningDropGameTests {
    @SuppressWarnings("unchecked")
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "automaticMiningVariants")
    public static void miningLaserProcessingUsesSourceBlockMetadata(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var laser = new MiningLaserBlockEntity(pos, ModBlocks.legacyBlock("machine_mining_laser").get().defaultBlockState());
        var flag = MiningLaserBlockEntity.class.getDeclaredField("shredderUpgrade"); flag.setAccessible(true); flag.setBoolean(laser, true);
        var process = MiningLaserBlockEntity.class.getDeclaredMethod("processBlockDrops", net.minecraft.server.level.ServerLevel.class,
                BlockPos.class, BlockState.class, int.class); process.setAccessible(true);
        var item = (LegacyStateBlockItem) ModBlocks.ORE_BASALT.get().asItem();
        for (int variant = 0; variant < 5; variant++) {
            var input = LegacyStateBlockItem.createStack(item, variant);
            var recipe = ItemProcessingRecipeRuntime.find(level, ItemProcessingRecipe.Machine.SHREDDER, input);
            var expected = recipe == null ? List.of(new ItemStack(ModItems.legacyItem("gem_volcanic").get())) : recipe.outputStacks();
            helper.assertTrue(recipe != null || variant == 3, "Source basalt processing recipe coverage");
            var actual = (List<ItemStack>) process.invoke(laser, level, pos, item.stateForVariant(variant), 0);
            helper.assertTrue(same(actual, expected), "Laser uses source block+metadata, variant=" + variant + " actual=" + actual + " expected=" + expected);
        }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "automaticMiningFallback")
    public static void miningLaserEmptyCentrifugeKeepsSourceOrdinaryFallback(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getRecipeManager(); var before = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var laser = new MiningLaserBlockEntity(pos, ModBlocks.legacyBlock("machine_mining_laser").get().defaultBlockState());
        var flag = MiningLaserBlockEntity.class.getDeclaredField("centrifugeUpgrade"); flag.setAccessible(true); flag.setBoolean(laser, true);
        var process = MiningLaserBlockEntity.class.getDeclaredMethod("processBlockDrops", net.minecraft.server.level.ServerLevel.class,
                BlockPos.class, BlockState.class, int.class); process.setAccessible(true);
        try {
            var recipes = new ArrayList<Recipe<?>>(before);
            recipes.add(new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_laser_empty_centrifuge"),
                    ItemProcessingRecipe.Machine.CENTRIFUGE, HbmIngredient.of(Blocks.STONE, 1),
                    List.of(HbmItemOutput.chance(new ItemStack(Items.DIAMOND), 0)), Optional.empty(), 1, 0, -1000));
            manager.replaceRecipes(recipes);
            var actual = (List<ItemStack>) process.invoke(laser, level, pos, Blocks.STONE.defaultBlockState(), 0);
            helper.assertTrue(same(actual, List.of(new ItemStack(Items.COBBLESTONE))), "Old laser only replaces normal drops after at least one centrifuge result");
        } finally { manager.replaceRecipes(before); }
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "automaticMiningCrusher")
    public static void excavatorCrusherRetainsSourceScrapAndDustInputs(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var manager = level.getRecipeManager(); var before = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        var excavator = new ExcavatorBlockEntity(pos, ModBlocks.legacyBlock("machine_excavator").get().defaultBlockState());
        var crush = ExcavatorBlockEntity.class.getDeclaredMethod("crushDrops", net.minecraft.server.level.ServerLevel.class, List.class); crush.setAccessible(true);
        var raw = (List<ItemStack>) crush.invoke(excavator, level,
                List.of(new ItemStack(Items.RAW_IRON), new ItemStack(Items.RAW_COPPER, 5)));
        helper.assertTrue(same(raw, List.of(new ItemStack(Items.RAW_IRON), new ItemStack(ModItems.COPPER_POWDER.get(), 6),
                new ItemStack(Items.RAW_COPPER))), "Crusher processes only complete pairs and keeps leftover raw metals");
        try {
            var recipes = new ArrayList<Recipe<?>>(before);
            recipes.add(new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_excavator_dust"),
                    ItemProcessingRecipe.Machine.SHREDDER, HbmIngredient.of(Blocks.COBBLESTONE, 1),
                    List.of(HbmItemOutput.of(new ItemStack(ModItems.legacyItem("dust").get()))), Optional.empty(), 1, 0, -1000));
            manager.replaceRecipes(recipes);
            var input = new ItemStack(Items.COBBLESTONE, 7);
            var actual = (List<ItemStack>) crush.invoke(excavator, level, List.of(input));
            helper.assertTrue(same(actual, List.of(input)), "Old excavator rejects generic dust just like scrap without losing the original count");
        } finally { manager.replaceRecipes(before); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "automaticThresherTallPlants")
    public static void thresherHarvestsSourceTallPlantTopsAndRetainsSeedlings(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var machinePos = helper.absolutePos(new BlockPos(210000, 150, 210000));
        var machineState = ModBlocks.legacyBlock("machine_thresher").get().defaultBlockState();
        level.getChunkAt(machinePos);
        var thresher = new com.hbm.ntm.blockentity.ThresherBlockEntity(machinePos, machineState);
        thresher.setLevel(level);
        var sweep = thresher.getClass().getDeclaredMethod("hitSweep", net.minecraft.world.level.Level.class, BlockPos.class, BlockState.class); sweep.setAccessible(true);
        var angle = thresher.getClass().getDeclaredField("angle"); angle.setAccessible(true);
        var maxAngle = thresher.getClass().getDeclaredField("MAX_ANGLE"); maxAngle.setAccessible(true); angle.setFloat(thresher, maxAngle.getFloat(null));
        var facing = thresher.getClass().getDeclaredMethod("facing", BlockState.class); facing.setAccessible(true);
        var dir = (net.minecraft.core.Direction) facing.invoke(thresher, machineState);
        var plantPos = machinePos.relative(dir.getOpposite(), 11);
        level.getChunkAt(plantPos);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++)
            for (int y = -2; y <= 2; y++) level.setBlock(plantPos.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        var area = new net.minecraft.world.phys.AABB(machinePos).inflate(20); int cases = 0;
        for (var entry : ModBlocks.PLANT_TALL_BLOCKS) {
            var plant = (com.hbm.ntm.block.LegacyTallPlantBlock) entry.get();
            for (boolean upperHit : List.of(false, true)) {
                for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) item.discard();
                var lower = upperHit ? plantPos.below() : plantPos;
                level.setBlock(lower.below(), Blocks.DIRT.defaultBlockState(), 2);
                com.hbm.ntm.block.LegacyTallPlantBlock.placePair(level, lower, plant);
                helper.assertTrue(level.getBlockState(lower).is(plant) && level.getBlockState(lower.above()).is(plant),
                        "Tall plant source pair setup survives before sweep: " + plant.kind());
                // Source CD4 yields one seed plus a random 3..6 crop; do not compare two independent rolls.
                var seedItem = plant.kind() == com.hbm.ntm.block.LegacyTallPlantBlock.Kind.WEED
                        ? ModBlocks.PLANT_FLOWER_WEED.get().asItem() : ModBlocks.PLANT_FLOWER_CD0.get().asItem();
                boolean ignored = plant.kind() == com.hbm.ntm.block.LegacyTallPlantBlock.Kind.CD2
                        || plant.kind() == com.hbm.ntm.block.LegacyTallPlantBlock.Kind.CD3;
                sweep.invoke(thresher, level, machinePos, machineState);
                var actual = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).toList();
                int seeds = actual.stream().filter(t -> t.is(seedItem)).mapToInt(ItemStack::getCount).sum();
                int crops = actual.stream().filter(t -> t.is(ModItems.legacyItem("plant_item_mustardwillow").get())).mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(ignored ? level.getBlockState(lower.above()).is(plant) && actual.isEmpty()
                        : level.isEmptyBlock(lower.above()) && seeds == 1 && (plant.kind() == com.hbm.ntm.block.LegacyTallPlantBlock.Kind.WEED
                        ? crops == 0 && actual.size() == 1 : crops >= 3 && crops <= 6 && actual.size() == 2), "Thresher source tall top collection: " + plant.kind() + " upperHit=" + upperHit + " actual=" + actual);
                helper.assertTrue(ignored ? level.getBlockState(lower).is(plant)
                        : level.getBlockState(lower).is(plant.kind() == com.hbm.ntm.block.LegacyTallPlantBlock.Kind.WEED
                        ? ModBlocks.PLANT_FLOWER_WEED.get() : ModBlocks.PLANT_FLOWER_CD0.get()), "Source lower half remains as seedling");
                level.removeBlock(lower.above(), false); level.removeBlock(lower, false); cases++;
            }
        }
        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).forEach(net.minecraft.world.entity.item.ItemEntity::discard);
        level.removeBlock(machinePos, false); HbmNtm.LOGGER.info("THRESHER_TALL_PLANT_CASES={}", cases); helper.succeed();
    }

    @SuppressWarnings("unchecked")
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "excavatorActualForcedSilk")
    public static void excavatorActualForcedSilkUsesSourceOverridesAndCurrentEmptyMultiPoolTables(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var excavator = new ExcavatorBlockEntity(pos, ModBlocks.legacyBlock("machine_excavator").get().defaultBlockState());
        excavator.getItems().setStackInSlot(ExcavatorBlockEntity.SLOT_DRILLBIT, new ItemStack(ModItems.DRILLBIT_STEEL_DIAMOND.get()));
        var flag = ExcavatorBlockEntity.class.getDeclaredField("enableSilkTouch"); flag.setAccessible(true); flag.setBoolean(excavator, true);
        var blockDrops = ExcavatorBlockEntity.class.getDeclaredMethod("blockDrops", net.minecraft.server.level.ServerLevel.class, BlockPos.class, BlockState.class); blockDrops.setAccessible(true);
        for (String name : List.of("glass_uranium", "ore_depth_borax", "concrete_slab", "foam_layer")) {
            var state = ModBlocks.legacyBlock(name).get().defaultBlockState();
            var drops = (List<ItemStack>) blockDrops.invoke(excavator, level, pos, state);
            int count = name.equals("concrete_slab") ? 2 : 1;
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(state.getBlock().asItem()) && drops.get(0).getCount() == count,
                    "Actual forced silk differs from ordinary player silk: " + name + " actual=" + drops);
        }
        var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(f -> java.util.Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true);
        var previous = (java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) field.get(manager);
        var state = ModBlocks.legacyBlock("ore_depth_borax").get().defaultBlockState();
        var id = new ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/excavator_silk/ore_depth_borax");
        var destroy = ExcavatorBlockEntity.class.getDeclaredMethod("breakSingleBlock", net.minecraft.server.level.ServerLevel.class, BlockPos.class, BlockState.class); destroy.setAccessible(true);
        var area = new net.minecraft.world.phys.AABB(pos).inflate(3);
        try {
            for (boolean empty : List.of(true, false)) {
                var replacement = new java.util.HashMap<>(previous);
                var table = empty ? net.minecraft.world.level.storage.loot.LootTable.EMPTY : net.minecraftforge.common.ForgeHooks.loadLootTable(
                        net.minecraft.world.level.storage.loot.Deserializers.createLootTableSerializer().create(), id, com.google.gson.JsonParser.parseString("""
                        {"type":"minecraft:block","pools":[
                         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:diamond","functions":[{"function":"minecraft:set_count","count":5},{"function":"minecraft:set_nbt","tag":"{excavatorAudit:7}"}]}]},
                         {"rolls":1,"entries":[{"type":"minecraft:item","name":"minecraft:emerald","functions":[{"function":"minecraft:set_count","count":3}]}]}]}
                        """), true);
                replacement.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE, id), table);
                field.set(manager, java.util.Map.copyOf(replacement));
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).forEach(net.minecraft.world.entity.item.ItemEntity::discard);
                level.setBlock(pos, state, 2); destroy.invoke(excavator, level, pos, state);
                var actual = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).toList();
                helper.assertTrue(level.isEmptyBlock(pos), "Excavator actually removes the target");
                helper.assertTrue(empty ? actual.isEmpty() : actual.size() == 2
                        && actual.stream().filter(t -> t.is(Items.DIAMOND) && t.hasTag() && t.getTag().getInt("excavatorAudit") == 7).mapToInt(ItemStack::getCount).sum() == 5
                        && actual.stream().filter(t -> t.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum() == 3,
                        "Actual excavation delivers current independent pools or empty without fallback: " + actual);
            }
        } finally {
            field.set(manager, previous); level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).forEach(net.minecraft.world.entity.item.ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourceMaterialAndEggLoot", timeoutTicks = 1000)
    public static void sourceSlagBoilerAndGlyphidEggOrdinaryDropsKeepMaterialAndUnboundedFortune(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 5, 3)); int cases = 0;
        for (String name : List.of("machine_boiler_off", "glyphid_spawner")) {
            var block = ModBlocks.legacyBlock(name).get();
            for (var state : block.getStateDefinition().getPossibleStates()) for (boolean silk : List.of(false, true))
                for (int fortune : new int[] {0, 1, 2, 3, 4, 5, 10, 100}) for (int seed = 0; seed < 16; seed++) {
                    var tool = new ItemStack(Items.DIAMOND_PICKAXE);
                    if (silk) tool.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
                    if (fortune > 0) tool.enchant(net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE, fortune);
                    var source = net.minecraft.util.RandomSource.create(seed); var random = net.minecraft.util.RandomSource.create(seed);
                    int expected = name.equals("glyphid_spawner") ? 1 + source.nextInt(3) + fortune : 3 + source.nextInt(4);
                    var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_STATE, state)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, tool)
                            .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(pos))
                            .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.BLOCK);
                    var drops = com.hbm.ntm.itempool.HbmItemPoolRegistry.rollTable(level, block.getLootTable(), params, random);
                    helper.assertTrue(drops.stream().mapToInt(ItemStack::getCount).sum() == expected, "Source quantity " + name + " fortune=" + fortune + " actual=" + drops);
                    for (var drop : drops) {
                        if (name.equals("glyphid_spawner")) helper.assertTrue(drop.is(ModItems.legacyItem("egg_glyphid").get()), "Spawner remains eggs even with player silk");
                        else {
                            var mat = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(drop);
                            helper.assertTrue(mat != null && mat.material == com.hbm.inventory.material.Mats.MAT_STEEL && mat.amount == 72,
                                    "Boiler source steel scraps material and amount");
                        }
                    }
                    helper.assertTrue(random.nextLong() == source.nextLong(), "Source integer count consumes one ordered draw: " + name); cases++;
                }
        }
        var block = ModBlocks.FOUNDRY_SLAG.get();
        for (var state : block.getStateDefinition().getPossibleStates()) for (boolean silk : List.of(false, true))
            for (int amount : new int[] {0, 1, 37, 72}) {
                var entity = new com.hbm.ntm.blockentity.FoundrySlagBlockEntity(pos, state); entity.setLevel(level);
                entity.addMaterial(com.hbm.inventory.material.Mats.MAT_COPPER, amount);
                var tool = new ItemStack(Items.DIAMOND_PICKAXE); if (silk) tool.enchant(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH, 1);
                var drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, entity, null, tool).stream().filter(t -> !t.isEmpty()).toList();
                helper.assertTrue(amount == 0 ? drops.isEmpty() : drops.size() == 1 && drops.get(0).getCount() == 1
                        && com.hbm.ntm.item.FoundryScrapsItem.getMaterial(drops.get(0)) != null
                        && com.hbm.ntm.item.FoundryScrapsItem.getMaterial(drops.get(0)).material == com.hbm.inventory.material.Mats.MAT_COPPER
                        && com.hbm.ntm.item.FoundryScrapsItem.getMaterial(drops.get(0)).amount == amount,
                        "Source slag query retains material amount, empty and silk: " + amount + " drops=" + drops);
                helper.assertTrue(entity.getAmount() == amount, "Slag loot query is pure"); cases++;
            }
        HbmNtm.LOGGER.info("SOURCE_SLAG_BOILER_GLYPHID_CASES={}", cases); helper.succeed();
    }

    private static boolean same(List<ItemStack> actual, List<ItemStack> expected) {
        if (actual.size() != expected.size()) return false;
        for (int i = 0; i < actual.size(); i++) if (!ItemStack.matches(actual.get(i), expected.get(i))) return false;
        return true;
    }
}
