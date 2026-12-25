package com.hbm.ntm.development;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.datagen.HbmDataGenerators;
import java.util.Arrays;
import net.minecraft.gametest.framework.GameTest;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static com.hbm.ntm.HbmNtm.LOGGER;
import com.hbm.ntm.gametest.EnergyMk2GameTests;
import com.hbm.ntm.gametest.LemegetonGameTests;
import com.hbm.ntm.gametest.MaterialGameTests;
import com.hbm.ntm.gametest.ConveyorGameTests;
import com.hbm.ntm.gametest.DroneLogisticsGameTests;
import com.hbm.ntm.gametest.AbilityGameTests;
import com.hbm.ntm.gametest.OilSpotGameTests;
import com.hbm.ntm.gametest.Mk2PileGameTests;
import com.hbm.ntm.gametest.LegacySurfacePlantGameTests;
import com.hbm.ntm.gametest.RuntimeLifecycleGameTests;
import com.hbm.ntm.gametest.BulletRuntimeGameTests;
import com.hbm.ntm.gametest.RBMKConsoleGameTests;
import com.hbm.ntm.gametest.RBMKNeutronGameTests;
import com.hbm.ntm.gametest.RBMKFluidGameTests;
import com.hbm.ntm.gametest.ICFGameTests;

/** Development event subscribers, retained in source but omitted from production jars. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HbmDevelopmentEvents {
    private HbmDevelopmentEvents() { }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        HbmDataGenerators.gatherData(event);
    }

    /**
     * Registers the ordinary complete suite by default.  The property is set
     * only by opt-in dedicated GameTest run profiles; it never changes normal
     * game or default GameTest behaviour.
     */
    @SubscribeEvent
    public static void registerGameTests(RegisterGameTestsEvent event) {
        String namedTests = System.getProperty("hbm_ntm.gametest.names", "");
        if (!namedTests.isBlank()) {
            java.util.Set<String> names = Arrays.stream(namedTests.split(","))
                    .map(String::strip).map(name -> name.toLowerCase(java.util.Locale.ROOT))
                    .collect(java.util.stream.Collectors.toSet());
            java.util.Set<String> registered = new java.util.HashSet<>();
            for (Class<?> suite : java.util.List.of(EnergyMk2GameTests.class, ConveyorGameTests.class,
                    com.hbm.ntm.gametest.ArmorFallGameTests.class,
                    com.hbm.ntm.gametest.JetpackLandingGameTests.class,
                    com.hbm.ntm.gametest.RadiationHudGameTests.class,
                    com.hbm.ntm.gametest.RecipeSyncGameTests.class,
                    com.hbm.ntm.gametest.IngredientMatchingGameTests.class,
                    com.hbm.ntm.gametest.TagOutputShapelessGameTests.class,
                    com.hbm.ntm.gametest.RecipeOutputContextGameTests.class,
                    com.hbm.ntm.gametest.RecipeDisplayReadGameTests.class,
                    com.hbm.ntm.gametest.ForgeEnergyCableGameTests.class,
                    com.hbm.ntm.gametest.ForgeFluidPipeGameTests.class,
                    com.hbm.ntm.gametest.ForgeFluidIoGameTests.class,
                    com.hbm.ntm.gametest.ForgeFluidPassiveGameTests.class,
                    com.hbm.ntm.gametest.CraneCompletionGameTests.class,
                    com.hbm.ntm.gametest.ConveyorConsumerCompletionGameTests.class,
                    com.hbm.ntm.gametest.PneumaticPipeAnchorGameTests.class,
                    com.hbm.ntm.gametest.PneumaticStorageCompletionGameTests.class,
                    com.hbm.ntm.gametest.PneumaticLibraryCompletionGameTests.class,
                    com.hbm.ntm.gametest.PneumaticMetadataCompletionGameTests.class,
                    BulletRuntimeGameTests.class, MaterialGameTests.class, LemegetonGameTests.class,
                    DroneLogisticsGameTests.class, AbilityGameTests.class, com.hbm.ntm.gametest.AbilityAreaGameTests.class,
                    com.hbm.ntm.gametest.AbilityWeaponGameTests.class,
                    com.hbm.ntm.gametest.AbilityToolGameTests.class,
                    com.hbm.ntm.gametest.DepthRockGameTests.class,
                    com.hbm.ntm.gametest.DepthRockExplosionGameTests.class,
                    com.hbm.ntm.gametest.NuclearConversionGameTests.class,
                    com.hbm.ntm.gametest.AlexandriteWorldgenGameTests.class,
                    com.hbm.ntm.gametest.WorldgenNoiseGameTests.class,
                    com.hbm.ntm.gametest.DudWorldgenGameTests.class,
                    com.hbm.ntm.gametest.NaturalOreCaveGameTests.class,
                    com.hbm.ntm.gametest.NetherOreGameTests.class,
                    com.hbm.ntm.gametest.NetherDepthGameTests.class,
                    com.hbm.ntm.gametest.ColtanWorldgenGameTests.class,
                    OilSpotGameTests.class, Mk2PileGameTests.class,
                    LegacySurfacePlantGameTests.class, RuntimeLifecycleGameTests.class,
                    com.hbm.ntm.gametest.TurbofanGameTests.class, RBMKConsoleGameTests.class,
                    RBMKNeutronGameTests.class, RBMKFluidGameTests.class, ICFGameTests.class, com.hbm.ntm.gametest.PollutionGameTests.class,
                    com.hbm.ntm.gametest.AutocalGameTests.class,
                    com.hbm.ntm.gametest.NetworkControlGameTests.class,
                    com.hbm.ntm.gametest.PanelRadioGameTests.class,
                    com.hbm.ntm.gametest.RadioTorchControlGameTests.class,
                    com.hbm.ntm.gametest.ParityRepairGameTests.class,
                    com.hbm.ntm.gametest.NuclearProductionIoGameTests.class,
                    com.hbm.ntm.gametest.SteamPowerIoGameTests.class,
                    com.hbm.ntm.gametest.MetallurgyIoGameTests.class,
                    com.hbm.ntm.gametest.ArcWelderLifecycleGameTests.class,
                    com.hbm.ntm.gametest.IndustrialRecipeTransferGameTests.class,
                    com.hbm.ntm.gametest.ProductionProcessingIoGameTests.class,
                    com.hbm.ntm.gametest.MachineUpgradeRegressionGameTests.class,
                    com.hbm.ntm.gametest.MachineUpgradeCoverageGameTests.class,
                    com.hbm.ntm.gametest.CleanroomGameTests.class,
                    com.hbm.ntm.gametest.DysonGameTests.class,
                    com.hbm.ntm.gametest.BlackHoleCompressorGameTests.class,
                    com.hbm.ntm.gametest.EuvLithographyGameTests.class,
                    com.hbm.ntm.gametest.SemiconductorMachineGameTests.class,
                    com.hbm.ntm.gametest.SemiconductorSlotGameTests.class,
                    com.hbm.ntm.gametest.SemiconductorTransferGameTests.class,
                    com.hbm.ntm.gametest.SemiconductorCycleGameTests.class,
                    com.hbm.ntm.gametest.SemiconductorProductionGameTests.class,
                    com.hbm.ntm.gametest.UltrapureWaterGameTests.class,
                    com.hbm.ntm.gametest.CleanroomPercentageGameTests.class,
                    com.hbm.ntm.gametest.CleanroomLifecycleGameTests.class,
                    com.hbm.ntm.gametest.ConcreteBrickGameTests.class,
                    com.hbm.ntm.gametest.CleanroomDoorStressGameTests.class,
                    com.hbm.ntm.gametest.CleanroomPerformanceGameTests.class,
                    com.hbm.ntm.gametest.CleanroomOptimizationGameTests.class,
                    com.hbm.ntm.gametest.CleanroomAsyncGameTests.class,
                    com.hbm.ntm.gametest.CleanroomAsyncPerformanceGameTests.class,
                    com.hbm.ntm.gametest.CleanroomPairedPerformanceGameTests.class,
                    com.hbm.ntm.gametest.AllBlockMiningGameTests.class,
                    com.hbm.ntm.gametest.AutomaticMiningDropGameTests.class,
                    com.hbm.ntm.gametest.AllBlockLootGameTests.class,
                    com.hbm.ntm.gametest.SpecialRemovalGameTests.class,
                    com.hbm.ntm.gametest.AllBlockHarvestGameTests.class,
                    com.hbm.ntm.gametest.FallingMiningDropGameTests.class,
                    com.hbm.ntm.gametest.ExcavatorSilkLootGameTests.class,
                    com.hbm.ntm.gametest.ReviewedLootDatagenGameTests.class,
                    com.hbm.ntm.gametest.ModernVanillaMiningLootGameTests.class,
                    com.hbm.ntm.gametest.OrdinaryLootClosureGameTests.class)) {
                Arrays.stream(suite.getDeclaredMethods())
                        .filter(method -> method.getAnnotation(GameTest.class) != null
                                && names.contains(method.getName().toLowerCase(java.util.Locale.ROOT)))
                        .forEach(method -> {
                            event.register(method);
                            registered.add(method.getName().toLowerCase(java.util.Locale.ROOT));
                        });
            }
            if (!registered.containsAll(names)) {
                names.removeAll(registered);
                throw new IllegalArgumentException("Unknown requested GameTests: " + names);
            }
            LOGGER.info("Registered {} explicitly requested regression GameTests.", registered.size());
            return;
        }
        if (Boolean.getBoolean("hbm_ntm.gametest.turbofanOnly")) {
            com.hbm.ntm.gametest.TurbofanGameTests.register(event);
            return;
        }
        if (Boolean.getBoolean("hbm_ntm.gametest.bulletOnly")) {
            BulletRuntimeGameTests.register(event);
            LOGGER.info("Registered only bullet runtime GameTests for this opt-in verification run.");
            return;
        }
        if (Boolean.getBoolean("hbm_ntm.gametest.rbmkNeutronOnly")) {
            RBMKNeutronGameTests.register(event);
            LOGGER.info("Registered only RBMK neutron GameTests for this opt-in verification run.");
            return;
        }

        if (Boolean.getBoolean("hbm_ntm.gametest.icfOnly")) {
            ICFGameTests.register(event);
            LOGGER.info("Registered only ICF linkage GameTests for this opt-in verification run.");
            return;
        }

        if (Boolean.getBoolean("hbm_ntm.gametest.materialOnly")) {
            MaterialGameTests.register(event);
            LOGGER.info("Registered only material GameTest batches for this opt-in verification run.");
            return;
        }

        if (Boolean.getBoolean("hbm_ntm.gametest.surfacePlantsOnly")) {
            LegacySurfacePlantGameTests.register(event);
            LOGGER.info("Registered only legacy surface-plant GameTest batches for this opt-in verification run.");
            return;
        }

        if (Boolean.getBoolean("hbm_ntm.gametest.missileOnly")) {
            Arrays.stream(EnergyMk2GameTests.class.getDeclaredMethods())
                    .filter(method -> {
                        GameTest gameTest = method.getAnnotation(GameTest.class);
                        return gameTest != null && gameTest.batch().startsWith("missile");
                    })
                    .forEach(event::register);
            LOGGER.info("Registered only missile GameTest batches for this opt-in verification run.");
            return;
        }

        if (Boolean.getBoolean("hbm_ntm.gametest.oreSlopperOnly")) {
            Arrays.stream(EnergyMk2GameTests.class.getDeclaredMethods())
                    .filter(method -> method.getAnnotation(GameTest.class) != null
                            && method.getName().toLowerCase(java.util.Locale.ROOT).contains("oreslopper"))
                    .forEach(event::register);
            LOGGER.info("Registered only Ore Slopper GameTests for this opt-in verification run.");
            return;
        }

        EnergyMk2GameTests.register(event);
        event.register(com.hbm.ntm.gametest.ArmorFallGameTests.class);
        event.register(com.hbm.ntm.gametest.JetpackLandingGameTests.class);
        event.register(com.hbm.ntm.gametest.RadiationHudGameTests.class);
        event.register(com.hbm.ntm.gametest.RecipeSyncGameTests.class);
        event.register(com.hbm.ntm.gametest.IngredientMatchingGameTests.class);
        event.register(com.hbm.ntm.gametest.TagOutputShapelessGameTests.class);
        event.register(com.hbm.ntm.gametest.RecipeOutputContextGameTests.class);
        event.register(com.hbm.ntm.gametest.RecipeDisplayReadGameTests.class);
        com.hbm.ntm.gametest.ForgeEnergyCableGameTests.register(event);
        com.hbm.ntm.gametest.ForgeFluidPipeGameTests.register(event);
        com.hbm.ntm.gametest.ForgeFluidIoGameTests.register(event);
        com.hbm.ntm.gametest.ForgeFluidPassiveGameTests.register(event);
        event.register(com.hbm.ntm.gametest.NuclearConversionGameTests.class);
        event.register(com.hbm.ntm.gametest.CraneCompletionGameTests.class);
        event.register(com.hbm.ntm.gametest.ConveyorConsumerCompletionGameTests.class);
        event.register(com.hbm.ntm.gametest.PneumaticPipeAnchorGameTests.class);
        event.register(com.hbm.ntm.gametest.PneumaticStorageCompletionGameTests.class);
        event.register(com.hbm.ntm.gametest.PneumaticLibraryCompletionGameTests.class);
        event.register(com.hbm.ntm.gametest.PneumaticMetadataCompletionGameTests.class);
        event.register(com.hbm.ntm.gametest.CleanroomGameTests.class);
        event.register(com.hbm.ntm.gametest.DysonGameTests.class);
        event.register(com.hbm.ntm.gametest.BlackHoleCompressorGameTests.class);
        event.register(com.hbm.ntm.gametest.SemiconductorMachineGameTests.class);
        event.register(com.hbm.ntm.gametest.SemiconductorSlotGameTests.class);
        event.register(com.hbm.ntm.gametest.SemiconductorTransferGameTests.class);
        event.register(com.hbm.ntm.gametest.SemiconductorCycleGameTests.class);
        event.register(com.hbm.ntm.gametest.SemiconductorProductionGameTests.class);
        event.register(com.hbm.ntm.gametest.UltrapureWaterGameTests.class);
        event.register(com.hbm.ntm.gametest.CleanroomPercentageGameTests.class);
        event.register(com.hbm.ntm.gametest.CleanroomLifecycleGameTests.class);
        event.register(com.hbm.ntm.gametest.AllBlockMiningGameTests.class);
        event.register(com.hbm.ntm.gametest.AutomaticMiningDropGameTests.class);
        event.register(com.hbm.ntm.gametest.AllBlockLootGameTests.class);
        event.register(com.hbm.ntm.gametest.SpecialRemovalGameTests.class);
        event.register(com.hbm.ntm.gametest.AllBlockHarvestGameTests.class);
        event.register(com.hbm.ntm.gametest.FallingMiningDropGameTests.class);
        event.register(com.hbm.ntm.gametest.ExcavatorSilkLootGameTests.class);
        event.register(com.hbm.ntm.gametest.ReviewedLootDatagenGameTests.class);
        event.register(com.hbm.ntm.gametest.ModernVanillaMiningLootGameTests.class);
        event.register(com.hbm.ntm.gametest.OrdinaryLootClosureGameTests.class);
        MaterialGameTests.register(event);
        LemegetonGameTests.register(event);
        ConveyorGameTests.register(event);
        DroneLogisticsGameTests.register(event);
        AbilityGameTests.register(event);
        event.register(com.hbm.ntm.gametest.AbilityAreaGameTests.class);
        event.register(com.hbm.ntm.gametest.AbilityWeaponGameTests.class);
        event.register(com.hbm.ntm.gametest.AbilityToolGameTests.class);
        event.register(com.hbm.ntm.gametest.DepthRockGameTests.class);
        event.register(com.hbm.ntm.gametest.DepthRockExplosionGameTests.class);
        event.register(com.hbm.ntm.gametest.AlexandriteWorldgenGameTests.class);
        event.register(com.hbm.ntm.gametest.WorldgenNoiseGameTests.class);
        event.register(com.hbm.ntm.gametest.DudWorldgenGameTests.class);
        event.register(com.hbm.ntm.gametest.NaturalOreCaveGameTests.class);
        event.register(com.hbm.ntm.gametest.NetherOreGameTests.class);
        event.register(com.hbm.ntm.gametest.NetherDepthGameTests.class);
        event.register(com.hbm.ntm.gametest.ColtanWorldgenGameTests.class);
        OilSpotGameTests.register(event);
        Mk2PileGameTests.register(event);
        LegacySurfacePlantGameTests.register(event);
        RuntimeLifecycleGameTests.register(event);
        com.hbm.ntm.gametest.TurbofanGameTests.register(event);
        BulletRuntimeGameTests.register(event);
        RBMKConsoleGameTests.register(event);
        RBMKNeutronGameTests.register(event);
        ICFGameTests.register(event);
        event.register(com.hbm.ntm.gametest.PollutionGameTests.class);
        event.register(com.hbm.ntm.gametest.AutocalGameTests.class);
        event.register(com.hbm.ntm.gametest.NetworkControlGameTests.class);
        event.register(com.hbm.ntm.gametest.PanelRadioGameTests.class);
        event.register(com.hbm.ntm.gametest.RadioTorchControlGameTests.class);
        event.register(com.hbm.ntm.gametest.ParityRepairGameTests.class);
        event.register(com.hbm.ntm.gametest.SteamPowerIoGameTests.class);
        event.register(com.hbm.ntm.gametest.NuclearProductionIoGameTests.class);
        event.register(com.hbm.ntm.gametest.MetallurgyIoGameTests.class);
        event.register(com.hbm.ntm.gametest.ArcWelderLifecycleGameTests.class);
        event.register(com.hbm.ntm.gametest.IndustrialRecipeTransferGameTests.class);
        event.register(com.hbm.ntm.gametest.ProductionProcessingIoGameTests.class);
        event.register(com.hbm.ntm.gametest.MachineUpgradeRegressionGameTests.class);
        event.register(com.hbm.ntm.gametest.MachineUpgradeCoverageGameTests.class);
    }

}
