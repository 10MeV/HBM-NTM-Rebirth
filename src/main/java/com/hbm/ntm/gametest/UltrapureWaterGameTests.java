package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.menu.SemiconductorMachineMenu;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.sound.SemiconductorSound;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class UltrapureWaterGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ultrapure_water", timeoutTicks = 200)
    public static void ultrapureWaterPublishedBatchAndFilterWear(GameTestHelper helper) {
        var level = helper.getLevel();
        var filter = new ItemStack(ModItems.ULTRAPURE_WATER_FILTER.get());
        check(filter.getMaxDamage() == 1200 && filter.getMaxStackSize() == 1, "1200-use filter");
        filter.setDamageValue(1198);
        filter.getOrCreateTag().putString("Serial", "Test");
        var kind = GenericMachineRecipe.Machine.ULTRAPURE_WATER_MACHINE;
        var id = new ResourceLocation(HbmNtm.MOD_ID, "ultrapure_water_machine/ultrapure_water");
        var recipe = level.getRecipeManager().getAllRecipesFor(kind.type()).stream()
                .filter(entry -> entry.getId().equals(id)).findFirst().orElseThrow();
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            kind.serializer().toNetwork(buffer, recipe);
            var decoded = kind.serializer().fromNetwork(id, buffer);
            check(decoded != null && !buffer.isReadable(), "water treatment network format");
            for (var copy : List.of(recipe, decoded)) {
                check(copy.getMachine() == kind && copy.getInternalName().equals("ultrapure_water")
                        && !copy.requiresCleanroom() && copy.getDuration() == 400 && copy.getPower() == 2500,
                        "ordinary 20 s recipe at 50,000 HE/s");
                check(copy.getRecipeTimeLabel().equals("20s") && copy.getDisplayLines().stream()
                        .anyMatch(line -> line.getString().endsWith(": 20s")), "water treatment time in seconds");
                check(copy.getRecipePowerLabel().equals("50kHE/s") && copy.getDisplayLines().stream()
                        .anyMatch(line -> line.getString().endsWith(": 50kHE/s")), "water treatment power per second");
                check(copy.getItemInputs().size() == 1 && copy.getItemInputs().get(0).test(filter)
                        && copy.getItemInputs().get(0).count() == 1 && copy.getItemOutputEntries().isEmpty(),
                        "one worn filter is valid");
                check(copy.getFluidInputs().equals(List.of(new HbmFluidStack(HbmFluids.WATER, 8000)))
                        && copy.getFluidOutputs().equals(List.of(new HbmFluidStack(HbmFluids.BRINE, 200),
                                new HbmFluidStack(HbmFluids.ULTRAPURE_WATER, 7800))), "water balance");
            }
        } finally {
            buffer.release();
        }
        withMachine(helper, machine -> {
            var port = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElseThrow(AssertionError::new);
            check(port.insertItem(0, filter.copy(), false).isEmpty(), "install worn filter");
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WaterFixture"));
            var menu = new SemiconductorMachineMenu(0, player.getInventory(), machine);
            var water = machine.getAllTanks().get(0);
            var brine = machine.getAllTanks().get(1);
            var pure = machine.getAllTanks().get(2);
            water.setFill(16000);
            machine.setPower(2_000_000);
            step(level, machine, 1);
            machine.tick();
            check(machine.getPower() == 1_997_500 && machine.getRecipeProgress() == 1.0 / 400,
                    "one charge per tick even if called twice");
            var client = new SemiconductorMachineBlockEntity(machine.getBlockPos(), machine.getBlockState());
            client.handleClientSyncTag(machine.getClientSyncTag());
            check(machine.workingSound() == SemiconductorSound.FILTRATION && client.workingSound() == SemiconductorSound.FILTRATION,
                    "hum follows real progress and duplicate ticks do not cut it off");
            check(machine.hasRecipeCycle() && machine.isRecipeSlotLocked(0) && !machine.isRecipeSlotLocked(1)
                    && client.hasRecipeCycle() && client.isRecipeSlotLocked(0), "filter-only lock reaches client");
            check(!menu.getSlot(0).mayPickup(player) && menu.quickMoveStack(player, 0).isEmpty()
                    && port.extractItem(0, 1, false).isEmpty() && machine.inventory().extractItem(0, 1, false).isEmpty(),
                    "GUI and automation cannot pull an active filter");
            step(level, machine, 398);
            check(water.getFill() == 16000 && brine.isEmpty() && pure.isEmpty()
                    && ItemStack.matches(port.getStackInSlot(0), filter), "tick 399 retains all fluids and filter");
            step(level, machine, 1);
            filter.setDamageValue(1199);
            check(!machine.hasRecipeCycle() && machine.getPower() == 1_000_000 && water.getFill() == 8000
                    && brine.getFill() == 200 && pure.getFill() == 7800
                    && ItemStack.matches(port.getStackInSlot(0), filter), "first batch wears once and preserves metadata");
            check(machine.workingSound() == SemiconductorSound.FILTRATION, "uninterrupted hum between paid batches");
            step(level, machine, 400);
            client.handleClientSyncTag(machine.getClientSyncTag());
            check(!client.hasRecipeCycle() && !client.isRecipeSlotLocked(0) && machine.getRecipeProgress() == 0
                    && port.getStackInSlot(0).isEmpty() && machine.getPower() == 0 && water.isEmpty()
                    && brine.getFill() == 400 && pure.getFill() == 15600, "last use finishes before filter expires");
            step(level, machine, 1);
            client.handleClientSyncTag(machine.getClientSyncTag());
            check(client.workingSound() == SemiconductorSound.SILENT, "stationary water machine stops the hum");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ultrapure_water", timeoutTicks = 200)
    public static void ultrapureWaterPausesAndResumesAcrossReload(GameTestHelper helper) {
        var level = helper.getLevel();
        withMachine(helper, machine -> {
            var water = machine.getAllTanks().get(0);
            var brine = machine.getAllTanks().get(1);
            var pure = machine.getAllTanks().get(2);
            machine.setPower(500_000);
            water.setFill(8000);
            step(level, machine, 1);
            machine.inventory().setStackInSlot(0, new ItemStack(ModItems.ULTRAPURE_WATER_FILTER.get()));
            water.setFill(7999);
            step(level, machine, 1);
            water.setFill(8000);
            for (var output : machine.getSendingTanks()) {
                output.setFill(output.getMaxFill());
                step(level, machine, 1);
                output.setFill(0);
            }
            check(!machine.hasRecipeCycle() && machine.getPower() == 500_000 && water.getFill() == 8000,
                    "missing inputs and blocked outputs prevent startup");
            step(level, machine, 200);
            var manager = level.getRecipeManager();
            var original = List.copyOf(manager.getRecipes());
            try {
                manager.replaceRecipes(List.of());
                machine.load(machine.saveWithoutMetadata());
                check(machine.workingSound() == SemiconductorSound.SILENT, "loaded progress alone cannot start sound");
                step(level, machine, 3);
                check(machine.workingSound() == SemiconductorSound.SILENT && !machine.getClientSyncTag().getBoolean("Filtering"),
                        "no power silences a locked filter");
                check(machine.getRecipeProgress() == .5 && machine.isRecipeSlotLocked(0) && machine.getPower() == 0,
                        "power loss retains the saved batch and lock");
                machine.setPower(1_000_000);
                pure.setFill(pure.getMaxFill());
                step(level, machine, 3);
                check(machine.workingSound() == SemiconductorSound.SILENT, "blocked filtration stays silent");
                check(machine.getRecipeProgress() == .5 && machine.getPower() == 1_000_000 && water.getFill() == 8000
                        && brine.isEmpty() && machine.inventory().getStackInSlot(0).getDamageValue() == 0,
                        "blocked output pauses without partial payments");
                pure.setFill(0);
                step(level, machine, 1);
                check(machine.workingSound() == SemiconductorSound.FILTRATION, "resumed filtering starts the hum");
                step(level, machine, 199);
                check(!machine.hasRecipeCycle() && water.isEmpty() && brine.getFill() == 200 && pure.getFill() == 7800
                        && machine.getPower() == 500_000 && machine.inventory().getStackInSlot(0).getDamageValue() == 1,
                        "saved batch completes exactly once");
                water.setFill(8000);
                step(level, machine, 21);
                check(!machine.hasRecipeCycle() && machine.getPower() == 500_000, "removed recipe cannot restart");
            } finally {
                manager.replaceRecipes(original);
            }
        });
    }

    private static void withMachine(GameTestHelper helper, Consumer<SemiconductorMachineBlockEntity> action) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(88, 150, 88));
        var state = ModBlocks.ULTRAPURE_WATER_MACHINE.get().defaultBlockState();
        check(!state.is(CleanroomEnvironment.READERS), "water treatment is independent of the cleanroom");
        long before = level.getGameTime();
        try {
            level.getChunkAt(pos);
            level.setBlock(pos, state, 2);
            action.accept((SemiconductorMachineBlockEntity) level.getBlockEntity(pos));
        } finally {
            ((ServerLevelData) level.getLevelData()).setGameTime(before);
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static void step(ServerLevel level, SemiconductorMachineBlockEntity machine, int count) {
        for (int tick = 0; tick < count; tick++) {
            CleanroomAsyncTestSupport.advance(level, 1);
            machine.tick();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private UltrapureWaterGameTests() { }
}
