package com.hbm.ntm.gametest;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.CrucibleSmeltingRecipeRuntime;
import com.hbm.ntm.blockentity.FoundryTankBlockEntity;
import com.hbm.ntm.blockentity.FoundryOutletBlockEntity;
import com.hbm.ntm.blockentity.FoundryCastingBlockEntity;
import com.hbm.ntm.block.FoundryOutletBlock;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/** Source-backed coverage for legacy Mats identity and crucible fallback routing. */
@PrefixGameTestTemplate(false)
public final class MaterialGameTests {
    private MaterialGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(MaterialGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void legacySmeltableMaterialsReachCrucibleFallback(GameTestHelper helper) {
        assertFallback("ingot_meteorite", Mats.MAT_METEORICIRON);
        assertFallback("ingot_u233", Mats.MAT_U233);
        assertFallback("ingot_u235", Mats.MAT_U235);
        assertFallback("ingot_pu_mix", Mats.MAT_RGP);
        assertFallback("ingot_pu238", Mats.MAT_PU238);
        assertFallback("ingot_pu239", Mats.MAT_PU239);
        assertFallback("ingot_pu240", Mats.MAT_PU240);
        assertFallback("ingot_pu241", Mats.MAT_PU241);
        assertFallback("ingot_am_mix", Mats.MAT_RGA);
        assertFallback("ingot_am241", Mats.MAT_AM241);
        assertFallback("ingot_am242", Mats.MAT_AM242);
        assertFallback("ingot_neptunium", Mats.MAT_NEPTUNIUM);
        assertFallback("ingot_actinium", Mats.MAT_ACTINIUM);
        assertFallback("ingot_co60", Mats.MAT_CO60);
        assertFallback("ingot_au198", Mats.MAT_AU198);
        assertFallback("ingot_pb209", Mats.MAT_PB209);
        assertFallback("ingot_solinium", Mats.MAT_SOLINIUM);
        assertFallback("ingot_schrabidate", Mats.MAT_SCHRABIDATE);
        assertFallback("ingot_schraranium", Mats.MAT_SCHRARANIUM);
        assertFallback("ingot_gh336", Mats.MAT_GHIORSIUM);
        assertFallback("ingot_osmiridium", Mats.MAT_OSMIRIDIUM);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void legacyIngotRawCarriersRemainMaterialMapped(GameTestHelper helper) {
        assertIngotCarrier("ingot_neodymium", Mats.MAT_NEODYMIUM);
        assertIngotCarrier("ingot_borax", Mats.MAT_BORAX);
        assertIngotCarrier("ingot_sodium", Mats.MAT_SODIUM);
        assertIngotCarrier("ingot_strontium", Mats.MAT_STRONTIUM);
        assertIngotCarrier("ingot_slag", Mats.MAT_SLAG);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleMaterialInputs")
    public static void crucibleReadsSourceTaggedCarbonGemsNuggetsAndTinyDusts(GameTestHelper helper) {
        Object[][] rows = {
                {"minecraft:coal", Mats.MAT_COAL, 72, Mats.MAT_CARBON, 36},
                {"minecraft:coal_block", Mats.MAT_COAL, 648, Mats.MAT_CARBON, 324},
                {"minecraft:diamond", Mats.MAT_DIAMOND, 72, Mats.MAT_CARBON, 72},
                {"minecraft:diamond_block", Mats.MAT_DIAMOND, 648, Mats.MAT_CARBON, 648},
                {"minecraft:emerald", Mats.MAT_EMERALD, 72, Mats.MAT_BERYLLIUM, 54},
                {"minecraft:emerald_block", Mats.MAT_EMERALD, 648, Mats.MAT_BERYLLIUM, 486},
                {"minecraft:iron_nugget", Mats.MAT_IRON, 8, Mats.MAT_IRON, 8},
                {"minecraft:gold_nugget", Mats.MAT_GOLD, 8, Mats.MAT_GOLD, 8},
                {"minecraft:redstone_block", Mats.MAT_REDSTONE, 648, Mats.MAT_REDSTONE, 648},
                {"hbm_ntm_rebirth:lignite", Mats.MAT_LIGNITE, 72, Mats.MAT_CARBON, 24},
                {"hbm_ntm_rebirth:coke_coal", Mats.MAT_COALCOKE, 72, Mats.MAT_CARBON, 54},
                {"hbm_ntm_rebirth:coke_lignite", Mats.MAT_LIGCOKE, 72, Mats.MAT_CARBON, 54},
                {"hbm_ntm_rebirth:coke_petroleum", Mats.MAT_PETCOKE, 72, Mats.MAT_CARBON, 54},
                {"hbm_ntm_rebirth:ingot_graphite", Mats.MAT_GRAPHITE, 72, Mats.MAT_CARBON, 72},
                {"hbm_ntm_rebirth:powder_coal_tiny", Mats.MAT_COAL, 8, Mats.MAT_CARBON, 4},
                {"hbm_ntm_rebirth:powder_steel_tiny", Mats.MAT_STEEL, 8, Mats.MAT_STEEL, 8},
                {"hbm_ntm_rebirth:fragment_niobium", Mats.MAT_NIOBIUM, 8, Mats.MAT_NIOBIUM, 8},
                {"hbm_ntm_rebirth:fragment_cobalt", Mats.MAT_COBALT, 8, Mats.MAT_COBALT, 8},
                {"hbm_ntm_rebirth:fragment_boron", Mats.MAT_BORON, 8, Mats.MAT_BORON, 8},
                {"hbm_ntm_rebirth:fragment_lanthanium", Mats.MAT_LANTHANIUM, 8, Mats.MAT_LANTHANIUM, 8},
                {"hbm_ntm_rebirth:fragment_neodymium", Mats.MAT_NEODYMIUM, 8, Mats.MAT_NEODYMIUM, 8}
        };
        for (Object[] row : rows) {
            var id = new ResourceLocation((String) row[0]);
            if (!ForgeRegistries.ITEMS.containsKey(id)) throw new AssertionError("missing source carrier " + id);
            var input = new ItemStack(ForgeRegistries.ITEMS.getValue(id), 64);
            assertSingle(id + " base per item", Mats.getMaterialsFromItem(input), (NTMMaterial) row[1], (int) row[2]);
            assertSingle(id + " converted per item", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem(
                    helper.getLevel(), input), (NTMMaterial) row[3], (int) row[4]);
        }
        var cokeBlock = (com.hbm.ntm.item.LegacyStateBlockItem) com.hbm.ntm.registry.ModBlocks.BLOCK_COKE.get().asItem();
        NTMMaterial[] cokeMaterials = {Mats.MAT_COALCOKE, Mats.MAT_LIGCOKE, Mats.MAT_PETCOKE};
        for (int variant = 0; variant < 3; variant++) {
            var input = com.hbm.ntm.item.LegacyStateBlockItem.createStack(cokeBlock, variant);
            assertSingle("coke block base" + variant, Mats.getMaterialsFromItem(input), cokeMaterials[variant], 648);
            assertSingle("coke block carbon" + variant, CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem(
                    helper.getLevel(), input), Mats.MAT_CARBON, 486);
        }
        if (!Mats.getMaterialsFromItem(new ItemStack(net.minecraft.world.item.Items.CHARCOAL)).isEmpty()) {
            throw new AssertionError("legacy gemCoal metadata zero does not include charcoal in base material tags");
        }
        assertSingle("MatDistribution explicit charcoal entry", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem(
                helper.getLevel(), new ItemStack(net.minecraft.world.item.Items.CHARCOAL)), Mats.MAT_CARBON, 24);
        // JEI's autogenerated inputs must use exactly the same source conversion as actual input.
        var display = CrucibleSmeltingRecipeRuntime.displayRecipes(helper.getLevel().getRecipeManager()).stream()
                .filter(recipe -> recipe.inputs().stream().anyMatch(stack -> stack.is(net.minecraft.world.item.Items.COAL)))
                .findFirst().orElseThrow(() -> new AssertionError("coal missing from JEI melting view"));
        var output = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(display.outputs().get(0));
        if (output == null || output.material != Mats.MAT_CARBON || output.amount != 36)
            throw new AssertionError("JEI coal must display source36q carbon");
        long cokeDisplays = CrucibleSmeltingRecipeRuntime.displayRecipes(helper.getLevel().getRecipeManager()).stream()
                .filter(recipe -> recipe.inputs().stream().anyMatch(stack -> stack.is(cokeBlock)))
                .filter(recipe -> {
                    var material = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(recipe.outputs().get(0));
                    return material != null && material.material == Mats.MAT_CARBON && material.amount == 486;
                }).count();
        if (cokeDisplays != 3) throw new AssertionError("JEI must expose exactly three source coke block variants, got " + cokeDisplays);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleCoalProduction")
    public static void crucibleCoalManualShiftAutomationAndSteelProductionUseActualMaterialContract(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(10, 4, 10));
        level.setBlock(pos, com.hbm.ntm.registry.ModBlocks.MACHINE_CRUCIBLE.get().defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
        var machine = (com.hbm.ntm.blockentity.CrucibleBlockEntity) level.getBlockEntity(pos);
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        player.getInventory().clearContent();
        var menu = new com.hbm.ntm.menu.CrucibleMenu(0, player.getInventory(), machine);
        long time = level.getGameTime();
        try {
            if (!machine.selectRecipe("crucible.steel")) throw new AssertionError("published steel recipe unavailable");
            menu.setCarried(new ItemStack(net.minecraft.world.item.Items.COAL, 2));
            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
            if (menu.getCarried().getCount() != 1 || !machine.getItems().getStackInSlot(1).is(net.minecraft.world.item.Items.COAL))
                throw new AssertionError("manual coal placement must accept one");
            machine.getItems().setStackInSlot(1, ItemStack.EMPTY); menu.setCarried(ItemStack.EMPTY);
            menu.getSlot(9).set(new ItemStack(net.minecraft.world.item.Items.COAL, 64));
            menu.clicked(9, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, player);
            if (menu.getSlot(9).getItem().getCount() != 55) throw new AssertionError("coal shift must fill nine single-item slots");
            for (int slot = 1; slot < 10; slot++) {
                if (!machine.getItems().getStackInSlot(slot).is(net.minecraft.world.item.Items.COAL))
                    throw new AssertionError("shift skipped visible coal slot " + slot);
                machine.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            }
            var handler = machine.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                    net.minecraft.core.Direction.UP).orElseThrow(() -> new AssertionError("missing automation input"));
            Item[] inputs = {net.minecraft.world.item.Items.COAL, net.minecraft.world.item.Items.IRON_INGOT,
                    com.hbm.ntm.registry.ModItems.legacyItem("powder_flux").get()};
            for (Item item : inputs) {
                if (!handler.insertItem(0, new ItemStack(item), true).isEmpty()
                        || !machine.getItems().getStackInSlot(1).isEmpty()) throw new AssertionError("simulation changed inventory");
                if (!handler.insertItem(0, new ItemStack(item), false).isEmpty()) throw new AssertionError("source input rejected " + item);
                var ready = machine.saveWithoutMetadata(); ready.putInt("heat", 100000); ready.putInt("progress", 19999);
                machine.load(ready);
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(20001);
                com.hbm.ntm.blockentity.CrucibleBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                if (!machine.getItems().getStackInSlot(1).isEmpty()) throw new AssertionError("actual melt did not consume " + item);
            }
            for (int cycle = 0; cycle < 2; cycle++) {
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(20020 + cycle * 20);
                com.hbm.ntm.blockentity.CrucibleBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            }
            int steel = machine.getRecipeStacks().stream().filter(stack -> stack.material == Mats.MAT_STEEL).mapToInt(stack -> stack.amount).sum();
            int carbon = machine.getRecipeStacks().stream().filter(stack -> stack.material == Mats.MAT_CARBON).mapToInt(stack -> stack.amount).sum();
            if (steel != 16 || carbon != 12 || machine.getWasteAmount() != 0)
                throw new AssertionError("one coal36 + iron72 + flux72 must perform one steel16 batch leaving carbon12");
            if (!machine.selectRecipe("crucible.redcopper") || handler.isItemValid(0, new ItemStack(net.minecraft.world.item.Items.COAL)))
                throw new AssertionError("unrelated selected recipe must still reject carbon input");
            machine.drainAllAsScraps(); machine.selectRecipe("null");
            if (!handler.insertItem(0, new ItemStack(net.minecraft.world.item.Items.COAL), false).isEmpty())
                throw new AssertionError("unselected crucible must accept source coal into waste");
            var ready = machine.saveWithoutMetadata(); ready.putInt("heat", 100000); ready.putInt("progress", 19999);
            machine.load(ready);
            com.hbm.ntm.blockentity.CrucibleBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            assertSingle("unselected coal stays additive waste", machine.getWasteStacks(), Mats.MAT_CARBON, 36);
        } finally {
            for (int slot = 0; slot < 10; slot++) machine.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            machine.drainAllAsScraps(); level.removeBlock(pos, false); menu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(time);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleRecipeOverride")
    public static void crucibleExplicitMeltingRecipeOverridesTaggedCoalWithoutChangingItsBaseIdentity(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var recipes = new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
        recipes.add(new com.hbm.ntm.recipe.CrucibleSmeltingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "crucible_smelting/coal_override"),
                com.hbm.ntm.recipe.HbmIngredient.of(net.minecraft.world.item.Items.COAL, 1),
                List.of(new MaterialStack(Mats.MAT_COPPER, 17)), -1000));
        var coal = new ItemStack(net.minecraft.world.item.Items.COAL);
        try {
            manager.replaceRecipes(recipes);
            assertSingle("current explicit recipe", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem(manager, coal), Mats.MAT_COPPER, 17);
            assertSingle("base identity", Mats.getMaterialsFromItem(coal), Mats.MAT_COAL, 72);
        } finally { manager.replaceRecipes(original); }
        assertSingle("restored current manager", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem(manager, coal), Mats.MAT_CARBON, 36);
        var carrier = net.minecraft.world.item.Items.SNOWBALL.builtInRegistryHolder();
        var originalTags = carrier.tags().toList();
        try {
            for (String material : List.of("coal", "diamond")) {
                carrier.bindTags(List.of(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                        new ResourceLocation("forge", "gems/" + material))));
                assertSingle("current tag snapshot " + material, CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem(
                        (net.minecraft.world.item.crafting.RecipeManager) null, new ItemStack(net.minecraft.world.item.Items.SNOWBALL)),
                        Mats.MAT_CARBON, material.equals("coal") ? 36 : 72);
            }
        } finally { carrier.bindTags(originalTags); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleScrapTables")
    public static void crucibleShovelAndRemovalUseLiveMultiMaterialLootAndPreservePartialInventoryRemainders(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(8, 4, 8));
        var block = com.hbm.ntm.registry.ModBlocks.MACHINE_CRUCIBLE.get();
        var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(value -> java.util.Map.class.isAssignableFrom(value.getType())
                        && value.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();
        field.setAccessible(true); Object original = field.get(manager);
        level.setBlock(pos, block.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        var machine = (com.hbm.ntm.blockentity.CrucibleBlockEntity) level.getBlockEntity(pos);
        var state = machine.saveWithoutMetadata();
        state.put("rec", Mats.writeList(List.of(new MaterialStack(Mats.MAT_IRON, 37))));
        state.put("was", Mats.writeList(List.of(new MaterialStack(Mats.MAT_CARBON, 19))));
        machine.load(state);
        var key = new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                new ResourceLocation(HbmNtm.MOD_ID, "blocks/machine_crucible_scrap"));
        try {
            var queried = machine.getScrapDrops();
            if (queried.size() != 2 || machine.getTotalMaterialAmount() != 56) throw new AssertionError("pure query emits both source materials");
            for (int index = 0; index < 2; index++) {
                var material = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(queried.get(index));
                if (material == null || material.material != (index == 0 ? Mats.MAT_IRON : Mats.MAT_CARBON)
                        || material.amount != (index == 0 ? 37 : 19)) throw new AssertionError("snapshot lost material identity or quantity");
            }
            @SuppressWarnings("unchecked") var replacements = new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) original);
            replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.EMPTY); field.set(manager, replacements);
            if (!machine.drainAllAsScraps().isEmpty() || machine.getTotalMaterialAmount() != 0)
                throw new AssertionError("empty override must clear real material with no fallback");
            machine.load(state);
            replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.lootTable()
                    .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                            .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.DIAMOND)
                                    .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                            net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(4))))).build());
            field.set(manager, replacements);
            var player = helper.makeMockSurvivalPlayer();
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
                player.getInventory().setItem(slot, new ItemStack(net.minecraft.world.item.Items.STONE, 64));
            player.getInventory().setItem(1, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 63));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SHOVEL));
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
            block.use(machine.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(pos).inflate(2)).stream()
                    .filter(entity -> entity.getItem().is(net.minecraft.world.item.Items.DIAMOND)).mapToInt(entity -> entity.getItem().getCount()).sum();
            if (player.getInventory().getItem(1).getCount() != 64 || dropped != 7 || machine.getTotalMaterialAmount() != 0)
                throw new AssertionError("two4-item rolls: one inserted and exact7 remainder dropped once");
            block.use(machine.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            if (machine.getTotalMaterialAmount() != 0) throw new AssertionError("empty shovel must remain empty");
            field.set(manager, original); machine.load(state);
            level.removeBlock(pos, false);
            var scraps = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(pos).inflate(2)).stream()
                    .map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .map(com.hbm.ntm.item.FoundryScrapsItem::getMaterial).filter(java.util.Objects::nonNull).toList();
            if (scraps.size() != 2 || scraps.stream().mapToInt(value -> value.amount).sum() != 56)
                throw new AssertionError("actual core removal must emit exactly both live-table snapshots");
        } finally {
            field.set(manager, original);
            machine.drainAllAsScraps(); level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleBinaryMaterials")
    public static void crucibleBinaryReaderConsumesUnknownMaterialPairsAndPreservesFollowingPools(GameTestHelper helper) throws Exception {
        var state = com.hbm.ntm.registry.ModBlocks.MACHINE_CRUCIBLE.get().defaultBlockState();
        var source = new com.hbm.ntm.blockentity.CrucibleBlockEntity(net.minecraft.core.BlockPos.ZERO, state);
        var receiver = new com.hbm.ntm.blockentity.CrucibleBlockEntity(net.minecraft.core.BlockPos.ZERO, state);
        var tag = source.saveWithoutMetadata(); tag.putInt("progress", 1234); tag.putInt("heat", 67890);
        tag.put("was", Mats.writeList(List.of(new MaterialStack(Mats.MAT_CARBON, 36)))); source.load(tag);
        var field = com.hbm.ntm.blockentity.CrucibleBlockEntity.class.getDeclaredField("recipeStack"); field.setAccessible(true);
        @SuppressWarnings("unchecked") var materials = (List<MaterialStack>) field.get(source);
        materials.add(new MaterialStack(null, 17)); materials.add(new MaterialStack(Mats.MAT_IRON, 72));
        var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            source.serializeLegacyBufPacket(data); receiver.deserializeLegacyBufPacket(data);
            if (data.isReadable() || receiver.getProgress() != 1234 || receiver.getHeat() != 67890)
                throw new AssertionError("binary pair alignment lost state or trailing bytes");
            assertSingle("following valid recipe material", receiver.getRecipeStacks(), Mats.MAT_IRON, 72);
            assertSingle("following waste pool", receiver.getWasteStacks(), Mats.MAT_CARBON, 36);
        } finally { data.release(); }
        helper.succeed();
    }

    private static void assertFallback(String path, NTMMaterial expectedMaterial) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
        if (item == null) {
            throw new AssertionError("missing registered material item: " + path);
        }
        ItemStack input = new ItemStack(item);
        assertSingle(path + " raw identity", Mats.getMaterialsFromItem(input), expectedMaterial);
        assertSingle(path + " crucible fallback", CrucibleSmeltingRecipeRuntime.baseMaterials((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial);
        assertSingle(path + " smelting fallback", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackGlyphidUsesLegacyLocomotionAndRejectsSolidSpawns(GameTestHelper helper) {
        var glyphid = new com.hbm.entity.mob.glyphid.EntityGlyphid(helper.getLevel());
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
        glyphid.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        glyphid.setOnGround(true);
        for (double input : new double[] {0.65D, 1.0D, 2.0D}) {
            glyphid.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                    .setBaseValue(input);
            glyphid.getMoveControl().setWantedPosition(glyphid.getX(), glyphid.getY(), glyphid.getZ() + 4, 1);
            glyphid.getMoveControl().tick();
            assertNear("old AI acceleration", 0.1F, glyphid.getSpeed());
            assertNear("old AI forward input", (float) input, glyphid.zza);
        }
        helper.getLevel().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        if (glyphid.getCanSpawnHere()) throw new AssertionError("glyphid accepted a solid spawn");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackHeatingPreservesWholeStepsAndSimulation(GameTestHelper helper) {
        int checked = 0;
        for (var type : com.hbm.ntm.fluid.HbmFluids.all()) {
            var trait = type.getTrait(com.hbm.ntm.fluid.trait.HeatableFluidTrait.class);
            var method = com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType.BOILER;
            if (trait == null || trait.getEfficiency(method) <= 0 || trait.getFirstStep() == null) continue;
            var step = trait.getFirstStep();
            int heat = Math.max((int) (step.heatRequired() / trait.getEfficiency(method)), 1);
            var input = new com.hbm.ntm.fluid.HbmFluidTank(type, step.amountRequired() * 3);
            var output = new com.hbm.ntm.fluid.HbmFluidTank(step.producedType(), step.amountProduced() * 3);
            input.setFill(input.getMaxFill());
            var preview = com.hbm.ntm.fluid.HbmFluidThermalExchange.heat(input, output, method, heat, true);
            if (preview.inputUsed() != step.amountRequired() || preview.outputProduced() != step.amountProduced()
                    || input.getFill() != input.getMaxFill() || output.getFill() != 0) {
                throw new AssertionError(type.getName() + " simulation changed storage or rejected an affordable step");
            }
            var actual = com.hbm.ntm.fluid.HbmFluidThermalExchange.heat(input, output, method, heat, false);
            if (!preview.equals(actual) || input.getFill() != step.amountRequired() * 2
                    || output.getFill() != step.amountProduced()) {
                throw new AssertionError(type.getName() + " conversion differs from preview or violates step quantities");
            }
            output.setFill(output.getMaxFill() - step.amountProduced() + 1);
            if (com.hbm.ntm.fluid.HbmFluidThermalExchange.heat(input, output, method, heat, false).converted()) {
                throw new AssertionError(type.getName() + " accepted a partial output step");
            }
            checked++;
        }
        if (checked == 0) throw new AssertionError("no boiler heating traits checked");
        HbmNtm.LOGGER.info("Feedback heating boundary checks passed for {} boiler fluids", checked);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackRadiationUsesSourceValuesAndTickExposure(GameTestHelper helper) {
        var target = net.minecraft.world.entity.EntityType.COW.create(helper.getLevel());
        for (String path : List.of("ingot_u238", "powder_yellowcake")) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
            ItemStack stack = new ItemStack(item);
            float expected = path.equals("ingot_u238") ? 0.25F : 1.05F;
            var entries = com.hbm.ntm.radiation.HazardRegistry.getHazards(stack).stream()
                    .filter(entry -> entry.type() == com.hbm.ntm.radiation.HazardType.RADIATION).toList();
            if (entries.size() != 1) throw new AssertionError(path + " radiation entries: " + entries);
            assertNear(path + " single", expected,
                    com.hbm.ntm.radiation.HazardRegistry.getStackRadiation(stack));
            var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
            com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(stack, tooltip);
            String expectedText = path.equals("ingot_u238") ? "0.25RAD/s" : "1.05RAD/s";
            if (tooltip.stream().noneMatch(line -> line.getString().equals(expectedText))) {
                throw new AssertionError(path + " source tooltip missing " + expectedText + ": " + tooltip);
            }
            stack.setCount(16);
            assertNear(path + " stack", expected * 16,
                    com.hbm.ntm.radiation.HazardRegistry.getStackRadiation(stack));
            com.hbm.ntm.radiation.RadiationData.setRadiation(target, 0);
            for (int tick = 0; tick < 20; tick++) {
                com.hbm.ntm.radiation.HazardExposureUtil.applyHazards(target, stack);
            }
            assertNear(path + " 20 ticks", expected * 16,
                    com.hbm.ntm.radiation.RadiationData.getRadiation(target));
            HbmNtm.LOGGER.info("Feedback radiation verified {} single={} stack16={} exposure20ticks={}",
                    path, expected, expected * 16,
                    com.hbm.ntm.radiation.RadiationData.getRadiation(target));
        }
        ItemStack rod = new ItemStack(com.hbm.ntm.registry.ModItems.legacyItem("rbmk_fuel_ueu").get());
        var modifier = new com.hbm.ntm.radiation.RbmkRadiationModifier(60, false);
        assertNear("fresh rod", 1, modifier.modify(rod, null, 1));
        rod.getOrCreateTag().putString("unrelated", "display-only");
        assertNear("fresh rod with unrelated NBT", 1, modifier.modify(rod, null, 1));
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackFuelAndGasUpgradeUseSourceContracts(GameTestHelper helper) {
        var fuel = new com.hbm.ntm.fuel.LegacyBurnTimeModule();
        if (fuel.getAshFromFuel(new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS))
                != com.hbm.ntm.fuel.LegacyBurnTimeModule.FuelAsh.WOOD) {
            throw new AssertionError("planks must produce wood ash");
        }
        var diesel = com.hbm.ntm.fluid.HbmFluids.DIESEL
                .getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class);
        if (diesel.getHeatEnergyPerBucket() != 550_000L) {
            throw new AssertionError("source diesel heat: " + diesel.getHeatEnergyPerBucket());
        }
        var cent = new com.hbm.ntm.blockentity.GasCentBlockEntity(net.minecraft.core.BlockPos.ZERO,
                com.hbm.ntm.registry.ModBlocks.MACHINE_GASCENT.get().defaultBlockState());
        cent.getItems().setStackInSlot(com.hbm.ntm.blockentity.GasCentBlockEntity.SLOT_UPGRADE,
                new ItemStack(com.hbm.ntm.registry.ModItems.UPGRADE_SPEED_1.get()));
        if (cent.getProcessingSpeed() != 150) throw new AssertionError("generic speed upgrade accepted");
        cent.getItems().setStackInSlot(com.hbm.ntm.blockentity.GasCentBlockEntity.SLOT_UPGRADE,
                new ItemStack(com.hbm.ntm.registry.ModItems.UPGRADE_GC_SPEED.get()));
        if (cent.getProcessingSpeed() != 80 || cent.getConsumption() != 300) {
            throw new AssertionError("gas centrifuge upgrade contract");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void feedbackCastingHasNoSentinelsAndRecipesAreMaterialized(GameTestHelper helper) {
        var alternatives = net.minecraft.world.item.crafting.Ingredient.fromJson(
                com.google.gson.JsonParser.parseString("[{\"tag\":\"hbm_ntm_rebirth:feedback_missing\"},"
                        + "{\"item\":\"minecraft:diamond\"}]"));
        var visible = com.hbm.ntm.recipe.HbmIngredient.of(alternatives, 1).displayStacks();
        if (visible.size() != 1 || !visible.get(0).is(net.minecraft.world.item.Items.DIAMOND)) {
            throw new AssertionError("missing union tag leaked a sentinel: " + visible);
        }
        for (NTMMaterial material : Mats.orderedList) {
            for (var mold : com.hbm.ntm.item.FoundryMoldItem.molds()) {
                ItemStack output = mold.getOutput(material);
                if (output.is(net.minecraft.world.item.Items.BARRIER)
                        || output.is(com.hbm.ntm.registry.ModItems.NOTHING.get())) {
                    throw new AssertionError("nonexistent casting " + material.names[0] + " / " + mold.name());
                }
            }
        }
        var recipes = helper.getLevel().getRecipeManager();
        var steel = (com.hbm.ntm.recipe.BlastFurnaceRecipe) recipes.byKey(
                new ResourceLocation(HbmNtm.MOD_ID, "blast_furnace/steel_from_ore")).orElseThrow();
        ItemStack slag = steel.outputs().get(1).representativeStack();
        if (!slag.is(com.hbm.ntm.registry.ModItems.legacyItem("ingot_slag").get()) || slag.getCount() != 2) {
            throw new AssertionError("source ore recipe must yield two slag ingots: " + slag);
        }
        for (String path : List.of("parts/billet_uranium_from_nuggets", "parts/billet_uranium_from_ingots",
                "parts/nugget_uranium_from_billet", "parts/ingot_uranium_from_billets", "parts/upgrade_gc_speed")) {
            if (recipes.byKey(new ResourceLocation(HbmNtm.MOD_ID, path)).isEmpty()) {
                throw new AssertionError("missing published recipe " + path);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuggetMaterials")
    public static void allNuggetAndBilletConversionsPreserveActualCraftingQuantities(GameTestHelper helper) {
        int metals = 0;
        int billets = 0;
        for (ResourceLocation id : ForgeRegistries.ITEMS.getKeys()) {
            if (!id.getNamespace().equals(HbmNtm.MOD_ID) || !id.getPath().startsWith("nugget_")) continue;
            String material = id.getPath().substring("nugget_".length());
            // Mercury is a separate source drop hierarchy, not a solid metal nugget.
            if (material.startsWith("mercury")) continue;
            Item nugget = ForgeRegistries.ITEMS.getValue(id);
            Item ingot = material.equals("copper") ? net.minecraft.world.item.Items.COPPER_INGOT
                    : material.equals("lithium") ? nuggetTestItem("lithium")
                    : com.hbm.ntm.registry.ModItems.legacyItem("ingot_" + material) == null ? null
                    : nuggetTestItem("ingot_" + material);
            if (ingot != null) {
                assertActualMaterialCraft(helper, "9 nuggets -> ingot " + material, nugget, 9, ingot, 1);
                assertActualMaterialCraft(helper, "1 ingot -> 9 nuggets " + material, ingot, 1, nugget, 9);
                assertNoMaterialCraft(helper, "8 nuggets are insufficient " + material, nugget, 8, ingot, 1);
                metals++;
            }
            if (com.hbm.ntm.registry.ModItems.legacyItem("billet_" + material) != null) {
                Item billet = nuggetTestItem("billet_" + material);
                assertActualMaterialCraft(helper, "6 nuggets -> billet " + material, nugget, 6, billet, 1);
                assertActualMaterialCraft(helper, "1 billet -> 6 nuggets " + material, billet, 1, nugget, 6);
                assertNoMaterialCraft(helper, "5 nuggets are insufficient " + material, nugget, 5, billet, 1);
                if (ingot != null) {
                    assertActualMaterialCraft(helper, "2 ingots -> 3 billets " + material, ingot, 2, billet, 3);
                    assertActualMaterialCraft(helper, "3 billets -> 2 ingots " + material, billet, 3, ingot, 2);
                }
                billets++;
            }
        }
        if (metals != 57 || billets != 43) throw new AssertionError("nugget audit registry coverage changed: " + metals + "/" + billets);
        Item mercuryIngot = nuggetTestItem("ingot_mercury");
        Item fullDrop = com.hbm.ntm.registry.ModItems.MERCURY_DROP.get();
        Item tinyDrop = com.hbm.ntm.registry.ModItems.MERCURY_TINY_DROP.get();
        assertActualMaterialCraft(helper, "modern mercury ingot carrier -> nine full drops", mercuryIngot, 1, fullDrop, 9);
        assertActualMaterialCraft(helper, "nine full drops -> modern mercury ingot carrier", fullDrop, 9, mercuryIngot, 1);
        assertActualMaterialCraft(helper, "source full mercury drop -> nine tiny drops", fullDrop, 1, tinyDrop, 9);
        assertActualMaterialCraft(helper, "nine source tiny drops -> full mercury drop", tinyDrop, 9, fullDrop, 1);
        assertNoMaterialCraft(helper, "eight tiny mercury drops cannot form full drop", tinyDrop, 8, fullDrop, 1);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nuggetMaterials")
    public static void x5896NuggetsUseLiveTagsSourceMaterialIdentityAndHazards(GameTestHelper helper) {
        String[] materials = {"titanium", "copper", "tungsten", "aluminium", "boron", "sodium", "strontium", "lithium"};
        NTMMaterial[] expected = {Mats.MAT_TITANIUM, Mats.MAT_COPPER, Mats.MAT_TUNGSTEN, Mats.MAT_ALUMINIUM,
                Mats.MAT_BORON, Mats.MAT_SODIUM, Mats.MAT_STRONTIUM, Mats.MAT_LITHIUM};
        int[] legacyMetas = {2200, 2900, 7400, 1300, 500, 1100, 3800, 300};
        for (int index = 0; index < materials.length; index++) {
            String material = materials[index];
            ItemStack stack = new ItemStack(nuggetTestItem("nugget_" + material));
            if (!stack.is(net.minecraft.tags.ItemTags.create(new ResourceLocation("forge", "nuggets/" + material))))
                throw new AssertionError("new nugget missing its live material tag: " + material);
            assertSingle(material + " nugget unit", Mats.getMaterialsFromItem(stack), expected[index], MaterialShapes.NUGGET.q(1));
            ItemStack mapped = com.hbm.ntm.recipe.LegacyMetaItemMappings.stack(
                    com.hbm.ntm.recipe.LegacyMetaItemMappings.NUGGET_RAW, legacyMetas[index], 1).orElseThrow();
            if (!mapped.is(stack.getItem())) throw new AssertionError("wrong source nugget_raw meta " + legacyMetas[index]);
        }
        if (!new ItemStack(nuggetTestItem("nugget_aluminium")).is(net.minecraft.tags.ItemTags.create(
                new ResourceLocation("forge", "nuggets/aluminum")))) throw new AssertionError("aluminum alias absent");
        for (String material : List.of("lithium", "sodium")) {
            float hydro = com.hbm.ntm.radiation.HazardRegistry.getHazardLevel(new ItemStack(nuggetTestItem("nugget_" + material)),
                    com.hbm.ntm.radiation.HazardType.HYDROACTIVE);
            assertNear(material + " source hazNugget", com.hbm.ntm.radiation.RadiationConstants.NUGGET, hydro);
        }
        var copper = helper.getLevel().getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "parts/ingot_copper_from_nuggets")).orElseThrow();
        if (!copper.getResultItem(helper.getLevel().registryAccess()).is(net.minecraft.world.item.Items.COPPER_INGOT))
            throw new AssertionError("copper nuggets must craft the vanilla copper ingot");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machineRecipeSourceContracts")
    public static void mercuryMachineRecipesUseSourceRegistryDropIdentity(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        Item fullDrop = com.hbm.ntm.registry.ModItems.MERCURY_DROP.get();
        for (String[] entry : new String[][] {{"redstone_ore", "1"}, {"crystal_gold", "1"},
                {"crystal_redstone", "3"}, {"crystal_sulfur", "1"}, {"crystal_starmetal", "5"}}) {
            var recipe = (com.hbm.ntm.recipe.ItemProcessingRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                    "centrifuge/" + entry[0])).orElseThrow();
            int expected = Integer.parseInt(entry[1]);
            if (recipe.outputs().stream().noneMatch(output -> {
                ItemStack stack = output.representativeStack();
                return stack.is(fullDrop) && stack.getCount() == expected;
            })) throw new AssertionError("wrong source mercury full-drop output " + entry[0]);
        }
        for (String[] entry : new String[][] {{"redstone_block", "1"}, {"cinnabar_crystal", "3"}}) {
            ItemStack stack = manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                    "crystallizer/" + entry[0])).orElseThrow().getResultItem(helper.getLevel().registryAccess());
            if (!stack.is(fullDrop) || stack.getCount() != Integer.parseInt(entry[1]))
                throw new AssertionError("wrong crystallizer mercury identity " + entry[0]);
        }
        var cyclotron = (com.hbm.ntm.recipe.CyclotronRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "cyclotron/lithium_to_mercury")).orElseThrow();
        if (!cyclotron.output().is(fullDrop) || cyclotron.output().getCount() != 1)
            throw new AssertionError("lithium cyclotron must emit the full mercury drop");
        var polonium = (com.hbm.ntm.recipe.CyclotronRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "cyclotron/carbon_to_polonium")).orElseThrow();
        if (!polonium.input().test(new ItemStack(fullDrop), true)
                || polonium.input().test(new ItemStack(nuggetTestItem("ingot_mercury")), true))
            throw new AssertionError("cyclotron must distinguish source full drop from modern mercury ingot");
        for (String[] entry : new String[][] {{"crystal_gold", "2"}, {"crystal_starmetal", "8"}}) {
            var recipe = (com.hbm.ntm.recipe.ElectrolyserMetalRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                    "electrolyzer_metal/" + entry[0])).orElseThrow();
            if (recipe.byproducts().stream().noneMatch(stack -> stack.is(fullDrop)
                    && stack.getCount() == Integer.parseInt(entry[1])))
                throw new AssertionError("wrong electrolyzer metal mercury byproduct " + entry[0]);
        }
        var vitriol = (com.hbm.ntm.recipe.ElectrolyserFluidRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "electrolyzer_fluid/vitriol")).orElseThrow();
        if (vitriol.byproducts().stream().noneMatch(stack -> stack.is(fullDrop) && stack.getCount() == 1))
            throw new AssertionError("vitriol full-drop byproduct");
        var solidifier = (com.hbm.ntm.recipe.OilProcessingRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "solidifier/mercury")).orElseThrow();
        if (!solidifier.itemOutput().is(fullDrop) || solidifier.itemOutput().getCount() != 1)
            throw new AssertionError("solidified source mercury must be a full drop");
        helper.succeed();
    }

    private static Item nuggetTestItem(String name) {
        var item = com.hbm.ntm.registry.ModItems.legacyItem(name);
        if (item == null) throw new AssertionError("missing material item " + name);
        return item.get();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machineRecipeSourceContracts")
    public static void independentMachineAuditPreservesSourcePowerMaterialsAndCounts(GameTestHelper helper) {
        for (String path : List.of("soyuz_core", "soyuz", "soyuz_lander")) {
            var recipe = sourceMachineRecipe(helper, "assembly_machine/" + path);
            if (recipe.getPower() != 25_000) throw new AssertionError("source Soyuz HE/t " + path);
        }
        var satlink = sourceMachineRecipe(helper, "assembly_machine/satlink");
        if (satlink.getPower() != 1_000 || !satlink.getItemInputs().get(1).test(new ItemStack(nuggetTestItem("plate_aluminium"), 16))
                || satlink.getItemInputs().get(1).test(new ItemStack(nuggetTestItem("plate_steel"), 16)))
            throw new AssertionError("satlink needs source 1000 HE/t and AL plate, not steel");
        var gadget = sourceMachineRecipe(helper, "assembly_machine/nuke_gadget").getItemInputs().get(3);
        if (gadget.count() != 3 || !gadget.test(new ItemStack(nuggetTestItem("circuit_controller"), 3))
                || gadget.test(new ItemStack(nuggetTestItem("circuit_controller"), 2)))
            throw new AssertionError("Gadget source consumes three controllers");
        var pack = sourceMachineRecipe(helper, "assembly_machine/emptypackage");
        if (pack.getItemInputs().size() != 2 || pack.getItemInputs().get(1).count() != 2
                || !pack.getItemInputs().get(1).test(new ItemStack(nuggetTestItem("ingot_polymer"), 2)))
            throw new AssertionError("empty package source consumes two ANY_PLASTIC ingots as one ingredient");
        var heatsink = sourceMachineRecipe(helper, "assembly_machine/pwr_heatsink").getItemInputs().get(0);
        if (!heatsink.test(new ItemStack(nuggetTestItem("plate_cast_saturnite"), 4))
                || heatsink.test(new ItemStack(nuggetTestItem("plate_cast_bismuth_bronze"), 4)))
            throw new AssertionError("BIGMT is Saturnite, not any bismoid bronze");
        for (String path : List.of("assembly_machine/fusion_mhdt", "assembly_machine/x_satellite_ray_scan",
                "plasma_forge/icf_laser_capacitor", "plasma_forge/icf_laser_turbo", "plasma_forge/icf_core",
                "plasma_forge/dfc_stabilizer")) {
            var recipe = sourceMachineRecipe(helper, path);
            var sbd = recipe.getItemInputs().stream().filter(input -> "wireDenseSchrabidate".equals(input.legacyOreName()))
                    .findFirst().orElseThrow(() -> new AssertionError("missing source SBD wire " + path));
            if (!sbd.test(new ItemStack(nuggetTestItem("wire_dense_schrabidate"), sbd.count()))
                    || sbd.test(new ItemStack(nuggetTestItem("wire_dense_schrabidium"), sbd.count())))
                throw new AssertionError("SBD is Schrabidate and must reject Schrabidium " + path);
        }
        for (String path : List.of("circuit_controller", "circuit_controller_advanced")) {
            var recipe = (com.hbm.ntm.recipe.SolderingStationRecipe) helper.getLevel().getRecipeManager()
                    .byKey(new ResourceLocation(HbmNtm.MOD_ID, "soldering_station/" + path)).orElseThrow();
            if (recipe.pcb().get(1).count() != 4) throw new AssertionError("source soldering controller plastic quantity " + path);
        }
        var chip = (com.hbm.ntm.recipe.SolderingStationRecipe) helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, "soldering_station/sat_chip")).orElseThrow();
        if (!chip.output().is(com.hbm.ntm.registry.ModItems.SAT_CHIP.get()) || chip.duration() != 100 || chip.consumption() != 100
                || chip.toppings().size() != 2 || chip.toppings().get(0).count() != 8 || chip.toppings().get(1).count() != 2
                || chip.pcb().size() != 1 || chip.pcb().get(0).count() != 2 || chip.solder().get(0).count() != 4)
            throw new AssertionError("source satellite chip soldering recipe missing/altered");
        for (int line : new int[] {502, 508, 515, 522, 525, 529, 532, 535, 538, 541, 544,
                631, 645, 646, 647, 648, 649, 650, 651, 652, 653, 958}) {
            var recipe = (com.hbm.ntm.recipe.AnvilConstructionRecipe) helper.getLevel().getRecipeManager()
                    .byKey(new ResourceLocation(HbmNtm.MOD_ID,
                            "anvil_construction/source_recovered/canonical_" + line)).orElseThrow();
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                var serializer = com.hbm.ntm.recipe.ModRecipes.ANVIL_CONSTRUCTION.serializer().get();
                serializer.toNetwork(buffer, recipe);
                var synced = serializer.fromNetwork(recipe.getId(), buffer);
                require(synced != null && synced.inputs().size() == recipe.inputs().size()
                        && synced.outputs().size() == recipe.outputs().size()
                        && synced.tierLower() == recipe.tierLower(), "recovered anvil network contract " + line);
                var inventory = new net.minecraft.world.SimpleContainer(recipe.inputs().size());
                for (int slot = 0; slot < recipe.inputs().size(); slot++) {
                    var input = recipe.inputs().get(slot);
                    require(!input.displayStacks().isEmpty(), "empty recovered anvil material " + line);
                    var stack = input.displayStacks().get(0).copy();
                    stack.setCount(input.count());
                    inventory.setItem(slot, stack);
                }
                require(recipe.matches(inventory, helper.getLevel()) && synced.matches(inventory, helper.getLevel()),
                        "actual recovered anvil inputs " + line);
                inventory.setItem(0, ItemStack.EMPTY);
                require(!recipe.matches(inventory, helper.getLevel()), "missing anvil input accepted " + line);
            } finally {
                buffer.release();
            }
        }
        var zirconiumRod = (com.hbm.ntm.recipe.AnvilConstructionRecipe) helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, "anvil_construction/pile_rod_zirconium")).orElseThrow();
        require(zirconiumRod.inputs().get(0).count() == 3
                && zirconiumRod.outputs().get(0).representativeStack().getCount() == 1
                && zirconiumRod.outputs().get(0).representativeStack().getDamageValue() == 2,
                "canonical anvil zirconium rod requires three billets for one rod");
        for (var displays : List.of(com.hbm.ntm.recipe.FuelPoolRecipes.displayRecipes(),
                com.hbm.ntm.recipe.FuelPoolRecipes.displayRecipes(helper.getLevel()))) {
            int rodDisplays = 0;
            for (var entry : com.hbm.ntm.neutron.RBMKFuelRodRegistry.craftable()) {
                var rod = (com.hbm.ntm.item.RBMKFuelRodItem) nuggetTestItem(entry.legacyRodId());
                var display = displays.stream().filter(value -> value.input().is(rod)).findFirst().orElseThrow();
                var hot = rod.getState(display.input());
                var cold = rod.getState(display.output());
                require(display.output().is(rod) && hot.coreHeat() == 100 && hot.hullHeat() == 50
                        && cold.coreHeat() == 20 && cold.hullHeat() == 20
                        && hot.remainingYield() == 0.2D * entry.spec().totalYield()
                        && cold.remainingYield() == hot.remainingYield(), "source fuel pool rod display " + entry.legacyRodId());
                require(com.hbm.ntm.recipe.FuelPoolRecipes.cool(helper.getLevel(), display.input()).isEmpty(),
                        "rod display must not create a fixed replacement recipe");
                rodDisplays++;
            }
            require(rodDisplays > 0, "fuel pool source craftable rod display coverage");
        }
        for (String name : List.of("chip", "controller")) {
            var recycle = sourceMachineRecipe(helper, "precass/" + name + "_recycle");
            for (var output : recycle.getItemOutputEntries()) {
                require(Math.abs(output.toJson().getAsJsonObject().get("chance").getAsFloat() - 0.9F) < 0.00001F,
                        "source PrecAss ordinary recovery chance is ninety percent " + name);
            }
            if (name.equals("controller")) {
                require(recycle.getFluidOutputs().size() == 1 && recycle.getFluidOutputs().get(0).amount() == 900,
                        "source controller recovers ninety percent of one thousand mB");
            }
        }
        helper.succeed();
    }

    private static com.hbm.ntm.recipe.GenericMachineRecipe sourceMachineRecipe(GameTestHelper helper, String path) {
        return (com.hbm.ntm.recipe.GenericMachineRecipe) helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, path)).orElseThrow(() -> new AssertionError("missing source recipe " + path));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "anvilSmithingState")
    public static void sourceAnvilSmithingPreservesDamageHeatMoldsAndDynamicHandlers(GameTestHelper helper) {
        for (String tool : List.of("sword", "pickaxe", "axe", "shovel", "hoe")) {
            var recipe = sourceSmithingRecipe(helper, "cobalt_" + tool + "_to_decorated");
            var left = new ItemStack(nuggetTestItem("cobalt_" + tool));
            left.getOrCreateTag().putString("sourceSentinel", "extra NBT is allowed");
            var right = new ItemStack(nuggetTestItem("ingot_meteorite"));
            com.hbm.ntm.item.HotItem.heatUp(right, 1.0D);
            for (var candidate : List.of(recipe, networkSmithing(recipe))) {
                require(candidate.match(left, right, 3).matches(), "undamaged cobalt with extra NBT " + tool);
                require(!candidate.match(left, right, 2).matches(), "cobalt source tier " + tool);
                left.setDamageValue(1);
                require(!candidate.match(left, right, 3).matches(), "damaged cobalt must fail " + tool);
                left.setDamageValue(0);
                require(!candidate.match(right, left, 3).matches(), "cobalt smithing is ordered " + tool);
            }
        }
        String[][] molds = {
                {"mold_blade", "blade_titanium", "blade_tungsten"},
                {"mold_blades", "blades_steel", "blades_titanium"},
                {"mold_stamp", "stamp_stone_flat", "stamp_iron_flat", "stamp_steel_flat", "stamp_titanium_flat", "stamp_obsidian_flat"}
        };
        var moldBase = new ItemStack(nuggetTestItem("mold_base"));
        for (String[] row : molds) {
            var recipe = sourceSmithingRecipe(helper, row[0]);
            for (int index = 1; index < row.length; index++) {
                var sample = new ItemStack(nuggetTestItem(row[index]));
                sample.getOrCreateTag().putBoolean("sourceSentinel", true);
                for (var candidate : List.of(recipe, networkSmithing(recipe))) {
                    require(candidate.match(sample, moldBase, 1).matches(), "mold exact allowed sample " + row[index]);
                    var match = candidate.match(sample, moldBase, 1);
                    require(match.consumeLeft(candidate) == 0 && match.consumeRight(candidate) == 1,
                            "mold preserves sample and consumes base " + row[index]);
                    sample.setDamageValue(1);
                    require(!candidate.match(sample, moldBase, 1).matches(), "mold exact rejects damaged sample " + row[index]);
                    sample.setDamageValue(0);
                    sample.setCount(2);
                    require(!candidate.match(sample, moldBase, 1).matches(), "mold exact requires exact count " + row[index]);
                    sample.setCount(1);
                }
            }
        }
        var prefix = sourceSmithingRecipe(helper, "mold_plate");
        require(prefix.match(new ItemStack(nuggetTestItem("plate_copper")), moldBase, 1).matches(),
                "mold prefix accepts another material in same shape");
        require(!prefix.match(new ItemStack(nuggetTestItem("plate_cast_iron")), moldBase, 1).matches()
                && !prefix.match(new ItemStack(nuggetTestItem("plate_welded_iron")), moldBase, 1).matches(),
                "mold plate refuses longer cast/welded shapes");
        var hot = sourceSmithingRecipe(helper, "ingot_meteorite_to_forged");
        var hotLeft = new ItemStack(nuggetTestItem("ingot_meteorite"));
        var hotRight = hotLeft.copy();
        com.hbm.ntm.item.HotItem.heatUp(hotLeft, 0.8D);
        com.hbm.ntm.item.HotItem.heatUp(hotRight, 0.6D);
        require(hot.match(hotLeft, hotRight, 3).matches(), "source hot recipe accepts both usable heats");
        require(Math.abs(com.hbm.ntm.item.HotItem.heatRatio(hot.result(hotLeft, hotRight)) - 0.7D) < 0.03D,
                "hot output inherits average input heat");
        com.hbm.ntm.item.HotItem.heatUp(hotRight, 0.4D);
        require(!hot.match(hotLeft, hotRight, 3).matches(), "hot recipe rejects input below half heat");
        var cyanide = sourceSmithingRecipe(helper, "food_cyanide");
        var food = new ItemStack(net.minecraft.world.item.Items.BREAD, 4);
        food.getOrCreateTag().putString("sourceSentinel", "preserved");
        for (String pill : List.of("plan_c", "pill_red")) {
            var ingredient = new ItemStack(nuggetTestItem(pill));
            require(cyanide.match(food, ingredient, 1).matches(), "cyanide accepts arbitrary food " + pill);
            var result = cyanide.result(food, ingredient);
            require(result.getCount() == 1 && result.getTag().getString("sourceSentinel").equals("preserved")
                    && result.getTag().getBoolean(pill.equals("plan_c") ? "ntmCyanide" : "ntmRedPill"),
                    "cyanide copies source food with correct tag " + pill);
        }
        var rename = sourceSmithingRecipe(helper, "rename");
        var nameTag = new ItemStack(net.minecraft.world.item.Items.NAME_TAG);
        nameTag.setHoverName(net.minecraft.network.chat.Component.literal("\\&aSource"));
        var renamed = rename.result(food, nameTag);
        var renameMatch = rename.match(food, nameTag, 1);
        require(renameMatch.matches() && renameMatch.consumeLeft(rename) == 1 && renameMatch.consumeRight(rename) == 0
                && renamed.getCount() == 1 && renamed.getHoverName().getString().equals("\u00A7r\u00A7aSource")
                && renamed.getTag().getString("sourceSentinel").equals("preserved"),
                "rename preserves source NBT, converts escape and keeps reusable name tag");
        helper.succeed();
    }

    private static com.hbm.ntm.recipe.AnvilSmithingRecipe sourceSmithingRecipe(GameTestHelper helper, String name) {
        return (com.hbm.ntm.recipe.AnvilSmithingRecipe) helper.getLevel().getRecipeManager()
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, "anvil_smithing/" + name)).orElseThrow();
    }

    private static com.hbm.ntm.recipe.AnvilSmithingRecipe networkSmithing(com.hbm.ntm.recipe.AnvilSmithingRecipe recipe) {
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            var serializer = com.hbm.ntm.recipe.ModRecipes.ANVIL_SMITHING.serializer().get();
            serializer.toNetwork(buffer, recipe);
            var result = serializer.fromNetwork(recipe.getId(), buffer);
            if (result == null) throw new AssertionError("missing smithing network result");
            return result;
        } finally {
            buffer.release();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "silexTinyWaste")
    public static void sourceSilexTinyWasteDefaultsRetainOutputsAndUseCurrentDatapackRecipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var originals = List.copyOf(manager.getRecipes());
        var checked = new java.util.ArrayList<com.hbm.ntm.recipe.SilexRecipe>();
        for (var tiny : manager.getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.SILEX.type().get())) {
            String name = tiny.getId().getPath();
            if (!name.startsWith("silex/nuclear_waste_") || !name.contains("_tiny_")) continue;
            String bulkName = name.replace("_tiny_", "_");
            var bulk = (com.hbm.ntm.recipe.SilexRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, bulkName)).orElseThrow();
            require(tiny.fluidProduced() == bulk.fluidProduced() / 900 * 100
                    && tiny.fluidConsumed() == bulk.fluidConsumed() && tiny.laserStrength() == bulk.laserStrength(),
                    "source tiny fluid rule " + name);
            require(tiny.outputs().size() == bulk.outputs().size(), "tiny preserves all weighted output slots " + name);
            for (int index = 0; index < tiny.outputs().size(); index++) {
                var output = tiny.outputs().get(index); var bulkOutput = bulk.outputs().get(index);
                require(ItemStack.matches(output.stack(), bulkOutput.stack()) && output.weight() == bulkOutput.weight(),
                        "tiny shares source material/count/weight " + name + "/" + index);
            }
            var sample = tiny.itemSource().displayStacks().get(0).copy();
            require(com.hbm.ntm.recipe.SilexRecipeRuntime.find(level, sample).orElseThrow().getId().equals(tiny.getId()),
                    "published tiny default reaches actual runtime " + name);
            var wrong = sample.copy();
            wrong.setDamageValue((sample.getDamageValue() + 1) % (name.contains("_long_") ? 5 : 8));
            require(!tiny.matches(wrong), "tiny isotope predicate rejects wrong metadata " + name);
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                var serializer = com.hbm.ntm.recipe.ModRecipes.SILEX.serializer().get();
                serializer.toNetwork(buffer, tiny);
                var synced = serializer.fromNetwork(tiny.getId(), buffer);
                require(synced != null && synced.matches(sample) && !synced.matches(wrong)
                        && synced.fluidProduced() == tiny.fluidProduced() && synced.totalWeight() == tiny.totalWeight(),
                        "tiny recipe network retains source contract " + name);
            } finally { buffer.release(); }
            checked.add(tiny);
        }
        require(checked.size() == 24, "all 24 independently source-expanded tiny waste defaults reach manager");
        var selected = checked.get(0);
        var sample = selected.itemSource().displayStacks().get(0).copy();
        var replacement = new com.hbm.ntm.recipe.SilexRecipe(selected.getId(), selected.itemSource(),
                com.hbm.ntm.fluid.HbmFluids.NONE, 321, 17, selected.laserStrength(),
                List.of(new com.hbm.ntm.recipe.SilexRecipe.WeightedOutput(new ItemStack(net.minecraft.world.item.Items.FLINT, 3), 7)),
                selected.sourceOrder());
        try {
            var changed = new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>();
            for (var recipe : originals) if (!recipe.getId().equals(selected.getId())) changed.add(recipe);
            changed.add(replacement);
            manager.replaceRecipes(changed);
            var actual = com.hbm.ntm.recipe.SilexRecipeRuntime.find(level, sample).orElseThrow();
            require(actual.fluidProduced() == 321 && actual.fluidConsumed() == 17
                    && actual.outputs().get(0).stack().is(net.minecraft.world.item.Items.FLINT)
                    && actual.outputs().get(0).stack().getCount() == 3 && actual.totalWeight() == 7,
                    "tiny lookup uses current datapack replacement output/count/weight");
            changed.remove(replacement);
            manager.replaceRecipes(changed);
            require(com.hbm.ntm.recipe.SilexRecipeRuntime.find(level, sample).isEmpty(),
                    "removed tiny recipe stays absent with bulk recipe present and no hardcoded fallback");
        } finally { manager.replaceRecipes(originals); }
        require(com.hbm.ntm.recipe.SilexRecipeRuntime.find(level, sample).orElseThrow().getId().equals(selected.getId()),
                "tiny lookup resumes restored current manager");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machineRecipeSourceContracts")
    public static void publishedOilAndRotaryRecipesUseFinalSourceFuelTraitsAnd72QuantumIngots(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        for (String excluded : List.of("assembly_machine/50bmgbypass", "pedestal/gun_minigun_lacunae",
                "pedestal/gun_laser_pistol_morning_glory")) {
            if (manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, excluded)).isPresent())
                throw new AssertionError("excluded red-room reward recipe was restored: " + excluded);
        }
        for (int page = 1; page <= 8; page++) {
            if (manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, "press/page_of_page" + page)).isPresent())
                throw new AssertionError("excluded book_of_ manual page recipe restored: " + page);
        }
        int[] checked = {0, 0, 0};
        for (var entry : com.hbm.ntm.fluid.LegacyOilFluidRecipes.cokingRecipes()) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "coker/" + entry.getKey().toPath());
            var recipe = (com.hbm.ntm.recipe.OilProcessingRecipe) manager.byKey(id).orElseThrow();
            var expected = entry.getValue();
            if (recipe.primaryInput().amount() != expected.inputAmount()) throw new AssertionError("stale Coker fuel cost " + id);
            if (expected.byproduct() != null && recipe.fluidOutputs().stream().noneMatch(output -> output.equals(expected.byproduct())))
                throw new AssertionError("stale Coker byproduct amount " + id);
            checked[0]++;
        }
        for (var entry : com.hbm.ntm.fluid.LegacyOilFluidRecipes.solidificationRecipes()) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "solidifier/" + entry.getKey().toPath());
            var recipe = (com.hbm.ntm.recipe.OilProcessingRecipe) manager.byKey(id).orElseThrow();
            if (recipe.primaryInput().amount() != entry.getValue().inputAmount()) throw new AssertionError("stale solidifier fuel cost " + id);
            checked[1]++;
        }
        for (var recipe : manager.getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.PYRO_OVEN.type().get())) {
            if (!recipe.getId().getPath().startsWith("pyro_oven/solid_fuel_from_")) continue;
            var fluid = recipe.inputFluid().orElseThrow();
            long heat = fluid.type().getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class).getHeatEnergyPerBucket();
            long energy = fluid.type() == com.hbm.ntm.fluid.HbmFluids.BALEFIRE ? 24_000_000L : 1_440_000L;
            int amount = (int) (energy * 1000L * .5D / heat);
            if (amount > 10_000) amount -= amount % 1000;
            else if (amount > 1000) amount -= amount % 100;
            else if (amount > 100) amount -= amount % 10;
            if (fluid.amount() != Math.max(1, amount)) throw new AssertionError("stale Pyro final heat cost " + recipe.getId());
            checked[2]++;
        }
        if (checked[0] != 33 || checked[1] != 47 || checked[2] != 27)
            throw new AssertionError("fuel matrix narrowed " + java.util.Arrays.toString(checked));
        String[] rotary = {"steel_from_coal", "steel_from_coke", "steel_fragments_from_coal", "steel_fragments_from_coke",
                "steel_fragments_from_coke_flux", "desh_from_lightoil", "gunmetal", "weaponsteel_flux", "saturnite",
                "saturnite_borax", "aluminium_from_sodium_aluminate", "aluminium_flux"};
        int[] ingots = {1, 1, 2, 3, 4, 1, 4, 1, 2, 4, 2, 3};
        for (int index = 0; index < rotary.length; index++) {
            var recipe = (com.hbm.ntm.recipe.RotaryFurnaceRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                    "rotary_furnace/" + rotary[index])).orElseThrow();
            if (recipe.output().amount != ingots[index] * 72) throw new AssertionError("wrong source 72q ingot output " + rotary[index]);
        }
        var cinnabar = (com.hbm.ntm.recipe.ItemProcessingRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "crystallizer/cinnabar_crystal")).orElseThrow();
        ItemStack mercury = cinnabar.getResultItem(helper.getLevel().registryAccess());
        if (!mercury.is(com.hbm.ntm.registry.ModItems.MERCURY_DROP.get()) || mercury.getCount() != 3)
            throw new AssertionError("cinnabar crystal must yield three source registered full mercury drops");
        helper.succeed();
    }

    private static net.minecraft.world.inventory.CraftingContainer nuggetTestGrid(Item input, int count) {
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(new NuggetTestMenu(), 3, 3);
        for (int slot = 0; slot < count; slot++) grid.setItem(slot, new ItemStack(input));
        return grid;
    }

    private static boolean hasActualMaterialCraft(GameTestHelper helper, Item input, int inputs, Item output, int outputs) {
        var grid = nuggetTestGrid(input, inputs);
        return helper.getLevel().getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)
                .stream().anyMatch(recipe -> {
                    if (!recipe.matches(grid, helper.getLevel())) return false;
                    ItemStack result = recipe.assemble(grid, helper.getLevel().registryAccess());
                    return result.is(output) && result.getCount() == outputs;
                });
    }

    private static void assertActualMaterialCraft(GameTestHelper helper, String subject, Item input, int inputs, Item output, int outputs) {
        if (!hasActualMaterialCraft(helper, input, inputs, output, outputs)) throw new AssertionError(subject);
    }

    private static void assertNoMaterialCraft(GameTestHelper helper, String subject, Item input, int inputs, Item output, int outputs) {
        if (hasActualMaterialCraft(helper, input, inputs, output, outputs)) throw new AssertionError(subject);
    }

    private static final class NuggetTestMenu extends net.minecraft.world.inventory.AbstractContainerMenu {
        private NuggetTestMenu() { super(null, -1); }
        @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(net.minecraft.world.entity.player.Player player) { return false; }
    }

    private static void assertNear(String subject, float expected, float actual) {
        if (Math.abs(expected - actual) > 0.0001F) {
            throw new AssertionError(subject + " expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertIngotCarrier(String path, NTMMaterial expectedMaterial) {
        if (!expectedMaterial.autogen.contains(MaterialShapes.INGOT)) {
            throw new AssertionError(path + " is missing legacy INGOT autogen shape");
        }
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
        if (item == null) {
            throw new AssertionError("missing registered material item: " + path);
        }
        ItemStack input = new ItemStack(item);
        assertSingle(path + " raw identity", Mats.getMaterialsFromItem(input), expectedMaterial, MaterialShapes.INGOT.q(1));
        assertSingle(path + " crucible fallback", CrucibleSmeltingRecipeRuntime.baseMaterials((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial, MaterialShapes.INGOT.q(1));
        assertSingle(path + " smelting fallback", CrucibleSmeltingRecipeRuntime.getSmeltingMaterialsFromItem((net.minecraft.world.item.crafting.RecipeManager) null, input), expectedMaterial, MaterialShapes.INGOT.q(1));
    }

    private static void assertSingle(String subject, List<MaterialStack> stacks, NTMMaterial expectedMaterial) {
        if (stacks.size() != 1 || stacks.get(0).material != expectedMaterial) {
            throw new AssertionError(subject + " expected " + expectedMaterial.names[0] + " but got " + stacks);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryReservoirStorage")
    public static void foundryReservoirSharesMixedMaterialsCapacityAndTopologyWithoutPipeTicks(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(12, 5, 12));
        var cells = List.of(pos, pos.east(), pos.east(2), pos.above());
        try {
            for (var cell : cells) level.setBlock(cell, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            var first = (FoundryTankBlockEntity) level.getBlockEntity(pos);
            var last = (FoundryTankBlockEntity) level.getBlockEntity(pos.east(2));
            int capacity = FoundryTankBlockEntity.CELL_CAPACITY * 4;
            require(first.getPoolSize() == 4 && last.getCapacity() == capacity, "six-face connected whole pool capacity");
            require(last.pour(level, last.getBlockPos(), Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 3000)) == null,
                    "far endpoint injects beyond one physical cell capacity immediately");
            require(first.flow(level, pos, Direction.WEST, new MaterialStack(Mats.MAT_COPPER, 3000)) == null, "channel-side flow injects second material into whole pool");
            require(first.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_CARBON, 100)) == null, "additive can be buffered as in crucible");
            require(last.getAmount() == 6100 && first.getMaterials().size() == 3, "shared view independent of inlet and ticks");
            require(first.getRenderAmount() == 6100 / 3 && ((FoundryTankBlockEntity) level.getBlockEntity(pos.above())).getRenderAmount() == 0,
                    "common horizontal level fills bottom layer before upper cells");
            var rest = last.pour(level, last.getBlockPos(), Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_GOLD, capacity));
            require(rest != null && rest.amount == 6100 && last.getAmount() == capacity, "mixed combined capacity yields exact remainder");
            require(!first.canAcceptPartialFlow(level, pos, Direction.UP, new MaterialStack(Mats.MAT_IRON, 1)), "full pool rejects more at every cell");
            var saved = cells.stream().map(cell -> level.getBlockEntity(cell).saveWithoutMetadata()).toList();
            for (int index = 0; index < cells.size(); index++) {
                var fresh = new FoundryTankBlockEntity(cells.get(index), level.getBlockState(cells.get(index)));
                fresh.load(saved.get(index)); level.setBlockEntity(fresh); fresh.onLoad();
            }
            first = (FoundryTankBlockEntity) level.getBlockEntity(pos);
            last = (FoundryTankBlockEntity) level.getBlockEntity(pos.east(2));
            require(first.getAmount() == capacity && last.getMaterials().size() == 4, "per-cell disk shares restore one aggregate without duplicate owners");
            int localRemoved = Mats.readList(level.getBlockEntity(pos.east()).saveWithoutMetadata().getList("reservoirMaterials", 10))
                    .stream().mapToInt(stack -> stack.amount).sum();
            level.removeBlock(pos.east(), false);
            require(first.getPoolSize() == 2 && last.getPoolSize() == 1, "bridge removal splits topology immediately");
            int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos.east()).inflate(2))
                    .stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).map(com.hbm.ntm.item.FoundryScrapsItem::getMaterial)
                    .filter(java.util.Objects::nonNull).mapToInt(stack -> stack.amount).sum();
            require(dropped == localRemoved && first.getAmount() + last.getAmount() + dropped == capacity, "only broken cell share drops, two surviving components conserve all materials");
            level.setBlock(pos.east(), ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            require(last.getPoolSize() == 4 && last.getAmount() == capacity - dropped, "rejoin merges shares without duplicated storage");
        } finally {
            for (var cell : cells) if (level.getBlockEntity(cell) instanceof FoundryTankBlockEntity tank) tank.clearMaterial();
            for (var cell : cells) level.removeBlock(cell, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(5))
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryReservoirOutputs")
    public static void foundryReservoirRemoteOutletsAndSlagtapsHonorHeldItemWhitelistBlacklistAndRedstone(GameTestHelper helper) {
        var level = helper.getLevel(); long oldTime = level.getGameTime(); int n = 0;
        try { for (boolean slag : List.of(false, true)) for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = helper.absolutePos(new BlockPos(200 + n++ * 10, 200, 200));
            var far = pos.relative(side.getOpposite(), 2); var middle = pos.relative(side.getOpposite());
            var outletPos = pos.relative(side);
            for (var cell : List.of(pos, middle, far)) level.setBlock(cell, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            var block = (FoundryOutletBlock) (slag ? ModBlocks.FOUNDRY_SLAGTAP.get() : ModBlocks.FOUNDRY_OUTLET.get());
            level.setBlock(outletPos, block.defaultBlockState().setValue(FoundryOutletBlock.FACING, side), Block.UPDATE_ALL);
            var outlet = (FoundryOutletBlockEntity) level.getBlockEntity(outletPos);
            var pool = (FoundryTankBlockEntity) level.getBlockEntity(far);
            var receiverPos = outletPos.below(2);
            FoundryCastingBlockEntity casting = null;
            if (slag) level.setBlock(outletPos.below(3), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            else {
                level.setBlock(receiverPos, ModBlocks.FOUNDRY_MOLD.get().defaultBlockState(), Block.UPDATE_ALL);
                casting = (FoundryCastingBlockEntity) level.getBlockEntity(receiverPos);
                require(casting.installMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2)), "real ingot mold receiver");
            }
            try {
                pool.pour(level, far, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 72));
                pool.pour(level, far, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 72));
                var player = helper.makeMockSurvivalPlayer();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
                block.use(outlet.getBlockState(), level, outletPos, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(outletPos), Direction.UP, outletPos, false));
                require(outlet.getFilter() == Mats.MAT_IRON, "ordinary held iron marks existing filter");
                level.setBlock(outletPos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                require(outlet.isClosed(), "real redstone closes outlet");
                MaterialStack rejected = outlet.flow(level, outletPos, side.getOpposite(), new MaterialStack(Mats.MAT_IRON, 72));
                require(rejected != null && rejected.amount == 72, "flow revalidates redstone even for direct callers");
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1000 + n * 20);
                FoundryTankBlockEntity.serverTick(level, far, pool.getBlockState(), pool);
                require(pool.getAmount() == 144, "closed outlet never drains shared buffer");
                level.removeBlock(outletPos.above(), false);
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1005 + n * 20);
                FoundryTankBlockEntity.serverTick(level, far, pool.getBlockState(), pool);
                assertSingle("whitelist retains copper slag=" + slag + " facing=" + side
                        + " inputReady=" + outlet.canAcceptPartialFlow(level, outletPos, side.getOpposite(), new MaterialStack(Mats.MAT_IRON,72))
                        + " contents=" + pool.getMaterials().stream().map(value -> value.material.names[0] + ":" + value.amount).toList(),
                        pool.getMaterials(), Mats.MAT_COPPER, 72);
                if (!slag) require(casting.getMaterialType() == Mats.MAT_IRON && casting.getAmount() == 72, "far inlet feeds actual outlet/mold directly");
                else require(level.getBlockEntity(receiverPos) instanceof com.hbm.ntm.blockentity.FoundrySlagBlockEntity material
                        && material.getMaterialType() == Mats.MAT_IRON && material.getAmount() == 72, "real slagtap deposits selected material");
                pool.pour(level, far, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 31));
                block.onToolUse(level, player, outletPos, Direction.UP, Vec3.ZERO, com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL);
                require(outlet.isInvertFilter(), "hand drill flips selected material to rejection");
                outlet.clearFilter(); player.setShiftKeyDown(true);
                block.use(outlet.getBlockState(), level, outletPos, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(outletPos), Direction.UP, outletPos, false));
                require(outlet.getFilter() == Mats.MAT_IRON && outlet.isInvertFilter(), "held item sneak-click directly marks a refused material");
                player.setShiftKeyDown(false);
                if (!slag) casting.clearMaterial(); else level.removeBlock(receiverPos, false);
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1010 + n * 20);
                FoundryTankBlockEntity.serverTick(level, far, pool.getBlockState(), pool);
                assertSingle("blacklist retains iron", pool.getMaterials(), Mats.MAT_IRON, 31);
                if (!slag) require(casting.getMaterialType() == Mats.MAT_COPPER && casting.getAmount() == 72, "blacklist skips stored iron and outputs other material");
            } finally {
                pool.clearMaterial();
                if (casting != null) { casting.clearMaterial(); casting.removeMold(); }
                for (var cell : List.of(outletPos, pos, middle, far, receiverPos, outletPos.below(3))) level.removeBlock(cell, false);
            }
        }} finally { ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryReservoirRelay")
    public static void foundryReservoirOutletsRelayAdditivesWithDownstreamCapacityAndFilters(GameTestHelper helper) {
        var level = helper.getLevel(); long oldTime = level.getGameTime(); int n = 0;
        try { for (Direction side : Direction.Plane.HORIZONTAL) {
            var pos = helper.absolutePos(new BlockPos(320 + n++ * 10, 200, 320));
            var outletPos = pos.relative(side); var receiverPos = outletPos.below(2);
            var cells = List.of(pos, pos.relative(side.getOpposite()), receiverPos);
            for (var cell : cells) level.setBlock(cell, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(outletPos, ModBlocks.FOUNDRY_OUTLET.get().defaultBlockState().setValue(FoundryOutletBlock.FACING, side), Block.UPDATE_ALL);
            var source = (FoundryTankBlockEntity) level.getBlockEntity(pos);
            var receiver = (FoundryTankBlockEntity) level.getBlockEntity(receiverPos);
            var outlet = (FoundryOutletBlockEntity) level.getBlockEntity(outletPos);
            try {
                source.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_CARBON, 1000));
                source.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 1000));
                receiver.pour(level, receiverPos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 2500));
                outlet.markFilter(Mats.MAT_CARBON, false);
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(2000 + n * 20);
                FoundryTankBlockEntity.serverTick(level, pos, source.getBlockState(), source);
                require(receiver.getAmount() == 2592 && source.getAmount() == 1908,
                        "outlet lets downstream pool accept additive and returns exact partial overflow");
                require(receiver.getMaterials().stream().filter(stack -> stack.material == Mats.MAT_CARBON)
                        .mapToInt(stack -> stack.amount).sum() == 92, "downstream pool receives only allowed carbon");
                var refused = outlet.flow(level, outletPos, side.getOpposite(), new MaterialStack(Mats.MAT_CARBON, 10));
                require(refused != null && refused.amount == 10, "full downstream pool leaves offered material untouched");
                receiver.clearMaterial(); outlet.markFilter(Mats.MAT_IRON, true);
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(2005 + n * 20);
                FoundryTankBlockEntity.serverTick(level, pos, source.getBlockState(), source);
                assertSingle("blacklist keeps iron in source pool", source.getMaterials(), Mats.MAT_IRON, 1000);
                assertSingle("ordinary outlet relays remaining additive into downstream pool", receiver.getMaterials(), Mats.MAT_CARBON, 908);
            } finally {
                source.clearMaterial(); receiver.clearMaterial(); level.removeBlock(outletPos, false);
                for (var cell : cells) level.removeBlock(cell, false);
            }
        }} finally { ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryReservoirMenu")
    public static void foundryReservoirMenuSyncsAllMaterialsAndClipsLayoutInsideSuppliedGreenFrame(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(22, 5, 22));
        level.setBlock(pos, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.east(), ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        var pool = (FoundryTankBlockEntity) level.getBlockEntity(pos); var other = (FoundryTankBlockEntity) level.getBlockEntity(pos.east());
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level); player.setPos(Vec3.atCenterOf(pos));
        var menu = new com.hbm.ntm.menu.FoundryTankMenu(71, player.getInventory(), other);
        try {
            pool.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 3000));
            pool.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_GOLD, 1000));
            pool.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_CARBON, 100));
            menu.broadcastChanges();
            require(menu.poolSize() == 2 && menu.capacity() == 5184 && menu.getMaterials().size() == 3, "clicked remote cell menu shows whole buffer");
            require(menu.slots.size() == 36 && menu.getSlot(0).x == 8 && menu.getSlot(0).y == 132
                    && menu.getSlot(27).y == 190, "new texture player inventory positions match published pixels");
            var mirror = new com.hbm.ntm.menu.FoundryTankMenu(72, player.getInventory(),
                    new FoundryTankBlockEntity(pos, pool.getBlockState()));
            menu.setSynchronizer(new net.minecraft.world.inventory.ContainerSynchronizer() {
                public void sendInitialData(net.minecraft.world.inventory.AbstractContainerMenu ignored,
                        net.minecraft.core.NonNullList<ItemStack> stacks, ItemStack carried, int[] data) {
                    for (int index = 0; index < data.length; index++) mirror.setData(index, (short) data[index]);
                }
                public void sendSlotChange(net.minecraft.world.inventory.AbstractContainerMenu ignored, int index, ItemStack stack) { }
                public void sendCarriedChange(net.minecraft.world.inventory.AbstractContainerMenu ignored, ItemStack stack) { }
                public void sendDataChange(net.minecraft.world.inventory.AbstractContainerMenu ignored, int index, int value) {
                    mirror.setData(index, (short) value);
                }
            });
            menu.broadcastFullState();
            require(mirror.capacity() == 5184 && mirror.poolSize() == 2 && mirror.getMaterials().size() == 3
                    && mirror.getMaterials().stream().mapToInt(stack -> stack.amount).sum() == 4100,
                    "actual signed-short DataSlot transport reconstructs complete aggregate in receiver menu");
            var clientPool = new FoundryTankBlockEntity(pos, pool.getBlockState());
            clientPool.handleUpdateTag(pool.getUpdateTag());
            require(clientPool.getAmount() <= FoundryTankBlockEntity.CELL_CAPACITY, "world snapshot keeps local disk ownership distinct from aggregate view");
            require(menu.stillValid(player), "nearby menu valid at any member");
            player.setPos(Vec3.atCenterOf(pos).add(30, 0, 0)); require(!menu.stillValid(player), "remote menu cannot stay open beyond source reach");
            long cumulative = 0; int previous = 0;
            for (var stack : menu.getMaterials()) {
                cumulative += stack.amount;
                int height = com.hbm.ntm.menu.FoundryTankLayout.height(cumulative, menu.capacity());
                require(height >= previous && height <= 79 && 94 - height >= 15, "every material segment remains inside green frame y15..93");
                previous = height;
            }
            require(com.hbm.ntm.menu.FoundryTankLayout.height(Long.MAX_VALUE / 100, 1) == 79, "overfull GUI snapshot clamps to interior height");
            require(com.hbm.ntm.menu.FoundryTankLayout.X == 67 && com.hbm.ntm.menu.FoundryTankLayout.WIDTH == 34, "x67..100 excludes green border");
        } finally { pool.clearMaterial(); level.removeBlock(pos, false); level.removeBlock(pos.east(), false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryReservoirShovel")
    public static void foundryReservoirShovelDrainsEveryConnectedMaterialThroughLiveLootExactlyOnce(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(35, 6, 35));
        var cells = List.of(pos, pos.east(), pos.east(2));
        var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(value -> java.util.Map.class.isAssignableFrom(value.getType()) && value.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();
        field.setAccessible(true); Object original = field.get(manager);
        for (var cell : cells) level.setBlock(cell, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        var pool = (FoundryTankBlockEntity) level.getBlockEntity(pos);
        try {
            pool.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 3000));
            pool.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 1000));
            var remote = (FoundryTankBlockEntity) level.getBlockEntity(pos.east(2));
            var query = remote.getScrapDrops();
            require(query.size() == 2 && pool.getAmount() == 4000, "whole pool pure loot query merges same material across cell shares");
            var player = helper.makeMockSurvivalPlayer();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SHOVEL));
            var block = ModBlocks.FOUNDRY_TANK.get();
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos.east(2)), Direction.UP, pos.east(2), false);
            block.use(remote.getBlockState(), level, pos.east(2), player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            require(cells.stream().allMatch(cell -> ((FoundryTankBlockEntity) level.getBlockEntity(cell)).isEmpty()), "shovel on remote empty local cell clears whole pool");
            var recovered = new java.util.ArrayList<MaterialStack>();
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                var material = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(player.getInventory().getItem(slot));
                if (material != null) recovered.add(material);
            }
            require(recovered.size() == 2 && recovered.stream().mapToInt(stack -> stack.amount).sum() == 4000, "all connected quantities returned once");
            pool.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_GOLD, 23));
            @SuppressWarnings("unchecked") var replacements = new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) original);
            replacements.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                    new ResourceLocation(HbmNtm.MOD_ID, "blocks/foundry_tank_scrap")), net.minecraft.world.level.storage.loot.LootTable.EMPTY);
            field.set(manager, replacements);
            require(remote.drainScrapDrops().isEmpty() && pool.isEmpty(), "current empty table governs whole-pool recovery without fallback");
        } finally {
            field.set(manager, original); pool.clearMaterial(); for (var cell : cells) level.removeBlock(cell, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryReservoirNatural", timeoutTicks = 2400)
    public static void foundryReservoirMixedSharesSurviveActualChunkUnloadAndRestoreRemoteOutletAccess(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(36000, 200, 36000));
        var pos = new BlockPos((anchor.getX() & ~15) + 7, anchor.getY(), (anchor.getZ() & ~15) + 7);
        var chunk = new net.minecraft.world.level.ChunkPos(pos); int[] phase = {0};
        level.setChunkForced(chunk.x, chunk.z, true); var originalChunk = level.getChunkAt(pos);
        boolean[] unloaded = {false};
        java.util.function.Consumer<net.minecraftforge.event.level.ChunkEvent.Unload> unloadListener = event -> {
            if (event.getChunk() == originalChunk) unloaded[0] = true;
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(unloadListener);
        for (var cell : List.of(pos, pos.east())) level.setBlock(cell, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        var original = (FoundryTankBlockEntity) level.getBlockEntity(pos);
        original.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 3000));
        original.pour(level, pos, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 1000));
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    require(original.getAmount() == 4000, "actual ticks preserve mixed shares before unload");
                    level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    // hasChunk becomes false as the ticket is downgraded, before ChunkMap's
                    // pending unload/save finishes. Wait for the actual lifecycle transition.
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !unloaded[0]) return;
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(unloadListener);
                    level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phase[0] = 2; return;
                }
                var fresh = (FoundryTankBlockEntity) level.getBlockEntity(pos);
                if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    require(fresh != null && fresh != original && fresh.getPoolSize() == 2
                            && fresh.getAmount() == 4000 && fresh.getMaterials().size() == 2,
                            "fresh disk instances rebuild exact mixed connected pool without double owner: same="
                                    + (fresh == original) + " size=" + (fresh == null ? -1 : fresh.getPoolSize())
                                    + " amount=" + (fresh == null ? -1 : fresh.getAmount())
                                    + " materials=" + (fresh == null ? -1 : fresh.getMaterials().size()));
                    var nozzle = pos.east(2); var mold = nozzle.below(2);
                    level.setBlock(nozzle, ModBlocks.FOUNDRY_OUTLET.get().defaultBlockState().setValue(FoundryOutletBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
                    ((FoundryOutletBlockEntity) level.getBlockEntity(nozzle)).setFilter(Mats.MAT_IRON);
                    level.setBlock(mold, ModBlocks.FOUNDRY_MOLD.get().defaultBlockState(), Block.UPDATE_ALL);
                    require(((FoundryCastingBlockEntity) level.getBlockEntity(mold)).installMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2)), "actual post-load casting receiver installed");
                    phase[0] = 3; return;
                }
                if (phase[0] == 3) {
                    var cast = (FoundryCastingBlockEntity) level.getBlockEntity(pos.east(2).below(2));
                    if (cast.getOutputStack().isEmpty()) return;
                    require(cast.getOutputStack().is(net.minecraft.world.item.Items.IRON_INGOT) && fresh.getAmount() == 3928,
                            "restored pool feeds remote outlet once and leaves exact mixed remainder");
                    require(fresh.getMaterials().stream().filter(stack -> stack.material == Mats.MAT_COPPER).mapToInt(stack -> stack.amount).sum() == 1000,
                            "filter protects the second material after natural reload");
                    fresh.clearMaterial(); cast.clearMaterial(); cast.removeOutput(); cast.removeMold();
                    for (var cell : List.of(pos, pos.east(), pos.east(2), pos.east(2).below(2))) level.removeBlock(cell, false);
                    level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 4; helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(unloadListener);
                level.setChunkForced(chunk.x, chunk.z, false); helper.fail("mixed reservoir phase=" + phase[0] + " " + failure.getMessage());
            }
        });
        helper.runAfterDelay(2350, () -> {
            if (phase[0] != 4) {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(unloadListener);
                level.setChunkForced(chunk.x, chunk.z, false);
                helper.fail("actual mixed reservoir chunk unload/reload did not finish, phase=" + phase[0]);
            }
        });
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static void assertSingle(String subject, List<MaterialStack> stacks, NTMMaterial expectedMaterial, int expectedAmount) {
        if (stacks.size() != 1 || stacks.get(0).material != expectedMaterial || stacks.get(0).amount != expectedAmount) {
            throw new AssertionError(subject + " expected " + expectedMaterial.names[0] + " x" + expectedAmount + " but got " + stacks);
        }
    }
}
