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

    /** Compatibility caps copied from the 1.7.10 providers, including shared modern machine variants. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachineUpgradeDescriptions")
    public static void everyLegacyUpgradeMachineExposesItsActualMenuAndCompleteDescriptions(GameTestHelper helper) {
        var expected = new java.util.LinkedHashMap<String, java.util.Map<UpgradeType, Integer>>();
        var processing = java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3, UpgradeType.OVERDRIVE, 3);
        for (String id : List.of("machine_arc_welder", "machine_assembly_machine", "machine_assembly_factory",
                "machine_centrifuge", "machine_chemical_plant", "machine_chemical_factory", "machine_exposure_chamber",
                "machine_precass", "machine_purex", "machine_soldering_station", "machine_pyrooven", "machine_electrolyser")) {
            expected.put(id, processing);
        }
        var speedPower = java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3);
        for (String id : List.of("machine_electric_furnace_off", "machine_electric_furnace_on", "machine_liquefactor",
                "machine_solidifier")) expected.put(id, speedPower);
        for (String id : List.of("furnace_iron", "machine_arc_furnace", "machine_epress")) {
            expected.put(id, java.util.Map.of(UpgradeType.SPEED, 3));
        }
        for (String id : List.of("machine_compressor", "machine_compressor_compact")) {
            expected.put(id, java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3, UpgradeType.OVERDRIVE, 9));
        }
        for (String id : List.of("machine_cyclotron", "machine_excavator")) {
            expected.put(id, java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3, UpgradeType.EFFECT, 3));
        }
        for (String id : List.of("machine_ore_slopper", "machine_flare")) {
            expected.put(id, java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.EFFECT, 3));
        }
        for (String id : List.of("machine_well", "machine_pumpjack", "machine_fracking_tower")) {
            expected.put(id, java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3,
                    UpgradeType.AFTERBURN, 3, UpgradeType.OVERDRIVE, 3));
        }
        expected.put("machine_crystallizer", java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.EFFECT, 3, UpgradeType.OVERDRIVE, 3));
        expected.put("machine_mixer", java.util.Map.of(UpgradeType.SPEED, 3, UpgradeType.POWER, 3, UpgradeType.OVERDRIVE, 6));
        expected.put("heater_oilburner", java.util.Map.of(UpgradeType.OVERDRIVE, 3));
        expected.put("machine_turbofan", java.util.Map.of(UpgradeType.AFTERBURN, 3));
        expected.put("turret_maxwell", java.util.Map.of(UpgradeType.SPEED, 27, UpgradeType.POWER, 27,
                UpgradeType.EFFECT, 27, UpgradeType.AFTERBURN, 27, UpgradeType.OVERDRIVE, 27, UpgradeType.SCREM, 1));
        var laser = new java.util.EnumMap<UpgradeType, Integer>(UpgradeType.class);
        laser.putAll(java.util.Map.of(UpgradeType.SPEED, 12, UpgradeType.POWER, 12, UpgradeType.EFFECT, 12,
                UpgradeType.FORTUNE, 3, UpgradeType.OVERDRIVE, 9));
        // These six single-level cards are also consumed by the legacy laser, outside UpgradeManagerNT.
        for (UpgradeType type : List.of(UpgradeType.SMELTER, UpgradeType.NULLIFIER, UpgradeType.SHREDDER,
                UpgradeType.CENTRIFUGE, UpgradeType.CRYSTALLIZER, UpgradeType.SCREM)) laser.put(type, 1);
        expected.put("machine_mining_laser", laser);
        expected.put("machine_gascent", java.util.Map.of(UpgradeType.GAS_CENTRIFUGE, 1));
        for (String id : List.of("crane_extractor", "crane_grabber", "crane_unboxer")) {
            expected.put(id, java.util.Map.of(UpgradeType.STACK, 3, UpgradeType.EJECTOR, 3));
        }

        for (String id : List.of("furnace_steel", "crane_inserter", "crane_router", "crane_boxer", "crane_partitioner")) {
            expected.put(id, java.util.Map.of());
        }

        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        expected.forEach((id, caps) -> {
            var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(HbmNtm.MOD_ID, id));
            check(block instanceof net.minecraft.world.level.block.EntityBlock, "Missing upgrade machine " + id);
            var host = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, block.defaultBlockState());
            check(host instanceof net.minecraft.world.MenuProvider, "Missing machine menu provider " + id);
            host.setLevel(helper.getLevel());
            var menu = ((net.minecraft.world.MenuProvider) host).createMenu(1, player.getInventory(), player);
            check(menu instanceof LegacyUpgradeInfoProvider, "Actual menu must expose upgrade descriptions: " + id);
            var provider = (LegacyUpgradeInfoProvider) menu;
            check(caps.equals(provider.getValidUpgrades()), "Compatibility caps differ for " + id + ": " + provider.getValidUpgrades());
            for (UpgradeType type : UpgradeType.values()) {
                Integer cap = caps.get(type);
                check(provider.canProvideInfo(type, 0, false) == (cap != null), "GUI indicator compatibility: " + id + " " + type);
                if (cap == null) {
                    check(!provider.canProvideInfo(type, 1, false), "Unsupported tooltip: " + id + " " + type);
                    continue;
                }
                check(!provider.canProvideInfo(type, cap + 1, false), "Over-cap tooltip: " + id + " " + type);
                for (boolean advanced : List.of(false, true)) {
                    for (int tier = 1; tier <= Math.min(cap, 3); tier++) {
                        var info = new ArrayList<Component>();
                        check(provider.canProvideInfo(type, tier, advanced), "Missing contextual tooltip: " + id + " " + type);
                        provider.provideInfo(type, tier, info, advanced);
                        check(!info.isEmpty(), "Empty contextual tooltip: " + id + " " + type + " " + tier);
                        check(info.stream().anyMatch(line -> !(line.getString().startsWith(">>> "))),
                                "Contextual tooltip contains only the machine label: " + id + " " + type);
                    }
                }
            }
        });
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "exactUpgradeDescriptionValues")
    public static void upgradeDescriptionsPreserveFactoryExposureAndAfterburnIntegerValues(GameTestHelper helper) {
        String[] thirds = {"+33%", "+66%", "+100%"};
        String[] whole = {"+100%", "+200%", "+300%"};
        String[] exposureInteger = {"+0%", "+100%", "+100%"};
        String[] quarterDelay = {"-25%", "-50%", "-75%"};
        String[] dividedDelay = {"-50%", "-67%", "-75%"};
        String[] factoryOverdrivePower = {"+333%", "+666%", "+1000%"};
        String[] oddMultiplier = {"x3", "x5", "x7"};
        String[] squaredMultiplier = {"x9", "x25", "x49"};
        for (int tier = 1; tier <= 3; tier++) {
            int index = tier - 1;
            for (String id : List.of("machine_assembly_factory", "machine_assembly_machine", "machine_chemical_factory",
                    "machine_chemical_plant", "machine_precass", "machine_purex")) {
                var speed = contextualUpgradeInfo(helper, id, UpgradeType.SPEED, tier);
                check(hasTranslation(speed, LegacyUpgradeInfoProvider.KEY_SPEED, thirds[index])
                                && hasTranslation(speed, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, whole[index]),
                        id + " speed tier " + tier + " must describe the real speed and HE factors");
                var overdrive = contextualUpgradeInfo(helper, id, UpgradeType.OVERDRIVE, tier);
                check(hasTranslation(overdrive, LegacyUpgradeInfoProvider.KEY_SPEED, whole[index])
                                && hasTranslation(overdrive, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, factoryOverdrivePower[index]),
                        id + " overdrive must describe both effects rather than only YES");
            }
            var exposureSpeed = contextualUpgradeInfo(helper, "machine_exposure_chamber", UpgradeType.SPEED, tier);
            check(hasTranslation(exposureSpeed, LegacyUpgradeInfoProvider.KEY_DELAY, quarterDelay[index])
                            && hasTranslation(exposureSpeed, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, exposureInteger[index]),
                    "Exposure speed must retain integer division at tier " + tier);
            var exposurePower = contextualUpgradeInfo(helper, "machine_exposure_chamber", UpgradeType.POWER, tier);
            check(hasTranslation(exposurePower, LegacyUpgradeInfoProvider.KEY_DELAY, exposureInteger[index])
                            && hasTranslation(exposurePower, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, dividedDelay[index]),
                    "Exposure power must retain integer division at tier " + tier);
            var exposureOverdrive = contextualUpgradeInfo(helper, "machine_exposure_chamber", UpgradeType.OVERDRIVE, tier);
            check(hasTranslation(exposureOverdrive, LegacyUpgradeInfoProvider.KEY_DELAY, dividedDelay[index])
                            && hasTranslation(exposureOverdrive, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, oddMultiplier[index]),
                    "Exposure overdrive must show the actual delay and power factors");
            var afterburn = contextualUpgradeInfo(helper, "machine_turbofan", UpgradeType.AFTERBURN, tier);
            check(hasTranslation(afterburn, LegacyUpgradeInfoProvider.KEY_EFFICIENCY, thirds[index])
                            && hasTranslation(afterburn, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, whole[index]),
                    "Turbofan efficiency must use thirds rather than double the real bonus");
            var pyro = contextualUpgradeInfo(helper, "machine_pyrooven", UpgradeType.OVERDRIVE, tier);
            check(hasTranslation(pyro, LegacyUpgradeInfoProvider.KEY_SPEED, oddMultiplier[index])
                            && hasTranslation(pyro, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, squaredMultiplier[index]),
                    "Pyro oven overdrive must show the actual squared power multiplier");
            var centrifuge = contextualUpgradeInfo(helper, "machine_centrifuge", UpgradeType.OVERDRIVE, tier);
            check(hasTranslation(centrifuge, LegacyUpgradeInfoProvider.KEY_SPEED, List.of("x6", "x11", "x16").get(index))
                            && hasTranslation(centrifuge, LegacyUpgradeInfoProvider.KEY_CONSUMPTION,
                                    List.of("+5000%", "+10000%", "+15000%").get(index)),
                    "Centrifuge overdrive must show actual speed and power");
            for (String id : List.of("machine_compressor", "machine_compressor_compact")) {
                var compressor = contextualUpgradeInfo(helper, id, UpgradeType.OVERDRIVE, tier);
                check(hasTranslation(compressor, LegacyUpgradeInfoProvider.KEY_SPEED, "x" + (tier + 1))
                                && hasTranslation(compressor, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, oddMultiplier[index]),
                        "Compressor overdrive must show actual duration and power factors");
            }
            var laser = contextualUpgradeInfo(helper, "machine_mining_laser", UpgradeType.OVERDRIVE, tier);
            check(hasTranslation(laser, LegacyUpgradeInfoProvider.KEY_SPEED, "x" + (tier + 1))
                            && hasTranslation(laser, LegacyUpgradeInfoProvider.KEY_CONSUMPTION, "x" + (tier + 1)),
                    "Mining laser overdrive must show each paid work cycle");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "maxwellUpgradeDamageDescriptions")
    public static void maxwellDamageDescriptionsRemainNumericThroughAllTwentySevenLevels(GameTestHelper helper) {
        for (int level = 1; level <= 27; level++) {
            var speed = contextualUpgradeInfo(helper, "turret_maxwell", UpgradeType.SPEED, level);
            check(hasTranslation(speed, "upgrade.damage", "+" + (level * 0.25F) + "/t"),
                    "Maxwell speed damage must describe the actual value at level " + level);
            var overdrive = contextualUpgradeInfo(helper, "turret_maxwell", UpgradeType.OVERDRIVE, level);
            check(hasTranslation(overdrive, "upgrade.damage", "+" + (level * 2.5F) + "/t"),
                    "Maxwell overdrive damage must describe the actual value at level " + level);
        }
        var screm = contextualUpgradeInfo(helper, "turret_maxwell", UpgradeType.SCREM, 1);
        check(hasTranslation(screm, "subtitles.hbm_ntm_rebirth.block.screm"),
                "Maxwell must advertise the screm card that its runtime accepts");
        helper.succeed();
    }

    private static List<Component> contextualUpgradeInfo(GameTestHelper helper, String id, UpgradeType type, int level) {
        var block = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new ResourceLocation(HbmNtm.MOD_ID, id));
        check(block instanceof net.minecraft.world.level.block.EntityBlock, "Missing upgrade machine " + id);
        var host = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(
                helper.absolutePos(new BlockPos(1, 4, 1)), block.defaultBlockState());
        check(host instanceof net.minecraft.world.MenuProvider, "Missing machine menu " + id);
        host.setLevel(helper.getLevel());
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var menu = ((net.minecraft.world.MenuProvider) host).createMenu(1, player.getInventory(), player);
        check(menu instanceof LegacyUpgradeInfoProvider, "Missing upgrade provider " + id);
        var provider = (LegacyUpgradeInfoProvider) menu;
        check(provider.canProvideInfo(type, level, false), "Missing supported tooltip " + id + " " + type + " " + level);
        var info = new ArrayList<Component>();
        provider.provideInfo(type, level, info, false);
        return info;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "specialUpgradeDescriptions")
    public static void specialUpgradeDescriptionsUseActualGasCentrifugeAndCraneParameters(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(1, 4, 1));
        var inventory = FakePlayerFactory.getMinecraft(helper.getLevel()).getInventory();
        var centrifuge = new com.hbm.ntm.blockentity.GasCentBlockEntity(pos, ModBlocks.MACHINE_GASCENT.get().defaultBlockState());
        var gasMenu = new com.hbm.ntm.menu.GasCentMenu(1, inventory, centrifuge);
        centrifuge.getItems().setStackInSlot(com.hbm.ntm.blockentity.GasCentBlockEntity.SLOT_UPGRADE,
                new ItemStack(ModItems.UPGRADE_GC_SPEED.get()));
        var gasInfo = new ArrayList<Component>();
        gasMenu.provideInfo(UpgradeType.GAS_CENTRIFUGE, 1, gasInfo, false);
        check(hasTranslation(gasInfo, LegacyUpgradeInfoProvider.KEY_DELAY, centrifuge.getProcessingSpeed() + "t"),
                "Gas centrifuge tooltip must use the installed upgrade's processing delay");
        check(hasTranslation(gasInfo, LegacyUpgradeInfoProvider.KEY_CONSUMPTION,
                        HbmTextUtil.formatEnergyPerSecond(centrifuge.getConsumption())),
                "Gas centrifuge tooltip must use the installed upgrade's power consumption");
        for (var block : List.of(ModBlocks.CRANE_EXTRACTOR.get(), ModBlocks.CRANE_GRABBER.get(), ModBlocks.CRANE_UNBOXER.get())) {
            var crane = new com.hbm.ntm.blockentity.CraneLogisticsBlockEntity(pos, block.defaultBlockState());
            var menu = new com.hbm.ntm.menu.CraneLogisticsMenu(1, inventory, crane);
            for (int tier = 1; tier <= 3; tier++) {
                for (UpgradeType type : List.of(UpgradeType.STACK, UpgradeType.EJECTOR)) {
                    int slot = ((Number) invoke(crane, type == UpgradeType.STACK ? "stackUpgradeSlot" : "ejectorUpgradeSlot")).intValue();
                    var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID,
                            "upgrade_" + (type == UpgradeType.STACK ? "stack_" : "ejector_") + tier));
                    crane.getItems().setStackInSlot(slot, new ItemStack(item));
                    var info = new ArrayList<Component>();
                    menu.provideInfo(type, tier, info, false);
                    check(hasTranslation(info, type == UpgradeType.STACK ? LegacyUpgradeInfoProvider.KEY_PRODUCTIVITY
                                    : LegacyUpgradeInfoProvider.KEY_DELAY,
                            type == UpgradeType.STACK ? "x" + invoke(crane, "ejectionAmount") : invoke(crane, "ejectionDelay") + "t"),
                            "Crane tooltip must use actual ejection parameters for " + type + " tier " + tier);
                }
            }
        }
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


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "turretRebalance")
    public static void rebalancedTurretProjectilesUseNewBasesAndSpendOneRound(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var turrets = List.of(ModBlocks.TURRET_SENTRY, ModBlocks.TURRET_SENTRY_DAMAGED,
                ModBlocks.TURRET_FRIENDLY, ModBlocks.TURRET_CHEKHOV, ModBlocks.TURRET_JEREMY,
                ModBlocks.TURRET_RICHARD);
        float[] bases = {9, 9, 8, 40, 160, 120};
        var spawned = new ArrayList<com.hbm.ntm.entity.projectile.BulletProjectileEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer = event -> {
            if (event.getLevel() == level
                    && event.getEntity() instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
                spawned.add(bullet);
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            for (int i = 0; i < turrets.size(); i++) {
                var block = turrets.get(i).get();
                var turret = (TurretBlockEntityBase) ((net.minecraft.world.level.block.EntityBlock) block)
                        .newBlockEntity(pos, block.defaultBlockState());
                turret.setLevel(level);
                @SuppressWarnings("unchecked")
                var configs = i == 1 ? List.of(com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs.P9_FMJ)
                        : (List<com.hbm.ntm.bullet.BulletConfig>) invoke(turret, "getAmmoConfigs");
                for (var config : configs) {
                    var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(config.ammo().itemId());
                    turret.getItems().setStackInSlot(1, new ItemStack(item, 3));
                    int start = switch (i) { case 2 -> 24; case 3 -> 21; case 4 -> 39; default -> 9; };
                    setField(turret, "timer", start);
                    if (i == 1) setField(turret, "shotSide", true);
                    if (i == 5) setField(turret, "loaded", 17);
                    invoke(turret, "updateFiringTick");
                    check(spawned.size() == 1, "one actual projectile per turret shot: " + turrets.get(i).getId());
                    var bullet = spawned.get(0);
                    check(bullet.config().legacyName().equals(config.legacyName()), "selected turret ammunition");
                    near(bases[i] * config.damageMin(), bullet.overrideDamage, "turret ammunition scales once");
                    equal(i == 1 ? 3 : 2, turret.getItems().getStackInSlot(1).getCount(),
                            "normal turret spends one round; damaged sentry spends none");
                    if (i == 5) equal(16, ((com.hbm.ntm.turret.TurretRichardBlockEntity) turret).getLoaded(),
                            "Richard retains rack count");
                    bullet.discard();
                    spawned.clear();
                    invoke(turret, "updateFiringTick");
                    check(spawned.isEmpty(), "original firing interval and damaged sentry empty-side action");
                }
                turret.getItems().setStackInSlot(1, ItemStack.EMPTY);
            }
        } finally {
            spawned.forEach(Entity::discard);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "turretRebalance")
    public static void rebalancedDirectTurretsAndMaxwellUpgradesDealApprovedDamage(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var target = EntityType.COW.create(level);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(10000);
        target.setHealth(10000);
        target.setPos(pos.getX() + 10, pos.getY(), pos.getZ());
        var damage = new ArrayList<Float>();
        java.util.function.Consumer<net.minecraftforge.event.entity.living.LivingHurtEvent> observer = event -> {
            if (event.getEntity() == target) {
                damage.add(event.getAmount());
                event.setCanceled(true);
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            var types = List.of(ModBlocks.TURRET_TAUON, ModBlocks.TURRET_HOWARD, ModBlocks.TURRET_HOWARD_DAMAGED);
            float[] lower = {50, 20, 10};
            float[] upper = {70, 30, 15};
            for (int i = 0; i < types.size(); i++) {
                var block = types.get(i).get();
                var turret = (TurretBlockEntityBase) ((net.minecraft.world.level.block.EntityBlock) block)
                        .newBlockEntity(pos, block.defaultBlockState());
                turret.setLevel(level);
                setField(turret, "target", target);
                setField(turret, "targetPos", target.position());
                @SuppressWarnings("unchecked")
                var configs = (List<com.hbm.ntm.bullet.BulletConfig>) invoke(turret, "getAmmoConfigs");
                var config = configs.get(0);
                turret.getItems().setStackInSlot(1, new ItemStack(
                        net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(config.ammo().itemId()), 64));
                int attempts = 1000;
                if (i == 1) setField(turret, "loaded", attempts);
                damage.clear();
                for (int shot = 0; shot < attempts; shot++) {
                    target.invulnerableTime = 0;
                    setField(turret, "timer", i == 0 ? 4 : i == 1 ? 1 : 3);
                    if (i == 0) turret.getItems().getStackInSlot(1).setCount(64);
                    invoke(turret, "updateFiringTick");
                }
                check(!damage.isEmpty(), "direct turret delivered successful hits");
                for (float amount : damage) {
                    check(amount >= lower[i] && amount <= upper[i] && amount == Math.floor(amount),
                            "direct turret uniformly selects an integer in approved range");
                }
                check(damage.contains(lower[i]) && damage.contains(upper[i]), "both approved endpoints exercised");
                if (i == 1) equal(0, ((com.hbm.ntm.turret.TurretHowardBlockEntity) turret).getLoaded(),
                        "Howard consumes one loaded count per attempt");
                if (i == 2) equal(64, turret.getItems().getStackInSlot(1).getCount(),
                        "damaged Howard does not spend ammunition");
            }
            var maxwell = new TurretMaxwellBlockEntity(pos, ModBlocks.TURRET_MAXWELL.get().defaultBlockState());
            maxwell.setLevel(level);
            setField(maxwell, "target", target);
            setField(maxwell, "targetPos", target.position());
            float[] expected = {1, 1.75F, 9.25F, 68.5F, 1};
            for (int state = 0; state < expected.length; state++) {
                for (int slot = 1; slot <= 9; slot++) maxwell.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                if (state == 1 || state == 2) maxwell.getItems().setStackInSlot(1, new ItemStack(ModItems.UPGRADE_SPEED_3.get()));
                if (state == 2) maxwell.getItems().setStackInSlot(2, new ItemStack(ModItems.UPGRADE_OVERDRIVE_3.get()));
                if (state == 3) for (int slot = 1; slot <= 9; slot++)
                    maxwell.getItems().setStackInSlot(slot, new ItemStack(ModItems.UPGRADE_OVERDRIVE_3.get()));
                invoke(maxwell, "updateServerTick");
                maxwell.setPower(maxwell.getMaxPower());
                long before = maxwell.getPower();
                target.invulnerableTime = 0;
                damage.clear();
                invoke(maxwell, "updateFiringTick");
                check(damage.size() == 1, "one Maxwell damage call each tick");
                near(expected[state], damage.get(0), "Maxwell base and upgrade increments");
                equal(before - 100000, maxwell.getPower(), "Maxwell shot retains energy demand");
            }
            damage.clear();
            maxwell.setPower(99999);
            invoke(maxwell, "updateFiringTick");
            check(damage.isEmpty(), "insufficient energy still blocks Maxwell");
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);
            target.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "turretRangeAudit")
    public static void allThirteenTurretsRetainSourceDetectionRangesAndBlindZones(GameTestHelper helper) {
        var blocks = List.of(ModBlocks.TURRET_SENTRY, ModBlocks.TURRET_SENTRY_DAMAGED,
                ModBlocks.TURRET_FRIENDLY, ModBlocks.TURRET_CHEKHOV, ModBlocks.TURRET_JEREMY,
                ModBlocks.TURRET_RICHARD, ModBlocks.TURRET_TAUON, ModBlocks.TURRET_HOWARD,
                ModBlocks.TURRET_HOWARD_DAMAGED, ModBlocks.TURRET_MAXWELL, ModBlocks.TURRET_FRITZ,
                ModBlocks.TURRET_ARTY, ModBlocks.TURRET_HIMARS);
        double[] ranges = {24, 24, 32, 32, 80, 64, 128, 250, 16, 64, 48, 3000, 5000};
        double[] grace = {2, 2, 3, 3, 16, 8, 3, 3, 5, 5, 2, 250, 250};
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        for (int i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i).get();
            var turret = (TurretBlockEntityBase) ((net.minecraft.world.level.block.EntityBlock) block)
                    .newBlockEntity(pos, block.defaultBlockState());
            turret.setLevel(helper.getLevel());
            String id = blocks.get(i).getId().toString();
            check(((Number) invoke(turret, "getDetectorRange")).doubleValue() == ranges[i], id + " maximum range");
            check(((Number) invoke(turret, "getDetectorGrace")).doubleValue() == grace[i], id + " blind zone");
            if (turret instanceof TurretArtyBlockEntity arty) {
                arty.handleClientControl(null, TurretBlockEntityBase.controlTag("cycle_artillery_mode"));
                equal(250, ((Number) invoke(arty, "getDetectorRange")).longValue(), "cannon range");
                equal(32, ((Number) invoke(arty, "getDetectorGrace")).longValue(), "cannon blind zone");
                arty.handleClientControl(null, TurretBlockEntityBase.controlTag("cycle_artillery_mode"));
                equal(3000, ((Number) invoke(arty, "getDetectorRange")).longValue(), "manual queue range");
            }
            if (turret instanceof TurretMaxwellBlockEntity maxwell) {
                for (int slot = 1; slot <= 9; slot++)
                    maxwell.getItems().setStackInSlot(slot, new ItemStack(ModItems.UPGRADE_EFFECT_3.get()));
                invoke(maxwell, "updateServerTick");
                equal(145, ((Number) invoke(maxwell, "getDetectorRange")).longValue(), "maximum effect range");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "turretRangeAudit")
    public static void jeremyAndChekhovSearchTurnAndReleaseAtActualRangeBoundaries(GameTestHelper helper) {
        var level = helper.getLevel();
        // Keep the long sight line above structures belonging to other registered tests.
        var pos = helper.absolutePos(new BlockPos(2, 10, 2)).atY(level.getMaxBuildHeight() - 16);
        var zombie = EntityType.ZOMBIE.create(level);
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        zombie.setPos(pos.getX(), pos.getY(), pos.getZ());
        check(level.addFreshEntity(zombie), "target enters the real level entity index");
        try {
            for (var entry : List.of(ModBlocks.TURRET_JEREMY, ModBlocks.TURRET_CHEKHOV)) {
                var block = entry.get();
                var turret = (TurretBlockEntityBase) ((net.minecraft.world.level.block.EntityBlock) block)
                        .newBlockEntity(pos, block.defaultBlockState());
                turret.setLevel(level);
                ROR.run(turret, "setActive!1");
                Vec3 pivot = (Vec3) invoke(turret, "getTurretPos");
                double min = ((Number) invoke(turret, "getDetectorGrace")).doubleValue();
                double max = ((Number) invoke(turret, "getDetectorRange")).doubleValue();
                double[] distances = {min - 0.25, min + 0.25, max - 0.25, max + 0.25,
                        max * 1.1 - 0.25, max * 1.1 + 0.25};
                for (double distance : distances) {
                    level.getChunk(BlockPos.containing(pivot.add(distance, 0, 0)));
                    zombie.setPos(pivot.x + distance, pivot.y - zombie.getBbHeight() * 0.5D, pivot.z);
                    invoke(turret, "clearTarget");
                    invoke(turret, "seekNewTarget");
                    check((field(turret, "target") == zombie) == (distance >= min && distance < max),
                            entry.getId() + " acquisition at " + distance
                                    + "; indexed=" + level.getEntitiesOfClass(Entity.class,
                                            new net.minecraft.world.phys.AABB(pivot, pivot).inflate(max)).contains(zombie)
                                    + "; alive=" + zombie.isAlive()
                                    + "; hostile=" + com.hbm.ntm.compat.CompatTurretTargetRegistry.isHostile(zombie)
                                    + "; blocker=" + net.minecraft.world.level.BlockGetter.traverseBlocks(
                                            zombie.getBoundingBox().getCenter(), pivot, level, (world, cursor) ->
                                                    world.getBlockState(cursor).canOcclude()
                                                            ? cursor + " " + world.getBlockState(cursor) : null,
                                            world -> "none"));
                    setField(turret, "target", zombie);
                    setField(turret, "targetPos", pivot.add(distance, 0, 0));
                    setField(turret, "searchTimer", 10);
                    turret.setPower(turret.getMaxPower());
                    invoke(turret, "tickTargeting");
                    check((field(turret, "target") == zombie) == (distance >= min && distance <= max * 1.1),
                            entry.getId() + " retained lock at " + distance);
                }
                zombie.setPos(pivot.x + min + 4, pivot.y - zombie.getBbHeight() * 0.5D, pivot.z);
                invoke(turret, "clearTarget");
                setField(turret, "rotationYaw", 0.0D);
                setField(turret, "searchTimer", 0);
                for (int tick = 0; tick < 23; tick++) {
                    turret.setPower(turret.getMaxPower());
                    invoke(turret, "tickTargeting");
                }
                check(field(turret, "target") == zombie && (Boolean) invoke(turret, "isAligned"),
                        entry.getId() + " acquires and turns 90 degrees in the valid near range");
                check(Math.abs(turret.getRotationYaw() + Math.PI * 0.5D) < 0.001D,
                        "source yaw speed reaches the nearby target bearing");
            }
        } finally {
            zombie.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "jeremyPriority")
    public static void jeremyRanksCurrentHealthThenArmorAndSamplesOnlyEligibleTies(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2)).atY(level.getMaxBuildHeight() - 16);
        var jeremy = new JeremyPriorityProbe(pos,
                ModBlocks.TURRET_JEREMY.get().defaultBlockState());
        var chekhov = new com.hbm.ntm.turret.TurretChekhovBlockEntity(pos,
                ModBlocks.TURRET_CHEKHOV.get().defaultBlockState());
        jeremy.setLevel(level);
        chekhov.setLevel(level);
        Vec3 pivot = (Vec3) invoke(jeremy, "getTurretPos");
        var targets = new ArrayList<net.minecraft.world.entity.monster.Zombie>();
        try {
            for (int i = 0; i < 4; i++) {
                var zombie = EntityType.ZOMBIE.create(level);
                zombie.setNoAi(true);
                zombie.setNoGravity(true);
                zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(i * 5);
                zombie.setHealth(i == 0 ? 40 : 60);
                zombie.setPos(pivot.x + 20 + i * 2, pivot.y - zombie.getBbHeight() * 0.5D, pivot.z);
                level.getChunk(zombie.blockPosition());
                check(level.addFreshEntity(zombie), "priority target enters real entity index");
                targets.add(zombie);
            }
            var nearest = targets.get(0);
            var middle = targets.get(1);
            var armored = targets.get(2);
            var best = targets.get(3);
            nearest.setAbsorptionAmount(100);
            nearest.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);
            invoke(jeremy, "seekNewTarget");
            check(field(jeremy, "target") == best, "current HP wins over maximum HP, absorption and proximity; armor breaks HP ties");
            invoke(chekhov, "seekNewTarget");
            check(field(chekhov, "target") == nearest, "other turret still chooses nearest eligible unit");

            best.setHealth(50);
            invoke(jeremy, "seekNewTarget");
            check(field(jeremy, "target") == armored, "lost health immediately changes priority on reacquisition");
            nearest.setHealth(70);
            invoke(jeremy, "seekNewTarget");
            check(field(jeremy, "target") == nearest, "higher current HP beats greater armor");
            nearest.setHealth(40);

            // Two eligible equal winners, plus a third equal winner hidden by a solid block.
            best.setHealth(60);
            best.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(10);
            middle.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(10);
            middle.setPos(pivot.x, pivot.y - middle.getBbHeight() * 0.5D, pivot.z + 24);
            BlockPos blocker = BlockPos.containing(pivot.add(0, 0, 12));
            var original = level.getBlockState(blocker);
            level.setBlockAndUpdate(blocker, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            try {
                level.random.setSeed(1224L);
                int first = 0;
                int second = 0;
                for (int scan = 0; scan < 512; scan++) {
                    invoke(jeremy, "seekNewTarget");
                    Object chosen = field(jeremy, "target");
                    check(chosen == armored || chosen == best, "only visible highest-HP/highest-armor ties participate");
                    if (chosen == armored) first++; else second++;
                }
                check(first > 170 && second > 170, "both tied targets receive balanced random selection");
            } finally {
                level.setBlockAndUpdate(blocker, original);
            }

            jeremy.getItems().setStackInSlot(0, new ItemStack(ModItems.TURRET_CHIP.get()));
            middle.setCustomName(Component.literal("jeremy_protected"));
            middle.setHealth(180);
            TurretBiometryItem.addName(jeremy.getItems().getStackInSlot(0), "jeremy_protected");
            best.setHealth(190);
            best.setPos(pivot.x + 8, pivot.y - best.getBbHeight() * 0.5D, pivot.z);
            nearest.setHealth(200);
            nearest.setPos(pivot.x + 81, pivot.y - nearest.getBbHeight() * 0.5D, pivot.z);
            invoke(jeremy, "seekNewTarget");
            check(field(jeremy, "target") == armored, "whitelist, near blind zone and range still reject healthier units");

            // A valid existing lock is stable even after another eligible unit becomes healthier.
            nearest.setPos(pivot.x + 20, pivot.y - nearest.getBbHeight() * 0.5D, pivot.z);
            ROR.run(jeremy, "setActive!1");
            jeremy.setPower(jeremy.getMaxPower());
            setField(jeremy, "searchTimer", 0);
            int scans = jeremy.scans;
            invoke(jeremy, "tickTargeting");
            check(field(jeremy, "target") == armored, "valid locks do not trigger priority rescans every tick");
            equal(scans, jeremy.scans, "a valid lock performs no entity queries even when scan timer expires");
            ROR.run(jeremy, "targetMobs!0");
            invoke(jeremy, "seekNewTarget");
            check(field(jeremy, "target") == null, "category flag still filters every candidate");
        } finally {
            for (var target : targets) target.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "jeremyCrowdStress", timeoutTicks = 1200)
    public static void jeremyCrowdStressMeasuresAcquisitionAndLockedTickCosts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2)).atY(level.getMaxBuildHeight() - 16);
        var turret = new JeremyPriorityProbe(pos, ModBlocks.TURRET_JEREMY.get().defaultBlockState());
        turret.setLevel(level);
        var battery = new ArrayList<JeremyPriorityProbe>();
        for (int i = 0; i < 16; i++) {
            var peer = new JeremyPriorityProbe(pos, ModBlocks.TURRET_JEREMY.get().defaultBlockState());
            peer.setLevel(level);
            battery.add(peer);
        }
        ROR.run(turret, "setActive!1");
        Vec3 pivot = (Vec3) invoke(turret, "getTurretPos");
        var zombies = new ArrayList<net.minecraft.world.entity.monster.Zombie>();
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        var allocation = bean instanceof com.sun.management.ThreadMXBean supported ? supported : null;
        if (allocation != null && allocation.isThreadAllocatedMemorySupported()) {
            allocation.setThreadAllocatedMemoryEnabled(true);
        } else {
            allocation = null;
        }
        var logger = org.slf4j.LoggerFactory.getLogger("JeremyCrowdStress");
        logger.info("JEREMY_STRESS environment java={} processors={} maxHeapMiB={} ai=false movement=false firing=false samples=128 warmup=32",
                System.getProperty("java.version"), Runtime.getRuntime().availableProcessors(),
                Runtime.getRuntime().maxMemory() / 1048576);
        try {
            for (int population : new int[] {100, 500, 1000, 2000}) {
                while (zombies.size() < population) {
                    int index = zombies.size();
                    // Fill a sparse annulus: every center is in the real 16..80 envelope.
                    int gridIndex = 0;
                    int x = 0;
                    int z = 0;
                    for (int gx = -32; gx <= 32; gx++) {
                        for (int gz = -32; gz <= 32; gz++) {
                            int radiusSquared = gx * gx + gz * gz;
                            if (radiusSquared < 100 || radiusSquared > 1024) continue;
                            if (gridIndex++ == index) { x = gx * 2; z = gz * 2; }
                        }
                    }
                    var zombie = EntityType.ZOMBIE.create(level);
                    zombie.setNoAi(true);
                    zombie.setNoGravity(true);
                    zombie.setInvulnerable(true);
                    zombie.setPos(pivot.x + x, pivot.y - zombie.getBbHeight() * 0.5D, pivot.z + z);
                    level.getChunk(zombie.blockPosition());
                    check(level.addFreshEntity(zombie), "crowd target enters level index");
                    zombies.add(zombie);
                }
                equal(population, turret.getTargetCandidates().size(), "real query sees the full crowd");
                for (boolean tied : new boolean[] {false, true}) {
                    int expectedArmor = 0;
                    for (int i = 0; i < zombies.size(); i++) {
                        var zombie = zombies.get(i);
                        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                        zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(tied ? 10 : i % 20);
                        zombie.setHealth(tied ? 100 : 20 + i % 81);
                        if (zombie.getHealth() == 100) expectedArmor = Math.max(expectedArmor, zombie.getArmorValue());
                    }
                    for (int i = 0; i < 32; i++) turret.seek();
                    long thread = Thread.currentThread().getId();
                    long allocatedBytes = 0;
                    long[] samples = new long[128];
                    int scansBefore = turret.scans;
                    int visibilityBefore = turret.visibilityChecks;
                    for (int i = 0; i < samples.length; i++) {
                        long bytesBefore = allocation == null ? 0 : allocation.getThreadAllocatedBytes(thread);
                        long start = System.nanoTime();
                        turret.seek();
                        samples[i] = System.nanoTime() - start;
                        if (allocation != null) allocatedBytes += allocation.getThreadAllocatedBytes(thread) - bytesBefore;
                        var selected = (net.minecraft.world.entity.LivingEntity) field(turret, "target");
                        check(selected != null && selected.getHealth() == 100 && selected.getArmorValue() == expectedArmor,
                                "crowd selection retains highest HP/armor priority; selected="
                                        + (selected == null ? "null" : selected.getHealth() + "/" + selected.getArmorValue()));
                    }
                    equal(samples.length, turret.scans - scansBefore, "one real entity query per acquisition");
                    long bytes = allocation == null ? -1 : allocatedBytes / samples.length;
                    reportCrowdTiming(logger, population, tied ? "equal_hp_armor" : "mixed_hp_armor", "acquire", samples, bytes);
                    logger.info("JEREMY_STRESS_CHECKS population={} distribution={} queries_per_acquisition={} visibility_checks_per_acquisition={}",
                            population, tied ? "equal_hp_armor" : "mixed_hp_armor",
                            (turret.scans - scansBefore) / (double) samples.length,
                            (turret.visibilityChecks - visibilityBefore) / (double) samples.length);

                    long[] bursts = new long[32];
                    for (var peer : battery) for (int warmup = 0; warmup < 4; warmup++) peer.seek();
                    for (int round = 0; round < bursts.length; round++) {
                        long start = System.nanoTime();
                        for (var peer : battery) peer.seek();
                        bursts[round] = System.nanoTime() - start;
                    }
                    reportCrowdTiming(logger, population, tied ? "equal_hp_armor" : "mixed_hp_armor", "16_acquisitions", bursts, -1);

                    scansBefore = turret.scans;
                    long[] locked = new long[512];
                    for (int i = 0; i < locked.length; i++) {
                        turret.setPower(turret.getMaxPower());
                        long start = System.nanoTime();
                        turret.targetTick();
                        locked[i] = System.nanoTime() - start;
                    }
                    equal(scansBefore, turret.scans, "stable crowd lock performs zero acquisition queries");
                    reportCrowdTiming(logger, population, tied ? "equal_hp_armor" : "mixed_hp_armor", "locked_tick", locked, -1);
                }
            }
        } finally {
            for (var zombie : zombies) zombie.discard();
        }
        helper.succeed();
    }

    private static void reportCrowdTiming(org.slf4j.Logger logger, int population, String distribution,
            String operation, long[] samples, long bytes) {
        Arrays.sort(samples);
        double average = Arrays.stream(samples).average().orElseThrow() / 1_000_000.0D;
        logger.info("JEREMY_STRESS population={} distribution={} operation={} samples={} mean_ms={} p50_ms={} p95_ms={} max_ms={} allocated_bytes_per_op={}",
                population, distribution, operation, samples.length, average,
                samples[samples.length / 2] / 1_000_000.0D,
                samples[(int) Math.ceil(samples.length * 0.95D) - 1] / 1_000_000.0D,
                samples[samples.length - 1] / 1_000_000.0D, bytes);
    }

    private static final class JeremyPriorityProbe extends com.hbm.ntm.turret.TurretJeremyBlockEntity {
        private int scans;
        private int visibilityChecks;

        private JeremyPriorityProbe(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        private void seek() {
            seekNewTarget();
        }

        private void targetTick() {
            tickTargeting();
        }

        @Override
        protected List<Entity> getTargetCandidates() {
            scans++;
            return super.getTargetCandidates();
        }

        @Override
        protected boolean canAcquireTarget(Entity entity) {
            visibilityChecks++;
            return super.canAcquireTarget(entity);
        }
    }

    private static void near(float expected, float actual, String message) {
        check(Math.abs(expected - actual) < 0.0001F, message + ": expected " + expected + ", got " + actual);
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
