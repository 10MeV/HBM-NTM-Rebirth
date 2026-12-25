package com.hbm.ntm.registry;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.menu.AnnihilatorMenu;
import com.hbm.ntm.menu.AnvilMenu;
import com.hbm.ntm.menu.AutocrafterMenu;
import com.hbm.ntm.menu.ArcFurnaceMenu;
import com.hbm.ntm.menu.ArcWelderMenu;
import com.hbm.ntm.menu.ArmorTableMenu;
import com.hbm.ntm.menu.AshpitMenu;
import com.hbm.ntm.menu.BalefireBombMenu;
import com.hbm.ntm.menu.AssemblyFactoryMenu;
import com.hbm.ntm.menu.AssemblyMachineMenu;
import com.hbm.ntm.menu.AmmoBagMenu;
import com.hbm.ntm.menu.AmmoPressMenu;
import com.hbm.ntm.menu.BatteryReddMenu;
import com.hbm.ntm.menu.BasicMachineMenu;
import com.hbm.ntm.menu.BlastFurnaceMenu;
import com.hbm.ntm.menu.BrickFurnaceMenu;
import com.hbm.ntm.menu.BreedingReactorMenu;
import com.hbm.ntm.menu.BombMultiMenu;
import com.hbm.ntm.menu.CasingBagMenu;
import com.hbm.ntm.menu.ChemicalFactoryMenu;
import com.hbm.ntm.menu.ChemicalPlantMenu;
import com.hbm.ntm.menu.CompactLauncherMenu;
import com.hbm.ntm.menu.CompressorMenu;
import com.hbm.ntm.menu.CombustionEngineMenu;
import com.hbm.ntm.menu.CombinationOvenMenu;
import com.hbm.ntm.menu.ContainmentBoxMenu;
import com.hbm.ntm.menu.CartCrateMenu;
import com.hbm.ntm.menu.CargoTramMenu;
import com.hbm.ntm.menu.CargoTramTrailerMenu;
import com.hbm.ntm.menu.CartDestroyerMenu;
import com.hbm.ntm.menu.CableDiodeMenu;
import com.hbm.ntm.menu.CraneLogisticsMenu;
import com.hbm.ntm.menu.DroneLogisticsMenu;
import com.hbm.ntm.menu.DroneCrateMenu;
import com.hbm.ntm.menu.CrucibleMenu;
import com.hbm.ntm.menu.CrateMenu;
import com.hbm.ntm.menu.HeldCrateMenu;
import com.hbm.ntm.menu.CustomNukeMenu;
import com.hbm.ntm.menu.CyclotronMenu;
import com.hbm.ntm.menu.DfcCoreMenu;
import com.hbm.ntm.menu.DfcEmitterMenu;
import com.hbm.ntm.menu.DfcInjectorMenu;
import com.hbm.ntm.menu.DfcReceiverMenu;
import com.hbm.ntm.menu.DfcStabilizerMenu;
import com.hbm.ntm.menu.DieselGeneratorMenu;
import com.hbm.ntm.menu.ElectrolyserMenu;
import com.hbm.ntm.menu.ElectricFurnaceMenu;
import com.hbm.ntm.menu.ElectricPressMenu;
import com.hbm.ntm.menu.ExcavatorMenu;
import com.hbm.ntm.menu.ExposureChamberMenu;
import com.hbm.ntm.menu.FluidTankMenu;
import com.hbm.ntm.menu.FluidPumpMenu;
import com.hbm.ntm.menu.FireboxHeaterMenu;
import com.hbm.ntm.menu.FelMenu;
import com.hbm.ntm.menu.FileCabinetMenu;
import com.hbm.ntm.menu.ForceFieldMenu;
import com.hbm.ntm.menu.FunnelMenu;
import com.hbm.ntm.menu.FusionBreederMenu;
import com.hbm.ntm.menu.FusionKlystronMenu;
import com.hbm.ntm.menu.FusionPlasmaForgeMenu;
import com.hbm.ntm.menu.FusionTorusMenu;
import com.hbm.ntm.menu.GasCentMenu;
import com.hbm.ntm.menu.GasFlareMenu;
import com.hbm.ntm.menu.HeaterHeatexMenu;
import com.hbm.ntm.menu.ICFPressMenu;
import com.hbm.ntm.menu.ICFReactorMenu;
import com.hbm.ntm.menu.KeyForgeMenu;
import com.hbm.ntm.menu.LaunchPadMenu;
import com.hbm.ntm.menu.LaunchTableMenu;
import com.hbm.ntm.menu.LemegetonMenu;
import com.hbm.ntm.menu.LegacyLargeTurbineMenu;
import com.hbm.ntm.menu.LegacyFurnaceMenu;
import com.hbm.ntm.menu.LiquefactorMenu;
import com.hbm.ntm.menu.MachineBatteryMenu;
import com.hbm.ntm.menu.MachineBatterySocketMenu;
import com.hbm.ntm.menu.MassStorageMenu;
import com.hbm.ntm.menu.MicrowaveMenu;
import com.hbm.ntm.menu.MissileAssemblyMenu;
import com.hbm.ntm.menu.MiningLaserMenu;
import com.hbm.ntm.menu.MixerMenu;
import com.hbm.ntm.menu.NuclearDeviceMenu;
import com.hbm.ntm.menu.OilDrillMenu;
import com.hbm.ntm.menu.OilburnerMenu;
import com.hbm.ntm.menu.OreSlopperMenu;
import com.hbm.ntm.menu.ParticleAcceleratorMenu;
import com.hbm.ntm.menu.PneumaticTubeMenu;
import com.hbm.ntm.menu.PneumaticStorageAccessMenu;
import com.hbm.ntm.menu.PneumaticStorageClutterMenu;
import com.hbm.ntm.menu.PneumaticStorageMonoMenu;
import com.hbm.ntm.menu.PneumaticStorageImporterMenu;
import com.hbm.ntm.menu.PneumaticStorageExporterMenu;
import com.hbm.ntm.menu.PlasticBagMenu;
import com.hbm.ntm.menu.PWRMenu;
import com.hbm.ntm.menu.PyroOvenMenu;
import com.hbm.ntm.menu.PrecassMenu;
import com.hbm.ntm.menu.ProcessingMachineMenu;
import com.hbm.ntm.menu.PurexMenu;
import com.hbm.ntm.menu.RadioAutocalMenu;
import com.hbm.ntm.menu.RadioReceiverMenu;
import com.hbm.ntm.menu.RadGenMenu;
import com.hbm.ntm.menu.ReactorControlMenu;
import com.hbm.ntm.menu.ResearchReactorMenu;
import com.hbm.ntm.menu.RadioTelexMenu;
import com.hbm.ntm.menu.RadioTorchMenu;
import com.hbm.ntm.menu.RBMKAutoloaderMenu;
import com.hbm.ntm.menu.RBMKBoilerMenu;
import com.hbm.ntm.menu.RBMKControlAutoMenu;
import com.hbm.ntm.menu.RBMKControlMenu;
import com.hbm.ntm.menu.RBMKConsoleMenu;
import com.hbm.ntm.menu.RBMKHeaterMenu;
import com.hbm.ntm.menu.RBMKOutgasserMenu;
import com.hbm.ntm.menu.RBMKPanelMenu;
import com.hbm.ntm.menu.RBMKRodMenu;
import com.hbm.ntm.menu.RBMKStorageMenu;
import com.hbm.ntm.menu.RadarMenu;
import com.hbm.ntm.menu.RadiolysisMenu;
import com.hbm.ntm.menu.RebarPlacerMenu;
import com.hbm.ntm.menu.RemoteFluidMachineMenu;
import com.hbm.ntm.menu.RefineryMenu;
import com.hbm.ntm.menu.RotaryFurnaceMenu;
import com.hbm.ntm.menu.RtgMenu;
import com.hbm.ntm.menu.RustedLaunchPadMenu;
import com.hbm.ntm.menu.SatelliteDockMenu;
import com.hbm.ntm.menu.SatelliteLinkerMenu;
import com.hbm.ntm.menu.SolidifierMenu;
import com.hbm.ntm.menu.SilexMenu;
import com.hbm.ntm.menu.ShredderMenu;
import com.hbm.ntm.menu.SirenMenu;
import com.hbm.ntm.menu.SolderingStationMenu;
import com.hbm.ntm.menu.SoyuzCapsuleMenu;
import com.hbm.ntm.menu.SoyuzLauncherMenu;
import com.hbm.ntm.menu.StrandCasterMenu;
import com.hbm.ntm.menu.SteamTurbineMenu;
import com.hbm.ntm.menu.StorageDrumMenu;
import com.hbm.ntm.menu.ToolAbilityMenu;
import com.hbm.ntm.menu.ToolboxMenu;
import com.hbm.ntm.menu.TurbofanMenu;
import com.hbm.ntm.menu.TurbineGasMenu;
import com.hbm.ntm.menu.TurretMenu;
import com.hbm.ntm.menu.WeaponTableMenu;
import com.hbm.ntm.menu.WoodBurnerMenu;
import com.hbm.ntm.menu.WasteDrumMenu;
import com.hbm.ntm.menu.WatzReactorMenu;
import com.hbm.ntm.menu.ZirnoxReactorMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, HbmNtm.MOD_ID);

    public static final RegistryObject<MenuType<com.hbm.ntm.menu.BlackHoleCompressorMenu>> BLACK_HOLE_COMPRESSOR =
            MENUS.register("machine_black_hole_compressor", () -> IForgeMenuType.create(com.hbm.ntm.menu.BlackHoleCompressorMenu::new));

    public static final RegistryObject<MenuType<com.hbm.ntm.menu.EuvLithographyMenu>> EUV_LITHOGRAPHY =
            MENUS.register("euv_lithography", () -> IForgeMenuType.create(com.hbm.ntm.menu.EuvLithographyMenu::new));

    public static final RegistryObject<MenuType<com.hbm.ntm.menu.SemiconductorMachineMenu>> SEMICONDUCTOR_MACHINE =
            MENUS.register("semiconductor_machine", () -> IForgeMenuType.create(com.hbm.ntm.menu.SemiconductorMachineMenu::new));

    public static final RegistryObject<MenuType<BasicMachineMenu>> BASIC_MACHINE =
            MENUS.register("basic_machine", () -> IForgeMenuType.create(BasicMachineMenu::new));

    public static final RegistryObject<MenuType<AnvilMenu>> ANVIL =
            MENUS.register("anvil", () -> IForgeMenuType.create(AnvilMenu::new));

    public static final RegistryObject<MenuType<ElectricPressMenu>> ELECTRIC_PRESS =
            MENUS.register("electric_press", () -> IForgeMenuType.create(ElectricPressMenu::new));

    public static final RegistryObject<MenuType<AmmoBagMenu>> AMMO_BAG =
            MENUS.register("ammo_bag", () -> IForgeMenuType.create(AmmoBagMenu::new));

    public static final RegistryObject<MenuType<LemegetonMenu>> LEMEGETON =
            MENUS.register("lemegeton", () -> IForgeMenuType.create(LemegetonMenu::new));

    public static final RegistryObject<MenuType<CasingBagMenu>> CASING_BAG =
            MENUS.register("casing_bag", () -> IForgeMenuType.create(CasingBagMenu::new));

    public static final RegistryObject<MenuType<ContainmentBoxMenu>> CONTAINMENT_BOX =
            MENUS.register("containment_box", () -> IForgeMenuType.create(ContainmentBoxMenu::new));

    public static final RegistryObject<MenuType<PlasticBagMenu>> PLASTIC_BAG =
            MENUS.register("plastic_bag", () -> IForgeMenuType.create(PlasticBagMenu::new));

    public static final RegistryObject<MenuType<ToolboxMenu>> TOOLBOX =
            MENUS.register("toolbox", () -> IForgeMenuType.create(ToolboxMenu::new));

    public static final RegistryObject<MenuType<ArmorTableMenu>> ARMOR_TABLE =
            MENUS.register("armor_table", () -> IForgeMenuType.create(ArmorTableMenu::new));

    public static final RegistryObject<MenuType<WeaponTableMenu>> WEAPON_TABLE =
            MENUS.register("weapon_table", () -> IForgeMenuType.create(WeaponTableMenu::new));

    public static final RegistryObject<MenuType<SirenMenu>> SIREN =
            MENUS.register("siren", () -> IForgeMenuType.create(SirenMenu::new));

    public static final RegistryObject<MenuType<AssemblyMachineMenu>> ASSEMBLY_MACHINE =
            MENUS.register("assembly_machine", () -> IForgeMenuType.create(AssemblyMachineMenu::new));

    public static final RegistryObject<MenuType<ChemicalPlantMenu>> CHEMICAL_PLANT =
            MENUS.register("chemical_plant", () -> IForgeMenuType.create(ChemicalPlantMenu::new));

    public static final RegistryObject<MenuType<AssemblyFactoryMenu>> ASSEMBLY_FACTORY =
            MENUS.register("assembly_factory", () -> IForgeMenuType.create(AssemblyFactoryMenu::new));

    public static final RegistryObject<MenuType<ChemicalFactoryMenu>> CHEMICAL_FACTORY =
            MENUS.register("chemical_factory", () -> IForgeMenuType.create(ChemicalFactoryMenu::new));

    public static final RegistryObject<MenuType<CompressorMenu>> COMPRESSOR =
            MENUS.register("compressor", () -> IForgeMenuType.create(CompressorMenu::new));

    public static final RegistryObject<MenuType<CombustionEngineMenu>> COMBUSTION_ENGINE =
            MENUS.register("combustion_engine", () -> IForgeMenuType.create(CombustionEngineMenu::new));

    public static final RegistryObject<MenuType<DieselGeneratorMenu>> DIESEL_GENERATOR =
            MENUS.register("diesel_generator", () -> IForgeMenuType.create(DieselGeneratorMenu::new));

    public static final RegistryObject<MenuType<ArcWelderMenu>> ARC_WELDER =
            MENUS.register("arc_welder", () -> IForgeMenuType.create(ArcWelderMenu::new));

    public static final RegistryObject<MenuType<ArcFurnaceMenu>> ARC_FURNACE =
            MENUS.register("arc_furnace", () -> IForgeMenuType.create(ArcFurnaceMenu::new));

    public static final RegistryObject<MenuType<MiningLaserMenu>> MINING_LASER =
            MENUS.register("mining_laser", () -> IForgeMenuType.create(MiningLaserMenu::new));

    public static final RegistryObject<MenuType<ExcavatorMenu>> EXCAVATOR =
            MENUS.register("excavator", () -> IForgeMenuType.create(ExcavatorMenu::new));

    public static final RegistryObject<MenuType<ProcessingMachineMenu>> PROCESSING_MACHINE =
            MENUS.register("processing_machine", () -> IForgeMenuType.create(ProcessingMachineMenu::new));

    public static final RegistryObject<MenuType<ShredderMenu>> SHREDDER =
            MENUS.register("shredder", () -> IForgeMenuType.create(ShredderMenu::new));

    public static final RegistryObject<MenuType<AutocrafterMenu>> AUTOCRAFTER =
            MENUS.register("autocrafter", () -> IForgeMenuType.create(AutocrafterMenu::new));

    public static final RegistryObject<MenuType<MicrowaveMenu>> MICROWAVE =
            MENUS.register("microwave", () -> IForgeMenuType.create(MicrowaveMenu::new));

    public static final RegistryObject<MenuType<FunnelMenu>> FUNNEL =
            MENUS.register("funnel", () -> IForgeMenuType.create(FunnelMenu::new));

    public static final RegistryObject<MenuType<KeyForgeMenu>> KEY_FORGE =
            MENUS.register("key_forge", () -> IForgeMenuType.create(KeyForgeMenu::new));

    public static final RegistryObject<MenuType<ElectricFurnaceMenu>> ELECTRIC_FURNACE =
            MENUS.register("electric_furnace", () -> IForgeMenuType.create(ElectricFurnaceMenu::new));

    public static final RegistryObject<MenuType<BrickFurnaceMenu>> BRICK_FURNACE =
            MENUS.register("brick_furnace", () -> IForgeMenuType.create(BrickFurnaceMenu::new));


    public static final RegistryObject<MenuType<LegacyFurnaceMenu>> LEGACY_FURNACE =
            MENUS.register("legacy_furnace", () -> IForgeMenuType.create(LegacyFurnaceMenu::new));

    public static final RegistryObject<MenuType<AmmoPressMenu>> AMMO_PRESS =
            MENUS.register("ammo_press", () -> IForgeMenuType.create(AmmoPressMenu::new));

    public static final RegistryObject<MenuType<RadGenMenu>> RADGEN =
            MENUS.register("radgen", () -> IForgeMenuType.create(RadGenMenu::new));

    public static final RegistryObject<MenuType<ResearchReactorMenu>> RESEARCH_REACTOR =
            MENUS.register("research_reactor", () -> IForgeMenuType.create(ResearchReactorMenu::new));

    public static final RegistryObject<MenuType<ReactorControlMenu>> REACTOR_CONTROL =
            MENUS.register("reactor_control", () -> IForgeMenuType.create(ReactorControlMenu::new));

    public static final RegistryObject<MenuType<BreedingReactorMenu>> BREEDING_REACTOR =
            MENUS.register("breeding_reactor", () -> IForgeMenuType.create(BreedingReactorMenu::new));

    public static final RegistryObject<MenuType<ZirnoxReactorMenu>> ZIRNOX_REACTOR =
            MENUS.register("zirnox_reactor", () -> IForgeMenuType.create(ZirnoxReactorMenu::new));

    public static final RegistryObject<MenuType<WatzReactorMenu>> WATZ_REACTOR =
            MENUS.register("watz_reactor", () -> IForgeMenuType.create(WatzReactorMenu::new));

    public static final RegistryObject<MenuType<DfcCoreMenu>> DFC_CORE =
            MENUS.register("dfc_core", () -> IForgeMenuType.create(DfcCoreMenu::new));

    public static final RegistryObject<MenuType<DfcEmitterMenu>> DFC_EMITTER =
            MENUS.register("dfc_emitter", () -> IForgeMenuType.create(DfcEmitterMenu::new));

    public static final RegistryObject<MenuType<DfcReceiverMenu>> DFC_RECEIVER =
            MENUS.register("dfc_receiver", () -> IForgeMenuType.create(DfcReceiverMenu::new));

    public static final RegistryObject<MenuType<DfcInjectorMenu>> DFC_INJECTOR =
            MENUS.register("dfc_injector", () -> IForgeMenuType.create(DfcInjectorMenu::new));

    public static final RegistryObject<MenuType<DfcStabilizerMenu>> DFC_STABILIZER =
            MENUS.register("dfc_stabilizer", () -> IForgeMenuType.create(DfcStabilizerMenu::new));

    public static final RegistryObject<MenuType<ICFReactorMenu>> ICF_REACTOR =
            MENUS.register("icf_reactor", () -> IForgeMenuType.create(ICFReactorMenu::new));

    public static final RegistryObject<MenuType<FusionTorusMenu>> FUSION_TORUS =
            MENUS.register("fusion_torus", () -> IForgeMenuType.create(FusionTorusMenu::new));

    public static final RegistryObject<MenuType<FusionKlystronMenu>> FUSION_KLYSTRON =
            MENUS.register("fusion_klystron", () -> IForgeMenuType.create(FusionKlystronMenu::new));

    public static final RegistryObject<MenuType<FusionBreederMenu>> FUSION_BREEDER =
            MENUS.register("fusion_breeder", () -> IForgeMenuType.create(FusionBreederMenu::new));

    public static final RegistryObject<MenuType<FusionPlasmaForgeMenu>> FUSION_PLASMA_FORGE =
            MENUS.register("fusion_plasma_forge", () -> IForgeMenuType.create(FusionPlasmaForgeMenu::new));

    public static final RegistryObject<MenuType<ICFPressMenu>> ICF_PRESS =
            MENUS.register("icf_press", () -> IForgeMenuType.create(ICFPressMenu::new));

    public static final RegistryObject<MenuType<PWRMenu>> PWR =
            MENUS.register("pwr", () -> IForgeMenuType.create(PWRMenu::new));

    public static final RegistryObject<MenuType<WasteDrumMenu>> WASTE_DRUM =
            MENUS.register("waste_drum", () -> IForgeMenuType.create(WasteDrumMenu::new));

    public static final RegistryObject<MenuType<StorageDrumMenu>> STORAGE_DRUM =
            MENUS.register("storage_drum", () -> IForgeMenuType.create(StorageDrumMenu::new));

    public static final RegistryObject<MenuType<WoodBurnerMenu>> WOOD_BURNER =
            MENUS.register("wood_burner", () -> IForgeMenuType.create(WoodBurnerMenu::new));

    public static final RegistryObject<MenuType<TurbofanMenu>> TURBOFAN =
            MENUS.register("turbofan", () -> IForgeMenuType.create(TurbofanMenu::new));

    public static final RegistryObject<MenuType<TurbineGasMenu>> TURBINE_GAS =
            MENUS.register("turbine_gas", () -> IForgeMenuType.create(TurbineGasMenu::new));

    public static final RegistryObject<MenuType<SteamTurbineMenu>> STEAM_TURBINE =
            MENUS.register("steam_turbine", () -> IForgeMenuType.create(SteamTurbineMenu::new));

    public static final RegistryObject<MenuType<LegacyLargeTurbineMenu>> LEGACY_LARGE_TURBINE =
            MENUS.register("legacy_large_turbine", () -> IForgeMenuType.create(LegacyLargeTurbineMenu::new));

    public static final RegistryObject<MenuType<CombinationOvenMenu>> COMBINATION_OVEN =
            MENUS.register("combination_oven", () -> IForgeMenuType.create(CombinationOvenMenu::new));

    public static final RegistryObject<MenuType<BlastFurnaceMenu>> BLAST_FURNACE =
            MENUS.register("blast_furnace", () -> IForgeMenuType.create(BlastFurnaceMenu::new));

    public static final RegistryObject<MenuType<RadiolysisMenu>> RADIOLYSIS =
            MENUS.register("radiolysis", () -> IForgeMenuType.create(RadiolysisMenu::new));

    public static final RegistryObject<MenuType<RtgMenu>> RTG =
            MENUS.register("rtg", () -> IForgeMenuType.create(RtgMenu::new));

    public static final RegistryObject<MenuType<RotaryFurnaceMenu>> ROTARY_FURNACE =
            MENUS.register("rotary_furnace", () -> IForgeMenuType.create(RotaryFurnaceMenu::new));

    public static final RegistryObject<MenuType<StrandCasterMenu>> STRAND_CASTER =
            MENUS.register("strand_caster", () -> IForgeMenuType.create(StrandCasterMenu::new));

    public static final RegistryObject<MenuType<CrucibleMenu>> CRUCIBLE =
            MENUS.register("crucible", () -> IForgeMenuType.create(CrucibleMenu::new));

    public static final RegistryObject<MenuType<com.hbm.ntm.menu.FoundryTankMenu>> FOUNDRY_TANK =
            MENUS.register("foundry_tank", () -> IForgeMenuType.create(com.hbm.ntm.menu.FoundryTankMenu::new));

    public static final RegistryObject<MenuType<ExposureChamberMenu>> EXPOSURE_CHAMBER =
            MENUS.register("exposure_chamber", () -> IForgeMenuType.create(ExposureChamberMenu::new));

    public static final RegistryObject<MenuType<SolderingStationMenu>> SOLDERING_STATION =
            MENUS.register("soldering_station", () -> IForgeMenuType.create(SolderingStationMenu::new));

    public static final RegistryObject<MenuType<GasCentMenu>> GAS_CENT =
            MENUS.register("gas_cent", () -> IForgeMenuType.create(GasCentMenu::new));

    public static final RegistryObject<MenuType<OreSlopperMenu>> ORE_SLOPPER =
            MENUS.register("ore_slopper", () -> IForgeMenuType.create(OreSlopperMenu::new));

    public static final RegistryObject<MenuType<SilexMenu>> SILEX =
            MENUS.register("silex", () -> IForgeMenuType.create(SilexMenu::new));

    public static final RegistryObject<MenuType<CyclotronMenu>> CYCLOTRON =
            MENUS.register("cyclotron", () -> IForgeMenuType.create(CyclotronMenu::new));

    public static final RegistryObject<MenuType<FelMenu>> FEL =
            MENUS.register("fel", () -> IForgeMenuType.create(FelMenu::new));

    public static final RegistryObject<MenuType<ForceFieldMenu>> FORCE_FIELD =
            MENUS.register("force_field", () -> IForgeMenuType.create(ForceFieldMenu::new));

    public static final RegistryObject<MenuType<BatteryReddMenu>> BATTERY_REDD =
            MENUS.register("battery_redd", () -> IForgeMenuType.create(BatteryReddMenu::new));

    public static final RegistryObject<MenuType<AnnihilatorMenu>> ANNIHILATOR =
            MENUS.register("annihilator", () -> IForgeMenuType.create(AnnihilatorMenu::new));

    public static final RegistryObject<MenuType<MixerMenu>> MIXER =
            MENUS.register("mixer", () -> IForgeMenuType.create(MixerMenu::new));

    public static final RegistryObject<MenuType<ElectrolyserMenu>> ELECTROLYSER =
            MENUS.register("electrolyser", () -> IForgeMenuType.create(ElectrolyserMenu::new));

    public static final RegistryObject<MenuType<PrecassMenu>> PRECASS =
            MENUS.register("precass", () -> IForgeMenuType.create(PrecassMenu::new));

    public static final RegistryObject<MenuType<PurexMenu>> PUREX =
            MENUS.register("purex", () -> IForgeMenuType.create(PurexMenu::new));

    public static final RegistryObject<MenuType<LiquefactorMenu>> LIQUEFACTOR =
            MENUS.register("liquefactor", () -> IForgeMenuType.create(LiquefactorMenu::new));

    public static final RegistryObject<MenuType<RefineryMenu>> REFINERY =
            MENUS.register("refinery", () -> IForgeMenuType.create(RefineryMenu::new));

    public static final RegistryObject<MenuType<SolidifierMenu>> SOLIDIFIER =
            MENUS.register("solidifier", () -> IForgeMenuType.create(SolidifierMenu::new));

    public static final RegistryObject<MenuType<OilDrillMenu>> OIL_DRILL =
            MENUS.register("oil_drill", () -> IForgeMenuType.create(OilDrillMenu::new));

    public static final RegistryObject<MenuType<GasFlareMenu>> GAS_FLARE =
            MENUS.register("gas_flare", () -> IForgeMenuType.create(GasFlareMenu::new));

    public static final RegistryObject<MenuType<PyroOvenMenu>> PYRO_OVEN =
            MENUS.register("pyro_oven", () -> IForgeMenuType.create(PyroOvenMenu::new));

    public static final RegistryObject<MenuType<AshpitMenu>> ASHPIT =
            MENUS.register("ashpit", () -> IForgeMenuType.create(AshpitMenu::new));

    public static final RegistryObject<MenuType<FireboxHeaterMenu>> FIREBOX_HEATER =
            MENUS.register("firebox_heater", () -> IForgeMenuType.create(FireboxHeaterMenu::new));

    public static final RegistryObject<MenuType<OilburnerMenu>> OILBURNER =
            MENUS.register("oilburner", () -> IForgeMenuType.create(OilburnerMenu::new));

    public static final RegistryObject<MenuType<HeaterHeatexMenu>> HEATER_HEATEX =
            MENUS.register("heater_heatex", () -> IForgeMenuType.create(HeaterHeatexMenu::new));

    public static final RegistryObject<MenuType<FluidTankMenu>> FLUID_TANK =
            MENUS.register("fluid_tank", () -> IForgeMenuType.create(FluidTankMenu::new));

    public static final RegistryObject<MenuType<FluidPumpMenu>> FLOW_CONTROL_PUMP =
            MENUS.register("flow_control_pump", () -> IForgeMenuType.create(FluidPumpMenu::new));
    public static final RegistryObject<MenuType<com.hbm.ntm.menu.NetworkSeparatorMenu>> NETWORK_SEPARATOR =
            MENUS.register("network_separator", () -> IForgeMenuType.create(com.hbm.ntm.menu.NetworkSeparatorMenu::new));

    public static final RegistryObject<MenuType<FluidPumpMenu>> FLUID_PUMP =
            MENUS.register("fluid_pump", () -> IForgeMenuType.create(FluidPumpMenu::new));

    public static final RegistryObject<MenuType<PneumaticTubeMenu>> PNEUMATIC_TUBE =
            MENUS.register("pneumatic_tube", () -> IForgeMenuType.create(PneumaticTubeMenu::new));

    public static final RegistryObject<MenuType<PneumaticStorageAccessMenu>> PNEUMATIC_STORAGE_ACCESS =
            MENUS.register("pneumatic_storage_access", () -> IForgeMenuType.create(PneumaticStorageAccessMenu::new));

    public static final RegistryObject<MenuType<PneumaticStorageClutterMenu>> PNEUMATIC_STORAGE_CLUTTER =
            MENUS.register("pneumatic_storage_clutter", () -> IForgeMenuType.create(PneumaticStorageClutterMenu::new));

    public static final RegistryObject<MenuType<PneumaticStorageMonoMenu>> PNEUMATIC_STORAGE_MONO =
            MENUS.register("pneumatic_storage_mono", () -> IForgeMenuType.create(PneumaticStorageMonoMenu::new));

    public static final RegistryObject<MenuType<PneumaticStorageImporterMenu>> PNEUMATIC_STORAGE_IMPORTER =
            MENUS.register("pneumatic_storage_importer", () -> IForgeMenuType.create(PneumaticStorageImporterMenu::new));

    public static final RegistryObject<MenuType<PneumaticStorageExporterMenu>> PNEUMATIC_STORAGE_EXPORTER =
            MENUS.register("pneumatic_storage_exporter", () -> IForgeMenuType.create(PneumaticStorageExporterMenu::new));

    public static final RegistryObject<MenuType<RemoteFluidMachineMenu>> REMOTE_FLUID_MACHINE =
            MENUS.register("remote_fluid_machine", () -> IForgeMenuType.create(RemoteFluidMachineMenu::new));

    public static final RegistryObject<MenuType<MachineBatteryMenu>> MACHINE_BATTERY =
            MENUS.register("machine_battery", () -> IForgeMenuType.create(MachineBatteryMenu::new));

    public static final RegistryObject<MenuType<MachineBatterySocketMenu>> MACHINE_BATTERY_SOCKET =
            MENUS.register("machine_battery_socket", () -> IForgeMenuType.create(MachineBatterySocketMenu::new));

    public static final RegistryObject<MenuType<CrateMenu>> STORAGE_CRATE =
            MENUS.register("storage_crate", () -> IForgeMenuType.create(CrateMenu::new));

    public static final RegistryObject<MenuType<HeldCrateMenu>> HELD_STORAGE_CRATE =
            MENUS.register("held_storage_crate", () -> IForgeMenuType.create(HeldCrateMenu::new));

    public static final RegistryObject<MenuType<CartCrateMenu>> CART_CRATE =
            MENUS.register("cart_crate", () -> IForgeMenuType.create(CartCrateMenu::new));

    public static final RegistryObject<MenuType<CargoTramMenu>> CARGO_TRAM =
            MENUS.register("cargo_tram", () -> IForgeMenuType.create(CargoTramMenu::new));

    public static final RegistryObject<MenuType<CargoTramTrailerMenu>> CARGO_TRAM_TRAILER =
            MENUS.register("cargo_tram_trailer", () -> IForgeMenuType.create(CargoTramTrailerMenu::new));

    public static final RegistryObject<MenuType<CartDestroyerMenu>> CART_DESTROYER =
            MENUS.register("cart_destroyer", () -> IForgeMenuType.create(CartDestroyerMenu::new));

    public static final RegistryObject<MenuType<RebarPlacerMenu>> REBAR_PLACER =
            MENUS.register("rebar_placer", () -> IForgeMenuType.create(RebarPlacerMenu::new));

    public static final RegistryObject<MenuType<FileCabinetMenu>> FILE_CABINET =
            MENUS.register("file_cabinet", () -> IForgeMenuType.create(FileCabinetMenu::new));

    public static final RegistryObject<MenuType<MassStorageMenu>> MASS_STORAGE =
            MENUS.register("mass_storage", () -> IForgeMenuType.create(MassStorageMenu::new));

    public static final RegistryObject<MenuType<CraneLogisticsMenu>> CRANE_LOGISTICS =
            MENUS.register("crane_logistics", () -> IForgeMenuType.create(CraneLogisticsMenu::new));
    public static final RegistryObject<MenuType<DroneLogisticsMenu>> DRONE_LOGISTICS =
            MENUS.register("drone_logistics", () -> IForgeMenuType.create(DroneLogisticsMenu::new));
    public static final RegistryObject<MenuType<DroneCrateMenu>> DRONE_CRATE =
            MENUS.register("drone_crate", () -> IForgeMenuType.create(DroneCrateMenu::new));

    public static final RegistryObject<MenuType<TurretMenu>> TURRET =
            MENUS.register("turret", () -> IForgeMenuType.create(TurretMenu::new));

    public static final RegistryObject<MenuType<NuclearDeviceMenu>> NUCLEAR_DEVICE =
            MENUS.register("nuclear_device", () -> IForgeMenuType.create(NuclearDeviceMenu::new));

    public static final RegistryObject<MenuType<CustomNukeMenu>> CUSTOM_NUKE =
            MENUS.register("custom_nuke", () -> IForgeMenuType.create(CustomNukeMenu::new));

    public static final RegistryObject<MenuType<BombMultiMenu>> BOMB_MULTI =
            MENUS.register("bomb_multi", () -> IForgeMenuType.create(BombMultiMenu::new));

    public static final RegistryObject<MenuType<BalefireBombMenu>> BALEFIRE_BOMB =
            MENUS.register("balefire_bomb", () -> IForgeMenuType.create(BalefireBombMenu::new));

    public static final RegistryObject<MenuType<RadarMenu>> RADAR =
            MENUS.register("radar", () -> IForgeMenuType.create(RadarMenu::new));

    public static final RegistryObject<MenuType<SatelliteLinkerMenu>> SATELLITE_LINKER =
            MENUS.register("satellite_linker", () -> IForgeMenuType.create(SatelliteLinkerMenu::new));

    public static final RegistryObject<MenuType<SatelliteDockMenu>> SATELLITE_DOCK =
            MENUS.register("satellite_dock", () -> IForgeMenuType.create(SatelliteDockMenu::new));

    public static final RegistryObject<MenuType<SoyuzCapsuleMenu>> SOYUZ_CAPSULE =
            MENUS.register("soyuz_capsule", () -> IForgeMenuType.create(SoyuzCapsuleMenu::new));

    public static final RegistryObject<MenuType<SoyuzLauncherMenu>> SOYUZ_LAUNCHER =
            MENUS.register("soyuz_launcher", () -> IForgeMenuType.create(SoyuzLauncherMenu::new));

    public static final RegistryObject<MenuType<LaunchPadMenu>> LAUNCH_PAD =
            MENUS.register("launch_pad", () -> IForgeMenuType.create(LaunchPadMenu::new));

    public static final RegistryObject<MenuType<RustedLaunchPadMenu>> LAUNCH_PAD_RUSTED =
            MENUS.register("launch_pad_rusted", () -> IForgeMenuType.create(RustedLaunchPadMenu::new));

    public static final RegistryObject<MenuType<LaunchTableMenu>> LAUNCH_TABLE =
            MENUS.register("launch_table", () -> IForgeMenuType.create(LaunchTableMenu::new));

    public static final RegistryObject<MenuType<CompactLauncherMenu>> COMPACT_LAUNCHER =
            MENUS.register("compact_launcher", () -> IForgeMenuType.create(CompactLauncherMenu::new));

    public static final RegistryObject<MenuType<MissileAssemblyMenu>> MISSILE_ASSEMBLY =
            MENUS.register("missile_assembly", () -> IForgeMenuType.create(MissileAssemblyMenu::new));

    public static final RegistryObject<MenuType<ParticleAcceleratorMenu>> PARTICLE_ACCELERATOR =
            MENUS.register("particle_accelerator", () -> IForgeMenuType.create(ParticleAcceleratorMenu::new));

    public static final RegistryObject<MenuType<ToolAbilityMenu>> TOOL_ABILITY =
            MENUS.register("tool_ability", () -> IForgeMenuType.create(ToolAbilityMenu::new));

    public static final RegistryObject<MenuType<CableDiodeMenu>> CABLE_DIODE =
            MENUS.register("cable_diode", () -> IForgeMenuType.create(CableDiodeMenu::new));

    public static final RegistryObject<MenuType<RadioTorchMenu>> RADIO_TORCH =
            MENUS.register("radio_torch", () -> IForgeMenuType.create(RadioTorchMenu::new));

    public static final RegistryObject<MenuType<RadioAutocalMenu>> RADIO_AUTOCAL =
            MENUS.register("radio_autocal", () -> IForgeMenuType.create(RadioAutocalMenu::new));

    public static final RegistryObject<MenuType<RadioTelexMenu>> RADIO_TELEX =
            MENUS.register("radio_telex", () -> IForgeMenuType.create(RadioTelexMenu::new));

    public static final RegistryObject<MenuType<RadioReceiverMenu>> RADIO_RECEIVER =
            MENUS.register("radio_receiver", () -> IForgeMenuType.create(RadioReceiverMenu::new));

    public static final RegistryObject<MenuType<RBMKPanelMenu>> RBMK_PANEL =
            MENUS.register("rbmk_panel", () -> IForgeMenuType.create(RBMKPanelMenu::new));

    public static final RegistryObject<MenuType<RBMKConsoleMenu>> RBMK_CONSOLE =
            MENUS.register("rbmk_console", () -> IForgeMenuType.create(RBMKConsoleMenu::new));

    public static final RegistryObject<MenuType<RBMKRodMenu>> RBMK_ROD =
            MENUS.register("rbmk_rod", () -> IForgeMenuType.create(RBMKRodMenu::new));

    public static final RegistryObject<MenuType<RBMKControlMenu>> RBMK_CONTROL =
            MENUS.register("rbmk_control", () -> IForgeMenuType.create(RBMKControlMenu::new));

    public static final RegistryObject<MenuType<RBMKControlAutoMenu>> RBMK_CONTROL_AUTO =
            MENUS.register("rbmk_control_auto", () -> IForgeMenuType.create(RBMKControlAutoMenu::new));

    public static final RegistryObject<MenuType<RBMKHeaterMenu>> RBMK_HEATER =
            MENUS.register("rbmk_heater", () -> IForgeMenuType.create(RBMKHeaterMenu::new));

    public static final RegistryObject<MenuType<RBMKBoilerMenu>> RBMK_BOILER =
            MENUS.register("rbmk_boiler", () -> IForgeMenuType.create(RBMKBoilerMenu::new));

    public static final RegistryObject<MenuType<RBMKStorageMenu>> RBMK_STORAGE =
            MENUS.register("rbmk_storage", () -> IForgeMenuType.create(RBMKStorageMenu::new));

    public static final RegistryObject<MenuType<RBMKOutgasserMenu>> RBMK_OUTGASSER =
            MENUS.register("rbmk_outgasser", () -> IForgeMenuType.create(RBMKOutgasserMenu::new));

    public static final RegistryObject<MenuType<RBMKAutoloaderMenu>> RBMK_AUTOLOADER =
            MENUS.register("rbmk_autoloader", () -> IForgeMenuType.create(RBMKAutoloaderMenu::new));

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
    }

    private ModMenuTypes() {
    }
}
