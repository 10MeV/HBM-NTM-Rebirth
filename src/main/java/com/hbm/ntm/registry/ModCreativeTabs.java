package com.hbm.ntm.registry;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacySellafieldBlock;
import com.hbm.ntm.block.LegacySellafieldSlakedBlock;
import com.hbm.ntm.energy.HbmBatteryItem;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.item.BedrockOreFragmentItem;
import com.hbm.ntm.item.BedrockOreItem;
import com.hbm.ntm.item.DroneItem;
import com.hbm.ntm.item.DepletedFuelItem;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.item.FluidPipeBlockItem;
import com.hbm.ntm.item.FluidDuctVariantBlockItem;
import com.hbm.ntm.item.HbmFluidContainerItem;
import com.hbm.ntm.item.HbmInfiniteFluidItem;
import com.hbm.ntm.item.ICFPelletItem;
import com.hbm.ntm.item.ItemBlueprints;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.FoundryScrapsItem;
import com.hbm.ntm.item.LegacyTemFlakesItem;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.item.CrashedBombBlockItem;
import com.hbm.ntm.item.LegacyStateMultiblockBlockItem;
import com.hbm.ntm.item.Mk2PileDeviceBlockItem;
import com.hbm.ntm.item.MarshmallowItem;
import com.hbm.ntm.item.NuclearWasteItem;
import com.hbm.ntm.item.RBMKPelletItem;
import com.hbm.ntm.item.SirenCassetteItem;
import com.hbm.ntm.item.TrinketBlockItem;
import com.hbm.ntm.item.UniversalGrenadeItem;
import com.hbm.ntm.satellite.SoyuzRocketItem;
import com.hbm.ntm.satellite.SatelliteItem;
import java.util.ArrayList;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    private static List<String> blueprintPools = List.of();

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HbmNtm.MOD_ID);

    public static final RegistryObject<CreativeModeTab> PARTS = CREATIVE_TABS.register("parts",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.parts"))
                    .icon(() -> ModItems.URANIUM_INGOT.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                        dedupedOutput.accept(ModItems.SWARM_MEMBER.get());
                        ModItems.PARTS_TAB_ITEMS.forEach(item -> {
                            if (item.get() instanceof DepletedFuelItem depletedFuel) {
                                DepletedFuelItem.addCreativeStacks(dedupedOutput, depletedFuel);
                            } else if (item.get() instanceof NuclearWasteItem waste) {
                                NuclearWasteItem.addCreativeStacks(dedupedOutput, waste);
                            } else if (item.get() instanceof FoundryScrapsItem scraps) {
                                FoundryScrapsItem.addCreativeStacks(dedupedOutput, scraps);
                            } else if (item.get() instanceof BedrockOreItem) {
                                BedrockOreItem.addCreativeStacks(dedupedOutput);
                            } else if (item.get() instanceof BedrockOreFragmentItem) {
                                BedrockOreFragmentItem.addCreativeStacks(dedupedOutput);
                            } else {
                                dedupedOutput.accept(item.get());
                            }
                        });
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> MACHINES = CREATIVE_TABS.register("machines",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.machines"))
                    .icon(() -> ModBlocks.MACHINE_PRESS.get().asItem().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                          dedupedOutput.accept(ModBlocks.BLACK_HOLE_COMPRESSOR.get());
                          dedupedOutput.accept(ModBlocks.EUV_LITHOGRAPHY.get());
                          java.util.List.of(ModBlocks.SILICON_CRYSTAL_GROWER, ModBlocks.WAFER_SAW,
                                  ModBlocks.WAFER_DICER, ModBlocks.ULTRAPURE_WATER_MACHINE)
                                  .forEach(block -> dedupedOutput.accept(block.get()));
                          java.util.List.of(ModBlocks.DYSON_LAUNCHER, ModBlocks.DYSON_RECEIVER, ModBlocks.DYSON_CONVERTER_HE, ModBlocks.DYSON_CONVERTER_TU)
                                  .forEach(block -> dedupedOutput.accept(block.get()));
                          ModBlocks.MACHINE_TAB_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                          ModBlocks.MACHINE_TAB_EXTRA_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                          ModBlocks.TRANSPORT_TAB_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                        if (ModItems.CONVEYOR_WAND.get() instanceof ConveyorWandItem conveyorWand) {
                            ConveyorWandItem.addCreativeStacks(dedupedOutput, conveyorWand);
                        }
                        if (ModItems.DRONE.get() instanceof DroneItem drone) {
                            for (DroneItem.DroneType type : DroneItem.DroneType.values()) {
                                dedupedOutput.accept(DroneItem.withType(new ItemStack(drone), type));
                            }
                        }
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> CONSUMABLES = CREATIVE_TABS.register("consumables",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.consumables"))
                    .icon(() -> ModItems.GEIGER_COUNTER.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                        dedupedOutput.accept(ModItems.BUTTER.get());
                        ModItems.CONSUMABLE_TAB_ITEMS.forEach(item -> {
                            if (item.get() instanceof HbmBatteryItem battery) {
                                battery.addCreativeStacks(dedupedOutput, item.get().getDefaultInstance());
                            } else if (item.get() instanceof LegacyTemFlakesItem) {
                                LegacyTemFlakesItem.addCreativeStacks(dedupedOutput, item.get());
                            } else if (item.get() instanceof MarshmallowItem) {
                                MarshmallowItem.addCreativeStacks(dedupedOutput, item.get());
                            } else {
                                dedupedOutput.accept(item.get());
                            }
                        });
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> CONTROL = CREATIVE_TABS.register("control",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.control"))
                    .icon(() -> ModItems.legacyItem("plate_fuel_u235").get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                        ModItems.CONTROL_TAB_ITEMS.forEach(item -> acceptItem(dedupedOutput, item));
                        ModItems.CONTROL_FLUID_ITEMS.forEach(item -> acceptItem(dedupedOutput, item));
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> BLOCKS = CREATIVE_TABS.register("blocks",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.blocks"))
                    .icon(() -> ModBlocks.WASTE_EARTH.get().asItem().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                        ModBlocks.BLOCK_TAB_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                        ModBlocks.LEGACY_STAIRS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                        ModBlocks.LEGACY_SLABS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> NUKES = CREATIVE_TABS.register("nukes",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.nukes"))
                    .icon(() -> ModBlocks.NUKE_GADGET.get().asItem().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                        ModBlocks.NUKE_TAB_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                        ModItems.NUKE_TAB_ITEMS.forEach(item -> dedupedOutput.accept(item.get()));
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> WEAPONS = CREATIVE_TABS.register("weapons",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.weapons"))
                    .icon(() -> ModItems.AMMO_STANDARD_G12.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        CreativeModeTab.Output dedupedOutput = deduplicating(output);
                        ModItems.WEAPON_TAB_ITEMS.forEach(item -> acceptItem(dedupedOutput, item));
                        ModBlocks.TURRET_TAB_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
                    })
                    .build());

    public static final RegistryObject<CreativeModeTab> MISSILES = CREATIVE_TABS.register("missiles",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.hbm_ntm_rebirth.missiles"))
                    // MissileTab#getTabIconItem used missile_nuclear whenever the registry was ready.
                    .icon(() -> ModItems.MISSILE_NUCLEAR.get().getDefaultInstance())
                    .displayItems((parameters, output) -> populateMissileTabContents(output))
                    .build());

    /**
     * Produces the complete legacy MissileTab item sequence. Kept separate from
     * Forge's client-side tab cache so the authoritative generator can also be
     * verified on the dedicated GameTest server.
     */
    public static void populateMissileTabContents(CreativeModeTab.Output output) {
        CreativeModeTab.Output dedupedOutput = deduplicating(output);
        dedupedOutput.accept(ModItems.SAT_DYSON_RELAY.get());
        ModItems.MISSILE_TAB_ITEMS.forEach(item -> acceptItem(dedupedOutput, item));
        ModItems.SATELLITE_TAB_ITEMS.forEach(item -> acceptItem(dedupedOutput, item));
        ModBlocks.SATELLITE_TAB_BLOCKS.forEach(block -> acceptBlockItem(dedupedOutput, block.get().asItem()));
        // MissileTab first delegated all normal missile-tab content to
        // CreativeTabs, including every mp_* component. Its nine named
        // custom missiles were then manually appended at the very end.
        ModItems.MISSILE_PART_ITEMS.forEach(item -> acceptItem(dedupedOutput, item));
        ModItems.legacyMissileCreativePresets().forEach(dedupedOutput::accept);
    }

    public static void register(IEventBus modBus) {
        CREATIVE_TABS.register(modBus);
        modBus.addListener(ModCreativeTabs::populateVanillaTabs);
    }

    public static void updateBlueprintPools(List<String> pools) {
        if (blueprintPools.equals(pools)) {
            return;
        }
        blueprintPools = List.copyOf(pools);
        // Vanilla's tab cache only tracks flags, permissions and registries.
        // Let its next refresh rebuild both the category and the search index.
        CreativeModeTabs.CACHED_PARAMETERS = null;
    }

    private static void populateVanillaTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.SPAWN_EGGS)) {
            ModItems.MOB_SPAWN_EGGS.forEach(item -> event.accept(item.get()));
        } else if (event.getTabKey().equals(CreativeModeTabs.COMBAT)) {
            ModItems.VANILLA_COMBAT_ITEMS.forEach(item -> acceptItem(event, item));
        } else if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            acceptItem(event, ModItems.BALEFIRE_AND_STEEL);
        }
    }

    private static void acceptBlockItem(CreativeModeTab.Output output, Item item) {
        if (item == Items.AIR || item == ModBlocks.PILE_BLOCK.get().asItem()) {
            return;
        }
        if (item instanceof TrinketBlockItem trinket) {
            TrinketBlockItem.addCreativeStacks(output, trinket);
        } else if (item instanceof CrashedBombBlockItem crashedBomb) {
            crashedBomb.addCreativeStacks(output);
        } else if (item instanceof LegacyStateMultiblockBlockItem stateItem) {
            stateItem.addCreativeStacks(output);
        } else if (item instanceof LegacyStateBlockItem stateItem) {
            if (stateItem.getBlock() instanceof LegacySellafieldBlock
                    || stateItem.getBlock() instanceof LegacySellafieldSlakedBlock) {
                // Show one entry per Sellafield block; retain all world/NBT levels.
                output.accept(stateItem.getDefaultInstance());
            } else {
                stateItem.addCreativeStacks(output);
            }
        } else if (item instanceof Mk2PileDeviceBlockItem pileDevice) {
            pileDevice.addCreativeStacks(output);
        } else if (item instanceof FluidDuctVariantBlockItem duct) {
            duct.addCreativeStacks(output);
        } else {
            acceptSingleStack(output, item);
        }
    }

    private static void acceptItem(CreativeModeTab.Output output, RegistryObject<? extends Item> item) {
        if (item.get() instanceof ItemBlueprints) {
            blueprintPools.forEach(pool -> output.accept(ItemBlueprints.make(pool)));
        } else if (item.get() instanceof com.hbm.ntm.item.Mk2PileRodItem pileRod) {
            pileRod.addCreativeStacks(output);
        } else if (item.get() instanceof HbmBatteryItem battery) {
            battery.addCreativeStacks(output, item.get().getDefaultInstance());
        } else if (item.get() instanceof FluidIdentifierItem identifier) {
            identifier.addCreativeStacks(output);
        } else if (item.get() instanceof FluidPipeBlockItem pipe) {
            pipe.addCreativeStacks(output);
        } else if (item.get() instanceof HbmInfiniteFluidItem) {
            output.accept(item.get().getDefaultInstance());
        } else if (item.get() instanceof HbmFluidContainerItem container) {
            container.addCreativeStacks(output);
        } else if (item.get() instanceof FoundryMoldItem mold) {
            FoundryMoldItem.addCreativeStacks(output, mold);
        } else if (item.get() instanceof FoundryScrapsItem scraps) {
            FoundryScrapsItem.addCreativeStacks(output, scraps);
        } else if (item.get() instanceof NuclearWasteItem waste) {
            NuclearWasteItem.addCreativeStacks(output, waste);
        } else if (item.get() instanceof RBMKPelletItem pellet) {
            RBMKPelletItem.addCreativeStacks(output, pellet);
        } else if (item.get() instanceof ICFPelletItem) {
            ICFPelletItem.addCreativeStacks(output);
        } else if (item.get() instanceof SirenCassetteItem cassette) {
            SirenCassetteItem.addCreativeStacks(output, cassette);
        } else if (item.get() instanceof SatelliteItem satellite) {
            satellite.addCreativeStacks(output);
        } else if (item.get() instanceof SoyuzRocketItem soyuz) {
            SoyuzRocketItem.addCreativeStacks(output, soyuz);
        } else if (item.get() instanceof UniversalGrenadeItem) {
            UniversalGrenadeItem.addCreativeStacks(output);
        } else {
            acceptSingleStack(output, item.get());
        }
    }

    private static void acceptSingleStack(CreativeModeTab.Output output, Item item) {
        ItemStack stack = item.getDefaultInstance();
        if (stack.isEmpty()) {
            return;
        }
        stack.setCount(1);
        output.accept(stack);
    }

    private static CreativeModeTab.Output deduplicating(CreativeModeTab.Output output) {
        Map<Item, List<ItemStack>> accepted = new IdentityHashMap<>();
        return new CreativeModeTab.Output() {
            @Override
            public void accept(ItemStack stack, CreativeModeTab.TabVisibility visibility) {
                if (stack.isEmpty()) {
                    return;
                }
                ItemStack normalized = stack.copy();
                normalized.setCount(1);
                List<ItemStack> variants = accepted.computeIfAbsent(stack.getItem(), ignored -> new ArrayList<>());
                for (ItemStack previous : variants) {
                    if (ItemStack.matches(previous, normalized)) {
                        return;
                    }
                }
                variants.add(normalized.copy());
                output.accept(stack, visibility);
            }
        };
    }

    private ModCreativeTabs() {
    }
}
