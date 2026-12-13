package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.ElectricPressBlockEntity;
import com.hbm.ntm.blockentity.ElectrolyserBlockEntity;
import com.hbm.ntm.blockentity.ExposureChamberBlockEntity;
import com.hbm.ntm.blockentity.SolderingStationBlockEntity;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.SolderingStationRecipe;
import com.hbm.ntm.registry.ModBlocks;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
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
