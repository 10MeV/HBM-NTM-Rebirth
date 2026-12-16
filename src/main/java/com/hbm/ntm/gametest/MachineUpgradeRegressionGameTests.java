package com.hbm.ntm.gametest;

import com.hbm.ntm.util.HbmTextUtil;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.ROR;
import com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.ArcWelderBlockEntity;
import com.hbm.ntm.blockentity.ElectricFurnaceBlockEntity;
import com.hbm.ntm.blockentity.ExcavatorBlockEntity;
import com.hbm.ntm.blockentity.ForceFieldBlockEntity;
import com.hbm.ntm.blockentity.OilDrillBlockEntity;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.item.TurretBiometryItem;
import com.hbm.ntm.menu.ArcWelderMenu;
import com.hbm.ntm.menu.ElectricFurnaceMenu;
import com.hbm.ntm.menu.ExcavatorMenu;
import com.hbm.ntm.menu.OilDrillMenu;
import com.hbm.ntm.menu.TurretMenu;
import com.hbm.ntm.multiblock.MultiblockCoreBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.turret.ArtilleryTargetReceiver;
import com.hbm.ntm.turret.TurretArtyBlockEntity;
import com.hbm.ntm.turret.TurretBlockEntityBase;
import com.hbm.ntm.turret.TurretHimarsBlockEntity;
import com.hbm.ntm.turret.TurretMaxwellBlockEntity;
import com.hbm.ntm.turret.TurretSentryBlockEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandlerModifiable;

@PrefixGameTestTemplate(false)
public final class MachineUpgradeRegressionGameTests {
    private MachineUpgradeRegressionGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "upgradeTargetRevalidation")
    public static void lockedTurretsRecheckCategoryFlagsAndChangedBiometryChips(GameTestHelper helper) {
        var level = helper.getLevel();
        var turret = new TargetingProbe(helper.absolutePos(new BlockPos(1, 4, 1)),
                ModBlocks.TURRET_SENTRY.get().defaultBlockState());
        turret.setLevel(level);
        var cow = EntityType.COW.create(level);
        cow.setCustomName(Component.literal("protected_upgrade_test"));
        cow.setPos(turret.getBlockPos().getX(), turret.getBlockPos().getY() + 1,
                turret.getBlockPos().getZ() + 20);
        ROR.run(turret, "setActive!1");
        ROR.run(turret, "targetAnimals!1");
        turret.lock(cow);
        turret.tick();
        equal(1, turret.shots, "an eligible existing target must still fire");

        turret.handleClientControl(null, TurretBlockEntityBase.targetControlTag("friendly"));
        turret.tick();
        check(turret.target() == null && turret.getTargetPos() == null,
                "GUI category change must clear the locked target before firing");
        equal(1, turret.shots, "a disabled target category must not receive another shot");

        ROR.run(turret, "targetAnimals!1");
        turret.getItems().setStackInSlot(TurretBlockEntityBase.SLOT_CHIP, new ItemStack(ModItems.TURRET_CHIP.get()));
        turret.lock(cow);
        ROR.run(turret, "addWhitelist!protected_upgrade_test");
        turret.tick();
        check(turret.target() == null, "in-place whitelist edits must release a locked entity");
        equal(1, turret.shots, "a newly whitelisted entity must not receive another shot");

        ROR.run(turret, "removeWhitelist!protected_upgrade_test");
        turret.lock(cow);
        turret.tick();
        equal(2, turret.shots, "removing protection must allow an eligible entity again");
        var replacement = new ItemStack(ModItems.TURRET_CHIP.get());
        TurretBiometryItem.addName(replacement, "protected_upgrade_test");
        turret.getItems().setStackInSlot(TurretBlockEntityBase.SLOT_CHIP, replacement);
        turret.tick();
        check(turret.target() == null, "replacing the chip must revalidate its existing target");

        var zombie = EntityType.ZOMBIE.create(level);
        ROR.run(turret, "targetAnimals!0");
        turret.lock(zombie);
        ROR.run(turret, "targetMobs!0");
        turret.tick();
        check(turret.target() == null, "ROR hostile-category changes must release a locked entity");
        equal(0, turret.getStattrak(), "policy changes must never count as kills");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "upgradeArtilleryModeSwitch")
    public static void artilleryModeSwitchesReleaseEntitiesAndApplyFreshManualCoordinates(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var arty = new TurretArtyBlockEntity(pos, ModBlocks.TURRET_ARTY.get().defaultBlockState());
        var himars = new TurretHimarsBlockEntity(pos, ModBlocks.TURRET_HIMARS.get().defaultBlockState());
        CompoundTag cycle = TurretBlockEntityBase.controlTag("cycle_artillery_mode");
        arty.handleClientControl(null, cycle); // Cannon -> manual on the next change.
        for (TurretBlockEntityBase turret : List.of(arty, himars)) {
            turret.setLevel(level);
            turret.setPower(turret.getMaxPower());
            ROR.run(turret, "setActive!1");
            var oldTarget = EntityType.COW.create(level);
            oldTarget.setPos(pos.getX() + 300, pos.getY() + 3, pos.getZ());
            setField(turret, "target", oldTarget);
            setField(turret, "targetPos", oldTarget.position());
            turret.handleClientControl(null, cycle);
            check(field(turret, "target") == null && turret.getTargetPos() == null,
                    "entering manual mode must release both parts of the old automatic lock");
            Vec3 manual = Vec3.atCenterOf(pos).add(600, 5, 200);
            check(((ArtilleryTargetReceiver) turret).enqueueTarget(manual.x, manual.y, manual.z),
                    "the manual command must enter the real artillery queue");
            invoke(turret, "tickTargeting");
            check(manual.equals(turret.getTargetPos()), "manual coordinates must replace the old entity position");
            invoke(turret, "tickTargeting");
            check(manual.equals(turret.getTargetPos()), "the old entity must not overwrite the manual target later");
            turret.handleClientControl(null, cycle);
            check(turret.getTargetPos() == null, "returning to automatic mode must clear manual coordinates");
            turret.handleClientControl(null, cycle);
            if (turret == arty) {
                turret.handleClientControl(null, cycle);
            }
            invoke(turret, "updateManualTargeting");
            check(turret.getTargetPos() == null, "switching modes must also discard the previous manual queue");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "upgradeForceFieldRemoval")
    public static void forceFieldRemovalAndReloadClampHealthWithoutHealingOrAdvancingCooldown(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var field = new ForceFieldBlockEntity(pos, ModBlocks.MACHINE_FORCEFIELD.get().defaultBlockState());
        field.setLevel(level);
        field.getItems().setStackInSlot(ForceFieldBlockEntity.SLOT_HEALTH, new ItemStack(ModItems.UPGRADE_HEALTH.get(), 16));
        CompoundTag saved = field.saveWithoutMetadata();
        saved.putInt("health", 900);
        saved.putInt("cooldown", 10);
        saved.putInt("blink", 5);
        field.load(saved);
        equal(900, field.getHealth(), "installed upgrades must retain their legitimate saved health");
        equal(10, field.getCooldown(), "loading must not advance shield cooldown");
        equal(5, field.saveWithoutMetadata().getInt("blink"), "loading must not advance visual timers");

        field.getItems().setStackInSlot(ForceFieldBlockEntity.SLOT_HEALTH, new ItemStack(ModItems.UPGRADE_HEALTH.get(), 3));
        ForceFieldBlockEntity.serverTick(level, pos, field.getBlockState(), field);
        equal(250, field.getMaxHealth(), "partial removal updates maximum health");
        equal(250, field.getHealth(), "partial removal must clamp current health even during cooldown");
        equal(ForceFieldBlockEntity.BASE_CONSUMPTION + 3 * ForceFieldBlockEntity.SHIELD_CONSUMPTION,
                field.getPowerCons(), "health and energy cost must refer to the same installed upgrades");
        field.getItems().setStackInSlot(ForceFieldBlockEntity.SLOT_HEALTH, ItemStack.EMPTY);
        ForceFieldBlockEntity.serverTick(level, pos, field.getBlockState(), field);
        equal(100, field.getHealth(), "complete removal must remove excess current health");
        equal(100, field.getMaxHealth(), "complete removal restores the base maximum");

        saved = field.saveWithoutMetadata();
        saved.putInt("health", 900);
        saved.putInt("maxHealth", 900);
        saved.putFloat("radius", 900);
        var restored = new ForceFieldBlockEntity(pos, field.getBlockState());
        restored.load(saved);
        equal(100, restored.getHealth(), "old over-cap saves must be corrected immediately on load");
        equal(100, restored.getMaxHealth(), "saved derived capacity cannot override actual inventory");
        check(restored.getRadius() == ForceFieldBlockEntity.BASE_RADIUS, "saved radius cannot override actual inventory");
        restored.getItems().setStackInSlot(ForceFieldBlockEntity.SLOT_HEALTH, new ItemStack(ModItems.UPGRADE_HEALTH.get(), 16));
        saved = restored.saveWithoutMetadata();
        restored.load(saved);
        equal(100, restored.getHealth(), "reinstalling upgrades must not grant free health");
        equal(900, restored.getMaxHealth(), "reinstalled upgrades must still raise capacity");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ordinaryMachineUnsidedProxies")
    public static void ordinaryMachineUnsidedProxiesKeepExternalSlotPermissions(GameTestHelper helper) {
        record Machine(Block block, int ports, int menuSize, int firstOutput, int[] slots) {}
        var machines = List.of(
                new Machine(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(), 8, 17, 12,
                        new int[] {4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16}),
                new Machine(ModBlocks.MACHINE_CHEMICAL_PLANT.get(), 8, 22, 3, new int[] {4, 5, 6, 7, 8, 9}),
                new Machine(ModBlocks.MACHINE_SOLDERING_STATION.get(), 3, 11, 6, new int[] {0, 1, 2, 3, 4, 5, 6}),
                new Machine(ModBlocks.MACHINE_BLAST_FURNACE.get(), 7, 5, 3, new int[] {1, 2, 0, 3, 4}));
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        for (var machine : machines) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var state = machine.block().defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
                var layout = ((MultiblockCoreBlock) machine.block()).getMultiblockLayout(state, level, pos);
                level.setBlockAndUpdate(pos, state);
                var core = level.getBlockEntity(pos);
                var menu = (IItemHandlerModifiable) core.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                        .orElseThrow(AssertionError::new);
                try {
                    check(MultiblockHelper.fillLayout(level, pos, layout)
                            && MultiblockHelper.isCoreLayoutComplete(level, pos), "complete layout " + state);
                    equal(machine.menuSize(), menu.getSlots(), "full core menu " + state);
                    // Distinguish every physical slot, including hidden settings, by stack count.
                    for (int slot = 0; slot < menu.getSlots(); slot++) {
                        menu.setStackInSlot(slot, new ItemStack(Items.COBBLESTONE, slot + 1));
                    }
                    int ports = 0;
                    for (var offset : layout.offsets()) {
                        if (offset.equals(BlockPos.ZERO)) continue;
                        var dummy = level.getBlockEntity(pos.offset(offset));
                        var capability = dummy.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
                        if (!layout.proxyMode(offset).allows(ForgeCapabilities.ITEM_HANDLER)) {
                            check(!capability.isPresent(), "ordinary shell has no inventory " + state + offset);
                            continue;
                        }
                        ports++;
                        var pipe = capability.orElseThrow(AssertionError::new);
                        var sided = dummy.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN)
                                .orElseThrow(AssertionError::new);
                        equal(machine.slots().length, pipe.getSlots(), "unsided proxy slot count " + state);
                        equal(pipe.getSlots(), sided.getSlots(), "both queries expose the same number of slots");
                        for (int slot = 0; slot < pipe.getSlots(); slot++) {
                            int physical = machine.slots()[slot];
                            int count = physical + 1;
                            equal(count, pipe.getStackInSlot(slot).getCount(), "legacy slot order " + state + offset);
                            boolean output = slot >= machine.firstOutput();
                            check(pipe.extractItem(slot, 1, true).isEmpty() == !output, "simulate output only " + state);
                            equal(count, menu.getStackInSlot(physical).getCount(), "simulation leaves the menu intact");
                            check(pipe.extractItem(slot, 1, false).isEmpty() == !output, "extract output only " + state);
                            equal(count - (output ? 1 : 0), sided.getStackInSlot(slot).getCount(), "shared proxy inventory");
                            if (output) {
                                check(!pipe.isItemValid(slot, new ItemStack(Items.COBBLESTONE))
                                        && !pipe.insertItem(slot, new ItemStack(Items.COBBLESTONE), false).isEmpty(),
                                        "automation cannot refill the product slot");
                                menu.setStackInSlot(physical, new ItemStack(Items.COBBLESTONE, count));
                            }
                        }
                        if (machine.block() == ModBlocks.MACHINE_BLAST_FURNACE.get()) {
                            menu.setStackInSlot(0, ItemStack.EMPTY);
                            check(pipe.insertItem(2, new ItemStack(Items.COAL), false).isEmpty()
                                    && menu.getStackInSlot(0).is(Items.COAL) && pipe.extractItem(2, 1, false).isEmpty(),
                                    "the third external slot feeds internal fuel and never extracts it");
                            menu.setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
                        }
                    }
                    equal(machine.ports(), ports, "all inventory proxies checked " + state);
                } finally {
                    for (int i = 0; i < menu.getSlots(); i++) menu.setStackInSlot(i, ItemStack.EMPTY);
                    level.removeBlock(pos, false);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "arcWelderInputs")
    public static void arcWelderPreviewAndProcessingAgreeAcrossPortsAndUpgrades(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var state = ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState();
        var machine = GenericMachineRecipe.Machine.ARC_WELDER;
        var wire = GenericMachineRecipeRuntime.findByInternalName(level, machine, "arc.wire.copper");
        var lde = GenericMachineRecipeRuntime.findByInternalName(level, machine, "arc.lde.aluminium");
        var motor = GenericMachineRecipeRuntime.findByInternalName(level, machine, "arc.motor");
        check(wire != null && lde != null && motor != null, "expected shipped welder recipes");
        level.setBlockAndUpdate(pos, state);
        var welder = (ArcWelderBlockEntity) level.getBlockEntity(pos);
        var items = welder.getItems();
        var client = new ArcWelderBlockEntity(pos, state);
        try {
            var copper = wire.getItemInputs().get(0).displayStacks().get(0).copyWithCount(8);
            for (int slot : ArcWelderBlockEntity.INPUT_SLOTS) {
                items.setStackInSlot(slot, copper.copy());
                client.handleUpdateTag(welder.getUpdateTag());
                check(client.getDisplayOutput().is(wire.getItemOutputs().get(0).getItem()), "preview slot " + slot);
                ArcWelderBlockEntity.serverTick(level, pos, state, welder);
                equal(200000, welder.getMaxPower(), "unpowered recipe capacity");
                items.setStackInSlot(slot, ItemStack.EMPTY);
            }
            items.setStackInSlot(1, copper.copyWithCount(7));
            welder.setPower(20000);
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            check(!welder.isProcessing(), "insufficient wire");
            items.setStackInSlot(1, copper.copy());
            items.setStackInSlot(2, copper.copy());
            client.handleUpdateTag(welder.getUpdateTag());
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            check(client.getDisplayOutput().isEmpty() && !welder.isProcessing(), "reject extra input");
            items.setStackInSlot(2, ItemStack.EMPTY);
            items.setStackInSlot(3, copper.copy());
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            check(!welder.isProcessing(), "blocked output");
            equal(20000, welder.getPower(), "blocked work must not spend HE");
            items.setStackInSlot(3, ItemStack.EMPTY);
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(1, welder.getProgress(), "middle port starts immediately");
            equal(10000, welder.getPower(), "single tick debit");

            items.setStackInSlot(1, ItemStack.EMPTY);
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            items.setStackInSlot(2, motor.getItemInputs().get(0).displayStacks().get(0).copyWithCount(4));
            items.setStackInSlot(0, motor.getItemInputs().get(1).displayStacks().get(0).copyWithCount(4));
            items.setStackInSlot(6, new ItemStack(ModItems.UPGRADE_OVERDRIVE_2.get()));
            for (int i = 0; i < 34; i++) {
                welder.setPower(2000);
                ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            }
            equal(0, welder.getProgress(), "overdrive completion must not advance the next batch");
            equal(2, items.getStackInSlot(0).getCount(), "reversed dense wire debit");
            equal(2, items.getStackInSlot(2).getCount(), "reversed plate debit");
            equal(2, items.getStackInSlot(3).getCount(), "one motor batch");

            items.setStackInSlot(3, ItemStack.EMPTY);
            items.setStackInSlot(6, new ItemStack(ModItems.UPGRADE_POWER_2.get()));
            for (int i = 0; i < 3; i++) {
                var input = lde.getItemInputs().get(i);
                items.setStackInSlot(2 - i, input.displayStacks().get(0).copyWithCount(input.count()));
            }
            welder.setPower(10000);
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(3334, welder.getConsumption(), "power upgrade integer cost");
            equal(6666, welder.getPower(), "charged cost must equal displayed cost");
        } finally {
            for (int i = 0; i < items.getSlots(); i++) {
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderFixedTank")
    public static void arcWelderRetainsFixedInputTankAndDrainsOldOverfillWithoutLoss(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 4, 2));
        var state = ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState();
        var recipe = GenericMachineRecipeRuntime.findByInternalName(level,
                GenericMachineRecipe.Machine.ARC_WELDER, "arc.plate.osmiridium");
        check(recipe != null, "published large gas recipe exists");
        var gas = recipe.getFluidInputs().get(0);
        equal(16000, gas.amount(), "published gas demand");
        level.setBlockAndUpdate(pos, state);
        var welder = (ArcWelderBlockEntity) level.getBlockEntity(pos);
        var items = welder.getItems();
        var tank = welder.getInputTank();
        try {
            var input = recipe.getItemInputs().get(0);
            items.setStackInSlot(2, input.displayStacks().get(0).copyWithCount(input.count() * 2));
            tank.conform(gas).setFill(24000);
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(24000, tank.getMaxFill(), "identifying a recipe cannot resize the input tank");
            welder.setPower(recipe.getPower());
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(1, welder.getProgress(), "large recipe starts");
            equal(24000, tank.getMaxFill(), "working tank remains fixed");
            equal(24000, tank.getFill(), "gas is debited only at completion");
            var saved = welder.saveWithoutMetadata();
            saved.putInt("t_max", 32000);
            saved.putInt("t", 30000);
            saved.putInt("progress", recipe.getDuration() - 1);
            var partial = saved.copy();
            partial.remove("t_max");
            partial.remove("t");
            partial.putString("t_type", gas.type().getName());
            partial.putShort("t_p", (short) 2);
            welder.load(partial);
            check(tank.getTankType() == gas.type() && tank.getPressure() == 2 && tank.getFill() == 0
                    && tank.getMaxFill() == 24000, "empty tank restores the selected gas and pressure");
            partial.putInt("t", 30000);
            partial.remove("t_type");
            partial.putInt("t_type_id", gas.type().getId());
            welder.load(partial);
            check(tank.getTankType() == gas.type() && tank.getPressure() == 2 && tank.getFill() == 30000
                    && tank.getMaxFill() == 30000, "missing capacity preserves the whole saved batch with no spare room");
            equal(11, welder.transferFluid(gas.type(), 2, 11), "restored excess gas blocks additional input");
            var reloaded = new ArcWelderBlockEntity(pos, state);
            reloaded.load(welder.saveWithoutMetadata());
            check(tank.snapshot().equals(reloaded.getInputTank().snapshot()), "recovered gas survives another reload");
            welder.load(saved);
            equal(30000, tank.getFill(), "overfill survives old save");
            equal(11, welder.transferFluid(gas.type(), gas.pressure(), 11), "no extra fill while over capacity");
            welder.setPower(recipe.getPower());
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(14000, tank.getFill(), "debit exactly one gas batch from old overfill");
            equal(24000, tank.getMaxFill(), "tank returns to the fixed capacity");
            equal(input.count(), items.getStackInSlot(2).getCount(), "one input batch remains");
            check(ItemStack.matches(recipe.getItemOutputs().get(0), items.getStackInSlot(3)), "one exact plate output");
            var restored = new ArcWelderBlockEntity(pos, state);
            restored.load(welder.saveWithoutMetadata());
            equal(14000, restored.getInputTank().getFill(), "remaining gas survives another reload");
            equal(24000, restored.getInputTank().getMaxFill(), "no excess storage reappears");
        } finally {
            items.setStackInSlot(2, ItemStack.EMPTY);
            items.setStackInSlot(3, ItemStack.EMPTY);
            tank.setFill(0);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderRecipeIdentity")
    public static void arcWelderUsesMatchedRecipeAndRefusesOversizedOutputBeforeCharging(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 4, 2));
        var state = ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var machine = GenericMachineRecipe.Machine.ARC_WELDER;
        var missing = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_welder_missing"), machine,
                "audit.missing", 1, 1, List.of(HbmIngredient.of(Items.DIRT, 2)), List.of(),
                List.of(), List.of(), List.of(), ItemStack.EMPTY, false, null, null, null, 0);
        var other = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_welder_other"), machine,
                "audit.same.name", 1, 150, List.of(HbmIngredient.of(Items.GRAVEL, 1)), List.of(),
                List.of(HbmItemOutput.of(new ItemStack(Items.GOLD_INGOT))), List.of(), List.of(), ItemStack.EMPTY,
                false, null, null, null, 1);
        var actual = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_welder_actual"), machine,
                "audit.same.name", 1, 23, List.of(HbmIngredient.of(Items.DIRT, 2)), List.of(),
                List.of(HbmItemOutput.of(new ItemStack(Items.CLAY_BALL))), List.of(), List.of(), ItemStack.EMPTY,
                false, null, null, null, 2);
        var oversize = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_welder_overflow"), machine,
                "audit.overflow", 1, 5, List.of(HbmIngredient.of(Items.DIRT, 2)), List.of(),
                List.of(HbmItemOutput.oneOf(List.of(new HbmItemOutput.Entry(new ItemStack(Items.IRON_INGOT), 1F, 1),
                        new HbmItemOutput.Entry(new ItemStack(Items.ENDER_PEARL, 17), 1F, 1)))),
                List.of(), List.of(), ItemStack.EMPTY, false, null, null, null);
        level.setBlockAndUpdate(pos, state);
        var welder = (ArcWelderBlockEntity) level.getBlockEntity(pos);
        var items = welder.getItems();
        try {
            manager.replaceRecipes(List.of(missing));
            items.setStackInSlot(0, new ItemStack(Items.DIRT, 5));
            welder.setPower(200);
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            check(welder.getSelectedRecipeDefinition() == null && !welder.isProcessing()
                    && welder.getPower() == 200 && items.getStackInSlot(0).getCount() == 5,
                    "incomplete recipe without a product does not spend HE or materials");
            manager.replaceRecipes(List.of(oversize));
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(200, welder.getPower(), "oversized choice blocks before charging");
            equal(5, items.getStackInSlot(0).getCount(), "blocked choice preserves inputs");
            check(items.getStackInSlot(3).isEmpty(), "no oversized result or partial batch");
            manager.replaceRecipes(List.of(missing, other, actual));
            check(welder.getSelectedRecipeDefinition() == actual, "input selects the matching duplicate name");
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            equal(177, welder.getPower(), "cost follows the matched recipe");
            equal(3, items.getStackInSlot(0).getCount(), "debit follows the matched recipe");
            check(ItemStack.matches(new ItemStack(Items.CLAY_BALL), items.getStackInSlot(3)), "matched output only");
            var largeBatch = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_welder_bulk"), machine,
                    "audit.bulk", 1, 7, List.of(HbmIngredient.of(Items.ENDER_PEARL, 17)), List.of(),
                    List.of(HbmItemOutput.of(new ItemStack(Items.CLAY_BALL))), List.of(), List.of(), ItemStack.EMPTY,
                    false, null, null, null);
            manager.replaceRecipes(List.of(largeBatch));
            var stack = new ItemStack(Items.ENDER_PEARL, 18);
            stack.getOrCreateTag().putString("batch", "legacy");
            items.setStackInSlot(0, stack.copy());
            welder.load(welder.saveWithoutMetadata());
            ArcWelderBlockEntity.serverTick(level, pos, state, welder);
            check(ItemStack.matches(stack.copyWithCount(1), items.getStackInSlot(0))
                    && items.getStackInSlot(3).getCount() == 2 && welder.getPower() == 170,
                    "old overstacked input pays the entire batch and retains the tagged remainder");
        } finally {
            manager.replaceRecipes(saved);
            items.setStackInSlot(0, ItemStack.EMPTY);
            items.setStackInSlot(3, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "upgradeMenuDescriptions")
    public static void upgradeMenusExposeMachineDescriptionsAndRespectSupportedTypes(GameTestHelper helper) {
        var inventory = FakePlayerFactory.getMinecraft(helper.getLevel()).getInventory();
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var furnace = new ElectricFurnaceBlockEntity(pos, ModBlocks.MACHINE_ELECTRIC_FURNACE_OFF.get().defaultBlockState());
        var excavator = new ExcavatorBlockEntity(pos, ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState());
        var welder = new ArcWelderBlockEntity(pos, ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState());
        for (AbstractContainerMenu menu : List.of(new ElectricFurnaceMenu(1, inventory, furnace),
                new ExcavatorMenu(2, inventory, excavator), new ArcWelderMenu(3, inventory, welder))) {
            check(menu instanceof LegacyUpgradeInfoProvider, "the actual menu must expose contextual descriptions");
            var provider = (LegacyUpgradeInfoProvider) menu;
            for (UpgradeType type : provider.getValidUpgrades().keySet()) {
                for (int tier = 1; tier <= 3; tier++) {
                    check(provider.canProvideInfo(type, tier, false), "supported tiers must have descriptions");
                    var info = new ArrayList<Component>();
                    provider.provideInfo(type, tier, info, false);
                    check(!info.isEmpty(), "supported upgrades must not expose empty descriptions");
                }
                check(!provider.canProvideInfo(type, 4, false), "over-limit tiers must be rejected");
            }
            check(!provider.canProvideInfo(UpgradeType.AFTERBURN, 1, false), "unsupported types must not gain descriptions");
        }
        var maxwell = new TurretMaxwellBlockEntity(pos, ModBlocks.TURRET_MAXWELL.get().defaultBlockState());
        LegacyUpgradeInfoProvider maxwellMenu = new TurretMenu(3, inventory, maxwell);
        var info = new ArrayList<Component>();
        maxwellMenu.provideInfo(UpgradeType.AFTERBURN, 3, info, false);
        check(hasTranslation(info, "text.hbm_ntm_rebirth.7e6c5f17ea34", 9),
                "Maxwell afterburn descriptions must show the actual tier duration");
        LegacyUpgradeInfoProvider ordinaryMenu = new TurretMenu(4, inventory,
                new TurretSentryBlockEntity(pos, ModBlocks.TURRET_SENTRY.get().defaultBlockState()));
        check(ordinaryMenu.getValidUpgrades().isEmpty() && !ordinaryMenu.canProvideInfo(UpgradeType.SPEED, 1, false),
                "ordinary turrets must not advertise Maxwell upgrade support");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "upgradeOilDrillDescriptions")
    public static void oilDrillDescriptionsMatchConfiguredRoundingAndAfterburnForEveryVariant(GameTestHelper helper) {
        var level = helper.getLevel();
        var inventory = FakePlayerFactory.getMinecraft(level).getInventory();
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        for (var block : List.of(ModBlocks.MACHINE_WELL.get(), ModBlocks.MACHINE_PUMPJACK.get(),
                ModBlocks.MACHINE_FRACKING_TOWER.get())) {
            var drill = new OilDrillBlockEntity(pos, block.defaultBlockState());
            LegacyUpgradeInfoProvider menu = new OilDrillMenu(1, inventory, drill);
            for (var item : List.of(ModItems.UPGRADE_SPEED_3.get(), ModItems.UPGRADE_POWER_3.get(),
                    ModItems.UPGRADE_OVERDRIVE_3.get(), ModItems.UPGRADE_AFTERBURN_3.get())) {
                drill.getItems().setStackInSlot(OilDrillBlockEntity.SLOT_UPGRADE_START, new ItemStack(item));
                invoke(drill, "updateUpgrades");
                var type = ((com.hbm.ntm.item.ItemMachineUpgrade) item).getUpgradeType();
                var info = new ArrayList<Component>();
                check(menu.canProvideInfo(type, 3, false), "oil drill menus must expose supported upgrades");
                menu.provideInfo(type, 3, info, false);
                if (type == UpgradeType.AFTERBURN) {
                    check(hasTranslation(info, LegacyUpgradeInfoProvider.KEY_BURN, 30, "3k"),
                            "afterburn descriptions must show the capped fuel and power rates");
                } else {
                    check(hasTranslation(info, LegacyUpgradeInfoProvider.KEY_DELAY, drill.getDelayEff() + "t"),
                            "delay descriptions must preserve each configured drill's integer rounding");
                    check(hasTranslation(info, LegacyUpgradeInfoProvider.KEY_CONSUMPTION,
                                    HbmTextUtil.formatEnergyPerSecond(drill.getPowerReqEff())),
                            "energy descriptions must use the actual drill calculation");
                }
            }
            check(!menu.canProvideInfo(UpgradeType.EFFECT, 1, false), "oil drills must not advertise unsupported effects");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "upgradeMaxwellLiveChanges")
    public static void maxwellUpgradeInsertionRemovalAndReloadTakeEffectOnTheNextTick(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var turret = new TurretMaxwellBlockEntity(pos, ModBlocks.TURRET_MAXWELL.get().defaultBlockState());
        invoke(turret, "updateServerTick");
        turret.getItems().setStackInSlot(1, new ItemStack(ModItems.UPGRADE_POWER_3.get()));
        invoke(turret, "updateServerTick");
        equal(9100, ((Number) invoke(turret, "getConsumption")).longValue(), "new upgrades must not wait for the poll timer");
        turret.getItems().setStackInSlot(1, ItemStack.EMPTY);
        invoke(turret, "updateServerTick");
        equal(10000, ((Number) invoke(turret, "getConsumption")).longValue(), "removed upgrades must not leave a temporary discount");
        for (int slot = 1; slot <= 9; slot++) {
            turret.getItems().setStackInSlot(slot, new ItemStack(ModItems.UPGRADE_POWER_3.get()));
        }
        invoke(turret, "updateServerTick");
        equal(1900, ((Number) invoke(turret, "getConsumption")).longValue(), "all nine slots must still sum up to the source cap of 27");
        CompoundTag full = turret.saveWithoutMetadata();
        for (int slot = 1; slot <= 9; slot++) {
            turret.getItems().setStackInSlot(slot, ItemStack.EMPTY);
        }
        invoke(turret, "updateServerTick");
        turret.load(full);
        invoke(turret, "updateServerTick");
        equal(1900, ((Number) invoke(turret, "getConsumption")).longValue(), "loading inventory into an existing instance must invalidate upgrade state");
        turret.getItems().setStackInSlot(1, new ItemStack(ModItems.UPGRADE_EFFECT_3.get()));
        invoke(turret, "updateServerTick");
        check(((Number) invoke(turret, "getDetectorRange")).doubleValue() == 73,
                "changing upgrade types must update the target envelope on the next tick");
        turret.getItems().setStackInSlot(1, ItemStack.EMPTY);
        invoke(turret, "updateServerTick");
        check(((Number) invoke(turret, "getDetectorRange")).doubleValue() == 64,
                "removing range upgrades must restore the ordinary target envelope");
        helper.succeed();
    }

    private static boolean hasTranslation(List<Component> lines, String key, Object... args) {
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text
                && text.getKey().equals(key) && Arrays.equals(args, text.getArgs()));
    }

    private static Object field(Object instance, String name) {
        try {
            Field field = findField(instance.getClass(), name);
            return field.get(instance);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static void setField(Object instance, String name, Object value) {
        try {
            findField(instance.getClass(), name).set(instance, value);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static Field findField(Class<?> type, String name) throws ReflectiveOperationException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Object invoke(Object instance, String name) {
        for (Class<?> current = instance.getClass(); current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name);
                method.setAccessible(true);
                return method.invoke(instance);
            } catch (NoSuchMethodException ignored) {
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
        }
        throw new AssertionError("Missing method " + name);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void equal(long expected, long actual, String message) {
        check(expected == actual, message + ": expected " + expected + ", got " + actual);
    }

    /** Keeps geometry and ammunition out of tests of the common target policy. */
    private static final class TargetingProbe extends TurretSentryBlockEntity {
        private int shots;

        private TargetingProbe(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        private void lock(Entity entity) {
            setField(this, "target", entity);
            setField(this, "targetPos", entity.position());
        }

        private Entity target() {
            return getTarget();
        }

        private void tick() {
            tickTargeting();
        }

        @Override
        protected boolean hasPower() {
            return true;
        }

        @Override
        protected boolean canAcquireTarget(Entity entity) {
            return true;
        }

        @Override
        protected void seekNewTarget() {
        }

        @Override
        protected void turnTowards(Vec3 position) {
            turnTowardsAngle(0, 0);
        }

        @Override
        protected void updateFiringTick() {
            shots++;
        }
    }
}
