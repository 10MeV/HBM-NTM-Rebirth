package com.hbm.ntm.gametest;

import com.google.gson.JsonParser;
import com.hbm.inventory.material.Mats;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.RORChinese;
import com.hbm.ntm.api.redstoneoverradio.RORFunctionException;
import com.hbm.ntm.api.redstoneoverradio.RORRemoteBridge;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.block.BlackHoleCompressorBlock;
import com.hbm.ntm.block.RadioTorchBlock;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import com.hbm.ntm.blockentity.FusionPlasmaForgeBlockEntity;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.blockentity.RadioChannelDirectory;
import com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity;
import com.hbm.ntm.blockentity.RadioTorchReaderBlockEntity;
import com.hbm.ntm.blockentity.RedCableBlockEntity;
import com.hbm.ntm.energy.HbmChargeableItem;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.menu.BlackHoleCompressorMenu;
import com.hbm.ntm.menu.RecipeTransferMenu;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.radiation.HazardRegistry;
import com.hbm.ntm.radiation.HazardType;
import com.hbm.ntm.recipe.BlackHoleCompressorRecipe;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

/** Exercise the production block, recipes, player interactions and port wrappers on a real server level. */
@PrefixGameTestTemplate(false)
public final class BlackHoleCompressorGameTests {
    private static final long CAPACITY = 256_000_000_000L;
    private static final int BULK = 16_384;

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleForge")
    public static void blackHoleCompressorRequiresWeldedOsmiridiumAndDigamma(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = Rig.findEmptySite(helper, Direction.NORTH);
        var state = ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        var forge = (FusionPlasmaForgeBlockEntity) level.getBlockEntity(pos);
        try {
            check(forge.selectRecipe("plsm.blackholecompressor") && forge.getInputTank().getTankType() == HbmFluids.STELLAR_FLUX,
                    "the compressor is selectable without a blueprint and accepts stellar flux");
            var recipe = forge.getSelectedRecipeDefinition();
            check(recipe != null && recipe.getDuration() == 12_000 && recipe.getPower() == 100_000_000L,
                    "compressor forge duration and HE per tick");
            var pipe = forge.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            check(!pipe.isItemValid(1, new ItemStack(ModItems.legacyItem("plate_cast_osmiridium").get()))
                    && !pipe.isItemValid(1, new ItemStack(ModItems.legacyItem("plate_welded_steel").get())),
                    "cast osmiridium and welded steel cannot substitute for welded osmiridium");
            var wire = FoundryMoldItem.getMold(FoundryMoldItem.stackForId(20)).getOutput(Mats.MAT_DNT);
            var inputs = List.of(new ItemStack(ModItems.legacyItem("plate_welded_osmiridium").get(), 16),
                    wire.copyWithCount(16), new ItemStack(ModItems.legacyItem("circuit_controller_quantum").get(), 12),
                    particles(1), new ItemStack(ModItems.legacyItem("powder_chlorophyte").get(), 64),
                    new ItemStack(ModBlocks.ICF_CONTROLLER.get(), 4),
                    new ItemStack(ModItems.legacyItem("plate_dineutronium").get(), 16));
            check(!pipe.isItemValid(6, new ItemStack(ModBlocks.ICF_LASER_EMITTER.get()))
                    && !pipe.isItemValid(7, new ItemStack(ModItems.legacyItem("ingot_dineutronium").get())),
                    "controller and armor plate forms are required");
            forge.getInputTank().setFill(12_000);
            for (int i = 0; i < inputs.size(); i++)
                forge.getItems().setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START + i, inputs.get(i).copy());
            check(com.hbm.ntm.recipe.GenericMachineRecipeRuntime.canProcess(recipe, forge.getItems(),
                    new int[]{3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14}, new int[]{15},
                    List.of(forge.getInputTank()), List.of()), "complete seven-input recipe can process");
            for (int i = 5; i < inputs.size(); i++) {
                for (int j = 0; j < inputs.size(); j++) if (j != i)
                    forge.getItems().setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START + j, inputs.get(j).copy());
                forge.getItems().setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START + i,
                        inputs.get(i).copyWithCount(inputs.get(i).getCount() - 1));
                check(!com.hbm.ntm.recipe.GenericMachineRecipeRuntime.canProcess(recipe, forge.getItems(),
                        new int[]{3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14}, new int[]{15},
                        List.of(forge.getInputTank()), List.of()), "short new ingredient cannot process " + i);
            }
            for (int i = 0; i < inputs.size(); i++)
                forge.getItems().setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START + i, ItemStack.EMPTY);
            for (int i = 0; i < inputs.size(); i++) {
                check(!inputs.get(i).isEmpty() && pipe.insertItem(i + 1, inputs.get(i), false).isEmpty(),
                        "forge accepts compressor input " + i);
            }
            forge.getInputTank().setFill(12_000);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge); // Size the energy buffer for this recipe.
            forge.setPower(recipe.getPower());
            forge.receiveFusionPower(49_999_999L, 0, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            check(!forge.didProcess() && forge.getPower() == recipe.getPower(), "insufficient ignition must not draw HE");
            // Legacy fractional progress can round just below 1.0 on the last tick.
            for (int tick = 0; tick <= recipe.getDuration() && pipe.getStackInSlot(13).isEmpty(); tick++) {
                forge.setPower(recipe.getPower());
                forge.receiveFusionPower(50_000_000L, 0, 0, 0, 0);
                FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
                check(forge.didProcess() && forge.getPower() == 0, "full ignition pays one tick of forge power");
            }
            check(forge.getInputTank().getFill() == 0 && ItemStack.matches(pipe.extractItem(13, 64, false),
                    new ItemStack(ModBlocks.BLACK_HOLE_COMPRESSOR.get())), "12 buckets of stellar flux yield one compressor");
            for (int i = 1; i <= inputs.size(); i++) check(pipe.getStackInSlot(i).isEmpty(), "input consumed " + i);
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleFusion")
    public static void stellarFusionCanReachCompressorForgeIgnition(GameTestHelper helper) {
        var level = helper.getLevel();
        var forgePos = Rig.findEmptySite(helper, Direction.NORTH);
        level.setBlock(forgePos, ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var forge = (FusionPlasmaForgeBlockEntity) level.getBlockEntity(forgePos);
        var torusPos = Rig.findEmptySite(helper, Direction.NORTH);
        level.setBlock(torusPos, ModBlocks.FUSION_TORUS.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        var torus = (com.hbm.ntm.blockentity.FusionTorusBlockEntity) level.getBlockEntity(torusPos);
        try {
            var cold = torus.saveWithoutMetadata();
            cold.putFloat("temperature", 100F);
            torus.load(cold);
            com.hbm.ntm.blockentity.FusionTorusBlockEntity.serverTick(level, torusPos, torus.getBlockState(), torus);
            com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.tick(level);
            var north = com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.getNode(level, torusPos.north(7).above(2));
            check(north != null && north.getPlasmaNet() != null, "torus plasma network");
            north.getPlasmaNet().addReceiver(forge);
            check(torus.selectRecipe("fus.stellar") && forge.selectRecipe("plsm.blackholecompressor"),
                    "published stellar and compressor recipes are selectable");
            for (int scenario = 0; scenario < 3; scenario++) {
                if (scenario == 2) {
                    var south = com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.getNode(level, torusPos.south(7).above(2));
                    south.getPlasmaNet().addReceiver(new com.hbm.ntm.fusion.FusionPowerReceiver() {
                        public boolean receivesFusionPower() { return true; }
                        public void receiveFusionPower(long power, double flux, float r, float g, float b) {}
                    });
                }
                torus.setPower(torus.getMaxPower());
                torus.getRecipeTank(0).setFill(torus.getRecipeTank(0).getMaxFill() / (scenario == 1 ? 4 : 2));
                torus.addKlystronEnergy(10_000_000L);
                com.hbm.ntm.blockentity.FusionTorusBlockEntity.serverTick(level, torusPos, torus.getBlockState(), torus);
                FusionPlasmaForgeBlockEntity.serverTick(level, forgePos, forge.getBlockState(), forge);
                long expected = scenario == 0 ? 50_000_000L : scenario == 1 ? 25_000_000L : 31_250_000L;
                check(torus.didProcess() && forge.getPlasmaEnergySync() == expected,
                        "actual stellar plasma reaches forge: scenario " + scenario);
            }
        } finally {
            level.removeBlock(torusPos, false);
            level.removeBlock(forgePos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleDrops")
    public static void compressedMatterSharesAntimatterLandingHazard(GameTestHelper helper) {
        var level = helper.getLevel();
        var tick = new TickEvent.LevelTickEvent(net.minecraftforge.fml.LogicalSide.SERVER,
                TickEvent.Phase.END, level, () -> true);
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        for (var stack : List.of(product(64), new ItemStack(ModItems.PELLET_ANTIMATTER.get()))) {
            check(HazardRegistry.getHazardLevel(stack, HazardType.ANTIMATTER_DROP) == 20.0F,
                    "both products use the cluster strength independent of stack size");
            // Keep the blast above the test structures and away from other tests.
            var drop = new ItemEntity(level, pos.getX(), level.getMaxBuildHeight() - 40, pos.getZ(), stack);
            var explosions = new java.util.concurrent.atomic.AtomicInteger();
            java.util.function.Consumer<VanillaGameEvent> observer = event -> {
                if (event.getCause() == drop && event.getVanillaEvent() == net.minecraft.world.level.gameevent.GameEvent.EXPLODE)
                    explosions.incrementAndGet();
            };
            MinecraftForge.EVENT_BUS.addListener(observer);
            try {
                check(level.addFreshEntity(drop), "spawn dropped material");
                com.hbm.ntm.event.CommonForgeEvents.onEntityTick(tick);
                check(!drop.isRemoved() && explosions.get() == 0, "airborne material is safe");
                drop.setOnGround(true);
                com.hbm.ntm.event.CommonForgeEvents.onEntityTick(tick);
                check(drop.isRemoved(), "landing consumes the entire stack immediately");
                com.hbm.ntm.event.CommonForgeEvents.onEntityTick(tick);
                check(explosions.get() == (com.hbm.ntm.config.WeaponConfig.droppedAntimatterCellsEnabled() ? 1 : 0),
                        "one explosion per landed stack when enabled");
            } finally {
                MinecraftForge.EVENT_BUS.unregister(observer);
                drop.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleRecipes")
    public static void blackHoleRecipesKeepBulkCountsAndMillisecondCeilings(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        var recipes = manager.getAllRecipesFor(ModRecipes.BLACK_HOLE_COMPRESSOR.type().get());
        for (var material : List.of(Items.IRON_BLOCK, Items.COPPER_BLOCK)) {
            var recipe = recipes.stream().filter(r -> r.inputs().get(0).test(new ItemStack(material), true))
                    .findFirst().orElseThrow();
            check(recipe.inputs().size() == 1 && recipe.inputs().get(0).count() == 256
                    && recipe.outputs().size() == 1 && ItemStack.matches(recipe.outputs().get(0), product(1)),
                    "each material has its own 256 to 1 recipe");
            check(recipe.inputDebits(new ItemStack(material, 255), ItemStack.EMPTY) == null
                    && recipe.inputDebits(new ItemStack(Items.IRON_BLOCK, 128), new ItemStack(Items.COPPER_BLOCK, 128)) == null,
                    "a short or mixed charge must fail");
            int[] halves = recipe.inputDebits(new ItemStack(material, 128), new ItemStack(material, 128));
            check(halves != null && halves[0] == 128 && halves[1] == 128, "two identical half charges");
            var copy = roundTrip(recipe);
            check(copy.inputs().get(0).test(new ItemStack(material, 256))
                    && !copy.inputs().get(0).test(new ItemStack(material, 255))
                    && copy.inputs().get(0).hasDisplayStacks() && ItemStack.matches(copy.outputs().get(0), product(1)),
                    "network count, display identity and output");
            check(copy.durationMillis() == 20_000 && copy.durationMillisAtStage(1) == 16_667
                    && copy.durationMillisAtStage(20) == 522 && copy.durationMillisAtStage(21) == 435,
                    "exact millisecond ceilings at 4, 80 and 84 seconds");
            check(recipe.inputs().get(0).displayStacks().size() == 1 && copy.inputs().get(0).displayStacks().size() == 1
                    && copy.inputs().get(0).displayStacks().get(0).is(material),
                    "only the exact vanilla block is accepted and displayed after sync");
        }
        var fine = new BlackHoleCompressorRecipe.Serializer().fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/bh"),
                JsonParser.parseString("""
                        {"inputs":[{"ingredient":{"item":"minecraft:iron_block"},"count":16384}],
                         "outputs":[{"item":"minecraft:diamond"}],"duration_seconds":0.0611}
                        """).getAsJsonObject());
        var wire = roundTrip(fine);
        check(wire.inputs().get(0).count() == BULK && wire.durationMillisAtStage(0) == 62
                && wire.durationMillisAtStage(1) == 51 && wire.durationMillisAtStage(21) == 50,
                "scale before rounding and clamp at one tick");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHolePower", timeoutTicks = 500)
    public static void blackHoleFullLifetimeChargesEveryStageAndVoidsAnUnfinishedBatch(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.NORTH)) {
            var machine = rig.machine;
            machine.inventory().setStackInSlot(2, particles(1));
            machine.setPower(99_999);
            rig.tick();
            check(!machine.isBlackHoleActive() && machine.inventory().getStackInSlot(2).getCount() == 1,
                    "no particle spent until first tick is affordable");
            long total = 0;
            for (int i = 0; i < 1720; i++) {
                if (i == 1680) machine.inventory().setStackInSlot(0, new ItemStack(Items.COPPER_BLOCK, 1536));
                machine.setPower(CAPACITY);
                rig.tick();
                long expected = 100_000L << (i / 80);
                total += expected;
                check(machine.getPower() == CAPACITY - expected, "power stage at tick " + i);
                check(machine.getRedstoneOutput() == (i < 2 ? 15 : 0), "one short pulse even while idle");
                if (i < 1719) {
                    check(machine.isBlackHoleActive() && machine.getBlackHoleAgeTicks() == i + 1,
                            "continuous evaporation at tick " + i);
                    check(Math.abs(machine.getBlackHoleMass() - (1719 - i) / 1720F) < 0.00001F,
                            "mass follows the same lifetime");
                }
                if (i == 1679) check(machine.getPowerRequirement() == 209_715_200_000L && !machine.isWorking()
                                && "4194304000000".equals(RORRemoteBridge.readValue(machine, "hepersecond"))
                                && "2000".equals(RORRemoteBridge.readValue(machine, "remainingms")),
                        "84 s begins the final 2 s at stage 21");
                if (i == 1680) check(machine.getProcessMillis() == 435 && machine.getProgressMillis() == 50
                                && "435".equals(RORRemoteBridge.readValue(machine, "durationms"))
                                && "21".equals(RORRemoteBridge.readValue(machine, "batchstage")),
                        "late batch locks stage 21");
                if (i == 1687) check(machine.inventory().getStackInSlot(3).isEmpty(), "435 ms is longer than 8 ticks");
                if (i == 1688) check(machine.inventory().getStackInSlot(3).getCount() == 1
                        && machine.getProgressMillis() == 15, "ninth tick delivers and keeps the 15 ms remainder");
            }
            check(total == 80L * 100_000 * ((1L << 21) - 1) + 40L * (100_000L << 21), "whole-cycle energy");
            check(!machine.isBlackHoleActive() && machine.getBlackHoleMass() == 0 && machine.getProcessMillis() == 0
                    && machine.getPowerRequirement() == 0 && machine.inventory().getStackInSlot(2).isEmpty(),
                    "evaporates after exactly 1720 ticks");
            check(ItemStack.matches(machine.inventory().getStackInSlot(3), product(4)) && machine.getInputCount(0) == 256,
                    "four finished, fifth destroyed, sixth still queued");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleTiming", timeoutTicks = 500)
    public static void blackHoleLocksStartSpeedAndPreservesOnlyUnspentMaterials(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.EAST)) {
            var machine = rig.machine;
            var inv = machine.inventory();
            machine.setPower(CAPACITY);
            inv.setStackInSlot(2, particles(1));
            inv.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 128));
            inv.setStackInSlot(1, new ItemStack(Items.IRON_BLOCK, 128));
            inv.setStackInSlot(3, product(64));
            inv.setStackInSlot(4, product(64));
            rig.tick();
            check(machine.isBlackHoleActive() && !machine.isWorking() && machine.getInputCount(0) == 128,
                    "full outputs do not spend the charge");
            inv.setStackInSlot(4, ItemStack.EMPTY);
            rig.tick();
            check(machine.getInputCount(0) == 0 && machine.getInputCount(1) == 0 && machine.getProcessMillis() == 20_000,
                    "start commits exactly two halves with the second output free");
            inv.setStackInSlot(0, new ItemStack(Items.COPPER_BLOCK, 512));
            for (int i = 1; i < 400; i++) {
                if (i == 200) {
                    long power = machine.getPower();
                    machine.load(machine.saveWithoutMetadata());
                    check(machine.getProgressMillis() == 10_000 && machine.getPower() == power
                            && machine.getInputCount(0) == 512, "mid-recipe save restores the countdown and queue");
                }
                check(machine.getLockedSpeed() == 1 && machine.getProcessMillis() == 20_000,
                        "later power stages never reprice the current charge");
                rig.tick();
            }
            check(ItemStack.matches(inv.getStackInSlot(4), product(1)) && machine.getInputCount(0) == 512,
                    "one result at 20 s in the free output slot");
            rig.tick();
            check(machine.getProcessMillis() == 8038 && machine.getInputCount(0) == 256, "new batch samples stage five");
            machine.setPower(0);
            rig.tick();
            check(!machine.isBlackHoleActive() && machine.getProgressMillis() == 0 && machine.getProcessMillis() == 0
                    && machine.getInputCount(0) == 256 && inv.getStackInSlot(4).getCount() == 1,
                    "power loss destroys only the in-flight charge");
            machine.setPower(CAPACITY);
            rig.tick();
            check(!machine.isBlackHoleActive(), "restoring energy cannot duplicate a spent particle");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleReplacement", timeoutTicks = 500)
    public static void blackHoleAutomaticReplacementAndPowerFallback(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.NORTH)) {
            var machine = rig.machine;
            var items = machine.inventory();
            items.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, BULK));
            items.setStackInSlot(2, particles(3));
            for (int i = 0; i < 1719; i++) {
                machine.setPower(CAPACITY);
                rig.tick();
            }
            check(machine.getProcessMillis() == 435 && machine.getProgressMillis() == 320
                    && items.getStackInSlot(3).getCount() == 47 && machine.getInputCount(0) == 4096,
                    "48th charge is in flight at 85.950 s");
            machine.setPower(CAPACITY);
            rig.tick();
            check(machine.isBlackHoleActive() && machine.getBlackHoleAgeTicks() == 0 && machine.getBlackHoleMass() == 1
                    && machine.getRedstoneOutput() == 15 && items.getStackInSlot(2).getCount() == 1
                    && machine.getProcessMillis() == 0 && machine.getLockedSpeed() == 1
                    && machine.getInputCount(0) == 4096 && items.getStackInSlot(3).getCount() == 47,
                    "86 s resets the hole immediately, discarding only the last paid charge");
            machine.load(machine.saveWithoutMetadata());
            for (int i = 0; i < 80; i++) rig.tick();
            check(machine.getBlackHoleAgeTicks() == 80 && machine.getPowerRequirement() == 200_000
                    && machine.getProgressMillis() == 4000 && machine.getInputCount(0) == 3840,
                    "new lifetime advances once after boundary save and reload");
            machine.setPower(100_000);
            rig.tick();
            check(machine.isBlackHoleActive() && machine.getBlackHoleAgeTicks() == 1 && machine.getPower() == 0
                    && machine.getRedstoneOutput() == 15 && items.getStackInSlot(2).isEmpty()
                    && machine.getProgressMillis() == 50 && machine.getInputCount(0) == 3584,
                    "insufficient stage power still supports a paid replacement and new charge");
            rig.tick();
            check(!machine.isBlackHoleActive() && machine.getInputCount(0) == 3584
                    && items.getStackInSlot(3).getCount() == 47, "no further replacement without power or fuel");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleMinimum", timeoutTicks = 500)
    public static void blackHoleOneTickMinimumDoesNotOverrunOutputs(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        try (var rig = new Rig(helper, Direction.WEST)) {
            var recipes = new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(original);
            recipes.add(new BlackHoleCompressorRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test/fast_compression"),
                    List.of(HbmIngredient.of(Items.GOLD_BLOCK, 1)), List.of(product(1)), 1L));
            manager.replaceRecipes(recipes);
            var machine = rig.machine;
            var items = machine.inventory();
            items.setStackInSlot(0, new ItemStack(Items.GOLD_BLOCK, 256));
            items.setStackInSlot(2, particles(1));
            machine.setPower(CAPACITY);
            for (int i = 1; i <= 128; i++) {
                rig.tick();
                check(machine.getInputCount(0) == 256 - i && items.getStackInSlot(3).getCount() == Math.min(i, 64)
                        && items.getStackInSlot(4).getCount() == Math.max(i - 64, 0),
                        "one charge and one result on tick " + i);
            }
            rig.tick();
            check(!machine.isWorking() && machine.isBlackHoleActive() && machine.getInputCount(0) == 128,
                    "both outputs full stops new debits without closing the hole");
            items.extractItem(3, 1, false);
            rig.tick();
            check(machine.getInputCount(0) == 127 && items.getStackInSlot(3).getCount() == 64,
                    "freeing a single result resumes compression");
        } finally {
            manager.replaceRecipes(original);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleNetwork", timeoutTicks = 500)
    public static void blackHoleRedCablePowersAllUniversalPorts(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.WEST)) {
            var machine = rig.machine;
            var cables = BlackHoleCompressorBlock.universalPorts(machine.getBlockState()).stream()
                    .map(port -> rig.core.offset(port.cell()).relative(port.outward())).toList();
            try {
                for (var pos : cables) {
                    rig.level.setBlock(pos, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
                    ((RedCableBlockEntity) rig.level.getBlockEntity(pos)).refreshEnergyNode();
                }
                HbmEnergyNodespace.tick(rig.level);
                rig.tick();
                HbmEnergyNodespace.tick(rig.level);
                for (var pos : cables) {
                    var net = HbmEnergyNodespace.getNode(rig.level, pos).getPowerNet();
                    check(net != null && net.isValid() && net.isSubscribed(machine), "cable subscription at " + pos);
                    long supplied = 50_000_000_000L;
                    var provider = new HbmEnergyStorage(supplied);
                    provider.setPower(supplied);
                    long before = machine.getPower();
                    net.addProvider(provider);
                    try {
                        check(net.update() == supplied && provider.getPower() == 0
                                && machine.getPower() == before + supplied, "long HE transfer at " + pos);
                    } finally {
                        net.removeProvider(provider);
                    }
                }
                check(machine.getPower() == 200_000_000_000L, "four cables charge the same store");
            } finally {
                for (var pos : cables) rig.level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleControl", timeoutTicks = 500)
    public static void blackHoleGreenEdgeRestartsOnceAndRedPortPulsesInAllFacings(GameTestHelper helper) {
        for (Direction front : Direction.Plane.HORIZONTAL) try (var rig = new Rig(helper, front)) {
            var level = rig.level;
            var machine = rig.machine;
            var inv = machine.inventory();
            var center = rig.core.relative(front, 3);
            var green = center.relative(front.getCounterClockWise(), 2);
            var red = center.relative(front.getClockWise(), 2);
            var source = green.relative(front);
            try {
                inv.setStackInSlot(2, particles(3));
                inv.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, 512));
                machine.setPower(CAPACITY);
                rig.tick();
                check(inv.getStackInSlot(2).getCount() == 2 && machine.getInputCount(0) == 256,
                        "first ignition pays once");
                for (var offset : ModBlocks.BLACK_HOLE_COMPRESSOR.get()
                        .getMultiblockLayout(machine.getBlockState(), level, rig.core).offsets()) {
                    var cell = rig.core.offset(offset);
                    for (var direction : Direction.values()) {
                        boolean output = cell.equals(red) && direction == front.getOpposite();
                        boolean wire = (cell.equals(green) || cell.equals(red)) && direction == front.getOpposite();
                        check(level.getBlockState(cell).getSignal(level, cell, direction) == (output ? 15 : 0),
                                "red output exclusively from the red front face " + front);
                        check(level.getBlockState(cell).canRedstoneConnectTo(level, cell, direction) == wire,
                                "only red and green connect wires " + front);
                    }
                }
                rig.tick();
                rig.tick();
                check(machine.getRedstoneOutput() == 0, "pulse has a falling edge");
                level.setBlock(source, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                rig.tick();
                check(machine.getRedstoneOutput() == 15 && machine.getBlackHoleAgeTicks() == 1
                                && inv.getStackInSlot(2).getCount() == 1 && machine.getProgressMillis() == 50
                                && machine.getInputCount(0) == 0 && inv.getStackInSlot(3).isEmpty(),
                        "green edge voids the old job, opens a new hole and signals");
                machine.load(machine.saveWithoutMetadata());
                for (int t = 0; t < 12; t++) rig.tick();
                check(inv.getStackInSlot(2).getCount() == 1 && machine.getBlackHoleAgeTicks() == 13
                        && machine.getRedstoneOutput() == 0, "saved high level does not retrigger");
                level.removeBlock(source, false);
                rig.tick();
                level.setBlock(source, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                rig.tick();
                check(machine.getRedstoneOutput() == 15 && inv.getStackInSlot(2).isEmpty()
                        && machine.isBlackHoleActive() && !machine.isWorking(), "second edge restarts while idle");
                level.removeBlock(source, false);
                for (int t = 0; t < 4; t++) rig.tick();
                level.setBlock(source, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                rig.tick();
                check(!machine.isBlackHoleActive() && machine.getRedstoneOutput() == 0, "no free restart or phantom signal");
            } finally {
                level.removeBlock(source, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHolePorts", timeoutTicks = 500)
    public static void blackHolePortFilteringScrewdriverAndTeardown(GameTestHelper helper) {
        for (Direction front : Direction.Plane.HORIZONTAL) try (var rig = new Rig(helper, front)) {
            var level = rig.level;
            var machine = rig.machine;
            var inv = machine.inventory();
            var battery = lithiumBattery(765_432L);
            inv.setStackInSlot(BlackHoleCompressorBlockEntity.BATTERY_SLOT, battery.copy());
            var player = rig.player();
            var ports = BlackHoleCompressorBlock.universalPorts(machine.getBlockState());
            check(ports.size() == 4 && ports.stream().map(BlackHoleCompressorBlock.Port::cell).distinct().count() == 4,
                    "four unique service couplings");
            var handlers = new java.util.ArrayList<IItemHandler>();
            for (var port : ports) {
                var pos = rig.core.offset(port.cell());
                var proxy = (MultiblockDummyBlockEntity) level.getBlockEntity(pos);
                check(port.outward().getAxis() != front.getAxis()
                        && (pos.equals(rig.core.relative(port.outward(), 3).relative(front))
                        || pos.equals(rig.core.relative(port.outward(), 3).relative(front.getOpposite()))),
                        "source model side port " + front);
                var items = proxy.getCapability(ForgeCapabilities.ITEM_HANDLER, port.outward()).orElseThrow(AssertionError::new);
                handlers.add(items);
                check(!proxy.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent()
                        && !proxy.getCapability(ForgeCapabilities.ENERGY, Direction.UP).isPresent(), "no top-face shortcut");
                check(items.getSlots() == 5 && items.getSlotLimit(0) == BULK && items.getSlotLimit(1) == BULK,
                        "both 16K raw slots are shared by all ports");
                var unsided = proxy.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElseThrow(AssertionError::new);
                check(unsided.getSlots() == 5, "null-face automation also hides the manual battery slot");
                for (var view : List.of(items, unsided)) for (int slot = 0; slot < view.getSlots(); slot++) {
                    check(!view.isItemValid(slot, battery)
                            && ItemStack.matches(view.insertItem(slot, battery.copy(), true), battery)
                            && ItemStack.matches(view.insertItem(slot, battery.copy(), false), battery),
                            "no external slot can accept a battery");
                }
                var fe = proxy.getCapability(ForgeCapabilities.ENERGY, port.outward()).orElseThrow(AssertionError::new);
                long initial = machine.getPower();
                check(fe.canReceive() && !fe.canExtract() && fe.receiveEnergy(123, true) == 123
                        && machine.getPower() == initial && fe.receiveEnergy(123, false) == 123
                        && proxy.canConnectEnergy(port.outward()) && proxy.transferPower(10_000_000_000L) == 0
                        && machine.getPower() == initial + 10_000_000_123L, "native long HE and FE share the buffer");
                check(items.insertItem(2, new ItemStack(Items.IRON_BLOCK), false).getCount() == 1
                        && items.insertItem(0, particles(1), false).getCount() == 1
                        && !items.isItemValid(1, new ItemStack(Items.DIRT)), "filter material and particle");
                for (int output : new int[]{3, 4}) {
                    check(!items.isItemValid(output, product(1)) && items.insertItem(output, product(1), true).getCount() == 1
                            && items.insertItem(output, product(1), false).getCount() == 1, "output is never externally writable");
                }
            }
            for (var pos : List.of(rig.core, rig.core.above(), rig.core.offset(BlackHoleCompressorBlock.redstoneInputOffset(machine.getBlockState())),
                    rig.core.offset(BlackHoleCompressorBlock.redstoneOutputOffset(machine.getBlockState())))) {
                var blockEntity = level.getBlockEntity(pos);
                check(!blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER, null).isPresent()
                        && !blockEntity.getCapability(ForgeCapabilities.ENERGY, front).isPresent(), "no resources through housing");
            }
            var handler = handlers.get(0);
            for (var item : net.minecraftforge.registries.ForgeRegistries.ITEMS.tags()
                    .getTag(net.minecraftforge.common.Tags.Items.STORAGE_BLOCKS_COPPER)) {
                if (item == Items.COPPER_BLOCK) continue;
                var other = new ItemStack(item, 64);
                check(!handler.isItemValid(0, other) && !handler.isItemValid(1, other)
                        && handler.insertItem(0, other, false).getCount() == 64 && machine.getInputCount(0) == 0,
                        "membership in a shared copper tag cannot widen the shipped vanilla recipe");
            }
            check(handler.insertItem(0, new ItemStack(Items.IRON_BLOCK, 64), true).isEmpty()
                    && machine.getInputCount(0) == 0, "simulated insertion does not mutate");
            for (int i = 0; i < BULK / 64; i++) {
                check(handler.insertItem(0, new ItemStack(Items.IRON_BLOCK, 64), false).isEmpty(), "fill iron");
                check(handler.insertItem(1, new ItemStack(Items.COPPER_BLOCK, 64), false).isEmpty(), "fill copper");
            }
            check(handler.insertItem(0, new ItemStack(Items.IRON_BLOCK), false).getCount() == 1
                    && handler.insertItem(2, particles(3), false).isEmpty(), "capacity cutoff and particle intake");
            inv.setStackInSlot(3, product(5));
            inv.setStackInSlot(4, product(6));
            check(handler.extractItem(3, 1, false).getCount() == 1 && handler.extractItem(4, 1, false).getCount() == 1,
                    "both outputs extract");
            var tool = new ItemStack(ModItems.SCREWDRIVER.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            var hit = new BlockHitResult(Vec3.atCenterOf(rig.core.above()), front, rig.core.above(), false);
            var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            check(!tool.getItem().useOn(context).consumesAction() && !machine.isInputExtractionEnabled(),
                    "ordinary screwdriver use leaves lock set");
            for (var items : handlers) for (int i = 0; i < 3; i++) {
                check(items.extractItem(i, 1, false).isEmpty() && items.extractItem(i, 1, true).isEmpty(), "default input lock");
            }
            player.setShiftKeyDown(true);
            check(tool.getItem().useOn(context).consumesAction() && machine.isInputExtractionEnabled(),
                    "shift screwdriver on a dummy unlocks");
            check("1".equals(RORRemoteBridge.readValue(machine, "rawextract")), "extraction permission is observable");
            machine.load(machine.saveWithoutMetadata());
            check(machine.isInputExtractionEnabled() && machine.getInputCount(0) == BULK && machine.getInputCount(1) == BULK,
                    "both counts and lock survive NBT");
            for (var items : handlers) {
                check(items.extractItem(0, BULK, true).getCount() == 64 && items.extractItem(1, BULK, true).getCount() == 64
                        && items.extractItem(2, 1, false).isEmpty() && items.extractItem(0, -1, false).isEmpty(),
                        "unlock only exposes legal stacks from the left two slots");
            }
            check(handler.extractItem(0, 64, false).getCount() == 64 && machine.getInputCount(0) == BULK - 64,
                    "real extraction through cached handler");
            check(tool.getItem().useOn(context).consumesAction() && !machine.isInputExtractionEnabled()
                    && handler.extractItem(0, 1, false).isEmpty(), "relock immediately affects a retained handler");
            check(ItemStack.matches(inv.getStackInSlot(BlackHoleCompressorBlockEntity.BATTERY_SLOT), battery),
                    "external trades and screwdriver toggles leave the hidden battery untouched");
            level.removeBlock(rig.core, false);
            check(handler.extractItem(4, 1, false).isEmpty() && !handler.insertItem(2, particles(1), false).isEmpty(),
                    "stale automation cannot trade after dismantling");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(rig.core).inflate(2)).stream().map(ItemEntity::getItem).toList();
            check(drops.stream().allMatch(s -> s.getCount() <= s.getMaxStackSize())
                    && drops.stream().filter(s -> s.is(Items.IRON_BLOCK)).mapToInt(ItemStack::getCount).sum() == BULK - 64
                    && drops.stream().filter(s -> s.is(Items.COPPER_BLOCK)).mapToInt(ItemStack::getCount).sum() == BULK
                    && drops.stream().filter(s -> s.is(ModItems.PARTICLE_DIGAMMA.get())).mapToInt(ItemStack::getCount).sum() == 3
                    && drops.stream().filter(s -> s.is(product(1).getItem())).mapToInt(ItemStack::getCount).sum() == 9
                    && drops.stream().filter(s -> s.is(ModItems.BATTERY_LITHIUM.get())).count() == 1
                    && drops.stream().anyMatch(s -> ItemStack.matches(s, battery)),
                    "all stored materials drop once, in legal stacks");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleBattery")
    public static void blackHoleBatterySlotLoadsFiveSlotSavesAndMovesOneItem(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.NORTH)) {
            var machine = rig.machine;
            var items = machine.inventory();
            int batterySlot = BlackHoleCompressorBlockEntity.BATTERY_SLOT;
            items.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, BULK));
            items.setStackInSlot(1, new ItemStack(Items.COPPER_BLOCK, 257));
            items.setStackInSlot(2, particles(3));
            items.setStackInSlot(3, product(4));
            items.setStackInSlot(4, product(5));
            machine.setPower(123_456_789L);
            var old = machine.saveWithoutMetadata();
            old.getCompound("Inventory").putInt("Size", 5);
            // Loading an older five-slot inventory must also clear any previous battery.
            items.setStackInSlot(batterySlot, lithiumBattery(123_456L));
            machine.load(old);
            check(items.getSlots() == 6 && items.getStackInSlot(batterySlot).isEmpty()
                    && machine.getInputCount(0) == BULK && machine.getInputCount(1) == 257
                    && items.getStackInSlot(2).getCount() == 3 && items.getStackInSlot(3).getCount() == 4
                    && items.getStackInSlot(4).getCount() == 5 && machine.getPower() == 123_456_789L,
                    "five-slot port saves retain all original slot IDs, counts and power");
            var battery = lithiumBattery(765_432L);
            check(items.getSlotLimit(batterySlot) == 1 && items.isItemValid(batterySlot, battery)
                    && !items.isItemValid(batterySlot, particles(1))
                    && !items.isItemValid(batterySlot, new ItemStack(Items.IRON_BLOCK))
                    && !items.isItemValid(0, battery) && !items.isItemValid(1, battery)
                    && !items.isItemValid(2, battery) && !items.isItemValid(3, battery)
                    && !items.isItemValid(4, battery), "only the new single-item slot accepts batteries");
            var player = rig.player();
            var inventory = player.getInventory();
            var menu = new BlackHoleCompressorMenu(10, inventory, machine);
            player.containerMenu = menu;
            check(menu.getSlot(batterySlot).x == 8 && menu.getSlot(batterySlot).y == 82
                    && menu.getSlot(batterySlot).getMaxStackSize(battery) == 1, "battery sits below the power gauge");
            menu.setCarried(particles(1));
            menu.clicked(batterySlot, 0, ClickType.PICKUP, player);
            check(items.getStackInSlot(batterySlot).isEmpty() && menu.getCarried().getCount() == 1,
                    "manual placement rejects particle fuel");
            menu.setCarried(battery.copyWithCount(2));
            menu.clicked(batterySlot, 0, ClickType.PICKUP, player);
            check(ItemStack.matches(items.getStackInSlot(batterySlot), battery)
                    && ItemStack.matches(menu.getCarried(), battery), "manual placement moves one battery");
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(batterySlot, 0, ClickType.QUICK_MOVE, player);
            check(items.getStackInSlot(batterySlot).isEmpty()
                    && inventory.countItem(ModItems.BATTERY_LITHIUM.get()) == 1, "battery shifts back to the player");
            inventory.clearContent();
            inventory.setItem(9, battery.copy());
            inventory.setItem(8, lithiumBattery(123L));
            menu.clicked(BlackHoleCompressorBlockEntity.INVENTORY_SIZE, 0, ClickType.QUICK_MOVE, player);
            check(inventory.getItem(9).isEmpty() && ItemStack.matches(items.getStackInSlot(batterySlot), battery),
                    "shift from player inventory targets the new battery slot");
            menu.clicked(menu.slots.size() - 1, 0, ClickType.QUICK_MOVE, player);
            check(ItemStack.matches(inventory.getItem(8), lithiumBattery(123L))
                    && ItemStack.matches(items.getStackInSlot(batterySlot), battery), "a second shifted battery stays with the player");
            menu.clicked(batterySlot, 0, ClickType.PICKUP, player);
            check(items.getStackInSlot(batterySlot).isEmpty() && ItemStack.matches(menu.getCarried(), battery),
                    "manual removal preserves battery charge");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleBattery")
    public static void blackHoleBatteryChargingHonorsRateRemainderCapacityAndTick(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.WEST)) {
            var machine = rig.machine;
            int slot = BlackHoleCompressorBlockEntity.BATTERY_SLOT;
            var battery = lithiumBattery(300_007L);
            var chargeable = (HbmChargeableItem) battery.getItem();
            check(chargeable.getDischargeRate(battery) == 100_000L, "actual lithium discharge rate");
            machine.inventory().setStackInSlot(slot, battery);
            machine.setPower(0);
            rig.tick();
            check(machine.getPower() == 100_000L && chargeable.getCharge(battery) == 200_007L
                    && !machine.isBlackHoleActive(), "one lithium discharge charges the idle machine");
            machine.tick();
            machine.tick();
            check(machine.getPower() == 100_000L && chargeable.getCharge(battery) == 200_007L,
                    "repeated calls in one game tick cannot duplicate charging");
            machine.setPower(CAPACITY - 7L);
            rig.tick();
            check(machine.getPower() == CAPACITY && chargeable.getCharge(battery) == 200_000L,
                    "only the remaining machine capacity is taken from the battery");
            rig.tick();
            check(machine.getPower() == CAPACITY && chargeable.getCharge(battery) == 200_000L,
                    "a full buffer does not consume battery charge");
            machine.setPower(0);
            chargeable.setCharge(battery, 7L);
            rig.tick();
            check(machine.getPower() == 7L && chargeable.getCharge(battery) == 0,
                    "a nearly empty battery transfers its exact remainder");
            rig.tick();
            check(machine.getPower() == 7L && chargeable.getCharge(battery) == 0
                    && machine.inventory().getStackInSlot(slot).getCount() == 1, "an empty battery stays in its slot");
            machine.setPower(0);
            chargeable.setCharge(battery, 99_999L);
            machine.inventory().setStackInSlot(2, particles(2));
            rig.tick();
            check(!machine.isBlackHoleActive() && machine.getPower() == 99_999L
                    && machine.inventory().getStackInSlot(2).getCount() == 2, "battery power below ignition keeps the fuel");
            chargeable.setCharge(battery, 100_001L);
            rig.tick();
            check(machine.isBlackHoleActive() && machine.getBlackHoleAgeTicks() == 1
                    && machine.getPower() == 99_999L && chargeable.getCharge(battery) == 1L
                    && machine.inventory().getStackInSlot(2).getCount() == 1 && machine.getRedstoneOutput() == 15,
                    "battery charges before the same tick's ignition and first power payment");
            machine.tick();
            check(machine.getBlackHoleAgeTicks() == 1 && machine.getPower() == 99_999L
                    && chargeable.getCharge(battery) == 1L && machine.inventory().getStackInSlot(2).getCount() == 1,
                    "same tick cannot duplicate fuel, age or power payment");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleBattery")
    public static void blackHoleBatteryPersistsAndDropsWithChargeWhileCreativeFillsBuffer(GameTestHelper helper) {
        for (boolean breakPort : List.of(false, true)) try (var rig = new Rig(helper, Direction.EAST)) {
            var machine = rig.machine;
            int slot = BlackHoleCompressorBlockEntity.BATTERY_SLOT;
            var creative = new ItemStack(ModItems.BATTERY_CREATIVE.get());
            var creativeBattery = (HbmChargeableItem) creative.getItem();
            long creativeCharge = creativeBattery.getCharge(creative);
            check(machine.inventory().isItemValid(slot, creative), "creative battery is a valid manual battery");
            machine.inventory().setStackInSlot(slot, creative);
            machine.setPower(0);
            rig.tick();
            check(machine.getPower() == CAPACITY && creativeBattery.getCharge(creative) == creativeCharge,
                    "creative battery fills the HE buffer without losing charge");
            machine.inventory().setStackInSlot(2, particles(1));
            rig.tick();
            check(machine.isBlackHoleActive() && machine.getPower() == CAPACITY - 100_000L
                    && creativeBattery.getCharge(creative) == creativeCharge, "creative supply still pays normal running power");
            RORRemoteBridge.runCommand(machine, "setstate!0");
            rig.tick();
            var expected = lithiumBattery(654_321L);
            machine.inventory().setStackInSlot(slot, expected.copy());
            machine.setPower(123_456_789L);
            var saved = machine.saveWithoutMetadata();
            machine.inventory().setStackInSlot(slot, ItemStack.EMPTY);
            machine.setPower(0);
            machine.load(saved);
            check(ItemStack.matches(machine.inventory().getStackInSlot(slot), expected)
                    && machine.getPower() == 123_456_789L, "battery identity, count, charge and machine HE survive reload");
            rig.tick();
            var after = lithiumBattery(554_321L);
            check(ItemStack.matches(machine.inventory().getStackInSlot(slot), after)
                    && machine.getPower() == 123_556_789L, "reloaded battery transfers exactly once even while disabled");
            var port = BlackHoleCompressorBlock.universalPorts(machine.getBlockState()).get(0);
            rig.level.removeBlock(breakPort ? rig.core.offset(port.cell()) : rig.core, false);
            var droppedBatteries = rig.level.getEntitiesOfClass(ItemEntity.class, new AABB(rig.core).inflate(2)).stream()
                    .map(ItemEntity::getItem).filter(s -> s.is(ModItems.BATTERY_LITHIUM.get())).toList();
            check(rig.level.isEmptyBlock(rig.core) && droppedBatteries.size() == 1
                    && ItemStack.matches(droppedBatteries.get(0), after) && machine.inventory().getStackInSlot(slot).isEmpty(),
                    "breaking " + (breakPort ? "a port" : "the core") + " returns one battery with only its remaining charge");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleMenu", timeoutTicks = 300)
    public static void blackHoleMenuConservesBulkInputsAcrossClicksAndJei(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.SOUTH)) {
            var machine = rig.machine;
            var player = rig.player();
            var inventory = player.getInventory();
            var menu = new BlackHoleCompressorMenu(9, inventory, machine);
            player.containerMenu = menu;
            int firstPlayerSlot = BlackHoleCompressorBlockEntity.INVENTORY_SIZE;
            check(menu.stillValid(player) && menu.slots.size() == 42, "six machine and 36 player slots");
            for (int i = 0; i < 4; i++) {
                inventory.setItem(9, new ItemStack(Items.IRON_BLOCK, 64));
                menu.clicked(firstPlayerSlot, 0, ClickType.QUICK_MOVE, player);
                check(inventory.getItem(9).isEmpty() && machine.getInputCount(0) == (i + 1) * 64,
                        "shift into both an empty and a filled bulk slot");
            }
            check(menu.getSlot(0).getItem().getCount() == 1 && menu.inputCount(0) == 256,
                    "large counts have a singleton icon and a separate exact total");
            menu.clicked(0, 1, ClickType.PICKUP, player);
            check(menu.getCarried().getCount() == 32 && machine.getInputCount(0) == 224, "take half of a normal stack");
            menu.clicked(0, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty() && machine.getInputCount(0) == 256, "return material to a full window");
            menu.setCarried(new ItemStack(Items.IRON_BLOCK, 64));
            menu.clicked(-999, 0, ClickType.QUICK_CRAFT, player);
            menu.clicked(0, 1, ClickType.QUICK_CRAFT, player);
            menu.clicked(1, 1, ClickType.QUICK_CRAFT, player);
            menu.clicked(-999, 2, ClickType.QUICK_CRAFT, player);
            check(machine.getInputCount(0) == 288 && machine.getInputCount(1) == 32 && menu.getCarried().isEmpty(),
                    "drag distributes into both slots even with more than a stack stored");
            menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
            menu.clicked(1, 0, ClickType.QUICK_MOVE, player);
            check(inventory.countItem(Items.IRON_BLOCK) == 320 && machine.getInputCount(0) + machine.getInputCount(1) == 0,
                    "shift out splits a bulk stack without loss");
            inventory.clearContent();
            inventory.setItem(9, particles(3));
            menu.clicked(firstPlayerSlot, 0, ClickType.QUICK_MOVE, player);
            check(machine.inventory().getStackInSlot(2).getCount() == 3 && !menu.getSlot(2).mayPlace(new ItemStack(Items.COPPER_BLOCK))
                    && !menu.getSlot(3).mayPlace(product(1)) && !menu.getSlot(4).mayPlace(product(1)), "slot filters");
            var request = RecipeTransferMenu.request(new ResourceLocation(HbmNtm.MOD_ID, "black_hole_compressor/copper_block"));
            for (int i = 0; i < 3; i++) inventory.setItem(i, new ItemStack(Items.COPPER_BLOCK, 64));
            check(menu.fillRecipe(player, request, true) == RecipeTransferMenu.Result.MISSING
                    && inventory.countItem(Items.COPPER_BLOCK) == 192, "incomplete JEI charge remains in player inventory");
            // Include the last hotbar slot so both phases of recipe transfer must use the new offset.
            inventory.setItem(8, new ItemStack(Items.COPPER_BLOCK, 64));
            var battery = lithiumBattery(765_432L);
            machine.inventory().setStackInSlot(BlackHoleCompressorBlockEntity.BATTERY_SLOT, battery.copy());
            check(menu.fillRecipe(player, request, false) == RecipeTransferMenu.Result.READY
                    && inventory.countItem(Items.COPPER_BLOCK) == 256 && machine.getInputCount(0) == 0, "JEI preview");
            check(menu.fillRecipe(player, request, true) == RecipeTransferMenu.Result.READY
                    && inventory.countItem(Items.COPPER_BLOCK) == 0 && machine.getInputCount(0) == 256
                    && machine.inventory().getStackInSlot(2).getCount() == 3
                    && ItemStack.matches(menu.getSlot(BlackHoleCompressorBlockEntity.BATTERY_SLOT).getItem(), battery),
                    "JEI commits four stacks without taking fuel or battery");
            machine.inventory().setStackInSlot(0, new ItemStack(Items.COPPER_BLOCK, 96));
            machine.inventory().setStackInSlot(1, new ItemStack(Items.COPPER_BLOCK, 32));
            for (int i = 0; i < 3; i++) inventory.setItem(i, new ItemStack(Items.COPPER_BLOCK, 64));
            check(menu.fillRecipe(player, request, true) == RecipeTransferMenu.Result.READY
                    && machine.getInputCount(0) + machine.getInputCount(1) == 256
                    && inventory.countItem(Items.COPPER_BLOCK) == 64, "JEI tops up a charge split over both slots");
            machine.inventory().setStackInSlot(0, ItemStack.EMPTY);
            machine.inventory().setStackInSlot(1, ItemStack.EMPTY);
            inventory.clearContent();
            request.putBoolean("Max", true);
            for (int i = 0; i < 9; i++) inventory.setItem(i, new ItemStack(Items.COPPER_BLOCK, 64));
            check(menu.fillRecipe(player, request, true) == RecipeTransferMenu.Result.READY
                    && machine.getInputCount(0) + machine.getInputCount(1) == 512
                    && inventory.countItem(Items.COPPER_BLOCK) == 64,
                    "JEI max commits only whole batches and keeps the extra stack");
            machine.inventory().setStackInSlot(1, ItemStack.EMPTY);
            inventory.clearContent();
            machine.inventory().setStackInSlot(0, new ItemStack(Items.COPPER_BLOCK, BULK));
            menu.clicked(0, 0, ClickType.SWAP, player);
            check(inventory.getItem(0).getCount() == 64 && machine.getInputCount(0) == BULK - 64, "hotbar takes at most 64");
            menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
            check(inventory.countItem(Items.COPPER_BLOCK) == 36 * 64 && machine.getInputCount(0) == BULK - 36 * 64,
                    "full player inventory leaves the excess inside");
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                for (var slot : menu.slots) {
                    var stack = slot.getItem();
                    check(stack.getCount() <= stack.getMaxStackSize(), "safe slot window");
                    buffer.writeItem(stack);
                    check(ItemStack.matches(stack, buffer.readItem()), "menu stack survives wire encoding");
                }
            } finally {
                buffer.release();
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleWire", timeoutTicks = 500)
    public static void blackHoleWireSeesRapidPulsesAndFullStorageReturnsThroughDummy(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.EAST)) {
            var level = rig.level;
            var machine = rig.machine;
            var input = rig.core.offset(BlackHoleCompressorBlock.redstoneInputOffset(machine.getBlockState())).east();
            var output = rig.core.offset(BlackHoleCompressorBlock.redstoneOutputOffset(machine.getBlockState())).east();
            try {
                level.setBlock(output.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(output, Blocks.REDSTONE_WIRE.defaultBlockState(), Block.UPDATE_ALL);
                machine.setPower(CAPACITY);
                machine.inventory().setStackInSlot(2, particles(3));
                for (int tick = 0; tick < 9; tick++) {
                    if (tick == 1 || tick == 3) level.setBlock(input, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    if (tick == 2) level.removeBlock(input, false);
                    if (tick == 2 || tick == 5) machine.load(machine.saveWithoutMetadata());
                    rig.tick();
                    int observed = level.getBlockState(output).getValue(net.minecraft.world.level.block.RedStoneWireBlock.POWER);
                    check(observed == (tick % 3 == 2 ? 0 : 15), "redstone wire pulse train on tick " + tick);
                }
                check(machine.inventory().getStackInSlot(2).isEmpty() && machine.getBlackHoleAgeTicks() == 6,
                        "three openings despite a held final input");
                machine.inventory().setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, BULK));
                machine.inventory().setStackInSlot(1, new ItemStack(Items.COPPER_BLOCK, BULK));
                var dummy = rig.core.offset(BlackHoleCompressorBlock.universalPorts(machine.getBlockState()).get(0).cell());
                level.removeBlock(dummy, false);
                check(level.isEmptyBlock(rig.core) && level.isEmptyBlock(dummy), "dismantling a port also removes the core");
                var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(rig.core).inflate(2)).stream()
                        .map(ItemEntity::getItem).toList();
                check(drops.stream().filter(s -> s.is(Items.IRON_BLOCK)).mapToInt(ItemStack::getCount).sum() == BULK
                        && drops.stream().filter(s -> s.is(Items.COPPER_BLOCK)).mapToInt(ItemStack::getCount).sum() == BULK
                        && drops.stream().allMatch(s -> s.getCount() <= s.getMaxStackSize()),
                        "breaking a locked port returns all 32,768 stored blocks in legal stacks");
            } finally {
                level.removeBlock(input, false);
                level.removeBlock(output, false);
                level.removeBlock(output.below(), false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleRadio", timeoutTicks = 500)
    public static void blackHoleRadioControlsRespectBatchAndHoleBoundaries(GameTestHelper helper) {
        try (var rig = new Rig(helper, Direction.EAST)) {
            var machine = rig.machine;
            var inventory = machine.inventory();
            var old = machine.saveWithoutMetadata();
            old.remove("Disabled");
            old.remove("BatchDisabled");
            machine.load(old);
            check(machine.isEnabled() && machine.isBatchEnabled(), "uncontrolled legacy machine must run");
            inventory.setStackInSlot(0, new ItemStack(Items.IRON_BLOCK, BULK));
            inventory.setStackInSlot(1, new ItemStack(Items.COPPER_BLOCK, 256));
            inventory.setStackInSlot(2, particles(3));
            machine.setPower(CAPACITY);
            for (String entry : machine.getFunctionInfo()) {
                if (!entry.startsWith("VAL:")) continue;
                String key = entry.substring(4);
                String label = RORChinese.valueLabel(key);
                String raw = RORRemoteBridge.readValue(machine, key);
                check(!label.equals(key) && raw != null && raw.equals(RORRemoteBridge.readValue(machine, label)),
                        "missing or mismatched localized reading " + key);
            }
            check("16384".equals(RORRemoteBridge.readValue(machine, "上槽原料数"))
                    && "256".equals(RORRemoteBridge.readValue(machine, "lowerinput"))
                    && "256000000000".equals(RORRemoteBridge.readValue(machine, "power")), "full width readings");
            rig.tick();
            RORRemoteBridge.runCommand(machine, "允许新批次！关");
            machine.load(machine.saveWithoutMetadata());
            for (int i = 1; i < 80; i++) rig.tick();
            check(!machine.isBatchEnabled() && machine.isWorking()
                    && "1".equals(RORRemoteBridge.readValue(machine, "stage"))
                    && "0".equals(RORRemoteBridge.readValue(machine, "batchstage"))
                    && "4000000".equals(RORRemoteBridge.readValue(machine, "hepersecond"))
                    && "4000".equals(RORRemoteBridge.readValue(machine, "progressms"))
                    && "20000".equals(RORRemoteBridge.readValue(machine, "durationms"))
                    && "82000".equals(RORRemoteBridge.readValue(machine, "remainingms")), "live vs locked stage");
            for (int i = 80; i < 402; i++) rig.tick();
            check("1".equals(RORRemoteBridge.readValue(machine, "blackhole"))
                    && "0".equals(RORRemoteBridge.readValue(machine, "compressing"))
                    && "1".equals(RORRemoteBridge.readValue(machine, "output"))
                    && machine.getInputCount(0) == BULK - 256, "in-flight work completes without another debit");
            RORRemoteBridge.runCommand(machine, "setbatch!1");
            rig.tick();
            check(machine.getInputCount(0) == BULK - 512 && machine.getProcessMillis() > 0, "batch resumed");
            for (String invalid : List.of("setstate", "setbatch!invalid", "setrestart!1:0")) {
                try {
                    RORRemoteBridge.runCommand(machine, invalid);
                    throw new AssertionError("accepted malformed switch " + invalid);
                } catch (RORFunctionException expected) {
                    check(machine.isEnabled() && machine.isBatchEnabled(), "invalid command changed control state");
                }
            }
            RORRemoteBridge.runCommand(machine, "开关！关");
            rig.tick();
            machine.load(machine.saveWithoutMetadata());
            rig.tick();
            check(!machine.isEnabled() && !machine.isBlackHoleActive() && machine.getProcessMillis() == 0
                    && machine.getInputCount(0) == BULK - 512 && inventory.getStackInSlot(3).getCount() == 1
                    && inventory.getStackInSlot(2).getCount() == 2 && machine.getRemainingMillis() == 0,
                    "shutdown must destroy only the committed batch and inhibit automatic replacement");
            RORRemoteBridge.runCommand(machine, "setstate!1");
            rig.tick();
            check(machine.isWorking() && inventory.getStackInSlot(2).getCount() == 1
                    && machine.getProgressMillis() == 50 && machine.getRedstoneOutput() == 15,
                    "re-enabling pays for a new hole and a new batch");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blackHoleRadioPorts", timeoutTicks = 500)
    public static void blackHoleRadioMountsOnRearAndAdvertisesChannels(GameTestHelper helper) {
        var rig = new Rig(helper, Direction.NORTH);
        var level = rig.level;
        var readPos = rig.core.south(4).west();
        var controlPos = rig.core.south(4).east();
        var read = ModBlocks.RADIO_TORCH_READER.get().defaultBlockState().setValue(RadioTorchBlock.FACING, Direction.SOUTH);
        var control = ModBlocks.RADIO_TORCH_CONTROLLER.get().defaultBlockState().setValue(RadioTorchBlock.FACING, Direction.SOUTH);
        var operator = rig.player();
        operator.setShiftKeyDown(true);
        operator.setPos(rig.core.getX() + .5, rig.core.getY(), rig.core.getZ() + 5.5);
        for (var state : List.of(read, control)) {
            var stack = new ItemStack(state.getBlock());
            operator.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var shell = (state == read ? readPos : controlPos).north();
            var hit = new BlockHitResult(Vec3.atCenterOf(shell).add(0, 0, .5), Direction.SOUTH, shell, false);
            stack.getItem().useOn(new UseOnContext(operator, InteractionHand.MAIN_HAND, hit));
        }
        helper.runAfterDelay(2, () -> {
            try (rig) {
                check(level.getBlockState(readPos) == read && level.getBlockState(controlPos) == control
                        && read.canSurvive(level, readPos) && control.canSurvive(level, controlPos), "rear shell attachment");
                var reader = (RadioTorchReaderBlockEntity) level.getBlockEntity(readPos);
                var controller = (RadioTorchControllerBlockEntity) level.getBlockEntity(controlPos);
                reader.readerState().setSlot(0, "bh-life", "remainingms");
                controller.controllerState().setChannel("bh-control");
                var directory = new CompoundTag();
                directory.put(RadioChannelDirectory.KEY, RadioChannelDirectory.snapshot(level));
                var ports = RadioChannelDirectory.read(directory);
                String name = rig.machine.getBlockState().getBlock().getDescriptionId();
                check(ports.stream().anyMatch(p -> !p.output() && p.machine().equals(name)
                        && p.channel().equals("bh-life") && p.field().equals("remainingms")), "reader discovery");
                for (String command : List.of("setstate", "setbatch", "setrestart")) {
                    check(ports.stream().anyMatch(p -> p.output() && p.machine().equals(name)
                            && p.channel().equals("bh-control") && p.field().equals(command + "!state")),
                            "controller discovery " + command);
                }
                var machine = rig.machine;
                machine.setPower(CAPACITY);
                machine.inventory().setStackInSlot(2, particles(3));
                rig.tick();
                RadioTorchReaderBlockEntity.serverTick(level, readPos, read, reader);
                RTTYSystem.updateBroadcastQueue(level.getServer());
                check("85950".equals(RTTYSystem.listen(level, "bh-life").signalString()), "reader broadcast");
                for (int i = 0; i < 8; i++) {
                    RTTYSystem.broadcast(level, "bh-control", "设置重启信号！开");
                    RTTYSystem.updateBroadcastQueue(level.getServer());
                    RadioTorchControllerBlockEntity.serverTick(level, controlPos, control, controller);
                    if (i < 2) machine.load(machine.saveWithoutMetadata());
                    rig.tick();
                }
                check(machine.getBlackHoleAgeTicks() == 8 && machine.inventory().getStackInSlot(2).getCount() == 1
                        && machine.getRedstoneOutput() == 0, "a held high across saves must cause one restart");
                RORRemoteBridge.runCommand(machine, "setrestart!0");
                rig.tick();
                RORRemoteBridge.runCommand(machine, "setrestart!1");
                var source = rig.core.offset(BlackHoleCompressorBlock.redstoneInputOffset(machine.getBlockState())).north();
                try {
                    level.setBlockAndUpdate(source, Blocks.REDSTONE_BLOCK.defaultBlockState());
                    rig.tick();
                    check(machine.isBlackHoleActive() && machine.inventory().getStackInSlot(2).isEmpty()
                            && machine.getBlackHoleAgeTicks() == 1 && machine.getRedstoneOutput() == 15
                            && "1".equals(RORRemoteBridge.readValue(machine, "greenhigh"))
                            && "15".equals(RORRemoteBridge.readValue(machine, "redsignal")),
                            "concurrent green and radio edges share one replacement");
                    for (int i = 0; i < 4; i++) rig.tick();
                    RORRemoteBridge.runCommand(machine, "setrestart!0");
                    RORRemoteBridge.runCommand(machine, "setrestart!1");
                    rig.tick();
                    check(!machine.isBlackHoleActive() && machine.getRedstoneOutput() == 0, "no free radio restart");
                } finally {
                    level.removeBlock(source, false);
                }
            } finally {
                level.removeBlock(readPos, false);
                level.removeBlock(controlPos, false);
            }
            helper.succeed();
        });
    }

    private static BlackHoleCompressorRecipe roundTrip(BlackHoleCompressorRecipe recipe) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var serializer = ModRecipes.BLACK_HOLE_COMPRESSOR.serializer().get();
            serializer.toNetwork(buffer, recipe);
            var copy = serializer.fromNetwork(recipe.getId(), buffer);
            check(buffer.readableBytes() == 0, "complete recipe read");
            return copy;
        } finally {
            buffer.release();
        }
    }

    private static ItemStack particles(int count) { return new ItemStack(ModItems.PARTICLE_DIGAMMA.get(), count); }
    private static ItemStack lithiumBattery(long charge) {
        var stack = new ItemStack(ModItems.BATTERY_LITHIUM.get());
        ((HbmChargeableItem) stack.getItem()).setCharge(stack, charge);
        return stack;
    }
    private static ItemStack product(int count) { return new ItemStack(ModItems.legacyItem("electron_degenerate_matter").get(), count); }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Rig implements AutoCloseable {
        final ServerLevel level;
        final BlockPos core;
        final Direction front;
        final BlackHoleCompressorBlockEntity machine;
        private long simulatedTicks;
        final com.hbm.ntm.multiblock.LegacyMultiblockLayout layout;
        private net.minecraft.world.level.block.entity.BlockEntity placedCore;

        Rig(GameTestHelper helper, Direction front) {
            this.front = front;
            level = helper.getLevel();
            core = findEmptySite(helper, front);
            var block = ModBlocks.BLACK_HOLE_COMPRESSOR.get();
            var state = block.defaultBlockState().setValue(BlackHoleCompressorBlock.FACING, front);
            layout = block.getMultiblockLayout(state, level, core);
            check(layout.offsets().size() == 245, "7 x 5 x 7 housing");
            try {
                boolean corePlaced = level.setBlock(core, state, Block.UPDATE_CLIENTS);
                placedCore = level.getBlockEntity(core);
                check(corePlaced,
                        "core placement failed " + front + " at " + core + ": " + level.getBlockState(core));
                check(MultiblockHelper.fillLayout(level, core, layout),
                        "layout placement failed " + front + " at " + core + ": "
                                + MultiblockHelper.findLayoutProblems(level, core, layout));
                check(placedCore instanceof BlackHoleCompressorBlockEntity,
                        "compressor entity missing " + front + " at " + core + ": " + placedCore);
                machine = (BlackHoleCompressorBlockEntity) placedCore;
                check(machine.isEnergyLoaded() && machine.getMaxPower() == CAPACITY,
                        "compressor not operational " + front + " at " + core + ": removed=" + machine.isRemoved()
                                + ", layout=" + MultiblockHelper.findLayoutProblems(level, core, layout));
            } catch (RuntimeException | Error failure) {
                try { close(); } catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
                throw failure;
            }
        }

        private static BlockPos findEmptySite(GameTestHelper helper, Direction front) {
            var level = helper.getLevel();
            // Prefer the test's forced chunk. Loading a distant chunk synchronously
            // does not guarantee that item entities are visible to the drop checks yet.
            var anchor = helper.absolutePos(BlockPos.ZERO).atY(level.getMaxBuildHeight() - 16);
            String obstruction = "none";
            // Keep the 7x5x7 body, external wiring and its supports inside a checked 11x9x11 volume.
            // Search fresh cells rather than clearing structures left by generation or another test.
            for (int radius = 0; radius <= 8; radius++) {
                for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    var candidate = anchor.offset(dx * 16, 0, dz * 16);
                    var minimum = candidate.offset(-5, -2, -5);
                    var maximum = candidate.offset(5, 6, 5);
                    if (minimum.getY() < level.getMinBuildHeight() || maximum.getY() >= level.getMaxBuildHeight()
                            || !level.getWorldBorder().isWithinBounds(minimum) || !level.getWorldBorder().isWithinBounds(maximum)) {
                        obstruction = "outside build height or world border at " + candidate;
                        continue;
                    }
                    for (int x : new int[]{-5, 5}) for (int z : new int[]{-5, 5})
                        level.getChunkAt(candidate.offset(x, 0, z));
                    boolean empty = true;
                    for (var pos : BlockPos.betweenClosed(minimum, maximum)) {
                        if (!level.isEmptyBlock(pos) || level.getBlockEntity(pos) != null) {
                            obstruction = pos.immutable() + " contains " + level.getBlockState(pos)
                                    + ", entity=" + level.getBlockEntity(pos);
                            empty = false;
                            break;
                        }
                    }
                    if (empty) return candidate;
                }
            }
            throw new AssertionError("No empty black-hole compressor test site for " + front + " near " + anchor
                    + " (11x9x11, 289 candidates); last obstruction: " + obstruction);
        }

        void tick() {
            ((ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + 1);
            ++simulatedTicks;
            machine.tick();
        }

        FakePlayer player() {
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BHOperator"));
            player.setPos(core.getX() + .5, core.getY() + .5, core.getZ() + .5);
            return player;
        }

        @Override public void close() {
            try {
                MultiblockHelper.removeLayout(level, core, layout);
                if (placedCore != null && level.getBlockEntity(core) == placedCore) level.removeBlock(core, false);
                level.getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(2)).forEach(ItemEntity::discard);
            } finally {
                ((ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() - simulatedTicks);
            }
        }
    }
}
