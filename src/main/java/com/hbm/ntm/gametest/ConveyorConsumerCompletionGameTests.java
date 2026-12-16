package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.conveyor.ConveyorMath;
import com.hbm.ntm.block.ConveyorPressBlock;
import com.hbm.ntm.block.CraneLogisticsBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.conveyor.ConveyorBlock;
import com.hbm.ntm.blockentity.ArcWelderBlockEntity;
import com.hbm.ntm.blockentity.ConveyorPressBlockEntity;
import com.hbm.ntm.blockentity.CraneLogisticsBlockEntity;
import com.hbm.ntm.entity.item.MovingItemEntity;
import com.hbm.ntm.multiblock.LegacyMultiblockPlaceable;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Real consumer and item-priority regressions against the 1.7.10 source. */
@PrefixGameTestTemplate(false)
public final class ConveyorConsumerCompletionGameTests {
    private ConveyorConsumerCompletionGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace",
            batch = "arcWelderCraneBelts", timeoutTicks = 340)
    public static void arcWelderCraneBeltsFeedColorsAndDeliverMotors(GameTestHelper helper) {
        record Line(ArcWelderBlockEntity welder, int wireSlot, int plateSlot, BarrelBlockEntity wires,
                BarrelBlockEntity plates, BarrelBlockEntity products, IEnergyStorage power, AABB area) {}
        var level = helper.getLevel();
        var wire = ModItems.legacyItem("wire_dense_mingrade").get();
        var plate = ModItems.STEEL_PLATE.get();
        var lines = new ArrayList<Line>();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int index = lines.size();
            // Keep all four lines inside the chunks GameTest forces around the structure origin.
            var core = helper.absolutePos(new BlockPos(9 + index % 2 * 20, 5, 8 + index / 2 * 16));
            var state = ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState()
                    .setValue(HorizontalMachineBlock.FACING, facing);
            level.setBlockAndUpdate(core, state);
            ((LegacyMultiblockPlaceable) state.getBlock()).completeDirectMultiblockPlacement(
                    level, core, state, null, new ItemStack(state.getBlock()));
            helper.assertTrue(MultiblockHelper.isCoreLayoutComplete(level, core), "formed welder " + facing);
            var welder = (ArcWelderBlockEntity) level.getBlockEntity(core);
            var back = core.relative(facing.getOpposite());
            var right = facing.getClockWise();
            // Red, yellow, green run in reverse order on the opposite side.
            var frontPorts = List.of(core.relative(right), core, core.relative(right.getOpposite()));
            var backPorts = List.of(back.relative(right.getOpposite()), back, back.relative(right));
            int wireSlot = index % 3;
            int plateSlot = (wireSlot + 1) % 3;
            var wirePort = frontPorts.get(wireSlot);
            var platePort = frontPorts.get(plateSlot);
            var outlet = backPorts.get(wireSlot);
            helper.assertTrue(ConveyorMath.enterableAt(level, wirePort) == null
                    && ConveyorMath.enterableAt(level, platePort) == null,
                    "a bare belt cannot feed a welder without an inserter " + facing);
            var wires = placeBeltBarrel(level, wirePort.relative(facing, 5));
            var plates = placeBeltBarrel(level, platePort.relative(facing, 5));
            var products = placeBeltBarrel(level, outlet.relative(facing.getOpposite(), 5));
            placeCraneBelt(level, wires.getBlockPos(), facing.getOpposite());
            placeCraneBelt(level, plates.getBlockPos(), facing.getOpposite());
            placeCraneBelt(level, outlet, facing.getOpposite());
            wires.setItem(0, new ItemStack(wire, 2));
            plates.setItem(0, new ItemStack(plate, 2));
            var power = level.getBlockEntity(back.above()).getCapability(ForgeCapabilities.ENERGY, facing)
                    .orElseThrow(AssertionError::new);
            lines.add(new Line(welder, wireSlot, plateSlot, wires, plates, products, power, new AABB(core).inflate(7)));
        }

        // Extractors eject one item every 20 ticks. Two ordinary belts keep it in transit for over 30 ticks.
        helper.startSequence().thenIdle(25).thenExecute(() -> {
            for (var line : lines) {
                var loads = level.getEntitiesOfClass(MovingItemEntity.class, line.area());
                helper.assertTrue(loads.stream().anyMatch(load -> load.getItemStack().is(wire))
                        && loads.stream().anyMatch(load -> load.getItemStack().is(plate)),
                        "both input belts carry real items at " + line.welder().getBlockPos());
            }
        }).thenIdle(75).thenExecute(() -> {
            for (var line : lines) {
                var items = line.welder().getItems();
                helper.assertTrue(line.wires().isEmpty() && line.plates().isEmpty() && line.products().isEmpty()
                        && ItemStack.matches(items.getStackInSlot(line.wireSlot()), new ItemStack(wire, 2))
                        && ItemStack.matches(items.getStackInSlot(line.plateSlot()), new ItemStack(plate, 2))
                        && items.getStackInSlot((line.plateSlot() + 1) % 3).isEmpty()
                        && items.getStackInSlot(ArcWelderBlockEntity.SLOT_OUTPUT).isEmpty(),
                        "inserters fill their colors and the reverse extractor leaves inputs alone at "
                                + line.welder().getBlockPos());
            }
        }).thenExecuteFor(100, () -> {
            for (var line : lines) {
                helper.assertTrue(line.power().receiveEnergy(400, false) == 400,
                        "the upper power port supplies a full motor tick at " + line.welder().getBlockPos());
            }
        }).thenIdle(25).thenExecute(() -> {
            for (var line : lines) {
                helper.assertTrue(!level.getEntitiesOfClass(MovingItemEntity.class, line.area(),
                        load -> load.getItemStack().is(ModItems.MOTOR.get())).isEmpty(),
                        "the extractor sends a motor onto the return belt at " + line.welder().getBlockPos());
            }
        }).thenIdle(75).thenExecute(() -> {
            for (var line : lines) {
                var welder = line.welder();
                helper.assertTrue(ItemStack.matches(line.products().getItem(0), new ItemStack(ModItems.MOTOR.get(), 2))
                        && welder.getPower() == 0 && welder.getProgress() == 0,
                        "one motor batch reaches its barrel at " + welder.getBlockPos());
                // World generation can drop unrelated items (e.g. pointed dripstone) below the line.
                var spills = level.getEntitiesOfClass(ItemEntity.class, line.area(), entity -> {
                    var stack = entity.getItem();
                    return stack.is(wire) || stack.is(plate) || stack.is(ModItems.MOTOR.get());
                });
                helper.assertTrue(spills.isEmpty() && level.getEntitiesOfClass(MovingItemEntity.class, line.area()).isEmpty(),
                        "no inputs or products spilled or left in transit at " + welder.getBlockPos() + " " + spills);
                for (int slot = 0; slot < welder.getItems().getSlots(); slot++) {
                    helper.assertTrue(welder.getItems().getStackInSlot(slot).isEmpty(), "welder slot cleared " + slot);
                }
                for (int slot = 1; slot < line.products().getContainerSize(); slot++) {
                    helper.assertTrue(line.products().getItem(slot).isEmpty(), "no additional deliveries " + slot);
                }
            }
        }).thenSucceed();
    }

    private static BarrelBlockEntity placeBeltBarrel(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        return (BarrelBlockEntity) level.getBlockEntity(pos);
    }

    private static void placeCraneBelt(ServerLevel level, BlockPos source, Direction travel) {
        // The extractor sends toward its facing. The inserter faces the incoming belt.
        level.setBlockAndUpdate(source.relative(travel), ModBlocks.CRANE_EXTRACTOR.get().defaultBlockState()
                .setValue(CraneLogisticsBlock.FACING, travel));
        var belt = ((ConveyorBlock) ModBlocks.CONVEYOR.get())
                .stateFromLegacyMetadata(travel.getOpposite().get3DDataValue());
        level.setBlockAndUpdate(source.relative(travel, 2), belt);
        level.setBlockAndUpdate(source.relative(travel, 3), belt);
        level.setBlockAndUpdate(source.relative(travel, 4), ModBlocks.CRANE_INSERTER.get().defaultBlockState()
                .setValue(CraneLogisticsBlock.FACING, travel.getOpposite()));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "conveyorConsumerCompletion")
    public static void settingsToolRunsBeforeCraneActivationAndConsumesAnEmptyTool(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getMainHandItem();
        boolean previousSneak = player.isShiftKeyDown();
        BlockPos source = helper.absolutePos(new BlockPos(4, 3, 4));
        BlockPos target = source.east(3);
        var block = (CraneLogisticsBlock) ModBlocks.CRANE_EXTRACTOR.get();
        var state = block.defaultBlockState().setValue(CraneLogisticsBlock.FACING, Direction.WEST);
        try {
            level.setBlock(source, state, Block.UPDATE_ALL);
            level.setBlock(target, state, Block.UPDATE_ALL);
            ItemStack stack = new ItemStack(ModItems.SETTINGS_TOOL.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            player.setShiftKeyDown(false);
            var hit = new BlockHitResult(Vec3.atCenterOf(source), Direction.UP, source, false);
            var previousMenu = player.containerMenu;
            require(player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                    hit).consumesAction(),
                    "an unconfigured settings tool reserves the legacy pre-activation interaction");
            require(!stack.hasTag(), "empty paste neither invents settings nor changes source");
            require(player.containerMenu == previousMenu, "empty tool does not open the crane menu");
            player.setShiftKeyDown(true);
            require(player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                    hit).consumesAction() && stack.hasTag(),
                    "shift pre-activation copies actual crane settings");
            stack.getOrCreateTag().putInt("copyIndex", 1);
            player.setShiftKeyDown(false);
            var destination = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
            for (int repeat = 0; repeat < 2; repeat++) {
                require(player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                        destination).consumesAction(),
                        "ordinary pre-activation paste prevents crane menu interception");
                require(player.containerMenu == previousMenu, "configured paste does not open the crane menu");
                var crane = (CraneLogisticsBlockEntity) level.getBlockEntity(target);
                require(crane.getInputSide() == Direction.WEST && crane.getOutputSide() == Direction.EAST,
                        "repeated actual tool paste keeps exact source ports");
            }
        } finally {
            level.removeBlock(source, false);
            level.removeBlock(target, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(previousSneak);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "conveyorConsumerCompletion")
    public static void conveyorPressConsumesCreativeStampAndCompletesExactLegacyStroke(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getMainHandItem();
        boolean creative = player.getAbilities().instabuild;
        BlockPos pos = helper.absolutePos(new BlockPos(8, 3, 4));
        var block = (ConveyorPressBlock) ModBlocks.MACHINE_CONVEYOR_PRESS.get();
        var state = block.defaultBlockState();
        AABB area = new AABB(pos).inflate(2);
        ConveyorPressBlockEntity press = null;
        try {
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 3, 1))) {
                level.setBlock(clear, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            block.completeDirectMultiblockPlacement(level, pos, state, player, new ItemStack(block));
            press = (ConveyorPressBlockEntity) level.getBlockEntity(pos);
            ItemStack stamp = new ItemStack(ModItems.IRON_PLATE_STAMP.get());
            stamp.setDamageValue(stamp.getMaxDamage() - 1);
            stamp.getOrCreateTag().putBoolean("Unbreakable", true);
            player.setItemInHand(InteractionHand.MAIN_HAND, stamp);
            player.getAbilities().instabuild = true;
            require(block.use(state, level, pos, player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false)).consumesAction(),
                    "creative player installs the actual legacy stamp");
            require(stamp.isEmpty() && !press.getStamp().isEmpty(), "creative installation still consumes one stamp");
            press.setPower(2000);
            Vec3 center = new Vec3(pos.getX() + .5D, pos.getY() + 1.25D, pos.getZ() + .5D);
            MovingItemEntity bulk = new MovingItemEntity(level, new ItemStack(Items.IRON_INGOT, 2));
            bulk.setPos(center);
            level.addFreshEntity(bulk);
            for (int tick = 0; tick < 8; tick++) ConveyorPressBlockEntity.serverTick(level, pos, state, press);
            require(press.getPower() == 2000 && press.saveWithoutMetadata().getDouble("press") == 0,
                    "a multi-item conveyor stack cannot start a press stroke");
            bulk.discard();
            MovingItemEntity single = new MovingItemEntity(level, new ItemStack(Items.IRON_INGOT));
            single.setPos(center);
            level.addFreshEntity(single);
            for (int tick = 0; tick < 8; tick++) ConveyorPressBlockEntity.serverTick(level, pos, state, press);
            require(single.isRemoved() && press.getPower() == 1200,
                    "eight extension ticks consume the single item and exactly 800 HE");
            List<MovingItemEntity> outputs = level.getEntitiesOfClass(MovingItemEntity.class, area,
                    entity -> !entity.isRemoved());
            require(outputs.size() == 1 && outputs.get(0).getItemStack().is(ModItems.IRON_PLATE.get()),
                    "the real single item produces the loaded plate recipe output exactly once");
            require(press.getStamp().isEmpty(), "last-use stamp breaks by raw source wear despite Unbreakable NBT");
            for (int tick = 0; tick < 5; tick++) ConveyorPressBlockEntity.serverTick(level, pos, state, press);
            require(press.getPower() == 1200 && press.saveWithoutMetadata().getDouble("press") == 1,
                    "five bottom-delay ticks consume no HE and hold full extension");
            for (int tick = 0; tick < 8; tick++) ConveyorPressBlockEntity.serverTick(level, pos, state, press);
            require(press.getPower() == 400 && press.saveWithoutMetadata().getDouble("press") == 0,
                    "retraction completes without a stamp and costs the other 800 HE");
        } finally {
            for (MovingItemEntity item : level.getEntitiesOfClass(MovingItemEntity.class, area)) item.discard();
            level.removeBlock(pos, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.getAbilities().instabuild = creative;
        }
        helper.succeed();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "conveyorConsumerCompletion")
    public static void conveyorStampRemovalDropsAtSourceClickedTopWithoutTileDropGate(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var inventory = player.getInventory();
        var savedItems = java.util.stream.IntStream.range(0, inventory.getContainerSize())
                .mapToObj(slot -> inventory.getItem(slot).copy()).toList();
        boolean creative = player.getAbilities().instabuild;
        boolean tileDrops = level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        BlockPos pos = helper.absolutePos(new BlockPos(14, 3, 4));
        BlockPos clicked = pos.above();
        AABB area = new AABB(pos).inflate(3);
        try {
            player.getAbilities().instabuild = false;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                inventory.setItem(slot, new ItemStack(Items.STONE, 64));
            }
            level.setBlock(pos, ModBlocks.MACHINE_CONVEYOR_PRESS.get().defaultBlockState(), Block.UPDATE_ALL);
            var press = (ConveyorPressBlockEntity) level.getBlockEntity(pos);
            ItemStack stamp = new ItemStack(ModItems.IRON_PLATE_STAMP.get());
            stamp.setDamageValue(5);
            stamp.getOrCreateTag().putString("source_removal", "one-stamp");
            ItemStack expected = stamp.copy();
            require(press.installStamp(stamp, false), "fixture installs the actual source stamp");
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS)
                    .set(false, level.getServer());
            require(press.removeStamp(player, clicked) && press.getStamp().isEmpty(),
                    "full-inventory removal clears the installed stamp once");
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area);
            require(drops.size() == 1 && ItemStack.matches(expected, drops.get(0).getItem()),
                    "manual stamp removal preserves the item, wear and NBT even with doTileDrops false");
            require(drops.get(0).position().distanceToSqr(new Vec3(clicked.getX() + .5D,
                    clicked.getY() + 1.0D, clicked.getZ() + .5D)) < 1.0E-12D,
                    "stamp falls from the clicked block's top, as MachineConveyorPress.onScrew specifies");
        } finally {
            for (var drop : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) drop.discard();
            level.removeBlock(pos, false);
            for (int slot = 0; slot < savedItems.size(); slot++) inventory.setItem(slot, savedItems.get(slot));
            player.getAbilities().instabuild = creative;
            level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS)
                    .set(tileDrops, level.getServer());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "conveyorRecipeCompletion")
    public static void conveyorUpgradesAcceptRouteSelectedWandsAndRejectOtherTypes(GameTestHelper helper) {
        var level = helper.getLevel();
        for (String name : List.of("double", "express", "triple")) {
            var recipe = level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(
                    HbmNtm.MOD_ID, "tools/conveyor_wand_" + name)).orElseThrow();
            int matched = 0;
            for (var ingredient : recipe.getIngredients()) {
                ItemStack[] examples = ingredient.getItems();
                if (examples.length == 0 || !examples[0].is(ModItems.CONVEYOR_WAND.get())) continue;
                matched++;
                ItemStack selected = examples[0].copy();
                selected.getOrCreateTag().putLong("Start", 12345678);
                selected.getOrCreateTag().putString("StartSide", "east");
                selected.getOrCreateTag().putInt("Count", 3);
                require(ingredient.test(selected), "loaded " + name + " recipe accepts unrelated selection NBT");
                var expected = com.hbm.ntm.item.ConveyorWandItem.getType(selected);
                if (expected == com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType.REGULAR) {
                    require(ingredient.test(new ItemStack(ModItems.CONVEYOR_WAND.get())),
                            "untagged wand retains source regular metadata");
                }
                for (var type : com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType.values()) {
                    ItemStack candidate = com.hbm.ntm.item.ConveyorWandItem.createStack(ModItems.CONVEYOR_WAND.get(), type, 1);
                    require(ingredient.test(candidate) == (type == expected),
                            "loaded recipe still rejects every other source conveyor variant");
                }
            }
            require(matched > 0, "loaded upgrade has source wand input slots");
            var result = recipe.getResultItem(level.registryAccess());
            require(com.hbm.ntm.item.ConveyorWandItem.getType(result).name().equalsIgnoreCase(name)
                            && result.getCount() == (name.equals("express") ? 8 : 1),
                    "loaded upgrade output keeps source variant and yield");
        }
        helper.succeed();
    }
}
