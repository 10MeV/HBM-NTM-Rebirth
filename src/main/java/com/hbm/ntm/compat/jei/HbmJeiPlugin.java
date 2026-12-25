package com.hbm.ntm.compat.jei;

import com.hbm.ntm.recipe.RecipeDisplayStacks;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.ClientPanelData;
import com.hbm.ntm.client.ClientPanelDataListener;
import com.hbm.ntm.itempool.HbmItemPoolDisplaySync;
import com.hbm.ntm.block.ParticleAcceleratorBlock;
import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.OreSlopperBlockEntity;
import com.hbm.ntm.config.RtgConfig;
import com.hbm.ntm.energy.HbmBatteryItem;
import com.hbm.ntm.fluid.HbmFluidCompressorRecipes;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.item.CrashedBombBlockItem;
import com.hbm.ntm.item.DepletedFuelItem;
import com.hbm.ntm.item.DroneItem;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.FoundryScrapsItem;
import com.hbm.ntm.item.BedrockOreFragmentItem;
import com.hbm.ntm.item.BedrockOreItem;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.item.FluidDuctVariantBlockItem;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.FluidPipeBlockItem;
import com.hbm.ntm.item.HbmFluidContainerItem;
import com.hbm.ntm.item.ICFPelletItem;
import com.hbm.ntm.item.ItemBlueprints;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.item.LegacyStateMultiblockBlockItem;
import com.hbm.ntm.item.LegacyTemFlakesItem;
import com.hbm.ntm.item.MarshmallowItem;
import com.hbm.ntm.item.Mk2PileDeviceBlockItem;
import com.hbm.ntm.item.NuclearWasteItem;
import com.hbm.ntm.item.RBMKFuelRodItem;
import com.hbm.ntm.item.RBMKPelletItem;
import com.hbm.ntm.item.SirenCassetteItem;
import com.hbm.ntm.item.TrinketBlockItem;
import com.hbm.ntm.item.UniversalGrenadeItem;
import com.hbm.ntm.recipe.GrenadeCraftingRecipe;
import com.hbm.ntm.recipe.AmmoPressRecipe;
import com.hbm.ntm.recipe.AnvilConstructionRecipe;
import com.hbm.ntm.recipe.AnvilSmithingRecipe;
import com.hbm.ntm.recipe.BlastFurnaceRecipe;
import com.hbm.ntm.recipe.BoilerRecipeRuntime;
import com.hbm.ntm.recipe.CombinationOvenRecipe;
import com.hbm.ntm.recipe.BreedingReactorRecipeRuntime;
import com.hbm.ntm.recipe.DeuteriumTowerRecipeRuntime;
import com.hbm.ntm.recipe.ElectrolyserRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ICFPelletRecipeRuntime;
import com.hbm.ntm.recipe.LegacyBlueprintPools;
import com.hbm.ntm.recipe.LiquefactionRecipe;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.CrucibleRecipeRuntime;
import com.hbm.ntm.recipe.CrucibleSmeltingRecipeRuntime;
import com.hbm.ntm.recipe.CyclotronRecipeRuntime;
import com.hbm.ntm.recipe.BlackHoleCompressorRecipe;
import com.hbm.ntm.recipe.ExposureChamberRecipe;
import com.hbm.ntm.recipe.FusionFluidBreederRecipe;
import com.hbm.ntm.recipe.FuelPoolRecipes;
import com.hbm.ntm.recipe.MixerRecipe;
import com.hbm.ntm.recipe.OreSlopperRecipeRuntime;
import com.hbm.ntm.recipe.OutgasserRecipe;
import com.hbm.ntm.recipe.ParticleAcceleratorRecipe;
import com.hbm.ntm.recipe.PWRFuelRuntime;
import com.hbm.ntm.recipe.RadiolysisRecipes;
import com.hbm.ntm.recipe.RadGenRecipe;
import com.hbm.ntm.recipe.RadGenRecipeRuntime;
import com.hbm.ntm.recipe.ResearchReactorFuelRuntime;
import com.hbm.ntm.recipe.RotaryFurnaceRecipeRuntime;
import com.hbm.ntm.recipe.SilexRecipeRuntime;
import com.hbm.ntm.recipe.SolderingStationRecipe;
import com.hbm.ntm.recipe.RtgRecipeRuntime;
import com.hbm.ntm.recipe.TurbofanRecipeRuntime;
import com.hbm.ntm.recipe.TurbineGasRecipeRuntime;
import com.hbm.ntm.recipe.WatzFuelRuntime;
import com.hbm.ntm.recipe.WoodBurnerRecipeRuntime;
import com.hbm.ntm.recipe.ZirnoxFuelRuntime;
import com.hbm.ntm.recipe.PressRecipe;
import com.hbm.ntm.recipe.PyroOvenRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModMenuTypes;
import com.hbm.ntm.menu.AmmoPressMenu;
import com.hbm.ntm.menu.AnnihilatorMenu;
import com.hbm.ntm.menu.AnvilMenu;
import com.hbm.ntm.menu.ArcFurnaceMenu;
import com.hbm.ntm.menu.ArcWelderMenu;
import com.hbm.ntm.menu.AssemblyMachineMenu;
import com.hbm.ntm.menu.BasicMachineMenu;
import com.hbm.ntm.menu.BlastFurnaceMenu;
import com.hbm.ntm.menu.BreedingReactorMenu;
import com.hbm.ntm.menu.ChemicalPlantMenu;
import com.hbm.ntm.menu.CombinationOvenMenu;
import com.hbm.ntm.menu.CrucibleMenu;
import com.hbm.ntm.menu.CyclotronMenu;
import com.hbm.ntm.menu.ElectricPressMenu;
import com.hbm.ntm.menu.ElectrolyserMenu;
import com.hbm.ntm.menu.BlackHoleCompressorMenu;
import com.hbm.ntm.menu.EuvLithographyMenu;
import com.hbm.ntm.menu.ExposureChamberMenu;
import com.hbm.ntm.menu.FusionPlasmaForgeMenu;
import com.hbm.ntm.menu.MixerMenu;
import com.hbm.ntm.menu.OreSlopperMenu;
import com.hbm.ntm.menu.LiquefactorMenu;
import com.hbm.ntm.menu.PrecassMenu;
import com.hbm.ntm.menu.ParticleAcceleratorMenu;
import com.hbm.ntm.menu.ProcessingMachineMenu;
import com.hbm.ntm.menu.PurexMenu;
import com.hbm.ntm.menu.PyroOvenMenu;
import com.hbm.ntm.menu.RBMKOutgasserMenu;
import com.hbm.ntm.menu.RadGenMenu;
import com.hbm.ntm.menu.RecipeTransferMenu;
import com.hbm.ntm.menu.ResearchReactorMenu;
import com.hbm.ntm.menu.RotaryFurnaceMenu;
import com.hbm.ntm.menu.RtgMenu;
import com.hbm.ntm.menu.SemiconductorMachineMenu;
import com.hbm.ntm.menu.ShredderMenu;
import com.hbm.ntm.menu.SilexMenu;
import com.hbm.ntm.menu.SolderingStationMenu;
import com.hbm.ntm.menu.PWRMenu;
import com.hbm.ntm.menu.WasteDrumMenu;
import com.hbm.ntm.menu.WatzReactorMenu;
import com.hbm.ntm.menu.WoodBurnerMenu;
import com.hbm.ntm.menu.ZirnoxReactorMenu;
import com.hbm.ntm.satellite.ISatelliteChip;
import com.hbm.ntm.satellite.SatelliteChipItem;
import com.hbm.ntm.satellite.SatelliteItem;
import com.hbm.ntm.satellite.SoyuzRocketItem;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.registries.RegistryObject;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@JeiPlugin
public final class HbmJeiPlugin implements IModPlugin {
    public static final RecipeType<GenericMachineRecipe> ASSEMBLY_MACHINE =
            RecipeType.create(HbmNtm.MOD_ID, "assembly_machine", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> CHEMICAL_PLANT =
            RecipeType.create(HbmNtm.MOD_ID, "chemical_plant", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> PUREX =
            RecipeType.create(HbmNtm.MOD_ID, "purex", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> PRECASS =
            RecipeType.create(HbmNtm.MOD_ID, "precass", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> SILICON_CRYSTAL_GROWER =
            RecipeType.create(HbmNtm.MOD_ID, "silicon_crystal_grower", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> WAFER_SAW =
            RecipeType.create(HbmNtm.MOD_ID, "wafer_saw", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> EUV_LITHOGRAPHY =
            RecipeType.create(HbmNtm.MOD_ID, "euv_lithography", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> WAFER_DICER =
            RecipeType.create(HbmNtm.MOD_ID, "wafer_dicer", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> ULTRAPURE_WATER_MACHINE =
            RecipeType.create(HbmNtm.MOD_ID, "ultrapure_water_machine", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> ARC_WELDER =
            RecipeType.create(HbmNtm.MOD_ID, "arc_welder", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> ARC_FURNACE =
            RecipeType.create(HbmNtm.MOD_ID, "arc_furnace", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> ARC_FURNACE_FLUID =
            RecipeType.create(HbmNtm.MOD_ID, "arc_furnace_fluid", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> PLASMA_FORGE =
            RecipeType.create(HbmNtm.MOD_ID, "plasma_forge", GenericMachineRecipe.class);
    public static final RecipeType<GenericMachineRecipe> FUSION_REACTOR =
            RecipeType.create(HbmNtm.MOD_ID, "fusion_reactor", GenericMachineRecipe.class);
    public static final RecipeType<FusionFluidBreederRecipe> FUSION_FLUID_BREEDER =
            RecipeType.create(HbmNtm.MOD_ID, "fusion_fluid_breeder", FusionFluidBreederRecipe.class);
    public static final RecipeType<PressRecipe> PRESS =
            RecipeType.create(HbmNtm.MOD_ID, "press", PressRecipe.class);
    public static final RecipeType<HbmOilRecipe> REFINERY =
            RecipeType.create(HbmNtm.MOD_ID, "refinery", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> CATALYTIC_CRACKER =
            RecipeType.create(HbmNtm.MOD_ID, "catalytic_cracker", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> CATALYTIC_REFORMER =
            RecipeType.create(HbmNtm.MOD_ID, "catalytic_reformer", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> VACUUM_DISTILL =
            RecipeType.create(HbmNtm.MOD_ID, "vacuum_distill", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> FRACTION_TOWER =
            RecipeType.create(HbmNtm.MOD_ID, "fraction_tower", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> HYDROTREATER =
            RecipeType.create(HbmNtm.MOD_ID, "hydrotreater", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> COKER =
            RecipeType.create(HbmNtm.MOD_ID, "coker", HbmOilRecipe.class);
    public static final RecipeType<HbmOilRecipe> SOLIDIFIER =
            RecipeType.create(HbmNtm.MOD_ID, "solidifier", HbmOilRecipe.class);
    public static final RecipeType<LiquefactionRecipe> LIQUEFACTION =
            RecipeType.create(HbmNtm.MOD_ID, "liquefaction", LiquefactionRecipe.class);
    public static final RecipeType<HbmFluidCompressorRecipes.RecipeEntry> COMPRESSOR =
            RecipeType.create(HbmNtm.MOD_ID, "compressor", HbmFluidCompressorRecipes.RecipeEntry.class);
    public static final RecipeType<PyroOvenRecipe> PYRO_OVEN =
            RecipeType.create(HbmNtm.MOD_ID, "pyro_oven", PyroOvenRecipe.class);
    public static final RecipeType<CombinationOvenRecipe> COMBINATION_OVEN =
            RecipeType.create(HbmNtm.MOD_ID, "combination_oven", CombinationOvenRecipe.class);
    public static final RecipeType<BlastFurnaceRecipe> BLAST_FURNACE =
            RecipeType.create(HbmNtm.MOD_ID, "blast_furnace", BlastFurnaceRecipe.class);
    public static final RecipeType<MixerRecipe> MIXER =
            RecipeType.create(HbmNtm.MOD_ID, "mixer", MixerRecipe.class);
    public static final RecipeType<AmmoPressRecipe> AMMO_PRESS =
            RecipeType.create(HbmNtm.MOD_ID, "ammo_press", AmmoPressRecipe.class);
    public static final RecipeType<ItemProcessingRecipe> SHREDDER =
            RecipeType.create(HbmNtm.MOD_ID, "shredder", ItemProcessingRecipe.class);
    public static final RecipeType<ItemProcessingRecipe> CENTRIFUGE =
            RecipeType.create(HbmNtm.MOD_ID, "centrifuge", ItemProcessingRecipe.class);
    public static final RecipeType<ItemProcessingRecipe> CRYSTALLIZER =
            RecipeType.create(HbmNtm.MOD_ID, "crystallizer", ItemProcessingRecipe.class);
    public static final RecipeType<GasCentJeiRecipe> GAS_CENT =
            RecipeType.create(HbmNtm.MOD_ID, "gas_cent", GasCentJeiRecipe.class);
    public static final RecipeType<SawmillJeiRecipe> SAWMILL =
            RecipeType.create(HbmNtm.MOD_ID, "sawmill", SawmillJeiRecipe.class);
    public static final RecipeType<CyclotronRecipeRuntime.DisplayRecipe> CYCLOTRON =
            RecipeType.create(HbmNtm.MOD_ID, "cyclotron", CyclotronRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<ParticleAcceleratorRecipe> PARTICLE_ACCELERATOR =
            RecipeType.create(HbmNtm.MOD_ID, "particle_accelerator", ParticleAcceleratorRecipe.class);
    public static final RecipeType<BlackHoleCompressorRecipe> BLACK_HOLE_COMPRESSOR =
            RecipeType.create(HbmNtm.MOD_ID, "black_hole_compressor", BlackHoleCompressorRecipe.class);
    public static final RecipeType<ExposureChamberRecipe> EXPOSURE_CHAMBER =
            RecipeType.create(HbmNtm.MOD_ID, "exposure_chamber", ExposureChamberRecipe.class);
    public static final RecipeType<SolderingStationRecipe> SOLDERING_STATION =
            RecipeType.create(HbmNtm.MOD_ID, "soldering_station", SolderingStationRecipe.class);
    public static final RecipeType<AnnihilatorRecipeCategory.DisplayRecipe> ANNIHILATOR =
            RecipeType.create(HbmNtm.MOD_ID, "annihilator", AnnihilatorRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<AnvilConstructionRecipe> ANVIL_CONSTRUCTION =
            RecipeType.create(HbmNtm.MOD_ID, "anvil_construction", AnvilConstructionRecipe.class);
    public static final RecipeType<AnvilSmithingRecipe> ANVIL_SMITHING =
            RecipeType.create(HbmNtm.MOD_ID, "anvil_smithing", AnvilSmithingRecipe.class);
    public static final RecipeType<SilexRecipeRuntime.DisplayRecipe> SILEX =
            RecipeType.create(HbmNtm.MOD_ID, "silex", SilexRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<RotaryFurnaceRecipeRuntime.Recipe> ROTARY_FURNACE =
            RecipeType.create(HbmNtm.MOD_ID, "rotary_furnace", RotaryFurnaceRecipeRuntime.Recipe.class);
    public static final RecipeType<CrucibleRecipeRuntime.Recipe> CRUCIBLE =
            RecipeType.create(HbmNtm.MOD_ID, "crucible", CrucibleRecipeRuntime.Recipe.class);
    public static final RecipeType<CrucibleSmeltingRecipeRuntime.DisplayRecipe> CRUCIBLE_SMELTING =
            RecipeType.create(HbmNtm.MOD_ID, "crucible_smelting",
                    CrucibleSmeltingRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<CrucibleCastingRecipeCategory.DisplayRecipe> CRUCIBLE_CASTING =
            RecipeType.create(HbmNtm.MOD_ID, "crucible_casting",
                    CrucibleCastingRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<RadiolysisRecipes.DisplayRecipe> RADIOLYSIS =
            RecipeType.create(HbmNtm.MOD_ID, "radiolysis", RadiolysisRecipes.DisplayRecipe.class);
    public static final RecipeType<ElectrolyserRecipeRuntime.DisplayRecipe> ELECTROLYSER_FLUID =
            RecipeType.create(HbmNtm.MOD_ID, "electrolysis_fluid", ElectrolyserRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<ElectrolyserRecipeRuntime.DisplayRecipe> ELECTROLYSER_METAL =
            RecipeType.create(HbmNtm.MOD_ID, "electrolysis_metal", ElectrolyserRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<DeuteriumTowerRecipeRuntime.DisplayRecipe> DEUTERIUM_TOWER =
            RecipeType.create(HbmNtm.MOD_ID, "deuterium_tower", DeuteriumTowerRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<OreSlopperRecipeRuntime.DisplayRecipe> ORE_SLOPPER =
            RecipeType.create(HbmNtm.MOD_ID, "ore_slopper", OreSlopperRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<RadGenRecipe> RADGEN =
            RecipeType.create(HbmNtm.MOD_ID, "radgen", RadGenRecipe.class);
    public static final RecipeType<WoodBurnerRecipeRuntime.DisplayRecipe> WOOD_BURNER =
            RecipeType.create(HbmNtm.MOD_ID, "wood_burner", WoodBurnerRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<TurbofanRecipeRuntime.DisplayRecipe> TURBOFAN =
            RecipeType.create(HbmNtm.MOD_ID, "turbofan", TurbofanRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<TurbineGasRecipeRuntime.DisplayRecipe> TURBINE_GAS =
            RecipeType.create(HbmNtm.MOD_ID, "turbinegas", TurbineGasRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<com.hbm.ntm.blockentity.RtgBlockEntity.FuelSpec> RTG =
            RecipeType.create(HbmNtm.MOD_ID, "rtg", com.hbm.ntm.blockentity.RtgBlockEntity.FuelSpec.class);
    public static final RecipeType<ResearchReactorFuelRuntime.DisplayFuel> RESEARCH_REACTOR =
            RecipeType.create(HbmNtm.MOD_ID, "research_reactor", ResearchReactorFuelRuntime.DisplayFuel.class);
    public static final RecipeType<BreedingReactorRecipeRuntime.DisplayRecipe> BREEDING_REACTOR =
            RecipeType.create(HbmNtm.MOD_ID, "breeding_reactor", BreedingReactorRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<PWRFuelRuntime.DisplayFuel> PWR =
            RecipeType.create(HbmNtm.MOD_ID, "pwr", PWRFuelRuntime.DisplayFuel.class);
    public static final RecipeType<FuelPoolRecipes.DisplayRecipe> FUEL_POOL =
            RecipeType.create(HbmNtm.MOD_ID, "fuel_pool", FuelPoolRecipes.DisplayRecipe.class);
    public static final RecipeType<com.hbm.ntm.recipe.TungstenCrateRecipe> TUNGSTEN_CRATE =
            RecipeType.create(HbmNtm.MOD_ID, "tungsten_crate", com.hbm.ntm.recipe.TungstenCrateRecipe.class);
    public static final RecipeType<ZirnoxFuelRuntime.DisplayRod> ZIRNOX =
            RecipeType.create(HbmNtm.MOD_ID, "zirnox", ZirnoxFuelRuntime.DisplayRod.class);
    public static final RecipeType<WatzFuelRuntime.DisplayPellet> WATZ =
            RecipeType.create(HbmNtm.MOD_ID, "watz", WatzFuelRuntime.DisplayPellet.class);
    public static final RecipeType<ICFPelletRecipeRuntime.DisplayPellet> ICF_PELLET =
            RecipeType.create(HbmNtm.MOD_ID, "icf_pellet", ICFPelletRecipeRuntime.DisplayPellet.class);
    public static final RecipeType<AshpitJeiRecipe> ASHPIT =
            RecipeType.create(HbmNtm.MOD_ID, "ashpit", AshpitJeiRecipe.class);
    public static final RecipeType<BoilerRecipeRuntime.DisplayRecipe> BOILER =
            RecipeType.create(HbmNtm.MOD_ID, "boiler", BoilerRecipeRuntime.DisplayRecipe.class);
    public static final RecipeType<OutgasserRecipe> OUTGASSER =
            RecipeType.create(HbmNtm.MOD_ID, "outgasser", OutgasserRecipe.class);
    public static final RecipeType<RBMKFuelDisassemblyRecipeCategory.DisplayRecipe> RBMK_FUEL_DISASSEMBLY =
            RecipeType.create(HbmNtm.MOD_ID, "rbmk_fuel_disassembly",
                    RBMKFuelDisassemblyRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<RBMKWasteDecayRecipeCategory.DisplayRecipe> RBMK_WASTE_DECAY =
            RecipeType.create(HbmNtm.MOD_ID, "rbmk_waste_decay",
                    RBMKWasteDecayRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<FluidContainerRecipeCategory.DisplayRecipe> FLUID_CONTAINERS =
            RecipeType.create(HbmNtm.MOD_ID, "fluidcons",
                    FluidContainerRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<ToolingRecipeCategory.DisplayRecipe> TOOLING =
            RecipeType.create(HbmNtm.MOD_ID, "ntm_tooling",
                    ToolingRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<ConstructionRecipeCategory.DisplayRecipe> CONSTRUCTION =
            RecipeType.create(HbmNtm.MOD_ID, "ntm_construction",
                    ConstructionRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<GrenadeRecipeCategory.DisplayRecipe> GRENADE =
            RecipeType.create(HbmNtm.MOD_ID, "ntm_grenade",
                    GrenadeRecipeCategory.DisplayRecipe.class);
    public static final RecipeType<SatelliteCargoRecipeCategory.DisplayRecipe> SATELLITE_CARGO =
            RecipeType.create(HbmNtm.MOD_ID, "ntm_satellite", SatelliteCargoRecipeCategory.DisplayRecipe.class);
    private IJeiRuntime runtime;
    private List<SatelliteCargoRecipeCategory.DisplayRecipe> satelliteRecipes = List.of();
    private CompoundTag satelliteSnapshot = new CompoundTag();
    private List<SawmillJeiRecipe> sawmillRecipes = List.of();
    private CompoundTag sawmillSnapshot = new CompoundTag();
    // JEI has no removeRecipes API. Retire only the obsolete snapshot before indexing the new one.
    private final ClientPanelDataListener satelliteListener = (panel, legacyType, data) -> {
        if (HbmItemPoolDisplaySync.PANEL.equals(panel) && runtime != null && !satelliteSnapshot.equals(data)) {
            runtime.getRecipeManager().hideRecipes(SATELLITE_CARGO, satelliteRecipes);
            satelliteSnapshot = data.copy();
            satelliteRecipes = SatelliteCargoRecipeCategory.recipes(data);
            runtime.getRecipeManager().addRecipes(SATELLITE_CARGO, satelliteRecipes);
            HbmNtm.LOGGER.info("JEI refreshed {} server satellite cargo recipes.", satelliteRecipes.size());
        }
        if (HbmItemPoolDisplaySync.SAWMILL_PANEL.equals(panel) && runtime != null && !sawmillSnapshot.equals(data)) {
            runtime.getRecipeManager().hideRecipes(SAWMILL, sawmillRecipes);
            sawmillSnapshot = data.copy();
            sawmillRecipes = SawmillRecipeCategory.recipes(data);
            runtime.getRecipeManager().addRecipes(SAWMILL, sawmillRecipes);
        }
    };

    public HbmJeiPlugin() {
        ClientPanelData.retainAcrossLevels(HbmItemPoolDisplaySync.PANEL);
        ClientPanelData.retainAcrossLevels(HbmItemPoolDisplaySync.SAWMILL_PANEL);
    }
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(HbmNtm.MOD_ID, "jei_plugin");
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        Set<Item> seen = new HashSet<>();
        for (RegistryObject<Item> item : ModItems.ITEMS.getEntries()) {
            registerHbmSubtype(registration, seen, item.get());
        }
        for (RegistryObject<? extends net.minecraft.world.level.block.Block> block : ModBlocks.BLOCKS.getEntries()) {
            registerHbmSubtype(registration, seen, block.get().asItem());
        }
    }

    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        // JEI starts from creative tabs. Also index registered items omitted from those tabs,
        // so recipe and usage lookup never depends on a legacy visibility list.
        registration.addExtraItemStacks(ModItems.ITEMS.getEntries().stream()
                .map(item -> item.get().getDefaultInstance())
                .filter(stack -> !stack.isEmpty())
                .toList());
        registration.addExtraItemStacks(ModBlocks.BLOCKS.getEntries().stream()
                .map(block -> new ItemStack(block.get()))
                .filter(stack -> !stack.isEmpty())
                .toList());
        // Legacy NEI enumerated ItemFluidIcon#getSubItems even though the item
        // had no creative tab. JEI needs that catalogue registered explicitly.
        registration.addExtraItemStacks(HbmFluids.niceOrder().stream()
                .filter(fluid -> fluid != HbmFluids.NONE)
                .map(fluid -> FluidIconItem.make(fluid, 0))
                .toList());
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        ClientPanelData.addConnectionListener(satelliteListener);
        ClientPanelData.get(HbmItemPoolDisplaySync.PANEL).ifPresent(panel ->
                satelliteListener.onClientPanelData(HbmItemPoolDisplaySync.PANEL, 0, panel.data()));
        ClientPanelData.get(HbmItemPoolDisplaySync.SAWMILL_PANEL).ifPresent(panel ->
                satelliteListener.onClientPanelData(HbmItemPoolDisplaySync.SAWMILL_PANEL, 0, panel.data()));
    }

    @Override
    public void onRuntimeUnavailable() {
        ClientPanelData.removeConnectionListener(satelliteListener);
        runtime = null;
        satelliteRecipes = List.of();
        satelliteSnapshot = new CompoundTag();
        sawmillRecipes = List.of();
        sawmillSnapshot = new CompoundTag();
    }

    @Override
    public void registerVanillaCategoryExtensions(mezz.jei.api.registration.IVanillaCategoryExtensionRegistration registration) {
        // JEI's default CraftingRecipe handler lends its input/result stacks to display consumers.
        // More specific handlers isolate only our plain vanilla recipes; custom subclasses retain their extensions.
        var crafting = registration.getCraftingCategory();
        crafting.addCategoryExtension(com.hbm.ntm.recipe.CrucibleRechargeRecipe.class,
                HbmCraftingCategoryExtension::new);
        crafting.addCategoryExtension(net.minecraft.world.item.crafting.ShapedRecipe.class,
                recipe -> recipe.getClass() == net.minecraft.world.item.crafting.ShapedRecipe.class
                        && HbmNtm.MOD_ID.equals(recipe.getId().getNamespace()), HbmCraftingCategoryExtension::new);
        crafting.addCategoryExtension(net.minecraft.world.item.crafting.ShapelessRecipe.class,
                recipe -> recipe.getClass() == net.minecraft.world.item.crafting.ShapelessRecipe.class
                        && HbmNtm.MOD_ID.equals(recipe.getId().getNamespace()), HbmCraftingCategoryExtension::new);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new HbmMachineRecipeCategory(ASSEMBLY_MACHINE, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
                        ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(), guiHelper),
                new HbmMachineRecipeCategory(CHEMICAL_PLANT, GenericMachineRecipe.Machine.CHEMICAL_PLANT,
                        ModBlocks.MACHINE_CHEMICAL_PLANT.get(), guiHelper),
                new HbmMachineRecipeCategory(PUREX, GenericMachineRecipe.Machine.PUREX,
                        ModBlocks.MACHINE_PUREX.get(), guiHelper),
                new HbmMachineRecipeCategory(PRECASS, GenericMachineRecipe.Machine.PRECASS,
                        ModBlocks.MACHINE_PRECASS.get(), guiHelper),
                new HbmMachineRecipeCategory(SILICON_CRYSTAL_GROWER, GenericMachineRecipe.Machine.SILICON_CRYSTAL_GROWER,
                        ModBlocks.SILICON_CRYSTAL_GROWER.get(), guiHelper),
                new HbmMachineRecipeCategory(WAFER_SAW, GenericMachineRecipe.Machine.WAFER_SAW,
                        ModBlocks.WAFER_SAW.get(), guiHelper),
                new HbmMachineRecipeCategory(EUV_LITHOGRAPHY, GenericMachineRecipe.Machine.EUV_LITHOGRAPHY,
                        ModBlocks.EUV_LITHOGRAPHY.get(), guiHelper),
                new HbmMachineRecipeCategory(WAFER_DICER, GenericMachineRecipe.Machine.WAFER_DICER,
                        ModBlocks.WAFER_DICER.get(), guiHelper),
                new HbmMachineRecipeCategory(ULTRAPURE_WATER_MACHINE, GenericMachineRecipe.Machine.ULTRAPURE_WATER_MACHINE,
                        ModBlocks.ULTRAPURE_WATER_MACHINE.get(), guiHelper),
                new HbmMachineRecipeCategory(ARC_WELDER, GenericMachineRecipe.Machine.ARC_WELDER,
                        ModBlocks.MACHINE_ARC_WELDER.get(), guiHelper),
                HbmMachineRecipeCategory.arcFurnaceSolid(ARC_FURNACE,
                        ModBlocks.MACHINE_ARC_FURNACE.get(), guiHelper),
                HbmMachineRecipeCategory.arcFurnaceFluid(ARC_FURNACE_FLUID,
                        ModBlocks.MACHINE_ARC_FURNACE.get(), guiHelper),
                new HbmMachineRecipeCategory(PLASMA_FORGE, GenericMachineRecipe.Machine.PLASMA_FORGE,
                        ModBlocks.FUSION_PLASMA_FORGE.get(), guiHelper),
                new HbmMachineRecipeCategory(FUSION_REACTOR, GenericMachineRecipe.Machine.FUSION_REACTOR,
                        ModBlocks.FUSION_TORUS.get(), guiHelper),
                new FusionFluidBreederRecipeCategory(FUSION_FLUID_BREEDER,
                        ModBlocks.FUSION_BREEDER.get(), guiHelper),
                new PressRecipeCategory(PRESS, ModBlocks.MACHINE_PRESS.get(), guiHelper),
                new HbmOilRecipeCategory(REFINERY,
                        Component.translatable("text.hbm_ntm_rebirth.b4debaf8a83c"),
                        ModBlocks.MACHINE_REFINERY.get(), guiHelper, false),
                new HbmOilRecipeCategory(CATALYTIC_CRACKER,
                        Component.translatable("text.hbm_ntm_rebirth.26cd8a19b9bb"),
                        ModBlocks.MACHINE_CATALYTIC_CRACKER.get(), guiHelper),
                new HbmOilRecipeCategory(CATALYTIC_REFORMER,
                        Component.translatable("text.hbm_ntm_rebirth.0c2308d9bedb"),
                        ModBlocks.MACHINE_CATALYTIC_REFORMER.get(), guiHelper),
                new HbmOilRecipeCategory(VACUUM_DISTILL,
                        Component.translatable("text.hbm_ntm_rebirth.4fc3f19ba375"),
                        ModBlocks.MACHINE_VACUUM_DISTILL.get(), guiHelper),
                new HbmOilRecipeCategory(FRACTION_TOWER,
                        Component.translatable("block.hbm_ntm_rebirth.machine_fraction_tower"),
                        ModBlocks.MACHINE_FRACTION_TOWER.get(), guiHelper),
                new HbmOilRecipeCategory(HYDROTREATER,
                        Component.translatable("text.hbm_ntm_rebirth.00748fce8bb7"),
                        ModBlocks.MACHINE_HYDROTREATER.get(), guiHelper),
                new HbmOilRecipeCategory(COKER,
                        Component.translatable("block.hbm_ntm_rebirth.machine_coker"),
                        ModBlocks.MACHINE_COKER.get(), guiHelper),
                new HbmOilRecipeCategory(SOLIDIFIER,
                        Component.translatable("block.hbm_ntm_rebirth.machine_solidifier"),
                        ModBlocks.MACHINE_SOLIDIFIER.get(), guiHelper),
                new LiquefactionRecipeCategory(LIQUEFACTION, ModBlocks.MACHINE_LIQUEFACTOR.get(), guiHelper),
                new CompressorRecipeCategory(COMPRESSOR, ModBlocks.MACHINE_COMPRESSOR.get(), guiHelper),
                new PyroOvenRecipeCategory(PYRO_OVEN, ModBlocks.MACHINE_PYROOVEN.get(), guiHelper),
                new CombinationOvenRecipeCategory(COMBINATION_OVEN, ModBlocks.FURNACE_COMBINATION.get(), guiHelper),
                new BlastFurnaceRecipeCategory(BLAST_FURNACE, ModBlocks.MACHINE_BLAST_FURNACE.get(), guiHelper),
                new MixerRecipeCategory(MIXER, ModBlocks.MACHINE_MIXER.get(), guiHelper),
                new AmmoPressRecipeCategory(AMMO_PRESS, ModBlocks.MACHINE_AMMO_PRESS.get(), guiHelper),
                new ItemProcessingRecipeCategory(SHREDDER, ItemProcessingRecipe.Machine.SHREDDER,
                        ModBlocks.MACHINE_SHREDDER.get(), guiHelper),
                new ItemProcessingRecipeCategory(CENTRIFUGE, ItemProcessingRecipe.Machine.CENTRIFUGE,
                        ModBlocks.MACHINE_CENTRIFUGE.get(), guiHelper),
                new ItemProcessingRecipeCategory(CRYSTALLIZER, ItemProcessingRecipe.Machine.CRYSTALLIZER,
                        ModBlocks.MACHINE_CRYSTALLIZER.get(), guiHelper),
                new GasCentRecipeCategory(GAS_CENT, ModBlocks.MACHINE_GASCENT.get(), guiHelper),
                new SawmillRecipeCategory(SAWMILL, ModBlocks.MACHINE_SAWMILL.get(), guiHelper),
                new CyclotronRecipeCategory(CYCLOTRON, ModBlocks.MACHINE_CYCLOTRON.get(), guiHelper),
                new ParticleAcceleratorRecipeCategory(PARTICLE_ACCELERATOR, ModBlocks.PA_DETECTOR.get(), guiHelper),
                new BlackHoleCompressorRecipeCategory(BLACK_HOLE_COMPRESSOR,
                        ModBlocks.BLACK_HOLE_COMPRESSOR.get(), guiHelper),
                new ExposureChamberRecipeCategory(EXPOSURE_CHAMBER,
                        ModBlocks.MACHINE_EXPOSURE_CHAMBER.get(), guiHelper),
                new SolderingStationRecipeCategory(SOLDERING_STATION,
                        ModBlocks.MACHINE_SOLDERING_STATION.get(), guiHelper),
                new AnnihilatorRecipeCategory(ANNIHILATOR, ModBlocks.MACHINE_ANNIHILATOR.get(), guiHelper),
                new AnvilConstructionRecipeCategory(ANVIL_CONSTRUCTION, ModBlocks.ANVIL_IRON.get(), guiHelper),
                new AnvilSmithingRecipeCategory(ANVIL_SMITHING, ModBlocks.ANVIL_IRON.get(), guiHelper),
                new SilexRecipeCategory(SILEX, ModBlocks.MACHINE_SILEX.get(), guiHelper),
                new RotaryFurnaceRecipeCategory(ROTARY_FURNACE,
                        ModBlocks.MACHINE_ROTARY_FURNACE.get(), guiHelper),
                new CrucibleRecipeCategory(CRUCIBLE, ModBlocks.MACHINE_CRUCIBLE.get(), guiHelper),
                new CrucibleSmeltingRecipeCategory(CRUCIBLE_SMELTING, ModBlocks.MACHINE_CRUCIBLE.get(),
                        guiHelper),
                new CrucibleCastingRecipeCategory(CRUCIBLE_CASTING, ModBlocks.FOUNDRY_MOLD.get(), guiHelper),
                new RadiolysisRecipeCategory(RADIOLYSIS, ModBlocks.MACHINE_RADIOLYSIS.get(), guiHelper),
                new ElectrolyserRecipeCategory(ELECTROLYSER_FLUID, ElectrolyserRecipeCategory.Mode.FLUID,
                        ModBlocks.MACHINE_ELECTROLYSER.get(), guiHelper),
                new ElectrolyserRecipeCategory(ELECTROLYSER_METAL, ElectrolyserRecipeCategory.Mode.METAL,
                        ModBlocks.MACHINE_ELECTROLYSER.get(), guiHelper),
                new DeuteriumTowerRecipeCategory(DEUTERIUM_TOWER,
                        ModBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get(), guiHelper),
                new OreSlopperRecipeCategory(ORE_SLOPPER, ModBlocks.MACHINE_ORE_SLOPPER.get(), guiHelper),
                new RadGenRecipeCategory(RADGEN, ModBlocks.MACHINE_RADGEN.get(), guiHelper),
                new TurbofanFuelRecipeCategory(TURBOFAN, ModBlocks.MACHINE_TURBOFAN.get(), guiHelper),
                new TurbineGasFuelRecipeCategory(TURBINE_GAS, ModBlocks.MACHINE_TURBINEGAS.get(), guiHelper),
                new ResearchReactorFuelRecipeCategory(RESEARCH_REACTOR, ModBlocks.REACTOR_RESEARCH.get(),
                        guiHelper),
                new BreedingReactorRecipeCategory(BREEDING_REACTOR,
                        ModBlocks.MACHINE_REACTOR_BREEDING.get(), guiHelper),
                new PWRFuelRecipeCategory(PWR, ModBlocks.PWR_CONTROLLER.get(), guiHelper),
                new FuelPoolRecipeCategory(FUEL_POOL, ModBlocks.MACHINE_WASTE_DRUM.get(), guiHelper),
                new TungstenCrateRecipeCategory(TUNGSTEN_CRATE, guiHelper),
                new ZirnoxFuelRecipeCategory(ZIRNOX, ModBlocks.REACTOR_ZIRNOX.get(), guiHelper),
                new WatzFuelRecipeCategory(WATZ, ModBlocks.WATZ.get(), guiHelper),
                new ICFPelletRecipeCategory(ICF_PELLET, ModBlocks.MACHINE_ICF_PRESS.get(), guiHelper),
                new AshpitRecipeCategory(ASHPIT, ModBlocks.MACHINE_ASHPIT.get(), guiHelper),
                new BoilerRecipeCategory(BOILER, ModBlocks.MACHINE_BOILER.get(), guiHelper),
                new OutgasserRecipeCategory(OUTGASSER, ModBlocks.RBMK_OUTGASSER.get(), guiHelper),
                new RBMKFuelDisassemblyRecipeCategory(RBMK_FUEL_DISASSEMBLY,
                        net.minecraft.world.level.block.Blocks.CRAFTING_TABLE, guiHelper),
                new RBMKWasteDecayRecipeCategory(RBMK_WASTE_DECAY,
                        ModBlocks.MACHINE_STORAGE_DRUM.get(), guiHelper),
                new FluidContainerRecipeCategory(FLUID_CONTAINERS,
                        ModItems.FLUID_BARREL_EMPTY.get(), guiHelper),
                new ToolingRecipeCategory(TOOLING, ModItems.BOLTGUN.get(), guiHelper),
                new ConstructionRecipeCategory(CONSTRUCTION, ModItems.BOLTGUN.get(), guiHelper),
                new SatelliteCargoRecipeCategory(SATELLITE_CARGO, guiHelper),
                new GrenadeRecipeCategory(GRENADE,
                        net.minecraft.world.level.block.Blocks.CRAFTING_TABLE, guiHelper));
        if (RtgConfig.doRtgsDecay()) {
            registration.addRecipeCategories(new RtgFuelRecipeCategory(RTG, ModBlocks.MACHINE_RTG_GREY.get(),
                    guiHelper));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        RecipeManager recipeManager = Minecraft.getInstance().level.getRecipeManager();
        satelliteSnapshot = ClientPanelData.get(HbmItemPoolDisplaySync.PANEL)
                .map(ClientPanelData.PanelData::data).orElseGet(CompoundTag::new).copy();
        satelliteRecipes = SatelliteCargoRecipeCategory.recipes(satelliteSnapshot);
        registration.addRecipes(SATELLITE_CARGO, satelliteRecipes);
        registration.addRecipes(ASSEMBLY_MACHINE, sorted(recipeManager.getAllRecipesFor(ModRecipes.ASSEMBLY_MACHINE.type().get())));
        registration.addRecipes(CHEMICAL_PLANT, sorted(recipeManager.getAllRecipesFor(ModRecipes.CHEMICAL_PLANT.type().get())));
        registration.addRecipes(PUREX, sorted(recipeManager.getAllRecipesFor(ModRecipes.PUREX.type().get())));
        registration.addRecipes(PRECASS, sorted(recipeManager.getAllRecipesFor(ModRecipes.PRECASS.type().get())));
        registration.addRecipes(SILICON_CRYSTAL_GROWER, sorted(recipeManager.getAllRecipesFor(ModRecipes.SILICON_CRYSTAL_GROWER.type().get())));
        registration.addRecipes(WAFER_SAW, sorted(recipeManager.getAllRecipesFor(ModRecipes.WAFER_SAW.type().get())));
        registration.addRecipes(EUV_LITHOGRAPHY, sorted(recipeManager.getAllRecipesFor(ModRecipes.EUV_LITHOGRAPHY.type().get())));
        registration.addRecipes(WAFER_DICER, sorted(recipeManager.getAllRecipesFor(ModRecipes.WAFER_DICER.type().get())));
        registration.addRecipes(ULTRAPURE_WATER_MACHINE, sorted(recipeManager.getAllRecipesFor(ModRecipes.ULTRAPURE_WATER_MACHINE.type().get())));
        registration.addRecipes(ARC_WELDER, sorted(recipeManager.getAllRecipesFor(ModRecipes.ARC_WELDER.type().get())));
        List<GenericMachineRecipe> arcFurnaceRecipes = recipeManager.getAllRecipesFor(ModRecipes.ARC_FURNACE.type().get());
        registration.addRecipes(ARC_FURNACE, sortedArcFurnaceSolid(arcFurnaceRecipes));
        registration.addRecipes(ARC_FURNACE_FLUID, sortedArcFurnaceFluid(arcFurnaceRecipes));
        registration.addRecipes(PLASMA_FORGE, sorted(recipeManager.getAllRecipesFor(ModRecipes.PLASMA_FORGE.type().get())));
        registration.addRecipes(FUSION_REACTOR, sorted(recipeManager.getAllRecipesFor(ModRecipes.FUSION_REACTOR.type().get())));
        registration.addRecipes(FUSION_FLUID_BREEDER,
                sortedFusionFluidBreeder(recipeManager.getAllRecipesFor(ModRecipes.FUSION_FLUID_BREEDER.type().get())));
        registration.addRecipes(PRESS, sortedPress(recipeManager.getAllRecipesFor(ModRecipes.PRESS.type().get())));
        registration.addRecipes(REFINERY, HbmOilRecipe.refineryRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(CATALYTIC_CRACKER, HbmOilRecipe.crackingRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(CATALYTIC_REFORMER, HbmOilRecipe.reformingRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(VACUUM_DISTILL, HbmOilRecipe.vacuumRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(FRACTION_TOWER, HbmOilRecipe.fractioningRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(HYDROTREATER, HbmOilRecipe.hydrotreatingRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(COKER, HbmOilRecipe.cokingRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(SOLIDIFIER, HbmOilRecipe.solidificationRecipes(recipeManager).stream().filter(HbmOilRecipe::hasResolvedItems).toList());
        registration.addRecipes(LIQUEFACTION,
                sortedLiquefaction(recipeManager.getAllRecipesFor(ModRecipes.LIQUEFACTION.type().get())));
        registration.addRecipes(COMPRESSOR, HbmFluidCompressorRecipes.recipes(recipeManager));
        registration.addRecipes(PYRO_OVEN, sortedPyro(recipeManager.getAllRecipesFor(ModRecipes.PYRO_OVEN.type().get())));
        registration.addRecipes(COMBINATION_OVEN, sortedCombination(recipeManager.getAllRecipesFor(ModRecipes.COMBINATION_OVEN.type().get())));
        registration.addRecipes(BLAST_FURNACE, sortedBlastFurnace(recipeManager.getAllRecipesFor(ModRecipes.BLAST_FURNACE.type().get())));
        registration.addRecipes(MIXER, sortedMixer(recipeManager.getAllRecipesFor(ModRecipes.MIXER.type().get())));
        registration.addRecipes(AMMO_PRESS, AmmoPressRecipeCategory.sorted(recipeManager.getAllRecipesFor(ModRecipes.AMMO_PRESS.type().get())));
        registration.addRecipes(SHREDDER, sortedItemProcessing(recipeManager.getAllRecipesFor(ModRecipes.SHREDDER.type().get())));
        registration.addRecipes(CENTRIFUGE, sortedItemProcessing(recipeManager.getAllRecipesFor(ModRecipes.CENTRIFUGE.type().get())));
        registration.addRecipes(CRYSTALLIZER, sortedItemProcessing(recipeManager.getAllRecipesFor(ModRecipes.CRYSTALLIZER.type().get())));
        registration.addRecipes(GAS_CENT, GasCentRecipeCategory.recipes(recipeManager));
        sawmillSnapshot = ClientPanelData.get(HbmItemPoolDisplaySync.SAWMILL_PANEL)
                .map(ClientPanelData.PanelData::data).orElseGet(CompoundTag::new).copy();
        sawmillRecipes = SawmillRecipeCategory.recipes(sawmillSnapshot);
        registration.addRecipes(SAWMILL, sawmillRecipes);
        registration.addRecipes(CYCLOTRON, CyclotronRecipeRuntime.displayRecipes(recipeManager));
        registration.addRecipes(PARTICLE_ACCELERATOR, ParticleAcceleratorRecipeCategory.sorted(
                recipeManager.getAllRecipesFor(ModRecipes.PARTICLE_ACCELERATOR.type().get())));
        registration.addRecipes(BLACK_HOLE_COMPRESSOR, BlackHoleCompressorRecipeCategory.sorted(
                recipeManager.getAllRecipesFor(ModRecipes.BLACK_HOLE_COMPRESSOR.type().get())));
        registration.addRecipes(EXPOSURE_CHAMBER, sortedExposure(recipeManager.getAllRecipesFor(ModRecipes.EXPOSURE_CHAMBER.type().get())));
        registration.addRecipes(SOLDERING_STATION, sortedSoldering(recipeManager.getAllRecipesFor(ModRecipes.SOLDERING_STATION.type().get())));
        registration.addRecipes(ANNIHILATOR, AnnihilatorRecipeCategory.recipes(recipeManager));
        registration.addRecipes(ANVIL_CONSTRUCTION, AnvilConstructionRecipeCategory.recipes(recipeManager));
        registration.addRecipes(ANVIL_SMITHING, AnvilSmithingRecipeCategory.recipes(recipeManager));
        registration.addRecipes(SILEX, SilexRecipeRuntime.displayRecipes(recipeManager));
        registration.addRecipes(ROTARY_FURNACE, RotaryFurnaceRecipeRuntime.recipes(recipeManager));
        registration.addRecipes(CRUCIBLE, CrucibleRecipeRuntime.recipes(recipeManager));
        registration.addRecipes(CRUCIBLE_SMELTING, CrucibleSmeltingRecipeRuntime.displayRecipes(recipeManager));
        registration.addRecipes(CRUCIBLE_CASTING, CrucibleCastingRecipeCategory.recipes());
        registration.addRecipes(RADIOLYSIS, RadiolysisRecipes.displayRecipes(recipeManager));
        List<ElectrolyserRecipeRuntime.DisplayRecipe> electrolyserRecipes =
                ElectrolyserRecipeRuntime.displayRecipes(recipeManager);
        registration.addRecipes(ELECTROLYSER_FLUID, electrolyserRecipes.stream()
                .filter(ElectrolyserRecipeRuntime.DisplayRecipe::isFluid)
                .toList());
        registration.addRecipes(ELECTROLYSER_METAL, electrolyserRecipes.stream()
                .filter(recipe -> !recipe.isFluid())
                .toList());
        registration.addRecipes(DEUTERIUM_TOWER, DeuteriumTowerRecipeRuntime.displayRecipes());
        registration.addRecipes(ORE_SLOPPER, OreSlopperRecipeRuntime.displayRecipes());
        registration.addRecipes(RADGEN, RadGenRecipeRuntime.displayRecipes(recipeManager));
        registration.addRecipes(TURBOFAN, TurbofanRecipeRuntime.displayRecipes());
        registration.addRecipes(TURBINE_GAS, TurbineGasRecipeRuntime.displayRecipes());
        if (RtgConfig.doRtgsDecay()) {
            registration.addRecipes(RTG, RtgRecipeRuntime.displayRecipes());
        }
        registration.addRecipes(RESEARCH_REACTOR, ResearchReactorFuelRuntime.displayFuels());
        registration.addRecipes(BREEDING_REACTOR, BreedingReactorRecipeRuntime.displayRecipes(Minecraft.getInstance().level));
        registration.addRecipes(PWR, PWRFuelRuntime.displayFuels());
        registration.addRecipes(FUEL_POOL, FuelPoolRecipes.displayRecipes(Minecraft.getInstance().level));
        registration.addRecipes(TUNGSTEN_CRATE, recipeManager
                .getAllRecipesFor(ModRecipes.TUNGSTEN_CRATE.type().get()).stream()
                .sorted(java.util.Comparator.comparingInt(com.hbm.ntm.recipe.TungstenCrateRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString())).toList());
        registration.addRecipes(ZIRNOX, ZirnoxFuelRuntime.displayRods(recipeManager));
        registration.addRecipes(WATZ, WatzFuelRuntime.displayPellets());
        registration.addRecipes(ICF_PELLET, ICFPelletRecipeRuntime.displayPellets());
        registration.addRecipes(ASHPIT, AshpitJeiRecipe.recipes());
        registration.addRecipes(BOILER, BoilerRecipeRuntime.displayRecipes());
        registration.addRecipes(OUTGASSER,
                sortedOutgasser(recipeManager.getAllRecipesFor(ModRecipes.OUTGASSER.type().get())));
        registration.addRecipes(RBMK_FUEL_DISASSEMBLY,
                hasLoadedSerializer(recipeManager, ModRecipes.RBMK_FUEL_DISASSEMBLY.get())
                        ? RBMKFuelDisassemblyRecipeCategory.recipes() : List.of());
        registration.addRecipes(RBMK_WASTE_DECAY, RBMKWasteDecayRecipeCategory.recipes());
        registration.addRecipes(FLUID_CONTAINERS, FluidContainerRecipeCategory.recipes());
        registration.addRecipes(TOOLING, ToolingRecipeCategory.recipes());
        registration.addRecipes(CONSTRUCTION, ConstructionRecipeCategory.recipes());
        registration.addRecipes(GRENADE, GrenadeRecipeCategory.recipes(recipeManager.getRecipes().stream()
                .filter(GrenadeCraftingRecipe.class::isInstance)
                .map(GrenadeCraftingRecipe.class::cast)
                .toList()));
    }

    private static boolean hasLoadedSerializer(RecipeManager recipes,
            net.minecraft.world.item.crafting.RecipeSerializer<?> serializer) {
        return recipes.getRecipes().stream().anyMatch(recipe -> recipe.getSerializer() == serializer);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(new AnvilConstructionRecipeTransferHandler(), ANVIL_CONSTRUCTION);
        registerItemRecipeTransferHandlers(registration);
    }

    /**
     * Registers every current JEI category whose menu has source-backed physical item input slots.
     * Fluid-only pages stay display-only: HBM fluid icons are explanatory UI stacks, not transferable
     * inventory ingredients.
     */
    private static void registerItemRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registerCountedTransfer(registration, AssemblyMachineMenu.class, ModMenuTypes.ASSEMBLY_MACHINE, ASSEMBLY_MACHINE);
        registerCountedTransfer(registration, ChemicalPlantMenu.class, ModMenuTypes.CHEMICAL_PLANT, CHEMICAL_PLANT);
        HbmItemRecipeTransferHandler.register(registration, PurexMenu.class, PUREX,
                slots(4, 6), 13, 36);
        registerCountedTransfer(registration, PrecassMenu.class, ModMenuTypes.PRECASS, PRECASS);
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(SemiconductorMachineMenu.class,
                ModMenuTypes.SEMICONDUCTOR_MACHINE.get(), SILICON_CRYSTAL_GROWER, registration.getTransferHelper(),
                RecipeTransferMenu::request),
                SILICON_CRYSTAL_GROWER);
        registerSemiconductorTransfer(registration, WAFER_SAW, SemiconductorMachineKind.WAFER_SAW);
        registerSemiconductorTransfer(registration, WAFER_DICER, SemiconductorMachineKind.WAFER_DICER);
        registerSemiconductorTransfer(registration, ULTRAPURE_WATER_MACHINE, SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE);
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(EuvLithographyMenu.class,
                ModMenuTypes.EUV_LITHOGRAPHY.get(), EUV_LITHOGRAPHY, registration.getTransferHelper(),
                RecipeTransferMenu::request), EUV_LITHOGRAPHY);
        registerCountedTransfer(registration, ArcWelderMenu.class, ModMenuTypes.ARC_WELDER, ARC_WELDER);
        HbmItemRecipeTransferHandler.register(registration, ArcFurnaceMenu.class, ARC_FURNACE,
                slots(5, 24), 30, 36);
        HbmItemRecipeTransferHandler.register(registration, ArcFurnaceMenu.class, ARC_FURNACE_FLUID,
                slots(5, 24), 30, 36);
        registerCountedTransfer(registration, FusionPlasmaForgeMenu.class, ModMenuTypes.FUSION_PLASMA_FORGE, PLASMA_FORGE);
        HbmItemRecipeTransferHandler.register(registration, BasicMachineMenu.class, PRESS,
                new int[] {2, 1}, 13, 36);
        HbmItemRecipeTransferHandler.register(registration, ElectricPressMenu.class, PRESS,
                new int[] {2, 1}, 5, 36);
        HbmItemRecipeTransferHandler.register(registration, CombinationOvenMenu.class, COMBINATION_OVEN,
                new int[] {0}, 4, 36);
        registerCountedTransfer(registration, MixerMenu.class, ModMenuTypes.MIXER, MIXER);
        registerCountedTransfer(registration, AmmoPressMenu.class, ModMenuTypes.AMMO_PRESS, AMMO_PRESS);
        HbmItemRecipeTransferHandler.register(registration, ProcessingMachineMenu.class, CENTRIFUGE,
                new int[] {0}, 8, 36,
                menu -> menu.getBlockEntity().kind() == com.hbm.ntm.blockentity.ProcessingMachineBlockEntity.Kind.CENTRIFUGE);
        registerCountedTransfer(registration, ProcessingMachineMenu.class, ModMenuTypes.PROCESSING_MACHINE, CRYSTALLIZER);
        HbmItemRecipeTransferHandler.register(registration, CyclotronMenu.class, CYCLOTRON,
                new int[] {0, 3}, 12, 36);
        registerCountedTransfer(registration, BlackHoleCompressorMenu.class, ModMenuTypes.BLACK_HOLE_COMPRESSOR, BLACK_HOLE_COMPRESSOR);
        HbmItemRecipeTransferHandler.register(registration, ExposureChamberMenu.class, EXPOSURE_CHAMBER,
                new int[] {2, 0}, 7, 36);
        registerCountedTransfer(registration, PyroOvenMenu.class, ModMenuTypes.PYRO_OVEN, PYRO_OVEN);
        HbmItemRecipeTransferHandler.register(registration, RBMKOutgasserMenu.class, OUTGASSER,
                new int[] {0}, 2, 36);
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(RotaryFurnaceMenu.class,
                ModMenuTypes.ROTARY_FURNACE.get(), ROTARY_FURNACE, registration.getTransferHelper(),
                recipe -> RecipeTransferMenu.request(recipe.id())), ROTARY_FURNACE);
        registerCountedTransfer(registration, ShredderMenu.class, ModMenuTypes.SHREDDER, SHREDDER);
        HbmItemRecipeTransferHandler.register(registration, SilexMenu.class, SILEX,
                new int[] {0}, 11, 36);
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(SolderingStationMenu.class,
                ModMenuTypes.SOLDERING_STATION.get(), SOLDERING_STATION, registration.getTransferHelper(),
                RecipeTransferMenu::request), SOLDERING_STATION);
        HbmItemRecipeTransferHandler.register(registration, BreedingReactorMenu.class, BREEDING_REACTOR,
                new int[] {0}, 2, 36);
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(ElectrolyserMenu.class,
                ModMenuTypes.ELECTROLYSER.get(), ELECTROLYSER_METAL, registration.getTransferHelper(),
                recipe -> recipe.metal() == null || recipe.metal().recipeId() == null ? new CompoundTag()
                        : RecipeTransferMenu.request(recipe.metal().recipeId())), ELECTROLYSER_METAL);
        HbmItemRecipeTransferHandler.register(registration, AnvilMenu.class, ANVIL_SMITHING,
                new int[] {0, 1}, 3, 36);
        registerCountedTransfer(registration, BlastFurnaceMenu.class, ModMenuTypes.BLAST_FURNACE, BLAST_FURNACE);
        HbmItemRecipeTransferHandler.register(registration, CrucibleMenu.class, CRUCIBLE,
                slots(0, 8), 9, 36);
        HbmItemRecipeTransferHandler.registerIndependent(registration, CrucibleMenu.class, CRUCIBLE_SMELTING,
                slots(0, 8), 9, CrucibleSmeltingRecipeRuntime.DisplayRecipe::inputs);
        HbmItemRecipeTransferHandler.registerIndependent(registration, RadGenMenu.class, RADGEN,
                slots(0, 11), 24, recipe -> recipe.input().displayStacks());
        HbmItemRecipeTransferHandler.registerIndependent(registration, ResearchReactorMenu.class, RESEARCH_REACTOR,
                slots(0, 11), 12, recipe -> List.of(recipe.input()));
        HbmItemRecipeTransferHandler.register(registration, PWRMenu.class, PWR,
                new int[] {0}, 3, 36);
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(WasteDrumMenu.class,
                ModMenuTypes.WASTE_DRUM.get(), FUEL_POOL, registration.getTransferHelper(),
                WasteDrumMenu::transferRequest), FUEL_POOL);
        HbmItemRecipeTransferHandler.registerIndependent(registration, ZirnoxReactorMenu.class, ZIRNOX,
                slots(0, 23), 28, recipe -> List.of(recipe.input()));
        HbmItemRecipeTransferHandler.registerIndependent(registration, WatzReactorMenu.class, WATZ,
                slots(0, 23), 24, recipe -> List.of(recipe.input()));
        HbmItemRecipeTransferHandler.register(registration, AnnihilatorMenu.class, ANNIHILATOR,
                new int[] {0}, 11, 36);
        HbmItemRecipeTransferHandler.register(registration, OreSlopperMenu.class, ORE_SLOPPER,
                new int[] {OreSlopperBlockEntity.SLOT_INPUT}, OreSlopperBlockEntity.SLOT_COUNT, 36);
        registerCountedTransfer(registration, LiquefactorMenu.class, ModMenuTypes.LIQUEFACTOR, LIQUEFACTION);
        // The detector's slots 1 and 2 hold empty containers, never the two recipe inputs.
        HbmItemRecipeTransferHandler.register(registration, ParticleAcceleratorMenu.class, PARTICLE_ACCELERATOR,
                new int[] {1, 2}, 5, 36,
                menu -> menu.getVariant() == ParticleAcceleratorBlock.Variant.SOURCE);
        if (RtgConfig.doRtgsDecay()) {
            HbmItemRecipeTransferHandler.registerIndependent(registration, RtgMenu.class, RTG,
                    slots(0, 14), 15, recipe -> List.of(recipe.input()));
        }
    }

    private static <C extends AbstractContainerMenu & RecipeTransferMenu, R extends Recipe<?>> void registerCountedTransfer(
            IRecipeTransferRegistration registration, Class<C> menuClass, RegistryObject<MenuType<C>> menuType,
            RecipeType<R> type) {
        registration.addRecipeTransferHandler(new MenuRecipeTransferHandler<>(menuClass, menuType.get(), type,
                registration.getTransferHelper(), RecipeTransferMenu::request), type);
    }

    private static void registerSemiconductorTransfer(IRecipeTransferRegistration registration,
            RecipeType<GenericMachineRecipe> type, SemiconductorMachineKind kind) {
        HbmItemRecipeTransferHandler.register(registration, SemiconductorMachineMenu.class, type,
                new int[] {0}, kind.inventorySize(), 36,
                menu -> menu.machine().kind() == kind && !menu.machine().hasRecipeCycle()
                        && (kind != SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE || !menu.getSlot(0).hasItem()));
    }

    private static int[] slots(int first, int last) {
        int[] slots = new int[last - first + 1];
        for (int index = 0; index < slots.length; index++) {
            slots[index] = first + index;
        }
        return slots;
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        LegacyJeiGuiInteractions.register(registration);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get()), ASSEMBLY_MACHINE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ASSEMBLY_FACTORY.get()), ASSEMBLY_MACHINE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CHEMICAL_PLANT.get()), CHEMICAL_PLANT);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CHEMICAL_FACTORY.get()), CHEMICAL_PLANT);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_PUREX.get()), PUREX);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_PRECASS.get()), PRECASS);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.SILICON_CRYSTAL_GROWER.get()), SILICON_CRYSTAL_GROWER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.WAFER_SAW.get()), WAFER_SAW);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.EUV_LITHOGRAPHY.get()), EUV_LITHOGRAPHY);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.WAFER_DICER.get()), WAFER_DICER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ULTRAPURE_WATER_MACHINE.get()), ULTRAPURE_WATER_MACHINE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ARC_WELDER.get()), ARC_WELDER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ARC_FURNACE.get()), ARC_FURNACE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ARC_FURNACE.get()), ARC_FURNACE_FLUID);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FUSION_PLASMA_FORGE.get()), PLASMA_FORGE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FUSION_TORUS.get()), FUSION_REACTOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FUSION_BREEDER.get()), FUSION_FLUID_BREEDER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_PRESS.get()), PRESS);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_EPRESS.get()), PRESS);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CONVEYOR_PRESS.get()), PRESS);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_REFINERY.get()), REFINERY);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CATALYTIC_CRACKER.get()), CATALYTIC_CRACKER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CATALYTIC_REFORMER.get()), CATALYTIC_REFORMER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_VACUUM_DISTILL.get()), VACUUM_DISTILL);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_FRACTION_TOWER.get()), FRACTION_TOWER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_HYDROTREATER.get()), HYDROTREATER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_COKER.get()), COKER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_SOLIDIFIER.get()), SOLIDIFIER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_LIQUEFACTOR.get()), LIQUEFACTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_COMPRESSOR.get()), COMPRESSOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_COMPRESSOR_COMPACT.get()), COMPRESSOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_PYROOVEN.get()), PYRO_OVEN);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FURNACE_COMBINATION.get()), COMBINATION_OVEN);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_BLAST_FURNACE.get()), BLAST_FURNACE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_MIXER.get()), MIXER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_AMMO_PRESS.get()), AMMO_PRESS);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_SHREDDER.get()), SHREDDER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CENTRIFUGE.get()), CENTRIFUGE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CRYSTALLIZER.get()), CRYSTALLIZER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_GASCENT.get()), GAS_CENT);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_SAWMILL.get()), SAWMILL);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CYCLOTRON.get()), CYCLOTRON);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.PA_DETECTOR.get()), PARTICLE_ACCELERATOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.PA_SOURCE.get()), PARTICLE_ACCELERATOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.BLACK_HOLE_COMPRESSOR.get()), BLACK_HOLE_COMPRESSOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_EXPOSURE_CHAMBER.get()), EXPOSURE_CHAMBER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_SOLDERING_STATION.get()), SOLDERING_STATION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ANNIHILATOR.get()), ANNIHILATOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_IRON.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_LEAD.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_STEEL.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_DESH.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_SATURNITE.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_FERROURANIUM.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_BISMUTH_BRONZE.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_ARSENIC_BRONZE.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_SCHRABIDATE.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_DNT.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_OSMIRIDIUM.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_MURKY.get()), ANVIL_CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_IRON.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_LEAD.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_STEEL.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_DESH.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_SATURNITE.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_FERROURANIUM.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_BISMUTH_BRONZE.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_ARSENIC_BRONZE.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_SCHRABIDATE.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_DNT.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_OSMIRIDIUM.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ANVIL_MURKY.get()), ANVIL_SMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_SILEX.get()), SILEX);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ROTARY_FURNACE.get()), ROTARY_FURNACE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CRUCIBLE.get()), CRUCIBLE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_CRUCIBLE.get()), CRUCIBLE_SMELTING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FOUNDRY_MOLD.get()), CRUCIBLE_CASTING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FOUNDRY_BASIN.get()), CRUCIBLE_CASTING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_STRAND_CASTER.get()), CRUCIBLE_CASTING);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_RADIOLYSIS.get()), RADIOLYSIS);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ELECTROLYSER.get()), ELECTROLYSER_FLUID);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ELECTROLYSER.get()), ELECTROLYSER_METAL);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_DEUTERIUM_EXTRACTOR.get()), DEUTERIUM_TOWER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_DEUTERIUM_TOWER.get()), DEUTERIUM_TOWER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ORE_SLOPPER.get()), ORE_SLOPPER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_RADGEN.get()), RADGEN);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_TURBOFAN.get()), TURBOFAN);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_TURBINEGAS.get()), TURBINE_GAS);
        if (RtgConfig.doRtgsDecay()) {
            registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_RTG_GREY.get()), RTG);
        }
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.REACTOR_RESEARCH.get()), RESEARCH_REACTOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_REACTOR_BREEDING.get()), BREEDING_REACTOR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.PWR_CONTROLLER.get()), PWR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.PWR_FUEL.get()), PWR);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_WASTE_DRUM.get()), FUEL_POOL);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.CRATE_TUNGSTEN.get()), TUNGSTEN_CRATE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.DFC_EMITTER.get()), TUNGSTEN_CRATE);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.REACTOR_ZIRNOX.get()), ZIRNOX);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.WATZ.get()), WATZ);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ICF_PRESS.get()), ICF_PELLET);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.ICF.get()), ICF_PELLET);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_ASHPIT.get()), ASHPIT);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_BOILER.get()), BOILER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_INDUSTRIAL_BOILER.get()), BOILER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.RBMK_OUTGASSER.get()), OUTGASSER);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.FUSION_BREEDER.get()), OUTGASSER);
        registration.addRecipeCatalyst(new ItemStack(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE),
                RBMK_FUEL_DISASSEMBLY);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.MACHINE_STORAGE_DRUM.get()), RBMK_WASTE_DECAY);
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.SAT_DOCK.get()), SATELLITE_CARGO);
        registration.addRecipeCatalyst(new ItemStack(ModItems.FLUID_BARREL_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.FLUID_TANK_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.FLUID_TANK_LEAD_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.CANISTER_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.GAS_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.CELL_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.DISPERSER_CANISTER_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.GLYPHID_GLAND_EMPTY.get()), FLUID_CONTAINERS);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BOLTGUN.get()), TOOLING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BLOWTORCH.get()), TOOLING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.ACETYLENE_TORCH.get()), TOOLING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BOLTGUN.get()), CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModItems.BLOWTORCH.get()), CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(ModItems.ACETYLENE_TORCH.get()), CONSTRUCTION);
        registration.addRecipeCatalyst(new ItemStack(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE),
                GRENADE);
    }
    private static List<GenericMachineRecipe> sorted(List<GenericMachineRecipe> recipes) {
        return recipes.stream()
                .filter(HbmJeiOutputStacks::hasResolvedItems)
                .sorted(GenericMachineRecipe.LEGACY_ORDER)
                .toList();
    }

    private static List<GenericMachineRecipe> sortedArcFurnaceSolid(List<GenericMachineRecipe> recipes) {
        return sorted(recipes).stream()
                .filter(recipe -> !recipe.getItemOutputEntries().isEmpty())
                .toList();
    }

    private static List<GenericMachineRecipe> sortedArcFurnaceFluid(List<GenericMachineRecipe> recipes) {
        return sorted(recipes).stream()
                .filter(recipe -> !recipe.getExtraData().arcMaterialOutputs().isEmpty())
                .toList();
    }

    private static List<ItemProcessingRecipe> sortedItemProcessing(List<ItemProcessingRecipe> recipes) {
        return recipes.stream()
                .filter(HbmJeiOutputStacks::hasResolvedItems)
                .sorted(Comparator.comparingInt(ItemProcessingRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<PressRecipe> sortedPress(List<PressRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(PressRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<FusionFluidBreederRecipe> sortedFusionFluidBreeder(List<FusionFluidBreederRecipe> recipes) {
        return recipes.stream()
                .sorted(Comparator.comparingInt(FusionFluidBreederRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<OutgasserRecipe> sortedOutgasser(List<OutgasserRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(OutgasserRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<CombinationOvenRecipe> sortedCombination(List<CombinationOvenRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<BlastFurnaceRecipe> sortedBlastFurnace(List<BlastFurnaceRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<PyroOvenRecipe> sortedPyro(List<PyroOvenRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(PyroOvenRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<LiquefactionRecipe> sortedLiquefaction(List<LiquefactionRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(LiquefactionRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<MixerRecipe> sortedMixer(List<MixerRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(MixerRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<ExposureChamberRecipe> sortedExposure(List<ExposureChamberRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(ExposureChamberRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static List<SolderingStationRecipe> sortedSoldering(List<SolderingStationRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(SolderingStationRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }

    private static void registerHbmSubtype(ISubtypeRegistration registration, Set<Item> seen, Item item) {
        if (!seen.add(item)) {
            return;
        }
        if (item instanceof FluidIconItem) {
            registration.registerSubtypeInterpreter(item, HbmJeiPlugin::fluidIconSubtype);
        } else if (item instanceof FoundryScrapsItem) {
            registration.registerSubtypeInterpreter(item, HbmJeiPlugin::foundryScrapsSubtype);
        } else if (item instanceof FoundryMoldItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "mold=" + FoundryMoldItem.getMold(stack).id());
        } else if (item instanceof BedrockOreItem) {
            // Both recipe lookup and the ingredient list must preserve the legacy type/grade identity.
            registration.registerSubtypeInterpreter(item, (stack, context) -> "type="
                    + BedrockOreItem.getType(stack).suffix() + ";grade=" + BedrockOreItem.getGrade(stack).serializedName());
        } else if (item == ModItems.MISSILE_CUSTOM.get()) {
            // The nine creative presets have stable translation keys. Never key a bookmark by localized text.
            registration.registerSubtypeInterpreter(item, (stack, context) -> {
                if (context == UidContext.Ingredient && stack.hasCustomHoverName()
                        && stack.getHoverName().getContents() instanceof TranslatableContents label) {
                    return "preset=" + label.getKey();
                }
                return IIngredientSubtypeInterpreter.NONE;
            });
        } else if (item instanceof BedrockOreFragmentItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> {
                var material = BedrockOreFragmentItem.getMaterial(stack);
                return material == null ? "type=" + BedrockOreFragmentItem.getType(stack).suffix()
                        : "material=" + material.id;
            });
        } else if (item instanceof ItemBlueprints) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "pool=" + ItemBlueprints.grabPool(stack));
        } else if (item instanceof SirenCassetteItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "track=" + SirenCassetteItem.track(stack).id());
        } else if (item instanceof CrashedBombBlockItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "variant=" + CrashedBombBlockItem.getType(stack).name());
        } else if (item instanceof UniversalGrenadeItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> UniversalGrenadeItem.subtype(stack));
        } else if (item instanceof HbmFluidContainerItem container) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> fluidContainerSubtype(container, stack));
        } else if (item instanceof HbmBatteryItem battery) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> context == UidContext.Recipe
                    ? IIngredientSubtypeInterpreter.NONE : batterySubtype(battery, stack));
        } else if (item instanceof com.hbm.ntm.item.Mk2PileRodItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "rod="
                    + com.hbm.ntm.item.Mk2PileRodItem.type(stack).name());
        } else if (item instanceof DepletedFuelItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "damage=" + stack.getDamageValue());
        } else if (item instanceof NuclearWasteItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "damage=" + stack.getDamageValue());
        } else if (item instanceof RBMKFuelRodItem rod) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> rbmkFuelRodSubtype(rod, stack, context));
        } else if (item instanceof RBMKPelletItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "damage=" + stack.getDamageValue());
        } else if (item instanceof ICFPelletItem) {
            registration.registerSubtypeInterpreter(item, HbmJeiPlugin::icfPelletSubtype);
        } else if (item instanceof FluidIdentifierItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "primary="
                    + FluidIdentifierItem.getType(stack, true).getName());
        } else if (item instanceof FluidPipeBlockItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "fluid="
                    + FluidPipeBlockItem.getFluidType(stack).getName());
        } else if (item instanceof FluidDuctVariantBlockItem duct) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "variant=" + duct.getLegacyMetadata(stack));
        } else if (item instanceof LegacyStateBlockItem stateItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "variant=" + stateItem.getVariant(stack));
        } else if (item instanceof LegacyStateMultiblockBlockItem stateItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "variant=" + stateItem.getVariant(stack));
        } else if (item instanceof Mk2PileDeviceBlockItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "kind="
                    + Mk2PileDeviceBlockItem.kind(stack).getSerializedName());
        } else if (item instanceof TrinketBlockItem trinket) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "variant=" + TrinketBlockItem.getVariant(stack));
        } else if (item instanceof LegacyTemFlakesItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "legacyDamage="
                    + LegacyTemFlakesItem.legacyDamage(stack));
        } else if (item instanceof MarshmallowItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "roasted="
                    + MarshmallowItem.isRoasted(stack));
        } else if (item instanceof SatelliteItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "variant="
                    + SatelliteItem.variantOf(stack).name()
                    + (context == UidContext.Ingredient ? ";freq=" + ISatelliteChip.getFreqS(stack) : ""));
        } else if (item instanceof SatelliteChipItem chip) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> satelliteChipSubtype(chip, stack, context));
        } else if (item instanceof ISatelliteChip chip) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> satelliteChipSubtype(chip, stack, context));
        } else if (item instanceof SoyuzRocketItem) {
            registration.registerSubtypeInterpreter(item, (stack, context) -> "skin=" + SoyuzRocketItem.getSkin(stack));
        } else if (item instanceof ConveyorWandItem) {
            registration.registerSubtypeInterpreter(item, HbmJeiPlugin::conveyorWandSubtype);
        } else if (item instanceof DroneItem) {
            // The five legacy metadata variants are now encoded in droneType NBT.  Without
            // this interpreter JEI merges them into the default patrol stack, which both
            // hides the request/express variants and drops their localized search names.
            registration.registerSubtypeInterpreter(item, HbmJeiPlugin::droneSubtype);
        }
    }

    private static String fluidContainerSubtype(HbmFluidContainerItem item, ItemStack stack) {
        return "kind=" + item.getContainerKind().name()
                + ";fluid=" + item.getFirstFluidType(stack).getName()
                + ";amount=" + item.getFill(stack)
                + ";pressure=" + item.getPressure(stack);
    }

    private static String fluidIconSubtype(ItemStack stack, UidContext context) {
        // NEIGenericRecipeHandler matched item + metadata (fluid ID) only.
        // Both quantity and pressure are display data, including in the
        // ingredient list: every recipe droplet must resolve to its catalogue
        // entry so JEI can search, bookmark and focus the same fluid everywhere.
        return "fluid=" + FluidIconItem.getFluidType(stack).getName();
    }

    private static String batterySubtype(HbmBatteryItem item, ItemStack stack) {
        return "charge=" + item.getCharge(stack) + ";max=" + item.getMaxCharge(stack);
    }

    private static String foundryScrapsSubtype(ItemStack stack, UidContext context) {
        var material = FoundryScrapsItem.getMaterial(stack);
        if (material == null) {
            return IIngredientSubtypeInterpreter.NONE;
        }
        String identity = "material=" + material.material.id;
        return context == UidContext.Recipe ? identity : identity + ";amount=" + material.amount
                + ";liquid=" + stack.getOrCreateTag().getBoolean("liquid");
    }

    private static String rbmkFuelRodSubtype(RBMKFuelRodItem item, ItemStack stack, UidContext context) {
        com.hbm.ntm.neutron.RBMKFuelRodState state = item.getState(stack);
        if (context == UidContext.Recipe) {
            var plan = com.hbm.ntm.neutron.RBMKFuelRodRegistry.planDisassembly(item.getLegacyRodId(), state);
            return plan.accepted() ? "pellet=" + plan.pelletMeta() : "disassembly=" + plan.failure();
        }
        return "yield=" + Math.round(state.remainingYield())
                + ";xenon=" + Math.round(state.xenon())
                + ";core=" + Math.round(state.coreHeat())
                + ";hull=" + Math.round(state.hullHeat());
    }

    private static String icfPelletSubtype(ItemStack stack, UidContext context) {
        return "first=" + ICFPelletItem.type(stack, true).name()
                + ";second=" + ICFPelletItem.type(stack, false).name()
                + ";muon=" + ICFPelletItem.isMuonCatalyzed(stack)
                + (context == UidContext.Ingredient ? ";depletion=" + ICFPelletItem.getDepletion(stack) : "");
    }

    private static String conveyorWandSubtype(ItemStack stack, UidContext context) {
        CompoundTag tag = stack.getTag();
        String type = tag == null || !tag.contains("Type") ? "REGULAR" : tag.getString("Type");
        return "type=" + type;
    }

    private static String droneSubtype(ItemStack stack, UidContext context) {
        return "type=" + DroneItem.typeOf(stack).serializedName();
    }

    private static String satelliteChipSubtype(ISatelliteChip chip, ItemStack stack, UidContext context) {
        String type = chip instanceof SatelliteChipItem satelliteChip && satelliteChip.satelliteType() != null
                ? satelliteChip.satelliteType().legacyName()
                : "none";
        return "type=" + type + (context == UidContext.Ingredient ? ";freq=" + chip.getFrequency(stack) : "");
    }
}
