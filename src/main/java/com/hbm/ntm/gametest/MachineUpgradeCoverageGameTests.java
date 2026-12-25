package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.ElectricPressBlockEntity;
import com.hbm.ntm.blockentity.ElectrolyserBlockEntity;
import com.hbm.ntm.blockentity.ExcavatorBlockEntity;
import com.hbm.ntm.blockentity.ExposureChamberBlockEntity;
import com.hbm.ntm.blockentity.MiningLaserBlockEntity;
import com.hbm.ntm.blockentity.SolderingStationBlockEntity;
import com.hbm.ntm.energy.HbmChargeableItem;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.DrillbitItem;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.ExcavatorMenu;
import com.hbm.ntm.menu.MiningLaserMenu;
import com.hbm.ntm.network.HbmLegacyBufPacketReceiver;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.SolderingStationRecipe;
import com.hbm.ntm.recipe.SolderingStationRecipeRuntime;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.ForgeRegistries;

/** Checks that real machine parameters use every dedicated upgrade slot. */
@PrefixGameTestTemplate(false)
public final class MachineUpgradeCoverageGameTests {
    private static final List<UpgradeType> PROCESSING_TYPES =
            List.of(UpgradeType.SPEED, UpgradeType.POWER, UpgradeType.OVERDRIVE);

    private MachineUpgradeCoverageGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerRecipes")
    public static void minerRecipesAcceptRealIngredientsForBothMachinesEveryBitAndEveryUpgrade(GameTestHelper helper) {
        var recipes = new java.util.LinkedHashMap<String, String>();
        recipes.put("assembly_machine/excavator", "machine_excavator");
        recipes.put("assembly_machine/mining_laser", "machine_mining_laser");
        for (var bit : ModItems.DRILLBIT_ITEMS) {
            String id = bit.getId().getPath();
            recipes.put("assembly_machine/" + id, id);
        }
        for (int tier = 1; tier <= 3; tier++) {
            recipes.put("assembly_machine/overdrive" + tier, "upgrade_overdrive_" + tier);
            for (String type : List.of("speed", "power", "effect", "fortune")) {
                String id = "upgrade_" + type + "_" + tier;
                recipes.put("soldering_station/" + id, id);
            }
        }
        for (String type : List.of("smelter", "shredder", "centrifuge", "crystallizer")) {
            recipes.put("parts/upgrade_" + type, "upgrade_" + type);
        }
        recipes.put("parts/upgrade_nullifier_shaped", "upgrade_nullifier");
        recipes.put("control/upgrade_screm", "upgrade_screm");
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        recipes.forEach((path, output) -> {
            var id = new ResourceLocation(HbmNtm.MOD_ID, path);
            var recipe = level.getRecipeManager().byKey(id).orElseThrow(() -> new AssertionError("Missing " + id));
            var result = recipe.getResultItem(level.registryAccess());
            check(!result.isEmpty() && new ResourceLocation(HbmNtm.MOD_ID, output).equals(ForgeRegistries.ITEMS.getKey(result.getItem())),
                    "Wrong miner recipe output for " + id + " got " + result);
            if (recipe instanceof GenericMachineRecipe assembly) {
                check(assembly.matchesItemInputs(new SimpleContainer(samples(id, assembly.getItemInputs()))), "Assembly " + id);
            } else if (recipe instanceof SolderingStationRecipe station) {
                var solder = samples(id, station.solder());
                check(SolderingStationRecipeRuntime.find(level, samples(id, station.toppings()), samples(id, station.pcb()),
                        solder.length == 0 ? ItemStack.EMPTY : solder[0]) == station, "Soldering station " + id);
            } else if (recipe instanceof ShapedRecipe shaped) {
                var grid = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
                for (int i = 0; i < shaped.getIngredients().size(); i++) {
                    var ingredient = shaped.getIngredients().get(i);
                    if (ingredient.isEmpty()) continue;
                    var sample = java.util.Arrays.stream(ingredient.getItems()).filter(stack -> !stack.is(Items.BARRIER)
                            && !stack.isEmpty() && ingredient.test(stack)).findFirst()
                            .orElseThrow(() -> new AssertionError("Empty crafting ingredient in " + id + " " + ingredient.toJson()));
                    grid.setItem(i / shaped.getWidth() * 3 + i % shaped.getWidth(), sample.copy());
                }
                check(shaped.matches(grid, level) && ItemStack.matches(result, shaped.assemble(grid, level.registryAccess())),
                        "Crafting table " + id);
            } else throw new AssertionError("Unexpected miner recipe " + id);
        });
        helper.succeed();
    }

    private static ItemStack[] samples(ResourceLocation id, List<HbmIngredient> inputs) {
        return inputs.stream().map(input -> input.displayStacks().stream()
                .filter(stack -> input.canAccumulateInSlot(stack) && input.test(stack)).findFirst()
                .orElseThrow(() -> new AssertionError("No usable ingredient in " + id + " " + input)))
                .toArray(ItemStack[]::new);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerMenuUpgrades")
    public static void minerMenusRouteAllUpgradesAndDrillbitsThroughActualSlots(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var inventory = new net.minecraft.world.entity.player.Inventory(player);
        var laser = (MiningLaserBlockEntity) machine(helper, ModBlocks.MACHINE_MINING_LASER.get());
        var laserMenu = new MiningLaserMenu(1, inventory, laser);
        var extra = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        laserMenu.appendLaserUpgradeInfo(extra);
        check(extra.size() == 7 && laserMenu.getValidUpgrades().get(UpgradeType.OVERDRIVE) == 9,
                "Laser panel includes fortune and six special upgrades alongside the real overdrive cap");
        var upgrades = new java.util.ArrayList<ItemStack>();
        for (var type : List.of(UpgradeType.SPEED, UpgradeType.EFFECT, UpgradeType.POWER,
                UpgradeType.OVERDRIVE, UpgradeType.FORTUNE)) {
            for (int tier = 1; tier <= 3; tier++) upgrades.add(upgrade(type, tier));
        }
        for (var item : List.of(ModItems.UPGRADE_CRYSTALLIZER, ModItems.UPGRADE_CENTRIFUGE, ModItems.UPGRADE_SHREDDER,
                ModItems.UPGRADE_SMELTER, ModItems.UPGRADE_NULLIFIER, ModItems.UPGRADE_SCREM)) {
            upgrades.add(new ItemStack(item.get()));
        }
        for (var stack : upgrades) {
            var upgrade = (com.hbm.ntm.item.ItemMachineUpgrade) stack.getItem();
            var type = upgrade.getUpgradeType();
            var info = new java.util.ArrayList<net.minecraft.network.chat.Component>();
            laserMenu.provideInfo(type, upgrade.getTier(), info, false);
            check(laserMenu.canProvideInfo(type, upgrade.getTier(), false) && info.size() >= 2
                    && !laserMenu.canProvideInfo(type, laserMenu.getValidUpgrades().get(type) + 1, false),
                    "Laser menu must describe supported tiers " + stack);
            for (int slot = 1; slot <= 8; slot++) {
                check(laserMenu.getSlot(slot).mayPlace(stack) && !laserMenu.getSlot(slot).mayPlace(new ItemStack(Items.DIRT)),
                        "Laser manual upgrade slot " + slot + " must accept " + stack);
                inventory.setItem(9, stack.copy());
                check(!laserMenu.quickMoveStack(player, 30).isEmpty() && inventory.getItem(9).isEmpty()
                        && ItemStack.matches(laser.getItems().getStackInSlot(slot), stack), "Laser shift-click " + stack);
            }
            clear(laser.getItems(), 1, 8);
        }
        var drill = (ExcavatorBlockEntity) machine(helper, ModBlocks.MACHINE_EXCAVATOR.get());
        var drillMenu = new ExcavatorMenu(2, inventory, drill);
        for (var type : List.of(UpgradeType.SPEED, UpgradeType.EFFECT, UpgradeType.POWER)) {
            for (int tier = 1; tier <= 3; tier++) {
                for (int slot = 2; slot <= 3; slot++) {
                    var stack = upgrade(type, tier);
                    inventory.setItem(9, stack.copy());
                    check(!drillMenu.quickMoveStack(player, 14).isEmpty() && inventory.getItem(9).isEmpty()
                            && ItemStack.matches(drill.getItems().getStackInSlot(slot), stack), "Excavator shift-click " + stack);
                }
                clear(drill.getItems(), 2, 3);
            }
        }
        var enabled = new CompoundTag();
        enabled.putBoolean("veinminer", true);
        enabled.putBoolean("silktouch", true);
        drill.receiveControl(enabled);
        int[] fortune = {0, 2, 0, 3, 1, 4, 1, 4, 1, 4};
        double[] speed = {1, 1.2, 1.5, 2, 2.5};
        for (int i = 0; i < fortune.length; i++) {
            var stack = new ItemStack(ModItems.DRILLBIT_ITEMS.get(i).get());
            inventory.setItem(9, stack);
            check(!drillMenu.quickMoveStack(player, 14).isEmpty() && drill.getInstalledDrillType() == DrillbitItem.Type.values()[i],
                    "Excavator drill slot accepts " + i);
            check(drill.getInstalledDrillType().tier() == i / 2 + 1 && drill.getFortuneLevel() == fortune[i]
                    && drill.canVeinMine() == (i >= 2) && drill.canSilkTouch() == (i == 1 || i >= 3)
                    && (double) call(drill, "effectiveDrillSpeed") == speed[i / 2], "Drillbit properties " + i);
            drill.getItems().setStackInSlot(4, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerGradeAndCaps")
    public static void minerTiersStackToMachineCapsAndSurviveReload(GameTestHelper helper) {
        var drill = (ExcavatorBlockEntity) machine(helper, ModBlocks.MACHINE_EXCAVATOR.get());
        drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_HSS.get()));
        verifyLifecycle(drill, 2, 3, List.of(UpgradeType.SPEED, UpgradeType.POWER, UpgradeType.EFFECT), host -> {
            call(host, "updateUpgrades");
            return List.of(((ExcavatorBlockEntity) host).getPowerConsumption(), call(host, "effectiveDrillSpeed"),
                    field(host, "radiusLevel"));
        });
        for (int speed = 0; speed <= 3; speed++) for (int power = 0; power <= 3; power++) {
            drill.getItems().setStackInSlot(2, speed == 0 ? ItemStack.EMPTY : upgrade(UpgradeType.SPEED, speed));
            drill.getItems().setStackInSlot(3, power == 0 ? ItemStack.EMPTY : upgrade(UpgradeType.POWER, power));
            call(drill, "updateUpgrades");
            check(drill.getPowerConsumption() == 10000 * (1 + speed) / (1 + power)
                    && (double) call(drill, "effectiveDrillSpeed") == 1.2 * (1 + speed / 2.0), "Drill speed and HE");
        }
        var laser = (MiningLaserBlockEntity) machine(helper, ModBlocks.MACHINE_MINING_LASER.get());
        for (var type : List.of(UpgradeType.SPEED, UpgradeType.POWER, UpgradeType.EFFECT, UpgradeType.FORTUNE, UpgradeType.OVERDRIVE)) {
            int cap = type == UpgradeType.OVERDRIVE ? 9 : type == UpgradeType.FORTUNE ? 3 : 12;
            for (int tier = 1; tier <= 3; tier++) {
                for (int slot = 1; slot <= 8; slot++) {
                    laser.getItems().setStackInSlot(slot, upgrade(type, tier));
                    var snapshot = laser.saveWithoutMetadata();
                    for (int step = 0; step < 3; step++) {
                        if (step == 1) laser.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                        if (step == 2) laser.load(snapshot);
                        call(laser, "updateUpgrades");
                        int expected = Math.min(cap, tier * (step == 1 ? slot - 1 : slot));
                        check(laser.getAdjustedConsumption() == 10000 + 625 * (type == UpgradeType.SPEED ? expected
                                : type == UpgradeType.POWER ? -expected : 0)
                                && laser.getWidth() == 3 + (type == UpgradeType.EFFECT ? expected * 4 : 0)
                                && field(laser, "overdriveLevel") == (type == UpgradeType.OVERDRIVE ? expected : 0)
                                && field(laser, "fortuneLevel") == (type == UpgradeType.FORTUNE ? expected : 0),
                                "Laser " + type + " tier " + tier + " slot " + slot + " step " + step);
                    }
                }
                clear(laser.getItems(), 1, 8);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerCycleProgress")
    public static void miningLaserProgressBelongsToCurrentBlockAcrossOverdriveAndRedstone(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var first = pos.below(2).west();
        var second = pos.below(2);
        var state = ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        try {
            for (var p : BlockPos.betweenClosed(second.offset(-1, 0, -1), second.offset(1, 0, 1))) {
                level.removeBlock(p, false);
            }
            level.setBlock(first, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(second, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            laser.getItems().setStackInSlot(8, upgrade(UpgradeType.OVERDRIVE, 3));
            laser.setPower(1_000_000);
            laser.handleLegacyButton(FakePlayerFactory.getMinecraft(level), 0, 0);
            for (int tick = 1; tick <= 2; tick++) {
                MiningLaserBlockEntity.serverTick(level, pos, state, laser);
                check(Math.abs(laser.getBreakProgress() - tick * 4.0 / 30.0) < 1E-6
                        && laser.getPower() == 1_000_000 - tick * 40000, "Each paid cycle advances the offset target once, tick " + tick);
            }
            level.removeBlock(first, false);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(laser.getTargetX() == second.getX() && Math.abs(laser.getBreakProgress() - 4.0 / 30) < 1E-6,
                    "Removing a target cannot transfer accumulated work to its neighbor, expected " + second + " got "
                            + new BlockPos(laser.getTargetX(), laser.getTargetY(), laser.getTargetZ())
                            + " progress=" + laser.getBreakProgress() + " HE=" + laser.getPower()
                            + " block=" + level.getBlockState(second));
            var saved = laser.saveWithoutMetadata();
            laser.load(saved);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(Math.abs(laser.getBreakProgress() - 8.0 / 30) < 1E-6, "Progress survives reload after a target switch");
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var signal = pos.relative(direction, 2);
                level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                MiningLaserBlockEntity.serverTick(level, pos, state, laser);
                check(laser.isOn() && laser.isRedstonePowered() && !laser.hasBeam() && laser.getPower() == 840000,
                        "Each side pauses without toggling or charging");
                level.removeBlock(signal, false);
            }
            laser.setPower(25000);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(laser.getPower() == 5000 && !laser.hasBeam() && !laser.isRedstonePowered(),
                    "Only two of four cycles are affordable after clearing redstone");
            check(Math.abs(laser.getBreakProgress() - 10.0 / 30) < 1E-6, "Pausing the same block keeps its work");
            laser.setPower(200000);
            saved = laser.saveWithoutMetadata();
            level.setBlock(second, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
            laser.load(saved);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(Math.abs(laser.getBreakProgress() - 4.0 / 750) < 1E-6,
                    "A replacement at the same coordinates cannot inherit the previous block's work");
            level.setBlock(second, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(Math.abs(laser.getBreakProgress() - 4.0 / 30) < 1E-6, "A live replacement starts fresh");
            level.setBlock(second, Blocks.OAK_LOG.defaultBlockState().setValue(
                    net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Z), Block.UPDATE_ALL);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(Math.abs(laser.getBreakProgress() - 8.0 / 30) < 1E-6, "Changing a block property preserves its work");
        } finally {
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) level.removeBlock(pos.relative(side, 2), false);
            clear(laser.getItems(), 0, 29);
            level.removeBlock(first, false);
            level.removeBlock(second, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerBottomLimits")
    public static void excavatorHonorsGeneratedCoverLimitsAndRestartsAfterBottom(GameTestHelper helper) {
        var level = helper.getLevel();
        var bottom = helper.absolutePos(new BlockPos(3, 0, 3)).atY(level.getMinBuildHeight()).east(2048);
        var pos = bottom.above(11);
        var state = ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState();
        var cover = ModBlocks.legacyBlock("stone_depth").get().defaultBlockState();
        level.setBlock(pos, state, 2);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        try {
            drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_STEEL.get()));
            drill.setPower(1_000_000);
            var initial = drill.saveWithoutMetadata();
            initial.putBoolean("d", true);
            for (var p : BlockPos.betweenClosed(bottom.offset(-1, 0, -1), bottom.offset(1, 0, 1))) {
                level.setBlock(p, Blocks.BEDROCK.defaultBlockState(), 2);
                level.removeBlock(p.above(6), false);
                level.removeBlock(p.above(7), false);
            }
            level.setBlock(bottom, ModBlocks.ORE_BEDROCK_COLTAN.get().defaultBlockState(), 2);
            level.setBlock(bottom.above(7), cover, 2);
            drill.load(initial);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(!drill.isDrillEnabled(), "Above six layers stone_depth still stops drilling over a deposit");
            level.removeBlock(bottom.above(7), false);
            initial.putInt("t", 1);
            for (String name : List.of("depth_brick", "stone_depth_nether", "ore_alexandrite", "stone_depth")) {
                var rock = ModBlocks.legacyBlock(name).get();
                level.setBlock(bottom.above(6), rock.defaultBlockState(), 2);
                drill.load(initial);
                ExcavatorBlockEntity.serverTick(level, pos, state, drill);
                boolean passes = name.equals("stone_depth");
                check(drill.isDrillEnabled() == passes && drill.getTargetDepth() == (passes ? 2 : 1)
                        && level.getBlockState(bottom.above(6)).is(rock), "Cover qualification for " + name
                                + " depth=" + drill.getTargetDepth() + " enabled=" + drill.isDrillEnabled());
            }
            level.setBlock(bottom, Blocks.BEDROCK.defaultBlockState(), 2);
            level.setBlock(bottom.east(2), ModBlocks.ORE_BEDROCK.get().defaultBlockState(), 2);
            drill.load(initial);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(!drill.isDrillEnabled(), "An out-of-range deposit cannot unlock the cover");
            initial.putInt("t", 7);
            drill.load(initial);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(!drill.isDrillEnabled() && drill.getPower() == 990_000, "Bottom of a shaft stops drilling");
            var toggle = new CompoundTag();
            toggle.putBoolean("drill", true);
            drill.receiveControl(toggle);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(drill.isDrillEnabled() && drill.getTargetDepth() == 0 && drill.getPower() == 990_000,
                    "Immediate restart retracts before charging");
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(drill.isOperational() && drill.getTargetDepth() == 1 && drill.getPower() == 980_000,
                    "The restarted drill resumes from its first plane");
        } finally {
            drill.getDrops();
            level.removeBlock(pos, false);
            level.removeBlock(bottom.above(6), false);
            level.removeBlock(bottom.above(7), false);
            level.setBlock(bottom.east(2), Blocks.BEDROCK.defaultBlockState(), 2);
            level.setBlock(bottom, Blocks.BEDROCK.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerRangeLimit")
    public static void excavatorExpandsAfterFirstLayerAndResetsInterruptedWork(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var state = ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState();
        var first = pos.below(4);
        var outsideFirst = first.east(3);
        var edge = first.offset(7, -1, 7);
        var outside = edge.east();
        level.setBlock(pos, state, 2);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        try {
            drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_STEEL.get()));
            drill.getItems().setStackInSlot(3, upgrade(UpgradeType.EFFECT, 3));
            var toggle = new CompoundTag();
            toggle.putBoolean("drill", true);
            drill.receiveControl(toggle);
            for (var p : List.of(first, outsideFirst, edge, outside)) level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
            drill.setPower(10_000);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(drill.isOperational() && drill.getPower() == 0, "Exact HE threshold runs");
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(!drill.isOperational(), "Power interruption retracts the drill at depth zero too");
            drill.setPower(100_000);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(level.getBlockState(first).is(Blocks.STONE), "Interrupted first layer starts a new ring");
            for (int i = 0; i < 4; i++) ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            check(level.isEmptyBlock(first) && level.getBlockState(outsideFirst).is(Blocks.STONE)
                    && level.isEmptyBlock(edge) && level.getBlockState(outside).is(Blocks.STONE)
                    && drill.getPower() == 50_000, "First layer is narrow and tier-3 effect reaches the 15x15 corner");
        } finally {
            drill.getDrops();
            for (var p : List.of(first, outsideFirst, edge, outside, pos)) level.removeBlock(p, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(first).inflate(9)).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerLaserRangeLimit")
    public static void miningLaserHonorsLiveRangeAndEachPaidOverdriveCycle(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 250, 3));
        var state = ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState();
        var center = pos.below(2);
        var edge = center.offset(25, 0, 25);
        var outside = center.offset(-26, 0, -26);
        level.setBlock(pos, state, 2);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        try {
            var items = laser.getItems();
            for (int slot = 1; slot <= 4; slot++) items.setStackInSlot(slot, upgrade(UpgradeType.EFFECT, 3));
            for (int slot = 5; slot <= 8; slot++) items.setStackInSlot(slot, upgrade(UpgradeType.OVERDRIVE, 3));
            level.setBlock(edge, Blocks.OAK_LOG.defaultBlockState(), 2);
            level.setBlock(outside, Blocks.OAK_LOG.defaultBlockState(), 2);
            laser.setPower(1_000_000);
            laser.handleLegacyButton(FakePlayerFactory.getMinecraft(level), 0, 0);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(laser.getPower() == 900_000 && laser.getTargetX() == edge.getX() && laser.getTargetZ() == edge.getZ()
                    && Math.abs(laser.getBreakProgress() - 1.0 / 3.0) < 1E-9, "Ten cycles reach the 51x51 corner");
            level.setBlock(edge.below(), Blocks.WATER.defaultBlockState(), 2);
            clear(items, 1, 8);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(!laser.hasBeam() && laser.getTargetY() == edge.getY() - 1 && laser.getBreakProgress() == 0.0
                    && level.getBlockState(edge.below()).is(Blocks.WATER) && level.getBlockState(outside).is(Blocks.OAK_LOG),
                    "Removing range cannot drain the old column or work outside the new footprint");
            var first = center.below().west();
            var next = center.below();
            level.setBlock(first, Blocks.OAK_LOG.defaultBlockState(), 2);
            level.setBlock(next, Blocks.OAK_LOG.defaultBlockState(), 2);
            items.setStackInSlot(1, upgrade(UpgradeType.OVERDRIVE, 3));
            for (int i = 0; i < 8; i++) MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(level.isEmptyBlock(first) && laser.getTargetX() == next.getX()
                    && Math.abs(laser.getBreakProgress() - 2.0 / 30.0) < 1E-9 && laser.getPower() == 570_000,
                    "Thirty paid cycles break one log, then two cycles go to its neighbor in the same tick");
            for (int slot = 1; slot <= 8; slot++) {
                items.setStackInSlot(slot, upgrade(slot <= 4 ? UpgradeType.SPEED : UpgradeType.POWER, 3));
            }
            laser.load(laser.saveWithoutMetadata());
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(laser.getPower() == 560_000 && Math.abs(laser.getBreakProgress() - 15.0 / 30) < 1E-6,
                    "Capped power offsets capped speed's HE surcharge without cancelling the 13x work rate");
            clear(items, 5, 8);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(laser.getPower() == 542_500 && Math.abs(laser.getBreakProgress() - 28.0 / 30) < 1E-6,
                    "Removing power upgrades changes the charge on the next tick without discarding work");
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            check(level.isEmptyBlock(next) && laser.getPower() == 525_000 && laser.getBreakProgress() == 0.0,
                    "The last speed-upgraded cycle breaks the block and clears the progress bar");
        } finally {
            laser.getDrops();
            for (var p : List.of(center.below(), center.below().west(), edge, edge.below(), outside, pos)) level.removeBlock(p, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerDisplay")
    public static void minerBatteriesIdentifiersAndMenuValuesSurviveActualTransfersAndSync(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var inventory = new net.minecraft.world.entity.player.Inventory(player);
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var chunk = level.getChunkAt(pos);
        var battery = (HbmChargeableItem) ModItems.BATTERY_LITHIUM.get();
        var cell = new ItemStack(ModItems.BATTERY_LITHIUM.get());
        level.setBlock(pos, ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState(), 2);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        try {
            var card = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
            FluidIdentifierItem.setType(card, HbmFluids.WATER, true);
            battery.setCharge(cell, 100000);
            var menu = new ExcavatorMenu(1, inventory, drill);
            for (var input : List.of(cell, card, new ItemStack(ModItems.DRILLBIT_HSS_DIAMOND.get()), upgrade(UpgradeType.SPEED, 3))) {
                inventory.setItem(9, input.copy());
                check(!menu.quickMoveStack(player, 14).isEmpty(), "Route drill input " + input);
            }
            var on = new CompoundTag();
            for (String key : List.of("drill", "crusher", "walling", "veinminer", "silktouch")) on.putBoolean(key, true);
            drill.receiveControl(on);
            level.setBlock(pos.below(4), Blocks.OBSIDIAN.defaultBlockState(), 2);
            drill.setPower(900000);
            ExcavatorBlockEntity.serverTick(level, pos, drill.getBlockState(), drill);
            check(drill.getTank().getTankType() == HbmFluids.WATER && drill.transferFluid(HbmFluids.WATER, 0, 16000) == 0
                    && !drill.getItems().getStackInSlot(1).isEmpty(), "The retained card selects the receiving fluid");
            var copy = (ExcavatorBlockEntity) machine(helper, ModBlocks.MACHINE_EXCAVATOR.get());
            var screen = new ExcavatorMenu(2, inventory, copy);
            syncMiner(menu, screen, drill, copy);
            check(screen.getPower() == 960000 && screen.getPower() == copy.getPower() && screen.getMaxPower() == 1000000
                    && screen.getConsumption() == 40000 && screen.getTank().fill() == 16000 && copy.getTank().getFill() == 16000
                    && screen.operational() && copy.isOperational() && screen.hasDrillbit() && screen.drillEnabled()
                    && screen.crusherEnabled() && screen.wallingEnabled() && screen.canVeinMine() && screen.canSilkTouch(),
                    "Drill menu and runtime packet preserve energy, operating flags and coolant");
        } finally {
            drill.getDrops();
            level.removeBlock(pos.below(4), false);
            level.removeBlock(pos, false);
        }
        level.setBlock(pos, ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState(), 2);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        try {
            level.setBlock(pos.below(2), Blocks.OAK_LOG.defaultBlockState(), 2);
            laser.setPower(99_990_000);
            laser.getOilTank().setFill(64000);
            laser.getItems().setStackInSlot(1, upgrade(UpgradeType.EFFECT, 3));
            var menu = new MiningLaserMenu(1, inventory, laser);
            inventory.setItem(9, cell);
            check(!menu.quickMoveStack(player, 30).isEmpty(), "Route laser battery");
            laser.handleLegacyButton(player, 0, 0);
            MiningLaserBlockEntity.serverTick(level, pos, laser.getBlockState(), laser);
            chunk.setUnsaved(false);
            MiningLaserBlockEntity.serverTick(level, pos, laser.getBlockState(), laser);
            check(laser.getPower() == 99_990_000 && chunk.isUnsaved(), "Battery discharge persists even at zero net HE change");
            var copy = (MiningLaserBlockEntity) machine(helper, ModBlocks.MACHINE_MINING_LASER.get());
            var screen = new MiningLaserMenu(2, inventory, copy);
            syncMiner(menu, screen, laser, copy);
            check(screen.getPower() == 99_990_000 && copy.getPower() == screen.getPower() && screen.getMaxPower() == 100_000_000
                    && screen.getWidth() == 15 && screen.getConsumption() == 10000 && screen.getOilTank().fill() == 64000
                    && copy.getOilTank().getFill() == 64000 && screen.isOn() && !screen.isRedstonePowered() && copy.hasBeam()
                    && screen.getProgressBarHeight(1000) == 66 && copy.getBreakProgress() == laser.getBreakProgress(),
                    "Laser menu and runtime packet preserve oil, HE, range and current work");
            copy.load(laser.saveWithoutMetadata());
            check(battery.getCharge(copy.getItems().getStackInSlot(0)) == 80000, "Reload must not duplicate battery charge");
        } finally {
            chunk.setUnsaved(true);
            laser.getDrops();
            level.removeBlock(pos.below(2), false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static void syncMiner(AbstractContainerMenu menu, AbstractContainerMenu screen,
            HbmLegacyBufPacketReceiver source, HbmLegacyBufPacketReceiver receiver) {
        menu.addSlotListener(new ContainerListener() {
            @Override public void slotChanged(AbstractContainerMenu owner, int slot, ItemStack stack) { }
            @Override public void dataChanged(AbstractContainerMenu owner, int slot, int value) {
                screen.setData(slot, (short) value);
            }
        });
        menu.broadcastChanges();
        var data = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            source.serializeLegacyBufPacket(data);
            receiver.deserializeLegacyBufPacket(data);
            check(!data.isReadable(), "The receiver consumes exactly one miner packet");
        } finally {
            data.release();
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerResourceLifetime")
    public static void excavatorIdleTransfersPersistAndRetiredPortsRejectResources(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 10, 3));
        var chunk = level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState(), Block.UPDATE_ALL);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        var view = drill.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY,
                net.minecraft.core.Direction.NORTH).orElseThrow(AssertionError::new);
        try {
            drill.getTank().setTankType(HbmFluids.WATER);
            chunk.setUnsaved(false);
            check(view.receiveEnergy(77, true) == 77 && !chunk.isUnsaved(), "Simulated FE leaves the drill clean");
            check(view.receiveEnergy(77, false) == 77 && drill.getPower() == 77 && chunk.isUnsaved(), "Idle FE must be saved");
            chunk.setUnsaved(false);
            check(drill.transferPower(56) == 0 && drill.getPower() == 133 && chunk.isUnsaved(), "Idle HE must be saved");
            chunk.setUnsaved(false);
            check(drill.transferFluid(HbmFluids.WATER, 0, 48) == 0 && drill.getTank().getFill() == 48
                    && chunk.isUnsaved(), "Idle fluid receipt must be saved");
            var saved = drill.saveWithoutMetadata();
            level.removeBlock(pos, false);
            check(view.receiveEnergy(10, false) == 0 && drill.transferPower(10) == 10
                    && drill.transferFluid(HbmFluids.WATER, 0, 5) == 5, "Retired drill rejects HE, FE and fluid");
            var fresh = (ExcavatorBlockEntity) machine(helper, ModBlocks.MACHINE_EXCAVATOR.get());
            fresh.load(saved);
            check(fresh.getPower() == 133 && fresh.getTank().getTankType() == HbmFluids.WATER
                    && fresh.getTank().getFill() == 48, "Reload restores committed transfers");
        } finally {
            level.removeBlock(pos, false);
            chunk.setUnsaved(true);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerControlRange")
    public static void minerControlsUseLiveMachineAtLegacyDistance(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var before = player.position();
        var pos = helper.absolutePos(new BlockPos(3, 10, 3));
        try {
            for (var block : List.of(ModBlocks.MACHINE_EXCAVATOR.get(), ModBlocks.MACHINE_MINING_LASER.get())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var host = level.getBlockEntity(pos);
                for (var offset : List.of(new BlockPos(8, 0, 8), new BlockPos(8, 1, 8), BlockPos.ZERO)) {
                    player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos.offset(offset)));
                    boolean expected = offset.getY() == 0;
                    if (offset.equals(BlockPos.ZERO)) {
                        level.removeBlock(pos, false);
                        expected = false;
                    }
                    boolean actual = host instanceof ExcavatorBlockEntity drill ? drill.hasPermission(player)
                            : ((MiningLaserBlockEntity) host).canReceiveLegacyButton(player, 0, 0);
                    check(actual == expected, "Live core control within squared range 128 " + block + " at " + offset);
                }
            }
        } finally {
            level.removeBlock(pos, false);
            player.setPos(before);
        }
        helper.succeed();
    }

    private static int field(BlockEntity host, String name) {
        try {
            Field field = host.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.getInt(host);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachineFactoryUpgradeSlots")
    public static void factoryAndSelectorEveryUpgradeSlotChangesProcessingFactorsAndSurvivesReload(GameTestHelper helper) {
        for (var block : List.of(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(), ModBlocks.MACHINE_CHEMICAL_PLANT.get(),
                ModBlocks.MACHINE_ASSEMBLY_FACTORY.get(), ModBlocks.MACHINE_CHEMICAL_FACTORY.get(),
                ModBlocks.MACHINE_PRECASS.get(), ModBlocks.MACHINE_PUREX.get())) {
            BlockEntity host = machine(helper, block);
            boolean factory = block == ModBlocks.MACHINE_ASSEMBLY_FACTORY.get()
                    || block == ModBlocks.MACHINE_CHEMICAL_FACTORY.get();
            verifyLifecycle(host, factory ? 1 : 2, 3, PROCESSING_TYPES,
                    machine -> call(machine, "upgradeFactors"));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachineStationUpgradeSlots")
    public static void solderingAndExposureEveryUpgradeSlotChangesWorkAndPowerAndSurvivesReload(GameTestHelper helper) {
        BlockEntity exposure = machine(helper, ModBlocks.MACHINE_EXPOSURE_CHAMBER.get());
        verifyLifecycle(exposure, ExposureChamberBlockEntity.SLOT_UPGRADE_0, ExposureChamberBlockEntity.SLOT_UPGRADE_1,
                PROCESSING_TYPES, machine -> {
                    call(machine, "updateUpgradeFactors");
                    var chamber = (ExposureChamberBlockEntity) machine;
                    return List.of(chamber.getProcessTime(), chamber.getConsumption());
                });

        var recipe = new SolderingStationRecipe(new ResourceLocation(HbmNtm.MOD_ID, "upgrade_coverage"),
                List.of(), List.of(), List.of(), Optional.empty(), new ItemStack(Items.STONE), 120, 600, 0);
        BlockEntity soldering = machine(helper, ModBlocks.MACHINE_SOLDERING_STATION.get());
        verifyLifecycle(soldering, SolderingStationBlockEntity.SLOT_UPGRADE_0, SolderingStationBlockEntity.SLOT_UPGRADE_1,
                PROCESSING_TYPES, machine -> {
                    call(machine, "updateRecipeState", recipe);
                    var station = (SolderingStationBlockEntity) machine;
                    return List.of(station.getProcessTime(), station.getConsumption());
                });
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachinePressUpgradeWork")
    public static void electricPressSpeedTiersChangeActualStrokeAndRestoreAfterRemovalAndReload(GameTestHelper helper) {
        BlockEntity host = machine(helper, ModBlocks.MACHINE_EPRESS.get());
        verifyLifecycle(host, ElectricPressBlockEntity.SLOT_UPGRADE, ElectricPressBlockEntity.SLOT_UPGRADE,
                List.of(UpgradeType.SPEED), machine -> {
                    var press = (ElectricPressBlockEntity) machine;
                    press.setPress(ElectricPressBlockEntity.MAX_PRESS);
                    setField(press, "retracting", true);
                    setField(press, "delay", 0);
                    press.setPower(press.getMaxPower());
                    ElectricPressBlockEntity.serverTick(press.getLevel(), press.getBlockPos(), press.getBlockState(), press);
                    return press.getPress();
                });
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachineElectrolyserUpgradeWork")
    public static void electrolyserEveryUpgradeSlotChangesActualFluidWorkAndPowerAcrossReload(GameTestHelper helper) {
        BlockEntity host = machine(helper, ModBlocks.MACHINE_ELECTROLYSER.get());
        verifyLifecycle(host, ElectrolyserBlockEntity.SLOT_UPGRADE_1, ElectrolyserBlockEntity.SLOT_UPGRADE_2,
                PROCESSING_TYPES, machine -> {
                    var electrolyser = (ElectrolyserBlockEntity) machine;
                    setField(electrolyser, "progressFluid", 0);
                    setField(electrolyser, "progressOre", 0);
                    electrolyser.getInputTank().setTankType(HbmFluids.WATER);
                    electrolyser.getInputTank().setFill(electrolyser.getInputTank().getMaxFill());
                    electrolyser.getOutputTank1().setFill(0);
                    electrolyser.getOutputTank1().setTankType(HbmFluids.NONE);
                    electrolyser.getOutputTank2().setFill(0);
                    electrolyser.getOutputTank2().setTankType(HbmFluids.NONE);
                    electrolyser.setPower(electrolyser.getMaxPower());
                    ElectrolyserBlockEntity.serverTick(electrolyser.getLevel(), electrolyser.getBlockPos(),
                            electrolyser.getBlockState(), electrolyser);
                    check(electrolyser.getProgressFluid() > 0, "the real fluid recipe must process during each sample");
                    return List.of(electrolyser.getProcessFluidTime(), electrolyser.getProgressFluid(),
                            electrolyser.getUsageFluid(), electrolyser.getPower());
                });
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachineCraneUpgradeSlots")
    public static void allThreeCraneVariantsUseStackAndEjectorSlotsAcrossEveryTierAndReload(GameTestHelper helper) {
        for (var block : List.of(ModBlocks.CRANE_EXTRACTOR.get(), ModBlocks.CRANE_GRABBER.get(), ModBlocks.CRANE_UNBOXER.get())) {
            BlockEntity host = machine(helper, block);
            int stackSlot = ((Number) call(host, "stackUpgradeSlot")).intValue();
            int ejectorSlot = ((Number) call(host, "ejectorUpgradeSlot")).intValue();
            verifyLifecycle(host, stackSlot, stackSlot, List.of(UpgradeType.STACK),
                    machine -> call(machine, "ejectionAmount"));
            verifyLifecycle(host, ejectorSlot, ejectorSlot, List.of(UpgradeType.EJECTOR),
                    machine -> call(machine, "ejectionDelay"));
        }
        helper.succeed();
    }

    /** Tests effects and cache invalidation, without repeating a machine's upgrade formulas. */
    private static void verifyLifecycle(BlockEntity host, int first, int last, List<UpgradeType> types,
            Function<BlockEntity, Object> effect) {
        ItemStackHandler items = (ItemStackHandler) call(host, "getItems");
        clear(items, first, last);
        Object baseline = effect.apply(host);
        for (UpgradeType type : types) {
            for (int slot = first; slot <= last; slot++) {
                Object previous = baseline;
                for (int tier = 1; tier <= 3; tier++) {
                    String context = host.getClass().getSimpleName() + " " + type + " tier " + tier + " slot " + slot;
                    clear(items, first, last);
                    items.setStackInSlot(slot, upgrade(type, tier));
                    Object upgraded = effect.apply(host);
                    check(!Objects.equals(upgraded, baseline), context + " must change actual machine behavior or parameters");
                    check(!Objects.equals(upgraded, previous), context + " must differ from the previous tier");
                    previous = upgraded;
                    CompoundTag saved = host.saveWithoutMetadata();
                    clear(items, first, last);
                    check(Objects.equals(effect.apply(host), baseline), context + " removal must restore baseline effects");
                    host.load(saved);
                    check(Objects.equals(effect.apply(host), upgraded), context + " reload must refresh an existing instance");
                    BlockEntity fresh = host.getType().create(host.getBlockPos(), host.getBlockState());
                    check(fresh != null, context + " must have a valid registered type");
                    fresh.setLevel(host.getLevel());
                    fresh.load(saved);
                    check(Objects.equals(effect.apply(fresh), upgraded), context + " must survive a fresh-instance reload");
                    clear(items, first, last);
                }
            }
            if (last > first) {
                items.setStackInSlot(first, upgrade(type, 2));
                Object tierTwo = effect.apply(host);
                items.setStackInSlot(first, upgrade(type, 1));
                items.setStackInSlot(last, upgrade(type, 1));
                check(Objects.equals(effect.apply(host), tierTwo), host.getClass().getSimpleName() + " " + type
                        + " two level-one upgrades must stack as level two");
                clear(items, first, last);
                items.setStackInSlot(first, upgrade(type, 3));
                Object tierThree = effect.apply(host);
                items.setStackInSlot(last, upgrade(type, 3));
                check(Objects.equals(effect.apply(host), tierThree), host.getClass().getSimpleName() + " " + type
                        + " duplicated upgrades must respect the machine's level-three cap");
                clear(items, first, last);
            }
        }
        check(Objects.equals(effect.apply(host), baseline), host.getClass().getSimpleName() + " must end without residual effects");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machineUpgradeTooltips")
    public static void oilburnerOverdriveSlotsLimitsControlsAndSync(GameTestHelper helper) {
        var host = (com.hbm.ntm.blockentity.OilburnerBlockEntity) machine(helper, ModBlocks.HEATER_OILBURNER.get());
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        for (int tier = 0; tier <= 3; tier++) {
            host.getItems().setStackInSlot(3, tier == 0 ? ItemStack.EMPTY : upgrade(UpgradeType.OVERDRIVE, tier));
            host.getTank().setTankType(HbmFluids.HEATINGOIL);
            host.getTank().setFill(16000);
            com.hbm.ntm.blockentity.OilburnerBlockEntity.serverTick(helper.getLevel(), host.getBlockPos(), host.getBlockState(), host);
            check(host.getMaxBurnRate() == 10 * (tier + 1), "oilburner burn limit follows installed overdrive");
            check(host.getMaxHeatEnergy() == 500000 * (tier + 1), "oilburner heat limit follows installed overdrive");
            host.handleLegacyButton(player, 100, com.hbm.ntm.blockentity.OilburnerBlockEntity.CONTROL_BURN_RATE);
            check(host.getSetting() == host.getMaxBurnRate(), "slider control uses current overdrive cap");
            var menu = new com.hbm.ntm.menu.OilburnerMenu(0, player.getInventory(), host);
            check(menu.slots.size() == 40, "oilburner exposes fourth source upgrade slot");
            var client = new com.hbm.ntm.blockentity.OilburnerBlockEntity(host.getBlockPos(), host.getBlockState());
            client.handleClientSyncTag(host.getClientSyncTag());
            check(client.getMaxBurnRate() == host.getMaxBurnRate() && client.getMaxHeatEnergy() == host.getMaxHeatEnergy()
                    && client.getSetting() == host.getSetting(), "initial tag carries upgraded bounds before clamping setting");
            var wire = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            host.serializeLegacyBufPacket(wire);
            client.deserializeLegacyBufPacket(wire);
            check(wire.readableBytes() == 0 && client.getMaxBurnRate() == host.getMaxBurnRate()
                    && client.getMaxHeatEnergy() == host.getMaxHeatEnergy(), "binary packet carries source max heat and burn values");
            wire.release();
            var restored = new com.hbm.ntm.blockentity.OilburnerBlockEntity(host.getBlockPos(), host.getBlockState());
            restored.load(host.saveWithoutMetadata());
            check(restored.getMaxBurnRate() == host.getMaxBurnRate() && restored.getSetting() == host.getSetting(),
                    "reload restores upgrade before clamping saved setting");
        }
        host.toggleOn();
        host.getTank().setFill(16000);
        com.hbm.ntm.blockentity.OilburnerBlockEntity.serverTick(helper.getLevel(), host.getBlockPos(), host.getBlockState(), host);
        check(host.getLastBurned() == 40, "level three overdrive really burns forty millibuckets per tick");
        host.getItems().setStackInSlot(3, ItemStack.EMPTY);
        com.hbm.ntm.blockentity.OilburnerBlockEntity.serverTick(helper.getLevel(), host.getBlockPos(), host.getBlockState(), host);
        check(host.getSetting() == 10 && host.getMaxHeatEnergy() == 500000 && host.getLastBurned() == 10,
                "removing overdrive restores source baseline and caps active burn rate");
        helper.succeed();
    }

    private static BlockEntity machine(GameTestHelper helper, Block block) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 4, 1));
        BlockEntity host = ((EntityBlock) block).newBlockEntity(pos, block.defaultBlockState());
        check(host != null, "Expected registered machine entity for " + block);
        host.setLevel(helper.getLevel());
        return host;
    }

    private static ItemStack upgrade(UpgradeType type, int tier) {
        var id = new ResourceLocation(HbmNtm.MOD_ID,
                "upgrade_" + type.name().toLowerCase(java.util.Locale.ROOT) + "_" + tier);
        var item = ForgeRegistries.ITEMS.getValue(id);
        check(item != null && item != Items.AIR, "Missing real upgrade " + id);
        return new ItemStack(item);
    }

    private static void clear(ItemStackHandler items, int first, int last) {
        for (int slot = first; slot <= last; slot++) {
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    private static Object call(Object host, String name, Object... args) {
        for (Class<?> type = host.getClass(); type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    return method.invoke(host, args);
                } catch (ReflectiveOperationException exception) {
                    throw new AssertionError(host.getClass().getSimpleName() + "." + name, exception);
                }
            }
        }
        throw new AssertionError("Missing method " + name);
    }

    private static void setField(Object host, String name, Object value) {
        for (Class<?> type = host.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                field.set(host, value);
                return;
            } catch (NoSuchFieldException ignored) {
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
        }
        throw new AssertionError("Missing field " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
