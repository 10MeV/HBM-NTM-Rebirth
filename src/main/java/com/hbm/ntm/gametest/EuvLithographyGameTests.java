package com.hbm.ntm.gametest;

import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.EuvLithographyBlock;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidProvider;
import com.hbm.ntm.fluid.HbmFluidReceiver;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EuvLithographyGameTests {
    @GameTest(template = "empty", batch = "euvFluidRouting", timeoutTicks = 200)
    public static void euvCustomOutputAndOlderLargeBuffersKeepTheirContents(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(30, 150, 30));
        var state = ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState();
        var recipe = GenericMachineRecipe.Machine.EUV_LITHOGRAPHY.serializer().fromJson(
                new ResourceLocation(HbmNtm.MOD_ID, "test/euv_brine"), JsonParser.parseString("""
                {"internal_name":"euv_brine","duration":2,"power":10,"ultrapure_water_per_tick":10,
                 "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"},"count":1}],
                 "output_fluids":[{"fluid":"BRINE","amount":15}],
                 "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                """).getAsJsonObject());
        var original = List.copyOf(level.getRecipeManager().getRecipes());
        long before = level.getGameTime();
        try {
            level.getChunkAt(pos);
            level.setBlock(pos, state, 2);
            var machine = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
            var water = machine.getAllTanks().get(0);
            var right = machine.getAllTanks().get(1);
            int capacity = water.getMaxFill();
            var saved = machine.saveWithoutMetadata();
            saved.putInt("Tank0_max", capacity + 101);
            saved.putInt("Tank0", capacity + 5);
            machine.load(saved);
            machine.onLoad();
            check(water.getFill() == capacity + 5 && machine.getDemand(HbmFluids.ULTRAPURE_WATER, 0) == 0,
                    "lower configuration cannot erase old liquid or advertise excess space");
            var adapter = machine.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElseThrow(AssertionError::new);
            level.getRecipeManager().replaceRecipes(List.of(recipe));
            select(machine, recipe.getInternalName());
            machine.inventory().setStackInSlot(0, new ItemStack(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(HbmNtm.MOD_ID, "light_source_duv"))));
            machine.inventory().setStackInSlot(2, new ItemStack(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(HbmNtm.MOD_ID, "silicon_wafer"))));
            machine.setPower(1000);
            for (int step = 0; step < 2; step++) {
                check(right.getTankType() == HbmFluids.BRINE && right.isEmpty() && machine.getDemand(HbmFluids.BRINE, 0) == 0
                                && !machine.transferFluidReport(HbmFluids.BRINE, 0, 1).moved()
                                && adapter.fill(HbmFluidForgeMappings.toForge(HbmFluids.BRINE, 10), FluidAction.EXECUTE) == 0,
                        "a custom fluid product is never a pipe inlet");
                tick(machine, 1);
                if (step == 0) {
                    check(machine.hasRecipeCycle(), "start with one continuous supply and one batch output");
                    level.getRecipeManager().replaceRecipes(original);
                    machine.load(machine.saveWithoutMetadata());
                }
            }
            check(!machine.hasRecipeCycle() && right.getFill() == 15 && right.getTankType() == HbmFluids.BRINE
                    && water.getFill() == capacity - 15, "paid process keeps its declared output after data pack replacement");
            select(machine, "null");
            tick(machine, 20);
            check(water.getMaxFill() == capacity && water.getFill() == capacity - 15 && right.getFill() == 15
                    && machine.getDemand(HbmFluids.BRINE, 0) == 0 && machine.getDemand(HbmFluids.PHOTORESIST, 0) == 0,
                    "left limit is restored and a conflicting right tank remains intact");
            right.setFill(0);
            tick(machine, 1);
            check(right.getTankType() == HbmFluids.PHOTORESIST && machine.getDemand(HbmFluids.PHOTORESIST, 0) == capacity
                    && machine.transferFluidReport(HbmFluids.PHOTORESIST, 0, 12).movedMb() == 12,
                    "emptying a conflicting slot restores the production inlet");
        } finally {
            level.getRecipeManager().replaceRecipes(original);
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "euvFluidRouting", timeoutTicks = 200)
    public static void selectedAndPaidInputsStayOffTheProviderNetwork(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(18, 150, 18));
        var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.EUV_LITHOGRAPHY);
        var recipe = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/euv_supply"), JsonParser.parseString("""
                {"internal_name":"euv_supply","duration":25,"power":10,"ultrapure_water_per_tick":10,
                 "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"},"count":1}],
                 "input_fluids":[{"fluid":"PHOTORESIST","amount":20}],
                 "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                """).getAsJsonObject());
        var output = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/euv_product"), JsonParser.parseString("""
                {"internal_name":"euv_product","duration":1,"power":10,"ultrapure_water_per_tick":10,
                 "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"},"count":1}],
                 "output_fluids":[{"fluid":"PHOTORESIST","amount":15}],
                 "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                """).getAsJsonObject());
        var batch = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/euv_indexed"), JsonParser.parseString("""
                {"internal_name":"euv_indexed","duration":2,"power":10,
                 "input_items":[{"ingredient":{"item":"hbm_ntm_rebirth:silicon_wafer"},"count":1}],
                 "input_fluids":[{"fluid":"ULTRAPURE_WATER","amount":5},{"fluid":"PHOTORESIST","amount":11}],
                 "output_fluids":[{"fluid":"ULTRAPURE_WATER","amount":2},{"fluid":"PHOTORESIST","amount":3}],
                 "output_items":[{"item":"hbm_ntm_rebirth:wafer_cpu"}]}
                """).getAsJsonObject());
        var original = List.copyOf(level.getRecipeManager().getRecipes());
        long before = level.getGameTime();
        var positions = List.of(pos, pos.west(), pos.west().above());
        try {
            for (var cell : positions) level.getChunkAt(cell);
            level.setBlock(pos, ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState()
                    .setValue(EuvLithographyBlock.FACING, Direction.NORTH), 2);
            var machine = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
            var types = List.of(HbmFluids.ULTRAPURE_WATER, HbmFluids.PHOTORESIST);
            for (int i = 0; i < 2; i++) {
                var cell = positions.get(i + 1);
                level.setBlock(cell, ModBlocks.BARREL_STEEL.get().defaultBlockState(), 2);
                var sink = (FluidTankBlockEntity) level.getBlockEntity(cell);
                sink.setMode(FluidTankBlockEntity.MODE_INPUT);
                sink.setIdentifiedType(types.get(i));
            }
            var water = ((FluidTankBlockEntity) level.getBlockEntity(pos.west())).getTank();
            var resist = ((FluidTankBlockEntity) level.getBlockEntity(pos.west().above())).getTank();
            level.getRecipeManager().replaceRecipes(List.of(recipe, output));
            check(!(level.getBlockEntity(pos) instanceof HbmFluidProvider), "EUV cannot supply the native network");
            var handler = machine.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
            for (var type : types) {
                var stack = HbmFluidForgeMappings.toForge(type, 150);
                check(handler.fill(stack, FluidAction.SIMULATE) == 150 && handler.fill(stack, FluidAction.EXECUTE) == 150,
                        "Forge inlet receives " + type);
                check(machine.transferFluid(type, 0, 150) == 0, "native inlet receives " + type);
            }
            tick(machine, 20);
            checkInputOnly(handler, 300, 300);
            select(machine, recipe.getInternalName());
            tick(machine, 20);
            checkInputOnly(handler, 300, 300);
            check(resist.isEmpty() && water.isEmpty() && machine.getAllTanks().stream().allMatch(t -> t.getFill() == 300),
                    "idle selected inputs cannot be siphoned by adjacent barrels");
            machine.inventory().setStackInSlot(0, new ItemStack(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(HbmNtm.MOD_ID, "light_source_euv"))));
            machine.inventory().setStackInSlot(2, new ItemStack(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(HbmNtm.MOD_ID, "silicon_wafer")), 2));
            machine.setPower(1000);
            tick(machine, 1);
            check(machine.hasRecipeCycle(), "paid batch started");
            checkInputOnly(handler, 290, 280);
            level.getRecipeManager().replaceRecipes(List.of(output));
            machine.load(machine.saveWithoutMetadata());
            tick(machine, 20);
            checkInputOnly(handler, 90, 280);
            check(water.isEmpty() && resist.isEmpty(), "no export after recipe removal and reload");
            level.getRecipeManager().replaceRecipes(List.of(recipe, output));
            tick(machine, 4);
            check(!machine.hasRecipeCycle() && machine.getAllTanks().get(0).getFill() == 50
                    && machine.inventory().getStackInSlot(1).getCount() == 1, "exact continuous water debit");
            machine.inventory().extractItem(1, 1, false);
            select(machine, output.getInternalName());
            tick(machine, 20);
            checkInputOnly(handler, 40, 295);
            select(machine, "null");
            tick(machine, 20);
            checkInputOnly(handler, 40, 295);
            check(water.isEmpty() && resist.isEmpty(), "products and unused supplies stay stored after deselection");
            // With no continuous water supply the recipe's JSON indices apply to both inputs and products.
            level.getRecipeManager().replaceRecipes(List.of(batch));
            select(machine, batch.getInternalName());
            machine.inventory().extractItem(1, 1, false);
            machine.inventory().setStackInSlot(2, new ItemStack(ForgeRegistries.ITEMS.getValue(
                    new ResourceLocation(HbmNtm.MOD_ID, "silicon_wafer"))));
            tick(machine, 1);
            checkInputOnly(handler, 35, 284);
            tick(machine, 1);
            checkInputOnly(handler, 37, 287);
        } finally {
            level.getRecipeManager().replaceRecipes(original);
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            for (var cell : positions) {
                level.removeBlockEntity(cell);
                level.removeBlock(cell, false);
            }
        }
        helper.succeed();
    }

    private static void checkInputOnly(IFluidHandler handler, int water, int resist) {
        check(handler.getTanks() == 2, "both tanks remain visible");
        for (var action : FluidAction.values()) {
            check(handler.drain(100, action).isEmpty(), "untyped Forge drain rejected " + action);
            for (var type : List.of(HbmFluids.PHOTORESIST, HbmFluids.ULTRAPURE_WATER))
                check(handler.drain(HbmFluidForgeMappings.toForge(type, 1), action).isEmpty(),
                        "typed Forge drain rejected " + type + " " + action);
        }
        var left = handler.getFluidInTank(0);
        var right = handler.getFluidInTank(1);
        check(left.getAmount() == water && HbmFluidForgeMappings.fromForge(left) == HbmFluids.ULTRAPURE_WATER
                        && right.getAmount() == resist && HbmFluidForgeMappings.fromForge(right) == HbmFluids.PHOTORESIST,
                "preserve " + water + " mB water on the left and " + resist + " mB resist on the right");
    }

    private static void checkUnselectedPort(EuvLithographyBlockEntity machine, HbmFluidReceiver port, IFluidHandler handler) {
        var tanks = machine.getAllTanks();
        var types = List.of(HbmFluids.ULTRAPURE_WATER, HbmFluids.PHOTORESIST);
        var ordinary = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 50);
        check(!handler.isFluidValid(0, ordinary) && !handler.isFluidValid(1, ordinary)
                        && handler.fill(ordinary, FluidAction.SIMULATE) == 0 && handler.fill(ordinary, FluidAction.EXECUTE) == 0
                        && port.getDemand(HbmFluids.WATER, 0) == 0 && port.transferFluid(HbmFluids.WATER, 0, 50) == 50,
                "an unselected EUV rejects ordinary water in both empty tanks");
        for (int i = 0; i < 2; i++) {
            var type = types.get(i);
            var other = types.get(1 - i);
            var first = tanks.get(i);
            var second = tanks.get(1 - i);
            int capacity = handler.getTankCapacity(i);
            int offered = (int) Math.min(Integer.MAX_VALUE, capacity + 73L);
            var stack = HbmFluidForgeMappings.toForge(type, offered);
            check(first.getTankType() == type && second.getTankType() == other
                            && handler.isFluidValid(i, stack) && !handler.isFluidValid(1 - i, stack),
                    "empty tanks are locked before any selection or machine tick");
            check(port.getDemand(type, 0) == capacity && handler.fill(stack, FluidAction.SIMULATE) == capacity
                            && first.isEmpty() && second.isEmpty(), "only the matching tank reports free space");
            check(handler.fill(stack, FluidAction.EXECUTE) == capacity && port.transferFluid(type, 0, 73) == 73
                            && first.getFill() == capacity && second.isEmpty(), "Forge overflow cannot enter the other tank");
            first.setFill(0);
            check(port.transferFluid(type, 0, capacity + 73L) == 73 && handler.fill(stack, FluidAction.EXECUTE) == 0
                            && first.getFill() == capacity && second.isEmpty(), "native overflow cannot enter the other tank");
            var next = HbmFluidForgeMappings.toForge(other, 17);
            check(handler.fill(next, FluidAction.SIMULATE) == 17 && second.isEmpty()
                            && handler.fill(next, FluidAction.EXECUTE) == 17 && second.getFill() == 17,
                    "other tank accepts its fluid independently of filling order");
            checkInputOnly(handler, i == 0 ? capacity : 17, i == 1 ? capacity : 17);
            first.setFill(0);
            second.setFill(0);
        }
    }

    private static void select(EuvLithographyBlockEntity machine, String name) {
        var tag = machine.saveWithoutMetadata();
        tag.putString("Selection", name);
        machine.load(tag);
    }

    private static void tick(EuvLithographyBlockEntity machine, int count) {
        for (int i = 0; i < count; i++) {
            CleanroomAsyncTestSupport.advance((net.minecraft.server.level.ServerLevel) machine.getLevel(), 1);
            machine.tick();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void lightSourceCapacityAndGuiSelection(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(20, 160, 20));
        level.getChunkAt(pos);
        var state = ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState();
        level.setBlock(pos, state, 2);
        var machine = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        player.getInventory().clearContent();
        var menu = new com.hbm.ntm.menu.EuvLithographyMenu(0, player.getInventory(), machine);
        var blank = new ItemStack(ModItems.legacyItem("silicon_wafer").get());
        var gold = new ItemStack(Items.GOLD_NUGGET);
        for (var wafer : List.of(blank, new ItemStack(ModItems.legacyItem("wafer_cpu").get()),
                new ItemStack(ModItems.legacyItem("wafer_scrapped").get()))) {
            check(menu.getSlot(2).mayPlace(wafer) == (wafer == blank), "only tagged raw wafers in the inlet");
            for (int i = 3; i < 10; i++)
                check(!menu.getSlot(i).mayPlace(wafer) && menu.getSlot(i).mayPlace(gold), "auxiliary slot " + i);
        }
        check(!menu.getSlot(2).mayPlace(gold), "the wafer slot rejects auxiliary materials");
        machine.inventory().setStackInSlot(3, blank.copy());
        player.getInventory().setItem(9, blank.copy());
        check(!menu.quickMoveStack(player, 11).isEmpty() && menu.getSlot(2).hasItem()
                && menu.getSlot(3).getItem().getCount() == 1, "shift click bypasses a legacy misplaced wafer");
        player.getInventory().setItem(9, blank.copy());
        machine.inventory().setStackInSlot(2, blank.copyWithCount(blank.getMaxStackSize()));
        check(menu.quickMoveStack(player, 11).isEmpty() && menu.getSlot(11).hasItem()
                && menu.getSlot(3).getItem().getCount() == 1, "full inlet leaves the wafer with the player");
        check(!menu.quickMoveStack(player, 3).isEmpty() && !menu.getSlot(3).hasItem(), "legacy wafer remains recoverable");
        machine.inventory().setStackInSlot(2, ItemStack.EMPTY);
        player.getInventory().clearContent();
        check(machine.getMaxPower() == 4_000_000L, "empty source starts at 4M");
        long acceptedItems = ForgeRegistries.ITEMS.getValues().stream().map(ItemStack::new)
                .filter(menu.getSlot(0)::mayPlace).count();
        check(acceptedItems == 3, "GUI light slot accepts exactly three registered items");
        menu.setCarried(new ItemStack(Items.DIRT));
        menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        check(menu.getCarried().is(Items.DIRT) && menu.getSlot(0).getItem().isEmpty(), "GUI rejects ordinary item");
        menu.setCarried(ItemStack.EMPTY);
        machine.setPower(3_000_000L);
        String[] sources = { "light_source_near_uv", "light_source_duv", "light_source_euv" };
        long[] capacities = { 4_000_000L, 16_000_000L, 64_000_000L };
        for (int i = 0; i < sources.length; i++) {
            ItemStack source = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, sources[i])));
            check(!source.isEmpty() && menu.getSlot(0).mayPlace(source), "GUI accepts " + sources[i]);
            check(machine.inventory().insertItem(0, source.copy(), true).isEmpty()
                    && machine.getMaxPower() == 4_000_000L, "simulated source insertion does not change capacity");
            // Exercise the actual container click route, then the shift-click route.
            if (i == 0) {
                menu.setCarried(source.copy());
                menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                check(menu.getCarried().isEmpty(), "manual click inserts source");
            } else {
                player.getInventory().setItem(9, source.copy());
                check(!menu.quickMoveStack(player, 11).isEmpty(), "shift click inserts source");
            }
            check(menu.getSlot(0).getItem().is(source.getItem()) && machine.getMaxPower() == capacities[i],
                    "source changes capacity immediately");
            check(machine.getPower() == 3_000_000L, "capacity upgrade preserves absolute charge");
            machine.setPower(capacities[i] - 1);
            var saved = machine.saveWithoutMetadata();
            var loaded = new EuvLithographyBlockEntity(pos, state);
            loaded.load(saved);
            check(loaded.getMaxPower() == capacities[i] && loaded.getPower() == capacities[i] - 1,
                    "fresh save load restores capacity before charge");
            var client = new EuvLithographyBlockEntity(pos, state);
            client.handleClientSyncTag(machine.getClientSyncTag());
            check(client.getMaxPower() == capacities[i] && client.getPower() == capacities[i] - 1,
                    "whole snapshot restores high capacity and charge");
            machine.setPower(3_000_000L);
            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
            check(menu.getSlot(0).getItem().isEmpty() && machine.getMaxPower() == 4_000_000L
                    && machine.getPower() == 3_000_000L, "removing source preserves charge below 4M");
            menu.setCarried(ItemStack.EMPTY);
        }
        machine.inventory().setStackInSlot(0, new ItemStack(ForgeRegistries.ITEMS.getValue(
                new ResourceLocation(HbmNtm.MOD_ID, "light_source_euv"))));
        machine.setPower(60_000_000L);
        machine.inventory().setStackInSlot(0, new ItemStack(ForgeRegistries.ITEMS.getValue(
                new ResourceLocation(HbmNtm.MOD_ID, "light_source_duv"))));
        check(machine.getMaxPower() == 16_000_000L && machine.getPower() == 16_000_000L,
                "EUV to DUV clamps excess charge");
        machine.inventory().extractItem(0, 64, false);
        check(machine.getMaxPower() == 4_000_000L && machine.getPower() == 4_000_000L,
                "removing DUV clamps to empty-source capacity");
        check(machine.transferPower(1) == 1, "native HE rejects power above new limit");
        var fe = machine.getCapability(ForgeCapabilities.ENERGY, null).orElseThrow(AssertionError::new);
        check(fe.getMaxEnergyStored() == 4_000_000 && fe.receiveEnergy(1, false) == 0,
                "FE adapter sees same reduced capacity");
        player.getInventory().clearContent();
        level.removeBlockEntity(pos);
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void universalPortsAndFilteredDirectionalWaferIo(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(2, 160, 2));
        var waferTag = ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "wafers"));
        ItemStack wafer = ForgeRegistries.ITEMS.getValues().stream().map(ItemStack::new)
                .filter(stack -> stack.is(waferTag)).findFirst().orElseThrow();
        var dedicated = List.of(wafer, new ItemStack(ModItems.legacyItem("wafer_cpu").get()),
                new ItemStack(ModItems.legacyItem("silicon_monocrystal").get()), new ItemStack(ModItems.ULTRAPURE_WATER_FILTER.get()),
                new ItemStack(ModItems.legacyItem("wafer_scrapped").get()),
                new ItemStack(ModItems.LITHOGRAPHY_LIGHT_SOURCES.get(1).get()), new ItemStack(ModItems.BATTERY_REDSTONE.get()));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var block = ModBlocks.EUV_LITHOGRAPHY.get();
            var state = block.defaultBlockState().setValue(EuvLithographyBlock.FACING, facing);
            var layout = block.getMultiblockLayout(state, level, core);
            for (BlockPos cell : layout.offsets()) {
                level.getChunkAt(core.offset(cell));
                level.removeBlockEntity(core.offset(cell));
                level.setBlock(core.offset(cell), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            level.setBlock(core, state, 2);
            check(MultiblockHelper.fillLayout(level, core, layout), "full fixture placement " + facing);
            var machine = (EuvLithographyBlockEntity) level.getBlockEntity(core);
            check(layout.offsets().size() == 72, "72 occupied cells");
            for (int y = 0; y < 2; y++) for (int z = 0; z < 3; z++) {
                var port = level.getBlockEntity(core.offset(EuvLithographyBlock.rotateOffset(new BlockPos(0, y, z), facing)));
                check(port != null, "port cell present " + facing + " " + y + " " + z);
                check(port.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent(), "universal inventory");
                var utilities = port.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
                check(utilities.getSlots() == 7, "utility port only seven bottom slots");
                for (int i = 0; i < utilities.getSlots(); i++) {
                    for (var stack : dedicated)
                        check(!utilities.isItemValid(i, stack) && ItemStack.matches(utilities.insertItem(i, stack.copy(), true), stack)
                                && ItemStack.matches(utilities.insertItem(i, stack.copy(), false), stack) && utilities.getStackInSlot(i).isEmpty(),
                                "utility slot refuses " + stack + " at " + i + " " + facing);
                    var gold = new ItemStack(Items.GOLD_NUGGET);
                    check(utilities.insertItem(i, gold.copy(), false).isEmpty()
                                    && ItemStack.matches(machine.inventory().getStackInSlot(3 + i), gold)
                                    && ItemStack.matches(utilities.extractItem(i, 1, false), gold),
                            "only auxiliary slot maps to utility " + i);
                }
                utilities.insertItem(0, new ItemStack(Items.DIRT), false);
                check(machine.inventory().getStackInSlot(3).is(Items.DIRT)
                        && machine.inventory().getStackInSlot(0).isEmpty()
                        && machine.inventory().getStackInSlot(1).isEmpty()
                        && machine.inventory().getStackInSlot(2).isEmpty(), "utility cannot access process or light slots");
                utilities.extractItem(0, 64, false);
                for (var source : ModItems.LITHOGRAPHY_LIGHT_SOURCES) {
                    var lamp = new ItemStack(source.get());
                    int light = EuvLithographyBlockEntity.LIGHT_SOURCE_SLOT;
                    check(machine.inventory().insertItem(light, lamp.copy(), false).isEmpty(), "install test light");
                    for (int i = 0; i < utilities.getSlots(); i++) {
                        check(utilities.getStackInSlot(i).isEmpty() && !utilities.isItemValid(i, lamp)
                                && ItemStack.matches(utilities.insertItem(i, lamp.copy(), true), lamp)
                                && ItemStack.matches(utilities.insertItem(i, lamp.copy(), false), lamp)
                                && utilities.extractItem(i, 64, true).isEmpty() && utilities.extractItem(i, 64, false).isEmpty(),
                                "utility must not expose or accept light sources " + facing + " " + i);
                    }
                    check(ItemStack.matches(machine.inventory().extractItem(light, 64, false), lamp),
                            "manual removal retains original light " + facing);
                }
                check(port.getCapability(ForgeCapabilities.ENERGY, Direction.UP).isPresent(), "universal energy");
                var fluids = port.getCapability(ForgeCapabilities.FLUID_HANDLER, facing.getCounterClockWise())
                        .orElseThrow(AssertionError::new);
                checkUnselectedPort(machine, (HbmFluidReceiver) port, fluids);
                select(machine, "euv.wafer_quantum_processor");
                var receiver = (HbmFluidReceiver) port;
                check(receiver.transferFluid(HbmFluids.PHOTORESIST, 0, 23) == 0
                        && fluids.fill(HbmFluidForgeMappings.toForge(HbmFluids.ULTRAPURE_WATER, 51), FluidAction.EXECUTE) == 51,
                        "previously obtained handlers respect a retained mask");
                check(receiver.transferFluid(HbmFluids.WATER, 0, 100) == 100
                        && fluids.fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER, 100), FluidAction.EXECUTE) == 0,
                        "incompatible fluid refused with both tanks occupied");
                select(machine, "null");
                checkInputOnly(fluids, 51, 23);
                machine.getAllTanks().forEach(t -> t.setFill(0));
            }
            var inlet = level.getBlockEntity(core.offset(EuvLithographyBlock.rotateOffset(new BlockPos(1, 0, 0), facing)));
            var outlet = level.getBlockEntity(core.offset(EuvLithographyBlock.rotateOffset(new BlockPos(2, 0, 0), facing)));
            var in = PneumaticUtil.itemAccess(level, inlet.getBlockPos(), facing).orElseThrow().handler();
            var out = PneumaticUtil.itemAccess(level, outlet.getBlockPos(), facing).orElseThrow().handler();
            check(in.getSlots() == 1 && out.getSlots() == 1, "one slot per front aperture");
            for (var front : List.of(inlet, outlet)) {
                check(!front.getCapability(ForgeCapabilities.ITEM_HANDLER, null).isPresent(), "no unsided wafer access");
                for (Direction side : Direction.values()) {
                    check(front.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent() == (side == facing),
                            "wafer access only from front " + facing + " queried from " + side);
                }
                check(!front.getCapability(ForgeCapabilities.FLUID_HANDLER, null).isPresent()
                        && !front.getCapability(ForgeCapabilities.ENERGY, null).isPresent(), "both wafer ports are item-only");
                for (var type : List.of(HbmFluids.ULTRAPURE_WATER, HbmFluids.PHOTORESIST))
                    check(((HbmFluidReceiver) front).getDemand(type, 0) == 0
                            && ((HbmFluidReceiver) front).transferFluid(type, 0, 50) == 50, "no native fluid on wafer IO");
            }
            check(!inlet.getCapability(ForgeCapabilities.ENERGY, Direction.UP).isPresent(), "inlet has no energy");
            check(!outlet.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).isPresent(), "outlet has no fluid");
            check(!in.insertItem(0, new ItemStack(Items.DIRT), false).isEmpty(), "reject non wafer");
            check(in.insertItem(0, wafer.copy(), false).isEmpty(), "accept current wafer tag");
            check(in.extractItem(0, 1, false).isEmpty(), "input cannot extract");
            check(!out.insertItem(0, wafer.copy(), false).isEmpty(), "output cannot insert");
            check(out.extractItem(0, 1, false).isEmpty(), "output cannot steal wafer input");
            for (String id : List.of("wafer_cpu", "wafer_scrapped")) {
                var product = new ItemStack(ModItems.legacyItem(id).get());
                machine.inventory().setStackInSlot(EuvLithographyBlockEntity.OUTPUT_SLOT, product.copy());
                for (int y = 0; y < 2; y++) for (int z = 0; z < 3; z++) {
                    var pos = core.offset(EuvLithographyBlock.rotateOffset(new BlockPos(0, y, z), facing));
                    var side = PneumaticUtil.itemAccess(level, pos, facing.getCounterClockWise()).orElseThrow().handler();
                    check(side.getSlots() == 7, "side logistics sees only material slots");
                    for (int i = 0; i < side.getSlots(); i++) {
                        check(side.getStackInSlot(i).isEmpty() && side.extractItem(i, 64, true).isEmpty()
                                && side.extractItem(i, 64, false).isEmpty()
                                && ItemStack.matches(side.insertItem(i, wafer.copy(), false), wafer)
                                && ItemStack.matches(side.insertItem(i, product.copy(), false), product),
                                "occupied wafer slots isolated from side " + facing + " " + y + " " + z);
                    }
                }
                check(ItemStack.matches(in.getStackInSlot(0), wafer) && ItemStack.matches(out.extractItem(0, 1, false), product),
                        "front preserves input and extracts only " + id);
            }
            check(!machine.inventory().insertItem(EuvLithographyBlockEntity.OUTPUT_SLOT, wafer.copy(), false).isEmpty(), "output cache rejects insertion");
            check(!machine.inventory().insertItem(EuvLithographyBlockEntity.LIGHT_SOURCE_SLOT, wafer.copy(), false).isEmpty(), "light source rejects wafer");
            var lightTag = ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "light_sources"));
            ItemStack lightSource = ForgeRegistries.ITEMS.getValues().stream().map(ItemStack::new)
                    .filter(stack -> stack.is(lightTag)).findFirst().orElseThrow();
            check(machine.inventory().insertItem(EuvLithographyBlockEntity.LIGHT_SOURCE_SLOT, lightSource, true).isEmpty(), "light source accepts current light_sources tag");
            check(machine.transferFluid(HbmFluids.PHOTORESIST, 0, 157) == 0
                    && machine.transferFluid(HbmFluids.ULTRAPURE_WATER, 0, 8000) == 0, "resist-first fill");
            machine.setPower(65536L);
            CompoundTag saved = machine.saveWithoutMetadata();
            machine.load(saved);
            check(machine.getPower() == 65536 && machine.getAllTanks().get(0).getFill() == 8000
                    && machine.getAllTanks().get(1).getFill() == 157, "save/load storage");
            machine.setPower(0);
            check(machine.transferPower(65535) == 0 && machine.getPower() == 65535, "native HE receiver");
            var sync = machine.getClientSyncTag();
            var client = new EuvLithographyBlockEntity(core, state);
            client.handleClientSyncTag(sync);
            check(client.getPower() == 65535 && client.getAllTanks().get(0).getFill() == 8000
                    && client.getAllTanks().get(0).getTankType() == HbmFluids.ULTRAPURE_WATER
                    && client.getAllTanks().get(1).getFill() == 157
                    && client.getAllTanks().get(1).getTankType() == HbmFluids.PHOTORESIST, "whole snapshot values");
            var cachedItems = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElseThrow(AssertionError::new);
            var cachedFluid = machine.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElseThrow(AssertionError::new);
            var cachedEnergy = machine.getCapability(ForgeCapabilities.ENERGY, null).orElseThrow(AssertionError::new);
            machine.onChunkUnloaded();
            check(cachedItems.insertItem(0, new ItemStack(Items.DIRT), false).is(Items.DIRT), "unloaded utility refuses cached item insertion");
            check(cachedEnergy.receiveEnergy(100, false) == 0, "unloaded cached energy refuses reception");
            check(cachedFluid.drain(100, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(), "unloaded cached fluid refuses drain");
            machine.onLoad();
            MultiblockHelper.removeLayout(level, core, layout);
            level.removeBlockEntity(core); level.removeBlock(core, false);
            check(in.insertItem(0, wafer.copy(), false).getCount() == wafer.getCount(), "stale input cannot mutate");
        }
        helper.succeed();
    }
    private static void check(boolean value, String description) {
        if (!value) throw new AssertionError(description);
    }
}
