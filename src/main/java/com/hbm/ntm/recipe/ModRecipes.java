package com.hbm.ntm.recipe;

import com.hbm.ntm.HbmNtm;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, HbmNtm.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, HbmNtm.MOD_ID);

    public static final RegistryObject<RecipeSerializer<FluidDuctIdentifierRecipe>> FLUID_DUCT_IDENTIFIER =
            SERIALIZERS.register("fluid_duct_identifier",
                    () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                            FluidDuctIdentifierRecipe::new));
    public static final RegistryObject<RecipeSerializer<RBMKFuelDisassemblyRecipe>> RBMK_FUEL_DISASSEMBLY =
            SERIALIZERS.register("rbmk_fuel_disassembly",
                    () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                            RBMKFuelDisassemblyRecipe::new));
    public static final RegistryObject<RecipeSerializer<GrenadeCraftingRecipe>> GRENADE_CRAFTING =
            SERIALIZERS.register("grenade_crafting", GrenadeCraftingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<CargoShellCraftingRecipe>> CARGO_SHELL_CRAFTING =
            SERIALIZERS.register("cargo_shell_crafting",
                    () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                            CargoShellCraftingRecipe::new));
    public static final RegistryObject<RecipeSerializer<ScrapsSplitRecipe>> SCRAPS_SPLIT =
            SERIALIZERS.register("scraps_split",
                    () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                            ScrapsSplitRecipe::new));
    public static final RegistryObject<RecipeSerializer<TagOutputShapelessRecipe>> TAG_OUTPUT_SHAPELESS =
            SERIALIZERS.register("tag_output_shapeless", TagOutputShapelessRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<ContainerUpgradeCraftingRecipe>> CONTAINER_UPGRADE_CRAFTING =
            SERIALIZERS.register("container_upgrade_crafting", ContainerUpgradeCraftingRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<LegacyNbtShapedRecipe>> LEGACY_NBT_SHAPED =
            SERIALIZERS.register("shaped_nbt", LegacyNbtShapedRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<LegacyNbtShapelessRecipe>> LEGACY_NBT_SHAPELESS =
            SERIALIZERS.register("shapeless_nbt", LegacyNbtShapelessRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<CrucibleRechargeRecipe>> CRUCIBLE_RECHARGE =
            SERIALIZERS.register("crucible_recharge", CrucibleRechargeRecipe.Serializer::new);
    public static final RegistryObject<RecipeSerializer<HotSmeltingRecipe>> HOT_SMELTING =
            SERIALIZERS.register("hot_smelting", HotSmeltingRecipe.Serializer::new);
    public static final RecipeHolder<PressRecipe> PRESS = register("press", PressRecipe.Serializer::new);
    public static final RecipeHolder<GenericMachineRecipe> EUV_LITHOGRAPHY =
            register("euv_lithography", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.EUV_LITHOGRAPHY));
    public static final RecipeHolder<GenericMachineRecipe> CHEMICAL_PLANT =
            register("chemical_plant", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.CHEMICAL_PLANT));
    public static final RecipeHolder<GenericMachineRecipe> ASSEMBLY_MACHINE =
            register("assembly_machine", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ASSEMBLY_MACHINE));
    public static final RecipeHolder<GenericMachineRecipe> PUREX =
            register("purex", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PUREX));
    public static final RecipeHolder<GenericMachineRecipe> PRECASS =
            register("precass", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PRECASS));
    public static final RecipeHolder<GenericMachineRecipe> ARC_WELDER =
            register("arc_welder", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ARC_WELDER));
    public static final RecipeHolder<GenericMachineRecipe> ARC_FURNACE =
            register("arc_furnace", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ARC_FURNACE));
    public static final RecipeHolder<GenericMachineRecipe> FUSION_REACTOR =
            register("fusion_reactor", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.FUSION_REACTOR));
    public static final RecipeHolder<GenericMachineRecipe> PLASMA_FORGE =
            register("plasma_forge", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PLASMA_FORGE));
    public static final RecipeHolder<GenericMachineRecipe> SILICON_CRYSTAL_GROWER =
            register("silicon_crystal_grower", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.SILICON_CRYSTAL_GROWER));
    public static final RecipeHolder<GenericMachineRecipe> WAFER_SAW =
            register("wafer_saw", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.WAFER_SAW));
    public static final RecipeHolder<GenericMachineRecipe> WAFER_DICER =
            register("wafer_dicer", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.WAFER_DICER));
    public static final RecipeHolder<GenericMachineRecipe> ULTRAPURE_WATER_MACHINE =
            register("ultrapure_water_machine", () -> new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ULTRAPURE_WATER_MACHINE));
    public static final RecipeHolder<LiquefactionRecipe> LIQUEFACTION = register("liquefaction", LiquefactionRecipe.Serializer::new);
    public static final RecipeHolder<CompressorRecipe> COMPRESSOR =
            register("compressor", CompressorRecipe.Serializer::new);
    public static final RecipeHolder<ElectrolyserFluidRecipe> ELECTROLYZER_FLUID =
            register("electrolyzer_fluid", ElectrolyserFluidRecipe.Serializer::new);
    public static final RecipeHolder<ElectrolyserMetalRecipe> ELECTROLYZER_METAL =
            register("electrolyzer_metal", ElectrolyserMetalRecipe.Serializer::new);
    public static final RecipeHolder<CrucibleRecipe> CRUCIBLE =
            register("crucible", CrucibleRecipe.Serializer::new);
    public static final RecipeHolder<CrucibleSmeltingRecipe> CRUCIBLE_SMELTING =
            register("crucible_smelting", CrucibleSmeltingRecipe.Serializer::new);
    public static final RecipeHolder<RotaryFurnaceRecipe> ROTARY_FURNACE =
            register("rotary_furnace", RotaryFurnaceRecipe.Serializer::new);
    public static final RecipeHolder<PyroOvenRecipe> PYRO_OVEN = register("pyro_oven", PyroOvenRecipe.Serializer::new);
    public static final RecipeHolder<OilProcessingRecipe> REFINERY =
            register("refinery", () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.REFINERY));
    public static final RecipeHolder<OilProcessingRecipe> CATALYTIC_CRACKER =
            register("catalytic_cracker",
                    () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.CATALYTIC_CRACKER));
    public static final RecipeHolder<OilProcessingRecipe> CATALYTIC_REFORMER =
            register("catalytic_reformer",
                    () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.CATALYTIC_REFORMER));
    public static final RecipeHolder<OilProcessingRecipe> VACUUM_DISTILL =
            register("vacuum_distill",
                    () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.VACUUM_DISTILL));
    public static final RecipeHolder<OilProcessingRecipe> FRACTION_TOWER =
            register("fraction_tower",
                    () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.FRACTION_TOWER));
    public static final RecipeHolder<OilProcessingRecipe> HYDROTREATER =
            register("hydrotreater", () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.HYDROTREATER));
    public static final RecipeHolder<OilProcessingRecipe> SOLIDIFIER =
            register("solidifier", () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.SOLIDIFIER));
    public static final RecipeHolder<OilProcessingRecipe> COKER =
            register("coker", () -> new OilProcessingRecipe.Serializer(OilProcessingRecipe.Machine.COKER));
    public static final RecipeHolder<CombinationOvenRecipe> COMBINATION_OVEN =
            register("combination_oven", CombinationOvenRecipe.Serializer::new);
    public static final RecipeHolder<BlastFurnaceRecipe> BLAST_FURNACE =
            register("blast_furnace", BlastFurnaceRecipe.Serializer::new);
    public static final RecipeHolder<MixerRecipe> MIXER =
            register("mixer", MixerRecipe.Serializer::new);
    public static final RecipeHolder<ItemProcessingRecipe> SHREDDER =
            register("shredder", () -> new ItemProcessingRecipe.Serializer(ItemProcessingRecipe.Machine.SHREDDER));
    public static final RecipeHolder<ItemProcessingRecipe> CENTRIFUGE =
            register("centrifuge", () -> new ItemProcessingRecipe.Serializer(ItemProcessingRecipe.Machine.CENTRIFUGE));
    public static final RecipeHolder<ItemProcessingRecipe> CRYSTALLIZER =
            register("crystallizer", () -> new ItemProcessingRecipe.Serializer(ItemProcessingRecipe.Machine.CRYSTALLIZER));
    public static final RecipeHolder<GasCentRecipe> GAS_CENT =
            register("gas_cent", GasCentRecipe.Serializer::new);
    public static final RecipeHolder<AmmoPressRecipe> AMMO_PRESS =
            register("ammo_press", AmmoPressRecipe.Serializer::new);
    public static final RecipeHolder<OutgasserRecipe> OUTGASSER =
            register("outgasser", OutgasserRecipe.Serializer::new);
    public static final RecipeHolder<FusionFluidBreederRecipe> FUSION_FLUID_BREEDER =
            register("fusion_fluid_breeder", FusionFluidBreederRecipe.Serializer::new);
    public static final RecipeHolder<BreedingReactorRecipe> BREEDING_REACTOR =
            register("breeding_reactor", BreedingReactorRecipe.Serializer::new);
    public static final RecipeHolder<FuelPoolRecipe> FUEL_POOL =
            register("fuel_pool", FuelPoolRecipe.Serializer::new);
    public static final RecipeHolder<ZirnoxRecipe> ZIRNOX =
            register("zirnox_reactor", ZirnoxRecipe.Serializer::new);
    public static final RecipeHolder<TungstenCrateRecipe> TUNGSTEN_CRATE =
            register("tungsten_crate", TungstenCrateRecipe.Serializer::new);
    public static final RecipeHolder<BlackHoleCompressorRecipe> BLACK_HOLE_COMPRESSOR =
            register("black_hole_compressor", BlackHoleCompressorRecipe.Serializer::new);
    public static final RecipeHolder<ExposureChamberRecipe> EXPOSURE_CHAMBER =
            register("exposure_chamber", ExposureChamberRecipe.Serializer::new);
    public static final RecipeHolder<RadGenRecipe> RADGEN =
            register("radgen", RadGenRecipe.Serializer::new);
    public static final RecipeHolder<RadiolysisRecipe> RADIOLYSIS =
            register("radiolysis", RadiolysisRecipe.Serializer::new);
    public static final RecipeHolder<CyclotronRecipe> CYCLOTRON =
            register("cyclotron", CyclotronRecipe.Serializer::new);
    public static final RecipeHolder<ParticleAcceleratorRecipe> PARTICLE_ACCELERATOR =
            register("particle_accelerator", ParticleAcceleratorRecipe.Serializer::new);
    public static final RecipeHolder<SilexRecipe> SILEX =
            register("silex", SilexRecipe.Serializer::new);
    public static final RecipeHolder<SawmillRecipe> SAWMILL =
            register("sawmill", SawmillRecipe.Serializer::new);
    public static final RecipeHolder<SolderingStationRecipe> SOLDERING_STATION =
            register("soldering_station", SolderingStationRecipe.Serializer::new);
    public static final RecipeHolder<AnnihilatorRecipe> ANNIHILATOR =
            register("annihilator", AnnihilatorRecipe.Serializer::new);
    public static final RecipeHolder<AnvilConstructionRecipe> ANVIL_CONSTRUCTION =
            register("anvil_construction", AnvilConstructionRecipe.Serializer::new);
    public static final RecipeHolder<AnvilSmithingRecipe> ANVIL_SMITHING =
            register("anvil_smithing", AnvilSmithingRecipe.Serializer::new);
    public static final RecipeHolder<LemegetonRecipe> LEMEGETON =
            register("lemegeton", LemegetonRecipe.Serializer::new);
    public static final RecipeHolder<PedestalRecipe> PEDESTAL =
            register("pedestal", PedestalRecipe.Serializer::new);

    public static void register(IEventBus modBus) {
        RECIPE_TYPES.register(modBus);
        SERIALIZERS.register(modBus);
    }

    private static <T extends Recipe<Container>> RecipeHolder<T> register(String name, java.util.function.Supplier<RecipeSerializer<T>> serializer) {
        RegistryObject<RecipeType<T>> type = RECIPE_TYPES.register(name, () -> new RecipeType<T>() {
            @Override
            public String toString() {
                return HbmNtm.MOD_ID + ":" + name;
            }
        });
        RegistryObject<RecipeSerializer<T>> recipeSerializer = SERIALIZERS.register(name, serializer);
        return new RecipeHolder<>(type, recipeSerializer);
    }

    public record RecipeHolder<T extends Recipe<?>>(RegistryObject<RecipeType<T>> type,
                                                    RegistryObject<RecipeSerializer<T>> serializer) {
    }

    private ModRecipes() {
    }
}
