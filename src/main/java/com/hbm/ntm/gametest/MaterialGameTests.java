package com.hbm.ntm.gametest;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.HotItem;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.ItemBlueprints;
import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.menu.AnvilMenu;
import com.hbm.ntm.multiblock.DummyBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.CrucibleSmeltingRecipeRuntime;
import com.hbm.ntm.recipe.SolderingStationRecipeRuntime;
import com.hbm.ntm.blockentity.SolderingStationBlockEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmFluidJsonUtil;
import com.hbm.ntm.blockentity.FoundryTankBlockEntity;
import com.hbm.ntm.blockentity.FoundryOutletBlockEntity;
import com.hbm.ntm.blockentity.FoundryCastingBlockEntity;
import com.hbm.ntm.block.FoundryOutletBlock;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.radiation.HazardExposureUtil;
import com.hbm.ntm.radiation.HazardRegistry;
import com.hbm.ntm.radiation.HazardType;
import com.hbm.ntm.radiation.RadiationData;
import com.hbm.ntm.util.HbmItemStackUtil;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.inventory.ClickType;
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "lithographyFluids")
    public static void lithographyFluidsBridgeForgeTanksContainersAndNetwork(GameTestHelper helper) {
        require(HbmFluidJsonUtil.readFluidReference(" WATER ") == HbmFluids.WATER, "bare container name");
        require(HbmFluidJsonUtil.readFluidReference("hbm:water") == HbmFluids.WATER, "namespaced HBM name");
        require(HbmFluidJsonUtil.readFluidReference("minecraft:water") == HbmFluids.WATER, "Forge fluid id");
        require(HbmFluidJsonUtil.readFluidReference("heavy_water") == HbmFluids.HEAVYWATER, "bare Forge alias");
        require(HbmFluidJsonUtil.readFluidReference("forge:heavy_water") == HbmFluids.HEAVYWATER, "Forge tag alias");
        require(HbmFluidJsonUtil.readFluidReference("NONE") == HbmFluids.NONE
                && HbmFluidJsonUtil.readFluidReference("invalid fluid") == HbmFluids.NONE, "none and invalid paths");
        var action = net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var simulate = net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        for (var type : List.of(com.hbm.ntm.fluid.HbmFluids.PHOTORESIST,
                com.hbm.ntm.fluid.HbmFluids.ULTRAPURE_WATER, com.hbm.ntm.fluid.HbmFluids.BRINE)) {
            var entry = com.hbm.ntm.registry.ModFluids.getEntry(type);
            require(entry != null, "automatic Forge registration exists for " + type.getName());
            require(com.hbm.ntm.fluid.HbmFluidForgeMappings.fromForge(entry.source().get()) == type, "source direct import");
            require(com.hbm.ntm.fluid.HbmFluidForgeMappings.fromForge(entry.flowing().get()) == type, "flowing tag import");
            require(com.hbm.ntm.fluid.HbmFluidForgeMappings.fromTagAlias(new ResourceLocation("forge", type.toPath())) == type, "tag alias retains identity");
            var tag = net.minecraft.tags.FluidTags.create(new ResourceLocation("forge", type.toPath()));
            require(entry.source().get().builtInRegistryHolder().is(tag) && entry.flowing().get().builtInRegistryHolder().is(tag), "both states in published tag");
            require(!entry.source().get().builtInRegistryHolder().is(net.minecraft.tags.FluidTags.WATER), "distinct from ordinary water");
            var tank = new com.hbm.ntm.fluid.HbmFluidTank(type, 4000);
            var handler = new com.hbm.ntm.fluid.ForgeFluidHandlerAdapter(List.of(tank));
            var resource = new net.minecraftforge.fluids.FluidStack(entry.source().get(), 2300);
            require(handler.fill(resource, simulate) == 2300 && tank.getFill() == 0, "Forge simulation does not fill");
            require(handler.fill(resource, action) == 2300 && tank.getFill() == 2300, "Forge execute fills HBM tank");
            require(handler.fill(new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 100), action) == 0, "ordinary water rejected");
            var preview = handler.drain(300, simulate);
            require(preview.getFluid() == entry.source().get() && preview.getAmount() == 300 && tank.getFill() == 2300, "Forge drain simulation keeps identity and storage");
            require(handler.drain(300, action).getAmount() == 300 && tank.getFill() == 2000, "Forge execute drain");
            var saved = new net.minecraft.nbt.CompoundTag();
            tank.writeToNbt(saved, "Tank");
            var copy = new com.hbm.ntm.fluid.HbmFluidTank(com.hbm.ntm.fluid.HbmFluids.NONE, 4000);
            copy.readFromNbt(saved, "Tank");
            require(copy.getTankType() == type && copy.getFill() == 2000, "NBT roundtrip retains fluid and quantity");
            var container = com.hbm.ntm.fluid.HbmFluidContainerRegistry.fullContainer(
                    com.hbm.ntm.fluid.HbmFluidContainerRules.ContainerKind.FLUID_TANK, type);
            require(!container.isEmpty() && com.hbm.ntm.fluid.HbmFluidContainerRegistry.getFluidType(container) == type, "generic container exists");
            var capability = container.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(() -> new AssertionError("container fluid capability"));
            require(capability.getFluidInTank(0).getFluid() == entry.source().get(), "item capability exports registered fluid");
            require(capability.drain(1000, action).getAmount() == 1000, "item capability drains");

            var destination = new com.hbm.ntm.fluid.HbmFluidTank(type, 4000);
            var provider = new com.hbm.ntm.fluid.HbmFluidProvider() {
                public List<com.hbm.ntm.fluid.HbmFluidTank> getAllTanks() { return List.of(tank); }
                public long getFluidAvailable(com.hbm.ntm.fluid.FluidType request, int pressure) { return request == type && pressure == 0 ? tank.getFill() : 0; }
                public void useUpFluid(com.hbm.ntm.fluid.FluidType request, int pressure, long amount) { tank.drain((int) amount, false); }
            };
            var receiver = new com.hbm.ntm.fluid.HbmFluidReceiver() {
                public List<com.hbm.ntm.fluid.HbmFluidTank> getAllTanks() { return List.of(destination); }
                public long getDemand(com.hbm.ntm.fluid.FluidType request, int pressure) { return request == type && pressure == 0 ? destination.getMaxFill() - destination.getFill() : 0; }
                public long transferFluid(com.hbm.ntm.fluid.FluidType request, int pressure, long amount) { return amount - destination.fill(request, (int) amount, pressure, false); }
            };
            var net = new com.hbm.ntm.fluid.HbmFluidNet(type);
            net.addProvider(provider); net.addReceiver(receiver);
            require(net.update() == 2000 && tank.getFill() == 0 && destination.getFill() == 2000, "shared Fluid MK2 network transfers conserved quantity");
            net.destroy();
        }
        require(com.hbm.ntm.fluid.HbmFluids.CORIUM_FLUID.getId() + 1 == com.hbm.ntm.fluid.HbmFluids.PHOTORESIST.getId(), "new types append after legacy IDs");
        helper.succeed();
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
        checkLegacyRadiationMaterialForms();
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
        ((com.hbm.items.machine.ItemRBMKRod) rod.getItem()).setLegacyDefaultState(rod);
        com.hbm.items.machine.ItemRBMKRod.setPoison(rod, 0.0052D);
        var withXenon = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(rod, withXenon);
        require(withXenon.stream().anyMatch(line -> line.getString().equals("1.465RAD/s")),
                "source xenon dose rounds after addition: " + withXenon);
        float[] fresh = {0.35F, 0.5F, 0.1F, 1.75F, 2.5F, 4.25F, 5, 1, 5.85F, 0, 2.5F};
        float[] spent = {172.5F, 150, 1.75F, 112.5F, 150, 187.5F, 150, 165, 225, 0.001F, 75};
        for (var type : com.hbm.items.machine.ItemZirnoxRod.EnumZirnoxType.values()) {
            var fuel = com.hbm.items.machine.ItemZirnoxRod.stack(type, 1);
            int index = type.ordinal();
            require(!fuel.isEmpty(), "mapped ZIRNOX fuel " + type);
            for (int life : new int[]{0, 1, type.maxLife / 2, type.maxLife}) {
                com.hbm.items.machine.ItemZirnoxRod.setLifeTime(fuel, life);
                float expected = (float) (fresh[index] + (spent[index] - fresh[index])
                        * Math.pow((double) life / type.maxLife, 0.4D));
                require(HazardRegistry.getHazards(fuel).stream().filter(entry ->
                        entry.type() == HazardType.RADIATION).count() == 1, "one ZIRNOX hazard " + type + "/" + life);
                assertNear("ZIRNOX " + type + "/" + life, expected, HazardRegistry.getStackRadiation(fuel));
            }
        }
        helper.succeed();
    }

    private static void checkLegacyRadiationMaterialForms() {
        // OreDictManager's .rad(...) rows, with duplicate oreNether aliases folded into the same physical stack.
        checkRadiationForms(0.35F, "nugget_uranium billet_uranium ingot_uranium powder_uranium block_uranium");
        checkRadiationForms(5, "nugget_u233 billet_u233 ingot_u233 block_u233");
        checkRadiationForms(1, "nugget_u235 billet_u235 ingot_u235 block_u235");
        checkRadiationForms(0.25F, "nugget_u238 billet_u238 ingot_u238 block_u238");
        checkRadiationForms(0.1F, "nugget_th232 billet_th232 ingot_th232 powder_thorium block_thorium");
        checkRadiationForms(7.5F, "nugget_plutonium billet_plutonium ingot_plutonium powder_plutonium block_plutonium ore_nether_plutonium");
        checkRadiationForms(6.25F, "nugget_pu_mix billet_pu_mix ingot_pu_mix block_pu_mix");
        checkRadiationForms(10, "nugget_pu238 billet_pu238 ingot_pu238 block_pu238");
        checkRadiationForms(5, "nugget_pu239 billet_pu239 ingot_pu239 block_pu239");
        checkRadiationForms(7.5F, "nugget_pu240 billet_pu240 ingot_pu240 block_pu240");
        checkRadiationForms(25, "nugget_pu241 billet_pu241 ingot_pu241");
        checkRadiationForms(8.5F, "nugget_am241 billet_am241 ingot_am241");
        checkRadiationForms(9.5F, "nugget_am242 billet_am242 ingot_am242");
        checkRadiationForms(9, "nugget_am_mix billet_am_mix ingot_am_mix");
        checkRadiationForms(2.5F, "nugget_neptunium billet_neptunium ingot_neptunium powder_neptunium block_neptunium");
        checkRadiationForms(75, "nugget_polonium billet_polonium ingot_polonium powder_polonium block_polonium");
        checkRadiationForms(2.75F, "nugget_technetium billet_technetium ingot_technetium");
        checkRadiationForms(7.5F, "nugget_ra226 billet_ra226 ingot_ra226 powder_ra226 block_ra226");
        checkRadiationForms(30, "nugget_actinium billet_actinium ingot_actinium powder_actinium block_actinium powder_actinium_tiny");
        checkRadiationForms(30, "nugget_co60 billet_co60 ingot_co60 powder_co60");
        checkRadiationForms(500, "nugget_au198 billet_au198 ingot_au198 powder_au198");
        checkRadiationForms(10_000, "nugget_pb209 billet_pb209 ingot_pb209");
        checkRadiationForms(15, "nugget_schrabidium billet_schrabidium ingot_schrabidium powder_schrabidium plate_schrabidium "
                + "plate_cast_schrabidium block_schrabidium ore_schrabidium ore_gneiss_schrabidium ore_nether_schrabidium ore_sellafield_schrabidium");
        checkRadiationForms(17.5F, "nugget_solinium billet_solinium ingot_solinium block_solinium");
        checkRadiationForms(1.5F, "ingot_schrabidate powder_schrabidate block_schrabidate");
        checkRadiationForms(1.5F, "ingot_schraranium block_schraranium");
        checkRadiationForms(5, "nugget_gh336 billet_gh336 ingot_gh336");
        checkRadiationForms(1, "ingot_mud");
        checkRadiationForms(15, "powder_sr90_tiny powder_sr90 ingot_sr90 billet_sr90 nugget_sr90");
        checkRadiationForms(150, "powder_i131_tiny powder_i131");
        checkRadiationForms(1250, "powder_xe135_tiny powder_xe135");
        checkRadiationForms(20, "powder_cs137_tiny powder_cs137");
        checkRadiationForms(7500, "powder_at209");
        // HazardRegistry blacklists the ore tags for uranium and thorium.
        checkRadiationForms(0, "ore_uranium ore_uranium_scorched ore_gneiss_uranium ore_gneiss_uranium_scorched "
                + "ore_nether_uranium ore_nether_uranium_scorched ore_sellafield_uranium_scorched ore_thorium");
    }

    private static void checkRadiationForms(float base, String paths) {
        checkHazardForms(HazardType.RADIATION, base, paths);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void materialHazardsKeepSourceMultipliersAcrossAllAliases(GameTestHelper helper) {
        checkHazardForms(HazardType.HOT, 3, "nugget_pu238 billet_pu238 ingot_pu238 block_pu238 "
                + "nugget_polonium billet_polonium ingot_polonium powder_polonium block_polonium");
        checkHazardForms(HazardType.HOT, 1, "nugget_co60 billet_co60 ingot_co60 powder_co60 powder_i131_tiny powder_i131");
        checkHazardForms(HazardType.HOT, 5, "nugget_au198 billet_au198 ingot_au198 powder_au198");
        checkHazardForms(HazardType.HOT, 7, "nugget_pb209 billet_pb209 ingot_pb209");
        checkHazardForms(HazardType.HOT, 10, "powder_xe135_tiny powder_xe135");
        checkHazardForms(HazardType.HOT, 20, "powder_at209");
        for (var type : List.of(HazardType.HOT, HazardType.HYDROACTIVE)) {
            checkHazardForms(type, 1, "powder_strontium powder_sr90_tiny powder_sr90 ingot_sr90 billet_sr90 nugget_sr90");
            checkHazardForms(type, 3, "powder_cs137_tiny powder_cs137");
        }
        checkHazardForms(HazardType.BLINDING, 50, "nugget_pb209 billet_pb209 ingot_pb209 "
                + "nugget_schrabidium billet_schrabidium ingot_schrabidium powder_schrabidium plate_schrabidium "
                + "plate_cast_schrabidium block_schrabidium ore_schrabidium ore_gneiss_schrabidium ore_nether_schrabidium "
                + "ore_sellafield_schrabidium nugget_solinium billet_solinium ingot_solinium block_solinium "
                + "ingot_schrabidate powder_schrabidate block_schrabidate ingot_schraranium block_schraranium");
        helper.succeed();
    }

    private static void checkHazardForms(HazardType type, float base, String paths) {
        for (String path : paths.split(" ")) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, path));
            require(item != null && item != net.minecraft.world.item.Items.AIR, "registered material " + path);
            var stack = new ItemStack(item);
            float factor = switch (path.substring(0, path.indexOf('_'))) {
                case "nugget" -> 0.1F;
                case "billet" -> 0.5F;
                case "ingot", "ore" -> 1;
                case "plate" -> path.startsWith("plate_cast_") ? 3 : 1;
                case "powder" -> path.endsWith("_tiny") ? 0.3F : 3;
                case "block" -> 10;
                default -> throw new AssertionError("unknown form " + path);
            };
            require(HazardRegistry.isBlacklisted(stack) == (base == 0), "source blacklist " + path);
            require(HazardRegistry.getHazards(stack).stream().filter(entry -> entry.type() == type)
                    .count() == (base == 0 ? 0 : 1), type + " alias count " + path);
            assertNear(type + " material form " + path, base * factor,
                    type == HazardType.RADIATION ? HazardRegistry.getStackRadiation(stack) : HazardRegistry.getHazardLevel(stack, type));
        }
    }

    private static net.minecraftforge.common.util.FakePlayer radiationPlayer(GameTestHelper helper) {
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "item_radiation"));
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.tickCount = 400;
        return player;
    }

    private static float legacySquirt(double value) {
        return (float) (Math.sqrt(value + 1 / Math.pow(value + 2, 2)) - 1 / (value + 2));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void phosphorusHazardsUseActualStacksAndOneHotTooltip(GameTestHelper helper) {
        var recipe = helper.getLevel().getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "smelting/powder_fire_to_ingot_phosphorus")).orElseThrow();
        var ingot = recipe.getResultItem(helper.getLevel().registryAccess()).copy();
        require(ingot.is(ModItems.legacyItem("ingot_phosphorus").get()), "smelting gives white phosphorus");
        checkPhosphorusHeat(helper, ingot, 5);
        checkPhosphorusHeat(helper, new ItemStack(ModBlocks.legacyBlock("block_white_phosphorus").get()), 50);
        checkPhosphorusHeat(helper, new ItemStack(ModItems.legacyItem("crystal_phosphorus").get()), 20);
        checkPhosphorusHeat(helper, new ItemStack(ModItems.legacyItem("powder_fire").get()), 0);
        checkPhosphorusHeat(helper, new ItemStack(ModBlocks.legacyBlock("block_red_phosphorus").get()), 0);
        helper.succeed();
    }

    private static void checkPhosphorusHeat(GameTestHelper helper, ItemStack stack, int seconds) {
        var player = helper.makeMockSurvivalPlayer();
        var entries = HazardRegistry.getHazards(stack);
        require(entries.size() == (seconds > 0 ? 1 : 0), stack + " hazard entries " + entries);
        assertNear(stack + " HOT", seconds, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
        assertNear(stack + " legacy HOT", seconds, com.hbm.hazard.HazardSystem.getHazardLevelFromStack(
                stack, com.hbm.hazard.HazardRegistry.HOT));
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(stack, tooltip, player);
        require(tooltip.size() == (seconds > 0 ? 1 : 0) && (seconds == 0 ||
                        tooltip.get(0).getString().equals("[" + net.minecraft.network.chat.Component.translatable("trait.hot").getString() + "]")),
                stack + " hot tooltip " + tooltip);
        player.getInventory().setItem(35, stack.copyWithCount(64));
        HazardExposureUtil.updatePlayerInventory(player);
        require(seconds == 0 ? !player.isOnFire() : player.getRemainingFireTicks() == seconds * 20,
                stack + " heat is independent of count");
        var drop = new net.minecraft.world.entity.item.ItemEntity(helper.getLevel(), 0, 0, 0, stack.copy());
        require(!HazardExposureUtil.updateDroppedItem(drop) && !drop.isRemoved() && !drop.isOnFire(),
                stack + " HOT only ignites the carrier");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void phosphorusIgnitesAndDamagesThroughPlayerTick(GameTestHelper helper) {
        var player = helper.makeMockSurvivalPlayer();
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        player.setNoGravity(true);
        player.tickCount = 400;
        var phosphorus = new ItemStack(ModItems.legacyItem("ingot_phosphorus").get());
        var reacher = new ItemStack(ModItems.legacyItem("reacher").get());
        var inventory = player.getInventory();
        require(inventory.add(phosphorus.copy()), "pickup");
        inventory.setItem(40, reacher);
        player.tick();
        require(!player.isOnFire(), "offhand reacher blocks ignition");
        inventory.setItem(40, ItemStack.EMPTY);
        float before = player.getHealth();
        for (int tick = 0; tick < 21; tick++) {
            player.tick();
            require(player.isOnFire() && player.getRemainingFireTicks() == 99,
                    "white phosphorus after player tick " + tick + " fire=" + player.getRemainingFireTicks());
        }
        require(player.getHealth() < before, "actual fire damage from carried white phosphorus");
        inventory.clearContent();
        player.tick();
        require(player.getRemainingFireTicks() == 98, "leaving inventory stops refresh");
        player.clearFire();
        inventory.setItem(40, phosphorus);
        player.tick();
        require(player.isOnFire(), "offhand heat source");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void hotFuelAndBlindingUseIndependentLevelsAndProtection(GameTestHelper helper) {
        var rod = new ItemStack(ModItems.legacyItem("rbmk_fuel_ueu").get());
        ((com.hbm.items.machine.ItemRBMKRod) rod.getItem()).setLegacyDefaultState(rod);
        var player = helper.makeMockSurvivalPlayer();
        var hot = net.minecraft.network.chat.Component.translatable("trait.hot").getString();
        for (double heat : new double[]{100, 100.1, 110, 110.1, 700, 900}) {
            com.hbm.items.machine.ItemRBMKRod.setHullHeat(rod, heat);
            int seconds = (int) Math.min(60, Math.ceil((heat - 100) / 10));
            assertNear("rod heat " + heat, seconds, HazardRegistry.getHazardLevel(rod, HazardType.HOT));
            var lines = new java.util.ArrayList<net.minecraft.network.chat.Component>();
            com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(rod, lines, player);
            require(lines.stream().filter(line -> line.getString().equals("[" + hot + "]")).count()
                    == (seconds == 0 ? 0 : 1), "rod heat tooltip at " + heat);
            player.clearFire();
            HazardExposureUtil.applyHazards(player, rod);
            require(player.getRemainingFireTicks() == seconds * 20, "rod ignition at " + heat);
        }
        player.clearFire();
        var lead = new ItemStack(ModItems.legacyItem("nugget_pb209").get());
        var blind = net.minecraft.world.effect.MobEffects.BLINDNESS;
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(ModItems.legacyItem("goggles").get()));
        HazardExposureUtil.applyHazards(player, lead);
        require(!player.hasEffect(blind) && player.getRemainingFireTicks() == 20, "goggles block light only, 0.7 s rounds up");
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.getInventory().setItem(10, new ItemStack(ModItems.legacyItem("reacher").get()));
        player.clearFire();
        HazardExposureUtil.applyHazards(player, lead);
        require(!player.isOnFire() && player.hasEffect(blind) && player.getEffect(blind).getDuration() == 60,
                "reacher blocks heat and retains short blindness");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void phosphorusServerPlayerSyncsFireAndRespectsHotConfig(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "hot_carrier"));
        var fireFlags = new java.util.ArrayList<Boolean>();
        var wire = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND) {
            @Override
            public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) {
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket data
                        && data.id() == player.getId()) {
                    for (var value : data.packedItems()) {
                        // Entity.DATA_SHARED_FLAGS_ID is the first synchronized field. Bit 0 renders fire.
                        if (value.id() == 0 && value.value() instanceof Byte flags) fireFlags.add((flags & 1) != 0);
                    }
                }
            }
        };
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), wire, player);
        player.setPos(Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 3, 3))));
        player.setNoGravity(true);
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        var tracker = new net.minecraft.server.level.ServerEntity(level, player, 2, true, ignored -> {});
        var phosphorus = new ItemStack(ModItems.legacyItem("ingot_phosphorus").get());
        player.getInventory().setItem(35, phosphorus);
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(phosphorus, tooltip, player);
        require(tooltip.size() == 1, "heat remains visible even with disableHot");
        require(!player.getAbilities().invulnerable && !player.isInWaterOrRain(), "dry survival carrier");
        float before = player.getHealth();
        boolean disabled = com.hbm.ntm.config.RadiationConfig.hotHazardDisabled();
        // ServerPlayer.tick handles the 60-tick spawn protection. Its connection invokes doTick separately.
        for (int tick = 0; tick < 65; tick++) {
            player.tickCount++;
            player.tick();
            player.doTick();
            tracker.sendChanges();
            require(player.isOnFire() != disabled, "server HOT at tick " + tick + " fire=" + player.getRemainingFireTicks());
        }
        require(fireFlags.contains(true) != disabled, "outgoing vanilla fire flag " + fireFlags);
        require((player.getHealth() < before) != disabled, "survival fire damage after spawn protection");
        player.getInventory().clearContent();
        player.clearFire();
        player.doTick();
        tracker.sendChanges();
        require(disabled || !fireFlags.get(fireFlags.size() - 1), "fire flag clears after removal and extinguishing");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void phosphorusMaterialTagsRoundTripThroughHazardLibrary(GameTestHelper helper) {
        for (String name : List.of("ingotWhitePhosphorus", "WhitePhosphorus", "blockWhitePhosphorus",
                "ingotWatzMud", "WatzMud")) {
            var tag = com.hbm.ntm.recipe.LegacyOreDictionaryMappings.itemTag(name);
            var stack = name.startsWith("block") ? new ItemStack(ModBlocks.legacyBlock("block_white_phosphorus").get())
                    : new ItemStack(ModItems.legacyItem(name.endsWith("Mud") ? "ingot_mud" : "ingot_phosphorus").get());
            require(stack.is(tag), name + " missing " + tag.location());
            require(com.hbm.hazard.HazardSystem.oreMap.containsKey(name), name + " missing hazard registration");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void temporaryHazardTagBansDoNotBecomePermanentStackBans(GameTestHelper helper) {
        var banned = com.hbm.hazard.HazardSystem.dictBlacklist;
        for (String prefix : List.of("ore", "oreNether")) {
            for (String material : List.of("Uranium", "Thorium", "Th232", "Thorium232")) {
                require(banned.contains(prefix + material), "source ore blacklist " + prefix + material);
            }
        }
        var phosphorus = new ItemStack(ModItems.legacyItem("ingot_phosphorus").get(), 3);
        var key = new com.hbm.inventory.RecipesCommon.ComparableStack(phosphorus).makeSingular();
        var stacks = com.hbm.hazard.HazardSystem.stackBlacklist;
        String name = "WhitePhosphorus";
        require(!banned.contains(name) && !stacks.contains(key), "no initial phosphorus ban");
        try {
            require(banned.add(name) && !banned.add(name), "legacy set reports first addition once");
            require(com.hbm.hazard.HazardSystem.isItemBlacklisted(phosphorus)
                    && HazardRegistry.getHazards(phosphorus).isEmpty(), "temporary tag blacklist in both APIs");
            require(!stacks.contains(key), "tag lookup cannot add a permanent stack ban");
            require(banned.remove(name), "remove temporary tag");
            assertNear("HOT restored after tag removal", 5, HazardRegistry.getHazardLevel(phosphorus, HazardType.HOT));
            HazardRegistry.blacklist(phosphorus);
            banned.add(name);
            banned.remove(name);
            require(stacks.contains(key) && HazardRegistry.isBlacklisted(phosphorus.copyWithCount(1)),
                    "explicit singular stack ban is independent of tag bans");
        } finally {
            banned.remove(name);
            HazardRegistry.unblacklist(phosphorus);
        }
        require(!com.hbm.hazard.HazardSystem.isItemBlacklisted(phosphorus), "stack ban removed");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void legacyHazardMapEditsStayVisibleToInventoryScans(GameTestHelper helper) {
        var item = net.minecraft.world.item.Items.CARROT;
        var stack = new ItemStack(item);
        var map = com.hbm.hazard.HazardSystem.itemMap;
        require(!map.containsKey(item) && HazardRegistry.getHazards(stack).isEmpty(), "unregistered control item");
        var one = new com.hbm.hazard.HazardData().addEntry(HazardType.HOT, 1);
        var two = new com.hbm.hazard.HazardData().addEntry(HazardType.HOT, 2);
        try {
            require(map.putIfAbsent(item, one) == null && map.putIfAbsent(item, two) == one, "conditional insert");
            assertNear("putIfAbsent reaches registry", 1, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            require(map.replace(item, one, two), "conditional replacement");
            assertNear("replace reaches registry", 2, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            require(map.replace(item, one) == two && map.remove(item, one), "replace and conditional remove");
            require(HazardRegistry.getHazards(stack).isEmpty(), "conditional remove reaches registry");
            map.computeIfAbsent(item, key -> one);
            map.computeIfPresent(item, (key, current) -> two);
            var player = helper.makeMockSurvivalPlayer();
            player.getInventory().setItem(9, stack);
            HazardExposureUtil.updatePlayerInventory(player);
            require(player.getRemainingFireTicks() == 40, "compute changes real exposure");
            map.merge(item, one, (current, added) -> added);
            assertNear("merge reaches registry", 1, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            map.replaceAll((key, current) -> key == item ? two : current);
            assertNear("bulk replacement reaches registry", 2, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            map.compute(item, (key, current) -> null);
            require(HazardRegistry.getHazards(stack).isEmpty(), "compute removal reaches registry");
        } finally {
            HazardRegistry.remove(item);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "itemHazards")
    public static void wetCarriersAndBurningDropsUseTheirOwnHazardTriggers(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(12, 10, 12));
        var wet = Vec3.atCenterOf(pos);
        var dry = wet.add(8, 0, 0);
        var player = helper.makeMockSurvivalPlayer();
        var phosphorus = new ItemStack(ModItems.legacyItem("ingot_phosphorus").get());
        var lithium = new ItemStack(ModItems.legacyItem("nugget_lithium").get(), 4);
        var powder = new ItemStack(net.minecraft.world.item.Items.GUNPOWDER, 3);
        var inventory = player.getInventory();
        var previous = level.getBlockState(pos);
        try {
            level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            player.setPos(wet);
            player.setNoGravity(true);
            player.tick();
            require(player.isInWater(), "water contact before inventory scan");
            inventory.setItem(8, phosphorus);
            inventory.setItem(9, lithium.copy());
            HazardExposureUtil.updatePlayerInventory(player);
            require(!player.isOnFire() && inventory.getItem(8) == phosphorus, "water blocks HOT without consuming the stack");
            require(inventory.getItem(9).isEmpty(), "wet carrier consumes the whole hydroactive stack");
            var wetDrop = new net.minecraft.world.entity.item.ItemEntity(level, wet.x, wet.y, wet.z, lithium.copy());
            require(HazardExposureUtil.updateDroppedItem(wetDrop) && wetDrop.isRemoved()
                    && !HazardExposureUtil.updateDroppedItem(wetDrop), "fresh drop in water reacts exactly once");
            player.setPos(dry);
            inventory.clearContent();
            player.tick();
            require(!player.isInWaterOrRain(), "dry carrier");
            inventory.setItem(8, powder.copy());
            inventory.setItem(9, lithium.copy());
            HazardExposureUtil.updatePlayerInventory(player);
            require(inventory.getItem(8).getCount() == 3 && inventory.getItem(9).getCount() == 4, "dry unlit stacks are stable");
            inventory.setItem(0, phosphorus);
            HazardExposureUtil.updatePlayerInventory(player);
            require(player.isOnFire() && inventory.getItem(8).isEmpty() && inventory.getItem(9).getCount() == 4,
                    "HOT can trigger a later explosive stack without consuming dry lithium");
            var drop = new net.minecraft.world.entity.item.ItemEntity(level, dry.x, dry.y, dry.z, powder.copy());
            require(!HazardExposureUtil.updateDroppedItem(drop) && !drop.isRemoved(), "unlit drop is stable");
            drop.setSecondsOnFire(2);
            require(HazardExposureUtil.updateDroppedItem(drop) && drop.isRemoved()
                    && !HazardExposureUtil.updateDroppedItem(drop), "burning drop reacts once");
            var cow = net.minecraft.world.entity.EntityType.COW.create(level);
            cow.setPos(dry);
            cow.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, phosphorus.copy());
            HazardExposureUtil.updateLivingInventory(cow);
            require(cow.getRemainingFireTicks() == 100, "non-player main hand heat");
        } finally {
            level.setBlockAndUpdate(pos, previous);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void hazardTagMutexFollowsRegistrationAcrossBothAPIs(GameTestHelper helper) {
        var oak = net.minecraft.tags.ItemTags.OAK_LOGS;
        var logs = net.minecraft.tags.ItemTags.LOGS;
        var stack = new ItemStack(net.minecraft.world.item.Items.OAK_LOG);
        require(stack.is(oak) && stack.is(logs) && HazardRegistry.getHazards(stack).isEmpty(), "dual-tag control");
        var hot = new com.hbm.hazard.HazardData().setMutex(1).addEntry(HazardType.HOT, 5);
        var other = new com.hbm.hazard.HazardData().setMutex(1).addEntry(HazardType.BLINDING, 20);
        try {
            for (boolean hotFirst : new boolean[]{true, false}) {
                if (hotFirst) HazardRegistry.registerTag(oak, hot);
                com.hbm.hazard.HazardSystem.oreMap.put("logWood", other);
                if (!hotFirst) HazardRegistry.registerTag(oak, hot);
                HazardRegistry.registerTag(oak, hot);
                var entries = HazardRegistry.getHazards(stack);
                require(entries.size() == 1 && entries.get(0).type() == (hotFirst ? HazardType.HOT : HazardType.BLINDING),
                        "first registered tag wins mutex, hotFirst=" + hotFirst + " entries=" + entries);
                var player = helper.makeMockSurvivalPlayer();
                player.getInventory().setItem(9, stack);
                HazardExposureUtil.updatePlayerInventory(player);
                require(player.isOnFire() == hotFirst, "carrier and tag order agree");
                require(com.hbm.hazard.HazardSystem.oreMap.remove("logWood") == other, "remove legacy entry");
                require(HazardRegistry.removeTag(oak) == hot, "remove tag entry");
            }
        } finally {
            HazardRegistry.removeTag(oak);
            HazardRegistry.removeTag(logs);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazardPerformance")
    public static void inventoryHazardsOnRepeatedSurvivalScans(GameTestHelper helper) {
        var player = helper.makeMockSurvivalPlayer();
        var inventory = player.getInventory();
        var phosphorus = new ItemStack(ModItems.legacyItem("ingot_phosphorus").get());
        var contents = new ItemStack[24];
        java.util.Arrays.setAll(contents, i -> new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 64));
        contents[23] = phosphorus.copy();
        var box = new ItemStack(ModItems.TOOLBOX.get());
        HbmItemStackUtil.setStacksToNbt(box, contents, false);
        var outer = new ItemStack(ModItems.TOOLBOX.get());
        HbmItemStackUtil.setStacksToNbt(outer, new ItemStack[]{box}, false);
        var crate = com.hbm.ntm.blockentity.StorageCrateBlockEntity.create(BlockPos.ZERO,
                ModBlocks.CRATE_DESH.get().defaultBlockState());
        crate.getItems().setStackInSlot(103, phosphorus.copy());
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        var threads = bean instanceof com.sun.management.ThreadMXBean allocation
                && allocation.isThreadAllocatedMemorySupported() && allocation.isThreadAllocatedMemoryEnabled()
                ? allocation : null;
        for (String profile : List.of("empty", "ordinary", "oneHot", "allHot", "nested", "crate")) {
            inventory.clearContent();
            if (!profile.equals("empty")) {
                for (int slot = 0; slot < 36; slot++) {
                    inventory.setItem(slot, profile.equals("allHot") ? phosphorus.copy()
                            : new ItemStack(slot % 2 == 0 ? net.minecraft.world.item.Items.OAK_LOG : net.minecraft.world.item.Items.COBBLESTONE, 64));
                }
            }
            if (profile.equals("oneHot")) inventory.setItem(35, phosphorus.copy());
            if (profile.equals("nested")) inventory.setItem(35, outer);
            if (profile.equals("crate")) inventory.setItem(35, crate.createDroppedStack());
            int scans = 512;
            long[] times = new long[7], bytes = new long[7];
            for (int sample = -6; sample < times.length; sample++) {
                player.clearFire();
                long allocated = threads == null ? 0 : threads.getCurrentThreadAllocatedBytes();
                long start = System.nanoTime();
                for (int i = 0; i < scans; i++) HazardExposureUtil.updatePlayerInventory(player);
                long elapsed = System.nanoTime() - start;
                if (sample >= 0) {
                    times[sample] = elapsed / scans;
                    bytes[sample] = threads == null ? -1 : (threads.getCurrentThreadAllocatedBytes() - allocated) / scans;
                }
                require(player.isOnFire() == (profile.equals("oneHot") || profile.equals("allHot")),
                        profile + " heat after repeated scans");
            }
            java.util.Arrays.sort(times);
            java.util.Arrays.sort(bytes);
            HbmNtm.LOGGER.info("Inventory hazard checks {} median ns/scan={} allocated bytes/scan={}",
                    profile, times[times.length / 2], bytes[bytes.length / 2]);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void hazardMembershipReloadsWhileStackDataStaysLive(GameTestHelper helper) {
        var item = net.minecraft.world.item.Items.SNOWBALL;
        var stack = new ItemStack(item, 4);
        var holder = item.builtInRegistryHolder();
        var original = holder.tags().toList();
        var server = new net.minecraftforge.event.TagsUpdatedEvent(helper.getLevel().registryAccess(), false, false);
        var client = new net.minecraftforge.event.TagsUpdatedEvent(helper.getLevel().registryAccess(), true, false);
        var hot = com.hbm.ntm.recipe.LegacyOreDictionaryMappings.itemTag("ingotWhitePhosphorus");
        var ore = com.hbm.ntm.recipe.LegacyOreDictionaryMappings.itemTag("oreNetherUranium");
        try {
            require(HazardRegistry.getHazards(stack).isEmpty(), "untagged control");
            holder.bindTags(List.of(hot));
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(server);
            assertNear("new server tag", 5, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            stack.getOrCreateTag().putFloat("hfrHazRadiation", 1.5F);
            assertNear("new radiation NBT", 6, HazardRegistry.getStackRadiation(stack));
            stack.setCount(2);
            stack.getOrCreateTag().putFloat("hfrHazRadiation", 4);
            assertNear("changed count and NBT", 8, HazardRegistry.getStackRadiation(stack));
            holder.bindTags(List.of(ore, hot));
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(client);
            require(com.hbm.hazard.HazardSystem.isItemBlacklisted(stack) && HazardRegistry.getHazards(stack).isEmpty(),
                    "remote tag update includes nether-only uranium blacklist");
            holder.bindTags(original);
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(server);
            require(!com.hbm.hazard.HazardSystem.isItemBlacklisted(stack), "removed blacklist on reload");
            assertNear("removed heat tag", 0, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            assertNear("transformer still sees current data", 8, HazardRegistry.getStackRadiation(stack));
        } finally {
            holder.bindTags(original);
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(server);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void legacyHazardAliasesSupportIteratorRemoval(GameTestHelper helper) {
        var map = com.hbm.hazard.HazardSystem.oreMap;
        var bans = com.hbm.hazard.HazardSystem.dictBlacklist;
        String nugget = "nuggetHazardTest";
        String tiny = "tinyHazardTest";
        var data = new com.hbm.hazard.HazardData().addEntry(HazardType.HOT, 1);
        try {
            map.put(nugget, data);
            require(map.get(tiny) == data, "two source names share a tag");
            map.replaceAll((key, current) -> (nugget.equals(key) || tiny.equals(key))
                    ? new com.hbm.hazard.HazardData().addEntry(HazardType.HOT, current.entries().get(0).level() + 1)
                    : current);
            require(map.get(tiny) == map.get(nugget), "bulk replacement preserves alias identity");
            assertNear("bulk operation only increments once", 2, map.get(nugget).entries().get(0).level());
            map.replaceAll((key, current) -> tiny.equals(key) ? data : current);
            require(map.get(nugget) == data, "unchanged alias does not undo a replacement");
            map.keySet().removeIf(nugget::equals);
            require(!map.containsKey(tiny) && !map.containsKey(nugget), "key removal also retires the alias");
            bans.add(tiny);
            require(bans.contains(nugget), "tag ban covers the alias");
            bans.removeIf(nugget::equals);
            require(!bans.contains(nugget) && !bans.contains(tiny), "iterator clears both tag names");
        } finally {
            bans.remove(nugget);
            map.remove(nugget);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void conflictingMaterialTagsUseSourceOrder(GameTestHelper helper) {
        var stack = new ItemStack(net.minecraft.world.item.Items.SNOWBALL);
        var holder = stack.getItem().builtInRegistryHolder();
        var original = holder.tags().toList();
        var hot = com.hbm.ntm.recipe.LegacyOreDictionaryMappings.itemTag("ingotWhitePhosphorus");
        var later = com.hbm.ntm.recipe.LegacyOreDictionaryMappings.itemTag("ingotStrontium");
        var earlier = com.hbm.ntm.recipe.LegacyOreDictionaryMappings.itemTag("ingotLithium");
        var event = new net.minecraftforge.event.TagsUpdatedEvent(helper.getLevel().registryAccess(), false, false);
        // Check the real datapack first, then force both conflicts on a control item.
        var phosphorus = new ItemStack(ModItems.legacyItem("ingot_phosphorus").get());
        checkReactiveMaterialPriority(helper, phosphorus, phosphorus.is(earlier));
        try {
            holder.bindTags(List.of(later, hot));
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(event);
            checkReactiveMaterialPriority(helper, stack, false);
            holder.bindTags(List.of(hot, earlier));
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(event);
            checkReactiveMaterialPriority(helper, stack, true);
        } finally {
            holder.bindTags(original);
            com.hbm.ntm.event.CommonForgeEvents.onHazardTagsUpdated(event);
        }
        helper.succeed();
    }

    private static void checkReactiveMaterialPriority(GameTestHelper helper, ItemStack stack, boolean lithiumFirst) {
        assertNear(stack + " P_WHITE before SR", lithiumFirst ? 0 : 5, HazardRegistry.getHazardLevel(stack, HazardType.HOT));
        assertNear(stack + " LI before P_WHITE", lithiumFirst ? 1 : 0, HazardRegistry.getHazardLevel(stack, HazardType.HYDROACTIVE));
        var player = helper.makeMockSurvivalPlayer();
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(stack, tooltip, player);
        var trait = net.minecraft.network.chat.Component.translatable(lithiumFirst ? "trait.hydro" : "trait.hot");
        require(tooltip.size() == 1 && tooltip.get(0).getString().equals("[" + trait.getString() + "]"),
                stack + " expected only " + trait + ", got " + tooltip);
        player.getInventory().setItem(35, stack.copy());
        HazardExposureUtil.updatePlayerInventory(player);
        require(player.isOnFire() == (!lithiumFirst && !com.hbm.ntm.config.RadiationConfig.hotHazardDisabled()),
                stack + " dry carrier with " + trait + " fire=" + player.getRemainingFireTicks());
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "itemHazards")
    public static void exactStackAndTransformerHazardsRemainLive(GameTestHelper helper) {
        var waste = new ItemStack(ModItems.legacyItem("waste_uranium").get());
        for (int damage : new int[]{0, 1, 0}) {
            waste.setDamageValue(damage);
            assertNear("spent fuel heat " + damage, damage == 0 ? 0 : 5,
                    HazardRegistry.getHazardLevel(waste, HazardType.HOT));
            assertNear("spent fuel radiation " + damage, damage == 0 ? 5.625F : 75,
                    HazardRegistry.getStackRadiation(waste));
        }
        var item = net.minecraft.world.item.Items.OAK_LOG;
        var stack = new ItemStack(item);
        var tag = net.minecraft.tags.ItemTags.OAK_LOGS;
        var tagData = new com.hbm.hazard.HazardData().setMutex(1).addEntry(HazardType.HOT, 3);
        var itemData = new com.hbm.hazard.HazardData().setMutex(1).addEntry(HazardType.HOT, 5, true);
        var exact = new com.hbm.hazard.HazardData().addEntry(HazardType.HOT, 7);
        var hook = new com.hbm.ntm.radiation.HazardTransformer() {
            @Override
            public void transformPre(ItemStack input, List<com.hbm.ntm.radiation.HazardEntry> entries) {
                if (input == stack) entries.add(new com.hbm.ntm.radiation.HazardEntry(HazardType.HOT, 1));
            }
            @Override
            public void transformPost(ItemStack input, List<com.hbm.ntm.radiation.HazardEntry> entries) {
                if (input == stack) entries.add(new com.hbm.ntm.radiation.HazardEntry(HazardType.HOT, input.getCount()));
            }
        };
        require(HazardRegistry.getHazards(stack).isEmpty(), "untouched log");
        try {
            HazardRegistry.registerTag(tag, tagData);
            HazardRegistry.register(item, itemData);
            HazardRegistry.registerStack(stack, exact);
            HazardRegistry.registerTransformer(hook);
            assertNear("override clears entries but preserves tag mutex, exact stack follows", 7,
                    HazardRegistry.getHazardLevel(stack, HazardType.HOT));
            assertNear("surviving exact and post entries", 8, HazardRegistry.getTotalHazardLevel(stack, HazardType.HOT));
            itemData.setOverrides(false);
            tagData.addEntry(HazardType.HOT, 2);
            stack.setCount(4);
            assertNear("pre, live tag, exact and dynamic post entries", 17,
                    HazardRegistry.getTotalHazardLevel(stack, HazardType.HOT));
            assertNear("legacy returns first entry", 1, com.hbm.hazard.HazardSystem.getHazardLevelFromStack(
                    stack, com.hbm.hazard.HazardRegistry.HOT));
            HazardRegistry.unregisterTransformer(hook);
            assertNear("hook removal is immediate", 12, HazardRegistry.getTotalHazardLevel(stack, HazardType.HOT));
            require(HazardRegistry.removeStack(stack) == exact, "exact stack ignores count");
            require(!com.hbm.hazard.HazardSystem.stackMap.containsKey(
                    new com.hbm.inventory.RecipesCommon.ComparableStack(stack).makeSingular()),
                    "modern removal also retires the singular mirrored stack");
            assertNear("exact removal", 5, HazardRegistry.getTotalHazardLevel(stack, HazardType.HOT));
            HazardRegistry.registerStack(stack, exact);
            var key = new com.hbm.inventory.RecipesCommon.ComparableStack(stack).makeSingular();
            require(com.hbm.hazard.HazardSystem.stackMap.remove(key) == exact, "legacy removal after large stack registration");
            assertNear("legacy removal is live", 5, HazardRegistry.getTotalHazardLevel(stack, HazardType.HOT));
        } finally {
            HazardRegistry.unregisterTransformer(hook);
            HazardRegistry.removeStack(stack);
            HazardRegistry.remove(item);
            HazardRegistry.removeTag(tag);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void tungstenReacherAndCarriedRadiation(GameTestHelper helper) {
        var player = radiationPlayer(helper);
        var inventory = player.getInventory();
        ItemStack waste = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get(), 4);
        ItemStack reacher = new ItemStack(ModItems.legacyItem("reacher").get());
        require(reacher.getMaxStackSize() == 1, "registered single tungsten reacher");
        require(inventory.add(waste.copy()), "picked up the hot waste");
        var start = new net.minecraftforge.event.TickEvent.PlayerTickEvent(
                net.minecraftforge.event.TickEvent.Phase.START, player);
        com.hbm.ntm.event.CommonForgeEvents.onPlayerHazardTick(start);
        assertNear("unprotected stack of four at 30 RAD/s", 6, RadiationData.getRadiation(player));
        require(player.isOnFire(), "HOT ignites an unprotected holder");
        player.clearFire();

        for (int slot : new int[]{0, 8, 9, 35, 40}) {
            inventory.clearContent();
            inventory.setItem(slot, reacher.copy());
            inventory.setItem(15, waste.copy());
            RadiationData.setRadiation(player, 0);
            com.hbm.ntm.event.CommonForgeEvents.onPlayerHazardTick(start);
            assertNear("reacher in slot " + slot, legacySquirt(6), RadiationData.getRadiation(player));
            require(!player.isOnFire(), "reacher prevents HOT in slot " + slot);
        }
        RadiationData.setRadiation(player, 0);
        com.hbm.hazard.HazardSystem.updatePlayerInventory(player);
        assertNear("offhand protection via legacy facade", legacySquirt(6), RadiationData.getRadiation(player));
        require(!player.isOnFire(), "legacy HOT honors offhand protection");

        inventory.setItem(1, reacher.copy());
        inventory.setItem(4, waste.copyWithCount(2));
        RadiationData.setRadiation(player, 0);
        HazardExposureUtil.updatePlayerInventory(player);
        assertNear("two reachers attenuate each stack once", legacySquirt(6) + legacySquirt(3),
                RadiationData.getRadiation(player));
        RadiationData.setRadiation(player, 0);
        com.hbm.ntm.radiation.RadiationUtil.contaminate(player, 6, false);
        assertNear("reacher cannot reduce environmental radiation", 6, RadiationData.getRadiation(player));

        inventory.clearContent();
        inventory.setItem(35, reacher);
        inventory.setItem(40, waste);
        RadiationData.setRadiation(player, 0);
        HazardExposureUtil.updatePlayerInventory(player);
        assertNear("offhand hazard and backpack reacher", legacySquirt(6), RadiationData.getRadiation(player));
        require(!player.isOnFire(), "reacher covers HOT in offhand");

        var radX = com.hbm.ntm.registry.ModEffects.RADX.get();
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(radX, 200));
        RadiationData.setRadiation(player, 0);
        com.hbm.ntm.event.CommonForgeEvents.onPlayerHazardTick(start);
        assertNear("RAD-X applies after reacher", legacySquirt(6) * (float) Math.pow(10, -0.2F),
                RadiationData.getRadiation(player));
        player.removeEffect(radX);
        ItemStack toolbox = new ItemStack(ModItems.TOOLBOX.get());
        HbmItemStackUtil.setStacksToNbt(toolbox, new ItemStack[]{reacher.copy()}, false);
        inventory.setItem(35, toolbox);
        RadiationData.setRadiation(player, 0);
        com.hbm.ntm.event.CommonForgeEvents.onPlayerHazardTick(start);
        assertNear("packed reacher loses protection immediately", 6, RadiationData.getRadiation(player));
        require(player.isOnFire(), "a packed reacher no longer blocks HOT");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void handheldAndConsumedRadiationFollowSourceModes(GameTestHelper helper) throws Exception {
        // ItemEnergy handles Forge FakePlayer separately. Exercise the ordinary survival path.
        var player = helper.makeMockSurvivalPlayer();
        var level = helper.getLevel();
        var finish = net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(
                net.minecraft.world.entity.LivingEntity.class, "m_8095_"); // completeUsingItem
        record Intake(Item item, int dose, boolean bypass) {}
        var consumables = List.of(new Intake(ModItems.BOTTLE_NUKA.get(), 5, true),
                new Intake(ModItems.BOTTLE_CHERRY.get(), 5, true), new Intake(ModItems.BOTTLE_QUANTUM.get(), 15, true),
                new Intake(ModItems.BOTTLE_SPARKLE.get(), 5, true), new Intake(ModItems.BOTTLE_RAD.get(), 15, true),
                new Intake(ModItems.COFFEE_RADIUM.get(), 500, false), new Intake(ModItems.CIGARETTE.get(), 100, false));
        for (var hand : net.minecraft.world.InteractionHand.values()) {
            for (int age : new int[]{199, 200}) {
                for (Intake intake : consumables) {
                    player.tickCount = age;
                    player.removeAllEffects();
                    player.getInventory().clearContent();
                    player.getInventory().setItem(35, new ItemStack(ModItems.BOTTLE_OPENER.get()));
                    player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                            com.hbm.ntm.registry.ModEffects.RADX.get(), 200));
                    var opposite = hand == net.minecraft.world.InteractionHand.MAIN_HAND
                            ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
                    player.setItemInHand(opposite, new ItemStack(ModItems.legacyItem("reacher").get()));
                    var held = new ItemStack(intake.item());
                    held.getOrCreateTag().putFloat("hfrHazRadiation", 40);
                    player.setItemInHand(hand, held);
                    String subject = intake.item() + "/" + hand + "/" + age;
                    RadiationData.setRadiation(player, 0);
                    RadiationData.setRadEnv(player, 0);
                    require(intake.item().use(level, player, hand).getResult() == net.minecraft.world.InteractionResult.CONSUME,
                            "start use " + subject);
                    held.onUseTick(level, player, player.getUseItemRemainingTicks());
                    HazardExposureUtil.updatePlayerInventory(player);
                    float carried = age < 200 ? 0 : legacySquirt(2) * (float) Math.pow(10, -0.2F);
                    assertNear("protected while in use " + subject, carried, RadiationData.getRadiation(player));
                    assertNear("one carried source " + subject, legacySquirt(2), RadiationData.getRadEnv(player));
                    finish.invoke(player);
                    int intakeDose = intake.bypass() && age < 200 ? 0 : intake.dose();
                    assertNear("consumed dose " + subject, carried + intakeDose, RadiationData.getRadiation(player));
                    assertNear("direct increments skip radEnv " + subject,
                            legacySquirt(2) + (intake.bypass() ? intake.dose() : 0), RadiationData.getRadEnv(player));
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void radioactiveContainerProtection(GameTestHelper helper) {
        var player = radiationPlayer(helper);
        assertNear("fallout dust", 30, HazardRegistry.getStackRadiation(new ItemStack(ModItems.legacyItem("fallout").get())));
        assertNear("fallout layer", 60, HazardRegistry.getStackRadiation(new ItemStack(ModBlocks.FALLOUT.get())));
        assertNear("fallout block", 10.5F, HazardRegistry.getStackRadiation(new ItemStack(ModBlocks.legacyBlock("block_fallout").get())));
        assertNear("trinitite shard", 0.1F, HazardRegistry.getStackRadiation(new ItemStack(ModItems.legacyItem("trinitite").get())));
        assertNear("trinitite block", 1, HazardRegistry.getStackRadiation(new ItemStack(ModBlocks.legacyBlock("block_trinitite").get())));
        for (var sand : List.of(ModBlocks.WASTE_TRINITITE, ModBlocks.WASTE_TRINITITE_RED)) {
            assertNear("trinitite sand can irradiate on contact only", 0,
                    HazardRegistry.getStackRadiation(new ItemStack(sand.get())));
        }
        float[] sellafield = {0.5F, 1, 2.5F, 4, 5, 10};
        var blockItem = (com.hbm.ntm.item.LegacyStateBlockItem) ModBlocks.SELLAFIELD.get().asItem();
        for (int variant = 0; variant < sellafield.length; variant++) {
            var block = com.hbm.ntm.item.LegacyStateBlockItem.createStack(blockItem, variant);
            assertNear("sellafield variant " + variant, sellafield[variant], HazardRegistry.getStackRadiation(block));
        }
        assertNear("radgem ore", 25, HazardRegistry.getStackRadiation(new ItemStack(ModBlocks.ORE_SELLAFIELD_RADGEM.get())));
        ItemStack waste = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get());
        ItemStack box = new ItemStack(ModItems.CONTAINMENT_BOX.get());
        player.getInventory().setItem(0, box);
        var menu = new com.hbm.ntm.menu.ContainmentBoxMenu(1, player.getInventory(),
                net.minecraft.world.InteractionHand.MAIN_HAND);
        menu.getSlot(0).set(waste.copy());
        menu.getSlot(19).set(waste.copy());
        float boxed = legacySquirt(60);
        assertNear("lead box attenuates the full sum", boxed, HazardRegistry.getStackRadiation(box));
        player.getInventory().setItem(40, new ItemStack(ModItems.legacyItem("reacher").get()));
        HazardExposureUtil.updatePlayerInventory(player);
        assertNear("reacher after lead box and tick conversion", legacySquirt(boxed / 20F),
                RadiationData.getRadiation(player));
        require(!player.isOnFire(), "contained HOT cannot ignite the holder");

        ItemStack bag = new ItemStack(ModItems.PLASTIC_BAG.get());
        HbmItemStackUtil.setStacksToNbt(bag, new ItemStack[]{waste.copy()}, false);
        assertNear("bag doubles radiation", 60, HazardRegistry.getStackRadiation(bag));
        ItemStack toolbox = new ItemStack(ModItems.TOOLBOX.get());
        var contents = net.minecraft.core.NonNullList.withSize(24, ItemStack.EMPTY);
        contents.set(0, bag);
        contents.set(23, waste.copyWithCount(3));
        HbmItemStackUtil.setStacksToNbt(toolbox, contents, false);
        assertNear("toolbox nested contents and stack counts", 150, HazardRegistry.getStackRadiation(toolbox));
        var crate = com.hbm.ntm.blockentity.StorageCrateBlockEntity.create(BlockPos.ZERO,
                ModBlocks.CRATE_DESH.get().defaultBlockState());
        crate.getItems().setStackInSlot(103, toolbox);
        ItemStack carried = crate.createDroppedStack();
        assertNear("last crate slot", 150, HazardRegistry.getStackRadiation(carried));
        var mob = net.minecraft.world.entity.EntityType.COW.create(helper.getLevel());
        mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, carried);
        HazardExposureUtil.updateLivingInventory(mob);
        assertNear("mob equipped with crate", 7.5F, RadiationData.getRadiation(mob));
        require(!mob.isOnFire(), "only radiation propagates out of containers");
        var tagged = new ItemStack(net.minecraft.world.item.Items.STONE, 3);
        tagged.getOrCreateTag().putFloat("hfrHazRadiation", 20);
        assertNear("NBT radiation multiplied by count", 60, HazardRegistry.getStackRadiation(tagged));
        HbmItemStackUtil.setStacksToNbt(bag, new ItemStack[]{tagged}, false);
        menu.getSlot(0).set(bag);
        assertNear("bag inside lead box", legacySquirt(120 + 30), HazardRegistry.getStackRadiation(box));
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void modernContainerRadiationAccumulatesWithoutChunkEmission(GameTestHelper helper) {
        var player = radiationPlayer(helper);
        float chunkRadiation = com.hbm.handler.radiation.ChunkRadiationManager.proxy
                .getRadiation(helper.getLevel(), player.blockPosition());
        var waste = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get(), 3);
        waste.getOrCreateTag().putFloat("hfrHazRadiation", 10);
        assertNear("material plus extra NBT radiation", 120, HazardRegistry.getStackRadiation(waste));
        var shulker = new ItemStack(net.minecraft.world.item.Items.SHULKER_BOX);
        var stored = waste.save(new net.minecraft.nbt.CompoundTag());
        stored.putByte("Slot", (byte) 26);
        var contents = new net.minecraft.nbt.ListTag();
        contents.add(stored);
        shulker.getOrCreateTagElement("BlockEntityTag").put("Items", contents);
        assertNear("last shulker slot includes all radiation entries", 120, HazardRegistry.getStackRadiation(shulker));

        var box = new ItemStack(ModItems.CONTAINMENT_BOX.get());
        HbmItemStackUtil.setStacksToNbt(box, new ItemStack[]{shulker}, false);
        assertNear("lead box outside modern container", legacySquirt(120), HazardRegistry.getStackRadiation(box));
        var outer = shulker.copy();
        var boxed = new net.minecraft.nbt.ListTag();
        boxed.add(box.save(new net.minecraft.nbt.CompoundTag()));
        outer.getOrCreateTagElement("BlockEntityTag").put("Items", boxed);
        assertNear("modern container preserves inner shielding", legacySquirt(120), HazardRegistry.getStackRadiation(outer));
        player.getInventory().setItem(35, outer);
        HazardExposureUtil.updatePlayerInventory(player);
        assertNear("only carried player dose", legacySquirt(120) / 20F, RadiationData.getRadiation(player));
        require(!player.isOnFire(), "nested inventory does not transmit HOT");

        var filter = new ItemStack(net.minecraft.world.item.Items.STICK);
        filter.getOrCreateTag().put("BlockEntityTag", shulker.getTagElement("BlockEntityTag").copy());
        assertNear("arbitrary non-container NBT is not inventory", 0, HazardRegistry.getStackRadiation(filter));
        var privateStorage = new ItemStack(ModBlocks.MASS_STORAGE.get());
        privateStorage.getOrCreateTag().put("BlockEntityTag", shulker.getTagElement("BlockEntityTag").copy());
        var privateTag = privateStorage.getTag().copy();
        assertNear("mod block NBT is not assumed to be public inventory", 0,
                HazardRegistry.getStackRadiation(privateStorage));
        require(privateStorage.getTag().equals(privateTag), "private storage NBT remains untouched");
        player.getInventory().clearContent();
        RadiationData.setRadiation(player, 0);
        HazardExposureUtil.updatePlayerInventory(player);
        assertNear("removing container stops carried dose", 0, RadiationData.getRadiation(player));
        assertNear("carried container never changes chunk radiation", chunkRadiation,
                com.hbm.handler.radiation.ChunkRadiationManager.proxy
                        .getRadiation(helper.getLevel(), player.blockPosition()));
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void meStoredItemRadiationUsesLongAmountsAndItemNbt(GameTestHelper helper) {
        var cell = new ItemStack(net.minecraft.world.item.Items.STONE);
        var keys = new net.minecraft.nbt.ListTag();
        var waste = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get());
        waste.getOrCreateTag().putFloat("hfrHazRadiation", 10);
        var key = waste.save(new net.minecraft.nbt.CompoundTag());
        key.remove("Count");
        key.putString("#c", "ae2:i");
        keys.add(key);
        var box = new ItemStack(ModItems.CONTAINMENT_BOX.get());
        HbmItemStackUtil.setStacksToNbt(box, new ItemStack[]{waste}, false);
        var boxKey = box.save(new net.minecraft.nbt.CompoundTag());
        boxKey.remove("Count");
        boxKey.putString("#c", "ae2:i");
        keys.add(boxKey);
        var fluid = key.copy();
        fluid.putString("#c", "ae2:f");
        keys.add(fluid);
        keys.add(key.copy()); // nonpositive amount ignored
        var unknown = key.copy();
        unknown.putString("id", "hbm_ntm_rebirth:missing_cell_content");
        keys.add(unknown);
        keys.add(key.copy()); // unmatched key ignored
        cell.getOrCreateTag().put("keys", keys);
        long amount = 3_000_000_000L;
        cell.getOrCreateTag().putLongArray("amts", new long[]{amount, 2, 900, -1, 5});
        double[] radiation = {0};
        int[] types = {0};
        com.hbm.ntm.compat.Compat.forEachItemInMeCell(cell, (held, count) -> {
            require(held.getCount() == 1, "stored amount stays outside ItemStack count");
            types[0]++;
            radiation[0] += (double) HazardRegistry.getStackRadiation(held) * count;
        });
        require(types[0] == 2, "only valid positive item keys contribute");
        require(Math.abs(radiation[0] - (40D * amount + 2D * legacySquirt(40))) < 0.001D,
                "ME contents preserve long count, item NBT and nested lead shielding");
        assertNear("ME-shaped data on unrelated items cannot radiate", 0, HazardRegistry.getStackRadiation(cell));
        require(com.hbm.hazard.HazardSystem.trafos.stream().anyMatch(transformer ->
                        transformer instanceof com.hbm.hazard.transformer.HazardTransformerRadiationME),
                "ME transformer is active without requiring AE2 classes");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void containerCapabilitiesAreReadOnlyAndCycleSafe(GameTestHelper helper) {
        var contents = new java.util.IdentityHashMap<ItemStack, ItemStack[]>();
        java.util.function.Consumer<net.minecraftforge.event.AttachCapabilitiesEvent<ItemStack>> listener = event -> {
            ItemStack owner = event.getObject();
            if (!owner.is(net.minecraft.world.item.Items.CHEST)) return;
            var handler = new net.minecraftforge.items.IItemHandler() {
                public int getSlots() { return 2; }
                public ItemStack getStackInSlot(int slot) { return contents.get(owner)[slot]; }
                public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                    throw new AssertionError("radiation must never insert into an external inventory");
                }
                public ItemStack extractItem(int slot, int amount, boolean simulate) {
                    throw new AssertionError("radiation must never extract from an external inventory");
                }
                public int getSlotLimit(int slot) { throw new AssertionError("read must not query transfer limits"); }
                public boolean isItemValid(int slot, ItemStack stack) { throw new AssertionError("read must not query filters"); }
            };
            var capability = net.minecraftforge.common.util.LazyOptional.of(() -> handler);
            event.addCapability(new ResourceLocation(HbmNtm.MOD_ID, "radiation_regression_inventory"),
                    new net.minecraftforge.common.capabilities.ICapabilityProvider() {
                        @Override
                        public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(
                                net.minecraftforge.common.capabilities.Capability<T> requested,
                                net.minecraft.core.Direction side) {
                            return requested == net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER
                                    ? capability.cast() : net.minecraftforge.common.util.LazyOptional.empty();
                        }
                    });
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addGenericListener(ItemStack.class, listener);
        try {
            var root = new ItemStack(net.minecraft.world.item.Items.CHEST);
            var child = new ItemStack(net.minecraft.world.item.Items.CHEST);
            var waste = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get(), 512);
            contents.put(root, new ItemStack[]{child, child});
            contents.put(child, new ItemStack[]{waste, root});
            var fallback = new net.minecraft.nbt.ListTag();
            fallback.add(waste.copyWithCount(1).save(new net.minecraft.nbt.CompoundTag()));
            root.getOrCreateTagElement("BlockEntityTag").put("Items", fallback);
            var originalNbt = root.getTag().copy();
            assertNear("large counts and sibling slots, cycle excluded", 30F * 512 * 2,
                    HazardRegistry.getStackRadiation(root));
            require(waste.getCount() == 512 && root.getTag().equals(originalNbt), "read leaves inventory and NBT unchanged");
            waste.setCount(7);
            assertNear("next query sees inventory change without stale cache", 30F * 7 * 2,
                    HazardRegistry.getStackRadiation(root));
            contents.get(child)[0] = ItemStack.EMPTY;
            assertNear("only cycle remains", 0, HazardRegistry.getStackRadiation(root));
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "materialLibrary")
    public static void digammaParticleOnlyUsesItsOwnInventoryTick(GameTestHelper helper) {
        var player = radiationPlayer(helper);
        ItemStack particles = new ItemStack(ModItems.PARTICLE_DIGAMMA.get(), 4);
        player.getInventory().setItem(1, particles);
        player.getInventory().setItem(40, new ItemStack(ModItems.legacyItem("reacher").get()));
        for (int tick = 0; tick < 60; tick++) {
            HazardExposureUtil.updatePlayerInventory(player);
            player.getInventory().tick();
        }
        assertNear("one digamma half-life per stack after 60 ticks", 1, RadiationData.getDigamma(player));
        assertNear("first half-life", 10, player.getMaxHealth());
        var mob = net.minecraft.world.entity.EntityType.COW.create(helper.getLevel());
        mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, particles.copy());
        HazardExposureUtil.updateLivingInventory(mob);
        assertNear("particle item is player-only", 0, RadiationData.getDigamma(mob));
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        particles.getItem().appendHoverText(particles, helper.getLevel(), tooltip, net.minecraft.world.item.TooltipFlag.NORMAL);
        com.hbm.ntm.radiation.HazardTooltipUtil.addHazardInformation(particles, tooltip, player);
        require(tooltip.size() == 6 && tooltip.get(4).getContents() instanceof
                net.minecraft.network.chat.contents.TranslatableContents number
                && number.getArgs()[0].toString().equals("333.3"), "single legacy digamma tooltip for a stack");
        require(HazardRegistry.getHazardLevel(new ItemStack(ModItems.legacyItem("holotape_damaged").get()),
                HazardType.DIGAMMA) == 1000, "ordinary digamma items keep their registered hazard");
        tooltip.clear();
        com.hbm.ntm.radiation.HazardTooltipUtil.addHazardTypeInformation(
                new ItemStack(net.minecraft.world.item.Items.STONE, 5), tooltip, HazardType.DIGAMMA, 0.01F);
        require(tooltip.get(1).getString().equals("10.0mDRX/s") && tooltip.get(2).getContents() instanceof
                net.minecraft.network.chat.contents.TranslatableContents total
                && total.getArgs()[0].equals("50.0"), "source digamma stack display rounds after multiplying by 10000");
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
    public static void plainCopperUsesVanillaRegistriesAndCasting(GameTestHelper helper) {
        for (String retired : List.of("block_copper", "ingot_copper", "ore_copper")) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, retired);
            // containsKey follows saved remap aliases. Only getKeys enumerates registrations.
            require(!ForgeRegistries.ITEMS.getKeys().contains(id) && !ForgeRegistries.BLOCKS.getKeys().contains(id),
                    "plain copper has no duplicate registry entry " + id);
            if (retired.equals("block_copper")) {
                require(!ForgeRegistries.BLOCKS.containsKey(id)
                                || ForgeRegistries.BLOCKS.getValue(id) == net.minecraft.world.level.block.Blocks.COPPER_BLOCK,
                        "a pre-existing world's old block name may resolve only to vanilla copper");
                require(!ForgeRegistries.ITEMS.containsKey(id)
                                || ForgeRegistries.ITEMS.getValue(id) == net.minecraft.world.item.Items.COPPER_BLOCK,
                        "a pre-existing world's old item name may resolve only to vanilla copper");
            }
        }
        var copper = net.minecraft.world.level.block.Blocks.COPPER_BLOCK;
        require(copper.asItem() == net.minecraft.world.item.Items.COPPER_BLOCK
                && new ItemStack(copper).is(net.minecraftforge.common.Tags.Items.STORAGE_BLOCKS_COPPER),
                "vanilla copper block and storage block tag");
        var molds = com.hbm.ntm.item.FoundryMoldItem.molds();
        var block = molds.stream().filter(m -> "block".equals(m.name())).findFirst().orElseThrow();
        var ingot = molds.stream().filter(m -> "ingot".equals(m.name())).findFirst().orElseThrow();
        require(ItemStack.matches(block.getOutput(Mats.MAT_COPPER), new ItemStack(copper))
                && ItemStack.matches(ingot.getOutput(Mats.MAT_COPPER), new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT)),
                "ordinary copper molds cast vanilla items");
        var steam = (com.hbm.ntm.block.WaterPumpBlock) ModBlocks.PUMP_STEAM.get();
        var electric = (com.hbm.ntm.block.WaterPumpBlock) ModBlocks.PUMP_ELECTRIC.get();
        require(steam.definition().particleState(steam.defaultBlockState()).is(copper)
                && electric.definition().particleState(electric.defaultBlockState()).is(ModBlocks.legacyBlock("block_steel").get()),
                "steam and electric pump particles retain their materials");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryScrewdriver")
    public static void foundryBothScrewdriversRemoveOnlyInstalledEmptyMoldsThroughRightClick(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var inventory = player.getInventory().save(new net.minecraft.nbt.ListTag());
        boolean previousSneak = player.isShiftKeyDown();
        var mode = player.gameMode.getGameModeForPlayer();
        var pos = helper.absolutePos(new BlockPos(2, 1, 2));
        try {
            player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            player.setShiftKeyDown(false);
            for (boolean basin : new boolean[]{false, true}) {
                for (Item toolItem : List.of(ModItems.SCREWDRIVER.get(), ModItems.SCREWDRIVER_DESH.get())) {
                    for (var hand : net.minecraft.world.InteractionHand.values()) {
                        player.getInventory().clearContent();
                        var tool = new ItemStack(toolItem);
                        player.setItemInHand(hand, tool);
                        var block = (com.hbm.ntm.block.FoundryCastingBlock) (basin
                                ? ModBlocks.FOUNDRY_BASIN.get() : ModBlocks.FOUNDRY_MOLD.get());
                        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                        var casting = (FoundryCastingBlockEntity) level.getBlockEntity(pos);
                        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                        require(player.gameMode.useItemOn(player, level, tool, hand, hit).consumesAction()
                                && tool.getDamageValue() == 0, "no template means no action or wear");
                        var mold = FoundryMoldItem.stackForId(basin ? 10 : 2);
                        mold.getOrCreateTag().putString("CustomMoldData", "preserved");
                        require(casting.installMold(mold), "compatible template installed");
                        require(block.use(casting.getBlockState(), level, pos, player, hand, hit)
                                == net.minecraft.world.InteractionResult.PASS, "screwdriver click reaches held-item action");
                        casting.pour(level, pos, Vec3.ZERO, Direction.UP,
                                new MaterialStack(Mats.MAT_IRON, casting.getCapacity()));
                        int amount = casting.getAmount();
                        require(amount > 0 && player.gameMode.useItemOn(player, level, tool, hand, hit).consumesAction(),
                                "molten material prevents unsafe template removal");
                        require(casting.getAmount() == amount && tool.getDamageValue() == 0
                                && ItemStack.matches(casting.getMoldStack(), mold), "failed removal preserves molten and template");
                        for (int tick = 0; tick < 201; tick++) {
                            FoundryCastingBlockEntity.serverTick(level, pos, casting.getBlockState(), casting);
                        }
                        var product = casting.getOutputStack().copy();
                        require(!product.isEmpty() && casting.getAmount() == 0, "normal cooling completes");
                        require(player.gameMode.useItemOn(player, level, tool, hand, hit).consumesAction(),
                                "both screwdrivers remove template using actual right-click path");
                        require(casting.getMoldStack().isEmpty() && ItemStack.matches(casting.getOutputStack(), product),
                                "template removal preserves finished product");
                        long returned = java.util.stream.IntStream.range(0, player.getInventory().getContainerSize())
                                .mapToObj(player.getInventory()::getItem)
                                .filter(stack -> ItemStack.isSameItemSameTags(stack, mold)).mapToInt(ItemStack::getCount).sum();
                        require(returned == 1 && tool.getDamageValue() == (tool.isDamageableItem() ? 1 : 0),
                                "returns one exact NBT template and normal successful-use wear");
                        int wear = tool.getDamageValue();
                        require(player.gameMode.useItemOn(player, level, tool, hand, hit).consumesAction()
                                && tool.getDamageValue() == wear && ItemStack.matches(casting.getOutputStack(), product),
                                "repeat empty click neither duplicates template nor collects output nor wears tool");
                        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                            player.getInventory().setItem(slot, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 64));
                        }
                        player.setItemInHand(hand, tool);
                        require(casting.installMold(mold), "template reinstalled for full inventory return");
                        var bounds = new net.minecraft.world.phys.AABB(pos).inflate(2);
                        int beforeDrops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds)
                                .stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                                .filter(stack -> ItemStack.isSameItemSameTags(stack, mold)).mapToInt(ItemStack::getCount).sum();
                        require(player.gameMode.useItemOn(player, level, tool, hand, hit).consumesAction()
                                && casting.getMoldStack().isEmpty(), "full inventory still removes template");
                        int afterDrops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds)
                                .stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                                .filter(stack -> ItemStack.isSameItemSameTags(stack, mold)).mapToInt(ItemStack::getCount).sum();
                        require(afterDrops == beforeDrops + 1 && ItemStack.matches(casting.getOutputStack(), product),
                                "full inventory drops exactly one NBT template and preserves product");
                        player.setItemInHand(hand, ItemStack.EMPTY);
                        require(block.use(casting.getBlockState(), level, pos, player, hand, hit).consumesAction()
                                && casting.getOutputStack().isEmpty(), "ordinary output collection remains functional");
                        level.removeBlock(pos, false);
                    }
                }
            }
        } finally {
            level.removeBlock(pos, false);
            player.getInventory().clearContent();
            player.getInventory().load(inventory);
            player.setShiftKeyDown(previousSneak);
            player.gameMode.changeGameModeForPlayer(mode);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryCompoundPlates")
    public static void compoundPlatesCannotBypassAssemblyOrPlasmaForgeThroughCasting(GameTestHelper helper) {
        for (String path : List.of("plate_desh", "plate_dineutronium", "plate_bismuth", "plate_euphemium")) {
            require(new ItemStack(ModItems.legacyItem(path).get()).is(FoundryMoldItem.CASTING_EXCLUDED_OUTPUTS),
                    "published exclusion covers " + path);
        }
        for (var material : Mats.orderedList) {
            for (var mold : FoundryMoldItem.molds()) {
                require(!mold.getOutput(material).is(FoundryMoldItem.CASTING_EXCLUDED_OUTPUTS),
                        "compound plate leaked into casting " + material.names[0] + " / " + mold.name());
            }
        }
        var level = helper.getLevel();
        for (int moldId : new int[]{3, 11}) {
            boolean basin = moldId == 11;
            var pos = helper.absolutePos(new BlockPos(basin ? 3 : 1, 1, 1));
            var block = basin ? ModBlocks.FOUNDRY_BASIN.get() : ModBlocks.FOUNDRY_MOLD.get();
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var casting = (FoundryCastingBlockEntity) level.getBlockEntity(pos);
            try {
                require(casting.installMold(FoundryMoldItem.stackForId(moldId)), "plate mold installed");
                var mold = FoundryMoldItem.getMold(FoundryMoldItem.stackForId(moldId));
                for (var material : List.of(Mats.MAT_DESH, Mats.MAT_DNT, Mats.MAT_BISMUTH)) {
                    require(mold.getOutput(material).isEmpty(), "plate tag and path fallback reject " + material.names[0]);
                    require(!casting.canAcceptPartialPour(level, pos, Vec3.ZERO, Direction.UP,
                            new MaterialStack(material, mold.cost())), "actual basin rejects compound casting");
                }
                require(casting.canAcceptPartialPour(level, pos, Vec3.ZERO, Direction.UP,
                        new MaterialStack(Mats.MAT_IRON, mold.cost())), "ordinary iron plate still accepted");
                require(mold.getOutput(Mats.MAT_IRON).getCount() == (basin ? 9 : 1), "ordinary plate batch preserved");
            } finally {
                casting.removeMold();
                level.removeBlock(pos, false);
            }
        }
        var castPlate = FoundryMoldItem.getMold(FoundryMoldItem.stackForId(19)).getOutput(Mats.MAT_DESH);
        require(castPlate.is(ModItems.legacyItem("plate_cast_desh").get()), "cast Desh plate remains available");
        for (var material : List.of(Mats.MAT_DESH, Mats.MAT_DNT, Mats.MAT_BISMUTH)) {
            require(!FoundryMoldItem.getMold(FoundryMoldItem.stackForId(2)).getOutput(material).isEmpty(),
                    "material ingot casting remains available " + material.names[0]);
        }
        var casterPos = helper.absolutePos(new BlockPos(2400, 200, 2400));
        level.setBlock(casterPos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(casterPos);
        try {
            caster.setMold(FoundryMoldItem.stackForId(3));
            var intake = casterPos.relative(caster.getBlockState().getValue(
                    com.hbm.ntm.block.HorizontalMachineBlock.FACING), -1).above(2);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_DESH, 648));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 648));
            caster.getWaterTank().setFill(6480);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, casterPos, caster.getBlockState(), caster);
            assertSingle("unsupported Desh remains buffered", caster.getMoltenMaterials(), Mats.MAT_DESH, 648);
            require(caster.getItems().getStackInSlot(1).is(ModItems.legacyItem("plate_iron").get())
                    && caster.getItems().getStackInSlot(1).getCount() == 9, "caster skips compound and casts iron");
            require(caster.getWaterTank().getFill() == 3240 && caster.getSteamTank().getFill() == 3240,
                    "unsupported compound consumes no utilities");
        } finally {
            caster.drainMoltenAsScrap();
            for (int slot = 0; slot < 7; slot++) caster.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(casterPos, false);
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "basicBoardSoldering")
    public static void basicBoardSolderingPaths(GameTestHelper helper) {
        verifyBoardSoldering(helper, "circuit_basic", "circuit_chip", 2, 8, 200, 250);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "advancedBoardSoldering")
    public static void advancedBoardSolderingPaths(GameTestHelper helper) {
        verifyBoardSoldering(helper, "circuit_advanced", "cpu_processor", 4, 32, 300, 1_000);
    }

    private static void verifyBoardSoldering(GameTestHelper helper, String board, String component, int count,
                                              int transistors, int ticks, int power) {
        boolean advanced = board.equals("circuit_advanced");
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 160, 1));
        var state = ModBlocks.MACHINE_SOLDERING_STATION.get().defaultBlockState();
        level.getChunkAt(pos);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        try {
            var station = (SolderingStationBlockEntity) level.getBlockEntity(pos);
            if (advanced) station.getTank().setTankType(HbmFluids.SULFURIC_ACID);
            for (var part : List.of(new ItemStack(nuggetTestItem(component), count),
                    new ItemStack(nuggetTestItem("transistor"), transistors))) {
                String path = board + (part.is(nuggetTestItem("transistor")) ? "_from_transistors" : "");
                var toppings = new ItemStack[] {part, advanced ? new ItemStack(nuggetTestItem("circuit_capacitor"), 4) : ItemStack.EMPTY};
                var pcb = new ItemStack[] {new ItemStack(nuggetTestItem("circuit_pcb"), advanced ? 8 : 4),
                        advanced ? new ItemStack(nuggetTestItem("ingot_rubber"), 2) : ItemStack.EMPTY};
                var wire = new ItemStack(nuggetTestItem("wire_fine_lead"), advanced ? 8 : 4);
                var recipe = SolderingStationRecipeRuntime.find(level, toppings, pcb, wire);
                require(recipe != null && recipe.getId().equals(new ResourceLocation(HbmNtm.MOD_ID, "soldering_station/" + path))
                        && recipe.duration() == ticks && recipe.consumption() == power && !recipe.requiresCleanroom()
                        && recipe.fluid().isPresent() == advanced, "independent board recipe " + path);
                part.shrink(1);
                require(SolderingStationRecipeRuntime.find(level, toppings, pcb, wire) == null, "short component " + path);
                part.grow(1);
                if (advanced && path.equals(board)) {
                    for (String wrong : List.of("circuit_chip", "high_performance_cpu", "silicon_chip_cpu")) {
                        var rejected = new ItemStack(nuggetTestItem(wrong), wrong.equals("circuit_chip") ? 16 : 4);
                        require(SolderingStationRecipeRuntime.find(level, new ItemStack[] {rejected, toppings[1]}, pcb, wire) == null,
                                "military board must reject " + wrong);
                    }
                }
                var items = station.getItems();
                var inputs = List.of(toppings[0], toppings[1], ItemStack.EMPTY, pcb[0], pcb[1], wire);
                for (int slot = 0; slot < inputs.size(); slot++) {
                    if (!inputs.get(slot).isEmpty())
                        require(items.insertItem(slot, inputs.get(slot), false).isEmpty(), "soldering input " + path + " " + slot);
                }
                if (advanced) station.getTank().setFill(1_000);
                for (int tick = 0; tick < ticks; tick++) {
                    station.setPower(power);
                    SolderingStationBlockEntity.serverTick(level, pos, state, station);
                    require(station.getPower() == 0, "soldering HE consumption " + path);
                }
                require(ItemStack.matches(items.extractItem(SolderingStationBlockEntity.SLOT_OUTPUT, 64, false),
                        new ItemStack(nuggetTestItem(board))) && station.getTank().getFill() == 0,
                        "one board and exact fluid consumption " + path);
                for (int slot = 0; slot < inputs.size(); slot++)
                    require(items.getStackInSlot(slot).isEmpty(), "soldering consumed slot " + slot + " " + path);
            }
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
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
        var heatExchanger = sourceMachineRecipe(helper, "assembly_machine/pwr_heatex");
        if (!heatExchanger.getFluidInputs().isEmpty() || heatExchanger.getItemInputs().size() != 2
                || !heatExchanger.getItemInputs().get(0).test(new ItemStack(nuggetTestItem("plate_cast_copper"), 4))
                || !heatExchanger.getItemInputs().get(1).test(new ItemStack(ModItems.MOTOR.get())))
            throw new AssertionError("default PWR exchanger requires cast copper and a motor without expensive-mode fluid");
        var heatsink = sourceMachineRecipe(helper, "assembly_machine/pwr_heatsink").getItemInputs().get(0);
        if (!heatsink.test(new ItemStack(nuggetTestItem("plate_cast_saturnite"), 4))
                || heatsink.test(new ItemStack(nuggetTestItem("plate_cast_bismuth_bronze"), 4)))
            throw new AssertionError("BIGMT is Saturnite, not any bismoid bronze");
        for (String path : List.of("assembly_machine/fusion_mhdt", "assembly_machine/x_satellite_ray_scan",
                "plasma_forge/icf_laser_capacitor", "plasma_forge/icf_laser_turbo", "plasma_forge/icf_core")) {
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
            for (String suffix : List.of("", "_recycle")) {
                require(helper.getLevel().getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID,
                        "precass/" + name + suffix)).isEmpty(), "528-only PrecAss default must stay excluded " + name + suffix);
            }
        }
        for (String name : List.of("blueprints", "beigeprints")) {
            require(sourceMachineRecipe(helper, "precass/" + name) != null,
                    "ordinary PrecAss blueprint default must remain " + name);
        }
        var legacyImport = new com.google.gson.JsonObject();
        legacyImport.addProperty("name", "precass.blueprints");
        legacyImport.addProperty("duration", 40);
        legacyImport.addProperty("power", 100);
        var legacyInput = new com.google.gson.JsonArray();
        legacyInput.add("item");
        legacyInput.add("minecraft:paper");
        legacyInput.add(2);
        var legacyInputs = new com.google.gson.JsonArray();
        legacyInputs.add(legacyInput);
        legacyImport.add("inputItem", legacyInputs);
        var legacyOutputStack = new com.google.gson.JsonArray();
        legacyOutputStack.add("hbm:blueprint_folder");
        var legacyOutput = new com.google.gson.JsonArray();
        legacyOutput.add("single");
        legacyOutput.add(legacyOutputStack);
        var legacyOutputs = new com.google.gson.JsonArray();
        legacyOutputs.add(legacyOutput);
        legacyImport.add("outputItem", legacyOutputs);
        var ordinaryImport = com.hbm.ntm.recipe.LegacyGenericRecipeImporter.toModernJson(
                com.hbm.ntm.recipe.GenericMachineRecipe.Machine.PRECASS,
                new ResourceLocation(HbmNtm.MOD_ID, "precass/blueprints"), legacyImport);
        require(ordinaryImport.get("internal_name").getAsString().equals("precass.blueprints")
                && ordinaryImport.getAsJsonArray("input_items").get(0).getAsJsonObject().get("count").getAsInt() == 2
                && ordinaryImport.getAsJsonArray("output_items").get(0).getAsJsonObject().get("item").getAsString()
                        .equals(HbmNtm.MOD_ID + ":blueprint_folder"),
                "ordinary legacy PrecAss blueprint remains importable with its input and output");
        for (String excluded : List.of("precass.chip", "precass.chip.recycle")) {
            legacyImport.addProperty("name", excluded);
            boolean rejected = false;
            try {
                com.hbm.ntm.recipe.LegacyGenericRecipeImporter.toModernJson(
                        com.hbm.ntm.recipe.GenericMachineRecipe.Machine.PRECASS,
                        new ResourceLocation(HbmNtm.MOD_ID, "precass/chip"), legacyImport);
            } catch (com.google.gson.JsonSyntaxException expected) {
                rejected = expected.getMessage().contains("Excluded 528-only legacy PrecAss default");
            }
            require(rejected, "legacy importer must reject the exact 528 manufacture and recycle defaults " + excluded);
        }
        // The same source name on another machine and the shared chip item are not an exclusion.
        legacyImport.addProperty("name", "precass.chip");
        legacyImport.addProperty("blueprintpool", "528.chip:alt.chip");
        legacyOutputStack.remove(0);
        legacyOutputStack.add("hbm:circuit");
        legacyOutputStack.add(1);
        legacyOutputStack.add(5);
        var sharedImport = com.hbm.ntm.recipe.LegacyGenericRecipeImporter.toModernJson(
                com.hbm.ntm.recipe.GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
                new ResourceLocation(HbmNtm.MOD_ID, "assembly_machine/shared_chip"), legacyImport);
        require(sharedImport.get("internal_name").getAsString().equals("precass.chip")
                && sharedImport.getAsJsonArray("pools").size() == 1
                && sharedImport.getAsJsonArray("pools").get(0).getAsString().equals("alt.chip")
                && sharedImport.getAsJsonArray("input_items").get(0).getAsJsonObject().get("count").getAsInt() == 2
                && sharedImport.getAsJsonArray("output_items").get(0).getAsJsonObject().get("item").getAsString()
                        .equals(HbmNtm.MOD_ID + ":circuit_chip"),
                "shared non-PrecAss chip recipe and alternate pool survive while only 528 pool metadata is stripped");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void digammaMissileAndElectronDegenerateMatterArmor(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(new NuggetTestMenu(), 2, 2);
        grid.setItem(0, new ItemStack(ModItems.PARTICLE_DIGAMMA.get()));
        grid.setItem(1, new ItemStack(nuggetTestItem("circuit_controller_advanced")));
        grid.setItem(2, new ItemStack(nuggetTestItem("ducttape")));
        grid.setItem(3, new ItemStack(ModItems.MISSILE_ASSEMBLY.get()));
        var missile = manager.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        require(missile.assemble(grid, level.registryAccess()).is(ModItems.MISSILE_BHOLE.get())
                && missile.getRemainingItems(grid).get(0).is(ModItems.PARTICLE_EMPTY.get()),
                "Digamma launches the black hole missile chain and returns its empty capsule");
        grid.setItem(0, new ItemStack(ModItems.BLACK_HOLE.get()));
        require(manager.getRecipeFor(RecipeType.CRAFTING, grid, level).isEmpty(), "retired miniature black hole");

        var chest = new net.minecraft.world.inventory.TransientCraftingContainer(new NuggetTestMenu(), 3, 3);
        for (int i = 0; i < 9; i++) {
            chest.setItem(i, new ItemStack(nuggetTestItem(switch (i) {
                case 1 -> "electron_degenerate_matter";
                case 4 -> "bj_plate_jetpack";
                case 7 -> "ingot_chainsteel";
                default -> "plate_armor_dnt";
            })));
        }
        require(manager.getRecipeFor(RecipeType.CRAFTING, chest, level).orElseThrow()
                .assemble(chest, level.registryAccess()).is(nuggetTestItem("dns_plate")), "electron-degenerate matter DNT chest");
        chest.setItem(1, new ItemStack(ModItems.SINGULARITY_SPARK.get()));
        require(manager.getRecipeFor(RecipeType.CRAFTING, chest, level).isEmpty(), "retired Spark singularity");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void crucibleRechargePreservesSwordData(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        require(manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, "tungsten_crate/crucible_repair")).isEmpty(),
                "old laser recharge retired");
        var sword = manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, "weapon/crucible")).orElseThrow()
                .getResultItem(level.registryAccess()).copy();
        require(sword.is(ModItems.CRUCIBLE.get()) && sword.getDamageValue() == 3, "new sword starts depleted");
        sword.setHoverName(net.minecraft.network.chat.Component.literal("Kept name"));
        sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 2);
        sword.getOrCreateTag().putString("owner", "saved");
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(new NuggetTestMenu(), 2, 2);
        grid.setItem(3, sword);
        grid.setItem(0, new ItemStack(nuggetTestItem("electron_degenerate_matter")));
        var recipe = (com.hbm.ntm.recipe.CrucibleRechargeRecipe)
                manager.getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow();
        var serializer = com.hbm.ntm.recipe.ModRecipes.CRUCIBLE_RECHARGE.get();
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            serializer.toNetwork(buffer, recipe);
            var synced = serializer.fromNetwork(recipe.getId(), buffer);
            for (var candidate : List.of(recipe, synced)) {
                var expected = sword.copy();
                expected.setDamageValue(0);
                for (int damage = 0; damage <= 3; damage++) {
                    sword.setDamageValue(damage);
                    require(candidate.matches(grid, level) == (damage > 0), "recharge eligibility " + damage);
                    if (damage > 0) {
                        require(ItemStack.matches(expected, candidate.assemble(grid, level.registryAccess()))
                                && sword.getDamageValue() == damage, "recharge preserves NBT and input " + damage);
                    }
                }
            }
        } finally {
            buffer.release();
        }
        grid.setItem(1, new ItemStack(net.minecraft.world.item.Items.DIRT));
        require(!recipe.matches(grid, level), "no extra inputs");
        grid.removeItemNoUpdate(1);
        grid.setItem(0, new ItemStack(ModItems.SINGULARITY_SPARK.get()));
        require(!recipe.matches(grid, level), "only electron-degenerate matter recharges the sword");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void survivalArmorWithoutDfc(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        for (String path : List.of("plasma_forge/dfc_core", "plasma_forge/dfc_emitter", "plasma_forge/dfc_injector",
                "plasma_forge/dfc_stabilizer", "plasma_forge/dfc_receiver", "parts/ams_lens", "ams/ams_core_thingy",
                "parts/rune_blank", "parts/ams_catalyst_blank", "parts/black_hole", "parts/singularity",
                "parts/singularity_counter_resonant", "parts/singularity_super_heated", "parts/singularity_spark",
                "parts/singularity_spark_reversed")) {
            require(manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, path)).isEmpty(), "retired recipe " + path);
        }
        require(manager.byKey(new ResourceLocation(HbmNtm.MOD_ID, "particle_accelerator/digamma_from_sparkticle_higgs"))
                .isPresent(), "digamma production");
        var forge = sourceMachineRecipe(helper, "plasma_forge/yharonite");
        var billet = forge.getItemOutputs().get(0);
        require(billet.is(nuggetTestItem("billet_yharonite")) && billet.getCount() == 4
                && forge.getItemInputs().get(0).test(new ItemStack(nuggetTestItem("billet_polonium"), 4))
                && forge.getItemInputs().get(1).test(new ItemStack(nuggetTestItem("powder_spark_mix"), 2))
                && forge.getItemInputs().get(2).test(new ItemStack(nuggetTestItem("particle_sparkticle"))),
                "fusion billet batch");
        for (String set : List.of("taurun", "ncrpa", "trenchmaster", "fau", "dns", "euphemium")) {
            for (String slot : List.of("helmet", "plate", "legs", "boots")) {
                verifySurvivalArmorCraft(helper, "armor/", set + "_" + slot);
            }
        }
        for (String name : List.of("armor_polish", "ink", "black_diamond", "morning_glory", "heart_booster",
                "heart_fab", "card_aos", "card_qos", "wild_p", "bottled_cloud", "bathwater", "bathwater_mk2",
                "insert_doxium", "insert_yharonite")) {
            verifySurvivalArmorCraft(helper, "armor_modules/", name);
        }
        helper.succeed();
    }

    private static void verifySurvivalArmorCraft(GameTestHelper helper, String folder, String name) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var id = new ResourceLocation(HbmNtm.MOD_ID, folder + name);
        var recipe = (net.minecraft.world.item.crafting.ShapedRecipe) manager.byKey(id).orElseThrow();
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(new NuggetTestMenu(), 3, 3);
        for (int i = 0; i < recipe.getIngredients().size(); i++) {
            var ingredient = recipe.getIngredients().get(i);
            if (ingredient == net.minecraft.world.item.crafting.Ingredient.EMPTY) continue;
            var options = ingredient.getItems();
            require(options.length > 0 && !options[0].isEmpty() && !options[0].is(net.minecraft.world.item.Items.BARRIER),
                    "empty ingredient " + i + " in " + id);
            grid.setItem(i / recipe.getWidth() * 3 + i % recipe.getWidth(), options[0].copy());
        }
        var matches = manager.getRecipesFor(RecipeType.CRAFTING, grid, level);
        require(matches.size() == 1 && matches.get(0).getId().equals(id), "missing or ambiguous craft " + id);
        var output = matches.get(0).assemble(grid, level.registryAccess());
        require(output.is(nuggetTestItem(name)) && output.getCount() == 1, "wrong result " + id);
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "anvilSmithingState")
    public static void chainsteelHeatAndBatchSmithing(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        var menu = new AnvilMenu(1, player.getInventory(), 3);
        var stages = ModItems.INGOT_STEEL_DUSTED_ITEMS;
        for (String base : List.of("iron", "lead")) {
            var upgrade = networkSmithing(sourceSmithingRecipe(helper, base + "_to_desh"));
            var left = new ItemStack(base.equals("iron") ? ModBlocks.ANVIL_IRON.get() : ModBlocks.ANVIL_LEAD.get());
            var desh = new ItemStack(nuggetTestItem("ingot_desh"), 10);
            require(upgrade.match(left, desh, 1).matches() && upgrade.result(left, desh).is(ModBlocks.ANVIL_DESH.get().asItem()),
                    "tier 3 anvil upgrade " + base);
        }
        ItemStack current = chainsteelCraft(helper, "ingot_steel_dusted", 1, "powder_coal ingot_steel");
        for (int i = 0; i < 10; i++) {
            var furnace = new net.minecraft.world.SimpleContainer(current);
            var smelt = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, furnace, level).orElseThrow();
            ItemStack hot = smelt.assemble(furnace, level.registryAccess());
            require(hot.is(stages.get(i).get()) && HotItem.heatRatio(hot) == 1, "reheat stage " + i);
            var recipe = networkSmithing(sourceSmithingRecipe(helper,
                    "ingot_steel_dusted_" + i + "_to_" + (i == 9 ? "chainsteel" : i + 1)));
            ItemStack half = HotItem.heatUp(hot.copy(), 0.5D);
            require(recipe.left().displayStacks().get(0).is(hot.getItem())
                    && recipe.right().displayStacks().get(0).is(hot.getItem())
                    && Math.abs(HotItem.heatRatio(recipe.result(hot, half)) - 0.75D) < 0.01D,
                    "display and inherited heat " + i);
            require(!recipe.match(hot, hot, 2).matches() && recipe.match(hot, half, 3).matches()
                    && !recipe.match(hot, HotItem.heatUp(new ItemStack(stages.get((i + 1) % 10).get())), 3).matches(),
                    "tier and heat threshold " + i);
            half.inventoryTick(level, player, 0, false);
            require(!recipe.match(half, hot, 3).matches() && !recipe.match(hot, half, 3).matches(),
                    "either side below threshold " + i);
            menu.getSlot(0).set(hot.copyWithCount(3));
            menu.getSlot(1).set(hot.copyWithCount(3));
            Item next = i == 9 ? ModItems.INGOT_CHAINSTEEL.get() : stages.get(i + 1).get();
            current = menu.getSlot(2).getItem().copy();
            require(current.is(next) && current.getCount() == 1 && HotItem.heatRatio(current) == 1,
                    "hot preview " + i);
            menu.clicked(2, 0, ClickType.QUICK_MOVE, player);
            require(player.getInventory().countItem(next) == 3 && !menu.getSlot(0).hasItem()
                    && !menu.getSlot(1).hasItem() && !menu.getSlot(2).hasItem(), "batch smithing stage " + i);
            player.getInventory().clearContent();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "anvilSmithingState")
    public static void chainsteelWorkbenchProducts(GameTestHelper helper) {
        chainsteelCraft(helper, "shackles", 1, "chain S chain chain - chain S - S");
        chainsteelCraft(helper, "dns_helmet", 1, "P circuit_quantum P P bj_helmet P P S P");
        chainsteelCraft(helper, "dns_plate", 1, "P electron_degenerate_matter P P bj_plate_jetpack P P S P");
        chainsteelCraft(helper, "dns_legs", 1, "P - P P bj_legs P P S P");
        chainsteelCraft(helper, "dns_boots", 1, "P demon_core_closed P P bj_boots P P S P");
        chainsteelCraft(helper, "parts_legendary_tier1", 1, "S ingot_asbestos A");
        chainsteelCraft(helper, "parts_legendary_tier2", 1, "S ingot_bismuth A A");
        chainsteelCraft(helper, "parts_legendary_tier3", 1, "S ingot_smore A A A");
        chainsteelCraft(helper, "parts_legendary_tier1", 3, "parts_legendary_tier2");
        chainsteelCraft(helper, "parts_legendary_tier2", 3, "parts_legendary_tier3");
        chainsteelCraft(helper, "ncrpa_plate", 1,
                "plate_armor_ajr circuit_controller_advanced plate_armor_ajr motor_desh ajr_plate motor_desh plate_armor_ajr L plate_armor_ajr");
        chainsteelCraft(helper, "trenchmaster_helmet", 1, "T L T S taurun_helmet S - card_aos -");
        chainsteelCraft(helper, "trenchmaster_plate", 1, "T card_qos T S taurun_plate S T L T");
        chainsteelCraft(helper, "trenchmaster_legs", 1, "T L T motor_desh taurun_legs motor_desh S - S");
        chainsteelCraft(helper, "trenchmaster_boots", 1, "S L S T taurun_boots T");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rpaAssembly")
    public static void rpaBlueprintProduction(GameTestHelper helper) {
        var level = helper.getLevel();
        String pool = "discover..rpa";
        var pools = com.hbm.ntm.recipe.LegacyBlueprintPools.matchingPools(level.getRecipeManager(), "discover.");
        require(java.util.Collections.frequency(pools, pool) == 1, "one discovery entry for the whole suit");
        var plate = FoundryMoldItem.getMold(FoundryMoldItem.stackForId(19)).getOutput(Mats.MAT_SATURN);
        var mechanism = FoundryMoldItem.getMold(FoundryMoldItem.stackForId(26)).getOutput(Mats.MAT_SATURN);
        require(plate.is(nuggetTestItem("plate_cast_saturnite")) && mechanism.is(nuggetTestItem("mechanism_saturnite")),
                "both Saturnite shapes can be cast");
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlock(pos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var machine = (LegacyGenericSelectorMachineBlockEntity) level.getBlockEntity(pos);
        var items = machine.getItems();
        for (String piece : List.of("helmet", "plate", "legs", "boots")) {
            String name = "precass.rpa" + piece;
            require(level.getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID, "armor/rpa_" + piece)).isEmpty(),
                    "obsolete RPA crafting recipe " + piece);
            require(!machine.selectRecipe(name), "blueprint required " + piece);
            require(items.insertItem(1, ItemBlueprints.make(pool), false).isEmpty() && machine.selectRecipe(name),
                    "shared RPA blueprint " + piece);
            var recipe = SemiconductorSlotGameTests.networkCopy(machine.getSelectedRecipeDefinition());
            require(recipe.getDuration() == 3600 && recipe.getPower() == 25000 && !recipe.requiresCleanroom()
                    && recipe.getPools().equals(List.of(pool)), "RPA process " + piece);
            boolean large = piece.equals("plate") || piece.equals("legs");
            var inputs = new java.util.ArrayList<ItemStack>();
            inputs.add(new ItemStack(nuggetTestItem("plate_armor_ajr"), large ? 24 : 12));
            inputs.add(plate.copyWithCount(large ? 8 : 4));
            if (piece.equals("helmet")) inputs.add(new ItemStack(nuggetTestItem("circuit_advanced"), 4));
            if (piece.equals("plate")) inputs.add(mechanism.copyWithCount(8));
            if (large) inputs.add(new ItemStack(nuggetTestItem("motor_desh"), 8));
            inputs.add(new ItemStack(nuggetTestItem("plate_kevlar"), large ? 16 : 8));
            if (piece.equals("plate")) inputs.add(chainsteelCraft(helper, "parts_legendary_tier2", 1, "S ingot_bismuth A A"));
            require(recipe.getItemInputs().size() == inputs.size(), "RPA slot count " + piece);
            for (int i = 0; i < inputs.size(); i++) {
                var ingredient = recipe.getItemInputs().get(i);
                require(ingredient.test(inputs.get(i)) && ingredient.count() == inputs.get(i).getCount()
                        && !ingredient.displayStacks().isEmpty()
                        && items.insertItem(4 + i, inputs.get(i), false).isEmpty(), "RPA input " + i + " " + piece);
            }
            for (int tick = 0; tick < 3600; tick++) {
                machine.setPower(25000);
                LegacyGenericSelectorMachineBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                require(machine.getPower() == 0, "RPA energy " + piece + " " + tick);
            }
            var result = items.extractItem(13, 64, false);
            require(result.is(nuggetTestItem("rpa_" + piece)) && result.getCount() == 1, "RPA output " + piece);
            for (int i = 0; i < inputs.size(); i++) require(items.getStackInSlot(4 + i).isEmpty(), "RPA consumed " + i);
            require(pool.equals(ItemBlueprints.grabPool(items.extractItem(1, 1, false))), "reusable RPA blueprint");
        }
        helper.succeed();
    }

    private static ItemStack chainsteelCraft(GameTestHelper helper, String output, int count, String pattern) {
        var level = helper.getLevel();
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(new NuggetTestMenu(), 3, 3);
        int slot = 0;
        for (String token : pattern.split(" ")) {
            String name = switch (token) {
                case "S" -> "ingot_chainsteel";
                case "P" -> "plate_armor_dnt";
                case "A" -> "gem_alexandrite";
                case "T" -> "plate_armor_lunar";
                case "L" -> "parts_legendary_tier2";
                default -> token;
            };
            if (!name.equals("-")) {
                var stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, name)));
                require(!stack.isEmpty(), "registered input " + name);
                grid.setItem(slot, HotItem.heatUp(stack));
            }
            slot++;
        }
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .orElseThrow(() -> new AssertionError("no workbench recipe for " + output));
        ItemStack result = recipe.assemble(grid, level.registryAccess());
        require(result.is(ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, output)))
                && result.getCount() == count, "workbench result " + output + " from " + recipe.getId());
        return result;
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterMixed")
    public static void strandCasterMixedCapacityCastsEveryEligibleMaterialAndPreservesIndependentWaits(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2200, 200, 2200));
        level.setBlock(pos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        var intake = pos.relative(caster.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING), -1).above(2);
        var iron = new MaterialStack(Mats.MAT_IRON, 648); var copper = new MaterialStack(Mats.MAT_COPPER, 648);
        long oldTime = level.getGameTime();
        try {
            require(caster.getCapacity() == 100000 && !caster.canAcceptPartialPour(level, intake, Vec3.ZERO, Direction.UP, iron), "no-mold display doubled but still refuses inlet");
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
            require(caster.getCapacity() == 1440 && caster.getWaterTank().getMaxFill() == 64000, "molten display doubles; utility water unchanged");
            require(caster.pour(level, intake, Vec3.ZERO, Direction.UP, iron) == null
                    && caster.pour(level, intake, Vec3.ZERO, Direction.UP, copper) == null, "two nine-ingot batches fill doubled actual inlet");
            var extra = new MaterialStack(Mats.MAT_GOLD, 100);
            require(caster.pour(level, intake, Vec3.ZERO, Direction.UP, extra) == extra && caster.getMoltenAmount() == 1296, "mixed shared18 mold limit preserves refused remainder");
            caster.getWaterTank().setFill(64000);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getMoltenAmount() == 0 && caster.getItems().getStackInSlot(1).is(net.minecraft.world.item.Items.IRON_INGOT)
                    && caster.getItems().getStackInSlot(1).getCount() == 9
                    && caster.getItems().getStackInSlot(2).is(net.minecraft.world.item.Items.COPPER_INGOT)
                    && caster.getItems().getStackInSlot(2).getCount() == 9, "one tick casts all eligible materials in separate correct stacks");
            require(caster.getWaterTank().getFill() == 57520 && caster.getSteamTank().getFill() == 6480, "all casts debit exact per-mold water/steam");
            for (int slot = 1; slot <= 6; slot++) caster.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1000);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 576));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 72));
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1199);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 72));
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getItems().getStackInSlot(1).isEmpty(), "small batches wait until their own200tick inactivity");
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1200);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getItems().getStackInSlot(1).getCount() == 8 && caster.getMoltenAmount() == 144,
                    "new copper input never starves old eligible iron");
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1399);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getMoltenAmount() == 0 && caster.getItems().getStackInSlot(2).getCount() == 2, "second material flushes at own boundary");
            // Carbon has a live ingot tag mapping to graphite; it must cast too.
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_CARBON, 1200));
            var remainder = caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 500));
            require(remainder != null && remainder.amount == 404, "actual partial inlet returns exact shared overflow");
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(1600);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getMoltenAmount() == 72 && caster.getMoltenMaterials().size() == 2,
                    "live carbon ingot mapping casts graphite too, preserving48 carbon and24 iron remainder");
        } finally {
            caster.drainMoltenAsScrap(); for (int slot = 0; slot < 7; slot++) caster.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false); ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime);
        }
        helper.succeed();
    }

    @FunctionalInterface
    private interface CasterDropCheck {
        void run(GameTestHelper helper, BlockPos pos) throws Exception;
    }

    private static void withActiveCasterChunk(GameTestHelper helper, int offset, CasterDropCheck test) {
        var level = helper.getLevel();
        var anchor = helper.absolutePos(new BlockPos(offset, 200, offset));
        var chunk = new net.minecraft.world.level.ChunkPos(anchor);
        var pos = chunk.getMiddleBlockPosition(anchor.getY());
        // Query real drops only after the remote chunk publishes its entity section.
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunkAt(pos);
        helper.onEachTick(() -> {
            boolean active = level.areEntitiesLoaded(chunk.toLong()) && level.isPositionEntityTicking(pos);
            if (!active && helper.getTick() < 1100) return;
            try {
                require(active, "caster drop fixture must reach entity-ticking status");
                test.run(helper, pos);
            } catch (Exception | AssertionError failure) {
                helper.fail("caster drop check at " + pos + " failed: " + failure);
                return;
            } finally {
                if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterBlocked", timeoutTicks = 1200)
    public static void strandCasterMixedOutputsSkipBlockedProductsAndRespectWaterSteamAndMoldChanges(GameTestHelper helper) {
        withActiveCasterChunk(helper, 2300, MaterialGameTests::checkCasterBlockedOutputs);
    }

    private static void checkCasterBlockedOutputs(GameTestHelper helper, BlockPos pos) {
        var level = helper.getLevel();
        level.setBlock(pos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        var intake = pos.relative(caster.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING), -1).above(2);
        try {
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 648));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 648));
            for (int slot = 1; slot <= 6; slot++) caster.getItems().setStackInSlot(slot, new ItemStack(net.minecraft.world.item.Items.COPPER_INGOT, slot == 6 ? 55 : 64));
            caster.getWaterTank().setFill(3240); caster.getSteamTank().setFill(64000);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getMoltenAmount() == 1296 && caster.getWaterTank().getFill() == 3240, "full steam prevents every material without debit");
            caster.getSteamTank().setFill(0); caster.getWaterTank().setFill(359);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getMoltenAmount() == 1296 && caster.getSteamTank().getFill() == 0, "less than one mold water prevents debit");
            caster.getWaterTank().setFill(3240);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            assertSingle("blocked iron never hides runnable copper", caster.getMoltenMaterials(), Mats.MAT_IRON, 648);
            require(caster.getItems().getStackInSlot(6).getCount() == 64 && caster.getWaterTank().getFill() == 0
                    && caster.getSteamTank().getFill() == 3240, "second product fits exact matching partial slot with exact utilities");
            caster.drainMoltenAsScrap(); for (int slot = 1; slot <= 6; slot++) caster.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(5)); int cost = caster.getInstalledMold().cost();
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, cost * 9));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_TITANIUM, cost * 9));
            caster.getWaterTank().setFill(64000); caster.getSteamTank().setFill(0);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            assertSingle("unsupported old material waits while new mold casts matching titanium", caster.getMoltenMaterials(), Mats.MAT_IRON, cost * 9);
            require(caster.getItems().getStackInSlot(1).getCount() == 9, "mapped blade product quantity preserved");
            caster.removeMold(); require(caster.getCapacity() == 100000, "screwdriver-style removal may keep molten buffer");
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
            caster.getWaterTank().setFill(0);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            require(caster.getMoltenAmount() == 1440, "smaller mold trims only exact excess over doubled display capacity");
            int recovered = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(4)).stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .map(com.hbm.ntm.item.FoundryScrapsItem::getMaterial).filter(java.util.Objects::nonNull).mapToInt(stack -> stack.amount).sum();
            require(recovered == cost * 9 - 1440, "mold shrink recovers all excess through current loot table: recovered="
                    + recovered + " expected=" + (cost * 9 - 1440));
        } finally {
            caster.drainMoltenAsScrap();
            for (int slot = 0; slot < 7; slot++) caster.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(5)).forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterSync")
    public static void strandCasterMixedSaveClientAndActualMenuTransportKeepEveryMaterialAndThirtyTwoBitAmounts(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2400, 200, 2400));
        level.setBlock(pos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        try {
            var saved = caster.saveWithoutMetadata(); var list = Mats.writeList(List.of(
                    new MaterialStack(Mats.MAT_IRON, 70001), new MaterialStack(Mats.MAT_COPPER, 12345)));
            for (var tag : list) ((net.minecraft.nbt.CompoundTag) tag).putLong("t", 12345);
            saved.put("moltenMaterials", list); caster.load(saved);
            require(caster.getMoltenAmount() == 82346 && caster.saveWithoutMetadata().getList("moltenMaterials", 10)
                    .getCompound(0).getLong("t") == 12345, "new multimat save retains all clocks and32bit totals");
            var client = new com.hbm.ntm.blockentity.StrandCasterBlockEntity(pos, caster.getBlockState());
            client.handleUpdateTag(caster.getUpdateTag());
            require(client.getMoltenMaterials().size() == 2 && client.getMoltenAmount() == 82346, "world tracking snapshot carries all molten materials");
            var player = helper.makeMockSurvivalPlayer();
            var menu = new com.hbm.ntm.menu.StrandCasterMenu(75, player.getInventory(), caster);
            var mirror = new com.hbm.ntm.menu.StrandCasterMenu(76, player.getInventory(), client);
            menu.setSynchronizer(new net.minecraft.world.inventory.ContainerSynchronizer() {
                public void sendInitialData(net.minecraft.world.inventory.AbstractContainerMenu ignored,
                        net.minecraft.core.NonNullList<ItemStack> stacks, ItemStack carried, int[] data) {
                    for (int i = 0; i < data.length; i++) mirror.setData(i, (short) data[i]);
                }
                public void sendSlotChange(net.minecraft.world.inventory.AbstractContainerMenu ignored, int index, ItemStack stack) { }
                public void sendCarriedChange(net.minecraft.world.inventory.AbstractContainerMenu ignored, ItemStack stack) { }
                public void sendDataChange(net.minecraft.world.inventory.AbstractContainerMenu ignored, int index, int value) { mirror.setData(index, (short) value); }
            });
            menu.broadcastFullState();
            require(mirror.getMoltenMaterials().size() == 2 && mirror.getMoltenMaterials().stream().mapToInt(stack -> stack.amount).sum() == 82346
                    && mirror.getMoltenPixels() == 65 && mirror.getMoltenTooltip(false).size() == 3, "actual signed-short data transport reconstructs all layers and doubled capacity");
            var escaped = caster.getMoltenMaterials(); escaped.get(0).amount = 1;
            var tag = caster.getClientSyncTag(); tag.getList("moltenMaterials", 10).clear();
            require(caster.getMoltenAmount() == 82346 && caster.getMoltenMaterials().get(0).amount == 70001, "mutable snapshots do not leak into inventory");
            caster.drainMoltenAsScrap(); menu.broadcastChanges(); require(mirror.getMoltenMaterials().isEmpty(), "open menu clears every material on drain");
            var old = caster.saveWithoutMetadata(); old.remove("moltenMaterials"); old.putInt("type", Mats.MAT_GOLD.id); old.putInt("amount", 720); old.putLong("t", 42);
            caster.load(old); require(caster.getMoltenAmount() == 720 && caster.getMoltenMaterialId() == Mats.MAT_GOLD.id
                    && caster.saveWithoutMetadata().getList("moltenMaterials", 10).getCompound(0).getLong("t") == 42, "current-port prior single-type saves migrate without material loss");
        } finally { caster.drainMoltenAsScrap(); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterFairness")
    public static void strandCasterAllMoldsDoubleTheirIntakeAndWaterLimitedMaterialsTakeTurns(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2600, 200, 2600));
        level.setBlock(pos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        var intake = pos.relative(caster.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING), -1).above(2);
        try {
            for (var mold : com.hbm.ntm.item.FoundryMoldItem.molds()) {
                caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackFor(mold));
                require(caster.getCapacity() == mold.cost() * 20, "each published mold has double display capacity id=" + mold.id());
                caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, mold.cost() * 9));
                var rest = caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, mold.cost() * 10));
                require(rest != null && rest.amount == mold.cost() && caster.getMoltenAmount() == mold.cost() * 18,
                        "each published mold has shared doubled18-mold intake and exact remainder id=" + mold.id());
                var rejected = new MaterialStack(Mats.MAT_GOLD, 1);
                require(caster.flow(level, intake, Direction.UP, rejected) == rejected
                        && !caster.canAcceptPartialPour(level, intake.below(), Vec3.ZERO, Direction.UP, rejected)
                        && !caster.canAcceptPartialPour(level, intake, Vec3.ZERO, Direction.DOWN, rejected), "invalid side/port/flow never consumes material");
                caster.drainMoltenAsScrap();
            }
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 648));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 648));
            caster.getWaterTank().setFill(3240);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            assertSingle("first limited water batch leaves copper ready", caster.getMoltenMaterials(), Mats.MAT_COPPER, 648);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 648));
            caster.getWaterTank().setFill(3240);
            com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            assertSingle("round-robin prioritizes old copper over continuously replenished iron", caster.getMoltenMaterials(), Mats.MAT_IRON, 648);
            require(caster.getItems().getStackInSlot(1).getCount() == 9 && caster.getItems().getStackInSlot(2).getCount() == 9,
                    "both materials receive bounded-resource output opportunities");
        } finally {
            caster.drainMoltenAsScrap(); for (int slot = 0; slot < 7; slot++) caster.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterLoot", timeoutTicks = 1200)
    public static void strandCasterShovelAndRemovalRecoverEveryMaterialThroughCurrentLootTables(GameTestHelper helper) {
        withActiveCasterChunk(helper, 2500, MaterialGameTests::checkCasterShovelAndRemoval);
    }

    private static void checkCasterShovelAndRemoval(GameTestHelper helper, BlockPos pos) throws Exception {
        var level = helper.getLevel();
        var block = ModBlocks.MACHINE_STRAND_CASTER.get(); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(value -> java.util.Map.class.isAssignableFrom(value.getType()) && value.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();
        field.setAccessible(true); Object original = field.get(manager);
        var player = helper.makeMockSurvivalPlayer();
        try {
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
            var intake = pos.relative(caster.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING), -1).above(2);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 500));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 700));
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SHOVEL));
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            block.use(caster.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            int recovered = 0;
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                var stack = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(player.getInventory().getItem(slot));
                if (stack != null) recovered += stack.amount;
            }
            require(recovered == 1200 && caster.getMoltenAmount() == 0 && caster.drainMoltenAsScrap().isEmpty(), "real shovel gives both materials exactly once");
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_GOLD, 111));
            @SuppressWarnings("unchecked")
            var tables = new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) original);
            tables.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                    new ResourceLocation(HbmNtm.MOD_ID, "blocks/machine_strand_caster_scrap")), net.minecraft.world.level.storage.loot.LootTable.EMPTY);
            field.set(manager, java.util.Map.copyOf(tables));
            require(caster.drainMoltenAsScrap().isEmpty() && caster.getMoltenAmount() == 0, "current empty table controls recovery without Java fallback");
            field.set(manager, original);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 321));
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 654));
            caster.getItems().setStackInSlot(1, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 5));
            level.removeBlock(pos, false);
            int scrap = 0, product = 0, molds = 0;
            for (var entity : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(5))) {
                var stack = entity.getItem(); var material = com.hbm.ntm.item.FoundryScrapsItem.getMaterial(stack);
                if (material != null) scrap += material.amount;
                if (stack.is(net.minecraft.world.item.Items.IRON_INGOT)) product += stack.getCount();
                if (com.hbm.ntm.item.FoundryMoldItem.isMold(stack)) molds += stack.getCount();
            }
            require(scrap == 975 && product == 5 && molds == 1, "actual block removal recovers mixed molten, products and mold once");
        } finally {
            field.set(manager, original); if (!caster.isRemoved()) caster.drainMoltenAsScrap();
            level.removeBlock(pos, false); level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(5)).forEach(net.minecraft.world.entity.Entity::discard);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterNatural", timeoutTicks = 2400)
    public static void strandCasterMixedBufferSurvivesNaturalChunkUnloadAndCastsAfterReload(GameTestHelper helper) {
        var level = helper.getLevel(); var base = helper.absolutePos(new BlockPos(38000, 200, 38000));
        var pos = new BlockPos((base.getX() & ~15) + 8, base.getY(), (base.getZ() & ~15) + 8);
        var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true);
        var originalChunk = level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var original = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        original.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
        var intake = pos.relative(original.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING), -1).above(2);
        original.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 648));
        original.pour(level, intake, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 648));
        original.getItems().setStackInSlot(6, new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 3));
        original.getSteamTank().setFill(1000); int[] phase = {0}; boolean[] unloaded = {false};
        java.util.function.Consumer<net.minecraftforge.event.level.ChunkEvent.Unload> listener = event -> {
            if (event.getChunk() == originalChunk) unloaded[0] = true;
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    if (!unloaded[0] || level.getChunkSource().hasChunk(chunk.x, chunk.z)) return;
                    net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
                    level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phase[0] = 2; return;
                }
                if (!level.areEntitiesLoaded(chunk.toLong())) return;
                var fresh = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
                if (phase[0] == 2) {
                    require(fresh != original && fresh.getMoltenAmount() == 1296 && fresh.getMoltenMaterials().size() == 2
                            && fresh.getInstalledMold().id() == 2 && fresh.getSteamTank().getFill() == 1000
                            && fresh.getItems().getStackInSlot(6).getCount() == 3, "fresh disk instance restores every material, utilities, mold and product");
                    fresh.getWaterTank().setFill(6480); phase[0] = 3; return;
                }
                if (phase[0] == 3) {
                    if (fresh.getMoltenAmount() != 0) return;
                    require(fresh.getItems().getStackInSlot(1).getCount() == 9 && fresh.getItems().getStackInSlot(2).getCount() == 9
                            && fresh.getWaterTank().getFill() == 0 && fresh.getSteamTank().getFill() == 7480,
                            "naturally restored machine casts both batches and exact remaining fluids");
                    for (int slot = 0; slot < 7; slot++) fresh.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                    level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 4; helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener); level.setChunkForced(chunk.x, chunk.z, false);
                helper.fail("strand caster reload phase=" + phase[0] + " " + failure.getMessage());
            }
        });
        helper.runAfterDelay(2350, () -> {
            if (phase[0] != 4) {
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener); level.setChunkForced(chunk.x, chunk.z, false);
                helper.fail("strand caster natural lifecycle timeout phase=" + phase[0]);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterPerformance", timeoutTicks = 1200)
    public static void strandCasterMeasuresRepeatedIntakeAndBlockedTickCosts(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2100, 200, 2100));
        level.setBlock(pos, ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var caster = (com.hbm.ntm.blockentity.StrandCasterBlockEntity) level.getBlockEntity(pos);
        try {
            caster.setMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2));
            var facing = caster.getBlockState().getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING);
            var intake = pos.relative(facing, -1).above(2); var offer = new MaterialStack(Mats.MAT_IRON, 72);
            caster.pour(level, intake, Vec3.ZERO, Direction.UP, offer);
            var bean = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
            long thread = Thread.currentThread().getId(); int checksum = 0;
            for (int i = 0; i < 2000; i++) {
                caster.canAcceptPartialPour(level, intake, Vec3.ZERO, Direction.UP, offer);
                com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            }
            long bytes = bean.getThreadAllocatedBytes(thread), start = System.nanoTime();
            for (int i = 0; i < 10000; i++) if (caster.canAcceptPartialPour(level, intake, Vec3.ZERO, Direction.UP, offer)) checksum++;
            long intakeNanos = System.nanoTime() - start, intakeBytes = bean.getThreadAllocatedBytes(thread) - bytes;
            bytes = bean.getThreadAllocatedBytes(thread); start = System.nanoTime();
            for (int i = 0; i < 10000; i++) com.hbm.ntm.blockentity.StrandCasterBlockEntity.serverTick(level, pos, caster.getBlockState(), caster);
            long tickNanos = System.nanoTime() - start, tickBytes = bean.getThreadAllocatedBytes(thread) - bytes;
            require(checksum == 10000 && caster.getMoltenAmount() == 72 && caster.getItems().getStackInSlot(1).isEmpty(),
                    "blocked caster conserves material throughout performance measurement");
            HbmNtm.LOGGER.info("strand_caster performance intake_ns={} intake_bytes={} tick_ns={} tick_bytes={} checksum={}",
                    intakeNanos, intakeBytes, tickNanos, tickBytes, checksum);
        } finally { caster.getItems().setStackInSlot(0, ItemStack.EMPTY); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryTankPerformance", timeoutTicks = 1200)
    public static void foundryTankLargePoolsKeepSnapshotsIndependentAndMeasureReadCosts(GameTestHelper helper) {
        var level = helper.getLevel();
        var allocation = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long thread = Thread.currentThread().getId();
        for (int width : new int[] {4, 8, 16}) {
            var origin = helper.absolutePos(new BlockPos(1000 + width * 32, 180, 1000));
            var cells = new java.util.ArrayList<FoundryTankBlockEntity>();
            for (int y = 0; y < 4; y++) for (int z = 0; z < width; z++) for (int x = 0; x < width; x++) {
                var pos = origin.offset(x, y, z);
                level.setBlock(pos, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                cells.add((FoundryTankBlockEntity) level.getBlockEntity(pos));
            }
            var pool = cells.get(0); int count = cells.size(); int expected = count * 1044;
            try {
                pool.pour(level, origin, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, count * 648));
                pool.pour(level, origin, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, count * 324));
                pool.pour(level, origin, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_CARBON, count * 72));
                require(pool.getPoolSize() == count && pool.getAmount() == expected, "large irregular inventory total");
                // Warm up both the gameplay reads and vanilla chunk-tracking update tags.
                for (int i = 0; i < 2000; i++) { var cell = cells.get(i % count); cell.getAmount(); cell.getRenderAmount(); cell.getMoltenColor(); }
                for (var cell : cells) cell.getUpdateTag();
                long bytes = allocation.getThreadAllocatedBytes(thread), start = System.nanoTime(), checksum = 0;
                for (int i = 0; i < 10000; i++) {
                    var cell = cells.get(i % count);
                    checksum += cell.getAmount() + cell.getRenderAmount() + cell.getMoltenColor();
                }
                long readNanos = System.nanoTime() - start, readBytes = allocation.getThreadAllocatedBytes(thread) - bytes;
                bytes = allocation.getThreadAllocatedBytes(thread); start = System.nanoTime(); long persisted = 0;
                for (var cell : cells) {
                    var tag = cell.getUpdateTag();
                    persisted += Mats.readList(tag.getList("reservoirMaterials", 10)).stream().mapToInt(stack -> stack.amount).sum();
                    require(tag.getInt("poolSize") == count && Mats.readList(tag.getList("poolView", 10))
                            .stream().mapToInt(stack -> stack.amount).sum() == expected, "every cell snapshot exposes whole inventory");
                }
                long snapshotNanos = System.nanoTime() - start, snapshotBytes = allocation.getThreadAllocatedBytes(thread) - bytes;
                require(persisted == expected && checksum != 0, "all local persisted shares conserve aggregate");
                var escaped = pool.getMaterials(); escaped.get(0).amount = 0;
                var tag = pool.getUpdateTag(); tag.getList("poolView", 10).getCompound(0).putInt("amount", 0);
                require(pool.getAmount() == expected && pool.getMaterials().get(0).amount > 0
                        && Mats.readList(pool.getUpdateTag().getList("poolView", 10)).stream().mapToInt(stack -> stack.amount).sum() == expected,
                        "mutable public stack and NBT snapshots cannot corrupt shared inventory");
                HbmNtm.LOGGER.info("foundry_tank performance cells={} reads_ns={} reads_bytes={} snapshots_ns={} snapshots_bytes={} checksum={}",
                        count, readNanos, readBytes, snapshotNanos, snapshotBytes, checksum);
            } finally {
                pool.clearMaterial();
                for (var cell : cells) level.removeBlock(cell.getBlockPos(), false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryTankCache")
    public static void foundryTankCachesTrackLocalWritesTopologyMenusAndNewBoundaryOutlets(GameTestHelper helper) {
        var level = helper.getLevel(); var origin = helper.absolutePos(new BlockPos(920, 200, 920));
        long oldTime = level.getGameTime();
        class CountedTank extends FoundryTankBlockEntity {
            int writes;
            CountedTank(BlockPos pos) { super(pos, ModBlocks.FOUNDRY_TANK.get().defaultBlockState()); }
            @Override public void setChanged() { writes++; super.setChanged(); }
        }
        var cells = new java.util.ArrayList<CountedTank>();
        for (int i = 0; i < 3; i++) {
            var pos = origin.east(i); level.setBlock(pos, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            var tank = new CountedTank(pos); level.setBlockEntity(tank); tank.onLoad(); cells.add(tank);
        }
        var first = cells.get(0); var remote = cells.get(2); var outletPos = origin.east(3); var moldPos = outletPos.below(2);
        try {
            var reservoir = first.reservoir(); var player = helper.makeMockSurvivalPlayer();
            var menu = new com.hbm.ntm.menu.FoundryTankMenu(73, player.getInventory(), remote);
            for (var cell : cells) cell.writes = 0;
            remote.pour(level, remote.getBlockPos(), Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 72));
            require(first.writes == 1 && cells.get(1).writes == 0 && remote.writes == 0,
                    "one-cell insertion dirties only the actual persisted owner");
            long revision = reservoir.revision();
            require(first.pour(level, origin, Vec3.ZERO, Direction.DOWN, new MaterialStack(Mats.MAT_COPPER, 72)).amount == 72
                    && reservoir.revision() == revision, "rejected operation does not invalidate inventory snapshot");
            menu.broadcastChanges(); assertSingle("existing menu sees inserted material", menu.getMaterials(), Mats.MAT_IRON, 72);
            var tankBlock = ModBlocks.FOUNDRY_TANK.get();
            tankBlock.neighborChanged(first.getBlockState(), level, origin, net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK,
                    origin.north(), false);
            require(first.reservoir() == reservoir, "unrelated redstone neighbor updates keep valid topology");
            level.setBlock(moldPos, ModBlocks.FOUNDRY_MOLD.get().defaultBlockState(), Block.UPDATE_ALL);
            var cast = (FoundryCastingBlockEntity) level.getBlockEntity(moldPos);
            require(cast.installMold(com.hbm.ntm.item.FoundryMoldItem.stackForId(2)), "boundary receiver installed");
            // UPDATE_CLIENTS intentionally sends no neighbor notification: boundary discovery
            // must still read the current outlet block, rather than caching its presence.
            level.setBlock(outletPos, ModBlocks.FOUNDRY_OUTLET.get().defaultBlockState()
                    .setValue(FoundryOutletBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
            require(first.reservoir() == reservoir, "outlet addition preserves cached tank membership");
            for (var cell : cells) cell.writes = 0;
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(4000);
            FoundryTankBlockEntity.serverTick(level, origin, first.getBlockState(), first);
            require(cast.getAmount() == 72 && first.getAmount() == 0 && first.writes == 1
                    && cells.get(1).writes == 0 && remote.writes == 0, "new boundary outlet drains remote share and dirties only owner");
            menu.broadcastChanges(); require(menu.getMaterials().isEmpty(), "existing menu clears output material on new version");
            level.removeBlock(outletPos, false); cast.clearMaterial(); cast.removeMold();
            remote.pour(level, remote.getBlockPos(), Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_COPPER, 3000));
            int before = first.getAmount();
            var drops = first.drainLocalScrapDrops();
            require(!drops.isEmpty() && remote.getAmount() == before - FoundryTankBlockEntity.CELL_CAPACITY,
                    "local recovery updates aggregate immediately without invalidating topology");
            first.pour(level, origin, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_GOLD, 100));
            require(first.saveWithoutMetadata().getList("reservoirMaterials", 10).size() == 1,
                    "insertion cursor reuses newly freed first owner");
            level.removeBlock(cells.get(1).getBlockPos(), false); menu.broadcastChanges();
            require(menu.capacity() == FoundryTankBlockEntity.CELL_CAPACITY && menu.getMaterials().isEmpty()
                    && first.getAmount() == 100, "existing menu follows split topology even when contents revision matches");
            level.setBlock(cells.get(1).getBlockPos(), ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            menu.broadcastChanges(); require(menu.capacity() == FoundryTankBlockEntity.CELL_CAPACITY * 3
                    && menu.getMaterials().size() == 1, "existing menu follows rejoined inventory");
        } finally {
            for (var cell : cells) if (!cell.isRemoved()) cell.clearMaterial();
            for (var cell : cells) level.removeBlock(cell.getBlockPos(), false);
            level.removeBlock(outletPos, false); level.removeBlock(moldPos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(6))
                    .forEach(net.minecraft.world.entity.Entity::discard);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "foundryTankConservation")
    public static void foundryTankCachedInventoryMatchesIndependentSharesAcrossMixedOperationsAndSelfPour(GameTestHelper helper) {
        var level = helper.getLevel(); var origin = helper.absolutePos(new BlockPos(960, 200, 960));
        var positions = List.of(origin, origin.below(), origin.below(2), origin.east().below(2));
        var cells = new java.util.ArrayList<FoundryTankBlockEntity>();
        for (var pos : positions) {
            level.setBlock(pos, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
            cells.add((FoundryTankBlockEntity) level.getBlockEntity(pos));
        }
        var reference = new java.util.TreeMap<Integer, Integer>(); var random = new java.util.Random(78319);
        var materials = List.of(Mats.MAT_IRON, Mats.MAT_COPPER, Mats.MAT_CARBON, Mats.MAT_GOLD);
        long oldTime = level.getGameTime(); var outletPos = origin.east();
        try {
            var pool = cells.get(0);
            for (int step = 0; step < 256; step++) {
                var target = cells.get(random.nextInt(cells.size())); int action = random.nextInt(8);
                if (action < 5) {
                    var material = materials.get(random.nextInt(materials.size())); int offered = 1 + random.nextInt(5000);
                    int total = reference.values().stream().mapToInt(Integer::intValue).sum();
                    int accepted = Math.min(offered, cells.size() * FoundryTankBlockEntity.CELL_CAPACITY - total);
                    var remainder = target.pour(level, target.getBlockPos(), Vec3.ZERO, Direction.UP, new MaterialStack(material, offered));
                    require((remainder == null ? 0 : remainder.amount) == offered - accepted, "independent oracle capacity/remainder step=" + step);
                    if (accepted > 0) reference.merge(material.id, accepted, Integer::sum);
                } else if (action == 5) {
                    var local = Mats.readList(target.saveWithoutMetadata().getList("reservoirMaterials", 10));
                    target.drainLocalScrapDrops();
                    for (var stack : local) {
                        int remaining = reference.get(stack.material.id) - stack.amount;
                        if (remaining == 0) reference.remove(stack.material.id); else reference.put(stack.material.id, remaining);
                    }
                } else if (action == 6) {
                    target.load(target.saveWithoutMetadata());
                } else {
                    var tag = target.getUpdateTag(); tag.getList("poolView", 10).clear();
                    if (step % 17 == 0) { pool.clearMaterial(); reference.clear(); }
                }
                var persisted = new java.util.TreeMap<Integer, Integer>();
                for (var cell : cells) for (var stack : Mats.readList(cell.saveWithoutMetadata().getList("reservoirMaterials", 10)))
                    persisted.merge(stack.material.id, stack.amount, Integer::sum);
                require(persisted.equals(reference), "independent physical shares match operation ledger step=" + step);
                int total = reference.values().stream().mapToInt(Integer::intValue).sum();
                for (var cell : cells) {
                    var actual = new java.util.TreeMap<Integer, Integer>();
                    for (var stack : cell.getMaterials()) actual.put(stack.material.id, stack.amount);
                    long below = cells.stream().filter(other -> other.getBlockPos().getY() < cell.getBlockPos().getY()).count();
                    long layer = cells.stream().filter(other -> other.getBlockPos().getY() == cell.getBlockPos().getY()).count();
                    int height = (int) Math.min(FoundryTankBlockEntity.CELL_CAPACITY,
                            Math.max(0L, total - below * FoundryTankBlockEntity.CELL_CAPACITY) / layer);
                    require(actual.equals(reference) && cell.getAmount() == total && cell.getRenderAmount() == height,
                            "cached aggregate and vertical liquid level match independent oracle step=" + step);
                }
            }
            pool.clearMaterial();
            pool.pour(level, origin, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_IRON, 3000));
            pool.pour(level, origin, Vec3.ZERO, Direction.UP, new MaterialStack(Mats.MAT_CARBON, 1000));
            level.setBlock(outletPos, ModBlocks.FOUNDRY_OUTLET.get().defaultBlockState()
                    .setValue(FoundryOutletBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
            for (int tick = 0; tick < 4; tick++) {
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(5000 + tick * 5);
                FoundryTankBlockEntity.serverTick(level, origin, pool.getBlockState(), pool);
                require(pool.getAmount() == 4000 && pool.getMaterials().stream().filter(stack -> stack.material == Mats.MAT_CARBON)
                        .mapToInt(stack -> stack.amount).sum() == 1000, "outlet pouring into its own connected pool preserves all cached material");
            }
        } finally {
            cells.get(0).clearMaterial(); level.removeBlock(outletPos, false);
            for (var pos : positions) level.removeBlock(pos, false);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime);
        }
        helper.succeed();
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
                require(height >= previous && height <= 79 && 93 - height >= 14, "every material segment remains inside green frame y14..92");
                previous = height;
            }
            require(com.hbm.ntm.menu.FoundryTankLayout.height(Long.MAX_VALUE / 100, 1) == 79, "overfull GUI snapshot clamps to interior height");
            require(com.hbm.ntm.menu.FoundryTankLayout.X == 71 && com.hbm.ntm.menu.FoundryTankLayout.Y == 14
                    && com.hbm.ntm.menu.FoundryTankLayout.WIDTH == 34, "x71..104/y14..92 excludes the centered green border");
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleCollision")
    public static void crucibleCollisionSurvivesMissingClientBlockEntities(GameTestHelper helper) {
        var level = helper.getLevel();
        var anchor = helper.absolutePos(new BlockPos(194000, 200, 194000)).atY(200);
        var corePos = new BlockPos((anchor.getX() & ~15) + 15, 200, (anchor.getZ() & ~15) + 15);
        var block = (com.hbm.ntm.block.CrucibleBlock) ModBlocks.MACHINE_CRUCIBLE.get();
        for (var facing : Direction.Plane.HORIZONTAL) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(corePos.offset(x, 0, z));
            var coreState = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
            level.setBlock(corePos, coreState, 3);
            var layout = block.getMultiblockLayout(coreState, level, corePos);
            require(com.hbm.ntm.multiblock.MultiblockHelper.ensureCoreLayoutComplete(level, corePos), "place crucible cells");
            var source = block.definition().collisionShape(coreState);
            // A client may receive block states before any proxy NBT, or have only one of the chunks.
            var statesOnly = new net.minecraft.world.level.BlockGetter() {
                public net.minecraft.world.level.block.entity.BlockEntity getBlockEntity(BlockPos pos) { return null; }
                public net.minecraft.world.level.block.state.BlockState getBlockState(BlockPos pos) {
                    return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
                }
                public net.minecraft.world.level.material.FluidState getFluidState(BlockPos pos) {
                    return getBlockState(pos).getFluidState();
                }
                public int getHeight() { return level.getHeight(); }
                public int getMinBuildHeight() { return level.getMinBuildHeight(); }
            };
            var upper = corePos.above();
            require(!ModBlocks.DUMMY_BLOCK.get().defaultBlockState().getCollisionShape(statesOnly, upper).isEmpty(),
                    "negative control: the old unsynced generic carrier seals the center");
            require(level.getBlockState(upper).getCollisionShape(statesOnly, upper).isEmpty(),
                    "unsynced upper center must stay open, facing=" + facing);
            var rebuilt = net.minecraft.world.phys.shapes.Shapes.empty();
            for (var offset : layout.offsets()) {
                var pos = corePos.offset(offset);
                var state = level.getBlockState(pos);
                require(net.minecraft.nbt.NbtUtils.readBlockState(
                        level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                        net.minecraft.nbt.NbtUtils.writeBlockState(state)) == state,
                        "saved/reloaded block state preserves local collision");
                require(Block.BLOCK_STATE_REGISTRY.byId(Block.BLOCK_STATE_REGISTRY.getId(state)) == state,
                        "chunk packet state ID preserves local collision");
                var expected = net.minecraft.world.phys.shapes.Shapes.joinUnoptimized(source.move(
                        -offset.getX(), -offset.getY(), -offset.getZ()), net.minecraft.world.phys.shapes.Shapes.block(),
                        net.minecraft.world.phys.shapes.BooleanOp.AND);
                var actual = state.getCollisionShape(statesOnly, pos);
                require(!net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(expected, actual,
                        net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), "exact local source cell " + offset);
                rebuilt = net.minecraft.world.phys.shapes.Shapes.or(rebuilt,
                        actual.move(offset.getX(), offset.getY(), offset.getZ()));
            }
            require(!net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(source, rebuilt,
                    net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME), "all five source boxes preserved");
            com.hbm.ntm.multiblock.MultiblockHelper.removeLayout(level, corePos, layout);
            level.removeBlock(corePos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "crucibleCollision")
    public static void crucibleCollisionUpgradesExistingCellsAndKeepsRimAndBowlMovement(GameTestHelper helper) {
        var level = helper.getLevel();
        var corePos = helper.absolutePos(new BlockPos(196000, 200, 196000)).atY(200);
        var block = (com.hbm.ntm.block.CrucibleBlock) ModBlocks.MACHINE_CRUCIBLE.get();
        for (var facing : Direction.Plane.HORIZONTAL) {
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(corePos.offset(x, 0, z));
            var coreState = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
            level.setBlock(corePos, coreState, 3);
            var layout = block.getMultiblockLayout(coreState, level, corePos);
            require(com.hbm.ntm.multiblock.MultiblockHelper.ensureCoreLayoutComplete(level, corePos), "place cells");
            var proxies = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.entity.BlockEntity>();
            var tags = new java.util.HashMap<BlockPos, net.minecraft.nbt.CompoundTag>();
            for (var offset : layout.offsets()) {
                if (offset.equals(BlockPos.ZERO)) continue;
                var pos = corePos.offset(offset);
                var proxy = level.getBlockEntity(pos);
                proxies.put(pos, proxy);
                tags.put(pos, proxy.saveWithoutMetadata());
                // Reproduce an existing modern save before collision state was introduced.
                level.setBlock(pos, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), 2);
            }
            com.hbm.ntm.blockentity.CrucibleBlockEntity.serverTick(level, corePos, coreState,
                    (com.hbm.ntm.blockentity.CrucibleBlockEntity) level.getBlockEntity(corePos));
            for (var pos : proxies.keySet()) {
                require(level.getBlockState(pos).getValue(com.hbm.ntm.multiblock.DummyBlock.CRUCIBLE_PART) != 0,
                        "real ticker upgrades existing cells");
                require(level.getBlockEntity(pos) == proxies.get(pos), "upgrade preserves proxy identity");
                require(tags.get(pos).equals(level.getBlockEntity(pos).saveWithoutMetadata()), "upgrade preserves NBT");
            }
            for (double x : new double[] {0.5D, -0.625D, 1.625D}) {
                var entity = new net.minecraft.world.entity.decoration.ArmorStand(level,
                        corePos.getX() + x, corePos.getY() + 3.0D, corePos.getZ() + 0.5D);
                entity.move(net.minecraft.world.entity.MoverType.SELF, new net.minecraft.world.phys.Vec3(0, -4, 0));
                double expectedY = corePos.getY() + (x == 0.5D ? 0.5D : 1.5D);
                require(Math.abs(entity.getY() - expectedY) < 1.0E-7,
                        "actual entity movement lands on " + (x == 0.5D ? "bowl floor" : "rim") + ", facing=" + facing);
            }
            require(ModBlocks.DUMMY_BLOCK.get().defaultBlockState().getCollisionShape(
                    net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
                    == net.minecraft.world.phys.shapes.Shapes.block(), "ordinary unlinked dummy remains full");
            com.hbm.ntm.multiblock.MultiblockHelper.removeLayout(level, corePos, layout);
            level.removeBlock(corePos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "multiblockCollisionAudit", timeoutTicks = 1200)
    public static void staticCollisionCellsMatchOnFirstPlacementAndRepair(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(198000, 200, 198000)).atY(200);
        for (var entry : List.of(ModBlocks.MACHINE_CRUCIBLE, ModBlocks.MACHINE_CENTRIFUGE,
                ModBlocks.MACHINE_GASCENT, ModBlocks.MACHINE_ORE_SLOPPER, ModBlocks.MACHINE_SAWMILL,
                ModBlocks.MACHINE_GASFLARE)) {
            var block = (com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock) entry.get();
            for (var facing : Direction.Plane.HORIZONTAL) {
                var state = block.defaultBlockState().setValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING, facing);
                var layout = block.getMultiblockLayout(state, level, pos);
                for (var offset : layout.offsets()) level.getChunkAt(pos.offset(offset));
                level.setBlock(pos, state, Block.UPDATE_ALL);
                block.completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
                require(MultiblockHelper.findCoreLayoutProblems(level, pos).isEmpty(), "first fill " + state);
                var offset = layout.offsets().get(layout.offsets().size() - 1);
                var cell = pos.offset(offset);
                var expected = block.getMultiblockDummyState(state, offset);
                var proxy = (com.hbm.ntm.blockentity.MultiblockDummyBlockEntity) level.getBlockEntity(cell);
                var tag = proxy.saveWithoutMetadata();
                level.setBlock(cell, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                require(!MultiblockHelper.isCoreLayoutComplete(level, pos)
                        && MultiblockHelper.findCoreLayoutProblems(level, pos).size() == 1, "missing profile " + state);
                require(MultiblockHelper.repairCoreLayout(level, pos) && level.getBlockState(cell) == expected,
                        "repair exact state " + state);
                level.setBlock(cell, ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                MultiblockHelper.restoreLoadedCollision(proxy);
                require(level.getBlockState(cell) == expected && level.getBlockEntity(cell) == proxy
                        && tag.equals(proxy.saveWithoutMetadata()), "restore in place " + state);
                MultiblockHelper.removeLayout(level, pos, layout);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "multiblockCollisionAudit", timeoutTicks = 1200)
    public static void sourceBackedMultiblockCollisionPalette(GameTestHelper helper) throws Exception {
        var shapes = new java.util.TreeMap<String, com.google.gson.JsonArray>();
        var owners = new java.util.TreeMap<String, Integer>();
        for (var block : net.minecraftforge.registries.ForgeRegistries.BLOCKS) {
            if (!(block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core)
                    || block instanceof com.hbm.ntm.block.GenericDoorBlock
                    || block instanceof com.hbm.ntm.block.CargoElevatorBlock) continue;
            int cells = 0;
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (!core.usesLocalDummyCollisionShape(state, net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) continue;
                var layout = core.getMultiblockLayout(state, net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (layout == null) continue;
                for (var offset : layout.offsets()) {
                    var nativeState = core.getMultiblockDummyState(state, offset);
                    if (!(nativeState.getBlock() instanceof com.hbm.ntm.multiblock.DummyBlock)
                            || nativeState.getBlock() instanceof com.hbm.ntm.multiblock.LegacyIndependentDummyBlock) continue;
                    var shape = core.getMultiblockDummyCollisionShape(state, net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                            BlockPos.ZERO, offset, net.minecraft.world.phys.shapes.CollisionContext.empty());
                    if (core.usesForwardedDummyCollisionShape(state, net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
                        shape = net.minecraft.world.phys.shapes.Shapes.joinUnoptimized(shape,
                                net.minecraft.world.phys.shapes.Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.AND);
                    }
                    if (!offset.equals(BlockPos.ZERO)
                            && block instanceof com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock visible
                            && visible.definition().hasCollisionShapeFactory()) {
                        require(nativeState.getValue(DummyBlock.LEGACY_COLLISION_PROFILE) != 0,
                                "missing static collision state at " + state + " " + offset);
                        var actual = nativeState.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, offset);
                        require(!net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(shape, actual,
                                net.minecraft.world.phys.shapes.BooleanOp.NOT_SAME),
                                "collision without proxy NBT differs at " + state + " " + offset);
                    }
                    var boxes = new com.google.gson.JsonArray();
                    var boxStrings = new java.util.TreeMap<String, com.google.gson.JsonArray>();
                    for (var box : shape.optimize().toAabbs()) {
                        var coords = new com.google.gson.JsonArray();
                        for (double coord : new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ}) coords.add(coord == 0D ? 0D : coord);
                        boxStrings.put(coords.toString(), coords);
                    }
                    boxStrings.values().forEach(boxes::add);
                    shapes.put(boxes.toString(), boxes);
                    cells++;
                }
            }
            if (cells > 0) owners.put(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block).toString(), cells);
        }
        var output = new com.google.gson.JsonObject();
        var array = new com.google.gson.JsonArray(); shapes.values().forEach(array::add);
        output.add("shapes", array); output.add("owners", new com.google.gson.Gson().toJsonTree(owners));
        java.nio.file.Files.writeString(java.nio.file.Path.of("collision-source-audit.json"),
                new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(output));
        helper.succeed();
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }

    private static void assertSingle(String subject, List<MaterialStack> stacks, NTMMaterial expectedMaterial, int expectedAmount) {
        if (stacks.size() != 1 || stacks.get(0).material != expectedMaterial || stacks.get(0).amount != expectedAmount) {
            throw new AssertionError(subject + " expected " + expectedMaterial.names[0] + " x" + expectedAmount + " but got " + stacks);
        }
    }
}
