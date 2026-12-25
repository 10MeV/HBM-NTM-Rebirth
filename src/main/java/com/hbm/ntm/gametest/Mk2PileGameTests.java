package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.redstoneoverradio.ROR;
import com.hbm.ntm.block.Mk2PileDeviceBlock;
import com.hbm.ntm.block.Mk2PileStructureBlock;
import com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity;
import com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity;
import com.hbm.ntm.blockentity.Mk2PileMemberBlockEntity;
import com.hbm.ntm.item.Mk2PileDeviceBlockItem;
import com.hbm.ntm.item.Mk2PileRodItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.List;

/** Source-backed contracts from the 1.7.10 dynamic MK2 Pile channel API. */
@PrefixGameTestTemplate(false)
public final class Mk2PileGameTests {
    private Mk2PileGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(Mk2PileGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2Pile")
    public static void onlyCurrentPileAttachmentsAreRegistered(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager();
        for (String path : List.of("fan", "piston_inserter")) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, path);
            assertTrue(!ForgeRegistries.BLOCKS.containsKey(id), "obsolete pile block " + id);
            assertTrue(!ForgeRegistries.ITEMS.containsKey(id), "obsolete pile item indexed by JEI " + id);
            assertTrue(!ForgeRegistries.BLOCK_ENTITY_TYPES.containsKey(id), "obsolete pile block entity " + id);
            assertTrue(recipes.byKey(id.withPrefix("machines/")).isEmpty(), "obsolete pile recipe " + id);
        }
        for (var kind : Mk2PileDeviceBlock.Kind.values()) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "pile/pile_device_" + kind.getSerializedName());
            var output = recipes.byKey(id).orElseThrow().getResultItem(level.registryAccess());
            assertTrue(output.is(ModBlocks.PILE_DEVICE.get().asItem()) && Mk2PileDeviceBlockItem.kind(output) == kind,
                    "MK2 attachment recipe " + id);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2Pile")
    public static void coreChannelsKeepLegacyRolesAndDeviceFacingState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corePos = helper.absolutePos(new BlockPos(6, 5, 6));
        setRole(level, corePos, Mk2PileStructureBlock.Role.CORE);
        assertTrue(level.getBlockEntity(corePos) instanceof Mk2PileCoreBlockEntity,
                "MK2 pile core state creates the dedicated core block entity");
        Mk2PileCoreBlockEntity core = (Mk2PileCoreBlockEntity) level.getBlockEntity(corePos);
        core.configure(5, 5, 5, 2, 2, Direction.SOUTH);

        BlockPos fuelEntry = corePos.east(3);
        fillDummyLine(level, fuelEntry, Direction.SOUTH, 5);
        assertTrue(core.drillChannel(fuelEntry, Direction.SOUTH), "fuel channel drills through a five-block depth");
        assertRole(level, fuelEntry, Mk2PileStructureBlock.Role.FUEL_IN, "fuel input role");
        assertRole(level, fuelEntry.south(4), Mk2PileStructureBlock.Role.FUEL_OUT, "fuel output role");
        assertRole(level, fuelEntry.south(2), Mk2PileStructureBlock.Role.CHANNEL, "fuel interior role");

        ItemStack source = new ItemStack(ModItems.PILE_ROD.get());
        source.setDamageValue(Mk2PileRodItem.RodType.RA226BE.ordinal());
        for (int i = 0; i < 5; i++) {
            assertTrue(core.loadFuelRod(fuelEntry, source), "fuel channel accepts MK2 pile rod " + i);
        }
        assertTrue(!core.lastFuelRod(fuelEntry).isEmpty(), "loader-facing channel endpoint exposes the final rod");

        BlockPos ventEntry = corePos.west(3);
        fillDummyLine(level, ventEntry, Direction.EAST, 5);
        assertTrue(core.drillChannel(ventEntry, Direction.EAST), "vent channel drills perpendicular to pile facing");
        assertRole(level, ventEntry, Mk2PileStructureBlock.Role.AIR_IN, "vent input role");
        assertRole(level, ventEntry.east(4), Mk2PileStructureBlock.Role.AIR_OUT, "vent output role");
        assertEquals(1_000, core.fillVentilation(ventEntry, 1_250), "ventilation channel caps air at the old 1000 mB maximum");

        BlockPos controlEntry = corePos.north(3);
        fillDummyLine(level, controlEntry, Direction.UP, 5);
        assertTrue(core.drillChannel(controlEntry, Direction.UP), "vertical channel is a control channel");
        assertRole(level, controlEntry, Mk2PileStructureBlock.Role.CONTROL, "control input role");
        assertRole(level, controlEntry.above(4), Mk2PileStructureBlock.Role.CONTROL, "control endpoint remains control role");
        assertTrue(core.setControlLevel(controlEntry, 1.5D), "control channel is addressable by its entry");

        assertTrue(core.drillChannel(fuelEntry, Direction.SOUTH), "drilling an existing fuel channel removes it");
        for (int i = 0; i < 5; i++) {
            assertRole(level, fuelEntry.south(i), Mk2PileStructureBlock.Role.DUMMY,
                    "removed fuel channel restores dummy role " + i);
        }
        helper.succeed();
    }

    /** Source: BlockPile#printHook and BlockPileDevice#printHook. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2Pile")
    public static void pileLookOverlaysKeepLegacyRoleAndDeviceFields(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corePos = helper.absolutePos(new BlockPos(2, 5, 2));
        setRole(level, corePos, Mk2PileStructureBlock.Role.CORE);
        Mk2PileCoreBlockEntity core = (Mk2PileCoreBlockEntity) level.getBlockEntity(corePos);
        assertTrue(core != null, "MK2 pile overlay fixture creates a core block entity");
        LegacyLookOverlay coreOverlay = core.getLookOverlay(level, corePos);
        assertEquals("Max Temp: 0 / 800°C", coreOverlay.lines().get(0).getString(),
                "core overlay keeps legacy maximum-temperature text");

        BlockPos fuelPortPos = corePos.east();
        setRole(level, fuelPortPos, Mk2PileStructureBlock.Role.FUEL_IN);
        Mk2PileMemberBlockEntity fuelPort = (Mk2PileMemberBlockEntity) level.getBlockEntity(fuelPortPos);
        assertTrue(fuelPort != null, "MK2 pile fuel input uses a member block entity");
        LegacyLookOverlay fuelPortOverlay = fuelPort.getLookOverlay(level, fuelPortPos);
        assertEquals("Fuel Loading Port", fuelPortOverlay.lines().get(0).getString(),
                "fuel input keeps its role-local legacy overlay");
        assertTrue(fuelPort.getLookOverlay(level, fuelPortPos.above()) == null,
                "pile member overlay does not leak to a different viewed block");

        BlockPos loaderPos = corePos.south();
        level.setBlock(loaderPos, ModBlocks.PILE_DEVICE.get().defaultBlockState()
                .setValue(Mk2PileDeviceBlock.KIND, Mk2PileDeviceBlock.Kind.LOADER)
                .setValue(Mk2PileDeviceBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        Mk2PileDeviceBlockEntity loader = (Mk2PileDeviceBlockEntity) level.getBlockEntity(loaderPos);
        assertTrue(loader != null, "MK2 pile loader creates its device block entity");
        LegacyLookOverlay loaderOverlay = loader.getLookOverlay(level, loaderPos);
        assertEquals("Temp: 0 / 800°C", loaderOverlay.lines().get(0).getString(),
                "loader overlay keeps legacy channel-temperature field");

        BlockPos controlPos = corePos.north();
        level.setBlock(controlPos, ModBlocks.PILE_DEVICE.get().defaultBlockState()
                .setValue(Mk2PileDeviceBlock.KIND, Mk2PileDeviceBlock.Kind.CONTROL)
                .setValue(Mk2PileDeviceBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        Mk2PileDeviceBlockEntity control = (Mk2PileDeviceBlockEntity) level.getBlockEntity(controlPos);
        assertTrue(control != null, "MK2 pile control creates its device block entity");
        assertEquals("Extraction level: 0%", control.getLookOverlay(level, controlPos).lines().get(0).getString(),
                "control overlay keeps legacy extraction-level field");

        BlockPos ventPos = corePos.west();
        level.setBlock(ventPos, ModBlocks.PILE_DEVICE.get().defaultBlockState()
                .setValue(Mk2PileDeviceBlock.KIND, Mk2PileDeviceBlock.Kind.VENT)
                .setValue(Mk2PileDeviceBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        Mk2PileDeviceBlockEntity vent = (Mk2PileDeviceBlockEntity) level.getBlockEntity(ventPos);
        assertTrue(vent != null && vent.getLookOverlay(level, ventPos) == null,
                "vent keeps the old no-constant-overlay boundary");
        helper.succeed();
    }

    /** Source: TileEntityPileLoader ISidedInventory/IRORValueProvider and TileEntityPileControl IRORInteractive. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2Pile")
    public static void pileDevicesExposeLegacyHopperAndRorContracts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos loaderPos = helper.absolutePos(new BlockPos(2, 5, 2));
        level.setBlock(loaderPos, ModBlocks.PILE_DEVICE.get().defaultBlockState()
                .setValue(Mk2PileDeviceBlock.KIND, Mk2PileDeviceBlock.Kind.LOADER)
                .setValue(Mk2PileDeviceBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        Mk2PileDeviceBlockEntity loader = (Mk2PileDeviceBlockEntity) level.getBlockEntity(loaderPos);
        assertTrue(loader != null, "MK2 pile loader creates its device block entity");

        IItemHandler loaderHandler = loader.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                .orElseThrow(() -> new AssertionError("loader exposes its one-slot Forge item handler"));
        assertTrue(!loaderHandler.insertItem(0, new ItemStack(Items.STONE), false).isEmpty(),
                "hopper handler rejects non-rod items");
        ItemStack rod = new ItemStack(ModItems.PILE_ROD.get());
        rod.setDamageValue(Mk2PileRodItem.RodType.NU.ordinal());
        assertTrue(loaderHandler.insertItem(0, rod, false).isEmpty(), "hopper handler accepts one MK2 pile rod");
        assertEquals(Mk2PileRodItem.RodType.NU.ordinal(), loader.getLoaderStack().getDamageValue(),
                "hopper insertion reaches the loader's legacy stack");
        assertTrue(loaderHandler.extractItem(0, 1, false).isEmpty(), "hopper handler keeps the legacy no-extraction rule");

        assertContains(loader.getFunctionInfo(), "VAL:meta", "loader publishes legacy rod metadata value");
        assertContains(loader.getFunctionInfo(), "VAL:temp", "loader publishes legacy channel temperature value");
        assertEquals("-1", loader.provideRORValue("VAL:meta"), "empty channel exposes legacy metadata sentinel");
        assertEquals("0", loader.provideRORValue("VAL:temp"), "empty channel exposes zero temperature");

        BlockPos controlPos = helper.absolutePos(new BlockPos(5, 5, 2));
        level.setBlock(controlPos, ModBlocks.PILE_DEVICE.get().defaultBlockState()
                .setValue(Mk2PileDeviceBlock.KIND, Mk2PileDeviceBlock.Kind.CONTROL)
                .setValue(Mk2PileDeviceBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        Mk2PileDeviceBlockEntity control = (Mk2PileDeviceBlockEntity) level.getBlockEntity(controlPos);
        assertTrue(control != null, "MK2 pile control creates its device block entity");
        assertTrue(!control.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent(),
                "only the loader exposes an item capability");
        assertContains(control.getFunctionInfo(), "FUN:setrods!percent", "control publishes setrods RoR command");
        assertContains(control.getFunctionInfo(), "FUN:extendrods!percent", "control publishes extendrods RoR command");
        ROR.run(control, "setrods!50");
        assertEquals(0.5D, control.getTargetLevel(), "setrods sets an exact target percentage");
        ROR.run(control, "extendrods!25");
        assertEquals(0.75D, control.getTargetLevel(), "extendrods applies a relative target percentage");
        ROR.run(control, "extendrods!-100");
        assertEquals(0.0D, control.getTargetLevel(), "extendrods clamps the target to fully retracted");
        helper.succeed();
    }

    /** Exercise the actual block-use/item-use order, including a worn drill and off-center cuboids. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileX5896")
    public static void x5896OffCenterCuboidsFormWithWornToolsAndDevicesForwardDrilling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        boolean creative = player.getAbilities().instabuild;
        boolean sneaking = player.isShiftKeyDown();
        ItemStack previous = player.getMainHandItem();
        player.getAbilities().instabuild = false;
        int index = 0;
        try {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockPos corePos = new BlockPos(121000 + index++ * 64, 180, 121000);
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(corePos.offset(x * 16, 0, z * 16));
                Direction side = facing.getCounterClockWise();
                for (int y = -4; y <= 2; y++) for (int x = -3; x <= 1; x++) for (int z = 0; z < 6; z++) {
                    level.setBlock(corePos.relative(side, x).relative(facing, z).above(y),
                            ModBlocks.PILE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
                }
                ItemStack drill = new ItemStack(ModItems.HAND_DRILL.get());
                drill.setDamageValue(12);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, drill);
                toolUse(level, corePos, facing.getOpposite(), player);
                assertTrue(level.getBlockEntity(corePos) instanceof Mk2PileCoreBlockEntity,
                        "worn drill forms the complete non-centered 7x5x6 pile, facing " + facing);
                Mk2PileCoreBlockEntity core = (Mk2PileCoreBlockEntity) level.getBlockEntity(corePos);
                assertEquals(13, drill.getDamageValue(), "formation goes through item durability exactly once");
                var disk = core.saveWithoutMetadata();
                assertEquals(7, disk.getInt("height"), "full probed height");
                assertEquals(5, disk.getInt("width"), "full asymmetric width");
                assertEquals(6, disk.getInt("depth"), "non-cubic depth");
                BlockPos entry = corePos.relative(side, -1);
                toolUse(level, entry, facing.getOpposite(), player);
                assertRole(level, entry, Mk2PileStructureBlock.Role.FUEL_IN, "actual tool drills channel");
                BlockPos devicePos = entry.relative(facing.getOpposite());
                BlockState device = ModBlocks.PILE_DEVICE.get().defaultBlockState()
                        .setValue(Mk2PileDeviceBlock.FACING, facing.getOpposite());
                level.setBlock(devicePos, device, Block.UPDATE_ALL);
                player.setShiftKeyDown(true);
                toolUse(level, devicePos, facing.getOpposite(), player);
                player.setShiftKeyDown(false);
                assertRole(level, entry, Mk2PileStructureBlock.Role.DUMMY, "loader forwards drill without starting its actuator");
                assertEquals(15, drill.getDamageValue(), "both drill operations consume exactly one durability");
                level.removeBlock(devicePos, false);
                level.removeBlock(corePos.above(), false);
                for (int y = -4; y <= 2; y++) for (int x = -3; x <= 1; x++) for (int z = 0; z < 6; z++) {
                    BlockPos target = corePos.relative(side, x).relative(facing, z).above(y);
                    if (!target.equals(corePos.above())) assertTrue(level.getBlockState(target).is(ModBlocks.PILE_BRICK.get()),
                            "asymmetric surviving volume restores at " + target);
                    level.removeBlock(target, false);
                }
            }
        } finally {
            player.getAbilities().instabuild = creative;
            player.setShiftKeyDown(sneaking);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous);
        }
        helper.succeed();
    }

    private static void toolUse(ServerLevel level, BlockPos pos, Direction side,
            net.minecraft.world.entity.player.Player player) {
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), side, pos, false);
        assertTrue(level.getBlockState(pos).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit)
                == net.minecraft.world.InteractionResult.PASS, "block leaves tool activation to item useOn");
        assertTrue(player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(
                player, net.minecraft.world.InteractionHand.MAIN_HAND, hit)).consumesAction(), "real worn hand drill handles target");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileX5896")
    public static void x5896NineRodsBreedThoriumAndPublishDatapackRecipes(GameTestHelper helper) {
        var rods = com.hbm.ntm.recipe.LegacyMetaItemMappings.stacks(
                com.hbm.ntm.recipe.LegacyMetaItemMappings.PILE_ROD, 1);
        assertEquals(9, rods.size(), "all nine x5896 variants resolve through the shared recipe mapper");
        java.util.List<ItemStack> creative = new java.util.ArrayList<>();
        ((Mk2PileRodItem) ModItems.PILE_ROD.get()).addCreativeStacks(new net.minecraft.world.item.CreativeModeTab.Output() {
            @Override public void accept(ItemStack stack, net.minecraft.world.item.CreativeModeTab.TabVisibility visibility) {
                creative.add(stack);
            }
        });
        assertEquals(9, creative.size(), "source enum variants are all obtainable in creative and JEI enumeration");
        for (int i = 0; i < 9; i++) {
            assertEquals(i, rods.get(i).getDamageValue(), "source rod metadata survives mapping");
            assertEquals(64, rods.get(i).getMaxStackSize(), "ItemEnumMulti rod stack limit");
            assertTrue(rods.get(i).isStackable() && !rods.get(i).isDamageableItem(),
                    "metadata does not turn rods into damaged tools");
        }
        ItemStack thorium = rods.get(7).copy();
        assertEquals(35_000D, Mk2PileRodItem.lifetime(thorium), "natural thorium life");
        Mk2PileRodItem rodItem = (Mk2PileRodItem) ModItems.PILE_ROD.get();
        ItemStack uraniumBar = rods.get(3).copy();
        ItemStack thoriumBar = thorium.copy();
        int freshColor = rodItem.getBarColor(thoriumBar);
        Mk2PileRodItem.setDepletion(uraniumBar, 12_500D);
        Mk2PileRodItem.setDepletion(thoriumBar, 17_500D);
        assertEquals(rodItem.getBarColor(uraniumBar), rodItem.getBarColor(thoriumBar),
                "bar color follows the same depletion percentage across distinct metadata");
        assertTrue(freshColor != rodItem.getBarColor(thoriumBar), "fuel burn changes the bar color");
        Mk2PileRodItem.setDepletion(thorium, 34_999D);
        ItemStack bred = Mk2PileRodItem.react(thorium, 1D);
        assertEquals(8, bred.getDamageValue(), "thorium breeds into fuel at exact lifetime");
        assertEquals(0D, Mk2PileRodItem.depletion(bred), "new fuel starts undepleted");
        assertEquals(2_000D, Mk2PileRodItem.lifetime(bred), "thorium fuel life");
        Mk2PileRodItem.setDepletion(bred, 1_999D);
        assertEquals(6, Mk2PileRodItem.react(bred, 1D).getDamageValue(), "thorium fuel ultimately breeds into waste");
        var recipes = helper.getLevel().getRecipeManager();
        assertTrue(recipes.byKey(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,
                "assembly_machine/pile_rod_thorium")).isPresent(), "shipped thorium assembly datapack loads without runData");
        assertTrue(recipes.byKey(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,
                "purex/pilethorium")).isPresent(), "shipped thorium fuel PUREX datapack loads without runData");
        ServerLevel level = helper.getLevel();
        BlockPos corePos = new BlockPos(121400, 180, 121000);
        level.getChunkAt(corePos);
        setRole(level, corePos, Mk2PileStructureBlock.Role.CORE);
        Mk2PileCoreBlockEntity core = (Mk2PileCoreBlockEntity) level.getBlockEntity(corePos);
        core.configure(5, 5, 5, 2, 2, Direction.NORTH);
        BlockPos entry = corePos.east();
        fillDummyLine(level, entry, Direction.NORTH, 5);
        assertTrue(core.drillChannel(entry, Direction.NORTH), "actual reactor fuel channel");
        assertTrue(core.loadFuelRod(entry, rods.get(0)), "actual neutron source loading");
        ItemStack target = rods.get(7).copy();
        Mk2PileRodItem.setDepletion(target, 34_999D);
        assertTrue(core.loadFuelRod(entry, target), "actual natural thorium loading");
        try {
            for (int tick = 0; tick < 12; tick++) Mk2PileCoreBlockEntity.serverTick(level, corePos, core.getBlockState(), core);
            var disk = core.saveWithoutMetadata();
            var channel = disk.getList("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0);
            ItemStack product = ItemStack.of(channel.getList("items", net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0));
            assertEquals(8, product.getDamageValue(), "real simulation breeds thorium using the loaded neutron source");
            assertTrue(Mk2PileRodItem.depletion(product) > 0D && core.highestHeat() >= 20D,
                    "bred fuel continues reacting and produces channel heat");
            Mk2PileCoreBlockEntity fresh = new Mk2PileCoreBlockEntity(corePos, core.getBlockState());
            fresh.load(disk);
            fresh.setLevel(level);
            assertEquals(core.fuelHeat(entry), fresh.fuelHeat(entry), "save/reload preserves real channel heat");
            assertTrue(disk.getList("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND).equals(
                    fresh.saveWithoutMetadata().getList("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND)),
                    "save/reload preserves thorium product, depletion and neutron state exactly");
        } finally {
            core.drillChannel(entry, Direction.NORTH);
            for (int i = 0; i < 5; i++) level.removeBlock(entry.north(i), false);
            level.removeBlock(corePos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileRecheck", timeoutTicks = 200)
    public static void pileRecheckFuelSegmentWinsOverNonIntersectingControlChannels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int fixture = 0;
        for (Direction facing : Direction.Plane.HORIZONTAL) for (boolean reverse : new boolean[]{false, true}) {
            BlockPos pos = new BlockPos(122000 + fixture++ * 32, 180, 122000);
            Direction right = facing.getClockWise();
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
            for (int y = -3; y <= 3; y++) for (int x = -3; x <= 3; x++) for (int z = 0; z < 7; z++) {
                level.setBlock(pos.relative(right, x).relative(facing, z).above(y),
                        ModBlocks.PILE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
            }
            ((com.hbm.ntm.block.Mk2PileBrickBlock) ModBlocks.PILE_BRICK.get()).onToolUse(level, null, pos,
                    facing.getOpposite(), net.minecraft.world.phys.Vec3.atCenterOf(pos),
                    com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL);
            Mk2PileCoreBlockEntity core = (Mk2PileCoreBlockEntity) level.getBlockEntity(pos);
            assertTrue(core != null, "real complete seven cube forms");
            Direction drill = reverse ? facing.getOpposite() : facing;
            BlockPos front = pos.above().relative(facing, reverse ? 6 : 0);
            BlockPos source = front.relative(right, -1), middle = front, target = front.relative(right);
            try {
                for (BlockPos entry : List.of(source, middle, target)) {
                    assertTrue(core.drillChannel(entry, drill), "non-intersecting fuel channel drills");
                    ItemStack rod = new ItemStack(ModItems.PILE_ROD.get());
                    rod.setDamageValue(entry.equals(source) ? 0 : 2);
                    assertTrue(core.loadFuelRod(entry, rod), "source or inert target rod loads");
                }
                // Source getChannelVerticalIndex maps vertical channels to left, even at another physical X/Z.
                BlockPos control = pos.relative(right, 2).relative(facing, 3).above(3);
                assertTrue(core.drillChannel(control, Direction.DOWN), "physical control avoids every fuel channel");
                core.setControlLevel(control, 0D);
                Mk2PileCoreBlockEntity.serverTick(level, pos, core.getBlockState(), core);
                var channels = core.saveWithoutMetadata().getList("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND);
                for (int i = 0; i < channels.size(); i++) {
                    assertEquals(1D, channels.getCompound(i).getDouble("incoming"),
                            "source fuel segment priority keeps propagation unattenuated: " + facing + "/" + reverse);
                }
            } finally {
                core.restoreBricks();
                for (int y = -3; y <= 3; y++) for (int x = -3; x <= 3; x++) for (int z = 0; z < 7; z++) {
                    level.removeBlock(pos.relative(right, x).relative(facing, z).above(y), false);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileRecheck")
    public static void pileRecheckRepeatedBinarySnapshotsDoNotRestartActuatorInterpolation(GameTestHelper helper) throws Exception {
        var tickClient = Mk2PileDeviceBlockEntity.class.getDeclaredMethod("tickClient");
        tickClient.setAccessible(true);
        for (var kind : List.of(Mk2PileDeviceBlock.Kind.LOADER, Mk2PileDeviceBlock.Kind.CONTROL)) {
            BlockState state = ModBlocks.PILE_DEVICE.get().defaultBlockState().setValue(Mk2PileDeviceBlock.KIND, kind);
            Mk2PileDeviceBlockEntity host = new Mk2PileDeviceBlockEntity(BlockPos.ZERO, state);
            Mk2PileDeviceBlockEntity client = new Mk2PileDeviceBlockEntity(BlockPos.ZERO, state);
            for (double target : new double[]{1D, 0D}) {
                var disk = host.saveWithoutMetadata(); disk.putDouble("level", target); host.load(disk);
                for (int tick = 0; tick < 2; tick++) {
                    var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                    try { host.serializeLegacyBufPacket(data); client.deserializeLegacyBufPacket(data); }
                    finally { data.release(); }
                    // Native update tags can also arrive between legacy binary packets.
                    client.handleClientSyncTag(host.getClientSyncTag());
                    tickClient.invoke(client);
                }
                assertEquals(target, client.getRenderActuatorLevel(1F),
                        "two client ticks reach source target despite identical packets: " + kind);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileRecheck")
    public static void pileRecheckControlPlacementKeepsSourceMetaEightYawGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "PileSourceFacing"));
        var item = (com.hbm.ntm.item.Mk2PileDeviceBlockItem) ModBlocks.PILE_DEVICE.get().asItem();
        BlockPos clicked = new BlockPos(122400, 180, 122000);
        level.getChunkAt(clicked);
        try {
            for (var kind : Mk2PileDeviceBlock.Kind.values()) for (Direction face : Direction.values())
                    for (Direction yaw : Direction.Plane.HORIZONTAL) {
                BlockPos placed = clicked.relative(face);
                level.setBlock(clicked, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                ItemStack stack = com.hbm.ntm.item.Mk2PileDeviceBlockItem.stack(item, kind);
                player.setYRot(yaw.toYRot());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked)
                        .add(net.minecraft.world.phys.Vec3.atLowerCornerOf(face.getNormal()).scale(.5D)), face, clicked, false);
                var context = new net.minecraft.world.item.context.BlockPlaceContext(player,
                        net.minecraft.world.InteractionHand.MAIN_HAND, stack, hit);
                Direction sourceFace = face.getAxis().isHorizontal() ? face : Direction.NORTH;
                Direction expected = kind == Mk2PileDeviceBlock.Kind.CONTROL && sourceFace == Direction.NORTH
                        ? yaw.getOpposite() : sourceFace;
                assertTrue(item.place(context).consumesAction(), "real source device placement succeeds");
                BlockState actual = level.getBlockState(placed);
                assertTrue(actual.is(ModBlocks.PILE_DEVICE.get()) && actual.getValue(Mk2PileDeviceBlock.KIND) == kind,
                        "placement retains kind");
                assertTrue(actual.getValue(Mk2PileDeviceBlock.FACING) == expected,
                        "source meta8-only yaw gate: " + kind + "/" + face + "/" + yaw);
                level.removeBlock(placed, false);
            }
        } finally {
            for (Direction face : Direction.values()) level.removeBlock(clicked.relative(face), false);
            level.removeBlock(clicked, false); player.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileRecheck")
    public static void pileRecheckDepletedProductsAreFreshSourceStacks(GameTestHelper helper) {
        for (int[] transition : new int[][]{{3, 4}, {4, 5}, {5, 6}, {7, 8}, {8, 6}}) {
            ItemStack rod = new ItemStack(ModItems.PILE_ROD.get()); rod.setDamageValue(transition[0]);
            rod.setHoverName(net.minecraft.network.chat.Component.literal("input-only name"));
            rod.getOrCreateTag().putString("inputOnly", "must not breed into the product");
            Mk2PileRodItem.setDepletion(rod, Mk2PileRodItem.lifetime(rod) - 2D);
            assertTrue(Mk2PileRodItem.react(rod, 1D) == rod, "unspent reaction keeps the original stack");
            ItemStack expected = new ItemStack(ModItems.PILE_ROD.get()); expected.setDamageValue(transition[1]);
            assertTrue(ItemStack.matches(expected, Mk2PileRodItem.react(rod, 1D)),
                    "exact depletion creates a fresh source product, transition " + transition[0]);
        }
        helper.succeed();
    }

    /** x5896 PileChannel#dropItem uses the exact exit center, without container scatter. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileThirdAudit")
    public static void pileThirdAuditEjectedRodsSpawnAtExactExitCenter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var spawned = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item
                    && item.getItem().is(ModItems.PILE_ROD.get())) spawned.add(item);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        int fixture = 0;
        try {
            for (Direction direction : Direction.Plane.HORIZONTAL) for (int removal = 0; removal < 2; removal++) {
                BlockPos pos = new BlockPos(123000 + fixture++ * 32, 180, 123000);
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
                setRole(level, pos, Mk2PileStructureBlock.Role.CORE);
                var core = (Mk2PileCoreBlockEntity) level.getBlockEntity(pos);
                core.configure(5, 5, 5, 2, 2, direction);
                BlockPos entry = pos.relative(direction.getClockWise());
                fillDummyLine(level, entry, direction, 5);
                assertTrue(core.drillChannel(entry, direction), "fixture fuel channel drills");
                ItemStack rod = new ItemStack(ModItems.PILE_ROD.get());
                rod.setDamageValue(Mk2PileRodItem.RodType.NU.ordinal());
                rod.getOrCreateTag().putString("exitOwner", "source-center");
                Mk2PileRodItem.setDepletion(rod, 123D);
                ItemStack expected = rod.copy(); expected.getTag().remove(Mk2PileRodItem.DEPLETION_KEY);
                try {
                    spawned.clear();
                    for (int i = 0; i < 6; i++) assertTrue(core.loadFuelRod(entry, rod), "rod enters channel");
                    assertEquals(1, spawned.size(), "full channel pushes exactly one rod");
                    if (removal == 0) assertTrue(core.drillChannel(entry, direction), "redrill ejects remaining rods");
                    else level.removeBlock(pos, false);
                    assertEquals(6, spawned.size(), "teardown releases all six original rod owners once");
                    var exit = net.minecraft.world.phys.Vec3.atCenterOf(entry.relative(direction, 5));
                    for (var item : spawned) {
                        assertEquals(exit.x, item.getX(), "source exit X: " + direction);
                        assertEquals(exit.y, item.getY(), "source exit Y: " + direction);
                        assertEquals(exit.z, item.getZ(), "source exit Z: " + direction);
                        assertTrue(ItemStack.matches(expected, item.getItem()), "ejection clears depletion only");
                    }
                } finally {
                    core.ejectFuel(); spawned.forEach(net.minecraft.world.entity.Entity::discard);
                    level.removeBlock(pos, false);
                    for (int i = 0; i < 5; i++) level.removeBlock(entry.relative(direction, i), false);
                }
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
            spawned.forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    /** Real saved member in a naturally unloaded adjacent chunk must remain lazy. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileThirdAuditUnload", timeoutTicks = 1000)
    public static void pileThirdAuditDismantlingDoesNotLoadDormantMembers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Keep the core's ordinary two-block BE-removal notifications inside its own chunk.
        BlockPos pos = new BlockPos(124013, 180, 124008);
        BlockPos dormant = pos.east(3);
        var coreChunk = new net.minecraft.world.level.ChunkPos(pos);
        var memberChunk = new net.minecraft.world.level.ChunkPos(dormant);
        for (int x = -3; x <= 3; x++) for (int y = -2; y <= 2; y++) for (int z = 0; z < 5; z++) {
            BlockPos target = pos.offset(x, y, z);
            level.getChunkAt(target);
            level.setBlock(target, ModBlocks.PILE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        assertTrue(((com.hbm.ntm.block.Mk2PileBrickBlock) ModBlocks.PILE_BRICK.get()).onToolUse(level, null, pos,
                Direction.NORTH, net.minecraft.world.phys.Vec3.atCenterOf(pos),
                com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL), "cross chunk 7x5x5 cuboid forms");
        var original = (Mk2PileCoreBlockEntity) level.getBlockEntity(pos);
        assertTrue(original != null && level.getBlockEntity(dormant) instanceof Mk2PileMemberBlockEntity,
                "cross chunk fixture has real core and member");
        int[] phase = {0};
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (level.hasChunk(coreChunk.x, coreChunk.z) || level.hasChunk(memberChunk.x, memberChunk.z)) return;
                    level.getChunkAt(pos);
                    assertTrue(!level.hasChunk(memberChunk.x, memberChunk.z), "loading core alone leaves member dormant");
                    level.removeBlock(pos, false);
                    assertTrue(!level.hasChunk(memberChunk.x, memberChunk.z), "dismantling must not load dormant members");
                    level.getChunkAt(dormant);
                    assertTrue(level.getBlockState(dormant).is(ModBlocks.PILE_BLOCK.get()), "saved member awaits source orphan tick");
                    phase[0] = 1;
                } else if (phase[0] == 1) {
                    // Loaded via the normal chunk pipeline; invoke the production ticker as soon as its BE is available.
                    if (!(level.getBlockEntity(dormant) instanceof Mk2PileMemberBlockEntity member)) {
                        assertTrue(level.getBlockState(dormant).is(ModBlocks.PILE_BRICK.get()), "normal ticker restored member");
                    } else {
                        Mk2PileMemberBlockEntity.serverTick(level, dormant, member.getBlockState(), member);
                        assertTrue(level.getBlockState(dormant).is(ModBlocks.PILE_BRICK.get()), "reloaded member restores after core removal");
                    }
                    phase[0] = 2;
                    for (int x = -3; x <= 3; x++) for (int y = -2; y <= 2; y++) for (int z = 0; z < 5; z++) {
                        BlockPos target = pos.offset(x, y, z);
                        if (level.getBlockEntity(target) instanceof Mk2PileMemberBlockEntity member)
                            Mk2PileMemberBlockEntity.serverTick(level, target, member.getBlockState(), member);
                        if (!target.equals(pos)) assertTrue(level.getBlockState(target).is(ModBlocks.PILE_BRICK.get()),
                                "all surviving members, including deferred loaded edges, restore after reload");
                        level.removeBlock(target, false);
                    }
                    helper.succeed();
                }
            } catch (Throwable failure) {
                phase[0] = 2;
                helper.fail(failure.getMessage() == null ? failure.toString() : failure.getMessage());
            }
        });
    }

    /** x5896 rock/iron materials accept a low-tier pick; shipped tags must allow actual survival loot. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileFourthHarvest")
    public static void pileFourthAuditSurvivalPickHarvestKeepsBricksAndDeviceKinds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = new BlockPos(125008, 180, 125008);
        level.getChunkAt(pos);
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "PileSurvivalPick"));
        player.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var spawned = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observe = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item)
                spawned.add(item);
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        var states = new java.util.ArrayList<BlockState>();
        states.add(ModBlocks.PILE_BRICK.get().defaultBlockState());
        for (var kind : Mk2PileDeviceBlock.Kind.values()) for (Direction facing : Direction.Plane.HORIZONTAL)
            states.add(ModBlocks.PILE_DEVICE.get().defaultBlockState().setValue(Mk2PileDeviceBlock.KIND, kind)
                    .setValue(Mk2PileDeviceBlock.FACING, facing));
        try {
            for (BlockState state : states) {
                for (boolean pick : new boolean[]{true, false}) {
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                            new ItemStack(pick ? Items.WOODEN_PICKAXE : Items.WOODEN_AXE));
                    spawned.clear();
                    assertTrue(player.gameMode.destroyBlock(pos), "actual survival block removal: " + state);
                    if (pick) {
                        assertEquals(1, spawned.size(), "low-tier pick must recover one source block: " + state);
                        ItemStack output = spawned.get(0).getItem();
                        assertTrue(output.is(state.getBlock().asItem()) && output.getCount() == 1, "one matching block drop");
                        if (state.is(ModBlocks.PILE_DEVICE.get())) assertTrue(
                                com.hbm.ntm.item.Mk2PileDeviceBlockItem.kind(output) == state.getValue(Mk2PileDeviceBlock.KIND),
                                "survival loot retains source device subtype");
                    } else assertTrue(spawned.isEmpty(), "wooden axe must not harvest source rock/iron");
                    spawned.forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
            for (var role : Mk2PileStructureBlock.Role.values()) {
                BlockState state = ModBlocks.PILE_BLOCK.get().defaultBlockState().setValue(Mk2PileStructureBlock.ROLE, role);
                assertTrue(new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state)
                                && new ItemStack(Items.NETHERITE_PICKAXE).isCorrectToolForDrops(state),
                        "converted pile keeps source pick effectiveness for role " + role);
                assertTrue(!new ItemStack(Items.WOODEN_AXE).isCorrectToolForDrops(state)
                                && !ItemStack.EMPTY.isCorrectToolForDrops(state), "converted pile still requires a pick");
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);
            spawned.forEach(net.minecraft.world.entity.Entity::discard);
            level.removeBlock(pos, false);
            player.discard();
        }
        helper.succeed();
    }

    /** Old setResistance(10) is an actual blast resistance of 10 * 3 / 5, not 10. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "mk2PileFourthProperties")
    public static void pileFourthAuditKeepsActualLegacyHardnessAndBlastResistance(GameTestHelper helper) {
        var blocks = List.of(ModBlocks.PILE_BRICK.get(), ModBlocks.PILE_BLOCK.get(), ModBlocks.PILE_DEVICE.get());
        float[] hardness = {5F, 15F, 5F};
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            assertEquals(hardness[i], block.defaultBlockState().getDestroySpeed(helper.getLevel(), pos), "source hardness");
            assertEquals(6D, block.getExplosionResistance(), "source actual resistance: " + block);
            assertTrue(block.defaultBlockState().getMapColor(helper.getLevel(), pos)
                            == (i == 0 ? net.minecraft.world.level.material.MapColor.STONE
                            : net.minecraft.world.level.material.MapColor.METAL), "source rock/iron map color");
            assertTrue(block.defaultBlockState().getSoundType() == net.minecraft.world.level.block.SoundType.METAL,
                    "registered source metal step sound");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileExplosionWorld", timeoutTicks = 400)
    public static void pileExplosionAuditFullCubesActuallyBreakBurnAndDamageEntities(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var blasts = new java.util.ArrayList<net.minecraft.world.level.Explosion>();
        var fragments = new java.util.ArrayList<com.hbm.ntm.entity.projectile.BulletProjectileEntity>();
        int[] ejected = {0};
        java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Detonate> detonate = event -> {
            if (event.getLevel() == level) blasts.add(event.getExplosion());
        };
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> join = event -> {
            if (event.getLevel() != level) return;
            if (event.getEntity() instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet
                    && bullet.config() == com.hbm.ntm.bullet.LegacyBulletConfigs.PILE_DEBRIS) fragments.add(bullet);
            if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item
                    && item.getItem().getOrCreateTag().getBoolean("pileExplosionOwner")) ejected[0] += item.getItem().getCount();
        };
        var radius = net.minecraft.world.level.Explosion.class.getDeclaredField("radius"); radius.setAccessible(true);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(detonate);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(join);
        int fixture = 0;
        try {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockPos pos = new BlockPos(126000 + fixture * 128, fixture++ % 2 == 0 ? -32 : 180, 126000);
                Direction right = facing.getClockWise();
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
                for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++)
                    level.setBlock(pos.offset(x, -3, z), net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_ALL);
                var members = new java.util.ArrayList<BlockPos>();
                for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = 0; z < 5; z++) {
                    BlockPos target = pos.relative(right, x).relative(facing, z).above(y);
                    members.add(target);
                    level.setBlock(target, ModBlocks.PILE_BRICK.get().defaultBlockState(), Block.UPDATE_ALL);
                }
                ((com.hbm.ntm.block.Mk2PileBrickBlock) ModBlocks.PILE_BRICK.get()).onToolUse(level, null, pos,
                        facing.getOpposite(), net.minecraft.world.phys.Vec3.atCenterOf(pos),
                        com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL);
                var core = (Mk2PileCoreBlockEntity) level.getBlockEntity(pos);
                assertTrue(core != null, "real complete cube forms before explosion");
                var witness = net.minecraft.world.entity.EntityType.COW.create(level);
                var center = new net.minecraft.world.phys.Vec3(pos.getX() + .5D, pos.getY() + 2D, pos.getZ() + .5D)
                        .add(facing.getStepX() * 2D, 0, facing.getStepZ() * 2D);
                witness.setPos(center.x, center.y + 2D, center.z); witness.setNoAi(true); level.addFreshEntity(witness);
                try {
                    for (int offset : new int[]{-1, 1}) {
                        BlockPos entry = pos.relative(right, offset);
                        assertTrue(core.drillChannel(entry, facing), "real nonintersecting fuel channel");
                        ItemStack rod = new ItemStack(ModItems.PILE_ROD.get());
                        rod.setDamageValue(Mk2PileRodItem.RodType.WASTE.ordinal());
                        rod.getOrCreateTag().putBoolean("pileExplosionOwner", true);
                        assertTrue(core.loadFuelRod(entry, rod), "actual fuel owner enters pile");
                    }
                    blasts.clear(); fragments.clear(); ejected[0] = 0;
                    var disk = core.saveWithoutMetadata();
                    var fuel = disk.getList("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND);
                    for (int i = 0; i < fuel.size(); i++) fuel.getCompound(i).putDouble("heat", 800D / .999D);
                    core.load(disk);
                    Mk2PileCoreBlockEntity.serverTick(level, pos, core.getBlockState(), core);
                    assertEquals(800D, core.highestHeat(), "800 after passive cooling is safe");
                    assertTrue(blasts.isEmpty() && !core.isRemoved(), "no premature blast");
                    disk = core.saveWithoutMetadata(); fuel = disk.getList("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND);
                    for (int i = 0; i < fuel.size(); i++) {
                        fuel.getCompound(i).putDouble("heat", 799D);
                        fuel.getCompound(i).putDouble("incoming", 100D);
                    }
                    core.load(disk);
                    Mk2PileCoreBlockEntity.serverTick(level, pos, core.getBlockState(), core);
                    assertTrue(core.highestHeat() > 800D && core.isRemoved(), "actual fuel reaction heat triggers teardown");
                    assertEquals(1, blasts.size(), "one primary blast");
                    var blast = blasts.get(0);
                    assertEquals(15D, radius.getFloat(blast), "primary strength15");
                    assertTrue(blast.getPosition().distanceToSqr(center) < 1E-12, "source mean-channel explosion center");
                    assertEquals(2, ejected[0], "each loaded rod ejected once before destructive blast");
                    assertEquals(15, fragments.size(), "fifteen actual fragment entities");
                    for (var fragment : fragments) {
                        assertEquals(100D, fragment.overrideDamage, "fragment source damage100");
                        assertTrue(fragment.getDeltaMovement().y > 0D && fragment.position().distanceToSqr(center.add(0, 1, 0)) < 1E-12,
                                "fragment starts one above blast and flies upward");
                    }
                    long destroyed = members.stream().filter(p -> !level.getBlockState(p).is(ModBlocks.PILE_BLOCK.get())
                            && !level.getBlockState(p).is(ModBlocks.PILE_BRICK.get())).count();
                    long fires = java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(pos.offset(-12, -2, -12),
                            pos.offset(12, 5, 12)).spliterator(), false)
                            .filter(p -> level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.FIRE)).count();
                    assertTrue(destroyed > 20, "real blast destroys pile volume, not just core");
                    assertTrue(fires > 0, "primary incendiary blast actually ignites terrain");
                    assertTrue(witness.getHealth() < witness.getMaxHealth(), "exposed nearby living entity takes actual blast damage");
                    assertTrue(!Mk2PileCoreBlockEntity.isMeltdownInProgress(), "global teardown guard resets");
                    HbmNtm.LOGGER.info("PILE_EXPLOSION_WORLD facing={} y={} heat={} destroyed={} fire={} fragments={} witnessHealth={}",
                            facing, pos.getY(), core.highestHeat(), destroyed, fires, fragments.size(), witness.getHealth());
                } finally {
                    witness.discard(); fragments.forEach(net.minecraft.world.entity.Entity::discard);
                    core.ejectFuel();
                    for (BlockPos target : members) level.removeBlock(target, false);
                    for (BlockPos target : BlockPos.betweenClosed(pos.offset(-12, -3, -12), pos.offset(12, 5, 12)))
                        level.removeBlock(target, false);
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(pos).inflate(35)).forEach(net.minecraft.world.entity.Entity::discard);
                }
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(detonate);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(join);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileExplosionFragment", timeoutTicks = 200)
    public static void pileExplosionAuditFragmentActualImpactBurnsWithoutTerrainDestruction(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        BlockPos pos = new BlockPos(126800, 180, 126000);
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
        var solids = new java.util.ArrayList<BlockPos>();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) solids.add(pos.offset(x, -1, z));
        for (int y = 0; y <= 3; y++) for (int z = -2; z <= 2; z++) solids.add(pos.offset(2, y, z));
        for (BlockPos target : solids) level.setBlock(target, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        var cow = net.minecraft.world.entity.EntityType.COW.create(level);
        cow.setPos(pos.getX() + .5D, pos.getY(), pos.getZ() + 3D); cow.setNoAi(true); level.addFreshEntity(cow);
        var blasts = new java.util.ArrayList<net.minecraft.world.level.Explosion>();
        java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Detonate> observe = event -> {
            if (event.getLevel() == level) blasts.add(event.getExplosion());
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        var plan = com.hbm.ntm.bullet.BulletLaunchUtil.directedMk4LaunchPlan(com.hbm.ntm.bullet.LegacyBulletConfigs.PILE_DEBRIS,
                net.minecraft.world.phys.Vec3.atCenterOf(pos), new net.minecraft.world.phys.Vec3(1, 0, 0), 1F, 0F, level.random);
        var fragment = com.hbm.ntm.entity.projectile.BulletProjectileEntity.fromLaunchPlan(level, plan, null);
        fragment.overrideDamage = 100F; level.addFreshEntity(fragment);
        try {
            for (int tick = 0; tick < 5 && !fragment.isRemoved(); tick++) fragment.tick();
            assertTrue(fragment.isRemoved(), "actual projectile tick collision terminates debris");
            assertEquals(1, blasts.size(), "single secondary explosion from actual collision");
            var radius = net.minecraft.world.level.Explosion.class.getDeclaredField("radius"); radius.setAccessible(true);
            assertEquals(5D, radius.getFloat(blasts.get(0)), "fragment strength5");
            for (BlockPos target : solids) assertTrue(level.getBlockState(target).is(net.minecraft.world.level.block.Blocks.STONE),
                    "secondary blast preserves solid terrain");
            long fires = java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(pos.offset(-6, 0, -6),
                    pos.offset(6, 4, 6)).spliterator(), false)
                    .filter(p -> level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.FIRE)).count();
            assertTrue(fires > 0, "secondary explosion actually starts fire");
            assertTrue(cow.getHealth() < cow.getMaxHealth(), "secondary blast damages nearby entity");
            HbmNtm.LOGGER.info("PILE_FRAGMENT_IMPACT blasts={} preservedSolids={} fire={} witnessHealth={}",
                    blasts.size(), solids.size(), fires, cow.getHealth());
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);
            fragment.discard(); cow.discard();
            for (BlockPos target : BlockPos.betweenClosed(pos.offset(-6, -1, -6), pos.offset(6, 4, 6))) level.removeBlock(target, false);
        }
        helper.succeed();
    }

    private static void fillDummyLine(ServerLevel level, BlockPos start, Direction direction, int length) {
        for (int index = 0; index < length; index++) {
            setRole(level, start.relative(direction, index), Mk2PileStructureBlock.Role.DUMMY);
        }
    }

    private static void setRole(ServerLevel level, BlockPos pos, Mk2PileStructureBlock.Role role) {
        BlockState state = ModBlocks.PILE_BLOCK.get().defaultBlockState().setValue(Mk2PileStructureBlock.ROLE, role);
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    private static void assertRole(ServerLevel level, BlockPos pos, Mk2PileStructureBlock.Role expected, String message) {
        BlockState state = level.getBlockState(pos);
        assertTrue(state.is(ModBlocks.PILE_BLOCK.get()) && state.getValue(Mk2PileStructureBlock.ROLE) == expected, message);
    }

    private static void assertEquals(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertEquals(String expected, String actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected '" + expected + "', got '" + actual + "'");
        }
    }

    private static void assertEquals(double expected, double actual, String message) {
        if (Double.compare(expected, actual) != 0) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertContains(String[] values, String expected, String message) {
        for (String value : values) {
            if (expected.equals(value)) {
                return;
            }
        }
        throw new AssertionError(message + ": missing " + expected);
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
