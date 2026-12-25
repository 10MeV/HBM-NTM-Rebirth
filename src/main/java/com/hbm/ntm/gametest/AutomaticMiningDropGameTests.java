package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.BedrockOreDepositBlockEntity;
import com.hbm.ntm.blockentity.ExcavatorBlockEntity;
import com.hbm.ntm.blockentity.MiningLaserBlockEntity;
import com.hbm.ntm.entity.item.MovingItemEntity;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipeRuntime;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source machine-specific getDrops contracts; deliberately separate from player harvest abilities. */
@PrefixGameTestTemplate(false)
public final class AutomaticMiningDropGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autosawReplant")
    public static void autosawReplantsBeforeExportWithBoundedWorkAndFullOutput(GameTestHelper helper) throws Exception {
        var saw = replantSaw(helper, 1000);
        var level = helper.getLevel();
        var pos = saw.getBlockPos();
        var outputs = sawOutputs(saw);
        var bottom = saw.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                Direction.DOWN).orElseThrow(AssertionError::new);
        var plantingPositions = new ArrayList<BlockPos>();
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            var soil = pos.offset(dx, -1, dz);
            level.setBlock(soil, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (dx * dx + dz * dz > 4 && dx * dx + dz * dz <= 81) plantingPositions.add(soil.above());
        }
        helper.assertTrue(plantingPositions.size() == 240, "The fixture has exactly 240 planting positions");
        for (int slot = 0; slot < 24; slot++) saw.getItems().setStackInSlot(slot, new ItemStack(Items.STICK, 64));
        var seeds = new ItemStack(Items.OAK_SAPLING, 300);
        seeds.getOrCreateTag().putString("harvest", "retained");
        outputs.addDrops(List.of(seeds));
        var legacy = saw.saveWithoutMetadata();
        legacy.remove("ReplantPlaneCursor");
        legacy.putInt("ReplantCursor", 12000);
        saw.load(legacy);
        var migrated = saw.saveWithoutMetadata();
        helper.assertTrue(migrated.getInt("ReplantPlaneCursor") == 0
                && migrated.getList("ReplantSaplings", 10).equals(legacy.getList("ReplantSaplings", 10)),
                "A legacy volume cursor restarts the planting plane without losing reserved seeds");
        int planted = 0;
        try {
            for (int tick = 0; tick < 400; tick++) {
                var before = saw.saveWithoutMetadata();
                for (int slot = 0; slot < 24; slot++) helper.assertTrue(!bottom.getStackInSlot(slot).is(Items.OAK_SAPLING),
                        "Reserved saplings cannot be exported before the planting pass completes");
                tickReplantSaw(saw);
                int now = (int) plantingPositions.stream().filter(p -> level.getBlockState(p).is(Blocks.OAK_SAPLING)).count();
                helper.assertTrue(now - planted <= 8, "At most eight saplings are placed in one tick");
                planted = now;
                var after = saw.saveWithoutMetadata();
                if (before.getInt("ReplantCooldown") > 1) {
                    helper.assertTrue(after.getInt("ReplantPlaneCursor") == before.getInt("ReplantPlaneCursor")
                            && after.getList("ReplantSaplings", 10).equals(before.getList("ReplantSaplings", 10)),
                            "Waiting ticks leave the search cursor and reserved seeds unchanged");
                }
                if (after.getList("ReplantSaplings", 10).isEmpty()) break;
                helper.assertTrue(after.getInt("ReplantPlaneCursor") - before.getInt("ReplantPlaneCursor") <= 128,
                        "At most 128 candidate positions are inspected in one planting batch");
                if (tick == 5) saw.load(after);
            }
            helper.assertTrue(planted == plantingPositions.size(), "Every plantable position in the working annulus is filled, planted="
                    + planted + " expected=" + plantingPositions.size());
            helper.assertTrue(saw.saveWithoutMetadata().getList("ReplantSaplings", 10).isEmpty(), "Planting pass terminates");
            helper.assertTrue(outputs.hasPending(), "Excess saplings survive even when output is full");
            saw.load(saw.saveWithoutMetadata());
            helper.assertTrue(bottom.extractItem(0, 64, false).is(Items.STICK), "Bottom extraction frees output space");
            var excess = bottom.extractItem(0, 64, false);
            helper.assertTrue(ItemStack.matches(excess, seeds.copyWithCount(300 - planted)),
                    "Only excess saplings become extractable, preserving exact count and NBT after reload, actual="
                    + excess.save(new CompoundTag()) + " expected=" + seeds.copyWithCount(60).save(new CompoundTag()));
            helper.assertTrue(level.isEmptyBlock(pos.east(2)) && level.isEmptyBlock(pos.offset(9, 0, 9)),
                    "Inner exclusion zone and positions outside the circular range remain empty");
        } finally {
            saw.getDrops();
            clearReplantFixture(level, pos);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autosawReplant")
    public static void autosawReplantProtectsTerrainAndKeepsCapturedSpeciesAndSuspendedSeeds(GameTestHelper helper) throws Exception {
        var saw = replantSaw(helper, 1100);
        var level = helper.getLevel();
        var pos = saw.getBlockPos();
        var sites = List.of(pos.east(3), pos.west(9), pos.south(5));
        var elevated = pos.south(6).above(3);
        var lower = pos.north(6).below(3);
        var blocked = pos.east(4);
        var wet = pos.west(4);
        var inner = pos.north(2);
        var outer = pos.south(10);
        var all = new ArrayList<>(sites);
        all.addAll(List.of(blocked, wet, inner, outer, elevated, lower));
        for (var site : all) level.setBlock(site.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(blocked, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wet, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        var outputs = sawOutputs(saw);
        outputs.addDrops(List.of(new ItemStack(Items.BIRCH_SAPLING, 5)));
        var captured = new ItemEntity(level, pos.getX(), pos.getY() + 1, pos.getZ(), new ItemStack(Items.CHERRY_SAPLING, 2));
        try (var ignored = outputs.capture(level)) { level.addFreshEntity(captured); }
        try {
            saw.toggleSuspended();
            var saved = saw.saveWithoutMetadata();
            saw.load(saved);
            tickReplantSaw(saw);
            helper.assertTrue(saw.saveWithoutMetadata().getList("ReplantSaplings", 10).equals(saved.getList("ReplantSaplings", 10))
                    && sites.stream().allMatch(level::isEmptyBlock), "Suspended planting and its exact seed types survive reload");
            saw.toggleSuspended();
            for (int tick = 0; tick < 160 && !saw.saveWithoutMetadata().getList("ReplantSaplings", 10).isEmpty(); tick++) {
                tickReplantSaw(saw);
            }
            helper.assertTrue(sites.stream().allMatch(p -> level.getBlockState(p).is(Blocks.BIRCH_SAPLING)),
                    "Real harvested species fill the machine's planting plane, including the radius boundary");
            helper.assertTrue(level.getBlockState(blocked).is(Blocks.STONE) && level.getBlockState(wet).is(Blocks.WATER)
                    && level.isEmptyBlock(inner) && level.isEmptyBlock(outer), "Planting respects obstacles, water and range");
            helper.assertTrue(level.isEmptyBlock(elevated) && level.isEmptyBlock(lower)
                    && level.getBlockState(elevated.below()).is(Blocks.DIRT) && level.getBlockState(lower.below()).is(Blocks.DIRT),
                    "Suitable soil above and below the machine's planting plane remains unplanted");
            var cut = saw.getClass().getDeclaredMethod("tryCutBlock", net.minecraft.world.level.Level.class, BlockPos.class);
            cut.setAccessible(true);
            helper.assertTrue(!(boolean) cut.invoke(saw, level, sites.get(0)), "The blade cannot harvest young saplings again");
            var leftovers = saw.getDrops();
            helper.assertTrue(leftovers.stream().filter(s -> s.is(Items.BIRCH_SAPLING)).mapToInt(ItemStack::getCount).sum() == 2
                    && leftovers.stream().filter(s -> s.is(Items.CHERRY_SAPLING)).mapToInt(ItemStack::getCount).sum() == 2,
                    "Normal and captured neighbor drops conserve each species without substituting oak: actual="
                    + leftovers.stream().map(s -> s.save(new CompoundTag())).toList());
            outputs.addDrops(List.of(new ItemStack(Items.CHERRY_SAPLING, 4)));
            tickReplantSaw(saw);
            var firstBatch = saw.saveWithoutMetadata();
            helper.assertTrue(firstBatch.getInt("ReplantPlaneCursor") == 128 && firstBatch.getInt("ReplantCooldown") == 10,
                    "A newly reserved queue starts immediately with one bounded planting batch");
            for (int waiting = 1; waiting <= 9; waiting++) {
                tickReplantSaw(saw);
                var waitingState = saw.saveWithoutMetadata();
                helper.assertTrue(waitingState.getInt("ReplantPlaneCursor") == firstBatch.getInt("ReplantPlaneCursor")
                        && waitingState.getList("ReplantSaplings", 10).equals(firstBatch.getList("ReplantSaplings", 10))
                        && waitingState.getInt("ReplantCooldown") == 10 - waiting,
                        "The nine ticks between batches only count down without searching or planting");
                if (waiting == 4) {
                    saw.load(waitingState);
                    helper.assertTrue(saw.saveWithoutMetadata().getInt("ReplantCooldown") == 6,
                            "Reload preserves the remaining wait before the next planting batch");
                }
            }
            tickReplantSaw(saw);
            helper.assertTrue(saw.saveWithoutMetadata().getList("ReplantSaplings", 10).isEmpty()
                    && level.isEmptyBlock(elevated) && level.isEmptyBlock(lower),
                    "The next eligible tick completes the second batch and never scans other heights");
            var completedPass = saw.getDrops();
            helper.assertTrue(completedPass.stream().mapToInt(ItemStack::getCount).sum() == 4
                    && completedPass.stream().allMatch(s -> s.is(Items.CHERRY_SAPLING)),
                    "All four surplus cherry saplings become output when the planting plane is full");
            var idle = saw.saveWithoutMetadata();
            var replant = saw.getClass().getDeclaredMethod("replant", net.minecraft.world.level.Level.class);
            replant.setAccessible(true);
            replant.invoke(saw, level);
            helper.assertTrue(saw.saveWithoutMetadata().equals(idle),
                    "An empty planting queue leaves its persisted state unchanged without restarting a scan");
            outputs.addDrops(List.of(new ItemStack(Items.CHERRY_SAPLING, 4)));
            saw.load(saw.saveWithoutMetadata());
            level.removeBlock(pos, false);
            int recovered = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream()
                    .filter(e -> e.getItem().is(Items.CHERRY_SAPLING)).mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertTrue(recovered == 4, "Dismantling releases reserved seeds exactly once");
        } finally {
            captured.discard();
            saw.getDrops();
            clearReplantFixture(level, pos);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(12)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autosawReplant")
    public static void autosawFellingNeverCreatesFreeSaplings(GameTestHelper helper) throws Exception {
        var saw = replantSaw(helper, 1200);
        var level = helper.getLevel();
        var root = saw.getBlockPos().east(5);
        var dropsRule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean oldDrops = dropsRule.get();
        level.setBlock(root.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(root, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(root.above(), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(root.above(2), Blocks.OAK_LEAVES.defaultBlockState(), Block.UPDATE_CLIENTS);
        try {
            dropsRule.set(false, level.getServer());
            var cut = saw.getClass().getDeclaredMethod("tryCutBlock", net.minecraft.world.level.Level.class, BlockPos.class);
            cut.setAccessible(true);
            helper.assertTrue((boolean) cut.invoke(saw, level, root.above()), "Actual felling completes");
            tickReplantSaw(saw);
            helper.assertTrue(level.isEmptyBlock(root) && level.isEmptyBlock(root.above()) && level.isEmptyBlock(root.above(2))
                    && saw.getDrops().isEmpty(), "No actual sapling drop means no replacement tree or invented output");
        } finally {
            dropsRule.set(oldDrops, level.getServer());
            saw.getDrops();
            clearReplantFixture(level, saw.getBlockPos());
        }
        helper.succeed();
    }

    private static com.hbm.ntm.blockentity.AutosawBlockEntity replantSaw(GameTestHelper helper, int x) {
        var level = helper.getLevel();
        // Keep the complete planting volume inside build height and above ordinary terrain.
        var pos = helper.absolutePos(new BlockPos(x, 0, 20)).atY(level.getMaxBuildHeight() - 48);
        for (int dx = -16; dx <= 16; dx += 16) for (int dz = -16; dz <= 16; dz += 16) level.getChunkAt(pos.offset(dx, 0, dz));
        clearReplantFixture(level, pos);
        level.setBlock(pos, ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var saw = (com.hbm.ntm.blockentity.AutosawBlockEntity) level.getBlockEntity(pos);
        var saved = saw.saveWithoutMetadata();
        saved.putBoolean("isOn", true);
        saw.load(saved);
        return saw;
    }

    private static void clearReplantFixture(ServerLevel level, BlockPos pos) {
        // Clear every candidate and its supporting block so reruns cannot inherit extra soil,
        // obstructions, saplings or inventories from a generated chunk or a previous failure.
        for (var cell : BlockPos.betweenClosed(pos.offset(-10, -17, -10), pos.offset(10, 34, 10))) {
            if (level.getBlockEntity(cell) instanceof com.hbm.ntm.blockentity.AutosawBlockEntity previous) previous.getDrops();
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos.offset(-10, -17, -10), pos.offset(11, 35, 11)))
                .forEach(ItemEntity::discard);
    }

    private static com.hbm.ntm.util.HarvestOutputInventory sawOutputs(com.hbm.ntm.blockentity.AutosawBlockEntity saw) throws Exception {
        var field = saw.getClass().getDeclaredField("outputs");
        field.setAccessible(true);
        return (com.hbm.ntm.util.HarvestOutputInventory) field.get(saw);
    }

    private static void tickReplantSaw(com.hbm.ntm.blockentity.AutosawBlockEntity saw) {
        saw.getTank().setFill(100);
        // Resume immediately in manually stepped tests even when the real world tick is not a fuel tick.
        if (!saw.isSuspended() && !saw.isOn()) {
            var tag = saw.saveWithoutMetadata(); tag.putBoolean("isOn", true); saw.load(tag);
        }
        com.hbm.ntm.blockentity.AutosawBlockEntity.serverTick(saw.getLevel(), saw.getBlockPos(), saw.getBlockState(), saw);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerPickupAndConveyor")
    public static void excavatorPublishesPartialPickupAndEjectsTaggedBufferOntoConveyor(GameTestHelper helper) {
        var level = helper.getLevel();
        var time = (ServerLevelData) level.getLevelData();
        long oldTime = level.getGameTime();
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var target = pos.below(4);
        var state = ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState();
        var out = pos.relative(state.getValue(HorizontalMachineBlock.FACING), 4).below(3);
        level.setBlock(pos, state, 2);
        level.setBlock(out, Blocks.CHEST.defaultBlockState(), 2);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        var chest = (Container) level.getBlockEntity(out);
        var stack = new ItemStack(Items.DIAMOND, 9);
        stack.getOrCreateTag().putInt("sample", 81);
        var drop = new ItemEntity(level, target.getX() + .5, target.getY() + .5, target.getZ() + .5, stack.copy());
        level.addFreshEntity(drop);
        try {
            time.setGameTime(19);
            for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, stack.copyWithCount(64));
            chest.setItem(0, stack.copyWithCount(61));
            for (int i = 5; i <= 13; i++) drill.getItems().setStackInSlot(i, new ItemStack(Items.STONE, 64));
            drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_STEEL.get()));
            var on = new CompoundTag();
            on.putBoolean("drill", true);
            drill.receiveControl(on);
            drill.setPower(10000);
            drop.getEntityData().packDirty();
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            helper.assertTrue(chest.getItem(0).getCount() == 64 && drop.isAlive()
                    && ItemStack.matches(drop.getItem(), stack.copyWithCount(6)) && drop.getEntityData().isDirty(),
                    "A partial direct delivery must sync the remaining tagged stack when the buffer is full");
            chest.clearContent();
            level.setBlock(out, ModBlocks.CONVEYOR.get().defaultBlockState(), 2);
            drill.getDrops();
            drill.getItems().setStackInSlot(13, drop.getItem().copy());
            drop.discard();
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            helper.assertTrue(!drill.getItems().getStackInSlot(13).isEmpty(), "The conveyor waits for tick 20");
            time.setGameTime(20);
            ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            var onBelt = level.getEntitiesOfClass(MovingItemEntity.class, new AABB(out).inflate(1));
            helper.assertTrue(onBelt.size() == 1 && ItemStack.matches(onBelt.get(0).getItemStack(), stack.copyWithCount(6))
                    && drill.getItems().getStackInSlot(13).isEmpty() && drill.getChuteTimer() > 0,
                    "One tagged stack moves to the conveyor, with no duplicate in the drill");
        } finally {
            time.setGameTime(oldTime);
            drop.discard();
            drill.getDrops();
            chest.clearContent();
            level.removeBlock(out, false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(MovingItemEntity.class, new AABB(out).inflate(1)).forEach(MovingItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerModdedOres")
    public static void excavatorFindsTaggedVeinsAndOuterOresWithoutMiningGas(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var target = pos.below(4);
        var ore = ModBlocks.legacyBlock("ore_uranium").get();
        var outer = ModBlocks.legacyBlock("deepslate_ore_titanium").get();
        var state = ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState();
        level.setBlock(pos, state, 2);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        try {
            level.setBlock(target, ore.defaultBlockState(), 2);
            level.setBlock(target.below(), ore.defaultBlockState(), 2);
            level.setBlock(target.east(2), outer.defaultBlockState(), 2);
            level.setBlock(target.west(), ModBlocks.GAS_RADON.get().defaultBlockState(), 2);
            var config = new CompoundTag();
            for (String key : List.of("drill", "silktouch", "veinminer")) config.putBoolean(key, true);
            drill.receiveControl(config);
            drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_HSS_DIAMOND.get()));
            drill.setPower(1_000_000);
            for (int i = 0; i < 30 && level.getBlockState(target).is(ore); i++) {
                ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            }
            helper.assertTrue(!level.getBlockState(target.below()).is(ore) && !level.getBlockState(target.east(2)).is(outer),
                    "Material ore subtags qualify both for vein recursion and the outer ring");
            helper.assertTrue(level.getBlockState(target.west()).is(ModBlocks.GAS_RADON.get()), "Gas is never a drill target");
            var outputs = drill.getDrops();
            helper.assertTrue(outputs.stream().filter(s -> s.is(ore.asItem())).mapToInt(ItemStack::getCount).sum() == 2
                    && outputs.stream().anyMatch(s -> s.is(outer.asItem())), "Both ore families reach the silk buffer");
            var crusher = new CompoundTag();
            crusher.putBoolean("crusher", true);
            drill.receiveControl(crusher);
            drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_HSS_DIAMOND.get()));
            level.setBlock(target, Blocks.IRON_ORE.defaultBlockState(), 2);
            for (int tick = 0; tick < 3; tick++) ExcavatorBlockEntity.serverTick(level, pos, state, drill);
            helper.assertTrue(level.isEmptyBlock(target) && ItemStack.matches(drill.getItems().getStackInSlot(5),
                    new ItemStack(ModItems.IRON_POWDER.get(), 2)), "The crusher sees the silk ore, before any raw-iron conversion");
        } finally {
            drill.getDrops();
            for (var p : List.of(target, target.below(), target.west(), target.east(2), pos)) level.removeBlock(p, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(4)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerBedrockOverflow")
    public static void excavatorPartialBedrockDeliverySurvivesReloadAndDismantling(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 12, 3));
        var target = pos.below(4);
        var state = ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState();
        level.setBlock(pos, state, 2);
        level.setBlock(target, ModBlocks.ORE_BEDROCK_COLTAN.get().defaultBlockState(), 2);
        var drill = (ExcavatorBlockEntity) level.getBlockEntity(pos);
        var deposit = (BedrockOreDepositBlockEntity) level.getBlockEntity(target);
        var stack = new ItemStack(Items.DIAMOND, 7);
        stack.getOrCreateTag().putInt("deposit", 17);
        deposit.configure(stack, HbmFluids.WATER, 1000, 1, 0, 0);
        try {
            drill.getItems().setStackInSlot(4, new ItemStack(ModItems.DRILLBIT_STEEL.get()));
            for (int slot = 5; slot <= 13; slot++) drill.getItems().setStackInSlot(slot, stack.copyWithCount(64));
            drill.getTank().setTankType(HbmFluids.WATER);
            drill.getTank().setFill(2000);
            var collect = ExcavatorBlockEntity.class.getDeclaredMethod("collectBedrock", ServerLevel.class, BlockPos.class);
            collect.setAccessible(true);
            collect.invoke(drill, level, target);
            helper.assertTrue(drill.getTank().getFill() == 2000, "Full output must not consume fluid");
            drill.getItems().extractItem(13, 2, false);
            collect.invoke(drill, level, target);
            var saved = drill.saveWithoutMetadata();
            helper.assertTrue(drill.getTank().getFill() == 1000 && ItemStack.matches(
                    ItemStack.of(saved.getCompound("pendingBedrock")), stack.copyWithCount(5)), "Only the five undelivered items remain pending");
            drill.load(saved);
            collect.invoke(drill, level, target);
            helper.assertTrue(drill.getTank().getFill() == 1000, "Pending output cannot trigger another fluid debit");
            var time = (ServerLevelData) level.getLevelData();
            long oldTime = time.getGameTime();
            try {
                drill.getItems().extractItem(13, 3, false);
                time.setGameTime(20);
                ExcavatorBlockEntity.serverTick(level, pos, state, drill);
                helper.assertTrue(drill.getTank().getFill() == 1000 && drill.getItems().getStackInSlot(13).getCount() == 64
                        && ItemStack.matches(ItemStack.of(drill.saveWithoutMetadata().getCompound("pendingBedrock")),
                                stack.copyWithCount(2)), "An idle retry delivers three items without another fluid debit");
            } finally {
                time.setGameTime(oldTime);
            }
            level.destroyBlock(pos, true);
            int total = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).stream()
                    .map(ItemEntity::getItem).filter(s -> ItemStack.isSameItemSameTags(s, stack)).mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(total == 9 * 64 + 2 && drill.getDrops().isEmpty()
                    && !drill.saveWithoutMetadata().contains("pendingBedrock"), "Dismantling releases paid output exactly once, total " + total);
        } finally {
            drill.getDrops();
            level.removeBlock(target, false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(1)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerSuction")
    public static void miningLaserSuctionUsesTargetCenterAndFiltersBeforeStorage(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var target = pos.below(2);
        var center = Vec3.atCenterOf(target);
        var state = ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState();
        level.setBlock(pos, state, 2);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        var inside = new ArmorStand(level, center.x + .8, center.y, center.z);
        var outside = new ArmorStand(level, center.x + 1.5, center.y, center.z);
        try {
            for (var p : BlockPos.betweenClosed(target.offset(-1, 0, -1), target.offset(1, 0, 1))) {
                level.removeBlock(p, false);
            }
            var far = new ItemEntity(level, center.x + 3.4, center.y, center.z, new ItemStack(Items.DIAMOND));
            var high = new ItemEntity(level, center.x, center.y + 1.25, center.z, new ItemStack(Items.EMERALD));
            var near = new ItemEntity(level, center.x + 2.9, center.y, center.z, new ItemStack(Items.GOLD_INGOT));
            var trash = new ItemEntity(level, center.x, center.y, center.z, new ItemStack(Items.COBBLED_DEEPSLATE));
            var oil = new ItemEntity(level, center.x, center.y, center.z, new ItemStack(ModBlocks.legacyBlock("ore_oil").get()));
            for (var entity : List.of(far, high, near, trash, oil)) level.addFreshEntity(entity);
            level.addFreshEntity(inside);
            level.addFreshEntity(outside);
            laser.getItems().setStackInSlot(8, new ItemStack(ModItems.UPGRADE_NULLIFIER.get()));
            var tag = laser.saveWithoutMetadata();
            tag.putBoolean("isOn", true);
            tag.putDouble("breakProgress", 1.0);
            laser.load(tag);
            laser.setPower(10000);
            level.setBlock(target, Blocks.STONE.defaultBlockState(), 2);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            helper.assertTrue(far.isAlive() && high.isAlive() && !near.isAlive(), "Suction from the center of " + target
                    + " far/high/near alive=" + far.isAlive() + "/" + high.isAlive() + "/" + near.isAlive()
                    + " laser at " + new BlockPos(laser.getTargetX(), laser.getTargetY(), laser.getTargetZ())
                    + " target state " + level.getBlockState(target) + " oil=" + laser.getOilTank().getFill());
            helper.assertTrue(!trash.isAlive() && !oil.isAlive() && laser.getOilTank().getFill() == 500,
                    "Oil and deep stone are handled before storage");
            helper.assertTrue(inside.getRemainingFireTicks() == 100 && !outside.isOnFire(),
                    "Only entities in the smaller two-block box burn for five seconds");
            var drops = laser.getDrops();
            helper.assertTrue(drops.size() == 2 && drops.stream().anyMatch(stack -> stack.is(Items.GOLD_INGOT)),
                    "Only the upgrade and the in-range valuable drop remain");
            laser.load(tag);
            laser.setPower(10000);
            laser.getOilTank().setFill(63900);
            for (int slot = 9; slot <= 29; slot++) laser.getItems().setStackInSlot(slot, new ItemStack(Items.GOLD_INGOT, 64));
            laser.getItems().setStackInSlot(29, new ItemStack(Items.GOLD_INGOT, 63));
            var coins = new ItemEntity(level, center.x, center.y, center.z, new ItemStack(Items.GOLD_INGOT, 3));
            var moreOil = new ItemEntity(level, center.x, center.y, center.z, new ItemStack(ModBlocks.legacyBlock("ore_oil").get()));
            level.addFreshEntity(coins);
            level.addFreshEntity(moreOil);
            level.setBlock(target, Blocks.STONE.defaultBlockState(), 2);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            helper.assertTrue(coins.isAlive() && coins.getItem().getCount() == 2 && !moreOil.isAlive()
                    && laser.getItems().getStackInSlot(29).getCount() == 64 && laser.getOilTank().getFill() == 64000,
                    "Full storage leaves the excess in the world and oil is capped independently");
        } finally {
            inside.discard();
            outside.discard();
            laser.getDrops();
            level.removeBlock(pos, false);
            level.removeBlock(target, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(4)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerLaserBottom")
    public static void miningLaserDamsAllSixNeighborsAndWrapsAtTheDimensionBottom(GameTestHelper helper) {
        var level = helper.getLevel();
        var bottom = helper.absolutePos(new BlockPos(3, 0, 3)).atY(level.getMinBuildHeight());
        var pos = bottom.above(5);
        var top = pos.below(2);
        var pool = top.below();
        var state = ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState();
        var before = new java.util.LinkedHashMap<BlockPos, BlockState>();
        for (var p : BlockPos.betweenClosed(bottom.offset(-1, 0, -1), top.offset(1, 0, 1))) {
            before.put(p.immutable(), level.getBlockState(p));
            level.removeBlock(p, false);
        }
        before.put(pos, level.getBlockState(pos));
        level.setBlock(pos, state, 2);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        try {
            level.setBlock(pool, Blocks.WATER.defaultBlockState(), 2);
            for (var side : Direction.values()) level.setBlock(pool.relative(side), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(top.east(), Blocks.WATER.defaultBlockState(), 2);
            var initial = laser.saveWithoutMetadata();
            initial.putBoolean("isOn", true);
            laser.load(initial);
            laser.setPower(40000);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            helper.assertTrue(!laser.hasBeam() && laser.getTargetY() == pool.getY()
                    && level.isEmptyBlock(pool) && level.getBlockState(top.east()).is(Blocks.WATER),
                    "An empty scan drains the new endpoint, leaving unrelated liquid alone");
            for (var side : Direction.values()) {
                var dam = pool.relative(side);
                helper.assertTrue(level.getBlockState(dam).is(ModBlocks.BARRICADE.get()), "Missing dam at " + side);
                level.removeBlock(dam, false);
            }
            level.setBlock(bottom, Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(bottom.above(), Blocks.BEDROCK.defaultBlockState(), 2);
            level.setBlock(bottom.above().east(), Blocks.BARRIER.defaultBlockState(), 2);
            for (int i = 0; i < 2; i++) MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            helper.assertTrue(laser.getTargetY() == bottom.getY() && !laser.hasBeam() && level.getBlockState(bottom).is(Blocks.WATER)
                    && level.getBlockState(bottom.above()).is(Blocks.BEDROCK) && level.getBlockState(bottom.above().east()).is(Blocks.BARRIER),
                    "Negative-height scans skip unbreakable blocks and never drain the reserved bottom");
            level.setBlock(top, Blocks.OAK_LOG.defaultBlockState(), 2);
            MiningLaserBlockEntity.serverTick(level, pos, state, laser);
            helper.assertTrue(laser.getPower() == 0 && laser.getTargetY() == top.getY() && laser.hasBeam()
                    && Math.abs(laser.getBreakProgress() - 1.0 / 30) < 1E-6, "The next paid scan wraps to the top");
        } finally {
            laser.getDrops();
            before.forEach((p, original) -> level.setBlock(p, original, 2));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerRealProcessing")
    public static void miningLaserProcessesRealOresInPriorityOrderAndPlaysInstalledScremOnly(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        var target = pos.below(2);
        level.setBlock(pos, ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState(), 2);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        var slots = laser.getItems();
        var sounds = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        java.util.function.Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() == level && event.getSound() != null && event.getSound().value() == ModSounds.BLOCK_SCREM.get()) {
                sounds.add(event);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            slots.setStackInSlot(1, new ItemStack(ModItems.UPGRADE_SMELTER.get()));
            slots.setStackInSlot(2, new ItemStack(ModItems.UPGRADE_SHREDDER.get()));
            slots.setStackInSlot(3, new ItemStack(ModItems.UPGRADE_CENTRIFUGE.get()));
            slots.setStackInSlot(4, new ItemStack(ModItems.UPGRADE_CRYSTALLIZER.get()));
            slots.setStackInSlot(5, new ItemStack(ModItems.UPGRADE_FORTUNE_3.get()));
            slots.setStackInSlot(8, new ItemStack(ModItems.UPGRADE_SCREM.get()));
            var tag = laser.saveWithoutMetadata();
            tag.putBoolean("isOn", true);
            laser.load(tag);
            var powder = ModItems.IRON_POWDER.get();
            var iron = Blocks.IRON_ORE;
            checkLaserOutput(helper, laser, iron, new ItemStack(ModItems.legacyItem("crystal_iron").get()));
            checkLaserOutput(helper, laser, ModBlocks.legacyBlock("ore_uranium").get(),
                    new ItemStack(ModItems.legacyItem("crystal_uranium").get()));
            helper.assertTrue(sounds.size() == 2 && sounds.stream().allMatch(sound ->
                    sound.getPosition().equals(Vec3.atCenterOf(target)) && sound.getNewVolume() == 2000.0F
                            && sound.getNewPitch() == 1.0F), "One SCREM sound at each successfully broken block");
            slots.setStackInSlot(8, ItemStack.EMPTY);
            slots.setStackInSlot(4, ItemStack.EMPTY);
            checkLaserOutput(helper, laser, iron, new ItemStack(powder, 3), new ItemStack(Items.GRAVEL));
            slots.setStackInSlot(7, new ItemStack(ModItems.UPGRADE_NULLIFIER.get()));
            checkLaserOutput(helper, laser, iron, new ItemStack(powder, 3));
            slots.setStackInSlot(3, ItemStack.EMPTY);
            checkLaserOutput(helper, laser, iron, new ItemStack(powder, 2));
            slots.setStackInSlot(2, ItemStack.EMPTY);
            checkLaserOutput(helper, laser, iron, new ItemStack(Items.IRON_INGOT));
            slots.setStackInSlot(1, ItemStack.EMPTY);
            slots.setStackInSlot(7, ItemStack.EMPTY);
            checkLaserOutput(helper, laser, Blocks.GRAVEL, new ItemStack(Items.FLINT));
            helper.assertTrue(sounds.size() == 2, "Removing SCREM stops the sound on the next break");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
            laser.getDrops();
            level.removeBlock(target, false);
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(target).inflate(3)).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    private static void checkLaserOutput(GameTestHelper helper, MiningLaserBlockEntity laser, Block block, ItemStack... expected) {
        var level = helper.getLevel();
        var pos = laser.getBlockPos();
        var target = pos.below(2);
        level.setBlock(target, block.defaultBlockState(), 2);
        laser.setPower(2_000_000);
        for (int i = 0; i < 200 && level.getBlockState(target).is(block); i++) {
            MiningLaserBlockEntity.serverTick(level, pos, laser.getBlockState(), laser);
        }
        var results = new ArrayList<ItemStack>();
        for (int i = MiningLaserBlockEntity.SLOT_OUTPUT_START; i <= MiningLaserBlockEntity.SLOT_OUTPUT_END; i++) {
            ItemStack stack = laser.getItems().extractItem(i, 64, false);
            if (!stack.isEmpty()) results.add(stack);
        }
        // The order of the item entities in the pickup box is not significant.
        var message = "Mined " + block + " expected=" + List.of(expected) + " actual=" + results;
        helper.assertTrue(level.isEmptyBlock(target) && results.size() == expected.length, message);
        for (ItemStack wanted : expected) {
            var match = results.stream().filter(stack -> ItemStack.matches(stack, wanted)).findFirst();
            helper.assertTrue(match.isPresent(), message);
            results.remove(match.orElseThrow());
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "minerSingleInput")
    public static void miningLaserHonorsSingleBlockRecipeCountsAndOrdinaryLootFallback(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(3, 200, 3));
        level.setBlock(pos, ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState(), 2);
        var laser = (MiningLaserBlockEntity) level.getBlockEntity(pos);
        try {
            var recipes = new ArrayList<Recipe<?>>(original);
            var tag = laser.saveWithoutMetadata();
            tag.putBoolean("isOn", true);
            laser.load(tag);
            var upgrades = List.of(ModItems.UPGRADE_SHREDDER, ModItems.UPGRADE_CENTRIFUGE, ModItems.UPGRADE_CRYSTALLIZER);
            var machines = List.of(ItemProcessingRecipe.Machine.SHREDDER, ItemProcessingRecipe.Machine.CENTRIFUGE,
                    ItemProcessingRecipe.Machine.CRYSTALLIZER);
            for (var machine : machines) {
                var fluid = machine == ItemProcessingRecipe.Machine.CRYSTALLIZER
                        ? Optional.of(new HbmFluidStack(HbmFluids.PEROXIDE, 500)) : Optional.<HbmFluidStack>empty();
                recipes.add(new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_two_logs_" + machine.ordinal()),
                        machine, HbmIngredient.of(Blocks.OAK_LOG, 2), List.of(HbmItemOutput.of(new ItemStack(Items.DIAMOND))),
                        fluid, 1, 0, -1000));
                var zero = machine == ItemProcessingRecipe.Machine.SHREDDER ? HbmItemOutput.of(new ItemStack(ModItems.SCRAP.get()))
                        : HbmItemOutput.chance(new ItemStack(Items.DIAMOND), 0);
                recipes.add(new ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_empty_log_" + machine.ordinal()),
                        machine, HbmIngredient.of(Blocks.BIRCH_LOG, 1), List.of(zero), fluid, 1, 0, -1000));
            }
            manager.replaceRecipes(recipes);
            laser.getItems().setStackInSlot(1, new ItemStack(ModItems.UPGRADE_SMELTER.get()));
            for (var upgrade : upgrades) {
                laser.getItems().setStackInSlot(8, new ItemStack(upgrade.get()));
                // The built-in logs tag is a valid one-input shredder alternative.
                checkLaserOutput(helper, laser, Blocks.OAK_LOG, upgrade == ModItems.UPGRADE_SHREDDER
                        ? new ItemStack(ModItems.legacyItem("powder_sawdust").get(), 4) : new ItemStack(Items.OAK_LOG));
                checkLaserOutput(helper, laser, Blocks.BIRCH_LOG, new ItemStack(Items.BIRCH_LOG));
            }
        } finally {
            manager.replaceRecipes(original);
            laser.getDrops();
            level.removeBlock(pos.below(2), false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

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
        var bulk = (List<ItemStack>) crush.invoke(excavator, level, List.of(new ItemStack(Items.RAW_COPPER, 64)));
        helper.assertTrue(same(bulk, List.of(new ItemStack(ModItems.COPPER_POWDER.get(), 64),
                new ItemStack(ModItems.COPPER_POWDER.get(), 32))), "Large batches split before entity and inventory delivery");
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
