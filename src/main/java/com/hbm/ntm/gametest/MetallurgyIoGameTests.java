package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.*;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModSounds;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.PWRPrinterItem;
import com.hbm.ntm.network.packet.PWRPrinterSnapshotPacket;
import com.hbm.ntm.recipe.BlastFurnaceRecipe;
import com.hbm.ntm.recipe.FuelPoolRecipes;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.ResearchReactorFuelRuntime;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

@PrefixGameTestTemplate(false)
public final class MetallurgyIoGameTests {
    private MetallurgyIoGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingMetallurgyIo", timeoutTicks = 300)
    public static void fissureSixSourceFacesAndRebarTopOnlyInputKeepCanonicalPortContracts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(521000, 180, 180000));
        level.getChunkAt(pos);
        level.getChunkAt(pos.offset(16, 0, 16));
        level.getChunkAt(pos.offset(-16, 0, -16));
        try {
            for (Direction side : Direction.values()) {
                for (int replacement = 0; replacement < 2; replacement++) {
                    level.setBlock(pos, ModBlocks.ORE_VOLCANO.get().defaultBlockState(), Block.UPDATE_ALL);
                    var fissure = (LegacyFissureBlockEntity) level.getBlockEntity(pos);
                    var connector = pos.relative(side);
                    level.setBlock(connector, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
                    var pipe = (FluidPipeBlockEntity) level.getBlockEntity(connector);
                    pipe.setFluidType(HbmFluids.LAVA);
                    pipe.refreshFluidNode();
                    HbmFluidNodespace.tick(level);
                    var sink = new HbmFluidTank(HbmFluids.LAVA, 1000);
                    var receiver = new HbmStandardFluidReceiver() {
                        public List<HbmFluidTank> getReceivingTanks() { return List.of(sink); }
                        public List<HbmFluidTank> getAllTanks() { return List.of(sink); }
                    };
                    check(HbmFluidUtil.subscribeReceiverToNetwork(level, connector, side.getOpposite(), HbmFluids.LAVA, receiver),
                            "actual lava pipe receiver on " + side);
                    LegacyFissureBlockEntity.serverTick(level, pos, fissure.getBlockState(), fissure);
                    equal(1000, fissure.lavaTank().getFill(), "source refills after advertising even initially empty output");
                    var net = HbmFluidNodespace.getNode(level, connector, HbmFluids.LAVA).getFluidNet();
                    check(net.isProvider(fissure), "canonical fissure advertises every source face " + side);
                    equal(1000, net.update(), "canonical fissure transfers exact one-tick supply " + side);
                    equal(1000, sink.getFill(), "source receiver credited exactly once");
                    equal(0, fissure.lavaTank().getFill(), "source owns one 1000 mB buffer");
                    fissure.setRemoved();
                    check(!net.isProvider(fissure), "fissure retirement removes provider roles");
                    level.removeBlock(connector, false);
                    level.removeBlock(pos, false);
                    HbmFluidNodespace.rebuildChanged(level);
                }
            }
            for (Direction side : Direction.values()) {
                level.setBlock(pos, ModBlocks.legacyBlock("rebar").get().defaultBlockState(), Block.UPDATE_ALL);
                var rebar = (RebarBlockEntity) level.getBlockEntity(pos);
                var connector = pos.relative(side);
                level.setBlock(connector, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
                var pipe = (FluidPipeBlockEntity) level.getBlockEntity(connector);
                pipe.setFluidType(HbmFluids.CONCRETE);
                pipe.refreshFluidNode();
                HbmFluidNodespace.tick(level);
                RebarBlockEntity.serverTick(level, pos, rebar.getBlockState(), rebar);
                com.hbm.ntm.uninos.networkproviders.RebarNodespace.tick(level);
                var source = new HbmFluidTank(HbmFluids.CONCRETE, 100); source.setFill(100);
                var provider = new HbmStandardFluidSender() {
                    public List<HbmFluidTank> getSendingTanks() { return List.of(source); }
                    public List<HbmFluidTank> getAllTanks() { return List.of(source); }
                };
                var net = HbmFluidNodespace.getNode(level, connector, HbmFluids.CONCRETE).getFluidNet();
                net.addProvider(provider);
                long moved = net.update();
                equal(side == Direction.UP ? 50 : 0, moved, "only top concrete port accepts source budget " + side);
                equal(side == Direction.UP ? 50 : 0, rebar.getProgress(), "no invented side/bottom credit " + side);
                check(rebar.canConnectFluid(HbmFluids.CONCRETE, side) == (side == Direction.UP)
                        && !rebar.canConnectFluid(HbmFluids.WATER, side), "rebar canonical direction/type filter");
                level.removeBlock(connector, false);
                level.removeBlock(pos, false);
                HbmFluidNodespace.rebuildChanged(level);
            }
        } finally {
            for (Direction side : Direction.values()) level.removeBlock(pos.relative(side), false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingMetallurgyIo", timeoutTicks = 600)
    public static void remainingMetallurgyRegisteredVariantsKeepPhysicalViewsBoundToTheirCore(GameTestHelper helper)
            throws ReflectiveOperationException {
        var level = helper.getLevel();
        var registryFields = List.of("SUBSTATION", "MACHINE_BATTERY_SOCKET", "STORAGE_CRATE", "SUPPLY_CRATE",
                "MISSILE_ASSEMBLY", "MULTIBLOCK_DUMMY", "CRANE_SPLITTER", "CRANE_LOGISTICS", "LIQUEFACTOR",
                "ASHPIT", "OIL_DRILL", "SOLIDIFIER", "DFC_CORE", "DFC_EMITTER", "DFC_RECEIVER", "DFC_INJECTOR",
                "DFC_STABILIZER", "FUSION_TORUS", "FUSION_KLYSTRON", "FUSION_KLYSTRON_CREATIVE", "FUSION_BREEDER",
                "FUSION_COLLECTOR", "FUSION_BOILER", "FUSION_COUPLER", "FUSION_MHDT", "FUSION_PLASMA_FORGE",
                "ICF_CONTROLLER", "PWR_CONTROLLER", "WASTE_DRUM", "STORAGE_DRUM", "CARGO_ELEVATOR", "SOLAR_MIRROR",
                "ELECTRIC_HEATER", "FIREBOX_HEATER", "OILBURNER", "FUNNEL", "KEY_FORGE", "AUTOSAW", "THRESHER",
                "ELECTRIC_FURNACE", "BRICK_FURNACE", "LEGACY_FURNACE", "COMBINATION_OVEN", "BLAST_FURNACE",
                "ROTARY_FURNACE", "BATTERY_REDD", "SAWMILL", "ARC_FURNACE", "MINING_LASER", "EXCAVATOR", "HEPHAESTUS",
                "STRAND_CASTER", "CRUCIBLE", "FOUNDRY_MOLD", "FOUNDRY_BASIN", "FOUNDRY_CHANNEL", "FOUNDRY_TANK",
                "FOUNDRY_OUTLET", "FOUNDRY_SLAGTAP", "ORE_SLOPPER", "REBAR", "LEGACY_FISSURE");
        int instances = 0;
        int physicalViews = 0;
        var lifecycleFailures = new java.util.TreeSet<String>();
        for (String registryField : registryFields) {
            var registered = (net.minecraftforge.registries.RegistryObject<?>) com.hbm.ntm.registry.ModBlockEntities.class
                    .getField(registryField).get(null);
            var type = (net.minecraft.world.level.block.entity.BlockEntityType<?>) registered.get();
            int variants = 0;
            for (var block : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues()) {
                if (!type.isValid(block.defaultBlockState())) continue;
                variants++;
                var facingProperty = block.defaultBlockState().getProperties().stream()
                        .filter(property -> property instanceof net.minecraft.world.level.block.state.properties.DirectionProperty
                                && property.getName().equals("facing"))
                        .map(property -> (net.minecraft.world.level.block.state.properties.DirectionProperty) property)
                        .findFirst().orElse(null);
                var facings = facingProperty == null ? List.of(Direction.SOUTH) : List.copyOf(facingProperty.getPossibleValues());
                for (Direction facing : facings) {
                    instances++;
                    // Reuse one unloaded-world lane rather than generating one cold region per variant.
                    var pos = helper.absolutePos(new BlockPos(520000, 180, 180000));
                    var state = block.defaultBlockState();
                    if (facingProperty != null) state = state.setValue(facingProperty, facing);
                    var layout = block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core
                            ? core.getMultiblockLayout(state, level, pos) : null;
                    level.getChunkAt(pos);
                    if (layout != null) for (var offset : layout.checkOffsets()) {
                        level.getChunkAt(pos.offset(offset));
                        level.removeBlock(pos.offset(offset), false);
                    }
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)
                        placeable.completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
                    var host = level.getBlockEntity(pos);
                    String label = registryField + " " + net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block) + " " + facing;
                    check(host != null && host.getType() == type, label + " actual registered host exists");
                    var positions = new java.util.LinkedHashSet<BlockPos>();
                    positions.add(pos);
                    if (layout != null) for (var offset : layout.offsets()) positions.add(pos.offset(offset));
                    ItemStackHandler raw = null;
                    try {
                        try {
                            Object inventory = host.getClass().getMethod("getItems").invoke(host);
                            if (inventory instanceof ItemStackHandler handler) raw = handler;
                        } catch (NoSuchMethodException ignored) { }
                        if (raw != null) for (int slot = 0; slot < raw.getSlots(); slot++) {
                            var seed = new ItemStack(Items.DIAMOND, Math.min(17, Math.max(1, raw.getSlotLimit(slot))));
                            seed.getOrCreateTag().putString("remaining_io_owner", label);
                            raw.setStackInSlot(slot, seed);
                        }
                        if (host instanceof com.hbm.ntm.fluid.HbmFluidUser fluidUser) for (var tank : fluidUser.getAllTanks()) {
                            if (tank.getTankType() == HbmFluids.NONE) tank.setTankType(HbmFluids.WATER);
                            tank.setFill(Math.min(137, tank.getMaxFill()));
                        }
                        if (host instanceof com.hbm.ntm.energy.HbmEnergyHandler energy)
                            energy.setPower(Math.min(137L, Math.max(0L, energy.getMaxPower())));
                        var itemViews = new ArrayList<IItemHandler>();
                        var fluidViews = new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
                        var energyViews = new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
                        for (var cell : positions) {
                            var target = level.getBlockEntity(cell);
                            if (target == null) continue;
                            for (Direction face : Direction.values()) {
                                target.getCapability(ForgeCapabilities.ITEM_HANDLER, face).ifPresent(itemViews::add);
                                target.getCapability(ForgeCapabilities.FLUID_HANDLER, face).ifPresent(fluidViews::add);
                                target.getCapability(ForgeCapabilities.ENERGY, face).ifPresent(energyViews::add);
                            }
                        }
                        physicalViews += itemViews.size() + fluidViews.size() + energyViews.size();
                        var offered = new ItemStack(Items.IRON_INGOT, 3);
                        offered.getOrCreateTag().putString("remaining_io_offer", label);
                        var water = new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 37);
                        var live = host.saveWithoutMetadata().copy();
                        for (var view : itemViews) for (int slot = 0; slot < view.getSlots(); slot++) {
                            view.insertItem(slot, offered.copy(), true);
                            view.extractItem(slot, 3, true);
                        }
                        for (var view : fluidViews) {
                            view.fill(water.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                            view.drain(37, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                        }
                        for (var view : energyViews) { view.receiveEnergy(37, true); view.extractEnergy(37, true); }
                        check(live.equals(host.saveWithoutMetadata()), label + " all physical simulate calls preserve owned resources");
                        host.setRemoved();
                        var retired = host.saveWithoutMetadata().copy();
                        for (var view : itemViews) for (int slot = 0; slot < view.getSlots(); slot++) {
                            check(ItemStack.matches(offered, view.insertItem(slot, offered.copy(), true))
                                    && ItemStack.matches(offered, view.insertItem(slot, offered.copy(), false))
                                    && view.extractItem(slot, 3, true).isEmpty() && view.extractItem(slot, 3, false).isEmpty(),
                                    label + " retained item view cannot access retired core");
                        }
                        for (var view : fluidViews) {
                            check(view.fill(water.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE) == 0
                                    && view.fill(water.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) == 0
                                    && view.drain(37, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE).isEmpty()
                                    && view.drain(37, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                                    label + " retained fluid view cannot access retired core");
                        }
                        for (var view : energyViews)
                            check(view.receiveEnergy(37, true) == 0 && view.receiveEnergy(37, false) == 0
                                    && view.extractEnergy(37, true) == 0 && view.extractEnergy(37, false) == 0,
                                    label + " retained energy view cannot access retired core");
                        check(retired.equals(host.saveWithoutMetadata()), label + " retired physical IO preserves owned resources");
                        host.clearRemoved();
                        host.reviveCaps();
                        int reboundViews = 0;
                        for (var cell : positions) {
                            var target = level.getBlockEntity(cell);
                            if (target == null) continue;
                            for (Direction face : Direction.values()) {
                                if (target.getCapability(ForgeCapabilities.ITEM_HANDLER, face).isPresent()) reboundViews++;
                                if (target.getCapability(ForgeCapabilities.FLUID_HANDLER, face).isPresent()) reboundViews++;
                                if (target.getCapability(ForgeCapabilities.ENERGY, face).isPresent()) reboundViews++;
                            }
                        }
                        if (reboundViews != itemViews.size() + fluidViews.size() + energyViews.size())
                            lifecycleFailures.add(label + " revived views old="
                                    + (itemViews.size() + fluidViews.size() + energyViews.size()) + " new=" + reboundViews);
                        for (var view : itemViews) for (int slot = 0; slot < view.getSlots(); slot++)
                            if (!view.extractItem(slot, 3, true).isEmpty()
                                    || !ItemStack.matches(offered, view.insertItem(slot, offered.copy(), true)))
                                lifecycleFailures.add(label + " pre-retirement item handles revive with core");
                    } finally {
                        if (raw != null) for (int slot = 0; slot < raw.getSlots(); slot++) raw.setStackInSlot(slot, ItemStack.EMPTY);
                        if (host instanceof com.hbm.ntm.fluid.HbmFluidUser fluidUser)
                            for (var tank : fluidUser.getAllTanks()) tank.setFill(0);
                        level.removeBlock(pos, false);
                        if (layout != null) for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
                    }
                }
            }
            check(variants > 0, registryField + " has at least one current registered block variant");
            System.out.println("REMAINING_METALLURGY_IO_VARIANTS " + registryField + "=" + variants);
        }
        System.out.println("REMAINING_METALLURGY_IO_INSTANCES=" + instances + " PHYSICAL_VIEWS=" + physicalViews);
        for (var failure : lifecycleFailures) System.out.println("REMAINING_METALLURGY_LIFECYCLE " + failure);
        check(lifecycleFailures.isEmpty(), "remaining metallurgy lifecycle gaps=" + lifecycleFailures.size());
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "boxcarBookForge")
    public static void boxcarBookRecipesProcessInPlasmaForgeWithExactInputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(172100, 200, 160000));
        level.getChunkAt(pos);
        var state = ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var forge = (FusionPlasmaForgeBlockEntity) level.getBlockEntity(pos);
        String[] names = {"rod_of_discord", "balefire_and_steel", "diamond_gavel", "mese_gavel"};
        int[] inputCounts = {3, 2, 4, 4};
        try {
            for (int index = 0; index < names.length; index++) {
                String name = names[index];
                var recipe = level.getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID,
                        "plasma_forge/book/" + name)).map(GenericMachineRecipe.class::cast).orElseThrow();
                check(recipe.getDuration() == 600 && recipe.getPower() == 10_000_000L
                        && recipe.getExtraData().plasmaForge().orElseThrow().ignitionTemp() == 1_000_000L
                        && recipe.getItemInputs().size() == inputCounts[index]
                        && recipe.getFluidInputs().isEmpty() && recipe.getPools().isEmpty(),
                        name + " has the confirmed parameters and no fluid or blueprint requirement");
                check(forge.selectRecipe(recipe.getInternalName()), name + " is selectable without a blueprint");
                var items = forge.getItems();
                for (int i = 0; i < recipe.getItemInputs().size(); i++) {
                    var input = recipe.getItemInputs().get(i);
                    var stack = input.displayStacks().get(0).copy();
                    stack.setCount(input.count());
                    if (stack.isDamageableItem()) {
                        stack.setDamageValue(1);
                        check(!input.test(stack), "damaged gavel cannot replace the original pristine input");
                        stack.setDamageValue(0);
                        stack.getOrCreateTag().putString("boxcar_test", "keep unrelated NBT");
                        check(input.test(stack), "pristine gavel may retain unrelated NBT");
                    }
                    int slot = FusionPlasmaForgeBlockEntity.SLOT_INPUT_START + i;
                    check(items.insertItem(slot, stack, false).isEmpty(), name + " accepts its real input slot " + i);
                }
                forge.setPower(10_000_000L);
                forge.receiveFusionPower(999_999L, 0, 0, 0, 0);
                FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
                check(!forge.didProcess() && forge.getProgress() == 0 && forge.getPower() == 10_000_000L,
                        name + " cannot start below ignition");
                int lastSlot = FusionPlasmaForgeBlockEntity.SLOT_INPUT_START + inputCounts[index] - 1;
                var last = items.extractItem(lastSlot, 64, false);
                forge.receiveFusionPower(1_000_000L, 0, 0, 0, 0);
                FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
                check(!forge.didProcess() && forge.getProgress() == 0 && forge.getPower() == 10_000_000L,
                        name + " cannot start with a missing ingredient");
                items.setStackInSlot(lastSlot, last);
                forge.setPower(9_999_999L);
                forge.receiveFusionPower(1_000_000L, 0, 0, 0, 0);
                FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
                check(!forge.didProcess() && forge.getProgress() == 0 && forge.getPower() == 9_999_999L,
                        name + " requires the full per-tick power");
                for (int tick = 0; tick < 600; tick++) {
                    forge.setPower(10_000_000L);
                    forge.receiveFusionPower(1_000_000L, 0, 0, 0, 0);
                    FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
                    check(forge.didProcess() && forge.getPower() == 0, name + " spends exactly 10M HE per tick");
                    if (tick < 599) {
                        check(items.getStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_OUTPUT).isEmpty(),
                                name + " cannot finish early");
                    }
                }
                for (int slot = FusionPlasmaForgeBlockEntity.SLOT_INPUT_START;
                        slot <= FusionPlasmaForgeBlockEntity.SLOT_INPUT_END; slot++) {
                    check(items.getStackInSlot(slot).isEmpty(), name + " consumes each ingredient exactly once");
                }
                var output = items.extractItem(FusionPlasmaForgeBlockEntity.SLOT_OUTPUT, 64, false);
                check(output.is(ModItems.legacyItem(name).get()) && output.getCount() == 1,
                        name + " delivers one real output after 600 ticks");
            }
            check(level.getRecipeManager().getAllRecipesFor(ModRecipes.PLASMA_FORGE.type().get()).stream()
                    .filter(r -> r.getId().getPath().startsWith("plasma_forge/book/")).count() == 4,
                    "only the four authorized book recipes are published");
        } finally {
            for (int slot = 0; slot < FusionPlasmaForgeBlockEntity.SLOT_COUNT; slot++) {
                forge.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            }
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "boxcarBookItems")
    public static void boxcarBookItemsKeepTeleportIgnitionAndGavelContracts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(172110, 200, 160000));
        level.getChunkAt(pos);
        // Forge FakePlayer ignores network teleports; capture the production destination handoff.
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "boxcar_book")) {
            @Override
            public void teleportTo(double x, double y, double z) {
                setPos(x, y, z);
            }
        };
        var oldHand = player.getMainHandItem();
        var oldPosition = player.position();
        float oldYaw = player.getYRot(), oldPitch = player.getXRot();
        boolean oldCreative = player.getAbilities().instabuild;
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var victim = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        var mount = net.minecraft.world.entity.EntityType.PIG.create(level);
        try {
            player.getAbilities().instabuild = false;
            var gavel = new ItemStack(ModItems.DIAMOND_GAVEL.get());
            check(!ModItems.DIAMOND_GAVEL.get().hurtEnemy(gavel, victim, player)
                    && Math.abs(victim.getHealth() - 40.0F / 3.0F) < 0.0001F
                    && gavel.getDamageValue() == 0 && gavel.getMaxDamage() == 1561,
                    "diamond gavel subtracts one third of maximum health and does not wear on hit");
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            var match = new ItemStack(ModItems.BALEFIRE_AND_STEEL.get());
            player.setItemInHand(hand, match);
            var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5D, 0),
                    Direction.UP, pos, false);
            var context = new net.minecraft.world.item.context.UseOnContext(player, hand, hit);
            check(match.useOn(context).consumesAction() && level.getBlockState(pos.above()).is(ModBlocks.BALEFIRE.get())
                    && match.getDamageValue() == 1 && match.getMaxDamage() == 256,
                    "balefire match places real balefire and wears once");
            check(match.useOn(context).consumesAction() && match.getDamageValue() == 2,
                    "occupied adjacent block still wears the match");
            match.setDamageValue(255);
            match.useOn(context);
            check(match.isEmpty(), "the 256th use breaks the balefire match");

            level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            player.setPos(pos.getX() + 0.5D, pos.getY() + 4.0D, pos.getZ() + 0.5D);
            player.setYRot(0);
            player.setXRot(90);
            mount.setPos(player.position());
            check(player.startRiding(mount, true), "teleport test starts mounted");
            player.fallDistance = 10;
            var rod = new ItemStack(ModItems.ROD_OF_DISCORD.get());
            player.setItemInHand(hand, rod);
            var ray = com.hbm.ntm.util.RayTraceUtil.rayTrace(player, 100, 1,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.level.ClipContext.Block.OUTLINE);
            check(ray != null && ray.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                    && ray.getDirection() == Direction.UP && ray.getBlockPos().equals(pos),
                    "rod traces the actual stone top face from the mounted player");
            var result = rod.use(level, player, hand).getResult();
            check(result.consumesAction(), "rod handles a real block hit: " + result);
            check(!player.isPassenger(), "rod dismounts before teleporting");
            check(player.fallDistance == 0, "rod resets fall distance: " + player.fallDistance);
            check(Math.abs(player.getY() - (pos.getY() + 1.0D)) < 0.0001D,
                    "rod uses the top-face offset: expected " + (pos.getY() + 1.0D) + ", got " + player.getY());
            check(rod.getCount() == 1 && !rod.isDamageableItem(), "rod is not consumed or damaged");
            player.setXRot(-90);
            var beforeMiss = player.position();
            check(rod.use(level, player, hand).getResult() == net.minecraft.world.InteractionResult.PASS
                    && player.position().equals(beforeMiss), "rod does not teleport on a missed block ray");
        } finally {
            player.stopRiding();
            mount.discard();
            victim.discard();
            player.setItemInHand(hand, oldHand);
            player.setPos(oldPosition);
            player.setYRot(oldYaw);
            player.setXRot(oldPitch);
            player.getAbilities().instabuild = oldCreative;
            level.removeBlock(pos.above(), false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }


    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedTableStruct")
    public static void launcherStructureTableConvertsSourceMetadataAndClearsOnlySelectedScaffoldColumn(GameTestHelper helper) {
        var level=helper.getLevel();var base=helper.absolutePos(new BlockPos(181600,200,160000));
        Direction[] columns={Direction.EAST,Direction.WEST,Direction.SOUTH,Direction.NORTH};Direction[] expected={Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST};
        for(int index=0;index<4;index++){
            var pos=base.east(index*32);level.setBlock(pos,ModBlocks.STRUCT_LAUNCHER_CORE_LARGE.get().defaultBlockState(),Block.UPDATE_ALL);var old=(LauncherStructCoreBlockEntity)level.getBlockEntity(pos);
            for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)if(x!=0||z!=0)level.setBlock(pos.offset(x,0,z),ModBlocks.STRUCT_LAUNCHER.get().defaultBlockState(),Block.UPDATE_ALL);
            var column=columns[index];for(int y=1;y<12;y++)level.setBlock(pos.relative(column,3).above(y),ModBlocks.STRUCT_SCAFFOLD.get().defaultBlockState(),Block.UPDATE_ALL);
            // A different complete column would be a legitimate earlier-priority input.
            // A partial protected column must survive every source isTable branch.
            var untouched=pos.relative(column.getClockWise(),3).above(5);level.setBlock(untouched,ModBlocks.STRUCT_SCAFFOLD.get().defaultBlockState(),Block.UPDATE_ALL);
            LauncherStructCoreBlockEntity.serverTick(level,pos,level.getBlockState(pos),old);
            check(level.getBlockState(pos).is(ModBlocks.LAUNCH_TABLE.get()),"source complete table converts");
            check(level.getBlockState(pos).getValue(HorizontalMachineBlock.FACING)==expected[index],"source table metadata direction maps to correct modern facing for column "+column);
            check(level.getBlockState(untouched).is(ModBlocks.STRUCT_SCAFFOLD.get()),"source conversion must not erase unrelated unselected column");
            for(int y=1;y<12;y++)check(level.getBlockState(pos.relative(column,3).above(y)).isAir(),"source selected 11 scaffold blocks consumed");
            check(old.isRemoved()&&level.getBlockEntity(pos) instanceof LaunchTableBlockEntity,"single output ownership retires source core");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedStructCores", timeoutTicks = 200)
    public static void classifiedStructCoresConvertOnlyCompleteSourceMaterialsAndPreserveCoreOwnership(GameTestHelper helper) {
        var level=helper.getLevel();long oldTime=level.getGameTime();var base=helper.absolutePos(new BlockPos(181200,200,160000));
        // Launcher compact: exactly the source 3x3 ring; one missing member rejects, then completion consumes ring once.
        var compact=base;level.setBlock(compact,ModBlocks.STRUCT_LAUNCHER_CORE.get().defaultBlockState(),Block.UPDATE_ALL);var compactCore=(LauncherStructCoreBlockEntity)level.getBlockEntity(compact);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)if(x!=0||z!=0)level.setBlock(compact.offset(x,0,z),ModBlocks.STRUCT_LAUNCHER.get().defaultBlockState(),Block.UPDATE_ALL);
        level.setBlock(compact.east(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
        LauncherStructCoreBlockEntity.serverTick(level,compact,level.getBlockState(compact),compactCore);check(level.getBlockEntity(compact)==compactCore&&level.getBlockState(compact.west()).is(ModBlocks.STRUCT_LAUNCHER.get()),"missing compact member rejects without consumption");
        level.setBlock(compact.east(),ModBlocks.STRUCT_LAUNCHER.get().defaultBlockState(),Block.UPDATE_ALL);
        LauncherStructCoreBlockEntity.serverTick(level,compact,level.getBlockState(compact),compactCore);check(level.getBlockState(compact).is(ModBlocks.COMPACT_LAUNCHER.get())&&compactCore.isRemoved(),"compact complete source ring converts core once");
        check(com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level,compact),"compact all8 source components now owned dummy/ports");
        // Watz: full three layer 12 element + 8 cooler + riveted perimeter, exactly source one conversion.
        var watz=base.east(40);level.setBlock(watz,ModBlocks.STRUCT_WATZ_CORE.get().defaultBlockState(),Block.UPDATE_ALL);var wc=(WatzStructCoreBlockEntity)level.getBlockEntity(watz);
        for(int y=0;y<3;y++){int[][] e={{1,0},{2,0},{0,1},{0,2},{-1,0},{-2,0},{0,-1},{0,-2},{1,1},{1,-1},{-1,1},{-1,-1}};int[][] c={{2,1},{2,-1},{1,2},{-1,2},{-2,1},{-2,-1},{1,-2},{-1,-2}};for(int[]o:e)level.setBlock(watz.offset(o[0],y,o[1]),ModBlocks.WATZ_ELEMENT.get().defaultBlockState(),Block.UPDATE_ALL);for(int[]o:c)level.setBlock(watz.offset(o[0],y,o[1]),ModBlocks.WATZ_COOLER.get().defaultBlockState(),Block.UPDATE_ALL);for(int z=-1;z<=1;z++){for(BlockPos q:List.of(watz.offset(3,y,z),watz.offset(z,y,3),watz.offset(-3,y,z),watz.offset(z,y,-3)))level.setBlock(q,ModBlocks.WATZ_END.get().defaultBlockState().setValue(com.hbm.ntm.block.WatzEndBlock.RIVETED,true),Block.UPDATE_ALL);};for(BlockPos q:List.of(watz.offset(2,y,2),watz.offset(2,y,-2),watz.offset(-2,y,2),watz.offset(-2,y,-2)))level.setBlock(q,ModBlocks.WATZ_END.get().defaultBlockState().setValue(com.hbm.ntm.block.WatzEndBlock.RIVETED,true),Block.UPDATE_ALL);}level.setBlock(watz.above(),ModBlocks.WATZ_COOLER.get().defaultBlockState(),Block.UPDATE_ALL);level.setBlock(watz.above(2),ModBlocks.WATZ_COOLER.get().defaultBlockState(),Block.UPDATE_ALL);
        var brokenEnd=watz.offset(3,1,0);level.setBlock(brokenEnd,ModBlocks.WATZ_END.get().defaultBlockState().setValue(com.hbm.ntm.block.WatzEndBlock.RIVETED,false),Block.UPDATE_ALL);
        ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(20);WatzStructCoreBlockEntity.serverTick(level,watz,level.getBlockState(watz),wc);check(level.getBlockEntity(watz)==wc&&level.getBlockState(watz.east()).is(ModBlocks.WATZ_ELEMENT.get()),"unriveted source end rejects without consuming elements");
        level.setBlock(brokenEnd,ModBlocks.WATZ_END.get().defaultBlockState().setValue(com.hbm.ntm.block.WatzEndBlock.RIVETED,true),Block.UPDATE_ALL);
        ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(21);WatzStructCoreBlockEntity.serverTick(level,watz,level.getBlockState(watz),wc);check(level.getBlockEntity(watz)==wc,"Watz worldtime modulo20 gate");
        ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(40);WatzStructCoreBlockEntity.serverTick(level,watz,level.getBlockState(watz),wc);check(level.getBlockState(watz).is(ModBlocks.WATZ.get())&&wc.isRemoved(),"watz complete source material converts once");check(com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level,watz),"Watz allsource dummy/proxy resolve to one core");
        // ICF and fusion matrices: fill each publicly defined source component code, reject no missing branch, then convert.
        var icf=base.east(90);level.setBlock(icf,ModBlocks.STRUCT_ICF_CORE.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,Direction.NORTH),Block.UPDATE_ALL);var ic=(ICFStructCoreBlockEntity)level.getBlockEntity(icf);var f=Direction.NORTH;var r=f.getClockWise();for(int i=-8;i<=8;i++){for(int j=-2;j<=2;j++)for(int y=0;y<6;y++){int code=ICFStructCoreBlockEntity.legacyPreviewComponent(j,y,i);if(code<0)continue;Block b=code==0?ModBlocks.ICF_COMPONENT_SCAFFOLD.get():code==2?ModBlocks.ICF_COMPONENT_VESSEL_WELDED.get():ModBlocks.ICF_COMPONENT_STRUCTURE_BOLTED.get();level.setBlock(icf.offset(f.getStepX()*j+r.getStepX()*i,y,f.getStepZ()*j+r.getStepZ()*i),b.defaultBlockState(),Block.UPDATE_ALL);}};
        var icfWrong=icf.offset(f.getStepX()*2+r.getStepX()*7,2,f.getStepZ()*2+r.getStepZ()*7);level.setBlock(icfWrong,ModBlocks.ICF_COMPONENT_STRUCTURE.get().defaultBlockState(),Block.UPDATE_ALL);
        ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(40);ICFStructCoreBlockEntity.serverTick(level,icf,level.getBlockState(icf),ic);check(level.getBlockEntity(icf)==ic&&level.getBlockState(icf.above(3)).is(ModBlocks.ICF_COMPONENT_VESSEL_WELDED.get()),"wrong unbolted source component rejects without consumption");level.setBlock(icfWrong,ModBlocks.ICF_COMPONENT_STRUCTURE_BOLTED.get().defaultBlockState(),Block.UPDATE_ALL);
        ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(60);ICFStructCoreBlockEntity.serverTick(level,icf,level.getBlockState(icf),ic);check(level.getBlockState(icf).is(ModBlocks.ICF.get())&&ic.isRemoved(),"ICF complete source section converts once");check(com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level,icf),"ICF allsource dummy/proxy resolve to one core");
        var tor=base.east(140);level.setBlock(tor,ModBlocks.STRUCT_TORUS_CORE.get().defaultBlockState(),Block.UPDATE_ALL);var tc=(FusionTorusStructCoreBlockEntity)level.getBlockEntity(tor);for(int y=0;y<5;y++)for(int x=0;x<15;x++)for(int z=0;z<15;z++){int code=FusionTorusStructCoreBlockEntity.legacyLayoutComponent(x,y,z);if(code==0||x==7&&y==0&&z==7)continue;Block b=code==1?ModBlocks.FUSION_COMPONENT_BSCCO_WELDED.get():code==2?ModBlocks.FUSION_COMPONENT_BLANKET.get():ModBlocks.FUSION_COMPONENT_MOTOR.get();level.setBlock(tor.offset(x-7,y,z-7),b.defaultBlockState(),Block.UPDATE_ALL);}
        var torWrong=tor.offset(-7,0,-3);level.setBlock(torWrong,ModBlocks.FUSION_COMPONENT_BSCCO.get().defaultBlockState(),Block.UPDATE_ALL);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(60);FusionTorusStructCoreBlockEntity.serverTick(level,tor,level.getBlockState(tor),tc);check(level.getBlockEntity(tor)==tc,"wrong source unwelded torus component rejects");level.setBlock(torWrong,ModBlocks.FUSION_COMPONENT_MOTOR.get().defaultBlockState(),Block.UPDATE_ALL);
        var ignoredZero=tor.offset(-7,0,-7);level.setBlock(ignoredZero,net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK.defaultBlockState(),Block.UPDATE_ALL);
        var time = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        var obstruction = tor.offset(7, 4, 3);
        var original = level.getBlockState(obstruction);
        time.setGameTime(79);
        FusionTorusStructCoreBlockEntity.serverTick(level, tor, level.getBlockState(tor), tc);
        check(level.getBlockEntity(tor) == tc, "torus waits for the twenty-tick boundary");
        // A neighbor replaces the last source block after the first dummy has been placed.
        java.util.function.Consumer<net.minecraftforge.event.level.BlockEvent.NeighborNotifyEvent> interfere = event -> {
            if (event.getLevel() == level && event.getPos().equals(torWrong)
                    && event.getState().getBlock() instanceof com.hbm.ntm.multiblock.DummyBlock) {
                level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(interfere);
        try {
            time.setGameTime(80);
            FusionTorusStructCoreBlockEntity.serverTick(level, tor, level.getBlockState(tor), tc);
            check(level.getBlockState(obstruction).is(Blocks.STONE), "assembly preserves a new obstruction");
            check(level.getBlockState(tor).is(ModBlocks.STRUCT_TORUS_CORE.get())
                    && level.getBlockState(torWrong).is(ModBlocks.FUSION_COMPONENT_MOTOR.get()),
                    "interrupted assembly restores the structure core and consumed materials");
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(interfere);
            time.setGameTime(oldTime);
        }
        level.setBlock(obstruction, original, Block.UPDATE_ALL);
        var retry = (FusionTorusStructCoreBlockEntity) level.getBlockEntity(tor);
        try {
            time.setGameTime(100);
            FusionTorusStructCoreBlockEntity.serverTick(level, tor, level.getBlockState(tor), retry);
            check(level.getBlockState(tor).is(ModBlocks.FUSION_TORUS.get()) && retry.isRemoved(),
                    "the restored 925-position torus converts on retry");
            check(com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level, tor),
                    "all torus dummies and proxies resolve to one core");
            check(level.getBlockState(ignoredZero).is(Blocks.DIAMOND_BLOCK), "zero cell retains unrelated block");
        } finally {
            time.setGameTime(oldTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreLinkerExtract")
    public static void satelliteLinkerSixFacesExposeSourceExtractionOnlySlotAndRetireCachedViews(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(180900,200,160000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_SATLINKER.get().defaultBlockState(),Block.UPDATE_ALL);var linker=(SatelliteLinkerBlockEntity)level.getBlockEntity(pos);var views=new ArrayList<IItemHandler>();
        try {
            for(var face:Direction.values()){
                int expectedSlot=face==Direction.UP?0:face==Direction.DOWN?1:2;
                for(int i=0;i<3;i++){var stack=new ItemStack(Items.DIAMOND,3);stack.getOrCreateTag().putInt("source_slot",i);linker.getItems().setStackInSlot(i,stack);}
                var handler=linker.getCapability(ForgeCapabilities.ITEM_HANDLER,face).resolve().orElseThrow(()->new AssertionError("source extract-only physical view exists on "+face));views.add(handler);
                equal(1,handler.getSlots(),"source one slot on each face");check(handler.getStackInSlot(0).getTag().getInt("source_slot")==expectedSlot,"source sided slot map");
                check(!handler.isItemValid(0,new ItemStack(Items.DIRT))&&handler.insertItem(0,new ItemStack(Items.DIRT,2),false).getCount()==2,"source everyface denies insertion");
                var simulated=handler.extractItem(0,2,true);check(simulated.getCount()==2&&simulated.getTag().getInt("source_slot")==expectedSlot&&linker.getItems().getStackInSlot(expectedSlot).getCount()==3,"source simulation preserves exact input and output NBT");
                var extracted=handler.extractItem(0,2,false);check(extracted.getCount()==2&&extracted.getTag().getInt("source_slot")==expectedSlot&&linker.getItems().getStackInSlot(expectedSlot).getCount()==1,"source real extraction debits correct slot once");
                for(int i=0;i<3;i++)if(i!=expectedSlot)equal(3,linker.getItems().getStackInSlot(i).getCount(),"other source slots retain ownership");
            }
            var saved=linker.saveWithoutMetadata();linker.setRemoved();for(var handler:views)check(handler.extractItem(0,1,false).isEmpty(),"cached physical view cannot mutate retired linker");check(saved.equals(linker.saveWithoutMetadata()),"retired extraction leaves exact owned inventory");
        } finally {for(int i=0;i<3;i++)linker.getItems().setStackInSlot(i,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreDockCurrentLoot")
    public static void satelliteDockCargoCountAndSelectedPoolBothUseCurrentLootData(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(180600,200,160000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.SAT_DOCK.get().defaultBlockState(),Block.UPDATE_ALL);var dock=(SatelliteDockBlockEntity)level.getBlockEntity(pos);
        var unload=SatelliteDockBlockEntity.class.getDeclaredMethod("unloadCargo",net.minecraft.server.level.ServerLevel.class,String.class);unload.setAccessible(true);
        var manager=level.getServer().getLootData();var field=java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields()).filter(f->java.util.Map.class.isAssignableFrom(f.getType())&&f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();field.setAccessible(true);
        @SuppressWarnings("unchecked") var original=(java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>,Object>)field.get(manager);
        var actionKey=new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"blocks/actions/satellite_dock_cargo"));
        var poolKey=new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,com.hbm.ntm.itempool.HbmItemPoolIds.tableFor(com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SAT_MINER));
        var lunarKey=new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,com.hbm.ntm.itempool.HbmItemPoolIds.tableFor(com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SAT_LUNAR));
        var singleDiamond=net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1)).add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND))).build();
        var singleEmerald=net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1)).add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.EMERALD))).build();
        try{
            var replacements=new java.util.HashMap<>(original);replacements.put(poolKey,singleDiamond);replacements.put(lunarKey,singleEmerald);field.set(manager,java.util.Collections.unmodifiableMap(replacements));
            var control=net.minecraft.util.RandomSource.create(97531L);int expected=control.nextInt(6)+10;level.random.setSeed(97531L);unload.invoke(dock,level,com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SAT_MINER);
            equal(expected,dock.getItems().getStackInSlot(0).getCount(),"default current action table owns source one uniform10..15 roll and per-roll selectedminer pool");check(dock.getItems().getStackInSlot(0).is(Items.DIAMOND),"concrete asteroid cargo pool selected");dock.getItems().setStackInSlot(0,ItemStack.EMPTY);
            level.random.setSeed(97531L);unload.invoke(dock,level,com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SAT_LUNAR);check(dock.getItems().getStackInSlot(0).is(Items.EMERALD)&&dock.getItems().getStackInSlot(0).getCount()==expected,"same action table preserves distinct lunar currentpool");dock.getItems().setStackInSlot(0,ItemStack.EMPTY);
            replacements.put(actionKey,net.minecraft.world.level.storage.loot.LootTable.EMPTY);field.set(manager,java.util.Collections.unmodifiableMap(new java.util.HashMap<>(replacements)));unload.invoke(dock,level,com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SAT_MINER);check(dock.getItems().getStackInSlot(0).isEmpty(),"empty current action table disables cargo without hardcoded rolls/fallback");
            replacements.put(actionKey,singleEmerald);field.set(manager,java.util.Collections.unmodifiableMap(new java.util.HashMap<>(replacements)));unload.invoke(dock,level,com.hbm.ntm.itempool.HbmItemPoolIds.POOL_SAT_MINER);check(dock.getItems().getStackInSlot(0).is(Items.EMERALD)&&dock.getItems().getStackInSlot(0).getCount()==1,"same dock follows currentaction output override");
        }finally{field.set(manager,original);for(int i=0;i<16;i++)dock.getItems().setStackInSlot(i,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreLauncherState")
    public static void fiveLauncherMenusAndSnapshotsReceiveCurrentSourceNumbersAndKeepInventoriesSeparate(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        Block[] blocks = {ModBlocks.LAUNCH_PAD.get(), ModBlocks.LAUNCH_PAD_LARGE.get(), ModBlocks.SOYUZ_LAUNCHER.get(), ModBlocks.LAUNCH_TABLE.get(), ModBlocks.COMPACT_LAUNCHER.get()};
        for (Block block : blocks) {
            var state = block.defaultBlockState(); var factory = (net.minecraft.world.level.block.EntityBlock) block;
            var host = factory.newBlockEntity(BlockPos.ZERO, state); var receiver = factory.newBlockEntity(BlockPos.ZERO, state); host.setLevel(level); receiver.setLevel(level);
            var seed = host.saveWithoutMetadata(); seed.putLong("power", 98_765L); seed.putInt("state", 2); seed.putInt("delay", 37); seed.putInt("solidfuel", 12_345); seed.putByte("mode", (byte) 1);
            seed.putBoolean("erected", true); seed.putBoolean("readyToLoad", true); seed.putFloat("lift", 0.375F); seed.putFloat("erector", 17.25F); seed.putInt("formFactor", 2); host.load(seed);
            if (host instanceof LaunchPadBlockEntity pad) {pad.fuelTank().setTankType(HbmFluids.KEROSENE); pad.fuelTank().setFill(12_345); pad.oxidizerTank().setTankType(HbmFluids.PEROXIDE); pad.oxidizerTank().setFill(23_456);}
            if (host instanceof CustomMissileLauncherBlockEntity pad) {pad.fuelTank().setTankType(HbmFluids.KEROSENE); pad.fuelTank().setFill(12_345); pad.oxidizerTank().setTankType(HbmFluids.PEROXIDE); pad.oxidizerTank().setFill(23_456);}
            if (host instanceof SoyuzLauncherBlockEntity pad) {pad.keroseneTank().setFill(12_345); pad.oxygenTank().setFill(23_456); var runtime=pad.getClientSyncTag(); runtime.putBoolean("starting",true); runtime.putInt("countdown",411); runtime.putByte("rocketType",(byte)2); pad.handleClientSyncTag(runtime);}
            var sm = ((net.minecraft.world.MenuProvider) host).createMenu(1, player.getInventory(), player); var cm = ((net.minecraft.world.MenuProvider) receiver).createMenu(2, player.getInventory(), player);
            sm.addSlotListener(new net.minecraft.world.inventory.ContainerListener(){public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack){}public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,int value){cm.setData(slot,value);}}); sm.broadcastChanges();
            if (cm instanceof com.hbm.ntm.menu.LaunchPadMenu menu) check(menu.getPower()==98_765L && menu.getState()==2 && menu.getDelay()==(host instanceof LargeLaunchPadBlockEntity ? 20 : 37) && menu.getFuelTankData().fill()==12_345 && menu.getOxidizerTankData().fill()==23_456,"pad actual listener receives state/delay/power/tanks");
            if (cm instanceof com.hbm.ntm.menu.CustomMissileLauncherMenu menu) check(menu.getPower()==98_765L && menu.getSolidFuel()==12_345 && menu.getFuelTankData().fill()==12_345 && menu.getOxidizerTankData().fill()==23_456,"custom actual listener receives solid/power/tanks");
            if (cm instanceof com.hbm.ntm.menu.SoyuzLauncherMenu menu) check(menu.getPower()==98_765L && menu.getMode()==1 && menu.isStarting() && menu.getCountdown()==411,"Soyuz actual listener receives power/mode/approved countdown");
            var inventory=host instanceof SoyuzLauncherBlockEntity pad ? pad.getItems() : launcherItems(host); var receiverItems=receiver instanceof SoyuzLauncherBlockEntity pad ? pad.getItems() : launcherItems(receiver);
            var reserved=new ItemStack(Items.DIAMOND,7);reserved.getOrCreateTag().putString("owner","receiver");receiverItems.setStackInSlot(receiverItems.getSlots()-1,reserved.copy());
            var snapshot=((com.hbm.ntm.network.HbmTileSyncable)host).getClientSyncTag(); receiver.handleUpdateTag(snapshot);
            check(ItemStack.matches(reserved,receiverItems.getStackInSlot(receiverItems.getSlots()-1)),"runtime snapshot does not restore host inventory over receiver ownership");
            if(receiver instanceof LaunchPadBlockEntity pad) check(pad.getStoredPower()==98_765L && pad.getState()==2 && pad.fuelTank().getFill()==12_345,"pad real snapshot source fields");
            if(receiver instanceof LargeLaunchPadBlockEntity pad) check(pad.isErected() && pad.isReadyToLoad() && pad.getLift(1F)==0.375F && pad.getErector(1F)==17.25F && pad.getFormFactor()==2,"large snapshot independent animation fields");
            if(receiver instanceof CustomMissileLauncherBlockEntity pad) check(pad.getStoredPower()==98_765L && pad.getSolidFuel()==12_345 && pad.oxidizerTank().getFill()==23_456,"custom real snapshot source fields");
            if(receiver instanceof SoyuzLauncherBlockEntity pad) check(pad.getStoredPower()==98_765L && pad.isStarting() && pad.getCountdown()==411 && pad.keroseneTank().getFill()==12_345,"Soyuz real snapshot approved countdown and resources");
            var disk=host.saveWithoutMetadata();var fresh=factory.newBlockEntity(BlockPos.ZERO,state);fresh.load(disk);
            if(fresh instanceof SoyuzLauncherBlockEntity pad) check(!pad.isStarting() && pad.getCountdown()==0 && pad.getMode()==1 && pad.getStoredPower()==98_765L,"Soyuz worlddisk preserves source resources but does not resume transient countdown");
            if(fresh instanceof CustomMissileLauncherBlockEntity pad) check(pad.getStoredPower()==98_765L && pad.getSolidFuel()==12_345 && pad.fuelTank().getFill()==12_345 && pad.oxidizerTank().getFill()==23_456,"custom fresh typed resource ownership");
            if(fresh instanceof LaunchPadBlockEntity pad) check(pad.getStoredPower()==98_765L && pad.fuelTank().getFill()==12_345 && pad.oxidizerTank().getFill()==23_456,"pad fresh typed resource ownership");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreRailSwitch")
    public static void bothRailSwitchesKeepFourYawBranchGatesManualToggleAndSavedClientState(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(180300,200,160000));level.getChunkAt(pos);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.getInventory().clearContent();
        var definitionsField=com.hbm.ntm.block.LegacyRailWaypointBlock.class.getDeclaredField("railDefinitions");definitionsField.setAccessible(true);
        var cross=java.util.Arrays.stream(com.hbm.ntm.block.LegacyRailSwitchBlock.class.getDeclaredMethods()).filter(method->method.getName().equals("canCross")).findFirst().orElseThrow();cross.setAccessible(true);
        for(var block:List.of(ModBlocks.RAIL_LARGE_SWITCH.get(),ModBlocks.RAIL_LARGE_SWITCH_FLIPPED.get())) for(var facing:Direction.Plane.HORIZONTAL){
            var state=block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyXrMultiblockBlock.FACING,facing);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(RailSwitchBlockEntity)level.getBlockEntity(pos);host.setSwitched(false);
            var center=Vec3.atCenterOf(pos);var unit=new Vec3(facing.getStepX(),0,facing.getStepZ());var reverseFrom=center.add(unit.scale(8.5D));var boundary=center.add(unit.scale(7D));
            var definitions=(List<?>)definitionsField.get(block);check(definitions.size()==2,"source main and side definitions only");
            for(boolean switched:new boolean[]{false,true}){host.setSwitched(switched);for(int index=0;index<2;index++){
                var definition=definitions.get(index);check((boolean)cross.invoke(block,level,pos,state,reverseFrom,boundary,definition)==(index==(switched?1:0)),"source gate at inclusive7 boundary chooses exactly saved branch");
                check((boolean)cross.invoke(block,level,pos,state,reverseFrom,center.add(unit.scale(6.99D)),definition),"source reverse travel inside boundary permits either branch");
                check((boolean)cross.invoke(block,level,pos,state,center,boundary,definition),"source forward travel permits either branch");
            }}
            host.setSwitched(false);player.setShiftKeyDown(false);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);var hit=new net.minecraft.world.phys.BlockHitResult(center,Direction.UP,pos,false);
            check(block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit).consumesAction()&&host.isSwitched(),"normal source use toggles");player.setShiftKeyDown(true);check(block.use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit)==net.minecraft.world.InteractionResult.PASS&&host.isSwitched(),"source sneak passes without toggle");player.setShiftKeyDown(false);
            var fresh=new RailSwitchBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());check(fresh.isSwitched(),"rail worlddisk retains selected branch");var client=new RailSwitchBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check(client.isSwitched(),"rail actual update receiver retains selected branch");level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreLauncherNames")
    public static void fiveLauncherSerializersKeepSourceCustomNameAndFreshInventory(GameTestHelper helper) {
        Block[] blocks = {ModBlocks.LAUNCH_PAD.get(), ModBlocks.LAUNCH_PAD_LARGE.get(), ModBlocks.LAUNCH_PAD_RUSTED.get(), ModBlocks.LAUNCH_TABLE.get(), ModBlocks.COMPACT_LAUNCHER.get()};
        for (Block block : blocks) {
            var state = block.defaultBlockState();
            var original = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(BlockPos.ZERO, state);
            var tag = original.saveWithoutMetadata(); tag.putString("name", "Source launch name");
            original.load(tag);
            var input = new ItemStack(Items.DIAMOND, 7); input.getOrCreateTag().putString("launch", "owned");
            var inventory = launcherItems(original); inventory.setStackInSlot(inventory.getSlots() - 1, input);
            var saved = original.saveWithoutMetadata();
            check(saved.getString("name").equals("Source launch name"), "source name must persist: " + block);
            var fresh = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(BlockPos.ZERO, state); fresh.load(saved);
            check(((net.minecraft.world.MenuProvider) fresh).getDisplayName().getString().equals("Source launch name"), "source custom title reaches menu: " + block);
            check(ItemStack.matches(input, launcherItems(fresh).getStackInSlot(inventory.getSlots() - 1)), "source exact inventory fresh restoration: " + block);
        }
        helper.succeed();
    }

    private static ItemStackHandler launcherItems(BlockEntity blockEntity) {
        if (blockEntity instanceof LaunchPadBlockEntity pad) return pad.getItems();
        if (blockEntity instanceof RustedLaunchPadBlockEntity pad) return pad.getItems();
        if (blockEntity instanceof CustomMissileLauncherBlockEntity pad) return pad.getItems();
        throw new AssertionError("unexpected launcher " + blockEntity);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreLaunchOrder")
    public static void ordinaryLaunchPadChecksDelayAndRedstoneBeforeThisTicksBatteryCharge(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(179600, 200, 160000)); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.LAUNCH_PAD.get().defaultBlockState(), Block.UPDATE_ALL);
        var pad = (LaunchPadBlockEntity) level.getBlockEntity(pos);
        var block = (com.hbm.ntm.block.LaunchPadBlock) pad.getBlockState().getBlock();
        block.completeDirectMultiblockPlacement(level, pos, pad.getBlockState(), null, ItemStack.EMPTY);
        var designator = new ItemStack(ModItems.DESIGNATOR.get());
        com.hbm.ntm.item.MissileDesignatorItem.setTarget(designator, 17, -29);
        pad.getItems().setStackInSlot(0, new ItemStack(ModItems.MISSILE_TEST.get()));
        pad.getItems().setStackInSlot(1, designator); pad.getItems().setStackInSlot(2, new ItemStack(ModItems.BATTERY_CREATIVE.get()));
        pad.setPower(74_999L);
        level.setBlock(pos.east(2), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            LaunchPadBlockEntity.serverTick(level, pos, pad.getBlockState(), pad);
            equal(100, pad.getDelay(), "source delay resets before same-tick charge can qualify fuel");
            equal(100_000L, pad.getStoredPower(), "source battery charges after failed redstone edge without debit");
            check(pad.getItems().getStackInSlot(0).is(ModItems.MISSILE_TEST.get()), "source failed edge preserves missile");
            for (int i = 0; i < 100; i++) LaunchPadBlockEntity.serverTick(level, pos, pad.getBlockState(), pad);
            check(pad.getItems().getStackInSlot(0).is(ModItems.MISSILE_TEST.get()) && pad.getDelay() == 0, "source continuously high signal does not relaunch at readiness");
        } finally {
            for (int i = 0; i < 7; i++) pad.getItems().setStackInSlot(i, ItemStack.EMPTY);
            level.setBlock(pos.east(2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (var entity : level.getEntitiesOfClass(com.hbm.ntm.entity.missile.MissileEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(16))) entity.discard();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreSoyuzCurrentLoot")
    public static void soyuzStructureReturnUsesCurrentLootOverrideWithoutHardcodedFallback(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(179900, 200, 160000)); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.SOYUZ_LAUNCHER.get().defaultBlockState(), Block.UPDATE_ALL);
        var launcher = (SoyuzLauncherBlockEntity) level.getBlockEntity(pos); var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(f -> java.util.Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow(); field.setAccessible(true);
        @SuppressWarnings("unchecked") var original = (java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) field.get(manager);
        var key = new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE, new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/soyuz_launcher_structure_return"));
        try {
            var replacements = new java.util.HashMap<>(original); replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.EMPTY);
            field.set(manager, java.util.Collections.unmodifiableMap(replacements));
            check(launcher.getDrops().isEmpty(), "current empty structure loot has no hardcoded resource fallback");
            var pool = net.minecraft.world.level.storage.loot.LootPool.lootPool().setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND).apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(3))));
            replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(pool).build());
            field.set(manager, java.util.Collections.unmodifiableMap(new java.util.HashMap<>(replacements)));
            var cargo = new ItemStack(Items.EMERALD, 2); cargo.getOrCreateTag().putString("cargo", "exact"); launcher.getItems().setStackInSlot(9, cargo.copy());
            var output = launcher.getDrops();
            check(output.size() == 2 && ItemStack.matches(cargo, output.get(0)) && output.get(1).is(Items.DIAMOND) && output.get(1).getCount() == 3, "same host observes new current loot while retaining exact inventory drop ownership");
            check(launcher.getItems().getStackInSlot(9).isEmpty(), "inventory cleared once");
        } finally {field.set(manager, original); level.removeBlock(pos, false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcDepthResistance")
    public static void dfcBeamUsesSourceExplosionResistanceInsteadOfMiningHardnessForDepthBlocks(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(178100,200,160000));var target=pos.east(2);level.getChunkAt(pos);level.getChunkAt(target);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        for(String id:List.of("depth_brick","depth_dnt")){level.setBlock(pos,ModBlocks.DFC_EMITTER.get().defaultBlockState().setValue(com.hbm.ntm.block.DfcMachineBlock.FACING,Direction.EAST),Block.UPDATE_ALL);var emitter=(DfcEmitterBlockEntity)level.getBlockEntity(pos);var block=ModBlocks.legacyBlock(id).get();level.setBlock(target,block.defaultBlockState(),Block.UPDATE_ALL);
            try{check(level.getBlockState(target).getDestroySpeed(level,target)<0F,"actual source depthblock is mining-unbreakable");emitter.handleLegacyButton(player,0,1);emitter.getCryogelTank().setFill(20);emitter.addEnergy(level,pos,1000,null);level.random.setSeed(firstZeroSeed(20));DfcEmitterBlockEntity.serverTick(level,pos,emitter.getBlockState(),emitter);check(level.getBlockState(target).isAir()==id.equals("depth_brick"),"source randombeamblock destruction uses resistance<6000 and ignores mininghardness:"+id);check(emitter.getBeam()==2&&emitter.getCryogelTank().getFill()==0,"source obstructedopticalpulse still consumes20cryogel andends atfirstblock");}
            finally{level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(target,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcPwrNumeric")
    public static void dfcFivePwrMenusAndIcfSnapshotReceiveSourceLongIntegerAndDoubleValues(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.DFC_CORE.get(),ModBlocks.DFC_EMITTER.get(),ModBlocks.DFC_RECEIVER.get(),ModBlocks.DFC_INJECTOR.get(),ModBlocks.DFC_STABILIZER.get(),ModBlocks.PWR_CONTROLLER.get())){
            var pos=helper.absolutePos(new BlockPos(177600+index++*32,200,160000));var factory=(net.minecraft.world.level.block.EntityBlock)block;var host=factory.newBlockEntity(pos,block.defaultBlockState());var receiver=factory.newBlockEntity(pos,block.defaultBlockState());host.setLevel(level);receiver.setLevel(level);var seed=host.saveWithoutMetadata();seed.putLong("power",750000000);seed.putInt("watts",33);seed.putLong("prev",3000000123L);seed.putLong("joules",3000000123L);seed.putBoolean("isOn",true);seed.putInt("field",77);seed.putLong("coreHeatL",1000001);seed.putLong("hullHeatL",2000003);seed.putDouble("progress",1234.125);seed.putDouble("processTime",1000000000D);seed.putDouble("flux",32777.125);seed.putDouble("rodLevel",31.25);seed.putDouble("rodTarget",77.75);if(host instanceof DfcStabilizerBlockEntity){var energy=seed.getCompound("Energy");energy.putLong("Power",2300000000L);seed.put("Energy",energy);}host.load(seed);
            if(host instanceof DfcCoreBlockEntity m){var runtime=m.getClientSyncTag();runtime.putInt("heat",17);runtime.putInt("color",0x8293FF);m.handleClientSyncTag(runtime);}
            var serverMenu=((net.minecraft.world.MenuProvider)host).createMenu(1,player.getInventory(),player);var clientMenu=((net.minecraft.world.MenuProvider)receiver).createMenu(2,player.getInventory(),player);serverMenu.addSlotListener(new net.minecraft.world.inventory.ContainerListener(){public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack){}public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,int value){clientMenu.setData(slot,value);}});serverMenu.broadcastChanges();
            if(clientMenu instanceof com.hbm.ntm.menu.DfcCoreMenu m)check(m.getField()==77&&m.getHeat()==17&&m.getColor()==0x8293FF,"source DFCcore exactnumeric sourcefield/heat/RGB datalisteners");
            if(clientMenu instanceof com.hbm.ntm.menu.DfcEmitterMenu m)check(m.getPower()==750000000&&m.getWatts()==33&&m.getPrev()==3000000123L&&m.isOn(),"source DFCemitter longHE/opticalprev andmode datalisteners");
            if(clientMenu instanceof com.hbm.ntm.menu.DfcReceiverMenu m)check(m.getJoules()==3000000123L&&m.getOutputPower()==3000000123L*5000L,"source DFCreceiver beyondintlong generation datalisteners");
            if(clientMenu instanceof com.hbm.ntm.menu.DfcInjectorMenu m)check(m.getBeam()==0&&m.getFuel1().type()==HbmFluids.DEUTERIUM&&m.getFuel2().type()==HbmFluids.TRITIUM,"source DFCinjector typed tank datalisteners");
            if(clientMenu instanceof com.hbm.ntm.menu.DfcStabilizerMenu m)check(m.getPower()==2300000000L&&m.getWatts()==33,"source DFCstabilizer beyondintHE datalisteners");
            if(clientMenu instanceof com.hbm.ntm.menu.PWRMenu m)check(m.getCoreHeat()==1000001L&&m.getHullHeat()==2000003L&&m.getFlux()==32777.125D&&m.getProgress()==1234.125D&&m.getRodLevelExact()==31.25D&&m.getRodTargetExact()==77.75D,"source PWR actual long/double numeric fields datalisteners");
        }
        var pos=helper.absolutePos(new BlockPos(177900,200,160000));var state=ModBlocks.ICF_CONTROLLER.get().defaultBlockState();var host=new ICFControllerBlockEntity(pos,state);host.setLevel(level);var seed=host.saveWithoutMetadata();seed.putLong("power",3000000123L);seed.putInt("capacitorCount",9);seed.putInt("turbochargerCount",4);host.load(seed);var receiver=new ICFControllerBlockEntity(pos,state);receiver.setLevel(level);receiver.handleUpdateTag(host.getUpdateTag());check(receiver.getCapacitorCount()==9&&receiver.getTurbochargerCount()==4&&receiver.saveWithoutMetadata().getLong("power")==3000000123L&&receiver.getMaxPower()==host.getMaxPower(),"source ICF has no physicalmenu, snapshot exactrawlongHE/counts/dynamiccapacity");
        var buffer=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(buffer);var binary=new ICFControllerBlockEntity(pos,state);binary.setLevel(level);binary.deserializeLegacyBufPacket(buffer);check(binary.saveWithoutMetadata().getLong("power")==3000000123L&&binary.getMaxPower()==host.getMaxPower()&&!buffer.isReadable(),"source ICF exactexisting binaryfieldorder/readall preservesrawownerenergy");}finally{buffer.release();}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyPwrThermodynamics")
    public static void pwrActualAssemblyKeepsSourceFissionRoundingDepletionCoolingRorAndMeltdown(GameTestHelper helper)
            throws ReflectiveOperationException {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(176400,200,160000));for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var state=ModBlocks.PWR_CONTROLLER.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,Direction.SOUTH);level.setBlock(pos,state,Block.UPDATE_ALL);var fuel=pos.north();var source=fuel.east();var hx=fuel.below();var channel=fuel.above();var port=fuel.north();var reflector=fuel.west();var internals=new java.util.LinkedHashMap<BlockPos,Block>();internals.put(fuel,ModBlocks.PWR_FUEL.get());internals.put(source,ModBlocks.PWR_NEUTRON_SOURCE.get());internals.put(hx,ModBlocks.PWR_HEATEX.get());internals.put(channel,ModBlocks.PWR_CHANNEL.get());var parts=new java.util.LinkedHashSet<BlockPos>();
        for(var entry:internals.entrySet())level.setBlock(entry.getKey(),entry.getValue().defaultBlockState(),Block.UPDATE_ALL);for(var at:internals.keySet())for(Direction face:Direction.values()){var shell=at.relative(face);if(shell.equals(pos)||internals.containsKey(shell))continue;level.setBlock(shell,ModBlocks.PWR_CASING.get().defaultBlockState(),Block.UPDATE_ALL);parts.add(shell);}level.setBlock(port,ModBlocks.PWR_PORT.get().defaultBlockState(),Block.UPDATE_ALL);level.setBlock(reflector,ModBlocks.PWR_REFLECTOR.get().defaultBlockState(),Block.UPDATE_ALL);parts.addAll(internals.keySet());var host=(PWRControllerBlockEntity)level.getBlockEntity(pos);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.setShiftKeyDown(false);player.setPos(Vec3.atCenterOf(pos));
        try{((com.hbm.ntm.block.PWRControllerBlock)state.getBlock()).use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));check(host.isAssembled(),"actualsource scanner assembles fuel/source/heatex/channel/reflector/port");var geometry=host.saveWithoutMetadata();check(geometry.getInt("connections")==1&&geometry.getInt("heatexCount")==1&&geometry.getInt("channelCount")==1&&geometry.getInt("sourceCount")==1,"actual source geometry generates boundedthermodynamic counts");
            var collect = PWRPrinterItem.class.getDeclaredMethod("collectSnapshot", net.minecraft.world.level.Level.class,
                    BlockPos.class, PWRControllerBlockEntity.class, net.minecraft.server.level.ServerPlayer.class);
            collect.setAccessible(true);
            var print = (PWRPrinterSnapshotPacket) collect.invoke(null, level, pos, host, player);
            check(PWRPrinterSnapshotPacket.isValidSnapshot(print) && print.direction() == Direction.NORTH,
                    "PWR printer collects the real assembly across chunk boundaries");
            var encoded = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                PWRPrinterSnapshotPacket.encode(print, encoded);
                check(print.equals(PWRPrinterSnapshotPacket.decode(encoded)) && !encoded.isReadable(),
                        "PWR snapshot codec retains the bounds, facing and original component states");
            } finally {
                encoded.release();
            }
            int printIndex = 0;
            for (int x = print.min().getX(); x <= print.max().getX(); x++) {
                for (int y = print.min().getY(); y <= print.max().getY(); y++) {
                    for (int z = print.min().getZ(); z <= print.max().getZ(); z++) {
                        var at = new BlockPos(x, y, z);
                        var expected = at.equals(pos) ? state : parts.contains(at)
                                ? ((PWRAssembledBlockEntity) level.getBlockEntity(at)).getOriginalState()
                                : Blocks.AIR.defaultBlockState();
                        check(print.states().get(printIndex++) == expected, "PWR original state at " + at);
                    }
                }
            }
            check(PWRPrinterSnapshotPacket.isValidBounds(pos, pos.offset(7, 63, 7))
                    && !PWRPrinterSnapshotPacket.isValidBounds(pos, pos.offset(7, 63, 8))
                    && !PWRPrinterSnapshotPacket.isValidBounds(pos, pos.above(64)), "PWR snapshot quotas");
            var far = pos.offset(1_000_000, 0, 1_000_000);
            var missing = far.north();
            check(!level.hasChunkAt(missing), "PWR test starts outside loaded chunks");
            var unloaded = new PWRControllerBlockEntity(far, state);
            unloaded.setLevel(level);
            unloaded.assemble(player);
            check(collect.invoke(null, level, far, unloaded, player) == null && !level.hasChunkAt(missing),
                    "PWR assembly and printing neither load the missing chunk nor export partial diagrams");
            var card = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
            com.hbm.ntm.item.FluidIdentifierItem.setType(card, HbmFluids.COOLANT, true);
            com.hbm.ntm.item.FluidIdentifierItem.setType(card, HbmFluids.MUG, false);
            host.getItems().setStackInSlot(PWRControllerBlockEntity.SLOT_IDENTIFIER, card);
            host.getCoolantTank().withPressure(2).setFill(600);
            host.getHotCoolantTank().setFill(20);
            PWRControllerBlockEntity.serverTick(level, pos, state, host);
            check(host.getCoolantTank().getFill() == 600 && host.getHotCoolantTank().getFill() == 20
                    && host.getCoolantTank().getPressure() == 2, "same PWR identifier preserves contents and pressure");
            // Re-read the same stack even if its primary NBT is edited in place.
            com.hbm.ntm.item.FluidIdentifierItem.setType(card, HbmFluids.HEAVYWATER, true);
            PWRControllerBlockEntity.serverTick(level, pos, state, host);
            check(host.getCoolantTank().getTankType() == HbmFluids.HEAVYWATER
                    && host.getHotCoolantTank().getTankType() == HbmFluids.HEAVYWATER_HOT
                    && host.getCoolantTank().getFill() == 0 && host.getHotCoolantTank().getFill() == 0
                    && host.getCoolantTank().getPressure() == 2
                    && host.getItems().getStackInSlot(PWRControllerBlockEntity.SLOT_IDENTIFIER) == card
                    && com.hbm.ntm.item.FluidIdentifierItem.getType(card, false) == HbmFluids.MUG,
                    "PWR retargets both tanks without moving the card or overriding its other selection");
            host.load(geometry);
            // Use a local definition so the real coolant registry is never modified.
            var constructor = FluidType.class.getDeclaredConstructor(int.class, String.class, int.class, int.class,
                    int.class, int.class, FluidSymbol.class);
            constructor.setAccessible(true);
            var custom = constructor.newInstance(30001, "PWR_TEST", 0, 0, 0, 0, FluidSymbol.NONE);
            var warm = geometry.copy();
            warm.putLong("coreHeatL", 100000L);
            warm.putLong("hullHeatL", 100000L);
            host.load(warm);
            host.getCoolantTank().setTankType(custom);
            host.getCoolantTank().setFill(1000);
            host.getHotCoolantTank().setFill(17);
            var heating = HeatableFluidTrait.HeatingType.PWR;
            for (var incomplete : List.of(new HeatableFluidTrait(),
                    new HeatableFluidTrait().addStep(100, 0, HbmFluids.STEAM, 1),
                    new HeatableFluidTrait().addStep(100, 1, HbmFluids.STEAM, 0),
                    new HeatableFluidTrait().addStep(0, 1, HbmFluids.STEAM, 1),
                    new HeatableFluidTrait().addStep(100, 1, HbmFluids.NONE, 1),
                    new HeatableFluidTrait().addStep(100, 1, null, 1),
                    new HeatableFluidTrait().addStep(100, 1, HbmFluids.STEAM, 1).setEfficiency(heating, Double.NaN))) {
                if (incomplete.getEfficiency(heating) == 0.0D) incomplete.setEfficiency(heating, 1.0D);
                custom.addTraits(incomplete);
                long before = host.getHullHeat();
                PWRControllerBlockEntity.serverTick(level, pos, state, host);
                check(host.getHullHeat() == (long) (before * 0.999D), "malformed PWR coolant preserves passive losses");
                check(host.getCoolantTank().getFill() == 1000 && host.getHotCoolantTank().getFill() == 17
                        && host.getHotCoolantTank().getTankType() == HbmFluids.COOLANT_HOT,
                        "malformed PWR coolant cannot discard either tank or change the product");
            }
            custom.addTraits(new HeatableFluidTrait().addStep(100, 1, HbmFluids.COOLANT_HOT, 1).setEfficiency(heating, 1.0D));
            PWRControllerBlockEntity.serverTick(level, pos, state, host);
            check(host.getCoolantTank().getFill() < 1000 && host.getCoolantTank().getFill() + host.getHotCoolantTank().getFill() == 1017,
                    "PWR cooling resumes when the heating step becomes valid");
            host.load(geometry);
            for(int scenario=0;scenario<3;scenario++){
                var initial=host.saveWithoutMetadata();initial.putBoolean("assembled",true);initial.putLong("coreHeatL",123457);initial.putInt("coreHeat",123457);initial.putLong("hullHeatL",54321);initial.putInt("hullHeat",54321);initial.putDouble("flux",100D);initial.putInt("typeLoaded",2);initial.putInt("amountLoaded",1);initial.putDouble("progress",999999999D);initial.putDouble("processTime",1000000000D);initial.putDouble("rodLevel",100D);initial.putDouble("rodTarget",0D);host.load(initial);host.getCoolantTank().setFill(1000);host.getHotCoolantTank().setFill(0);var product=com.hbm.ntm.recipe.PWRFuelRuntime.hotProduct(scenario==1?0:2);product.setCount(scenario==2?64:scenario==1?7:63);product.getOrCreateTag().putString("pwr_source","existing ordinary NBT");host.getItems().setStackInSlot(1,product);
                double e=Math.exp(-1D/300D);double connections=0.1D*e+(1D/150D)*(1D-e);double x=100D;double curve=(Math.sqrt(x+1D/((x+2D)*(x+2D)))-1D/(x+2D))*22.5D;double output=curve*connections;var moderator=host.getCoolantTank().getTankType().getTrait(com.hbm.ntm.fluid.trait.PwrModeratorFluidTrait.class);double multiplier=moderator==null?1D:moderator.getMultiplier();long expectedCore=(long)(123457D+output*7.5D*multiplier);long expectedHull=54321;long avg=(expectedCore+expectedHull)/2;double approach=(1D-Math.exp(-5D/2D))/2D;expectedCore=(long)(expectedCore-(expectedCore-avg)*approach);expectedHull=(long)(expectedHull-(expectedHull-avg)*approach);
                var thermal=host.getCoolantTank().getTankType().getTrait(com.hbm.ntm.fluid.trait.HeatableFluidTrait.class);var step=thermal.getFirstStep();int heat=(int)Math.min(expectedHull,(long)(expectedHull*0.1D*thermal.getEfficiency(com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType.PWR)));int cycles=Math.min(1000/step.amountRequired(),Math.min(host.getHotCoolantTank().getMaxFill()/step.amountProduced(),heat/step.heatRequired()));expectedHull-=step.heatRequired()*cycles;expectedCore=(long)(expectedCore*0.999D);expectedHull=(long)(expectedHull*0.999D);
                PWRControllerBlockEntity.serverTick(level,pos,state,host);check(host.getCoreHeat()==expectedCore&&host.getHullHeat()==expectedHull&&host.getCoolantTank().getFill()==1000-cycles*step.amountRequired()&&host.getHotCoolantTank().getFill()==cycles*step.amountProduced(),"source fission/moderator/core-hull/coolant/compoundrounding exact after oneactualtick");check(host.getAmountLoaded()==0&&host.getTypeLoaded()==-1&&Math.abs(host.getProgress()-(output-1D))<1E-6&&host.getRodLevel()==99D,"source onefueldepletion androdapproach1");check(host.getItems().getStackInSlot(1).getCount()==(scenario==0?64:scenario==1?7:64),"source spentfuel output full/wrongtype doesnotrefund consumedfuel");
            }
            com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"setrods!100");check(host.getRodTarget()==100D,"source PWR ROR upperendpoint100");boolean rejected=false;try{com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"setrods!999");}catch(com.hbm.ntm.api.redstoneoverradio.RORFunctionException invalid){rejected=true;}check(rejected&&host.getRodTarget()==100D,"source ROR outofrange rejects andpreservescontrol");var control=new net.minecraft.nbt.CompoundTag();control.putInt("control",-5);host.receiveControl(player,control);check(host.getRodTarget()==0D,"source actual controlpacket lowerclamp0");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"jettison");check(host.getTypeLoaded()==-1&&host.getAmountLoaded()==0&&host.getProgress()==0D,"source jettison clears onlyloadedfuel ownership");
            var melt=host.saveWithoutMetadata();long hot=host.getCoreHeatCapacity()*2;for(String key:List.of("coreHeatL","hullHeatL"))melt.putLong(key,hot);for(String key:List.of("coreHeat","hullHeat"))melt.putInt(key,(int)hot);melt.putBoolean("assembled",true);host.load(melt);host.getCoolantTank().setFill(0);host.getHotCoolantTank().setFill(0);PWRControllerBlockEntity.serverTick(level,pos,state,host);check(level.getBlockEntity(pos)!=host&&!host.isAssembled()&&level.getBlockState(fuel).is(ModBlocks.CORIUM_BLOCK.get()),"source overcapacity after cooling/passiveloss retirescontroller and convertsactualrod tocorium beforeexistingblast");
        }finally{for(int slot=0;slot<3;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);for(var at:parts)level.setBlock(at,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcActualChain")
    public static void dfcActualOpticalChainKeepsSourceCoreGainHeCryogelAndLensResourceOrder(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(176000,200,160000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var cpos=pos.east(4);var rpos=pos.east(8);var spos=cpos.north(4);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(cpos.offset(x*16,0,z*16));
        level.setBlock(pos,ModBlocks.DFC_EMITTER.get().defaultBlockState().setValue(com.hbm.ntm.block.DfcMachineBlock.FACING,Direction.EAST),Block.UPDATE_ALL);level.setBlock(cpos,ModBlocks.DFC_CORE.get().defaultBlockState(),Block.UPDATE_ALL);level.setBlock(rpos,ModBlocks.DFC_RECEIVER.get().defaultBlockState().setValue(com.hbm.ntm.block.DfcMachineBlock.FACING,Direction.WEST),Block.UPDATE_ALL);level.setBlock(spos,ModBlocks.DFC_STABILIZER.get().defaultBlockState().setValue(com.hbm.ntm.block.DfcMachineBlock.FACING,Direction.SOUTH),Block.UPDATE_ALL);
        var emitter=(DfcEmitterBlockEntity)level.getBlockEntity(pos);var core=(DfcCoreBlockEntity)level.getBlockEntity(cpos);var receiver=(DfcReceiverBlockEntity)level.getBlockEntity(rpos);var stabilizer=(DfcStabilizerBlockEntity)level.getBlockEntity(spos);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        try{core.getItems().setStackInSlot(0,new ItemStack(ModItems.AMS_CATALYST_ALUMINIUM.get()));core.getItems().setStackInSlot(1,new ItemStack(ModItems.AMS_CORE_SING.get()));core.getItems().setStackInSlot(2,new ItemStack(ModItems.AMS_CATALYST_ALUMINIUM.get()));core.getFuel1().setFill(100);core.getFuel2().setFill(100);DfcCoreBlockEntity.serverTick(level,cpos,core.getBlockState(),core);check(core.isReady(),"actual source core allcatalyst/fuel/core andcornerchunks readiness");core.applyField(100);
            emitter.getCryogelTank().setFill(100);receiver.getCryogelTank().setFill(100);emitter.handleLegacyButton(player,10,0);emitter.handleLegacyButton(player,0,1);emitter.setPower(100000000);DfcEmitterBlockEntity.serverTick(level,pos,emitter.getBlockState(),emitter);
            long expected=(long)(950D*500*1.5F*1.7F);check(emitter.getPower()==95000000L&&emitter.getPrev()==1000&&emitter.getBeam()==8&&emitter.getCryogelTank().getFill()==100,"source firstHEpulse exact5mHE and1000SPK, initialcooling checks previouspulse before newgeneration");check(core.getFuel1().getFill()==99&&core.getFuel2().getFill()==99&&core.getHeat()==1&&receiver.getJoules()==expected,"source95percent beam passes core,eachceil1fuel,heat1,gain500*1.5*1.7 toreceiver");
            DfcReceiverBlockEntity.serverTick(level,rpos,receiver.getBlockState(),receiver);check(receiver.getPower()==expected*5000L&&receiver.getMaxPower()==expected*5000L&&receiver.getCryogelTank().getFill()==80&&receiver.getJoules()==0,"source receiver exactbeyondint generatedbudget and20cryogel thenresetjoules");DfcReceiverBlockEntity.serverTick(level,rpos,receiver.getBlockState(),receiver);check(receiver.getPower()==0&&receiver.getCryogelTank().getFill()==80,"source nextnoinputtick zeroes output without doublecoolantdebit");
            DfcCoreBlockEntity.serverTick(level,cpos,core.getBlockState(),core);check(core.getHeat()==0&&core.getField()==99&&core.getPrevConsumption()==1,"source endtickheatreset,fielddecay1,previousfuelledger");
            var lens=new ItemStack(ModItems.AMS_LENS.get());com.hbm.ntm.item.AmsLensItem.setLensDamage(lens,com.hbm.ntm.item.AmsLensItem.LEGACY_MAX_DAMAGE-99);stabilizer.getItems().setStackInSlot(0,lens);stabilizer.handleLegacyButton(player,99,0);stabilizer.setPower(100000000);DfcStabilizerBlockEntity.serverTick(level,spos,stabilizer.getBlockState(),stabilizer);check(stabilizer.getPower()==100000000L-96059601L&&stabilizer.getItems().getStackInSlot(0).isEmpty()&&stabilizer.getBeam()==4&&core.getField()==99,"source watts99 fourthpower cost andexactlast99lenswear removeslens whilefieldmax remains99");
            stabilizer.getItems().setStackInSlot(0,new ItemStack(ModItems.AMS_LENS.get()));stabilizer.setPower(100000000);level.setBlock(spos.south(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);DfcStabilizerBlockEntity.serverTick(level,spos,stabilizer.getBlockState(),stabilizer);check(stabilizer.getPower()==100000000&&stabilizer.getBeam()==0&&com.hbm.ntm.item.AmsLensItem.getLensDamage(stabilizer.getItems().getStackInSlot(0))==0,"sourceblockedstabilizer spends neitherHE norlens");
            level.setBlock(pos.east(2),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),Block.UPDATE_ALL);int before=core.getFuel1().getFill();DfcEmitterBlockEntity.serverTick(level,pos,emitter.getBlockState(),emitter);check(level.getBlockState(pos.east(2)).isAir()&&emitter.getBeam()==2&&core.getFuel1().getFill()==before&&emitter.getCryogelTank().getFill()==80,"source liquidvaporization stops beam beforecore and previouspulse consumes20cryogel");
            emitter.getCryogelTank().setFill(19);DfcEmitterBlockEntity.serverTick(level,pos,emitter.getBlockState(),emitter);check(level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LAVA),"source emitter previouspulse and insufficientcryogel replaceit withlava before nextpulse");
        }finally{for(int slot=0;slot<3;slot++)core.getItems().setStackInSlot(slot,ItemStack.EMPTY);stabilizer.getItems().setStackInSlot(0,ItemStack.EMPTY);for(var at:List.of(pos,cpos,rpos,spos,pos.east(2),spos.south()))level.setBlock(at,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcFaults", timeoutTicks = 1200)
    public static void dfcCoreSourceMeltdownAndReceiverFaultsInvokeExistingEffectsAtExactBoundaries(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(176200,200,160000));var forced=new ArrayList<net.minecraft.world.level.ChunkPos>();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){var cp=new net.minecraft.world.level.ChunkPos(pos.offset(x*16,0,z*16));forced.add(cp);level.setChunkForced(cp.x,cp.z,true);level.getChunkAt(pos.offset(x*16,0,z*16));}boolean[] done={false};
        helper.onEachTick(()->{if(done[0]||forced.stream().anyMatch(cp->!level.areEntitiesLoaded(cp.toLong())))return;done[0]=true;level.setBlock(pos,ModBlocks.DFC_CORE.get().defaultBlockState(),Block.UPDATE_ALL);var core=(DfcCoreBlockEntity)level.getBlockEntity(pos);var area=new net.minecraft.world.phys.AABB(pos).inflate(64);
            try{var runtime=core.getClientSyncTag();runtime.putInt("heat",1);runtime.putInt("field",1);core.handleClientSyncTag(runtime);DfcCoreBlockEntity.serverTick(level,pos,core.getBlockState(),core);var blasts=level.getEntitiesOfClass(com.hbm.ntm.entity.logic.NukeExplosionMk3Entity.class,area);check(blasts.size()==1&&!level.getEntitiesOfClass(com.hbm.ntm.entity.effect.CloudFleijaRainbowEntity.class,area).isEmpty(),"source heat==field invokes exactexisting Fleija+rainbow carriers");var nbt=new net.minecraft.nbt.CompoundTag();blasts.get(0).saveWithoutId(nbt);check(nbt.getInt("destructionRange")==50,"source emptyfuel meltdownminimumsize50");for(var entity:level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,area))if(!(entity instanceof net.minecraft.world.entity.player.Player))entity.discard();
                com.hbm.ntm.entity.logic.NukeExplosionMk3Entity.registerAntiTeleportEntry(level,pos.getX(),pos.getY(),pos.getZ(),100);runtime=core.getClientSyncTag();runtime.putInt("heat",1);runtime.putInt("field",1);core.handleClientSyncTag(runtime);float before=com.hbm.handler.radiation.ChunkRadiationManager.getRadiation(level,pos);DfcCoreBlockEntity.serverTick(level,pos,core.getBlockState(),core);check(core.isMeltdownTick()&&level.getEntitiesOfClass(com.hbm.ntm.entity.logic.NukeExplosionMk3Entity.class,area).isEmpty(),"source antiTeleport blocks Fleija andsetsfallbackflag");check(com.hbm.handler.radiation.ChunkRadiationManager.getRadiation(level,pos)>=before+100F,"source blockedmeltdown credits100chunkradiation throughcurrentmanager");
                level.removeBlock(pos,false);level.setBlock(pos,ModBlocks.DFC_RECEIVER.get().defaultBlockState(),Block.UPDATE_ALL);var receiver=(DfcReceiverBlockEntity)level.getBlockEntity(pos);var facing=receiver.getBlockState().getValue(com.hbm.ntm.block.DfcMachineBlock.FACING);receiver.addEnergy(level,pos,1,facing.getOpposite());receiver.getCryogelTank().setFill(19);DfcReceiverBlockEntity.serverTick(level,pos,receiver.getBlockState(),receiver);check(level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LAVA),"source receiver insufficient20cryogel becomeslava after outputphase");
                level.setBlock(pos,ModBlocks.DFC_RECEIVER.get().defaultBlockState(),Block.UPDATE_ALL);receiver=(DfcReceiverBlockEntity)level.getBlockEntity(pos);receiver.addEnergy(level,pos,1,receiver.getBlockState().getValue(com.hbm.ntm.block.DfcMachineBlock.FACING));check(level.getBlockState(pos).isAir(),"source receiver wrongincomingdirection destroysit and invokes existing2.5explosion");
            }finally{for(var e:level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,area))if(!(e instanceof net.minecraft.world.entity.player.Player))e.discard();com.hbm.ntm.entity.logic.NukeExplosionMk3Entity.clearAntiTeleportEntries(level);level.removeBlock(pos,false);for(var cp:forced)level.setChunkForced(cp.x,cp.z,false);}helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcControlSource")
    public static void dfcEmitterAndStabilizerExposeTheirSourceRorControlsAndDurability(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(175600,200,160000));level.getChunkAt(pos);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        level.setBlock(pos,ModBlocks.DFC_EMITTER.get().defaultBlockState(),Block.UPDATE_ALL);var emitter=(DfcEmitterBlockEntity)level.getBlockEntity(pos);
        try{check((Object)emitter instanceof com.hbm.ntm.api.redstoneoverradio.RORInteractive,"source emitter exposes actual ROR interface");var ror=(com.hbm.ntm.api.redstoneoverradio.RORInteractive)(Object)emitter;com.hbm.ntm.api.redstoneoverradio.ROR.run(ror,"setPower!0");check(emitter.getWatts()==0,"source ROR accepts0 then nexttick clamps to1");com.hbm.ntm.api.redstoneoverradio.ROR.run(ror,"switch!on");check(emitter.isOn(),"source emitter switch on");com.hbm.ntm.api.redstoneoverradio.ROR.run(ror,"toggle");check(!emitter.isOn(),"source emitter toggle");boolean rejected=false;try{com.hbm.ntm.api.redstoneoverradio.ROR.run(ror,"setpower!999");}catch(com.hbm.ntm.api.redstoneoverradio.RORFunctionException invalid){rejected=true;}check(rejected&&emitter.getWatts()==0,"source ROR outofrange rejects without altering configuredstate");com.hbm.ntm.api.redstoneoverradio.ROR.run(ror,"setpower!100");check(emitter.getWatts()==100,"source ROR maximum100 accepted");}
        finally{level.removeBlock(pos,false);}
        level.setBlock(pos,ModBlocks.DFC_STABILIZER.get().defaultBlockState(),Block.UPDATE_ALL);var stabilizer=(DfcStabilizerBlockEntity)level.getBlockEntity(pos);
        try{check((Object)stabilizer instanceof com.hbm.ntm.api.redstoneoverradio.RORInteractive&&(Object)stabilizer instanceof com.hbm.ntm.api.redstoneoverradio.RORValueProvider,"source stabilizer exposes both actual ROR interfaces");var ror=(com.hbm.ntm.api.redstoneoverradio.RORInteractive)(Object)stabilizer;com.hbm.ntm.api.redstoneoverradio.ROR.run(ror,"setpower!33");check(stabilizer.getWatts()==33,"source stabilizer ROR sets actual watts");check("0".equals(((com.hbm.ntm.api.redstoneoverradio.RORValueProvider)(Object)stabilizer).provideRORValue("VAL:durability")),"empty source lens durability0");}
        finally{level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcFieldSnapshot")
    public static void dfcCoreRuntimeSnapshotCarriesSourceFieldWithoutRestoringServerInventory(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(175700,200,160000));var block=ModBlocks.DFC_CORE.get();var source=new DfcCoreBlockEntity(pos,block.defaultBlockState());var receiver=new DfcCoreBlockEntity(pos,block.defaultBlockState());source.setLevel(helper.getLevel());receiver.setLevel(helper.getLevel());source.applyField(77);receiver.getItems().setStackInSlot(1,new ItemStack(Items.DIAMOND,3));receiver.handleUpdateTag(source.getUpdateTag());check(receiver.getField()==77,"source core field reaches concrete runtime receiver");check(receiver.getItems().getStackInSlot(1).getCount()==3,"runtime core snapshot never reloads server inventory");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFusionLastBranches")
    public static void fusionNativeKlystronForgeForwardingBreederSwordAndSelectorsReachSourceBoundaries(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(174800,200,160000));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        java.util.function.BiFunction<BlockPos,Block,BlockEntity> place=(at,block)->{var state=block.defaultBlockState();var core=(com.hbm.ntm.multiblock.MultiblockCoreBlock)block;var layout=core.getMultiblockLayout(state,level,at);for(var offset:layout.checkOffsets()){level.getChunkAt(at.offset(offset));level.setBlock(at.offset(offset),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);}level.setBlock(at,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,at,state,null,new ItemStack(block));return level.getBlockEntity(at);};
        var k=(FusionKlystronBlockEntity)place.apply(pos,ModBlocks.FUSION_KLYSTRON.get());var direction=k.getBlockState().getValue(HorizontalMachineBlock.FACING).getOpposite();var tpos=pos.relative(direction,12);var torus=(FusionTorusBlockEntity)place.apply(tpos,ModBlocks.FUSION_TORUS.get());
        try{for(int pass=0;pass<3;pass++){FusionTorusBlockEntity.serverTick(level,tpos,torus.getBlockState(),torus);FusionKlystronBlockEntity.serverTick(level,pos,k.getBlockState(),k);com.hbm.ntm.uninos.networkproviders.KlystronNodespace.tick(level);}k.setOutputTarget(10000);k.setPower(500000);k.getAirTank().setFill(k.getAirTank().getMaxFill());long before=torus.getKlystronEnergy();FusionKlystronBlockEntity.serverTick(level,pos,k.getBlockState(),k);check(k.getOutput()==10000&&torus.getKlystronEnergy()==before+10000,"actual source normal Klystron native network injects exact KyU");com.hbm.ntm.uninos.networkproviders.KlystronNodespace.tick(level);check(torus.getKlystronEnergy()==before+10000,"passive dedicated network does not doubleinject direct source output");
            player.setPos(Vec3.atCenterOf(tpos));var selected=FusionTorusBlockEntity.recipeSelectionTag("fus.dd");check(torus.canReceiveClientControl(player,selected),"source actual nearby currentTorus selector permission");torus.receiveControl(player,selected);check(torus.getSelectedRecipeName().equals("fus.dd"),"source actualselection reaches torus module");player.setPos(tpos.getX()+100D,tpos.getY(),tpos.getZ());check(!torus.canReceiveClientControl(player,selected),"source Torus distantselector denied");
        }finally{for(int slot=0;slot<3;slot++)torus.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(tpos,false);}
        var fpos=pos.offset(64,0,0);level.getChunkAt(fpos);level.setBlock(fpos,ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState(),Block.UPDATE_ALL);var forge=(FusionPlasmaForgeBlockEntity)level.getBlockEntity(fpos);
        try{FusionPlasmaForgeBlockEntity.serverTick(level,fpos,forge.getBlockState(),forge);com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.tick(level);var outputDir=forge.getBlockState().getValue(HorizontalMachineBlock.FACING).getClockWise().getOpposite();var node=com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.getNode(level,fpos.relative(outputDir,5).above(2));long[] received={0};double[] neutron={0};float[] color={0};int[] hits={0};node.getPlasmaNet().addReceiver(new com.hbm.ntm.fusion.FusionPowerReceiver(){public boolean receivesFusionPower(){return true;}public void receiveFusionPower(long power,double flux,float r,float g,float b){received[0]=power;neutron[0]=flux;color[0]=r;hits[0]++;}});
            forge.receiveFusionPower(101,20,0.1F,0.2F,0.3F);FusionPlasmaForgeBlockEntity.serverTick(level,fpos,forge.getBlockState(),forge);check(received[0]==76&&neutron[0]==20D&&color[0]==0.1F&&hits[0]==1,"actual source forge forwards ceil75percent and allneutron/RGB");FusionPlasmaForgeBlockEntity.serverTick(level,fpos,forge.getBlockState(),forge);check(hits[0]==1,"source forge resets input plasma and doesnotforward twice");
            player.setPos(Vec3.atCenterOf(fpos));var request=com.hbm.ntm.recipe.GenericMachineRecipeSelector.selectionTag("null");check(forge.canReceiveClientControl(player,request),"source forge nearbyselector permission");forge.receiveControl(player,request);check(forge.getSelectedRecipeName().equals("null"),"source forge actualnullselector");player.setPos(fpos.getX()+100D,fpos.getY(),fpos.getZ());check(!forge.canReceiveClientControl(player,request),"source forge distantselector denied");
        }finally{level.removeBlock(fpos,false);}
        var bpos=pos.offset(128,0,0);level.getChunkAt(bpos);level.setBlock(bpos,ModBlocks.FUSION_BREEDER.get().defaultBlockState(),Block.UPDATE_ALL);var breeder=(FusionBreederBlockEntity)level.getBlockEntity(bpos);
        try{var sword=new ItemStack(ModItems.METEORITE_SWORD_IRRADIATED.get(),2);sword.getOrCreateTag().putString("old_item","notcopied");breeder.getItems().setStackInSlot(1,sword);breeder.receiveFusionPower(0,10001,0,0,0);check(breeder.getItems().getStackInSlot(1).getCount()==1&&breeder.getItems().getStackInSlot(2).is(ModItems.METEORITE_SWORD_FUSED.get())&&!breeder.getItems().getStackInSlot(2).hasTag(),"source special sword transformation oneinput/newoutput without inputNBT");breeder.receiveFusionPower(0,10001,0,0,0);check(breeder.getItems().getStackInSlot(1).getCount()==1&&breeder.getItems().getStackInSlot(2).getCount()==1,"source occupied sword output blocks another special conversion");
            var identifier=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());com.hbm.ntm.item.FluidIdentifierItem.setType(identifier,HbmFluids.WATER,true);breeder.getItems().setStackInSlot(0,identifier);FusionBreederBlockEntity.serverTick(level,bpos,breeder.getBlockState(),breeder);check(breeder.getInputTank().getTankType()==HbmFluids.WATER&&!breeder.receivesFusionPower(),"source actual identifier controls fluidselection while breeder remains neutrononly");
        }finally{for(int slot=0;slot<3;slot++)breeder.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(bpos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFusionMenus")
    public static void fusionFourActualMenuDataSlotsAndEightPacketReceiversKeepExactSourceState(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(174000,200,160000));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int n=0;
        for(var block:List.of(ModBlocks.FUSION_TORUS.get(),ModBlocks.FUSION_KLYSTRON.get(),ModBlocks.FUSION_PLASMA_FORGE.get(),ModBlocks.FUSION_BREEDER.get())){
            var factory=(net.minecraft.world.level.block.EntityBlock)block;var at=pos.offset(n++*64,0,0);var host=factory.newBlockEntity(at,block.defaultBlockState());var receiver=factory.newBlockEntity(at,block.defaultBlockState());host.setLevel(level);receiver.setLevel(level);
            var seed=host.saveWithoutMetadata();seed.putLong("maxPower",5000000000L);seed.putLong("power",3000000123L);seed.putDouble("progress0",0.314159D);seed.putDouble("bonus0",0.271828D);seed.putDouble("progress",32777.125D);seed.putFloat("temperature",123.5F);seed.putInt("booster",32779);seed.putInt("maxBooster",65539);seed.putLong("outputTarget",1000000);host.load(seed);
            if(host instanceof FusionTorusBlockEntity t){var runtime=t.getClientSyncTag();runtime.putLong("klystronEnergy",3000000123L);runtime.putLong("plasmaEnergy",4000000123L);runtime.putDouble("fuelConsumption",0.125D);t.handleClientSyncTag(runtime);}
            var sm=((net.minecraft.world.MenuProvider)host).createMenu(1,player.getInventory(),player);var cm=((net.minecraft.world.MenuProvider)receiver).createMenu(2,player.getInventory(),player);
            sm.addSlotListener(new net.minecraft.world.inventory.ContainerListener(){public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack){}public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,int value){cm.setData(slot,value);}});sm.broadcastChanges();
            if(cm instanceof com.hbm.ntm.menu.FusionTorusMenu m)check(m.getKlystronEnergy()==3000000123L&&m.getPlasmaEnergy()==4000000123L&&m.getProgress()==0.314159D&&m.getBonus()==0.271828D&&m.getTemperature()==123.5D,"source torus real datalisteners preserve exactlong/double/cooling state");
            if(cm instanceof com.hbm.ntm.menu.FusionKlystronMenu m)check(m.getPower()==3000000123L&&m.getMaxPower()==5000000000L&&m.getOutputTarget()==1000000,"source klystron actual dynamiclong datalisteners");
            if(cm instanceof com.hbm.ntm.menu.FusionPlasmaForgeMenu m)check(m.getPower()==3000000123L&&m.getMaxPower()==5000000000L&&m.getProgress()==0.314159D&&m.getBooster()==32779&&m.getMaxBooster()==65539,"source forge actual dynamiclong/double/int booster datalisteners");
            if(cm instanceof com.hbm.ntm.menu.FusionBreederMenu m)check(m.getProgress()==32777.125D,"source breeder exactdouble progress datalistener");
        }
        for(var block:List.of(ModBlocks.FUSION_TORUS.get(),ModBlocks.FUSION_KLYSTRON.get(),ModBlocks.FUSION_PLASMA_FORGE.get(),ModBlocks.FUSION_BREEDER.get(),ModBlocks.FUSION_BOILER.get(),ModBlocks.FUSION_MHDT.get(),ModBlocks.FUSION_COUPLER.get(),ModBlocks.FUSION_KLYSTRON_CREATIVE.get())){
            var factory=(net.minecraft.world.level.block.EntityBlock)block;var at=pos.offset(n++*64,0,0);var source=factory.newBlockEntity(at,block.defaultBlockState());var receiver=factory.newBlockEntity(at,block.defaultBlockState());source.setLevel(level);receiver.setLevel(level);((com.hbm.ntm.network.HbmLegacyLoadedTile)source).setMuffled(true);
            var runtime=((com.hbm.ntm.network.HbmTileSyncable)source).getClientSyncTag();runtime.putLong("plasmaEnergySync",3000000123L);runtime.putDouble("neutronEnergySync",32777.125D);runtime.putBoolean("connected",true);runtime.putDouble("progress",32777.125D);receiver.handleUpdateTag(runtime);check(((com.hbm.ntm.network.HbmLegacyLoadedTile)receiver).isMuffled(),"source loadedstate survives all8 concrete snapshot receivers");
            if(receiver instanceof FusionKlystronCreativeBlockEntity creative)check(creative.isConnected(),"source creative actual connected snapshotreceiver");
            if(receiver instanceof FusionBoilerBlockEntity||receiver instanceof FusionMHDTBlockEntity){var f=receiver.getClass().getDeclaredField("plasmaEnergy");f.setAccessible(true);check(f.getLong(receiver)==3000000123L,"actual source clientplasma backingfield exactlong");}
            if(receiver instanceof FusionBreederBlockEntity){var f=receiver.getClass().getDeclaredField("neutronEnergy");f.setAccessible(true);check(f.getDouble(receiver)==32777.125D,"actual source clientneutron backingfield exactdouble");}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFusionRecipes")
    public static void fusionTorusThreeFactorAndForgeBoosterRecipesKeepSourceGatesDebitsAndPlasmaFractions(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var pos=helper.absolutePos(new BlockPos(172300,200,160000));level.getChunkAt(pos);
        var extra=new com.hbm.ntm.recipe.GenericMachineRecipeExtraData(java.util.Optional.empty(),java.util.Optional.of(new com.hbm.ntm.recipe.GenericMachineRecipeExtraData.Fusion(50,101,20,0.1F,0.2F,0.3F)));
        var recipe=new com.hbm.ntm.recipe.GenericMachineRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"audit_torus_three"),com.hbm.ntm.recipe.GenericMachineRecipe.Machine.FUSION_REACTOR,"audit_torus_three",10,1000,List.of(),List.of(new HbmFluidStack(HbmFluids.WATER,7),new HbmFluidStack(HbmFluids.OIL,11),new HbmFluidStack(HbmFluids.HEATINGOIL,13)),List.of(HbmItemOutput.of(new ItemStack(Items.DIAMOND,2))),List.of(new HbmFluidStack(HbmFluids.STEAM,17)),List.of(),ItemStack.EMPTY,false,extra,null,null,-100);
        var forgeExtra=new com.hbm.ntm.recipe.GenericMachineRecipeExtraData(java.util.Optional.of(new com.hbm.ntm.recipe.GenericMachineRecipeExtraData.PlasmaForge(50)),java.util.Optional.empty());
        var forgeRecipe=new com.hbm.ntm.recipe.GenericMachineRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"audit_forge_booster"),com.hbm.ntm.recipe.GenericMachineRecipe.Machine.PLASMA_FORGE,"audit_forge_booster",4,1000,List.of(HbmIngredient.of(Items.DIRT,1)),List.of(new HbmFluidStack(HbmFluids.WATER,7)),List.of(HbmItemOutput.of(new ItemStack(Items.DIAMOND,2))),List.of(),List.of(),ItemStack.EMPTY,false,forgeExtra,null,null,-100);
        var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);recipes.add(recipe);recipes.add(forgeRecipe);manager.replaceRecipes(recipes);level.setBlock(pos,ModBlocks.FUSION_TORUS.get().defaultBlockState(),Block.UPDATE_ALL);var torus=(FusionTorusBlockEntity)level.getBlockEntity(pos);
        long[] plasma=new long[4];double[] flux=new double[4];float[] red=new float[4];int[] hits=new int[4];
        try{
            FusionTorusBlockEntity.serverTick(level,pos,torus.getBlockState(),torus);com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.tick(level);int index=0;for(Direction direction:new Direction[]{Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST}){int n=index++;var node=com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.getNode(level,pos.relative(direction,7).above(2));check(node!=null,"actual torus dedicated node exists");node.getPlasmaNet().addReceiver(new com.hbm.ntm.fusion.FusionPowerReceiver(){public boolean receivesFusionPower(){return true;}public void receiveFusionPower(long p,double f,float r,float g,float b){plasma[n]=p;flux[n]=f;red[n]=r;hits[n]++;}});}
            var north = com.hbm.ntm.uninos.networkproviders.PlasmaNodespace.getNode(level, pos.north(7).above(2))
                    .getPlasmaNet();
            var removed = new FusionBoilerBlockEntity(pos.north(10), ModBlocks.FUSION_BOILER.get().defaultBlockState());
            removed.setLevel(level);
            removed.setRemoved();
            north.addReceiver(removed);
            check(north.receiverSnapshot().contains(removed) && !north.liveReceivers().contains(removed)
                    && north.liveReceivers().size() == 1 && north.firstLiveReceiver() == north.liveReceivers().get(0),
                    "passive net keeps entries but counting and delivery skip removed machines");
            check(torus.selectRecipe(recipe.getInternalName()),"source current threeinput recipe selected");
            for(int scenario=0;scenario<5;scenario++){
                var initial=torus.saveWithoutMetadata();initial.putFloat("temperature",scenario==1?293F:120F);initial.putDouble("progress0",0.98D);initial.putDouble("bonus0",0D);torus.load(initial);torus.setTilted(scenario==2);torus.setPower(torus.getMaxPower());torus.getItems().setStackInSlot(2,scenario==3?new ItemStack(Items.DIAMOND,64):ItemStack.EMPTY);torus.getRecipeTank(0).setFill(4000);torus.getRecipeTank(1).setFill(1000);torus.getRecipeTank(2).setFill(500);torus.getRecipeTank(3).setFill(0);torus.addKlystronEnergy(scenario==0?49:50);long before=torus.getPower();int hitBefore=java.util.Arrays.stream(hits).sum();
                FusionTorusBlockEntity.serverTick(level,pos,torus.getBlockState(),torus);
                if(scenario<4)check(!torus.didProcess()&&torus.getPower()==before&&torus.getRecipeTank(0).getFill()==4000&&java.util.Arrays.stream(hits).sum()==hitBefore,"source torus ignition/cryo/tilt/fulloutput gates precede allresource debit");
                else{check(torus.didProcess()&&torus.getPower()==before-250&&torus.getRecipeTank(0).getFill()==3998&&torus.getRecipeTank(1).getFill()==997&&torus.getRecipeTank(2).getFill()==496,"source minfactor0.25 uses ceil exact3fluid/HE costs");check(torus.getItems().getStackInSlot(2).getCount()==2&&torus.getRecipeTank(3).getFill()==17,"source one completed torusbatch exact item/fluid output");for(int n=0;n<4;n++)check(plasma[n]==12&&flux[n]==5D&&red[n]==0.1F,"source fourreceivers get ceil26*0.4375 plasma plus fullscaled neutron/RGB");}
            }
            check(torus.getKlystronEnergy() == 0 && torus.getKlystronEnergySync() == 50,
                    "ignition input is spent but remains visible for this tick");
            var sync = new com.hbm.ntm.network.HbmTileBinarySyncState();
            var snapshot = com.hbm.ntm.network.ModMessages.bufPacket(torus, torus).payload();
            check(sync.shouldSend(snapshot, 1), "first ignition snapshot is sent");
            torus.addKlystronEnergy(7);
            check(torus.getClientSyncTag().getLong("klystronEnergy") == 50, "next input cannot change this tick's snapshot");
            var pending = com.hbm.ntm.network.ModMessages.bufPacket(torus, torus).payload();
            check(!sync.shouldSend(pending, 2) && sync.shouldSend(pending, 20),
                    "pending ignition does not bypass duplicate suppression or scheduled resends");
            var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                torus.serializeLegacyBufPacket(packet);
                var mirror = new FusionTorusBlockEntity(pos, torus.getBlockState());
                mirror.deserializeLegacyBufPacket(packet);
                check(mirror.getKlystronEnergySync() == 50 && mirror.getKlystronEnergy() == 0,
                        "the binary reading is not a second ignition credit");
            } finally {
                packet.release();
            }
            FusionTorusBlockEntity.serverTick(level, pos, torus.getBlockState(), torus);
            check(!torus.didProcess() && torus.getKlystronEnergySync() == 7, "only the new input counts next tick");
            check(sync.shouldSend(com.hbm.ntm.network.ModMessages.bufPacket(torus, torus).payload(), 21),
                    "a changed reading is sent with the next tick");
            manager.replaceRecipes(saved);
            FusionTorusBlockEntity.serverTick(level, pos, torus.getBlockState(), torus);
            check(torus.getKlystronEnergySync() == 0 && torus.getRecipeTank(0).getFill() == 3998
                    && torus.getRecipeTank(3).getFill() == 17, "missing recipe preserves fuel and product");
            manager.replaceRecipes(recipes);
            check(torus.selectRecipe("null"), "clear selection");
            FusionTorusBlockEntity.serverTick(level, pos, torus.getBlockState(), torus);
            check(torus.selectRecipe(recipe.getInternalName()) && torus.getRecipeTank(0).getFill() == 3998
                    && torus.getRecipeTank(1).getFill() == 997 && torus.getRecipeTank(2).getFill() == 496
                    && torus.getRecipeTank(3).getFill() == 17, "deselecting and reselecting retains all four tanks");
        } finally {
            manager.replaceRecipes(saved);
            for (int slot = 0; slot < 3; slot++) torus.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        manager.replaceRecipes(recipes);
        level.setBlock(pos,ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState(),Block.UPDATE_ALL);var forge=(FusionPlasmaForgeBlockEntity)level.getBlockEntity(pos);
        try{check(forge.selectRecipe(forgeRecipe.getInternalName()),"current forge recipe selected");var initial=forge.saveWithoutMetadata();initial.putInt("booster",2);initial.putInt("maxBooster",2);forge.load(initial);forge.getItems().setStackInSlot(3,new ItemStack(Items.DIRT,2));forge.getInputTank().setFill(14);forge.setPower(10000);forge.receiveFusionPower(49,20,0.1F,0.2F,0.3F);FusionPlasmaForgeBlockEntity.serverTick(level,pos,forge.getBlockState(),forge);check(!forge.didProcess()&&forge.getBooster()==2&&forge.getPower()==10000,"source forge ignition miss preserves resources and booster");
            forge.receiveFusionPower(50,20,0.1F,0.2F,0.3F);FusionPlasmaForgeBlockEntity.serverTick(level,pos,forge.getBlockState(),forge);check(forge.didProcess()&&forge.getItems().getStackInSlot(3).getCount()==1&&forge.getItems().getStackInSlot(15).getCount()==2&&forge.getInputTank().getFill()==7&&forge.getPower()==9000&&forge.getBooster()==1,"source forge booster4x duration4 completesone exactHE/item/fluid cycle and decrementsone");forge.getItems().setStackInSlot(15,new ItemStack(Items.DIAMOND,64));forge.receiveFusionPower(50,20,0,0,0);FusionPlasmaForgeBlockEntity.serverTick(level,pos,forge.getBlockState(),forge);check(!forge.didProcess()&&forge.getPower()==9000&&forge.getBooster()==1&&forge.getInputTank().getFill()==7,"source full forge output preserves input/booster/HE");
            forge.getItems().setStackInSlot(15, ItemStack.EMPTY);
            check(forge.selectRecipe("null") && !forge.selectRecipe("missing_forge_recipe"), "clear forge recipe");
            forge.receiveFusionPower(50, 20, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, forge.getBlockState(), forge);
            check(!forge.didProcess() && forge.getSelectedRecipeName().equals("null")
                    && forge.getPower() == 9000 && forge.getInputTank().getFill() == 7 && forge.getBooster() == 1
                    && forge.getItems().getStackInSlot(3).getCount() == 1 && forge.getItems().getStackInSlot(15).isEmpty(),
                    "available inputs and plasma must not restart an explicitly deselected forge");
        }finally{manager.replaceRecipes(saved);for(int slot=0;slot<16;slot++)forge.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "plasmaForgeIgnitionSwitch")
    public static void fusionPlasmaForgeWaitsForIgnitionBeforeSwitchingPlateRecipes(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(172030, 200, 160000));
        level.getChunkAt(pos);
        var state = ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var forge = (FusionPlasmaForgeBlockEntity) level.getBlockEntity(pos);
        var pipe = forge.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
        var iron = new ItemStack(ModItems.legacyItem("plate_cast_iron").get());
        try {
            check(forge.selectRecipe("plsm.weldtungsten") && forge.getInputTank().getTankType() == HbmFluids.OXYGEN,
                    "the tungsten selection configures its oxygen tank");
            forge.setPower(6000L);
            forge.getInputTank().setFill(1000);
            check(pipe.isItemValid(1, iron) && !pipe.isItemValid(2, iron) && pipe.insertItem(1, iron.copy(), false).isEmpty(),
                    "a single iron plate may arrive through the first input before ignition");
            forge.receiveFusionPower(499999L, 0, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            check(forge.getSelectedRecipeName().equals("plsm.weldtungsten") && !forge.didProcess() && forge.getPower() == 6000L
                    && forge.getInputTank().getTankType() == HbmFluids.OXYGEN && forge.getInputTank().getFill() == 1000
                    && ItemStack.matches(pipe.getStackInSlot(1), iron), "below ignition retains the recipe, oxygen, HE and incoming plate");

            forge.getInputTank().drain(1000, false);
            forge.receiveFusionPower(500000L, 0, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            check(forge.getSelectedRecipeName().equals("plsm.weldiron") && !forge.didProcess() && forge.getPower() == 6000L
                    && forge.getProgress() == 0 && ItemStack.matches(pipe.getStackInSlot(1), iron),
                    "the ignition threshold permits switching on a partial delivery without spending HE");
            forge.receiveFusionPower(500000L, 0, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            check(!forge.didProcess() && forge.getPower() == 6000L && forge.getProgress() == 0,
                    "ignition alone cannot start a partial iron batch");
            check(pipe.insertItem(1, iron.copy(), false).isEmpty(), "the second plate completes the recipe input");
            for (int tick = 0; tick < 50; tick++) {
                forge.receiveFusionPower(500000L, 0, 0, 0, 0);
                FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            }
            check(forge.didProcess() && forge.getPower() == 1000L && pipe.getStackInSlot(1).isEmpty()
                    && ItemStack.matches(pipe.extractItem(13, 64, false), new ItemStack(ModItems.legacyItem("plate_welded_iron").get())),
                    "the switched forge charges 50 ticks at 100 HE and welds both plates into one");
        } finally {
            forge.getItems().setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START, ItemStack.EMPTY);
            forge.getItems().setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "plasmaForgeInputLimits")
    public static void fusionPlasmaForgeRejectsShadowedAndUnreachableInputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var machine = GenericMachineRecipe.Machine.PLASMA_FORGE;
        var heat = new com.hbm.ntm.recipe.GenericMachineRecipeExtraData(java.util.Optional.of(
                new com.hbm.ntm.recipe.GenericMachineRecipeExtraData.PlasmaForge(50)), java.util.Optional.empty());
        var output = List.of(HbmItemOutput.of(new ItemStack(Items.EMERALD)));
        var choices = net.minecraft.world.item.crafting.Ingredient.of(Items.ENDER_PEARL, Items.CLAY_BALL);
        var active = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "forge_active"), machine,
                "test.forge.active", 1, 10, List.of(HbmIngredient.of(choices, 17)), List.of(), output, List.of(),
                List.of(), ItemStack.EMPTY, false, heat, "test.forge.group", null, 0);
        var shadow = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "forge_shadow"), machine,
                active.getInternalName(), 1, 20, List.of(HbmIngredient.of(Items.DIRT, 1)), List.of(), output, List.of(),
                List.of(), ItemStack.EMPTY, false, heat, "test.forge.group", null, 1);
        var locked = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "forge_locked"), machine,
                "test.forge.locked", 1, 30, List.of(HbmIngredient.of(Items.SAND, 1)), List.of(), output, List.of(),
                List.of("alt.plates"), ItemStack.EMPTY, false, heat, "test.forge.group", null, 2);
        var pos = helper.absolutePos(new BlockPos(172065, 200, 160000));
        level.getChunkAt(pos);
        var state = ModBlocks.FUSION_PLASMA_FORGE.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var forge = (FusionPlasmaForgeBlockEntity) level.getBlockEntity(pos);
        var items = forge.getItems();
        try {
            manager.replaceRecipes(List.of(active, shadow, locked));
            check(forge.selectRecipe(active.getInternalName()), "forge accepts the visible recipe");
            var pipe = forge.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            var menu = new com.hbm.ntm.menu.FusionPlasmaForgeMenu(0, FakePlayerFactory.getMinecraft(level).getInventory(), forge);
            var input = menu.getSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START);
            for (var item : List.of(Items.ENDER_PEARL, Items.DIRT, Items.SAND)) {
                var stack = new ItemStack(item);
                check(!input.mayPlace(stack) && !pipe.isItemValid(1, stack)
                        && ItemStack.matches(pipe.insertItem(1, stack.copy(), true), stack)
                        && ItemStack.matches(pipe.insertItem(1, stack.copy(), false), stack) && pipe.getStackInSlot(1).isEmpty(),
                        "menu and automation reject an unreachable, shadowed or locked recipe for " + item);
            }
            check(input.mayPlace(new ItemStack(Items.CLAY_BALL)), "the reachable alternative remains valid in the menu");
            checkSingleSlotBatchCapacity(pipe, 1);
            forge.setPower(100L);
            forge.receiveFusionPower(50L, 0, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            check(forge.getSelectedRecipeDefinition() == active && forge.getPower() == 90L
                    && ItemStack.matches(pipe.getStackInSlot(1), new ItemStack(Items.CLAY_BALL))
                    && ItemStack.matches(pipe.extractItem(13, 64, false), new ItemStack(Items.EMERALD)),
                    "a reachable 17-item batch uses the visible recipe's price and keeps the remainder");
            items.setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START, ItemStack.EMPTY);
            items.setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_BLUEPRINT, com.hbm.ntm.item.ItemBlueprints.make("alt.plates"));
            var sand = new ItemStack(Items.SAND);
            check(input.mayPlace(sand) && pipe.insertItem(1, sand.copy(), false).isEmpty(), "the correct blueprint unlocks the alternate input");
            forge.receiveFusionPower(50L, 0, 0, 0, 0);
            FusionPlasmaForgeBlockEntity.serverTick(level, pos, state, forge);
            check(forge.getSelectedRecipeDefinition() == locked && forge.getPower() == 90L && ItemStack.matches(pipe.getStackInSlot(1), sand),
                    "the authorized switch retains the new input");
        } finally {
            manager.replaceRecipes(original);
            items.setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_BLUEPRINT, ItemStack.EMPTY);
            items.setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_INPUT_START, ItemStack.EMPTY);
            items.setStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFusionDynamic")
    public static void fusionPlasmaForgeDynamicPowerRestoresCapacityBeforeOwnedPowerForDiskAndSnapshot(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(172000,200,160000));var block=ModBlocks.FUSION_PLASMA_FORGE.get();var host=new FusionPlasmaForgeBlockEntity(pos,block.defaultBlockState());host.setLevel(level);
        var initial=host.saveWithoutMetadata();initial.putLong("maxPower",5000000000L);initial.putLong("power",0);host.load(initial);host.setPower(3000000123L);check(host.getPower()==3000000123L,"source dynamic forge permits beyond-int owned HE before saving");
        var fresh=new FusionPlasmaForgeBlockEntity(pos,block.defaultBlockState());fresh.setLevel(level);fresh.load(host.saveWithoutMetadata());check(fresh.getMaxPower()==5000000000L&&fresh.getPower()==3000000123L,"source fresh disk must restore dynamic capacity before exact owned HE");
        var client=new FusionPlasmaForgeBlockEntity(pos,block.defaultBlockState());client.setLevel(level);client.handleUpdateTag(host.getUpdateTag());check(client.getMaxPower()==5000000000L&&client.getPower()==3000000123L,"source runtime snapshot restores long capacity and power without client clamp");
        var binary=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(binary);var binaryClient=new FusionPlasmaForgeBlockEntity(pos,block.defaultBlockState());binaryClient.setLevel(level);binaryClient.deserializeLegacyBufPacket(binary);check(binaryClient.getMaxPower()==5000000000L&&binaryClient.getPower()==3000000123L&&!binary.isReadable(),"source existing binary byteorder preserved while capacity restored first");}finally{binary.release();}
        var kstate=ModBlocks.FUSION_KLYSTRON.get().defaultBlockState();var k=new FusionKlystronBlockEntity(pos,kstate);k.setLevel(level);var kd=k.saveWithoutMetadata();kd.putLong("maxPower",100000000);kd.putLong("power",80000000);kd.putLong("outputTarget",1000000);k.load(kd);var kc=new FusionKlystronBlockEntity(pos,kstate);kc.setLevel(level);kc.handleUpdateTag(k.getUpdateTag());check(kc.getMaxPower()==100000000&&kc.getPower()==80000000,"source samefamily klystron snapshot restores full dynamicHE");
        binary=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{k.serializeLegacyBufPacket(binary);var kb=new FusionKlystronBlockEntity(pos,kstate);kb.setLevel(level);kb.deserializeLegacyBufPacket(binary);check(kb.getMaxPower()==100000000&&kb.getPower()==80000000&&!binary.isReadable(),"source klystron existingbinary order exact dynamicHE");}finally{binary.release();}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFusionSupports")
    public static void fusionKlystronMhdtAndBreederKeepExactSourceResourceAndStrictThresholdBoundaries(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(172100,200,160000));level.getChunkAt(pos);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        level.setBlock(pos,ModBlocks.FUSION_KLYSTRON.get().defaultBlockState(),Block.UPDATE_ALL);var k=(FusionKlystronBlockEntity)level.getBlockEntity(pos);
        try{ k.receiveControl(player,FusionKlystronBlockEntity.outputTargetControlTag(10000));FusionKlystronBlockEntity.serverTick(level,pos,k.getBlockState(),k);k.setPower(500000);k.getAirTank().setFill(k.getAirTank().getMaxFill());FusionKlystronBlockEntity.serverTick(level,pos,k.getBlockState(),k);check(k.getOutput()==10000&&k.getPower()==490000&&k.getAirTank().getFill()==k.getAirTank().getMaxFill()-2500,"source klystron full factor exact10kHE/2500air");
            k.setPower(250000);k.getAirTank().setFill(k.getAirTank().getMaxFill());FusionKlystronBlockEntity.serverTick(level,pos,k.getBlockState(),k);check(k.getOutput()==5000&&k.getPower()==245000&&k.getAirTank().getFill()==k.getAirTank().getMaxFill()-1250,"source half scaled factor exact resources");
            k.setPower(1);k.getAirTank().setFill(k.getAirTank().getMaxFill());FusionKlystronBlockEntity.serverTick(level,pos,k.getBlockState(),k);check(k.getOutput()==0&&k.getPower()==0,"below target/50 source suppression occurs after tiny exact debit");k.receiveControl(player,FusionKlystronBlockEntity.outputTargetControlTag(Long.MAX_VALUE));check(k.getOutputTarget()==1000000,"source target max clamps1million");k.receiveControl(player,FusionKlystronBlockEntity.outputTargetControlTag(-1));check(k.getOutputTarget()==0,"source target min clamps0");
            k.setOutputTarget(1_000_000);
            FusionKlystronBlockEntity.serverTick(level, pos, k.getBlockState(), k);
            k.setPower(50_000_000);
            k.setOutputTarget(0);
            FusionKlystronBlockEntity.serverTick(level, pos, k.getBlockState(), k);
            check(k.getMaxPower() == 1_000_000 && k.getPower() == 50_000_000,
                    "lowering the target restricts intake without deleting stored HE");
            check(k.transferPower(1000) == 1000 && k.getPower() == 50_000_000,
                    "an over-capacity klystron refuses a positive transfer without losing existing power");
            var restored = new FusionKlystronBlockEntity(pos, k.getBlockState());
            restored.load(k.saveWithoutMetadata());
            check(restored.getPower() == 50_000_000 && restored.getMaxPower() == 1_000_000,
                    "saved excess remains available after load");
            k.setOutputTarget(10_000);
            k.getAirTank().setFill(k.getAirTank().getMaxFill());
            FusionKlystronBlockEntity.serverTick(level, pos, k.getBlockState(), k);
            check(k.getPower() == 49_990_000 && k.getOutput() == 10_000, "lower target debits only delivered KyU");
            var chunk = level.getChunkAt(pos);
            chunk.setUnsaved(false);
            FusionKlystronBlockEntity.serverTick(level, pos, k.getBlockState(), k);
            check(chunk.isUnsaved() && k.getPower() == 49_980_000 && k.getOutput() == 10_000,
                    "stable output still persists the next HE and air debit");
            var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                k.serializeLegacyBufPacket(packet);
                restored.deserializeLegacyBufPacket(packet);
                check(!packet.isReadable() && restored.getPower() == k.getPower()
                        && restored.getAirTank().getFill() == k.getAirTank().getMaxFill() - 5_000
                        && restored.getOutput() == k.getOutput(), "stable output packet carries both stores");
            } finally {
                packet.release();
            }
        }finally{level.removeBlock(pos,false);}
        level.setBlock(pos,ModBlocks.FUSION_MHDT.get().defaultBlockState(),Block.UPDATE_ALL);var turbine=(FusionMHDTBlockEntity)level.getBlockEntity(pos);
        try{for(long plasma:new long[]{4999999,5000000}){turbine.getColdTank().setFill(100);turbine.getHotTank().setFill(0);turbine.receiveFusionPower(plasma,0,0,0,0);FusionMHDTBlockEntity.serverTick(level,pos,turbine.getBlockState(),turbine);long expected=(long)Math.floor(plasma*1.35D);if(plasma<5000000)expected/=2;check(turbine.getPower()==expected&&turbine.getColdTank().getFill()==50&&turbine.getHotTank().getFill()==50,"source MHDT threshold/floor/50cold-hot exact");}
            turbine.getColdTank().setFill(49);long before=turbine.getPower();turbine.receiveFusionPower(8000000,0,0,0,0);FusionMHDTBlockEntity.serverTick(level,pos,turbine.getBlockState(),turbine);check(turbine.getPower()==before&&turbine.getColdTank().getFill()==49,"source insufficientcoolant does not regenerate or debit old buffer");
        }finally{level.removeBlock(pos,false);}
        level.setBlock(pos,ModBlocks.FUSION_BREEDER.get().defaultBlockState(),Block.UPDATE_ALL);var breeder=(FusionBreederBlockEntity)level.getBlockEntity(pos);var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());
        try{var solid=new com.hbm.ntm.recipe.OutgasserRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"audit_fusion_solid"),HbmIngredient.of(Items.DIRT,1),java.util.Optional.of(new ItemStack(Items.DIAMOND,2)),java.util.Optional.empty(),true);var liquid=new com.hbm.ntm.recipe.FusionFluidBreederRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"audit_fusion_fluid"),new HbmFluidStack(HbmFluids.WATER,7),new HbmFluidStack(HbmFluids.STEAM,11));manager.replaceRecipes(List.of(solid,liquid));breeder.getItems().setStackInSlot(1,new ItemStack(Items.DIRT,2));breeder.getInputTank().setTankType(HbmFluids.WATER);breeder.getInputTank().setFill(14);
            var chunk = level.getChunkAt(pos);
            chunk.setUnsaved(false);
            breeder.receiveFusionPower(0, 10_000, 0, 0, 0);
            check(chunk.isUnsaved() && breeder.saveWithoutMetadata().getDouble("progress") == 10_000D,
                    "intermediate neutron progress is persisted without moving an item");
            check(breeder.getItems().getStackInSlot(2).isEmpty() && breeder.getProgress() == 10_000D,
                    "the exact threshold does not complete a cycle");
            breeder.receiveFusionPower(0, 1, 0, 0, 0);
            check(breeder.getItems().getStackInSlot(1).getCount() == 1
                    && breeder.getItems().getStackInSlot(2).getCount() == 2
                    && breeder.getInputTank().getFill() == 14 && breeder.getProgress() == 0,
                    "solid has priority over concurrent liquid for one cycle");
            breeder.getItems().setStackInSlot(1, ItemStack.EMPTY);
            breeder.receiveFusionPower(0, 10_001, 0, 0, 0);
            check(breeder.getInputTank().getFill() == 7 && breeder.getOutputTank().getFill() == 11,
                    "one liquid cycle consumes seven and produces eleven");
            breeder.getOutputTank().setFill(16_000);
            breeder.receiveFusionPower(0, 10_001, 0, 0, 0);
            check(breeder.getInputTank().getFill() == 7 && breeder.getProgress() == 0,
                    "full output stops before debit");

            // Replacing the recipe set must affect the very next pulse. Source order decides ties.
            var preferred = new com.hbm.ntm.recipe.OutgasserRecipe(
                    new ResourceLocation(HbmNtm.MOD_ID, "audit_fusion_preferred"), HbmIngredient.of(Items.DIRT, 1),
                    java.util.Optional.of(new ItemStack(Items.EMERALD)), java.util.Optional.empty(), true, -1);
            manager.replaceRecipes(List.of(solid, preferred));
            breeder.getItems().setStackInSlot(1, new ItemStack(Items.DIRT, 2));
            breeder.getItems().setStackInSlot(2, ItemStack.EMPTY);
            breeder.receiveFusionPower(0, 10_001, 0, 0, 0);
            check(breeder.getItems().getStackInSlot(2).is(Items.EMERALD), "first matching source recipe wins");
            breeder.receiveFusionPower(0, 25, 0, 0, 0);
            check(breeder.getProgress() == 25D, "partial progress exists before loss of input");
            breeder.getItems().setStackInSlot(1, ItemStack.EMPTY);
            chunk.setUnsaved(false);
            FusionBreederBlockEntity.serverTick(level, pos, breeder.getBlockState(), breeder);
            check(chunk.isUnsaved() && breeder.getProgress() == 0D, "discarded progress is also persisted");
        }finally{manager.replaceRecipes(saved);for(int slot=0;slot<3;slot++)breeder.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicLastUpgrades")
    public static void furnaceAndOreSlopperLiveUpgradeSlotsKeepTheirDistinctSourceFormulas(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(171200,200,160000));level.getChunkAt(pos);
        for(var block:List.of(ModBlocks.MACHINE_ELECTRIC_FURNACE_OFF.get(),ModBlocks.FURNACE_IRON.get(),ModBlocks.MACHINE_ORE_SLOPPER.get())){
            level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            try{for(int mode=0;mode<2;mode++)for(int tier=0;tier<=3;tier++){
                var upgrade=tier==0?ItemStack.EMPTY:new ItemStack(mode==0?(tier==1?ModItems.UPGRADE_SPEED_1.get():tier==2?ModItems.UPGRADE_SPEED_2.get():ModItems.UPGRADE_SPEED_3.get()):(tier==1?ModItems.UPGRADE_POWER_1.get():tier==2?ModItems.UPGRADE_POWER_2.get():ModItems.UPGRADE_POWER_3.get()));
                if(host instanceof ElectricFurnaceBlockEntity f){f.getItems().setStackInSlot(3,upgrade);ElectricFurnaceBlockEntity.serverTick(level,pos,f.getBlockState(),f);check(f.getMaxProgress()==(mode==0?100-tier*25:100+tier*10)&&f.getConsumption()==(mode==0?50+tier*50:50-tier*15),"electric source live oneupgrade formula");}
                if(host instanceof LegacyFurnaceBlockEntity f){f.getItems().setStackInSlot(4,mode==0?upgrade:ItemStack.EMPTY);LegacyFurnaceBlockEntity.serverTick(level,pos,f.getBlockState(),f);check(f.getIronProcessingTime()==160-(80*(mode==0?tier:0)/3),"iron source160tick speed formula");}
                if(host instanceof OreSlopperBlockEntity f){f.getItems().setStackInSlot(9,upgrade);OreSlopperBlockEntity.serverTick(level,pos,f.getBlockState(),f);check(f.getConsumption()==200L+(mode==0?200L*tier/2L:0),"ore source onlyspeed/effect manager ignores power");}
            }}finally{var hostItems=host instanceof ElectricFurnaceBlockEntity f?f.getItems():host instanceof LegacyFurnaceBlockEntity f?f.getItems():((OreSlopperBlockEntity)host).getItems();for(int slot=0;slot<hostItems.getSlots();slot++)hostItems.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicWorldFinal", timeoutTicks = 1200)
    public static void storageRadiationOverflowAutosawBladeAndSupplyCrowbarReachActualWorldBranches(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(170900,200,160000));var forced=new ArrayList<net.minecraft.world.level.ChunkPos>();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){var cp=new net.minecraft.world.level.ChunkPos(pos.offset(x*16,0,z*16));forced.add(cp);level.setChunkForced(cp.x,cp.z,true);level.getChunkAt(pos.offset(x*16,0,z*16));}boolean[] done={false};
        helper.onEachTick(()->{if(done[0]||forced.stream().anyMatch(cp->!level.areEntitiesLoaded(cp.toLong())))return;done[0]=true;long oldTime=level.getGameTime();var area=new net.minecraft.world.phys.AABB(pos).inflate(32);var cow=net.minecraft.world.entity.EntityType.COW.create(level);cow.setNoAi(true);cow.setPos(pos.getX()+4.5D,pos.getY(),pos.getZ()+0.5D);level.addFreshEntity(cow);
            try{
                level.setBlock(pos,ModBlocks.MACHINE_STORAGE_DRUM.get().defaultBlockState(),Block.UPDATE_ALL);var drum=(StorageDrumBlockEntity)level.getBlockEntity(pos);var waste=new ItemStack(ModItems.legacyItem("nuclear_waste_short").get());waste.setDamageValue(1);drum.getItems().setStackInSlot(0,waste);
                float radiation=com.hbm.hazard.HazardSystem.getHazardLevelFromStack(waste,com.hbm.hazard.HazardRegistry.RADIATION);check(radiation>0,"source waste has real registered radioactive hazard");
                ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(30001);StorageDrumBlockEntity.serverTick(level,pos,drum.getBlockState(),drum);check(com.hbm.ntm.radiation.RadiationData.getRadiation(cow)==0F,"drum skips radiation outside source worldtime20");
                ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(30020);StorageDrumBlockEntity.serverTick(level,pos,drum.getBlockState(),drum);check(com.hbm.ntm.radiation.RadiationData.getRadiation(cow)>0F,"drum actual source worldtime20 radiates nearby entity");
                drum.getItems().setStackInSlot(0,waste.copy());drum.getLiquidTank().setFill(15999);drum.getGasTank().setFill(15999);level.random.setSeed(firstZeroSeed(com.hbm.config.VersatileConfig.getShortDecayChance()));StorageDrumBlockEntity.serverTick(level,pos,drum.getBlockState(),drum);check(drum.getLiquidTank().getFill()==16000&&drum.getGasTank().getFill()==16000,"source decay credits clamp both full tanks and route overflow through existing release engine");drum.getItems().setStackInSlot(0,ItemStack.EMPTY);level.removeBlock(pos,false);
                level.setBlock(pos,ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState(),Block.UPDATE_ALL);var saw=(AutosawBlockEntity)level.getBlockEntity(pos);var initial=saw.saveWithoutMetadata();initial.putBoolean("isOn",true);initial.putBoolean("isSuspended",false);initial.putFloat("yaw",0F);initial.putFloat("pitch",80F);initial.putInt("state",1);saw.load(initial);saw.getTank().setFill(100);
                cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200D);
                cow.setHealth(200F);
                cow.setPos(pos.getX() + 0.25D, pos.getY() + 1.5D, pos.getZ() - 9.5D);
                var hits = new ArrayList<PlayLevelSoundEvent.AtPosition>();
                var listener = collectSound(level, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, hits);
                MinecraftForge.EVENT_BUS.addListener(listener);
                try {
                    AutosawBlockEntity.serverTick(level, pos, saw.getBlockState(), saw);
                    helper.assertTrue(cow.getHealth() == 100F, "actual source blade contact deals 100 through existing damage engine");
                    helper.assertTrue(hits.size() == 1, "one autosaw contact sound per successful hit");
                    helper.assertTrue(hits.get(0).getPosition().equals(cow.position()),
                            "autosaw contact sound must follow " + cow.position() + ", got " + hits.get(0).getPosition());
                } finally {
                    MinecraftForge.EVENT_BUS.unregister(listener);
                }
                var trunk=pos.offset(0,1,-10);level.setBlock(trunk.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(trunk,net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(),Block.UPDATE_ALL);initial=saw.saveWithoutMetadata();initial.putFloat("yaw",0F);initial.putFloat("pitch",80F);initial.putInt("state",1);saw.load(initial);AutosawBlockEntity.serverTick(level,pos,saw.getBlockState(),saw);check(level.getBlockState(trunk).isAir(),"source unsupported sapling placement leaves felled log air, no invented tree support");level.removeBlock(trunk.below(),false);level.removeBlock(pos,false);
                level.setBlock(pos,ModBlocks.CRATE_SUPPLY.get().defaultBlockState(),Block.UPDATE_ALL);var supply=(SupplyCrateBlockEntity)level.getBlockEntity(pos);var marker=new ItemStack(Items.DIAMOND,7);marker.getOrCreateTag().putString("supply_release","exact");supply.addItems(List.of(marker));var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(ModItems.CROWBAR.get()));
                var block=(com.hbm.ntm.block.SupplyCrateBlock)supply.getBlockState().getBlock();check(block.use(supply.getBlockState(),level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false)).consumesAction()&&level.getBlockState(pos).isAir(),"actual source crowbar destroys supplycrate");
                int count=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area).stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(st->ItemStack.isSameItemSameTags(st,marker)).mapToInt(ItemStack::getCount).sum();check(count==7,"crowbar emits exact existing payload once without reroll");
            }finally{for(var e:level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,area))if(!(e instanceof net.minecraft.world.entity.player.Player))e.discard();level.removeBlock(pos,false);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime);for(var cp:forced)level.setChunkForced(cp.x,cp.z,false);}helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicExcavatorFinal", timeoutTicks = 1200)
    public static void excavatorActualDrillingKeepsSourceDepthCostsVeinsWallsSilkAndControlSwitches(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(170600,200,160000));var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,true);level.getChunkAt(pos);boolean[] done={false};
        helper.onEachTick(()->{if(done[0]||!level.areEntitiesLoaded(chunk.toLong()))return;done[0]=true;level.setBlock(pos,ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ExcavatorBlockEntity)level.getBlockEntity(pos);var target=pos.below(4);
            try{
                for(String command:List.of("drill","crusher","walling","veinminer","silktouch")){var data=new net.minecraft.nbt.CompoundTag();data.putBoolean(command,true);host.receiveControl(data);}check(host.isDrillEnabled()&&host.isCrusherEnabled()&&host.isWallingEnabled()&&host.isVeinMinerEnabled()&&host.isSilkTouchEnabled(),"allfive actual source control switches");
                for(String command:List.of("crusher","walling","veinminer","silktouch")){var data=new net.minecraft.nbt.CompoundTag();data.putBoolean(command,true);host.receiveControl(data);}
                host.getItems().setStackInSlot(4,new ItemStack(ModItems.DRILLBIT_STEEL.get()));level.setBlock(target,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);host.setPower(100000);
                ExcavatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getPower()==90000&&host.isOperational()&&host.getTargetDepth()==0&&!level.getBlockState(target).isAir(),"first stone hardness tick costs source10k without premature depth advancement");
                ExcavatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(level.getBlockState(target).isAir()&&host.getTargetDepth()==0,"second tick breaks one source ring before next depthtick");
                ExcavatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getTargetDepth()==1,"empty source drill plane advances exactly one depth");
                var initial=host.saveWithoutMetadata();initial.putInt("t",0);initial.putBoolean("v",true);initial.putBoolean("s",true);initial.putBoolean("w",true);host.load(initial);host.getItems().setStackInSlot(4,new ItemStack(ModItems.DRILLBIT_HSS_DIAMOND.get()));host.setPower(1000000);
                level.setBlock(target,net.minecraft.world.level.block.Blocks.COAL_ORE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(target.below(),net.minecraft.world.level.block.Blocks.COAL_ORE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(target.east(2),net.minecraft.world.level.block.Blocks.IRON_ORE.defaultBlockState(),Block.UPDATE_ALL);
                for(int tick=0;tick<20&&!level.getBlockState(target).is(ModBlocks.BARRICADE.get());tick++)ExcavatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);
                check(level.getBlockState(target).is(ModBlocks.BARRICADE.get())&&level.getBlockState(target.below()).is(ModBlocks.BARRICADE.get()),"source recursive sameore vein replaces both broken cells when wall enabled");
                check(!level.getBlockState(target.east(2)).is(net.minecraft.world.level.block.Blocks.IRON_ORE),"source outerring ore scan mines beyond drill area");
                check(java.util.stream.IntStream.rangeClosed(5,13).mapToObj(host.getItems()::getStackInSlot).anyMatch(st->st.is(Items.COAL_ORE)),"actual source silk tool reaches current block loot and buffer");
                initial=host.saveWithoutMetadata();initial.putBoolean("d",true);initial.putInt("t",4);host.load(initial);host.setPower(9999);ExcavatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getTargetDepth()==0&&!host.isOperational()&&host.getPower()==9999,"source noHE resets depth and spendsnone");
            }finally{for(int x=-3;x<=3;x++)for(int y=-1;y<=0;y++)for(int z=-3;z<=3;z++)level.setBlock(target.offset(x,y,z),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);for(int slot=0;slot<14;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);for(var e:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(target).inflate(8)))e.discard();level.removeBlock(pos,false);level.setChunkForced(chunk.x,chunk.z,false);}helper.succeed();
        });
    }

    private static void checkSingleSlotBatchCapacity(IItemHandler pipe, int slot) {
        var pearl = new ItemStack(Items.ENDER_PEARL);
        var clay = new ItemStack(Items.CLAY_BALL, 18);
        check(!pipe.isItemValid(slot, pearl) && ItemStack.matches(pipe.insertItem(slot, pearl.copy(), true), pearl)
                && ItemStack.matches(pipe.insertItem(slot, pearl.copy(), false), pearl) && pipe.getStackInSlot(slot).isEmpty(),
                "a 16-stack alternative cannot start a 17-item recipe");
        check(pipe.isItemValid(slot, clay.copyWithCount(1)) && pipe.insertItem(slot, clay.copy(), true).isEmpty()
                && pipe.getStackInSlot(slot).isEmpty() && pipe.insertItem(slot, clay.copy(), false).isEmpty()
                && ItemStack.matches(pipe.getStackInSlot(slot), clay), "the 64-stack alternative still accepts bulk input");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "liquefactorInputCount")
    public static void liquefactorAccumulatesSingleItemsBeforeExplicitFoodRecipeAndSwitchesEmptyTank(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(170345, 200, 160000));
        level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_LIQUEFACTOR.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var machine = (LiquefactorBlockEntity) level.getBlockEntity(pos);
        var items = machine.getItems();
        var tank = machine.getTank();
        try {
            var ingredient = net.minecraft.world.item.crafting.Ingredient.of(Items.APPLE, Items.CLAY_BALL);
            manager.replaceRecipes(List.of(new com.hbm.ntm.recipe.LiquefactionRecipe(
                    new ResourceLocation(HbmNtm.MOD_ID, "audit_liquefaction_count"),
                    HbmIngredient.of(ingredient, 3), new HbmFluidStack(HbmFluids.WATER, 137))));
            var pipe = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            check(pipe.isItemValid(0, new ItemStack(Items.CLAY_BALL))
                    && pipe.insertItem(0, new ItemStack(Items.CLAY_BALL), true).isEmpty()
                    && !pipe.isItemValid(0, new ItemStack(Items.BARRIER)) && items.getStackInSlot(0).isEmpty(),
                    "non-food partial input passes only its recipe filter and simulation does not deposit it");
            machine.setPower(100000L);
            for (int count = 1; count <= 4; count++) {
                check(pipe.insertItem(0, new ItemStack(Items.APPLE), true).isEmpty()
                        && items.getStackInSlot(0).getCount() == count - 1
                        && pipe.insertItem(0, new ItemStack(Items.APPLE), false).isEmpty(),
                        "one apple can arrive at a time");
                if (count < 3) {
                    LiquefactorBlockEntity.serverTick(level, pos, state, machine);
                    check(machine.getPower() == 100000L && machine.getProgress() == 0 && tank.getFill() == 0
                            && items.getStackInSlot(0).getCount() == count && pipe.extractItem(0, 1, false).isEmpty(),
                            "incomplete explicit recipe cannot fall through to ordinary food");
                }
            }
            for (int tick = 0; tick < machine.getProcessTime(); tick++) LiquefactorBlockEntity.serverTick(level, pos, state, machine);
            check(ItemStack.matches(items.getStackInSlot(0), new ItemStack(Items.APPLE))
                    && tank.getTankType() == HbmFluids.WATER && tank.getFill() == 137 && machine.getPower() == 75000L,
                    "one batch of three apples leaves one and produces exactly 137 mB");
            items.extractItem(0, 1, false);
            check(pipe.insertItem(0, new ItemStack(Items.BREAD, 2), false).isEmpty(), "unmatched food remains valid");
            LiquefactorBlockEntity.serverTick(level, pos, state, machine);
            check(tank.getFill() == 137 && machine.getPower() == 75000L && items.getStackInSlot(0).getCount() == 2,
                    "a nonempty tank blocks incompatible food output");
            tank.drain(137, false);
            check(machine.canProcess(level) && tank.getTankType() == HbmFluids.WATER,
                    "checking an empty tank accepts a new fluid without changing the old type");
            for (int tick = 0; tick < machine.getProcessTime(); tick++) LiquefactorBlockEntity.serverTick(level, pos, state, machine);
            check(tank.getTankType() == HbmFluids.SALIENT && tank.getFill() == 60 && machine.getPower() == 50000L
                    && ItemStack.matches(items.getStackInSlot(0), new ItemStack(Items.BREAD)),
                    "one bread uses the original nutrition formula after the previous product drains");

            items.setStackInSlot(0, ItemStack.EMPTY);
            tank.drain(60, false);
            var alternatives = net.minecraft.world.item.crafting.Ingredient.of(Items.ENDER_PEARL, Items.CLAY_BALL);
            var large = new com.hbm.ntm.recipe.LiquefactionRecipe(
                    new ResourceLocation(HbmNtm.MOD_ID, "audit_liquefaction_large"),
                    HbmIngredient.of(alternatives, 17), new HbmFluidStack(HbmFluids.WATER, 101));
            manager.replaceRecipes(List.of(large));
            checkSingleSlotBatchCapacity(pipe, 0);
            for (int tick = 0; tick < machine.getProcessTime(); tick++) LiquefactorBlockEntity.serverTick(level, pos, state, machine);
            check(ItemStack.matches(items.getStackInSlot(0), new ItemStack(Items.CLAY_BALL)) && tank.getFill() == 101,
                    "a bulk delivery pays one complete liquefaction batch");
            var pearl = new ItemStack(Items.ENDER_PEARL);
            pearl.getOrCreateTag().putString("source", "legacy");
            items.setStackInSlot(0, pearl.copyWithCount(18));
            machine.load(machine.saveWithoutMetadata());
            machine.setPower(25000L);
            for (int tick = 0; tick < machine.getProcessTime(); tick++) LiquefactorBlockEntity.serverTick(level, pos, state, machine);
            check(ItemStack.matches(items.getStackInSlot(0), pearl) && tank.getFill() == 202 && machine.getPower() == 0L,
                    "an oversized saved batch pays all 17 items and preserves the remaining NBT");
            manager.replaceRecipes(List.of(large, new com.hbm.ntm.recipe.LiquefactionRecipe(
                    new ResourceLocation(HbmNtm.MOD_ID, "audit_liquefaction_small"),
                    HbmIngredient.of(Items.ENDER_PEARL, 3), new HbmFluidStack(HbmFluids.WATER, 11))));
            check(pipe.isItemValid(0, pearl) && pipe.insertItem(0, pearl.copyWithCount(2), false).isEmpty(),
                    "a smaller overlapping recipe can still be supplied");
        } finally {
            manager.replaceRecipes(original);
            items.setStackInSlot(0, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "electrolyserInputCount")
    public static void electrolyserAccumulatesTaggedMetalAndDebitsExactlyOneRecipeBatch(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var original = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(170365, 200, 160000));
        level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_ELECTROLYSER.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var machine = (ElectrolyserBlockEntity) level.getBlockEntity(pos);
        var items = machine.getItems();
        var unit = new ItemStack(Items.IRON_INGOT);
        unit.getOrCreateTag().putString("metal_grade", "pure");
        try {
            manager.replaceRecipes(List.of(new com.hbm.ntm.recipe.ElectrolyserMetalRecipe(
                    new ResourceLocation(HbmNtm.MOD_ID, "audit_electrolyser_count"),
                    HbmIngredient.exact(unit.copyWithCount(3)), null, null, List.of(new ItemStack(Items.EMERALD, 2)), 1)));
            var pipe = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.EAST).orElseThrow(AssertionError::new);
            var wrong = new ItemStack(Items.IRON_INGOT);
            check(pipe.isItemValid(3, unit) && !pipe.isItemValid(4, unit) && !pipe.isItemValid(3, wrong)
                    && ItemStack.matches(pipe.insertItem(3, wrong.copy(), false), wrong), "only slot 14 accepts the required metal NBT");
            machine.getNitricTank().setFill(200);
            machine.setPower(20000L);
            for (int count = 1; count <= 4; count++) {
                check(pipe.insertItem(3, unit.copy(), true).isEmpty() && items.getStackInSlot(14).getCount() == count - 1
                        && pipe.insertItem(3, unit.copy(), false).isEmpty(), "metal input simulates and accepts a single item");
                if (count < 3) {
                    ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
                    check(machine.getPower() == 20000L && machine.getProgressOre() == 0 && machine.getNitricTank().getFill() == 200
                            && items.getStackInSlot(14).getCount() == count && pipe.extractItem(3, 1, false).isEmpty(),
                            "a partial metal batch remains protected without resource spending");
                }
            }
            ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
            ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
            check(ItemStack.matches(items.getStackInSlot(14), unit) && machine.getNitricTank().getFill() == 100
                    && machine.getPower() == 10000L && ItemStack.matches(pipe.extractItem(4, 64, false), new ItemStack(Items.EMERALD, 2)),
                    "three tagged ingots pay for exactly one cycle and the fourth remains for the next batch");

            items.setStackInSlot(14, ItemStack.EMPTY);
            var alternatives = net.minecraft.world.item.crafting.Ingredient.of(Items.ENDER_PEARL, Items.CLAY_BALL);
            var large = HbmIngredient.of(alternatives, 17);
            var metalId = new ResourceLocation(HbmNtm.MOD_ID, "audit_electrolyser_large");
            var fluidId = new ResourceLocation(HbmNtm.MOD_ID, "audit_electrolyser_fluid");
            var water = new HbmFluidStack(HbmFluids.WATER, 100);
            var excessive = List.of(new ItemStack(Items.ENDER_PEARL, 17));
            manager.replaceRecipes(List.of(
                    new com.hbm.ntm.recipe.ElectrolyserMetalRecipe(metalId, large, null, null, excessive, 1),
                    new com.hbm.ntm.recipe.ElectrolyserFluidRecipe(fluidId, water, null, null, excessive, 1)));
            checkSingleSlotBatchCapacity(pipe, 3);
            machine.getInputTank().setFill(100);
            machine.getNitricTank().setFill(200);
            machine.setPower(30000L);
            ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
            check(machine.getPower() == 30000L && machine.getInputTank().getFill() == 100 && machine.getNitricTank().getFill() == 200
                    && items.getStackInSlot(14).getCount() == 18 && items.getStackInSlot(11).isEmpty() && items.getStackInSlot(15).isEmpty(),
                    "neither line starts when its byproduct exceeds an empty slot's limit");

            var full = new ItemStack(Items.ENDER_PEARL, 16);
            var metal = new com.hbm.ntm.recipe.ElectrolyserMetalRecipe(metalId, large, null, null, List.of(full), 1);
            manager.replaceRecipes(List.of(metal,
                    new com.hbm.ntm.recipe.ElectrolyserFluidRecipe(fluidId, water, null, null, List.of(full), 1)));
            ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
            check(machine.getPower() == 10000L && machine.getInputTank().getFill() == 0 && machine.getNitricTank().getFill() == 100
                    && ItemStack.matches(items.getStackInSlot(14), new ItemStack(Items.CLAY_BALL))
                    && ItemStack.matches(pipe.extractItem(0, 64, false), full) && ItemStack.matches(pipe.extractItem(4, 64, false), full),
                    "both lines accept an exact-limit byproduct and debit the batch once");
            var pearl = new ItemStack(Items.ENDER_PEARL);
            pearl.getOrCreateTag().putString("source", "legacy");
            items.setStackInSlot(14, pearl.copyWithCount(18));
            machine.load(machine.saveWithoutMetadata());
            ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
            check(ItemStack.matches(items.getStackInSlot(14), pearl) && machine.getPower() == 0L
                    && machine.getNitricTank().getFill() == 0 && ItemStack.matches(pipe.extractItem(4, 64, false), full),
                    "an oversized saved metal batch pays all 17 items and preserves the remaining NBT");
            manager.replaceRecipes(List.of(metal, new com.hbm.ntm.recipe.ElectrolyserMetalRecipe(
                    new ResourceLocation(HbmNtm.MOD_ID, "audit_electrolyser_small"),
                    HbmIngredient.of(Items.ENDER_PEARL, 3), null, null, List.of(new ItemStack(Items.EMERALD)), 1)));
            check(pipe.isItemValid(3, pearl) && pipe.insertItem(3, pearl.copyWithCount(2), false).isEmpty(),
                    "a later feasible recipe is not shadowed by the oversized recipe");

            manager.replaceRecipes(List.of(new com.hbm.ntm.recipe.ElectrolyserMetalRecipe(metalId,
                    HbmIngredient.of(Items.ENDER_PEARL, 3), new MaterialStack(Mats.MAT_IRON, Integer.MAX_VALUE),
                    null, List.of(), 1)));
            var saved = machine.saveWithoutMetadata();
            saved.putInt("leftType", Mats.MAT_IRON.id);
            saved.putInt("leftAmount", 1);
            machine.load(saved);
            machine.setPower(10000L);
            machine.getNitricTank().setFill(100);
            ElectrolyserBlockEntity.serverTick(level, pos, state, machine);
            check(machine.getLeftAmount() == 1 && machine.getNitricTank().getFill() == 100
                    && machine.getPower() == 10000L && ItemStack.matches(items.getStackInSlot(14), pearl.copyWithCount(3)),
                    "an overflowing metal result cannot bypass the material limit or spend any resources");
        } finally {
            manager.replaceRecipes(original);
            items.setStackInSlot(11, ItemStack.EMPTY);
            items.setStackInSlot(14, ItemStack.EMPTY);
            items.setStackInSlot(15, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicThermalFinal")
    public static void liquefactorAndOilburnerActualCyclesKeepSourceDebitsStarvationAndHeatCap(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(170300,200,160000));level.getChunkAt(pos);
        level.setBlock(pos,ModBlocks.MACHINE_LIQUEFACTOR.get().defaultBlockState(),Block.UPDATE_ALL);var liq=(LiquefactorBlockEntity)level.getBlockEntity(pos);
        try {
            var recipe=level.getRecipeManager().getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.LIQUEFACTION.type().get()).stream().filter(r->r.input().test(new ItemStack(Items.ENDER_PEARL))).findFirst().orElseThrow();var output=recipe.getOutputFluid();
            liq.getItems().setStackInSlot(0,new ItemStack(Items.ENDER_PEARL,2));liq.setPower(1000000);long initialPower=liq.getPower();int duration=liq.getProcessTime(),usage=liq.getUsage();
            for(int tick=0;tick<duration;tick++)LiquefactorBlockEntity.serverTick(level,pos,liq.getBlockState(),liq);
            check(liq.getItems().getStackInSlot(0).getCount()==1&&liq.getTank().getFill()==output.amount()&&liq.getTank().getTankType()==output.type()&&liq.getPower()==initialPower-(long)duration*usage,"source full liquefactor cycle consumes one item and exact duration HE");
            liq.getTank().setFill(liq.getTank().getMaxFill());long power=liq.getPower();LiquefactorBlockEntity.serverTick(level,pos,liq.getBlockState(),liq);check(liq.getPower()==power&&liq.getProgress()==0&&liq.getItems().getStackInSlot(0).getCount()==1,"full liquefactor output spends none");
            liq.getTank().setFill(0);liq.setPower(usage-1);LiquefactorBlockEntity.serverTick(level,pos,liq.getBlockState(),liq);check(liq.getPower()==usage-1&&liq.getProgress()==0,"source HE starvation spends none");
        }finally{for(int i=0;i<liq.getItems().getSlots();i++)liq.getItems().setStackInSlot(i,ItemStack.EMPTY);level.removeBlock(pos,false);}
        level.setBlock(pos,ModBlocks.HEATER_OILBURNER.get().defaultBlockState(),Block.UPDATE_ALL);var burner=(OilburnerBlockEntity)level.getBlockEntity(pos);
        try{
            var fuel=HbmFluids.HEATINGOIL;int perMb=(int)(fuel.getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class).getHeatEnergyPerBucket()/1000L);var initial=burner.saveWithoutMetadata();initial.putBoolean("isOn",true);initial.putByte("setting",(byte)7);initial.putInt("heatEnergy",0);burner.load(initial);burner.getTank().setTankType(fuel);burner.getTank().setFill(3);
            OilburnerBlockEntity.serverTick(level,pos,burner.getBlockState(),burner);check(burner.getTank().getFill()==0&&burner.getHeatEnergy()==perMb*3&&burner.getLastBurned()==3,"burner final partial fuel exact source quota and heat");int before=burner.getHeatEnergy();OilburnerBlockEntity.serverTick(level,pos,burner.getBlockState(),burner);check(burner.getHeatEnergy()==Math.max(0,before-Math.max(before/1000,1)),"source exhausted fuel cooling formula");
            initial=burner.saveWithoutMetadata();initial.putInt("heatEnergy",OilburnerBlockEntity.MAX_HEAT-1);burner.load(initial);burner.getTank().setFill(7);OilburnerBlockEntity.serverTick(level,pos,burner.getBlockState(),burner);check(burner.getHeatEnergy()==OilburnerBlockEntity.MAX_HEAT-1+7*perMb,"source final burn may cross max heat threshold");burner.getTank().setFill(7);OilburnerBlockEntity.serverTick(level,pos,burner.getBlockState(),burner);before=OilburnerBlockEntity.MAX_HEAT;check(burner.getTank().getFill()==7&&burner.getHeatEnergy()==before,"source next tick clamps the prior final-burn surplus and preserves unspent fuel");burner.useUpHeat(100);check(burner.getHeatEnergy()==before-100,"existing heat consumer debits exact available heat");
            initial=burner.saveWithoutMetadata();initial.putInt("heatEnergy",100);burner.load(initial);burner.getTank().setTankType(HbmFluids.WATER);burner.getTank().setFill(7);OilburnerBlockEntity.serverTick(level,pos,burner.getBlockState(),burner);check(burner.getTank().getFill()==7&&burner.getHeatEnergy()==99,"wrong fuel source stops burn and cools");
        }finally{burner.getTank().setFill(0);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicLaserSource", timeoutTicks = 1200)
    public static void miningLaserActualTicksKeepSourceUpgradePrecedenceDamGasAndWhitelistedContainerPush(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(169900,200,160000));level.getChunkAt(pos);
        var forced=new ArrayList<net.minecraft.world.level.ChunkPos>();for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){var cp=new net.minecraft.world.level.ChunkPos(pos.offset(x*16,0,z*16));forced.add(cp);level.setChunkForced(cp.x,cp.z,true);level.getChunkAt(pos.offset(x*16,0,z*16));}
        boolean[] done={false};helper.onEachTick(()->{if(done[0]||forced.stream().anyMatch(cp->!level.areEntitiesLoaded(cp.toLong())))return;done[0]=true;
            level.setBlock(pos,ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState(),Block.UPDATE_ALL);var laser=(MiningLaserBlockEntity)level.getBlockEntity(pos);var target=pos.below(2);var items=laser.getItems();
            try {
                var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);player.setPos(Vec3.atCenterOf(pos));check(laser.canReceiveLegacyButton(player,0,0)&&!laser.canReceiveLegacyButton(player,0,1),"laser actual toggle button ID contract");
                for(int speed=0;speed<4;speed++)for(int power=0;power<4;power++){
                    items.setStackInSlot(1,speed==0?ItemStack.EMPTY:new ItemStack(speed==1?ModItems.UPGRADE_SPEED_1.get():speed==2?ModItems.UPGRADE_SPEED_2.get():ModItems.UPGRADE_SPEED_3.get()));
                    items.setStackInSlot(2,power==0?ItemStack.EMPTY:new ItemStack(power==1?ModItems.UPGRADE_POWER_1.get():power==2?ModItems.UPGRADE_POWER_2.get():ModItems.UPGRADE_POWER_3.get()));
                    MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);check(laser.getAdjustedConsumption()==10000-10000*power/16+10000*speed/16,"laser live speed/power source formula");
                }
                items.setStackInSlot(1,ItemStack.EMPTY);items.setStackInSlot(2,ItemStack.EMPTY);for(int slot=1;slot<=4;slot++)items.setStackInSlot(slot,new ItemStack(ModItems.UPGRADE_EFFECT_3.get()));
                MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);check(laser.getRange()==25&&laser.getWidth()==51,"laser effect12 cap preserves source width51");for(int slot=1;slot<=8;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
                for(var block:List.of(net.minecraft.world.level.block.Blocks.CHEST,net.minecraft.world.level.block.Blocks.TRAPPED_CHEST,net.minecraft.world.level.block.Blocks.HOPPER,ModBlocks.CRATE_IRON.get(),ModBlocks.CRATE_STEEL.get(),ModBlocks.CRATE_DESH.get(),ModBlocks.SAFE.get(),ModBlocks.CRATE_TUNGSTEN.get(),net.minecraft.world.level.block.Blocks.FURNACE)){
                    var out=pos.east(2);level.setBlock(out,block.defaultBlockState(),Block.UPDATE_ALL);var receiver=level.getBlockEntity(out);var marker=new ItemStack(Items.DIAMOND,7);marker.getOrCreateTag().putString("source_laser_push","exact");items.setStackInSlot(9,marker.copy());items.setStackInSlot(10,new ItemStack(Items.EMERALD,3));
                    MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);boolean allowed=block!=ModBlocks.CRATE_TUNGSTEN.get()&&block!=net.minecraft.world.level.block.Blocks.FURNACE;
                    check(items.getStackInSlot(9).isEmpty()==allowed&&items.getStackInSlot(10).getCount()==3,"source whitelist pushes exactly first changed output even while off:"+block);
                    if(allowed){ItemStack received=receiver instanceof StorageCrateBlockEntity c?c.getItems().getStackInSlot(0):((net.minecraft.world.Container)receiver).getItem(0);check(ItemStack.matches(marker,received),"actual remote container receives exact metadata");}
                    if(receiver instanceof StorageCrateBlockEntity c)for(int n=0;n<c.getItems().getSlots();n++)c.getItems().setStackInSlot(n,ItemStack.EMPTY);if(receiver instanceof net.minecraft.world.Container c)c.clearContent();level.removeBlock(out,false);items.setStackInSlot(9,ItemStack.EMPTY);items.setStackInSlot(10,ItemStack.EMPTY);
                }
                items.setStackInSlot(1,new ItemStack(ModItems.UPGRADE_CRYSTALLIZER.get()));items.setStackInSlot(2,new ItemStack(ModItems.UPGRADE_SMELTER.get()));level.setBlock(target,net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(target.east(),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),Block.UPDATE_ALL);
                var initial=laser.saveWithoutMetadata();initial.putBoolean("isOn",true);initial.putDouble("breakProgress",1D);initial.putInt("targetX",target.getX());initial.putInt("targetY",target.getY());initial.putInt("targetZ",target.getZ());initial.putInt("lastTargetX",target.getX());initial.putInt("lastTargetY",target.getY());initial.putInt("lastTargetZ",target.getZ());laser.load(initial);laser.setPower(20000);MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);
                check(level.getBlockState(target).isAir()&&level.getBlockState(target.east()).is(ModBlocks.BARRICADE.get()),"actual source break builds dam against neighbor liquid");
                check(java.util.stream.IntStream.rangeClosed(9,29).mapToObj(items::getStackInSlot).anyMatch(st->st.is(Items.OAK_LOG))&&!java.util.stream.IntStream.rangeClosed(9,29).mapToObj(items::getStackInSlot).anyMatch(st->st.is(Items.CHARCOAL)),"higher crystallizer with no matching log recipe falls to normal loot, never lower smelter");
                for(int n=9;n<=29;n++)items.setStackInSlot(n,ItemStack.EMPTY);items.setStackInSlot(1,ItemStack.EMPTY);items.setStackInSlot(2,ItemStack.EMPTY);level.setBlock(target.east(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(target,ModBlocks.GAS_RADON.get().defaultBlockState(),Block.UPDATE_ALL);
                initial=laser.saveWithoutMetadata();initial.putDouble("breakProgress",1D);initial.putInt("targetY",target.getY());laser.load(initial);laser.setPower(20000);MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);check(level.getBlockState(target).is(ModBlocks.GAS_RADON.get())&&!laser.hasBeam(),"source gas never becomes breakable target");
                initial=laser.saveWithoutMetadata();initial.putBoolean("isOn",false);initial.putDouble("breakProgress",0.5D);initial.putInt("targetY",pos.getY()-2);initial.putInt("lastTargetY",pos.getY()-2);laser.load(initial);MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);check(laser.saveWithoutMetadata().getDouble("breakProgress")==0.5D,"source off branch preserves progress until target movement reset");
                laser.setPower(9999);initial=laser.saveWithoutMetadata();initial.putBoolean("isOn",true);laser.load(initial);MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);check(laser.getPower()==9999&&!laser.hasBeam(),"source insufficient HE spends none and no invented oil fuel debit");
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);for(var e:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(target).inflate(8)))e.discard();level.setBlock(target,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(target.east(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.removeBlock(pos,false);for(var cp:forced)level.setChunkForced(cp.x,cp.z,false);}helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicFinalMenus")
    public static void remainingFurnaceAndCastingMenusReceiveExactSourceNumbersThroughActualDataSlots(GameTestHelper helper) {
        var level = helper.getLevel(); var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level); int i = 0;
        for (var block : List.of(ModBlocks.MACHINE_FURNACE_BRICK.get(), ModBlocks.FURNACE_IRON.get(), ModBlocks.FURNACE_STEEL.get(), ModBlocks.FURNACE_COMBINATION.get(), ModBlocks.MACHINE_CRUCIBLE.get(), ModBlocks.MACHINE_STRAND_CASTER.get())) {
            var pos = helper.absolutePos(new BlockPos(169100 + i++ * 32, 200, 160000)); var factory = (net.minecraft.world.level.block.EntityBlock) block;
            boolean isCaster = block == ModBlocks.MACHINE_STRAND_CASTER.get();
            if (isCaster) level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var server = isCaster ? level.getBlockEntity(pos) : factory.newBlockEntity(pos, block.defaultBlockState());
            try {
                if (!isCaster) server.setLevel(level);
                var receiver = factory.newBlockEntity(pos, block.defaultBlockState());
                receiver.setLevel(level);
                var initial = server.saveWithoutMetadata(); initial.putInt("burnTime", 32779); initial.putInt("maxBurn", 65537); initial.putInt("maxBurnTime", 65537); initial.putInt("progress", 173); initial.putInt("processingTime", 400);
                initial.putInt("heat", 65539); initial.putInt("prog",173); initial.putIntArray("steelProgress", new int[]{32771, 32773, 32779}); initial.putIntArray("bonus", new int[]{17, 51, 99}); server.load(initial);
                if (server instanceof StrandCasterBlockEntity caster) {
                    caster.getWaterTank().setFill(1234);
                    caster.getSteamTank().setFill(12345);
                    caster.setMold(FoundryMoldItem.stackForId(2));
                    var intake = pos.above(2);
                    check(caster.pour(level, intake, Vec3.atCenterOf(intake), Direction.UP,
                            new MaterialStack(Mats.MAT_STEEL, 17)) == null && caster.getMoltenAmount() == 17,
                            "the server menu has a real molten batch to synchronize");
                }
                var serverMenu = ((net.minecraft.world.MenuProvider) server).createMenu(1, player.getInventory(), player);
                var clientMenu = ((net.minecraft.world.MenuProvider) receiver).createMenu(2, player.getInventory(), player);
                serverMenu.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
                    @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
                    @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { clientMenu.setData(slot, value); }
                }); serverMenu.broadcastChanges();
                if (clientMenu instanceof com.hbm.ntm.menu.BrickFurnaceMenu menu) { var furnace=(BrickFurnaceBlockEntity)server; check(menu.getProgressWidth(200) == furnace.getProgress() && menu.getBurnWidth(1000) == furnace.getBurnTime()*1000/furnace.getMaxBurnTime(), "brick full-width burn/progress data slots"); }
                if (clientMenu instanceof com.hbm.ntm.menu.LegacyFurnaceMenu menu) { var furnace=(LegacyFurnaceBlockEntity)server; check(menu.getBurnTime()==32779 && menu.getHeat()==65539 && menu.getIronProgress()==173, "iron/steel exact full-range integer data slots"); for(int lane=0;lane<3;lane++) check(menu.getSteelProgress(lane)==furnace.getSteelProgress(lane)&&menu.getSteelBonus(lane)==furnace.getSteelBonus(lane), "steel allthree lanes source progress/bonus"); }
                if (clientMenu instanceof com.hbm.ntm.menu.CombinationOvenMenu menu) check(menu.getProgress()==173 && menu.getHeat()==65539, "combination actual progress and heat data slots");
                if (clientMenu instanceof com.hbm.ntm.menu.CrucibleMenu menu) check(menu.getHeatText().startsWith("65539 / ") && menu.getProgressText().startsWith("173 / "), "crucible exact numeric tooltip state from data slots");
                if (clientMenu instanceof com.hbm.ntm.menu.StrandCasterMenu menu) { var caster=(StrandCasterBlockEntity)server; check(menu.getWaterTank().fill()==1234 && menu.getSteamTank().fill()==12345 && menu.getMoltenColor()==caster.getMoltenColor(), "caster real tank and material data slots"); }
            } finally {
                if (server instanceof StrandCasterBlockEntity caster) {
                    caster.removeMold();
                    caster.drainMoltenAsScrap();
                    level.removeBlock(pos, false);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicFinalSnapshots")
    public static void remainingStorageHarvesterAndChannelSnapshotsReachTheirSourceReceivers(GameTestHelper helper) {
        var level = helper.getLevel(); int i=0;
        for (var block : List.of(ModBlocks.CRATE_TUNGSTEN.get(),ModBlocks.MACHINE_MISSILE_ASSEMBLY.get(),ModBlocks.CRANE_SPLITTER.get(),ModBlocks.MACHINE_AUTOSAW.get(),ModBlocks.MACHINE_THRESHER.get(),ModBlocks.FOUNDRY_CHANNEL.get())) {
            var pos=helper.absolutePos(new BlockPos(169400+i++*32,200,160000)); var factory=(net.minecraft.world.level.block.EntityBlock)block;
            var server=factory.newBlockEntity(pos,block.defaultBlockState()); var receiver=factory.newBlockEntity(pos,block.defaultBlockState()); server.setLevel(level);receiver.setLevel(level);
            var initial=server.saveWithoutMetadata();initial.putString("name","source snapshot title");initial.putInt("heatTimer",5);initial.putByte("left",(byte)7);initial.putByte("right",(byte)11);
            initial.putFloat("yaw",127F);initial.putFloat("pitch",63F);initial.putFloat("angle",82.5F);initial.putBoolean("isOn",true);initial.putBoolean("isSuspended",true);server.load(initial);
            if(server instanceof FoundryChannelBlockEntity channel){var molten=channel.saveWithoutMetadata();molten.putInt("type",Mats.MAT_STEEL.id);molten.putInt("amount",17);channel.load(molten);}
            receiver.handleUpdateTag(server.getUpdateTag());
            if(receiver instanceof StorageCrateBlockEntity crate)check(crate.getUpdateTag().equals(server.getUpdateTag()),"crate name/heat snapshot exact without server inventories");
            if(receiver instanceof MissileAssemblyBlockEntity missile)check(missile.getUpdateTag().equals(server.getUpdateTag()),"missile exact multipart snapshot/name receiver");
            if(receiver instanceof CraneSplitterBlockEntity splitter)check(splitter.getLeftRatio()==7&&splitter.getRightRatio()==11,"splitter has source ratio snapshot and no physical inventory menu");
            if(receiver instanceof AutosawBlockEntity saw){for(int t=0;t<3;t++)AutosawBlockEntity.clientTick(level,pos,saw.getBlockState(),saw);check(saw.getYaw()==127F&&saw.getPitch()==63F&&saw.isOn()&&saw.isSuspended(),"autosaw source interpolation reaches target and flags");}
            if(receiver instanceof ThresherBlockEntity thresher){for(int t=0;t<3;t++)ThresherBlockEntity.clientTick(level,pos,thresher.getBlockState(),thresher);check(thresher.getAngle()==82.5F&&thresher.isOn()&&thresher.isSuspended(),"thresher source interpolation reaches angle and flags");}
            if(receiver instanceof FoundryChannelBlockEntity channel)check(channel.getAmount()==17&&channel.getMaterialType()==Mats.MAT_STEEL,"channel inherited foundry snapshot exact molten state without invented GUI");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicFissureWindow")
    public static void hephaestusSourceFissureMultiplierExpiresAtExactlyTwentyTicks(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(169700,200,160000));level.getChunkAt(pos);long oldTime=level.getGameTime();
        level.setBlock(pos,ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState(),Block.UPDATE_ALL);var host=(HephaestusBlockEntity)level.getBlockEntity(pos);
        try {
            ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(20000L);level.setBlock(pos.below(),ModBlocks.ORE_VOLCANO.get().defaultBlockState(),Block.UPDATE_ALL);
            HephaestusBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getTotalHeat()==900,"source scanned fissure300 heat times3");
            ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(20019L);check(host.getTotalHeat()==900,"source multiplier active through nineteenth tick");
            ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(20020L);check(host.getTotalHeat()==300,"source multiplier expires exactly20 without inventing persistent field");
        } finally {level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.removeBlock(pos,false);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(oldTime);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicBurnerRor")
    public static void oilburnerActualRorCommandParserReachesSourceLowercaseFunctionsAndRateValue(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(169000, 200, 160000)); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.HEATER_OILBURNER.get().defaultBlockState(), Block.UPDATE_ALL);
        var burner = (OilburnerBlockEntity) level.getBlockEntity(pos);
        try {
            com.hbm.ntm.api.redstoneoverradio.ROR.run(burner, "setState!1"); check(burner.isOn(), "actual parser lowercases source state function and enables burner");
            com.hbm.ntm.api.redstoneoverradio.ROR.run(burner, "setburnrate!7"); check(burner.getSetting() == 7, "source lowercase rate command applies");
            check("7".equals(burner.provideRORValue("VAL:burnrate")), "source lowercase burnrate value resolves");
            for (String invalid : List.of("99", "-4", "invalid")) {
                boolean rejected = false;
                try { com.hbm.ntm.api.redstoneoverradio.ROR.run(burner, "setBurnRate!" + invalid); }
                catch (com.hbm.ntm.api.redstoneoverradio.RORFunctionException expected) { rejected = true; }
                check(rejected && burner.getSetting() == 7, "source parser rejects invalid/out-of-range ROR without changing configured rate");
            }
            com.hbm.ntm.api.redstoneoverradio.ROR.run(burner, "setburnrate!10"); check(burner.getSetting() == 10, "source maximum rate endpoint accepted");
            com.hbm.ntm.api.redstoneoverradio.ROR.run(burner, "setburnrate!1.0"); check(burner.getSetting() == 1, "source decimal parser supports whole-valued number and minimum endpoint");
            com.hbm.ntm.api.redstoneoverradio.ROR.run(burner, "setstate!0"); check(!burner.isOn(), "actual parser disables burner");
            check(java.util.Arrays.asList(burner.getFunctionInfo()).contains("FUN:setstate!active")
                    && java.util.Arrays.asList(burner.getFunctionInfo()).contains("FUN:setburnrate!rate"), "source advertises callable lowercase function names");
        } finally { level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicControls")
    public static void metallurgyExistingControlEntrypointsKeepSourceDistancesModesAndSelectionReset(GameTestHelper helper) {
        var level = helper.getLevel(); var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var base = helper.absolutePos(new BlockPos(168800, 200, 160000));
        var blocks = List.of(ModBlocks.MACHINE_ARC_FURNACE.get(), ModBlocks.MACHINE_MISSILE_ASSEMBLY.get(), ModBlocks.HEATER_OILBURNER.get(), ModBlocks.MACHINE_CRUCIBLE.get());
        var positions = new ArrayList<BlockPos>();
        try {
            for (int i = 0; i < blocks.size(); i++) {
                var pos = base.offset(i * 32, 0, 0); positions.add(pos); level.getChunkAt(pos); level.setBlock(pos, blocks.get(i).defaultBlockState(), Block.UPDATE_ALL);
                var host = level.getBlockEntity(pos); player.setPos(Vec3.atCenterOf(pos));
                if (host instanceof ArcFurnaceBlockEntity arc) {
                    check(arc.canReceiveLegacyButton(player, 0, 0) && !arc.canReceiveLegacyButton(player, 0, 1), "source Arc permits onlymode button nearby");
                    boolean mode = arc.isLiquidMode(); arc.handleLegacyButton(player, 0, 0); check(arc.isLiquidMode() != mode, "realmode button flips liquidpath");
                    arc.handleLegacyButton(player, 0, 0); check(arc.isLiquidMode() == mode, "repeated sourcebutton restores solidmode");
                    player.setPos(pos.getX() + 17D, pos.getY(), pos.getZ()); check(!arc.canReceiveLegacyButton(player, 0, 0), "Arc source16block permission cutoff");
                }
                if (host instanceof MissileAssemblyBlockEntity missile) {
                    check(missile.canReceiveLegacyButton(player, 0, 0) && !missile.canReceiveLegacyButton(player, 1, 0)
                            && !missile.canReceiveLegacyButton(player, 0, 1), "source constructionbutton validates value/id");
                    player.setPos(pos.getX() + 9D, pos.getY(), pos.getZ()); check(!missile.canReceiveLegacyButton(player, 0, 0), "source assembly8block permission cutoff");
                }
                if (host instanceof OilburnerBlockEntity burner) {
                    check(burner.canReceiveLegacyButton(player, 0, 0) && !burner.canReceiveLegacyButton(player, 0, 1), "source burner togglebutton ID gate");
                    boolean on = burner.isOn(); burner.handleLegacyButton(player, 0, 0); check(burner.isOn() != on, "actual burnerbutton toggles generation");
                    for (int setting = 0; setting < 20; setting++) { int before = burner.getSetting(); burner.toggleSetting(); check(burner.getSetting() == (before == 10 ? 1 : before + 1), "source burner1..10 wrap"); }
                    var settings = burner.getFluidSettings(); settings.putBoolean("isOn", false); settings.putInt("burnRate", 7);
                    check(burner.pasteFluidSettings(settings, 0, player, false) && !burner.isOn() && burner.getSetting() == 7, "source copysetting reaches actualenable/rate fields");
                }
                if (host instanceof CrucibleBlockEntity crucible) {
                    var recipe = com.hbm.ntm.recipe.CrucibleRecipeRuntime.recipes(level).get(0);
                    var request = com.hbm.ntm.recipe.GenericMachineRecipeSelector.selectionTag(recipe.internalName());
                    check(crucible.canReceiveClientControl(player, request), "source selector allows currentrealrecipe nearby");
                    var initial = crucible.saveWithoutMetadata(); initial.putInt("progress", 51); crucible.load(initial);
                    crucible.handleClientControl(player, request);
                    check(crucible.getSelectedRecipeName().equals(recipe.internalName()) && crucible.getProgress() == 0, "actual source recipecontrol resets old processingwork");
                    var invalid = com.hbm.ntm.recipe.GenericMachineRecipeSelector.selectionTag("invalid_source_recipe");
                    check(!crucible.canReceiveClientControl(player, invalid) && !crucible.selectRecipe("invalid_source_recipe"), "source selection rejects missingcurrentrecipe");
                    player.setPos(pos.getX() + 12D, pos.getY(), pos.getZ()); check(!crucible.canReceiveClientControl(player, request), "source crucible128squared use radius");
                }
            }
        } finally { for (var pos : positions) level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicHarvester")
    public static void harvestersKeepSourceArmTransitionsMatureCropRegrowthAndTwoBlockCaneCut(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(168300, 200, 160000)); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState(), Block.UPDATE_ALL); var saw = (AutosawBlockEntity) level.getBlockEntity(pos);
        try {
            var initial = saw.saveWithoutMetadata(); initial.putBoolean("isOn", true); initial.putBoolean("isSuspended", false); initial.putFloat("yaw", 359F); initial.putInt("skip", 5);
            initial.putInt("state", 0); saw.load(initial); saw.getTank().setFill(100);
            AutosawBlockEntity.serverTick(level, pos, saw.getBlockState(), saw);
            check(saw.saveWithoutMetadata().getFloat("yaw") == 0F && saw.saveWithoutMetadata().getInt("skip") == 4,
                    "source idle sweep wraps359to0 and decrements only one skip");
            initial = saw.saveWithoutMetadata(); initial.putInt("state", 1); initial.putFloat("pitch", 78F); saw.load(initial);
            AutosawBlockEntity.serverTick(level, pos, saw.getBlockState(), saw);
            check(saw.saveWithoutMetadata().getFloat("pitch") == 80F && saw.saveWithoutMetadata().getInt("state") == 1, "source extension reaches80 before nexttick transition");
            AutosawBlockEntity.serverTick(level, pos, saw.getBlockState(), saw);
            check(saw.saveWithoutMetadata().getFloat("pitch") == 78F && saw.saveWithoutMetadata().getInt("state") == 2, "source transition same tick begins retract");
            for (int tick = 0; tick < 39; tick++) AutosawBlockEntity.serverTick(level, pos, saw.getBlockState(), saw);
            check(saw.saveWithoutMetadata().getFloat("pitch") == 0F && saw.saveWithoutMetadata().getInt("state") == 0, "source retract returns exactly idle atzero");
        } finally { level.removeBlock(pos, false); }
        int index = 0;
        for (var yaw : Direction.Plane.HORIZONTAL) {
            var machinePos = pos.offset(64 + index++ * 64, 0, 0); var target = machinePos.relative(yaw.getOpposite(), 11);
            level.getChunkAt(machinePos); level.getChunkAt(target);
            level.setBlock(machinePos, ModBlocks.MACHINE_THRESHER.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, yaw), Block.UPDATE_ALL);
            var thresher = (ThresherBlockEntity) level.getBlockEntity(machinePos);
            try {
                for (int variant = 0; variant < 3; variant++) {
                    for (int height = 0; height <= 3; height++) level.setBlock(target.above(height), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(target.below(), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_ALL);
                    if (variant < 2) level.setBlock(target, net.minecraft.world.level.block.Blocks.WHEAT.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.CropBlock.AGE, variant == 0 ? 7 : 1), Block.UPDATE_ALL);
                    else {
                        level.setBlock(target.below(), net.minecraft.world.level.block.Blocks.SAND.defaultBlockState(), Block.UPDATE_ALL);
                        for (int height = 0; height < 3; height++) level.setBlock(target.above(height), net.minecraft.world.level.block.Blocks.CACTUS.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    var initial = thresher.saveWithoutMetadata(); initial.putBoolean("isOn", true); initial.putBoolean("isSuspended", false); initial.putFloat("angle", 82.5F); initial.putInt("state", 1);
                    thresher.load(initial); thresher.getTank().setFill(100);
                    ThresherBlockEntity.serverTick(level, machinePos, thresher.getBlockState(), thresher);
                    if (variant == 0) check(level.getBlockState(target).is(net.minecraft.world.level.block.Blocks.WHEAT)
                            && level.getBlockState(target).getValue(net.minecraft.world.level.block.CropBlock.AGE) == 0, "source mature wheat regrows atagezero for" + yaw);
                    if (variant == 1) check(level.getBlockState(target).getValue(net.minecraft.world.level.block.CropBlock.AGE) == 1, "source immature crop untouched for" + yaw);
                    if (variant == 2) check(level.getBlockState(target).is(net.minecraft.world.level.block.Blocks.CACTUS)
                            && level.getBlockState(target.above()).isAir() && level.getBlockState(target.above(2)).isAir(), "source cane cut removes only upper2 and retains base for" + yaw);
                }
            } finally { level.removeBlock(machinePos, false); for (int h = -1; h <= 3; h++) level.setBlock(target.above(h), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicUpgrades")
    public static void fluidProcessorsAndAllOilDrillsRecomputeSourceUpgradeBoundariesAfterLiveSlotChanges(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        var speedItems = List.of(ModItems.UPGRADE_SPEED_1.get(), ModItems.UPGRADE_SPEED_2.get(), ModItems.UPGRADE_SPEED_3.get());
        var powerItems = List.of(ModItems.UPGRADE_POWER_1.get(), ModItems.UPGRADE_POWER_2.get(), ModItems.UPGRADE_POWER_3.get());
        for (var block : List.of(ModBlocks.MACHINE_LIQUEFACTOR.get(), ModBlocks.MACHINE_SOLIDIFIER.get())) {
            var pos = helper.absolutePos(new BlockPos(168000 + index++ * 32, 200, 160000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos); var items = host instanceof LiquefactorBlockEntity liq ? liq.getItems() : ((SolidifierBlockEntity) host).getItems();
            try {
                for (int speed = 0; speed <= 3; speed++) for (int power = 0; power <= 3; power++) {
                    items.setStackInSlot(2, speed == 0 ? ItemStack.EMPTY : new ItemStack(speedItems.get(speed - 1)));
                    items.setStackInSlot(3, power == 0 ? ItemStack.EMPTY : new ItemStack(powerItems.get(power - 1)));
                    if (host instanceof LiquefactorBlockEntity liq) LiquefactorBlockEntity.serverTick(level, pos, host.getBlockState(), liq);
                    else SolidifierBlockEntity.serverTick(level, pos, host.getBlockState(), (SolidifierBlockEntity) host);
                    int usage = host instanceof LiquefactorBlockEntity liq ? liq.getUsage() : ((SolidifierBlockEntity) host).getUsage();
                    int duration = host instanceof LiquefactorBlockEntity liq ? liq.getProcessTime() : ((SolidifierBlockEntity) host).getProcessTime();
                    check(usage == (250 + 250 * speed) / (power + 1) && duration == 100 - 25 * speed,
                            "source speed/power formulas and slotcache invalidation match every real level:" + block);
                }
            } finally { for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); }
        }
        for (var block : List.of(ModBlocks.MACHINE_WELL.get(), ModBlocks.MACHINE_PUMPJACK.get(), ModBlocks.MACHINE_FRACKING_TOWER.get())) {
            var pos = helper.absolutePos(new BlockPos(168000 + index++ * 32, 200, 160000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = (OilDrillBlockEntity) level.getBlockEntity(pos); var items = host.getItems();
            int baseCost = host.getPowerReqEff(), baseDelay = host.getDelayEff();
            try {
                for (int speed = 0; speed <= 3; speed++) for (int power = 0; power <= 3; power++) {
                    items.setStackInSlot(5, speed == 0 ? ItemStack.EMPTY : new ItemStack(speedItems.get(speed - 1)));
                    items.setStackInSlot(6, power == 0 ? ItemStack.EMPTY : new ItemStack(powerItems.get(power - 1)));
                    OilDrillBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                    check(host.getPowerReqEff() == baseCost + (baseCost / 4) * speed - (baseCost / 4) * power
                            && host.getDelayEff() == baseDelay - (baseDelay / 4) * speed + (baseDelay / 10) * power,
                            "source drill upgrade arithmetic recomputes from current slots:" + host.getKind());
                }
            } finally { for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCargoDummyNatural", timeoutTicks = 2400)
    public static void cargoAndDummyOwnFieldsNaturallyRestoreFreshDiskWithoutPersistedDelegates(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        String[] fields = {"CARGO_ELEVATOR", "MACHINE_BATTERY_SOCKET"};
        var dummyOld=new java.util.LinkedHashMap<BlockPos,BlockEntity>(); var dummyDisk=new java.util.LinkedHashMap<BlockPos,net.minecraft.nbt.CompoundTag>();
        var positions = new ArrayList<BlockPos>(); var old = new ArrayList<BlockEntity>(); var inventories = new ArrayList<ItemStackHandler>();
        var forced = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        var marker = new ItemStack(Items.DIAMOND, 3); marker.getOrCreateTag().putString("natural_machine_owned", "exact_metadata_nbt"); marker.setHoverName(net.minecraft.network.chat.Component.literal("Natural owned material"));
        for (int i = 0; i < fields.length; i++) {
            var anchor = helper.absolutePos(new BlockPos(171600 + i * 128, 200, 160000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(pos.offset(dx * 16, 0, dz * 16)); forced.add(chunk); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos.offset(dx * 16, 0, dz * 16));
            }
            var registry = (net.minecraftforge.registries.RegistryObject<?>) ModBlocks.class.getField(fields[i]).get(null); var block = (Block) registry.get(); var state = block.defaultBlockState();
            if (block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core) {
                var layout = core.getMultiblockLayout(state, level, pos); for (var offset : layout.checkOffsets()) level.setBlock(pos.offset(offset), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable) placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var host = level.getBlockEntity(pos); check(host != null, "actual independentserializer host exists:" + fields[i]); positions.add(pos); old.add(host);
            ItemStackHandler inventory = null;
            try { var method = host.getClass().getMethod("getItems"); Object value = method.invoke(host); if (value instanceof ItemStackHandler found) inventory = found; }
            catch (NoSuchMethodException absent) { }
            if(host instanceof CargoElevatorBlockEntity cargo){var saved=cargo.saveWithoutMetadata();saved.putInt("height",5);saved.putDouble("extension",2.5D);saved.putBoolean("isExtending",true);cargo.load(saved);}
            if(block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core){var layout=core.getMultiblockLayout(state,level,pos);for(var offset:layout.checkOffsets()){var proxyPos=pos.offset(offset);var proxy=level.getBlockEntity(proxyPos);if(proxy instanceof MultiblockDummyBlockEntity)dummyOld.put(proxyPos,proxy);}}
            inventories.add(inventory);
            if (inventory != null) inventory.setStackInSlot(0, marker.copy());
            if (host instanceof SupplyCrateBlockEntity supply) supply.addItems(List.of(marker.copy()));
            if (host instanceof FoundryCastingBlockEntity cast) {
                var seed = new ItemStackHandler(2); seed.setStackInSlot(1, marker.copy()); var stored = cast.saveWithoutMetadata(); HbmInventoryMenuHelper.saveLegacyItemsToTag(stored, "items", seed); cast.load(stored);
            }
        }
        int[] phase = {0}; var disk = new ArrayList<net.minecraft.nbt.CompoundTag>();
        helper.runAfterDelay(2300, () -> { if (phase[0] != 3) { for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail("independentserializer actualunload phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    for (int i = 0; i < positions.size(); i++) if (!old.get(i).isRemoved()) return;
                    for (var host : old) disk.add(host.saveWithoutMetadata());
                    for(var e:dummyOld.entrySet())dummyDisk.put(e.getKey(),e.getValue().saveWithoutMetadata());
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, true);
                    for (var pos : positions) level.getChunkAt(pos); phase[0] = 2; return;
                }
                if (phase[0] == 2) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    check(!dummyOld.isEmpty(),"actual source structure has proxies beforeunload");for(var e:dummyOld.entrySet()){var freshDummy=level.getBlockEntity(e.getKey());check(freshDummy!=null&&freshDummy!=e.getValue()&&e.getValue().isRemoved()&&freshDummy.saveWithoutMetadata().equals(dummyDisk.get(e.getKey())),"natural dummy exact pointer and capabilityflags restored on freshinstance without serializeddelegates");}
                    for (int i = 0; i < positions.size(); i++) {
                        var fresh = level.getBlockEntity(positions.get(i)); check(fresh != null && fresh != old.get(i), "fresh naturalinstance:" + fields[i]);
                        var restored = fresh.saveWithoutMetadata();
                        for (var key : List.of("items", "Items", "Inventory", "stack", "name", "height", "extension", "isExtending", "renderPlatform")) {
                            if (disk.get(i).contains(key)) check(java.util.Objects.equals(disk.get(i).get(key), restored.get(key)),
                                    "actualnatural owned inventory/name/stack notlost/duplicated:" + fields[i] + "/" + key);
                        }
                        if (inventories.get(i) != null) {
                            var method = fresh.getClass().getMethod("getItems"); var inventory = (ItemStackHandler) method.invoke(fresh);
                            for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
                        }
                        if (fresh instanceof SupplyCrateBlockEntity supply) supply.clearItems();
                        if (fresh instanceof FoundryCastingBlockEntity cast) cast.removeOutput();
                        level.removeBlock(positions.get(i), false);
                    }
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 3; helper.succeed();
                }
            } catch (ReflectiveOperationException | RuntimeException | AssertionError failure) {
                for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFusionNatural", timeoutTicks = 2400)
    public static void fusionNineSourceSerializersRestoreFreshNaturalDiskAndRebuildOnlyRuntimeNodes(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        String[] fields = {"FUSION_TORUS","FUSION_KLYSTRON","FUSION_KLYSTRON_CREATIVE","FUSION_MHDT","FUSION_COUPLER","FUSION_BOILER","FUSION_BREEDER","FUSION_COLLECTOR","FUSION_PLASMA_FORGE"};
        var positions = new ArrayList<BlockPos>(); var old = new ArrayList<BlockEntity>(); var inventories = new ArrayList<ItemStackHandler>();
        var forced = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        var marker = new ItemStack(Items.DIAMOND, 3); marker.getOrCreateTag().putString("natural_machine_owned", "exact_metadata_nbt"); marker.setHoverName(net.minecraft.network.chat.Component.literal("Natural owned material"));
        for (int i = 0; i < fields.length; i++) {
            var anchor = helper.absolutePos(new BlockPos(172600 + i * 128, 200, 160000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(pos.offset(dx * 16, 0, dz * 16)); forced.add(chunk); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos.offset(dx * 16, 0, dz * 16));
            }
            var registry = (net.minecraftforge.registries.RegistryObject<?>) ModBlocks.class.getField(fields[i]).get(null); var block = (Block) registry.get(); var state = block.defaultBlockState();
            if (block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core) {
                var layout = core.getMultiblockLayout(state, level, pos); for (var offset : layout.checkOffsets()) level.setBlock(pos.offset(offset), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable) placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var host = level.getBlockEntity(pos); check(host != null, "actual independentserializer host exists:" + fields[i]); positions.add(pos); old.add(host);
            ItemStackHandler inventory = null;
            try { var method = host.getClass().getMethod("getItems"); Object value = method.invoke(host); if (value instanceof ItemStackHandler found) inventory = found; }
            catch (NoSuchMethodException absent) { }
            inventories.add(inventory);
            if (inventory != null) inventory.setStackInSlot(0, marker.copy());
            if(host instanceof com.hbm.ntm.network.HbmLegacyLoadedTile loaded)loaded.setMuffled(true);
            if(host instanceof HbmEnergyAndFluidBlockEntity energy && !(host instanceof FusionMHDTBlockEntity)) energy.setPower(1234567L);
            if (host instanceof SupplyCrateBlockEntity supply) supply.addItems(List.of(marker.copy()));
            if (host instanceof FoundryCastingBlockEntity cast) {
                var seed = new ItemStackHandler(2); seed.setStackInSlot(1, marker.copy()); var stored = cast.saveWithoutMetadata(); HbmInventoryMenuHelper.saveLegacyItemsToTag(stored, "items", seed); cast.load(stored);
            }
        }
        int[] phase = {0}; var disk = new ArrayList<net.minecraft.nbt.CompoundTag>();
        helper.runAfterDelay(2300, () -> { if (phase[0] != 3) { for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail("independentserializer actualunload phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    for (int i = 0; i < positions.size(); i++) if (!old.get(i).isRemoved()) return;
                    for (var host : old) disk.add(host.saveWithoutMetadata());
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, true);
                    for (var pos : positions) level.getChunkAt(pos); phase[0] = 2; return;
                }
                if (phase[0] == 2) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (int i = 0; i < positions.size(); i++) {
                        var fresh = level.getBlockEntity(positions.get(i)); check(fresh != null && fresh != old.get(i), "fresh naturalinstance:" + fields[i]);
                        var restored = fresh.saveWithoutMetadata();
                        for (var key : List.of("items", "Items", "Inventory", "stack", "name","power","maxPower","muffled","tilted","ft0","ft1","ft2","ft3","t0","t1","i","t","outputTarget","booster","maxBooster")) {
                            if (disk.get(i).contains(key)) check(java.util.Objects.equals(disk.get(i).get(key), restored.get(key)),
                                    "actualnatural owned inventory/name/stack notlost/duplicated:" + fields[i] + "/" + key);
                        }
                        if (inventories.get(i) != null) {
                            var method = fresh.getClass().getMethod("getItems"); var inventory = (ItemStackHandler) method.invoke(fresh);
                            for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
                        }
                        if (fresh instanceof SupplyCrateBlockEntity supply) supply.clearItems();
                        if (fresh instanceof FoundryCastingBlockEntity cast) cast.removeOutput();
                        level.removeBlock(positions.get(i), false);
                    }
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 3; helper.succeed();
                }
            } catch (ReflectiveOperationException | RuntimeException | AssertionError failure) {
                for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyDfcNatural", timeoutTicks = 2400)
    public static void dfcFiveSourceSerializersNaturallyRestoreInventoryHeTanksAndSettings(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        String[] fields = {"DFC_CORE","DFC_EMITTER","DFC_RECEIVER","DFC_INJECTOR","DFC_STABILIZER"};
        var positions = new ArrayList<BlockPos>(); var old = new ArrayList<BlockEntity>(); var inventories = new ArrayList<ItemStackHandler>();
        var forced = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        var marker = new ItemStack(Items.DIAMOND, 3); marker.getOrCreateTag().putString("natural_machine_owned", "exact_metadata_nbt"); marker.setHoverName(net.minecraft.network.chat.Component.literal("Natural owned material"));
        for (int i = 0; i < fields.length; i++) {
            var anchor = helper.absolutePos(new BlockPos(176800 + i * 128, 200, 160000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(pos.offset(dx * 16, 0, dz * 16)); forced.add(chunk); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos.offset(dx * 16, 0, dz * 16));
            }
            var registry = (net.minecraftforge.registries.RegistryObject<?>) ModBlocks.class.getField(fields[i]).get(null); var block = (Block) registry.get(); var state = block.defaultBlockState();
            if (block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core) {
                var layout = core.getMultiblockLayout(state, level, pos); for (var offset : layout.checkOffsets()) level.setBlock(pos.offset(offset), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable) placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var host = level.getBlockEntity(pos); check(host != null, "actual independentserializer host exists:" + fields[i]); positions.add(pos); old.add(host);
            ItemStackHandler inventory = null;
            try { var method = host.getClass().getMethod("getItems"); Object value = method.invoke(host); if (value instanceof ItemStackHandler found) inventory = found; }
            catch (NoSuchMethodException absent) { }
            inventories.add(inventory);
            if (inventory != null) inventory.setStackInSlot(0, marker.copy());
            if(host instanceof DfcEmitterBlockEntity m){m.setPower(750000000);m.getCryogelTank().setFill(1234);}
            if(host instanceof DfcStabilizerBlockEntity m)m.setPower(2300000000L);
            if (host instanceof SupplyCrateBlockEntity supply) supply.addItems(List.of(marker.copy()));
            if (host instanceof FoundryCastingBlockEntity cast) {
                var seed = new ItemStackHandler(2); seed.setStackInSlot(1, marker.copy()); var stored = cast.saveWithoutMetadata(); HbmInventoryMenuHelper.saveLegacyItemsToTag(stored, "items", seed); cast.load(stored);
            }
        }
        int[] phase = {0}; var disk = new ArrayList<net.minecraft.nbt.CompoundTag>();
        helper.runAfterDelay(2300, () -> { if (phase[0] != 3) { for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail("independentserializer actualunload phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    for (int i = 0; i < positions.size(); i++) if (!old.get(i).isRemoved()) return;
                    for (var host : old) disk.add(host.saveWithoutMetadata());
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, true);
                    for (var pos : positions) level.getChunkAt(pos); phase[0] = 2; return;
                }
                if (phase[0] == 2) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (int i = 0; i < positions.size(); i++) {
                        var fresh = level.getBlockEntity(positions.get(i)); check(fresh != null && fresh != old.get(i), "fresh naturalinstance:" + fields[i]);
                        var restored = fresh.saveWithoutMetadata();
                        for (var key : List.of("items", "Items", "Inventory", "stack", "name","Energy","power","watts","joules","prev","isOn","field","fuel1","fuel2","tank")) {
                            if (disk.get(i).contains(key)) check(java.util.Objects.equals(disk.get(i).get(key), restored.get(key)),
                                    "actualnatural owned inventory/name/stack notlost/duplicated:" + fields[i] + "/" + key);
                        }
                        if (inventories.get(i) != null) {
                            var method = fresh.getClass().getMethod("getItems"); var inventory = (ItemStackHandler) method.invoke(fresh);
                            for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
                        }
                        if (fresh instanceof SupplyCrateBlockEntity supply) supply.clearItems();
                        if (fresh instanceof FoundryCastingBlockEntity cast) cast.removeOutput();
                        level.removeBlock(positions.get(i), false);
                    }
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 3; helper.succeed();
                }
            } catch (ReflectiveOperationException | RuntimeException | AssertionError failure) {
                for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicStoredNatural", timeoutTicks = 2400)
    public static void independentMachineSerializersNaturallyRestoreOwnedInventoryNbtAcrossAllSourceVariants(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        String[] fields = {"MACHINE_BATTERY_SOCKET", "CRATE_SUPPLY",
                "CRANE_EXTRACTOR", "CRANE_INSERTER", "CRANE_GRABBER", "CRANE_ROUTER", "CRANE_BOXER", "CRANE_UNBOXER", "CRANE_PARTITIONER",
                "MACHINE_WELL", "MACHINE_PUMPJACK", "MACHINE_FRACKING_TOWER", "MACHINE_STORAGE_DRUM",
                "HEATER_FIREBOX", "HEATER_OVEN", "HEATER_OILBURNER", "MACHINE_FUNNEL", "MACHINE_AUTOSAW", "MACHINE_THRESHER",
                "MACHINE_ELECTRIC_FURNACE_OFF", "MACHINE_FURNACE_BRICK", "FURNACE_IRON", "FURNACE_STEEL", "FURNACE_COMBINATION",
                "MACHINE_BLAST_FURNACE", "MACHINE_ROTARY_FURNACE", "MACHINE_MINING_LASER", "MACHINE_EXCAVATOR", "MACHINE_STRAND_CASTER", "MACHINE_CRUCIBLE",
                "FOUNDRY_MOLD", "FOUNDRY_BASIN", "FOUNDRY_OUTLET", "FOUNDRY_SLAGTAP", "MACHINE_ORE_SLOPPER"};
        var positions = new ArrayList<BlockPos>(); var old = new ArrayList<BlockEntity>(); var inventories = new ArrayList<ItemStackHandler>();
        var forced = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        var marker = new ItemStack(Items.DIAMOND, 3); marker.getOrCreateTag().putString("natural_machine_owned", "exact_metadata_nbt"); marker.setHoverName(net.minecraft.network.chat.Component.literal("Natural owned material"));
        for (int i = 0; i < fields.length; i++) {
            var anchor = helper.absolutePos(new BlockPos(169000 + i * 128, 200, 160000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                var chunk = new net.minecraft.world.level.ChunkPos(pos.offset(dx * 16, 0, dz * 16)); forced.add(chunk); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos.offset(dx * 16, 0, dz * 16));
            }
            var registry = (net.minecraftforge.registries.RegistryObject<?>) ModBlocks.class.getField(fields[i]).get(null); var block = (Block) registry.get(); var state = block.defaultBlockState();
            if (block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core) {
                var layout = core.getMultiblockLayout(state, level, pos); for (var offset : layout.checkOffsets()) level.setBlock(pos.offset(offset), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable) placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var host = level.getBlockEntity(pos); check(host != null, "actual independentserializer host exists:" + fields[i]); positions.add(pos); old.add(host);
            ItemStackHandler inventory = null;
            try { var method = host.getClass().getMethod("getItems"); Object value = method.invoke(host); if (value instanceof ItemStackHandler found) inventory = found; }
            catch (NoSuchMethodException absent) { }
            inventories.add(inventory);
            if (inventory != null) inventory.setStackInSlot(0, marker.copy());
            if (host instanceof SupplyCrateBlockEntity supply) supply.addItems(List.of(marker.copy()));
            if (host instanceof FoundryCastingBlockEntity cast) {
                var seed = new ItemStackHandler(2); seed.setStackInSlot(1, marker.copy()); var stored = cast.saveWithoutMetadata(); HbmInventoryMenuHelper.saveLegacyItemsToTag(stored, "items", seed); cast.load(stored);
            }
        }
        int[] phase = {0}; var disk = new ArrayList<net.minecraft.nbt.CompoundTag>();
        helper.runAfterDelay(2300, () -> { if (phase[0] != 3) { for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail("independentserializer actualunload phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    for (int i = 0; i < positions.size(); i++) if (!old.get(i).isRemoved()) return;
                    for (var host : old) disk.add(host.saveWithoutMetadata());
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, true);
                    for (var pos : positions) level.getChunkAt(pos); phase[0] = 2; return;
                }
                if (phase[0] == 2) {
                    if (forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
                    for (int i = 0; i < positions.size(); i++) {
                        var fresh = level.getBlockEntity(positions.get(i)); check(fresh != null && fresh != old.get(i), "fresh naturalinstance:" + fields[i]);
                        var restored = fresh.saveWithoutMetadata();
                        for (var key : List.of("items", "Items", "Inventory", "stack", "name")) {
                            if (disk.get(i).contains(key)) check(java.util.Objects.equals(disk.get(i).get(key), restored.get(key)),
                                    "actualnatural owned inventory/name/stack notlost/duplicated:" + fields[i] + "/" + key);
                        }
                        if (inventories.get(i) != null) {
                            var method = fresh.getClass().getMethod("getItems"); var inventory = (ItemStackHandler) method.invoke(fresh);
                            for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY);
                        }
                        if (fresh instanceof SupplyCrateBlockEntity supply) supply.clearItems();
                        if (fresh instanceof FoundryCastingBlockEntity cast) cast.removeOutput();
                        level.removeBlock(positions.get(i), false);
                    }
                    for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 3; helper.succeed();
                }
            } catch (ReflectiveOperationException | RuntimeException | AssertionError failure) {
                for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCrate", timeoutTicks = 1200)
    public static void storageCratesActuallyApplyLocksMatchKeysAndConsumeSpiderPayloadOnce(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(167800, 200, 160000)); var chunk = new net.minecraft.world.level.ChunkPos(pos);
        level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); boolean[] done = {false};
        helper.runAfterDelay(1100, () -> { if (!done[0]) { level.setChunkForced(chunk.x, chunk.z, false); helper.fail("crate waiting for actualentity section"); } });
        helper.onEachTick(() -> {
            if (done[0] || !level.areEntitiesLoaded(chunk.toLong())) return; done[0] = true;
            var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level); player.getInventory().clearContent();
            var area = new net.minecraft.world.phys.AABB(pos).inflate(16D);
            try {
                for (var block : List.of(ModBlocks.CRATE_IRON.get(), ModBlocks.CRATE_STEEL.get(), ModBlocks.CRATE_DESH.get(), ModBlocks.CRATE_TUNGSTEN.get(), ModBlocks.SAFE.get())) {
                    level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var crate = (StorageCrateBlockEntity) level.getBlockEntity(pos);
                    var lock = new ItemStack(ModItems.PADLOCK_RUSTY.get(), 2); com.hbm.ntm.item.KeyPinItem.setPins(lock, 432);
                    boolean creative = player.getAbilities().instabuild; player.getAbilities().instabuild = false;
                    try { check(crate.tryApplyPadlock(player, lock) && lock.getCount() == 1 && crate.isLocked(), "source applies realpadlock and consumesone in survival"); }
                    finally { player.getAbilities().instabuild = creative; }
                    check(!crate.tryApplyPadlock(player, lock), "alreadylocked crate rejects secondpadlock");
                    var key = new ItemStack(ModItems.KEY.get()); com.hbm.ntm.item.KeyPinItem.setPins(key, 431);
                    check(!crate.canAccess(player, key), "wrongpins do not bypass real lock");
                    com.hbm.ntm.item.KeyPinItem.setPins(key, 432); check(crate.canAccess(player, key), "matching sourcekey opens without consumingkey");
                    var fake = new ItemStack(ModItems.KEY_FAKE.get()); com.hbm.ntm.item.KeyPinItem.setPins(fake, 432); check(crate.canAccess(player, fake), "matching counterfeit sourcekey also opens");
                    player.getInventory().clearContent(); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.KEY_KIT.get()));
                    check(crate.tryCreateCounterfeitKeys(player, net.minecraft.world.InteractionHand.MAIN_HAND), "cheesable lock allows sourcekit action");
                    int counterfeit = player.getInventory().items.stream().filter(stack -> stack.is(ModItems.KEY_FAKE.get()) && com.hbm.ntm.item.KeyPinItem.getPins(stack) == 432).mapToInt(ItemStack::getCount).sum();
                    check(counterfeit == 2, "sourcekit creates exactlytwo matching counterfeitkeys");
                    var data = crate.saveWithoutMetadata(); data.putBoolean("spiders", true); crate.load(data);
                    int before = level.getEntitiesOfClass(net.minecraft.world.entity.monster.CaveSpider.class, area).size(); crate.triggerSpiders(player);
                    check(level.getEntitiesOfClass(net.minecraft.world.entity.monster.CaveSpider.class, area).size() == before + 3
                            && !crate.saveWithoutMetadata().getBoolean("spiders"), "source payload creates3 cave spiders and clears authoritative flag");
                    crate.triggerSpiders(player); check(level.getEntitiesOfClass(net.minecraft.world.entity.monster.CaveSpider.class, area).size() == before + 3, "reopening never duplicates consumed spiderpayload");
                    level.removeBlock(pos, false);
                }
                helper.succeed();
            } catch (RuntimeException | AssertionError failure) { helper.fail(failure.getMessage()); }
            finally {
                level.getEntitiesOfClass(net.minecraft.world.entity.monster.CaveSpider.class, area).forEach(net.minecraft.world.entity.Entity::discard);
                player.getInventory().clearContent(); level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicDiskRuntime")
    public static void sixStorageAndProductionSerializersKeepSourceTransientCachesOutOfDiskButRetainRuntimeSnapshots(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(167400, 200, 160000));
        Object[][] cases = {
                {ModBlocks.MACHINE_BATTERY_SOCKET.get(), new String[]{"Delta", "Frame", "PowerLog"}},
                {ModBlocks.MACHINE_BATTERY_REDD.get(), new String[]{"delta"}},
                {ModBlocks.MACHINE_STORAGE_DRUM.get(), new String[]{"age"}},
                {ModBlocks.MACHINE_PUMPJACK.get(), new String[]{"speedLevel", "energyLevel", "overLevel", "afterburnLevel"}},
                {ModBlocks.MACHINE_ROTARY_FURNACE.get(), new String[]{"steamUsed", "isVenting", "anim", "lastAnim"}},
                {ModBlocks.MACHINE_EXCAVATOR.get(), new String[]{"operational", "ticksWorked", "chuteTimer"}}
        };
        for (var fixture : cases) {
            var block = (Block) fixture[0]; var factory = (net.minecraft.world.level.block.EntityBlock) block;
            var host = factory.newBlockEntity(pos, block.defaultBlockState()); host.setLevel(level);
            var material = new ItemStack(Items.DIAMOND, 3); material.getOrCreateTag().putString("runtime_family", "owned");
            if (host instanceof MachineBatterySocketBlockEntity socket) socket.getItems().setStackInSlot(0, new ItemStack(ModItems.BATTERY_LEAD.get()));
            if (host instanceof BatteryReddBlockEntity redd) redd.getItems().setStackInSlot(0, new ItemStack(ModItems.BATTERY_LEAD.get()));
            if (host instanceof StorageDrumBlockEntity drum) drum.getItems().setStackInSlot(0, material.copy());
            if (host instanceof OilDrillBlockEntity drill) { drill.getItems().setStackInSlot(5, new ItemStack(ModItems.UPGRADE_SPEED_2.get())); drill.setPower(12345); }
            if (host instanceof RotaryFurnaceBlockEntity rotary) rotary.getItems().setStackInSlot(0, material.copy());
            if (host instanceof ExcavatorBlockEntity excavator) { excavator.getItems().setStackInSlot(0, material.copy()); excavator.setPower(12345); }
            var runtime = host.getUpdateTag(); runtime.putLong("Delta", 8589934777L); runtime.putBoolean("Frame", true); runtime.putLongArray("PowerLog", new long[]{1, 2, 3});
            runtime.putByteArray("delta", new java.math.BigInteger("8589934777").toByteArray());
            runtime.putBoolean("isVenting", true); runtime.putBoolean("operational", true); runtime.putInt("chuteTimer", 17);
            host.handleUpdateTag(runtime);
            var disk = host.saveWithoutMetadata();
            for (var key : (String[]) fixture[1]) check(!disk.contains(key), "source transient never in persistent serializer:" + block + "/" + key);
            var fresh = factory.newBlockEntity(pos, host.getBlockState()); fresh.load(disk);
            if (fresh instanceof MachineBatterySocketBlockEntity socket) check(socket.getDeltaPerSecond() == 0 && socket.getItems().getStackInSlot(0).is(ModItems.BATTERY_LEAD.get()), "fresh socket resets session log while preserving owned battery");
            if (fresh instanceof BatteryReddBlockEntity redd) check(redd.getDelta().signum() == 0 && redd.getItems().getStackInSlot(0).is(ModItems.BATTERY_LEAD.get()), "fresh REDD resets source delta while preserving slot");
            if (fresh instanceof StorageDrumBlockEntity drum) check(drum.age() == 0 && ItemStack.matches(material, drum.getItems().getStackInSlot(0)), "fresh drum keeps source material with agezero");
            if (fresh instanceof OilDrillBlockEntity drill) check(drill.getSpeedLevel() == 2 && drill.getPower() == 12345L, "source drill rederives upgrades from restored inventory without losing HE");
            if (fresh instanceof RotaryFurnaceBlockEntity rotary) check(ItemStack.matches(material, rotary.getItems().getStackInSlot(0)) && !rotary.getUpdateTag().getBoolean("isVenting"), "fresh rotary preserves materials and clears transient vent");
            if (fresh instanceof ExcavatorBlockEntity excavator) check(ItemStack.matches(material, excavator.getItems().getStackInSlot(0)) && excavator.getPower() == 12345L && !excavator.isOperational(), "fresh excavator preserves resource ownership without stale operationalflag");
            var client = factory.newBlockEntity(pos, host.getBlockState()); client.setLevel(level); client.handleUpdateTag(host.getUpdateTag());
            if (client instanceof MachineBatterySocketBlockEntity socket) check(socket.getDeltaPerSecond() == 8589934777L, "socket longdelta still reaches runtime snapshot");
            if (client instanceof BatteryReddBlockEntity redd) check(redd.getDelta().equals(new java.math.BigInteger("8589934777")), "REDD exactBigInteger delta still reaches runtime snapshot");
            if (client instanceof RotaryFurnaceBlockEntity rotary) check(rotary.getUpdateTag().getBoolean("isVenting"), "rotary vent still reaches runtime snapshot");
            if (client instanceof ExcavatorBlockEntity excavator) check(excavator.isOperational() && excavator.getUpdateTag().getInt("chuteTimer") == 17, "excavator operational/chute still reach runtime snapshot");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicSnapshots")
    public static void metallurgyRuntimeReceiversKeepConcreteSourceFieldsWithoutLoadingInventoryOrFaultTimers(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        Object[][] cases = {
                {ModBlocks.MACHINE_ASHPIT.get(), "playersUsing", 32777},
                {ModBlocks.MACHINE_PUMPJACK.get(), "indicator", 3},
                {ModBlocks.HEATER_FIREBOX.get(), "heatEnergy", 32777},
                {ModBlocks.HEATER_OVEN.get(), "heatEnergy", 32777},
                {ModBlocks.HEATER_OILBURNER.get(), "heatEnergy", 32777},
                {ModBlocks.MACHINE_FUNNEL.get(), "mode", 2},
                {ModBlocks.MACHINE_ELECTRIC_FURNACE_OFF.get(), "progress", 32777},
                {ModBlocks.MACHINE_BLAST_FURNACE.get(), "fuel", 32777},
                {ModBlocks.MACHINE_ROTARY_FURNACE.get(), "burn", 32777},
                {ModBlocks.MACHINE_SAWMILL.get(), "heat", 32777},
                {ModBlocks.MACHINE_MINING_LASER.get(), "breakProgress", 32777},
                {ModBlocks.MACHINE_EXCAVATOR.get(), "t", 32777},
                {ModBlocks.CARGO_ELEVATOR.get(), "height", 32777}
        };
        for (var fixture : cases) {
            var block = (Block) fixture[0]; var key = (String) fixture[1]; int value = (int) fixture[2];
            var pos = helper.absolutePos(new BlockPos(166800 + index++ * 32, 200, 160000));
            var factory = (net.minecraft.world.level.block.EntityBlock) block;
            var source = factory.newBlockEntity(pos, block.defaultBlockState()); var receiver = factory.newBlockEntity(pos, block.defaultBlockState());
            source.setLevel(level); receiver.setLevel(level);
            var state = source.saveWithoutMetadata(); state.putInt(key, value); source.load(state);
            var snapshot = source.getUpdateTag(); snapshot.putInt(key, value);
            receiver.handleUpdateTag(snapshot);
            check(receiver.getUpdateTag().getInt(key) == value, "concrete source runtime field reaches receiver with full integer range:" + block + "/" + key);
            if (receiver instanceof SawmillBlockEntity mill) {
                var disk = mill.saveWithoutMetadata(); disk.putInt("overspeed", 299); disk.putInt("warnCooldown", 71); mill.load(disk);
                var runtime = source.getUpdateTag(); runtime.putInt("overspeed", 1); runtime.putInt("warnCooldown", 1); mill.handleUpdateTag(runtime);
                check(mill.saveWithoutMetadata().getInt("overspeed") == 299 && mill.saveWithoutMetadata().getInt("warnCooldown") == 71,
                        "runtime sawmill heat/slots packet never overwrites authoritative server fault timers");
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicDecayOverride")
    public static void storageDrumDecayUsesCurrentLootOverridesAndPreservesInputOnEmptyOrMultiStackResult(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(166400, 200, 160000)); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_STORAGE_DRUM.get().defaultBlockState(), Block.UPDATE_ALL);
        var drum = (StorageDrumBlockEntity) level.getBlockEntity(pos); var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(f -> java.util.Map.class.isAssignableFrom(f.getType()) && f.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true);
        @SuppressWarnings("unchecked") var original = (java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) field.get(manager);
        var key = new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,
                new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/storage_drum_decay"));
        var input = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get()); input.setDamageValue(1); input.getOrCreateTag().putString("decay", "preserve");
        try {
            var replacements = new java.util.HashMap<>(original); replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.EMPTY);
            field.set(manager, java.util.Collections.unmodifiableMap(replacements)); drum.getItems().setStackInSlot(0, input.copy());
            StorageDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            check(ItemStack.matches(input, drum.getItems().getStackInSlot(0)) && drum.getLiquidTank().getFill() == 0,
                    "current empty loot disables decay without static fallback or fluid credit");
            var pool = net.minecraft.world.level.storage.loot.LootPool.lootPool()
                    .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1))
                    .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND)
                            .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(3))));
            replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(pool).build());
            field.set(manager, java.util.Collections.unmodifiableMap(new java.util.HashMap<>(replacements)));
            StorageDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            check(drum.getItems().getStackInSlot(0).is(Items.DIAMOND) && drum.getItems().getStackInSlot(0).getCount() == 3
                    && drum.getLiquidTank().getFill() == 50 && drum.getGasTank().getFill() == 100,
                    "same live host follows current overridden output/count while source input determines process fluids");
            drum.getItems().setStackInSlot(0, input.copy());
            replacements.put(key, net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(pool).withPool(pool).build());
            field.set(manager, java.util.Collections.unmodifiableMap(new java.util.HashMap<>(replacements)));
            StorageDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            check(ItemStack.matches(input, drum.getItems().getStackInSlot(0)) && drum.getLiquidTank().getFill() == 50,
                    "single replacement endpoint rejects multiple table stacks without deleting input or manufacturing fluids");
        } finally {
            field.set(manager, original); for (int slot = 0; slot < 24; slot++) drum.getItems().setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicThermalNatural", timeoutTicks = 2200)
    public static void threeThermalMachinesNaturalDiskRestoreKeepsMaterialsAndResetsOnlySourceTransientWork(GameTestHelper helper) {
        var level = helper.getLevel(); var positions = new ArrayList<BlockPos>(); var chunks = new ArrayList<net.minecraft.world.level.ChunkPos>();
        var old = new ArrayList<BlockEntity>();
        var blocks = List.of(ModBlocks.MACHINE_LIQUEFACTOR.get(), ModBlocks.MACHINE_SOLIDIFIER.get(), ModBlocks.MACHINE_HEPHAESTUS.get());
        for (int i = 0; i < blocks.size(); i++) {
            var anchor = helper.absolutePos(new BlockPos(166500 + i * 256, 200, 160000));
            var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
            var chunk = new net.minecraft.world.level.ChunkPos(pos); positions.add(pos); chunks.add(chunk); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos);
            var block = blocks.get(i); var state = block.defaultBlockState();
            var layout = ((com.hbm.ntm.multiblock.MultiblockCoreBlock) block).getMultiblockLayout(state, level, pos);
            for (var offset : layout.checkOffsets()) level.setBlock(pos.offset(offset), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos, state, Block.UPDATE_ALL); ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var host = level.getBlockEntity(pos); old.add(host);
            if (host instanceof LiquefactorBlockEntity liq) { liq.getItems().setStackInSlot(0, new ItemStack(Items.ENDER_PEARL, 7)); liq.setPower(100000L); }
            if (host instanceof SolidifierBlockEntity solid) { solid.getTank().setTankType(HbmFluids.WATER); solid.getTank().setFill(5000); solid.setPower(100000L); }
            if (host instanceof HephaestusBlockEntity heph) {
                heph.getInputTank().setTankType(HbmFluids.WATER); heph.getInputTank().setFill(100);
                for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
                    level.setBlock(pos.offset(x, -1, z), ModBlocks.VOLCANIC_LAVA_BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        int[] phase = {0}; var saved = new ArrayList<net.minecraft.nbt.CompoundTag>();
        helper.runAfterDelay(2100, () -> { if (phase[0] != 3) { for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false); helper.fail("natural transientfamily phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    var liq = (LiquefactorBlockEntity) old.get(0); var solid = (SolidifierBlockEntity) old.get(1); var heph = (HephaestusBlockEntity) old.get(2);
                    if (liq.getProgress() <= 0 || solid.getProgress() <= 0 || heph.getOutputTank().getFill() == 0) return;
                    for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    for (int i = 0; i < chunks.size(); i++) if (level.getChunkSource().hasChunk(chunks.get(i).x, chunks.get(i).z) || !old.get(i).isRemoved()) return;
                    for (int i = 0; i < old.size(); i++) {
                        saved.add(old.get(i).saveWithoutMetadata()); var chunk = chunks.get(i); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(positions.get(i));
                    }
                    phase[0] = 2; return;
                }
                if (phase[0] == 2) {
                    for (var chunk : chunks) if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    for (int i = 0; i < old.size(); i++) {
                        var fresh = level.getBlockEntity(positions.get(i)); check(fresh != null && fresh != old.get(i), "actualdisk creates fresh thermalhost" + i);
                        if (fresh instanceof LiquefactorBlockEntity liq) check(liq.getPower() == 0 && liq.getProgress() == 0, "source liquefactor HE/work reset on naturaldisk");
                        if (fresh instanceof SolidifierBlockEntity solid) check(solid.getPower() == 0 && solid.getProgress() == 0, "source solidifier HE/work reset on naturaldisk");
                        // Compare persisted owned material, excluding loaded lifecycle metadata; the two HE machines cannot progress with reset charge.
                        if (!(fresh instanceof HephaestusBlockEntity)) check(fresh.saveWithoutMetadata().equals(saved.get(i)), "source owned tank/items/name persist exactly throughnaturaldisk" + i);
                        if (fresh instanceof HephaestusBlockEntity heph) {
                            var expected = new HephaestusBlockEntity(positions.get(i), heph.getBlockState()); expected.load(saved.get(i));
                            check(heph.getInputTank().getFill() <= expected.getInputTank().getFill()
                                    && heph.getInputTank().getFill() + heph.getOutputTank().getFill() / 100 == 100,
                                    "fresh natural Hephaestus tanks conserve actualconverted water/steam while source heats rescan");
                        }
                    }
                    for (int i = 0; i < positions.size(); i++) {
                        var fresh = level.getBlockEntity(positions.get(i));
                        if (fresh instanceof LiquefactorBlockEntity liq) for (int slot = 0; slot < liq.getItems().getSlots(); slot++) liq.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                        if (fresh instanceof SolidifierBlockEntity solid) for (int slot = 0; slot < solid.getItems().getSlots(); slot++) solid.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                        level.removeBlock(positions.get(i), false); var chunk = chunks.get(i); level.setChunkForced(chunk.x, chunk.z, false);
                    }
                    phase[0] = 3; helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) { for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicSocket", timeoutTicks = 1200)
    public static void batterySocketActualSelfChargingDeadlineDischargesThenRetainsSourceTimerOnBatteryRemoval(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(166300, 200, 160000)); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_BATTERY_SOCKET.get().defaultBlockState(), Block.UPDATE_ALL);
        var socket = (MachineBatterySocketBlockEntity) level.getBlockEntity(pos);
        var forced = new ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            var chunk = new net.minecraft.world.level.ChunkPos(pos.offset(dx * 16, 0, dz * 16)); forced.add(chunk);
            level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos.offset(dx * 16, 0, dz * 16));
        }
        boolean[] done = {false};
        helper.runAfterDelay(1000, () -> { if (!done[0]) { for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false); helper.fail("socket waiting for accessible entity sections"); } });
        helper.onEachTick(() -> {
            if (done[0] || forced.stream().anyMatch(chunk -> !level.areEntitiesLoaded(chunk.toLong()))) return;
            done[0] = true;
            var target = net.minecraft.world.entity.EntityType.COW.create(level); check(target != null, "real discharge victim exists");
            target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100D); target.setHealth(100F);
            target.setPos(pos.getX() + 8D, pos.getY() + 1D, pos.getZ() + 0.5D); target.setNoAi(true); level.addFreshEntity(target);
            var area = new net.minecraft.world.phys.AABB(pos).inflate(20D);
            try {
                socket.getItems().setStackInSlot(0, new ItemStack(ModItems.BATTERY_SC_RA226.get()));
                var armed = socket.saveWithoutMetadata(); armed.putInt("damageTimer", 11); armed.putInt("damageTarget", 12); armed.putDouble("scPowerMult", 0.5D); socket.load(armed);
                MachineBatterySocketBlockEntity.serverTick(level, pos, socket.getBlockState(), socket);
                var discharged = socket.saveWithoutMetadata(); int next = discharged.getInt("damageTarget");
                check(discharged.getInt("damageTimer") == 0 && next >= 1200 && next < 3600, "source deadline resets timer before damage and chooses next target");
                check(target.getHealth() < 100F || !target.isAlive(), "actual source discharge invokes source VNT entity processor at beam impact; health=" + target.getHealth());
                check(!level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.BulletProjectileEntity.class, area).isEmpty(), "source discharge emits real visual beam entity");
                var removed = socket.removeBatteryForDrop();
                double multiplier = socket.saveWithoutMetadata().getDouble("scPowerMult");
                MachineBatterySocketBlockEntity.serverTick(level, pos, socket.getBlockState(), socket);
                check(socket.saveWithoutMetadata().getInt("damageTimer") == 0 && socket.saveWithoutMetadata().getInt("damageTarget") == next
                        && socket.saveWithoutMetadata().getDouble("scPowerMult") == multiplier, "empty socket leaves source fault timers/multiplier unchanged");
                socket.getItems().setStackInSlot(0, removed); MachineBatterySocketBlockEntity.serverTick(level, pos, socket.getBlockState(), socket);
                check(socket.saveWithoutMetadata().getInt("damageTimer") == 1, "reinserting original source selfcharger resumes same fault countdown");
            } catch (RuntimeException | AssertionError failure) {
                helper.fail(failure.getMessage());
            } finally {
                target.discard(); for (var beam : level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.BulletProjectileEntity.class, area)) beam.discard();
                socket.getItems().setStackInSlot(0, ItemStack.EMPTY); level.removeBlock(pos, false);
                for (var chunk : forced) level.setChunkForced(chunk.x, chunk.z, false);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicArcMenu")
    public static void arcFurnaceMenuReceivesExactFractionWithoutTickRoundingAcrossSpeedChanges(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(165400, 200, 160000));
        var state = ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState(); var machine = new ArcFurnaceBlockEntity(pos, state); machine.setLevel(level);
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var receiverHost = new ArcFurnaceBlockEntity(pos, state); receiverHost.setLevel(level);
        var serverMenu = new com.hbm.ntm.menu.ArcFurnaceMenu(1, player.getInventory(), machine);
        var clientMenu = new com.hbm.ntm.menu.ArcFurnaceMenu(2, player.getInventory(), receiverHost);
        serverMenu.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
            @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
            @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { clientMenu.setData(slot, value); }
        });
        for (int speed = 0; speed < 4; speed++) for (float fraction : new float[]{0F, 0.01428F, 0.49999F, 0.50124F, 0.9999F}) {
            machine.getItems().setStackInSlot(4, speed == 0 ? ItemStack.EMPTY : new ItemStack(speed == 1 ? ModItems.UPGRADE_SPEED_1.get() : speed == 2 ? ModItems.UPGRADE_SPEED_2.get() : ModItems.UPGRADE_SPEED_3.get()));
            var saved = machine.saveWithoutMetadata(); saved.putFloat("progress", fraction); machine.load(saved); machine.setPower(1234567L);
            serverMenu.broadcastChanges();
            check(clientMenu.getProgressBarHeight(70) == (int) (fraction * 70), "source progress pixel uses exact float fraction at speed" + speed);
            check(clientMenu.getPower() == 1234567L, "same real data-slot path keeps full source HE");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicOil")
    public static void oilDrillsActuallySuckSourceDepositsAndFrackingRequiresSolutionBeforeBedrockYield(GameTestHelper helper) {
        var level = helper.getLevel(); long previousTime = level.getGameTime(); int index = 0;
        var splashes = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        var listener = collectSound(level, SoundEvents.GENERIC_SPLASH, splashes);
        MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            for (var block : List.of(ModBlocks.MACHINE_WELL.get(), ModBlocks.MACHINE_PUMPJACK.get(), ModBlocks.MACHINE_FRACKING_TOWER.get())) {
                splashes.clear();
                var pos = helper.absolutePos(new BlockPos(165450 + index++ * 256, 200, 160000)); level.getChunkAt(pos);
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var machine = (OilDrillBlockEntity) level.getBlockEntity(pos);
                var oil = machine.getSendingTanks().get(0); var gas = machine.getSendingTanks().get(1);
                boolean well = machine.getKind() == OilDrillBlockEntity.Kind.WELL;
                int depth = well ? 40 : 1;
                try {
                    for (int i = 1; i < depth; i++) {
                        level.setBlock(pos.below(i), ModBlocks.OIL_PIPE.get().defaultBlockState(), Block.UPDATE_NONE);
                    }
                    var deposit = ModBlocks.legacyBlock("ore_oil").get();
                    level.setBlock(pos.below(depth), deposit.defaultBlockState(), Block.UPDATE_ALL);
                    int cost = machine.getPowerReqEff(); machine.setPower(cost * 4L);
                    boolean fracking = machine.getKind() == OilDrillBlockEntity.Kind.FRACKING_TOWER;
                    if (fracking) {
                        ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(12000L);
                        OilDrillBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                        check(oil.getFill() == 0 && gas.getFill() == 0 && level.getBlockState(pos.below()).is(deposit)
                                && machine.getIndicator() == 3 && machine.getPower() == cost * 3L, "dry fracking keeps deposit and spends source working tick before solution gate");
                        machine.getFrackingTank().setFill(com.hbm.ntm.config.OilDrillConfig.frackingSolutionRequired() * 2);
                    }
                    int oilExpected = fracking ? com.hbm.ntm.config.OilDrillConfig.frackingOilPerDeposit()
                            : machine.getKind() == OilDrillBlockEntity.Kind.WELL ? com.hbm.ntm.config.OilDrillConfig.derrickOilPerDeposit()
                            : com.hbm.ntm.config.OilDrillConfig.pumpjackOilPerDeposit();
                    int minimum = fracking ? com.hbm.ntm.config.OilDrillConfig.frackingGasPerDepositMin()
                            : machine.getKind() == OilDrillBlockEntity.Kind.WELL ? com.hbm.ntm.config.OilDrillConfig.derrickGasPerDepositMin()
                            : com.hbm.ntm.config.OilDrillConfig.pumpjackGasPerDepositMin();
                    int maximum = fracking ? com.hbm.ntm.config.OilDrillConfig.frackingGasPerDepositMax()
                            : machine.getKind() == OilDrillBlockEntity.Kind.WELL ? com.hbm.ntm.config.OilDrillConfig.derrickGasPerDepositMax()
                            : com.hbm.ntm.config.OilDrillConfig.pumpjackGasPerDepositMax();
                    var expectedRandom = net.minecraft.util.RandomSource.create(7621L); int gasExpected = minimum + expectedRandom.nextInt(maximum - minimum + 1);
                    level.random.setSeed(7621L); ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(24000L);
                    long power = machine.getPower(); OilDrillBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                    check(oil.getFill() == oilExpected && gas.getFill() == gasExpected && machine.getPower() == power - cost,
                            "actual source deposit yields exactconfigured oil/firstRNG gas and HE for" + machine.getKind());
                    if (well) {
                        check(splashes.size() == 1, "one splash per successful derrick extraction");
                        var splash = splashes.get(0);
                        check(splash.getPosition().equals(Vec3.atLowerCornerOf(pos)),
                                "derrick splash must come from " + pos + ", got " + splash.getPosition());
                        check(splash.getSource() == SoundSource.BLOCKS && splash.getNewVolume() == 2.0F
                                && splash.getNewPitch() == 0.5F, "derrick splash category, volume and pitch");
                        splashes.clear();
                        // Follow an exhausted vein sideways. Neither underground position is the sound source.
                        oil.setFill(0);
                        gas.setFill(0);
                        var bottom = pos.below(depth);
                        level.setBlock(bottom, ModBlocks.legacyBlock("ore_oil_empty").get().defaultBlockState(), Block.UPDATE_ALL);
                        level.setBlock(bottom.east(), deposit.defaultBlockState(), Block.UPDATE_ALL);
                        ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(36000L);
                        OilDrillBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                        check(oil.getFill() == oilExpected && splashes.size() == 1
                                && splashes.get(0).getPosition().equals(Vec3.atLowerCornerOf(pos)),
                                "lateral deposit yields oil and still plays once at the derrick");
                    }
                    if (fracking) {
                        check(machine.getFrackingTank().getFill() == com.hbm.ntm.config.OilDrillConfig.frackingSolutionRequired(), "one source solution debit per deposit");
                        oil.setFill(0); gas.setFill(0); level.setBlock(pos.below(), ModBlocks.legacyBlock("ore_bedrock_oil").get().defaultBlockState(), Block.UPDATE_ALL);
                        ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(36000L); level.random.setSeed(991L);
                        var expectedBedrock = net.minecraft.util.RandomSource.create(991L); int range = com.hbm.ntm.config.OilDrillConfig.frackingBedrockGasPerDepositMax()
                                - com.hbm.ntm.config.OilDrillConfig.frackingBedrockGasPerDepositMin() + 1;
                        int expectedGas = com.hbm.ntm.config.OilDrillConfig.frackingBedrockGasPerDepositMin() + expectedBedrock.nextInt(range);
                        OilDrillBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                        check(oil.getFill() == com.hbm.ntm.config.OilDrillConfig.frackingBedrockOilPerDeposit() && gas.getFill() == expectedGas
                                && machine.getFrackingTank().getFill() == 0 && level.getBlockState(pos.below()).is(ModBlocks.legacyBlock("ore_bedrock_oil").get()),
                                "bedrock fracking uses separate source quota without consuming deposit");
                    }
                    gas.setFill(gas.getMaxFill()); power = machine.getPower();
                    ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(48000L);
                    OilDrillBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                    check(machine.getPower() == power, "full source gas output blocks working debit");
                    check(splashes.size() == (well ? 1 : 0), "no splash for blocked output, pumpjack or fracking tower");
                } finally {
                    level.removeBlock(pos, false);
                    if (well) level.setBlock(pos.below(depth).east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                    for (int i = 1; i <= depth; i++) level.setBlock(pos.below(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(previousTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "arcPreload")
    public static void arcFurnaceWaitsForFullRawGridAndKeepsFinishedProductsSeparate(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(165450, 200, 160000)); level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var furnace = (ArcFurnaceBlockEntity) level.getBlockEntity(pos); var items = furnace.getItems();
        var manager = level.getRecipeManager(); var savedRecipes = List.copyOf(manager.getRecipes());
        try {
            var first = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_arc_raw"),
                    GenericMachineRecipe.Machine.ARC_FURNACE, "audit.arc.raw", 400, 1000,
                    List.of(HbmIngredient.of(Items.DIRT, 1)), List.of(),
                    List.of(HbmItemOutput.of(new ItemStack(Items.CLAY_BALL, 2))), List.of(), List.of(),
                    ItemStack.EMPTY, false, null, null, null);
            var second = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "audit_arc_product_as_feed"),
                    GenericMachineRecipe.Machine.ARC_FURNACE, "audit.arc.feed", 400, 1000,
                    List.of(HbmIngredient.of(Items.CLAY_BALL, 1)), List.of(),
                    List.of(HbmItemOutput.of(new ItemStack(Items.BRICK))), List.of(), List.of(),
                    ItemStack.EMPTY, false, null, null, null);
            manager.replaceRecipes(List.of(first, second));
            var upgrades = List.of(ItemStack.EMPTY, new ItemStack(ModItems.UPGRADE_SPEED_1.get()),
                    new ItemStack(ModItems.UPGRADE_SPEED_2.get()), new ItemStack(ModItems.UPGRADE_SPEED_3.get()));
            for (int tier = 0; tier < upgrades.size(); tier++) {
                for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
                items.setStackInSlot(4, upgrades.get(tier).copy());
                for (int slot = 0; slot < 3; slot++) items.setStackInSlot(slot, new ItemStack(ModItems.ARC_ELECTRODE_SATURNITE.get()));
                var reset = furnace.saveWithoutMetadata(); reset.putFloat("lid", 1F); reset.putInt("delay", 0);
                reset.putBoolean("batchStarted", false); furnace.load(reset); furnace.setPower(1000000L);
                int limit = new int[]{1, 4, 8, 16}[tier];
                for (int slot = 5; slot < 24; slot++) items.setStackInSlot(slot, new ItemStack(Items.DIRT, limit));
                if (limit > 1) items.setStackInSlot(24, new ItemStack(Items.DIRT, limit - 1));
                ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                check(furnace.getLid() == 1F && furnace.getPower() == 1000000L, "partial raw grid waits at speed tier " + tier);
                items.setStackInSlot(24, new ItemStack(Items.DIRT, limit));
                ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                check(furnace.getLid() < 1F, "full raw grid starts at speed tier " + tier);
                var ready = furnace.saveWithoutMetadata(); ready.putFloat("lid", 0F); ready.putFloat("progress", 0.9999F);
                furnace.load(ready); ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                check(items.getStackInSlot(5).is(Items.CLAY_BALL) && items.getStackInSlot(5).getCount() == limit * 2,
                        "whole batch produces exact count");
                var completed = furnace.saveWithoutMetadata(); completed.putFloat("lid", 1F); completed.putInt("delay", 0);
                furnace.load(completed); furnace.setPower(1000000L);
                ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                check(furnace.getLid() == 1F && furnace.getPower() == 1000000L && !furnace.hasMaterial(),
                        "saved finished products are never counted as raw feed");
                var view = furnace.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
                check(view.extractItem(3, 1, false).getCount() == 1 && view.extractItem(3, 64, false).getCount() == limit * 2 - 1,
                        "partial and remaining outputs extract even when another recipe accepts them");
                check(view.insertItem(23, new ItemStack(Items.CLAY_BALL, limit), false).isEmpty(),
                        "an extracted product may be deliberately reinserted as new raw feed");
                ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                check(items.getStackInSlot(5).is(Items.CLAY_BALL) && items.getStackInSlot(5).getCount() == limit
                        && furnace.hasMaterial() && furnace.getLid() == 1F, "only newly loaded raw feed counts, not the other 19 product slots");
            }
        } finally {
            manager.replaceRecipes(savedRecipes);
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "arcPreloadRedstone")
    public static void arcFurnaceIoRedstoneStartsPartialBatchAndSaturniteStaysHotForever(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(165500, 200, 160000)); level.getChunkAt(pos);
        for (var facing : Direction.Plane.HORIZONTAL) {
            var rot = facing.getClockWise();
            for (int port = 0; port < 6; port++) {
                var state = ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var furnace = (ArcFurnaceBlockEntity) level.getBlockEntity(pos); var items = furnace.getItems();
                var outward = port < 2 ? facing : port < 4 ? rot : rot.getOpposite();
                var across = port < 2 ? rot : facing;
                var signal = pos.relative(outward, 2).relative(across, port % 2 == 0 ? 1 : -1).above();
                level.getChunkAt(signal);
                try {
                    for (int slot = 0; slot < 3; slot++) items.setStackInSlot(slot, new ItemStack(ModItems.ARC_ELECTRODE_SATURNITE.get()));
                    items.setStackInSlot(5, new ItemStack(Items.SAND)); furnace.setPower(100000L);
                    ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                    check(furnace.getLid() == 1F, "one raw item waits without IO signal");
                    level.setBlock(signal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                    check(furnace.getLid() < 1F, "IO redstone starts partial batch: " + facing + "/" + port);
                    level.removeBlock(signal, false);
                    float lid = furnace.getLid();
                    furnace.load(furnace.saveWithoutMetadata());
                    ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                    check(furnace.getLid() < lid, "started batch survives signal removal and reload");
                    var ready = furnace.saveWithoutMetadata(); ready.putFloat("lid", 0F); ready.putFloat("progress", 0.9999F);
                    furnace.load(ready); ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                    check(!items.getStackInSlot(5).is(Items.SAND), "partial batch really completes");
                    furnace.load(furnace.saveWithoutMetadata());
                    for (int slot = 0; slot < 3; slot++) {
                        var electrode = items.getStackInSlot(slot);
                        check(electrode.is(ModItems.ARC_ELECTRODE_SATURNITE.get())
                                && electrode.getTag().getBoolean("used") && furnace.electrodeStateInSlot(slot) == 2
                                && furnace.getClientSyncTag().getByte("syncedElectrode" + slot) == 2,
                                "used Saturnite persists hot model and synced state without burning out");
                        for (int use = 0; use < 2000; use++) check(!com.hbm.ntm.item.ArcElectrodeItem.damage(electrode), "Saturnite never burns out");
                        check(com.hbm.ntm.item.ArcElectrodeItem.getDurability(electrode) == 0
                                && !electrode.getItem().isBarVisible(electrode), "permanent electrode has no wear bar");
                    }
                    var old = new ItemStack(ModItems.ARC_ELECTRODE_SATURNITE.get()); old.getOrCreateTag().putInt("durability", 1499);
                    check(furnace.electrodeState(old) == 2 && !com.hbm.ntm.item.ArcElectrodeItem.damage(old), "old used Saturnite remains hot and permanent");
                    var graphite = new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get()); graphite.getOrCreateTag().putInt("durability", 9);
                    check(com.hbm.ntm.item.ArcElectrodeItem.damage(graphite), "graphite still wears out on its tenth batch");
                } finally {
                    level.removeBlock(signal, false);
                    for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
                    level.removeBlock(pos, false);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicArcLiquid")
    public static void arcFurnaceLiquidBatchWearsAndBurnsElectrodesThenPoursWithoutDuplicatingMaterial(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(165350, 200, 160000)); level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
        level.setBlock(pos, state, Block.UPDATE_ALL); var machine = (ArcFurnaceBlockEntity) level.getBlockEntity(pos); var items = machine.getItems();
        var target = pos.south(3).below(); level.setBlock(target, ModBlocks.FOUNDRY_TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        var tank = (FoundryTankBlockEntity) level.getBlockEntity(target);
        var ioSignal = arcFurnaceSignalPos(machine);
        level.setBlock(ioSignal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            for (int slot = 0; slot < 3; slot++) {
                var electrode = new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get()); electrode.getOrCreateTag().putInt("durability", 8);
                items.setStackInSlot(slot, electrode);
            }
            items.setStackInSlot(4, new ItemStack(ModItems.UPGRADE_SPEED_1.get()));
            for (int cycle = 0; cycle < 2; cycle++) {
                items.setStackInSlot(5, new ItemStack(Items.SAND, 3));
                var ready = machine.saveWithoutMetadata(); ready.putFloat("progress", 0.9999F); ready.putFloat("lid", 0F); ready.putInt("delay", 0);
                ready.putBoolean("liquidMode", cycle == 1); machine.load(ready); machine.setPower(100000L);
                ArcFurnaceBlockEntity.serverTick(level, pos, state, machine);
                if (cycle == 0) {
                    check(items.getStackInSlot(5).getCount() == 3 && !items.getStackInSlot(5).is(Items.SAND), "source solid batch replaces three feed with three outputs");
                    for (int slot = 0; slot < 3; slot++) check(com.hbm.ntm.item.ArcElectrodeItem.getDurability(items.getStackInSlot(slot)) == 9,
                            "each completed batch wears every electrode once");
                } else {
                    check(items.getStackInSlot(5).isEmpty() && machine.getLiquidAmount() == 24, "source three sand convert to exact24 Silicon quanta");
                    for (int slot = 0; slot < 3; slot++) check(items.getStackInSlot(slot).is(ModItems.ARC_ELECTRODE_BURNT_GRAPHITE.get()),
                            "source tenth batch wear changes graphite into burnt electrode");
                }
            }
            ArcFurnaceBlockEntity.serverTick(level, pos, state, machine);
            check(machine.getLiquidAmount() + tank.getAmount() == 24 && tank.getAmount() > 0, "source lid opening actually pours without lost/duplicated molten material");
            var frozen = machine.saveWithoutMetadata(); frozen.putBoolean("hasMaterial", true); machine.load(frozen); machine.setPower(0L);
            ArcFurnaceBlockEntity.serverTick(level, pos, state, machine);
            check(machine.hasMaterial(), "source unpowered tick preserves prior material display flag");
        } finally {
            level.removeBlock(ioSignal, false);
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            machine.drainLiquidsAsScraps(); tank.clearMaterial(); level.removeBlock(pos, false); level.removeBlock(target, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicTransient")
    public static void liquefactorSolidifierAndHephaestusKeepSourceDiskFieldsSeparateFromRuntimeSnapshots(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        for (var block : List.of(ModBlocks.MACHINE_LIQUEFACTOR.get(), ModBlocks.MACHINE_SOLIDIFIER.get())) {
            var pos = helper.absolutePos(new BlockPos(165200 + index++ * 32, 200, 160000)); level.getChunkAt(pos);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = (HbmEnergyAndFluidBlockEntity) level.getBlockEntity(pos);
            ItemStackHandler inventory = host instanceof LiquefactorBlockEntity liq ? liq.getItems() : ((SolidifierBlockEntity) host).getItems();
            var tank = host instanceof LiquefactorBlockEntity liq ? liq.getTank() : ((SolidifierBlockEntity) host).getTank();
            try {
                inventory.setStackInSlot(0, new ItemStack(Items.DIAMOND, 3)); tank.setTankType(HbmFluids.WATER); tank.setFill(321);
                host.setPower(12345L); var runtime = host.getClientSyncTag(); runtime.putInt("progress", 17); host.handleClientSyncTag(runtime);
                var disk = host.saveWithoutMetadata();
                check(!disk.contains("Energy") && !disk.contains("progress"), "source disk omits transient HE and processing counter:" + block);
                var fresh = (HbmEnergyAndFluidBlockEntity) ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, host.getBlockState());
                fresh.load(disk);
                var freshItems = fresh instanceof LiquefactorBlockEntity liq ? liq.getItems() : ((SolidifierBlockEntity) fresh).getItems();
                var freshTank = fresh instanceof LiquefactorBlockEntity liq ? liq.getTank() : ((SolidifierBlockEntity) fresh).getTank();
                check(fresh.getPower() == 0L && freshTank.getFill() == 321 && ItemStack.matches(inventory.getStackInSlot(0), freshItems.getStackInSlot(0)),
                        "fresh source disk keeps owned material and resets runtime charge:" + block);
                fresh.handleClientSyncTag(host.getClientSyncTag());
                check(fresh.getPower() == 12345L && fresh.getClientSyncTag().getInt("progress") == 17,
                        "same state still reaches client runtime snapshot without persistent-NBT load:" + block);
            } finally { for (int slot = 0; slot < inventory.getSlots(); slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); }
        }
        var pos = helper.absolutePos(new BlockPos(165280, 200, 160000)); level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState(); var host = new HephaestusBlockEntity(pos, state);
        host.getInputTank().setTankType(HbmFluids.WATER); host.getInputTank().setFill(77);
        var runtime = host.getClientSyncTag(); runtime.putIntArray("Heat", new int[]{500, 400}); runtime.putInt("bufferedHeat", 900);
        runtime.putLong("fissureScanTime", 1234); runtime.putFloat("rot", 12F); host.handleClientSyncTag(runtime);
        var disk = host.saveWithoutMetadata();
        check(!disk.contains("Heat") && !disk.contains("bufferedHeat") && !disk.contains("fissureScanTime") && !disk.contains("rot"),
                "source Hephaestus disk omits heat cache, age and client rotation");
        var fresh = new HephaestusBlockEntity(pos, state); fresh.load(disk);
        check(fresh.getInputTank().getFill() == 77 && fresh.getBufferedHeat() == 0 && fresh.getTotalHeat() == 0,
                "source fresh Hephaestus keeps tank with no phantom persistent generation");
        fresh.handleClientSyncTag(runtime); check(fresh.getBufferedHeat() == 900, "Hephaestus client snapshot still receives active heat");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCooling")
    public static void wasteDrumActualWaterGateCoolsCurrentRecipeAndRunsBothSourceRodHeatSteps(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(165130, 200, 160000));
        level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState(), Block.UPDATE_ALL);
        var drum = (WasteDrumBlockEntity) level.getBlockEntity(pos);
        try {
            for (var direction : Direction.values()) level.setBlock(pos.relative(direction), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            var recipe = level.getRecipeManager().getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.FUEL_POOL.type().get()).get(0);
            var input = recipe.input().displayStacks().get(0).copy(); input.setCount(1); drum.getItems().setStackInSlot(0, input.copy());
            WasteDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            check(ItemStack.matches(input, drum.getItems().getStackInSlot(0)), "no surrounding water leaves actual cooling input unchanged");
            for (var direction : Direction.values()) level.setBlock(pos.relative(direction), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            level.random.setSeed(firstZeroSeed(72000 / 6));
            WasteDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            check(ItemStack.matches(recipe.cool(), drum.getItems().getStackInSlot(0)), "six adjacent water sources use exact source chance and current cooling recipe");
            var rodStack = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            var rod = (com.hbm.ntm.item.RBMKFuelRodItem) rodStack.getItem(); var state = rod.getState(rodStack);
            state.setCoreHeat(500D); state.setHullHeat(300D); rod.setState(rodStack, state);
            var referenceStack = rodStack.copy(); var reference = rod.getState(referenceStack);
            var settings = com.hbm.ntm.neutron.NeutronHandler.rbmkRuntimeSettings(level);
            com.hbm.ntm.neutron.RBMKFuelRodRuntime.updateHeat(settings, rod.getSpec(), reference, 0.025D);
            com.hbm.ntm.neutron.RBMKFuelRodRuntime.provideHeat(settings, rod.getSpec(), reference, 20D, 0.025D);
            drum.getItems().setStackInSlot(0, rodStack);
            WasteDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            var actual = rod.getState(drum.getItems().getStackInSlot(0));
            check(actual.coreHeat() == reference.coreHeat() && actual.hullHeat() == reference.hullHeat(),
                    "actual drum integrates both source rod heat steps in order");
            check(drum.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.DOWN).orElseThrow(AssertionError::new).extractItem(0, 1, true).isEmpty(),
                    "actively cooled still-hot rod remains protected");
        } finally {
            for (int slot = 0; slot < 12; slot++) drum.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            for (var direction : Direction.values()) level.setBlock(pos.relative(direction), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCooling")
    public static void wasteDrumCountsOnlyAdjacentWaterBlocksIncludingFlowingAndFalling(GameTestHelper helper) {
        var level = helper.getLevel();
        // North and west lie in two different neighboring chunks.
        var anchor = helper.absolutePos(new BlockPos(2, 6, 2));
        var pos = new BlockPos(anchor.getX() & ~15, level.getMaxBuildHeight() - 6, anchor.getZ() & ~15);
        var state = ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var drum = (WasteDrumBlockEntity) level.getBlockEntity(pos);
        var recipe = level.getRecipeManager().getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.FUEL_POOL.type().get()).get(0);
        var input = recipe.input().displayStacks().get(0).copy();
        var slab = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true);
        var water = Blocks.WATER.defaultBlockState();
        var rodStack = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var rod = (com.hbm.ntm.item.RBMKFuelRodItem) rodStack.getItem();
        var hot = rod.getState(rodStack);
        hot.setCoreHeat(500D);
        hot.setHullHeat(300D);
        rod.setState(rodStack, hot);
        try {
            for (var direction : Direction.values()) level.setBlock(pos.relative(direction), slab, Block.UPDATE_CLIENTS);
            drum.getItems().setStackInSlot(0, input.copy());
            drum.getItems().setStackInSlot(11, rodStack.copy());
            long seed = firstZeroSeed(72000 / 6);
            level.random.setSeed(seed);
            WasteDrumBlockEntity.serverTick(level, pos, state, drum);
            check(ItemStack.matches(input, drum.getItems().getStackInSlot(0))
                    && ItemStack.matches(rodStack, drum.getItems().getStackInSlot(11))
                    && level.random.nextInt() == net.minecraft.util.RandomSource.create(seed).nextInt(),
                    "waterlogged solids must not cool waste or rods or consume cooling randomness");
            ItemStack cooledOnce = ItemStack.EMPTY;
            int faces = 0;
            for (var direction : Direction.values()) {
                // DOWN first, then a flowing face and a falling face among the water sources.
                faces++;
                int depth = faces == 2 ? 4 : faces == 3 ? 8 : 0;
                level.setBlock(pos.relative(direction), water.setValue(LiquidBlock.LEVEL, depth), Block.UPDATE_CLIENTS);
                int bound = 72000 / faces;
                // First draws hit respectively all, 2/4/6, 3/6, 4, 5 and 6 wet faces.
                for (long sample : new long[] {22763, 88877, 5781, 16608, 4446, 5397}) {
                    drum.getItems().setStackInSlot(0, input.copy());
                    drum.getItems().setStackInSlot(5, new ItemStack(Items.DIRT));
                    drum.getItems().setStackInSlot(7, rodStack.copy());
                    drum.getItems().setStackInSlot(11, input.copy());
                    var expected = RandomSource.create(sample);
                    level.random.setSeed(sample);
                    WasteDrumBlockEntity.serverTick(level, pos, state, drum);
                    check(ItemStack.matches(expected.nextInt(bound) == 0 ? recipe.cool() : input,
                            drum.getItems().getStackInSlot(0)), "water count " + faces + " seed " + sample);
                    expected.nextInt(bound); // A manually inserted non-input also consumes its roll.
                    check(ItemStack.matches(expected.nextInt(bound) == 0 ? recipe.cool() : input,
                            drum.getItems().getStackInSlot(11)) && level.random.nextLong() == expected.nextLong(),
                            "independent source draws in slot order, skipping only empty slots and rods");
                    var after = drum.getItems().getStackInSlot(7);
                    if (cooledOnce.isEmpty()) cooledOnce = after.copy();
                    check(rod.getState(after).hullHeat() < hot.hullHeat() && ItemStack.matches(cooledOnce, after),
                            "additional water changes waste chance but not rod heat transfer " + faces);
                }
            }
        } finally {
            drum.getDrops();
            level.removeBlock(pos, false);
            for (var direction : Direction.values()) level.setBlock(pos.relative(direction), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCooling")
    public static void wasteDrumCoolingOnlyUpdatesRodHeatAndInitializesUntaggedRods(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var state = ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        var drum = (WasteDrumBlockEntity) level.getBlockEntity(pos);
        try {
            var reference = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            reference.getOrCreateTag().putDouble("core", 600D);
            reference.getOrCreateTag().putDouble("hull", 250D);
            drum.getItems().setStackInSlot(4, reference.copy());
            WasteDrumBlockEntity.serverTick(level, pos, state, drum);
            var alone = drum.getItems().getStackInSlot(4).copy();
            for (var registered : ModItems.RBMK_FUEL_ROD_ITEMS) {
                var rod = (com.hbm.ntm.item.RBMKFuelRodItem) registered.get();
                var fresh = new ItemStack(rod);
                var initial = fresh.copy();
                rod.setLegacyDefaultState(initial);
                var hot = initial.copy();
                hot.getOrCreateTag().putDouble("core", 400D);
                hot.getOrCreateTag().putDouble("hull", 200D);
                hot.getOrCreateTag().putString("pool_owner", "test");
                var cold = initial.copy();
                cold.getOrCreateTag().putString("pool_owner", "test");
                var missingHeat = new ItemStack(rod);
                missingHeat.getOrCreateTag().putString("pool_owner", "no_temperatures");
                drum.getItems().setStackInSlot(0, fresh);
                drum.getItems().setStackInSlot(1, cold.copy());
                drum.getItems().setStackInSlot(2, hot.copy());
                drum.getItems().setStackInSlot(3, missingHeat.copy());
                drum.getItems().setStackInSlot(4, reference.copy());
                drum.getItems().setStackInSlot(5, hot.copy());
                WasteDrumBlockEntity.serverTick(level, pos, state, drum);
                check(ItemStack.matches(initial, drum.getItems().getStackInSlot(0)), "untagged rod gets source defaults only");
                check(ItemStack.matches(cold, drum.getItems().getStackInSlot(1)), "cold rod is not rewritten");
                var cooled = drum.getItems().getStackInSlot(2).copy();
                check(ItemStack.matches(missingHeat, drum.getItems().getStackInSlot(3))
                        && FuelPoolRecipes.canExtract(drum.getItems().getStackInSlot(3)),
                        "missing temperatures default to ambient even after a hot slot");
                check(ItemStack.matches(alone, drum.getItems().getStackInSlot(4))
                        && ItemStack.matches(cooled, drum.getItems().getStackInSlot(5)),
                        "mixed slots use their own rod specification and temperatures " + rod.getLegacyRodId());
                var after = rod.getState(cooled);
                check(after.coreHeat() + after.hullHeat() < 600D, "hot rod sheds heat " + rod.getLegacyRodId());
                cooled.getOrCreateTag().putDouble("core", 400D);
                cooled.getOrCreateTag().putDouble("hull", 200D);
                check(ItemStack.matches(hot, cooled), "no non-temperature changes during cooling");
            }
        } finally {
            drum.getDrops();
            level.removeBlock(pos, false);
            level.removeBlock(pos.below(), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "wasteDrumNaturalTick")
    public static void wasteDrumNaturalTickUnlocksRodOnlyAfterCoolingBothTemperatures(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        level.setBlock(pos, ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState(), Block.UPDATE_ALL);
        var drum = (WasteDrumBlockEntity) level.getBlockEntity(pos);
        var access = drum.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.SOUTH).orElseThrow(AssertionError::new);
        var hot = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var rod = (com.hbm.ntm.item.RBMKFuelRodItem) hot.getItem();
        var original = rod.getState(hot);
        original.setCoreHeat(50D);
        original.setHullHeat(25D);
        original.setXenon(60.5D);
        original.setRemainingYield(12345D);
        rod.setState(hot, original);
        check(access.insertItem(11, hot.copy(), false).isEmpty() && !FuelPoolRecipes.canExtract(hot)
                && access.extractItem(11, 1, false).isEmpty(), "exactly 50 degrees remains locked");
        helper.runAfterDelay(3, () -> {
            check(ItemStack.matches(hot, access.getStackInSlot(11)), "no cooling on dry world ticks");
            level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        });
        helper.runAfterDelay(6, () -> {
            try {
                var result = access.extractItem(11, 1, false);
                check(result.is(rod) && FuelPoolRecipes.canExtract(result) && access.getStackInSlot(11).isEmpty(),
                        "the registered server ticker cools the rod and unlocks automatic extraction");
                var after = rod.getState(result);
                check(after.coreHeat() < 50D && after.hullHeat() < 50D && after.xenon() == original.xenon()
                        && after.remainingYield() == original.remainingYield(), "actual rod state survives extraction");
            } finally {
                drum.getDrops();
                level.removeBlock(pos, false);
                level.removeBlock(pos.below(), false);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "wasteDrumRecycling")
    public static void wasteDrumCoolsEveryPublishedInputBeforePurexAndDatagenKeepsColdPlates(GameTestHelper helper)
            throws Exception {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var purex = manager.getAllRecipesFor(ModRecipes.PUREX.type().get());
        var generated = new ArrayList<net.minecraft.data.recipes.FinishedRecipe>();
        var generator = com.hbm.ntm.datagen.HbmRecipeProvider.class
                .getDeclaredMethod("purexRecipes", java.util.function.Consumer.class);
        generator.setAccessible(true);
        generator.invoke(null, (java.util.function.Consumer<net.minecraft.data.recipes.FinishedRecipe>) generated::add);
        var plates = new ArrayList<GenericMachineRecipe>();
        for (var finished : generated) {
            if (!finished.getId().getPath().startsWith("purex/plate")) continue;
            var json = new com.google.gson.JsonObject();
            finished.serializeRecipeData(json);
            plates.add(ModRecipes.PUREX.serializer().get().fromJson(finished.getId(), json));
        }
        equal(7, plates.size(), "regenerated PUREX plate recipes");
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var state = ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        var drum = (WasteDrumBlockEntity) level.getBlockEntity(pos);
        var items = drum.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
        long seed = firstZeroSeed(72000);
        int recipes = 0, research = 0;
        try {
            for (var page : FuelPoolRecipes.displayRecipes(level)) {
                if (page.recipeId() == null) continue;
                var hot = page.input().copy();
                var cold = page.output().copy();
                check(ItemStack.matches(FuelPoolRecipes.cool(hot), cold), "default no-level catalogue " + page.recipeId());
                if (hot.getItem() instanceof com.hbm.ntm.item.DepletedFuelItem) {
                    var unknown = hot.copy();
                    unknown.setDamageValue(2);
                    check(!FuelPoolRecipes.isInput(unknown) && !FuelPoolRecipes.isInput(level, unknown),
                            "default legacy input requires exactly meta 1");
                }
                hot.getOrCreateTag().putString("owner", "pool");
                check(items.insertItem(0, hot.copy(), false).isEmpty() && items.extractItem(0, 1, true).isEmpty(),
                        "fresh input is held by pool " + page.recipeId());
                level.random.setSeed(seed);
                WasteDrumBlockEntity.serverTick(level, pos, state, drum);
                check(ItemStack.matches(cold, items.extractItem(0, 1, false)), "actual cooling output " + page.recipeId());
                cold.setHoverName(net.minecraft.network.chat.Component.literal("pool"));
                check(purex.stream().noneMatch(r -> r.matchesItemInputs(new SimpleContainer(hot))),
                        "no hot bypass in PUREX " + page.recipeId());
                check(purex.stream().anyMatch(r -> r.matchesItemInputs(new SimpleContainer(cold))),
                        "named cold output can be recycled " + page.recipeId());
                if (ResearchReactorFuelRuntime.isWaste(hot)) {
                    var untagged = new ItemStack(cold.getItem());
                    check(ResearchReactorFuelRuntime.displayFuels().stream().anyMatch(fuel ->
                            ItemStack.matches(fuel.spec().waste(), page.input())), "actual research hot plate");
                    check(plates.stream().noneMatch(r -> r.matchesItemInputs(new SimpleContainer(hot)))
                            && plates.stream().anyMatch(r -> r.matchesItemInputs(new SimpleContainer(cold))
                            && r.matchesItemInputs(new SimpleContainer(untagged))), "datagen requires cold plate");
                    research++;
                }
                recipes++;
            }
            equal(31, recipes, "all shipped cooling mappings");
            equal(7, research, "every research plate");
        } finally {
            drum.getDrops();
            level.removeBlock(pos, false);
            level.removeBlock(pos.below(), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "wasteDrumRecycling")
    public static void wasteDrumColdPlatesStartRealPurexWhileHotOnesStayUntouched(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var state = ModBlocks.MACHINE_PUREX.get().defaultBlockState();
        var purex = level.getRecipeManager().getAllRecipesFor(ModRecipes.PUREX.type().get());
        for (var fuel : ResearchReactorFuelRuntime.displayFuels()) {
            var hot = fuel.spec().waste().copy();
            hot.setHoverName(net.minecraft.network.chat.Component.literal("hot"));
            var cold = FuelPoolRecipes.cool(level, hot);
            cold.setHoverName(net.minecraft.network.chat.Component.literal("cold"));
            var recipe = purex.stream().filter(r -> r.matchesItemInputs(new SimpleContainer(cold)))
                    .findFirst().orElseThrow();
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var machine = (LegacyGenericSelectorMachineBlockEntity) level.getBlockEntity(pos);
            try {
                check(machine.selectRecipe(recipe.getInternalName()), "select plate recipe " + recipe.getId());
                var items = machine.getItems();
                check(!items.isItemValid(4, hot) && items.isItemValid(4, cold),
                        "selected and auto-switch inputs must enforce the cold plate metadata");
                for (int i = 0; i < recipe.getFluidInputs().size(); i++) {
                    machine.getInputTank(i).setFill(recipe.getFluidInputs().get(i).amount());
                }
                machine.setPower(2000000);
                long start = machine.getPower();
                items.setStackInSlot(4, hot.copy());
                LegacyGenericSelectorMachineBlockEntity.serverTick(level, pos, state, machine);
                check(!machine.isProcessing() && machine.getProgress() == 0 && machine.getPower() == start
                        && ItemStack.matches(items.getStackInSlot(4), hot), "hot plate cannot start manual processing");
                items.setStackInSlot(4, cold);
                LegacyGenericSelectorMachineBlockEntity.serverTick(level, pos, state, machine);
                check(machine.isProcessing() && machine.getProgress() > 0 && machine.getPower() < start,
                        "cooled plate permits processing " + recipe.getId());
            } finally {
                machine.getItems().setStackInSlot(4, ItemStack.EMPTY);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "wasteDrumDisk")
    public static void wasteDrumCraftingAndLegacyDiskKeepTwelveIndependentSlots(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var grid = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        for (int i = 0; i < 9; i++) {
            grid.setItem(i, i % 3 == 1 ? new ItemStack(ModItems.legacyItem("rod_quad_empty").get())
                    : i / 3 == 1 ? new ItemStack(Blocks.IRON_BARS) : new ItemStack(ModItems.legacyItem("ingot_lead").get()));
        }
        var recipe = (CraftingRecipe) level.getRecipeManager()
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, "machines/machine_waste_drum")).orElseThrow();
        check(recipe.matches(grid, level) && ItemStack.matches(recipe.assemble(grid, level.registryAccess()),
                new ItemStack(ModBlocks.MACHINE_WASTE_DRUM.get())), "original 4 lead, 2 bars and 3 empty quad rods");
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var state = ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState();
        var drum = new WasteDrumBlockEntity(pos, state);
        var rod = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        rod.getOrCreateTag().putDouble("core", 777.25D);
        rod.getOrCreateTag().putDouble("xenon", 31.75D);
        var slot = rod.save(new CompoundTag());
        slot.putByte("slot", (byte) 11);
        var legacy = new CompoundTag();
        var list = new ListTag();
        list.add(slot);
        legacy.put("items", list);
        legacy.putString("name", "Pool 12");
        drum.load(legacy);
        check(drum.getDisplayName().getString().equals("Pool 12") && ItemStack.matches(rod, drum.getItems().getStackInSlot(11)),
                "old list and custom name load into the last slot");
        var copy = new WasteDrumBlockEntity(pos, state);
        copy.load(drum.saveWithoutMetadata());
        check(drum.getUpdateTag().isEmpty(), "no inventory sent in the block's update tag");
        copy.handleUpdateTag(drum.getUpdateTag());
        check(copy.getDisplayName().getString().equals("Pool 12") && ItemStack.matches(rod, copy.getItems().getStackInSlot(11)),
                "modern disk plus empty initial sync preserve tags");
        var forge = new CompoundTag();
        var items = new ItemStackHandler(12);
        items.setStackInSlot(0, rod.copy());
        forge.put("items", items.serializeNBT());
        copy.load(forge);
        check(copy.getItems().getSlots() == 12 && copy.getItems().getStackInSlot(11).isEmpty()
                && ItemStack.matches(rod, copy.getItems().getStackInSlot(0)), "Forge inventory replaces stale slots");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "wasteDrumRemoval")
    public static void wasteDrumBreakSpillsEachStackOnceWithAndWithoutBlockDrops(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var box = new AABB(pos).inflate(0.5D);
        var rule = level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        boolean old = rule.get();
        var block = ModBlocks.MACHINE_WASTE_DRUM.get();
        var hot = com.hbm.ntm.recipe.FuelPoolRecipes.displayRecipes(level).get(0).input();
        try {
            for (boolean drops : new boolean[] {false, true}) {
                rule.set(drops, level.getServer());
                var state = block.defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_ALL);
                check(state.canOcclude() && state.isSolidRender(level, pos)
                        && state.getLightBlock(level, pos) == level.getMaxLightLevel(), "solid opaque source cube");
                var drum = (WasteDrumBlockEntity) level.getBlockEntity(pos);
                var access = drum.getCapability(ForgeCapabilities.ITEM_HANDLER).orElseThrow(AssertionError::new);
                var player = new net.minecraftforge.common.util.FakePlayer(level,
                        new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pool_retire"));
                player.setPos(pos.getX() + .5D, pos.getY() + .5D, pos.getZ() + .5D);
                var menu = new com.hbm.ntm.menu.WasteDrumMenu(7, player.getInventory(), drum);
                check(menu.stillValid(player), "menu is live while the original pool exists");
                var contents = new ArrayList<ItemStack>();
                for (int i = 0; i < WasteDrumBlockEntity.SLOT_COUNT; i++) {
                    var stack = i == 0 ? hot.copy() : i == 11 ? new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())
                            : new ItemStack(Items.IRON_INGOT);
                    stack.getOrCreateTag().putInt("pool_slot", i);
                    if (i == 11) stack.getOrCreateTag().putDouble("core", 500D);
                    drum.getItems().setStackInSlot(i, stack.copy());
                    contents.add(stack);
                }
                check(level.destroyBlock(pos, true) && drum.isRemoved(), "drum removed");
                check(!menu.stillValid(player), "removed drum no longer authorizes the menu");
                check(access.extractItem(1, 1, false).isEmpty() && !access.insertItem(0, hot.copy(), false).isEmpty(),
                        "the previous inventory cannot receive or dispense after removal");
                if (drops) contents.add(new ItemStack(block));
                var entities = level.getEntitiesOfClass(ItemEntity.class, box);
                check(entities.size() == contents.size(), "only the block item follows doTileDrops=" + drops);
                for (var stack : contents) {
                    check(entities.stream().filter(entity -> ItemStack.matches(stack, entity.getItem())).count() == 1,
                            "one exact stack including tags for " + stack.getTag());
                }
                entities.forEach(ItemEntity::discard);
            }
        } finally {
            rule.set(old, level.getServer());
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(ItemEntity.class, box).forEach(ItemEntity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicDecay")
    public static void storageDrumActualDecayKeepsSourceWasteYieldsMetadataAndSingleRandomDraw(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(165100, 200, 160000));
        level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_STORAGE_DRUM.get().defaultBlockState(), Block.UPDATE_ALL);
        var drum = (StorageDrumBlockEntity) level.getBlockEntity(pos);
        try {
            String[] inputs = {"nuclear_waste_long", "nuclear_waste_long_tiny", "nuclear_waste_short", "nuclear_waste_short_tiny",
                    "ingot_au198", "nugget_au198", "ingot_pb209", "nugget_pb209", "powder_sr90", "nugget_sr90"};
            String[] outputs = {"nuclear_waste_long_depleted", "nuclear_waste_long_depleted_tiny", "nuclear_waste_short_depleted", "nuclear_waste_short_depleted_tiny",
                    "ingot_mercury", "nugget_mercury", "ingot_bismuth", "nugget_bismuth", "powder_zirconium", "nugget_zirconium"};
            int longChance = com.hbm.config.VersatileConfig.getLongDecayChance(), shortChance = com.hbm.config.VersatileConfig.getShortDecayChance();
            int[] chances = {longChance, longChance / 10, shortChance, shortChance / 10, shortChance / 20, shortChance / 100,
                    shortChance / 10, shortChance / 50, shortChance / 10, shortChance / 50};
            int[] liquid = {0, 0, 50, 5, 0, 0, 0, 0, 0, 0}, gas = {50, 5, 100, 10, 0, 0, 0, 0, 0, 0};
            for (int variant = 0; variant < inputs.length; variant++) {
                for (int slot = 0; slot < 24; slot++) drum.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                drum.getLiquidTank().setFill(0); drum.getGasTank().setFill(0);
                var input = new ItemStack(ModItems.legacyItem(inputs[variant]).get()); input.setDamageValue(1);
                drum.getItems().setStackInSlot(0, input);
                long seed = firstZeroSeed(chances[variant]); var expected = net.minecraft.util.RandomSource.create(seed);
                check(expected.nextInt(chances[variant]) == 0, "deterministic source decay branch");
                long next = expected.nextLong(); level.random.setSeed(seed);
                StorageDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
                var result = drum.getItems().getStackInSlot(0);
                check(result.is(ModItems.legacyItem(outputs[variant]).get()) && result.getCount() == 1 && result.getDamageValue() == 1,
                        "actual source isotope output/count/meta:" + inputs[variant]);
                check(drum.getLiquidTank().getFill() == liquid[variant] && drum.getGasTank().getFill() == gas[variant],
                        "actual source per-waste liquid/gas yields:" + inputs[variant]);
                check(level.random.nextLong() == next, "decay consumes exactly its one source RNG draw:" + inputs[variant]);
            }
        } finally { for (int slot = 0; slot < 24; slot++) drum.getItems().setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); }
        helper.succeed();
    }

    private static long firstZeroSeed(int bound) {
        check(bound > 0, "source random chance is positive");
        for (long seed = 0; seed < 5000000L; seed++) if (net.minecraft.util.RandomSource.create(seed).nextInt(bound) == 0) return seed;
        throw new AssertionError("no deterministic zero seed for" + bound);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicNatural", timeoutTicks = 2000)
    public static void arcAndKeyForgeNaturalDiskReloadPreserveFractionPinsAndNameThenFinishOneOutput(GameTestHelper helper) {
        var level = helper.getLevel(); var anchor = helper.absolutePos(new BlockPos(165000, 200, 160000));
        var placement = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
        var chunk = new net.minecraft.world.level.ChunkPos(placement); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(placement);
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) for (int y = 0; y <= 6; y++)
            level.setBlock(placement.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(placement.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        player.setShiftKeyDown(false); player.setYRot(0); player.setXRot(0); player.setPos(Vec3.atCenterOf(placement));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModBlocks.MACHINE_ARC_FURNACE.get()));
        var use = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(placement.below()).add(0, 0.5D, 0), Direction.UP, placement.below(), false));
        check(player.getMainHandItem().useOn(use).consumesAction(), "actual arc structure placed for natural restore");
        var core = com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, placement); check(core != null, "placed arc has real core");
        var pos = core.pos(); var keyPos = placement.offset(5, 0, 5);
        level.setBlock(keyPos, ModBlocks.MACHINE_KEYFORGE.get().defaultBlockState(), Block.UPDATE_ALL);
        var old = (ArcFurnaceBlockEntity) level.getBlockEntity(pos); var oldKey = (KeyForgeBlockEntity) level.getBlockEntity(keyPos);
        for (int i = 0; i < 3; i++) old.getItems().setStackInSlot(i, new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get()));
        old.getItems().setStackInSlot(5, new ItemStack(Items.SAND)); old.setPower(1000000L);
        oldKey.setCustomName("Natural pins"); var template = new ItemStack(ModItems.KEY.get());
        com.hbm.ntm.item.KeyPinItem.setPins(template, 876); oldKey.getItems().setStackInSlot(0, template);
        oldKey.getItems().setStackInSlot(1, new ItemStack(ModItems.KEY.get()));
        int[] phase = {0}; float[] saved = {0F};
        helper.runAfterDelay(1900, () -> { if (phase[0] != 4) { level.setChunkForced(chunk.x, chunk.z, false); helper.fail("natural Arc/Key phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (old.saveWithoutMetadata().getFloat("progress") < 0.025F) return;
                    old.setPower(0L); saved[0] = old.saveWithoutMetadata().getFloat("progress");
                    level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1; return;
                }
                if (phase[0] == 1) {
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved() || !oldKey.isRemoved()) return;
                    level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phase[0] = 2; return;
                }
                if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    var fresh = (ArcFurnaceBlockEntity) level.getBlockEntity(pos); var freshKey = (KeyForgeBlockEntity) level.getBlockEntity(keyPos);
                    check(fresh != null && fresh != old && freshKey != null && freshKey != oldKey, "natural disk creates both fresh instances");
                    check(fresh.saveWithoutMetadata().getFloat("progress") == saved[0] && fresh.getPower() == 0L,
                            "actual zeroHE unload retains exact source fraction without continued stale work");
                    check(freshKey.getDisplayName().getString().equals("Natural pins")
                            && com.hbm.ntm.item.KeyPinItem.getPins(freshKey.getItems().getStackInSlot(1)) == 876,
                            "actual keyed state and named menu survive fresh disk restore");
                    fresh.setPower(1000000L); phase[0] = 3; return;
                }
                if (phase[0] == 3) {
                    var fresh = (ArcFurnaceBlockEntity) level.getBlockEntity(pos);
                    if (fresh.getItems().getStackInSlot(5).is(Items.SAND)) return;
                    check(!fresh.getItems().getStackInSlot(5).isEmpty() && old.saveWithoutMetadata().getFloat("progress") == saved[0],
                            "restored actual ticker completes once while retired source remains frozen");
                    for (int slot = 0; slot < fresh.getItems().getSlots(); slot++) fresh.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                    var freshKey = (KeyForgeBlockEntity) level.getBlockEntity(keyPos);
                    for (int slot = 0; slot < 3; slot++) freshKey.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                    level.removeBlock(pos, false); level.removeBlock(keyPos, false); level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 4;
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) { level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicMissile")
    public static void missileAssemblyConstructsExactPartsAndRejectsFiniteInvalidComponentStates(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(164600, 200, 160000));
        level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_MISSILE_ASSEMBLY.get().defaultBlockState(), Block.UPDATE_ALL);
        var machine = (MissileAssemblyBlockEntity) level.getBlockEntity(pos); var inventory = machine.getItems();
        try {
            var valid = List.of(missilePart("mp_c_3"), missilePart("mp_warhead_10_he"), missilePart("mp_fuselage_10_kerosene"),
                    missilePart("mp_stability_10_flat"), missilePart("mp_thruster_10_kerosene"));
            for (boolean fins : new boolean[]{false, true}) {
                for (int slot = 0; slot < 5; slot++) inventory.setStackInSlot(slot, slot == 3 && !fins ? ItemStack.EMPTY : valid.get(slot).copy());
                inventory.setStackInSlot(5, ItemStack.EMPTY);
                check(machine.canBuild(), "source valid parts allow assembly with optional fins=" + fins);
                var expected = machine.previewMissileStack(); machine.construct();
                check(ItemStack.matches(expected, inventory.getStackInSlot(5)), "constructed missile owns exact source part IDs/NBT");
                for (int slot = 0; slot < 5; slot++) check(inventory.getStackInSlot(slot).isEmpty(), "each complete source input stack consumed once");
                machine.construct(); check(ItemStack.matches(expected, inventory.getStackInSlot(5)), "second build cannot replace occupied output");
            }
            for (int invalidSlot = 0; invalidSlot < 6; invalidSlot++) {
                for (int slot = 0; slot < 5; slot++) inventory.setStackInSlot(slot, valid.get(slot).copy());
                inventory.setStackInSlot(5, ItemStack.EMPTY);
                inventory.setStackInSlot(invalidSlot, new ItemStack(Items.STONE));
                var before = machine.saveWithoutMetadata(); check(!machine.canBuild(), "wrong component/output occupancy rejects slot" + invalidSlot);
                machine.construct(); check(before.equals(machine.saveWithoutMetadata()), "failed assembly changes no input/output resource");
            }
            for (var incompatible : List.of(missilePart("mp_thruster_10_solid"), missilePart("mp_thruster_15_kerosene"))) {
                for (int slot = 0; slot < 5; slot++) inventory.setStackInSlot(slot, valid.get(slot).copy());
                inventory.setStackInSlot(5, ItemStack.EMPTY); inventory.setStackInSlot(4, incompatible);
                var before = machine.saveWithoutMetadata(); check(!machine.canBuild(), "source fuel or size mismatch rejects assembly");
                machine.construct(); check(before.equals(machine.saveWithoutMetadata()), "incompatible real parts preserve inventory");
            }
        } finally { for (int slot = 0; slot < 6; slot++) inventory.setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); }
        helper.succeed();
    }

    private static ItemStack missilePart(String name) {
        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, name));
        check(item instanceof com.hbm.ntm.item.missile.MissilePartItem, "actual registered source missile part:" + name);
        return new ItemStack(item);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicOverspeed")
    public static void sawmillActualOverspeedWarnsAtSixtyOneEjectsOneBladeAtThreeHundredOneAndRecovers(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(164500, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_SAWMILL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.below(), ModBlocks.HEATER_FIREBOX.get().defaultBlockState(), Block.UPDATE_ALL);
        var mill = (SawmillBlockEntity) level.getBlockEntity(pos);
        var heat = (FireboxHeaterBlockEntity) level.getBlockEntity(pos.below());
        var area = new net.minecraft.world.phys.AABB(pos).inflate(10);
        try {
            for (int tick = 1; tick <= 301; tick++) {
                var source = heat.saveWithoutMetadata(); source.putInt("heatEnergy", 4000); heat.load(source);
                SawmillBlockEntity.serverTick(level, pos, mill.getBlockState(), mill);
                var state = mill.saveWithoutMetadata();
                check(state.getInt("overspeed") == tick, "source continuous overspeed increments exactly once per actual heat pull");
                if (tick == 60) check(state.getInt("warnCooldown") == 0, "source warning waits past60");
                if (tick == 61) check(state.getInt("warnCooldown") == 100, "source warning starts cooldown at61");
                check(mill.hasBlade() == (tick <= 300), "source blade remains through300 and fails at301");
            }
            var blades = level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.SawbladeEntity.class, area);
            check(blades.size() == 1, "overspeed creates exactly one real blade entity");
            for (int tick = 0; tick < 3; tick++) SawmillBlockEntity.serverTick(level, pos, mill.getBlockState(), mill);
            check(level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.SawbladeEntity.class, area).size() == 1,
                    "missing blade never triggers duplicate projectile");
            check(mill.saveWithoutMetadata().getInt("overspeed") == 0 && mill.saveWithoutMetadata().getInt("warnCooldown") == 0,
                    "missing blade resets both source fault counters");
            check(mill.installBlade() && !mill.installBlade(), "replacement blade installs once");
            var cool = heat.saveWithoutMetadata(); cool.putInt("heatEnergy", 1000); heat.load(cool);
            SawmillBlockEntity.serverTick(level, pos, mill.getBlockState(), mill);
            check(mill.hasBlade() && mill.saveWithoutMetadata().getInt("overspeed") == 0, "safe source heat resumes without old overspeed");
        } finally {
            for (var blade : level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.SawbladeEntity.class, area)) blade.discard();
            level.removeBlock(pos, false); level.removeBlock(pos.below(), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCargo")
    public static void cargoElevatorCollisionFollowsPlatformAcrossCoreAndDummyCells(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var block = (com.hbm.ntm.block.CargoElevatorBlock) ModBlocks.CARGO_ELEVATOR.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.completeDirectMultiblockPlacement(level, pos, level.getBlockState(pos), null, ItemStack.EMPTY);
        var elevator = (CargoElevatorBlockEntity) level.getBlockEntity(pos);
        var cargo = new net.minecraft.world.entity.item.ItemEntity(level,
                pos.getX() + 0.5D, pos.getY() + 1D, pos.getZ() + 0.5D, new ItemStack(Items.DIAMOND));
        cargo.setNoGravity(true);
        try {
            check(com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, pos, elevator)
                    && com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, pos, elevator), "two source layers placed");
            level.addFreshEntity(cargo);
            elevator.toggleElevator();
            for (int tick = 1; tick <= 20; tick++) {
                CargoElevatorBlockEntity.serverTick(level, pos, elevator.getBlockState(), elevator);
                double top = pos.getY() + 1D + elevator.getExtension();
                for (double x : new double[] {-0.5D, 0.5D, 1.5D}) {
                    var probe = new net.minecraft.world.phys.AABB(pos.getX() + x - 0.05D, top - 0.1D,
                            pos.getZ() + 0.45D, pos.getX() + x + 0.05D, top - 0.01D, pos.getZ() + 0.55D);
                    check(!level.noCollision(cargo, probe), "world collision follows fractional platform at tick " + tick + " x=" + x);
                }
                check(Math.abs(cargo.getY() - top) < 1.0E-6D && cargo.onGround(), "actual cargo remains on rising platform");
            }
            var oldPlatform = new net.minecraft.world.phys.AABB(pos.getX() + 0.4D, pos.getY() + 0.8D,
                    pos.getZ() + 0.4D, pos.getX() + 0.6D, pos.getY() + 0.9D, pos.getZ() + 0.6D);
            check(level.noCollision(cargo, oldPlatform), "core must not retain a cached platform at the bottom");
            elevator.toggleElevator();
            for (int tick = 0; tick < 20; tick++) {
                CargoElevatorBlockEntity.serverTick(level, pos, elevator.getBlockState(), elevator);
                check(Math.abs(cargo.getY() - (pos.getY() + 1D + elevator.getExtension())) < 1.0E-6D,
                        "actual cargo remains on descending platform");
            }
            var obstruction = pos.above(3).east();
            level.setBlock(obstruction, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            check(!com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, pos, elevator) && elevator.getHeight() == 2,
                    "obstructed layer rejects atomically without changing height");
            level.removeBlock(obstruction, false);
            for (double x : new double[] {-0.9D, 1.9D}) for (double z : new double[] {-0.9D, 1.9D}) {
                var rail = new net.minecraft.world.phys.AABB(pos.getX() + x - 0.02D, pos.getY() + 1.4D,
                        pos.getZ() + z - 0.02D, pos.getX() + x + 0.02D, pos.getY() + 1.6D, pos.getZ() + z + 0.02D);
                check(!level.noCollision(cargo, rail), "all four source guide rails retain collision above platform");
            }
            for (int y = 0; y <= 2; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                var core = com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, pos.offset(x, y, z));
                check(core != null && core.pos().equals(pos), "complete base and both added layers retain ownership");
            }
        } finally {
            cargo.discard();
            level.removeBlock(pos, false);
        }
        for (int y = 0; y <= 2; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            check(level.getBlockState(pos.offset(x, y, z)).isAir(), "removing core clears every owned tower cell");
        }
        var ceiling = new BlockPos(pos.getX(), level.getMaxBuildHeight() - 1, pos.getZ());
        level.setBlock(ceiling, block.defaultBlockState(), Block.UPDATE_ALL);
        try {
            var top = (CargoElevatorBlockEntity) level.getBlockEntity(ceiling);
            check(!com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, ceiling, top) && top.getHeight() == 0,
                    "world ceiling rejects a layer without changing height");
        } finally {
            level.removeBlock(ceiling, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCargo")
    public static void cargoElevatorInitialSnapshotAndEndpointPacketsKeepMotionContinuous(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(164600, 200, 160000));
        var state = ModBlocks.CARGO_ELEVATOR.get().defaultBlockState();
        var source = new CargoElevatorBlockEntity(pos, state);
        var saved = source.saveWithoutMetadata(); saved.putInt("height", 2); saved.putDouble("extension", 1.5D);
        source.load(saved);
        for (boolean binary : new boolean[] {false, true}) {
            var receiver = new CargoElevatorBlockEntity(pos, state);
            var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                if (binary) { source.serializeLegacyBufPacket(packet); receiver.deserializeLegacyBufPacket(packet); }
                else receiver.handleUpdateTag(source.getUpdateTag());
                check(receiver.getExtension() == 1.5D && receiver.getPrevExtension() == 1.5D,
                        "first tracked snapshot starts at real platform position");
                var endpoint = source.getClientSyncTag(); endpoint.putDouble("extension", 0D);
                if (binary) {
                    var target = new CargoElevatorBlockEntity(pos, state); target.load(endpoint);
                    packet.clear(); target.serializeLegacyBufPacket(packet); receiver.deserializeLegacyBufPacket(packet);
                } else receiver.handleClientSyncTag(endpoint);
                check(receiver.getExtension() == 1.5D, "endpoint packet does not teleport platform before client tick");
                for (int tick = 0; tick < 3; tick++) {
                    double before = receiver.getExtension();
                    CargoElevatorBlockEntity.clientTick(helper.getLevel(), pos, state, receiver);
                    check(receiver.getPrevExtension() == before && receiver.getExtension() < before,
                            "endpoint tick retains previous position and final passenger displacement");
                }
                check(receiver.getExtension() == 0D, "endpoint converges exactly after three ticks");
            } finally { packet.release(); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicCargo")
    public static void cargoElevatorMergesDynamicTowersAndOnlyTogglesAtEndpoints(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(164550, 200, 160000));
        level.getChunkAt(pos); level.setBlock(pos, ModBlocks.CARGO_ELEVATOR.get().defaultBlockState(), Block.UPDATE_ALL);
        var lower = (CargoElevatorBlockEntity) level.getBlockEntity(pos);
        var cargo = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 1D, pos.getZ() + 0.5D, new ItemStack(Items.DIAMOND));
        cargo.setNoGravity(true);
        try {
            check(com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, pos, lower), "actual lower tower gains one3x3 layer");
            var upperPos = pos.above(2);
            level.setBlock(upperPos, ModBlocks.CARGO_ELEVATOR.get().defaultBlockState(), Block.UPDATE_ALL);
            var upper = (CargoElevatorBlockEntity) level.getBlockEntity(upperPos);
            check(com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, upperPos, upper)
                    && com.hbm.ntm.block.CargoElevatorBlock.addLayer(level, upperPos, upper), "upper tower gains two layers");
            var transferredCell = level.getBlockEntity(upperPos.above());
            CargoElevatorBlockEntity.serverTick(level, upperPos, upper.getBlockState(), upper);
            check(upper.isRemoved() && level.getBlockEntity(pos) == lower && lower.getHeight() == 4,
                    "source merge retires upper core and preserves lower with summedheight+1");
            check(level.getBlockEntity(upperPos.above()) == transferredCell, "merge transfers existing dummy without removing it");
            for (int y = 1; y <= 4; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                var core = com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, pos.offset(x, y, z));
                check(core != null && core.pos().equals(pos), "every merged layer belongs to original lower core");
            }
            level.addFreshEntity(cargo);
            lower.toggleElevator();
            for (int i = 0; i < 5; i++) CargoElevatorBlockEntity.serverTick(level, pos, lower.getBlockState(), lower);
            check(cargo.onGround() && Math.abs(cargo.getY() - (pos.getY() + 1D + lower.getExtension())) < 0.000001D
                    && cargo.getItem().getCount() == 1, "source moving collision platform lifts real cargo without changing its stack");
            double mid = lower.getExtension(); lower.toggleElevator();
            CargoElevatorBlockEntity.serverTick(level, pos, lower.getBlockState(), lower);
            check(lower.getExtension() > mid, "midstroke click preserves source extending direction");
            for (int i = 0; i < 50; i++) CargoElevatorBlockEntity.serverTick(level, pos, lower.getBlockState(), lower);
            check(lower.getExtension() == 4D, "source upper endpoint clamps height");
            lower.toggleElevator(); CargoElevatorBlockEntity.serverTick(level, pos, lower.getBlockState(), lower);
            check(lower.getExtension() < 4D, "upper endpoint toggle starts retract");
            var saved = lower.saveWithoutMetadata(); var fresh = new CargoElevatorBlockEntity(pos, lower.getBlockState()); fresh.load(saved);
            check(fresh.getHeight() == 4 && fresh.getExtension() == lower.getExtension(), "dynamic height and fractional extension restore exactly");
        } finally { cargo.discard(); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyHephaestusAnimation")
    public static void hephaestusClientRotorSurvivesNativeSyncAcrossTwoRevolutions(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(164900, 200, 160000));
        long oldTime = level.getGameTime();
        var clock = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var server = (HephaestusBlockEntity) level.getBlockEntity(pos);
        var client = new HephaestusBlockEntity(pos, state);
        client.setLevel(level);
        level.setBlock(pos.below(), ModBlocks.ORE_VOLCANO.get().defaultBlockState(), Block.UPDATE_ALL);
        try {
            // Exercise the real client ticker on a detached receiver; the dedicated-server
            // audio bridge is a no-op. Production server ticks generate each live snapshot.
            for (int tick = 0; tick < 1445; tick++) {
                clock.setGameTime(12000L + tick);
                server.getInputTank().setFill(24000);
                server.getOutputTank().setFill(0);
                HephaestusBlockEntity.serverTick(level, pos, state, server);
                check(server.getBufferedHeat() == 900 && server.getOutputTank().getFill() > 0,
                        "source fissure drives real oil conversion during animation regression");
                float before0 = client.getRotor(0F), beforeHalf = client.getRotor(0.5F), before1 = client.getRotor(1F);
                client.onDataPacket(null, server.getUpdatePacket());
                client.handleUpdateTag(server.getUpdateTag());
                var payload = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    server.serializeLegacyBufPacket(payload);
                    client.deserializeLegacyBufPacket(payload);
                    check(payload.readableBytes() == 0, "source tank/tank/heat binary snapshot is consumed exactly");
                } finally { payload.release(); }
                check(client.getRotor(0F) == before0 && client.getRotor(0.5F) == beforeHalf
                                && client.getRotor(1F) == before1,
                        "live block/chunk/binary snapshots must not reset client rotor at tick " + tick);
                check(client.getBufferedHeat() == 900
                                && client.getInputTank().getFill() == server.getInputTank().getFill()
                                && client.getOutputTank().getFill() == server.getOutputTank().getFill(),
                        "preserving local animation still delivers authoritative heat and converted fluid");
                HephaestusBlockEntity.clientTick(level, pos, state, client);
                float expected = ((tick + 1) % 720) * 0.5F;
                check(client.getRotor(1F) == expected && client.getRotor(0F) == expected - 0.5F
                                && client.getRotor(0.5F) == expected - 0.25F,
                        "source continuous half-degree motion and wrap interpolation at tick " + tick);
            }
            var legacyTag = server.getUpdateTag();
            legacyTag.putFloat("rot", 0F); legacyTag.putFloat("prevRot", 0F);
            float phase = client.getRotor(1F);
            client.handleClientSyncTag(legacyTag);
            check(client.getRotor(1F) == phase, "old server angle keys cannot overwrite local phase");
            var idle = server.getClientSyncTag(); idle.putInt("bufferedHeat", 0);
            client.handleUpdateTag(idle);
            for (int tick = 0; tick < 3; tick++) HephaestusBlockEntity.clientTick(level, pos, state, client);
            check(client.getRotor(0F) == phase && client.getRotor(1F) == phase && !client.isActive(),
                    "source stopped rotor holds phase and settles interpolation");
            client.handleUpdateTag(server.getUpdateTag());
            HephaestusBlockEntity.clientTick(level, pos, state, client);
            check(client.getRotor(0F) == phase && client.getRotor(1F) == phase + 0.5F,
                    "source reactivation resumes from held phase");
            var disk = client.saveWithoutMetadata();
            var restored = new HephaestusBlockEntity(pos, state); restored.load(disk);
            check(!disk.contains("rot") && !disk.contains("prevRot") && restored.getRotor(1F) == 0F,
                    "client phase is never persisted or restored from disk");
        } finally {
            level.removeBlock(pos, false); level.removeBlock(pos.below(), false); clock.setGameTime(oldTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyHephaestusSteam")
    public static void hephaestusWaterSteamThresholdAndTankLimitsMatchSource(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(164960, 200, 160000));
        long oldTime = level.getGameTime();
        var clock = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState(), Block.UPDATE_ALL);
        var machine = (HephaestusBlockEntity) level.getBlockEntity(pos);
        try {
            machine.getInputTank().setTankType(HbmFluids.WATER);
            for (int heat : new int[] {100, 195, 200, 300, 600, 900}) {
                // Recreate the source heat using only real vanilla lava blocks.
                for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
                    int index = (x + 7) * 15 + z + 7;
                    level.setBlock(pos.offset(x, -1, z), (index < heat / 5
                            ? net.minecraft.world.level.block.Blocks.LAVA
                            : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
                }
                machine.getInputTank().setFill(100);
                machine.getOutputTank().setFill(0);
                clock.setGameTime(20000L);
                HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
                int operations = heat / 200;
                check(machine.getBufferedHeat() == heat && machine.getInputTank().getFill() == 100 - operations
                                && machine.getOutputTank().getTankType() == HbmFluids.STEAM
                                && machine.getOutputTank().getFill() == operations * 100,
                        "source " + heat + " TU produces exact floor(heat/200)*100 steam without800TU efficiency gate");
            }
            machine.getInputTank().setFill(0); machine.getOutputTank().setFill(0);
            HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            check(machine.getOutputTank().getFill() == 0, "heat without water cannot produce steam");
            machine.getInputTank().setFill(100); machine.getOutputTank().setFill(23950);
            HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            check(machine.getInputTank().getFill() == 100 && machine.getOutputTank().getFill() == 23950,
                    "less than100mB output space blocks a complete source operation");
            // Exact user report: 5910 TU, full water and empty steam.
            for (int layer = 0; layer < 6; layer++) for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) {
                int index = layer * 225 + (x + 7) * 15 + z + 7;
                level.setBlock(pos.offset(x, -1 - layer, z), (index < 5910 / 5
                        ? net.minecraft.world.level.block.Blocks.LAVA
                        : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
            }
            machine.getInputTank().setFill(24000); machine.getOutputTank().setFill(0);
            for (int tick = 0; tick < 10; tick++) {
                clock.setGameTime(20020L + tick);
                HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            }
            machine.getInputTank().setFill(24000); machine.getOutputTank().setFill(0);
            HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            check(machine.getBufferedHeat() == 5910 && machine.getInputTank().getFill() == 23971
                            && machine.getOutputTank().getFill() == 2900,
                    "reported5910TU/fullwater produces2900steam and consumes29water per source tick");
        } finally {
            for (int layer = 0; layer < 6; layer++) for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
                level.removeBlock(pos.offset(x, -1 - layer, z), false);
            level.removeBlock(pos, false); clock.setGameTime(oldTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicHephaestus")
    public static void hephaestusUsesRawHeatingStepAfterEfficiencyEligibilityAndRescansRemovedHeat(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(164300, 200, 160000));
        long oldTime = level.getGameTime(); level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState(), Block.UPDATE_ALL);
        var machine = (HephaestusBlockEntity) level.getBlockEntity(pos);
        try {
            machine.getInputTank().setTankType(HbmFluids.WATER); machine.getInputTank().setFill(100);
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
                level.setBlock(pos.offset(x, -1, z), net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(12000L);
            HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            var step = HbmFluids.WATER.getTrait(com.hbm.ntm.fluid.trait.HeatableFluidTrait.class).getFirstStep();
            int operations = Math.min(100 / step.amountRequired(), 1125 / step.heatRequired());
            check(machine.getInputTank().getFill() == 100 - operations * step.amountRequired(),
                    "hephaestus uses source raw step requirement despite water exchanger efficiency0.25");
            check(machine.getOutputTank().getFill() == operations * step.amountProduced(), "source raw heat produces exact steam quota");
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
                level.setBlock(pos.offset(x, -1, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            for (int tick = 0; tick < 10; tick++) {
                ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(12010L + tick);
                HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            }
            int beforeInput = machine.getInputTank().getFill(), beforeOutput = machine.getOutputTank().getFill();
            HephaestusBlockEntity.serverTick(level, pos, machine.getBlockState(), machine);
            check(machine.getBufferedHeat() == 0 && machine.getInputTank().getFill() == beforeInput && machine.getOutputTank().getFill() == beforeOutput,
                    "next layer rescan removes lost heat and stops conversion without consuming either fluid: heat="
                            + machine.getBufferedHeat() + " input=" + machine.getInputTank().getFill() + "/" + beforeInput
                            + " output=" + machine.getOutputTank().getFill() + "/" + beforeOutput);
        } finally {
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
                level.setBlock(pos.offset(x, -1, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.removeBlock(pos, false); ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicDrill")
    public static void allThreeOilDrillsExtendTheirPipeThroughAirAndStopAtResistantBlocks(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        long oldTime = level.getGameTime();
        var splashes = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        var listener = collectSound(level, SoundEvents.GENERIC_SPLASH, splashes);
        MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            for (var block : List.of(ModBlocks.MACHINE_WELL.get(), ModBlocks.MACHINE_PUMPJACK.get(), ModBlocks.MACHINE_FRACKING_TOWER.get())) {
                var pos = helper.absolutePos(new BlockPos(164100 + index++ * 32, 200, 160000));
                level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var drill = (OilDrillBlockEntity) level.getBlockEntity(pos);
                try {
                    level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(pos.below(2), net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_ALL);
                    long cost = drill.getPowerReqEff(); drill.setPower(cost * 3);
                    ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(12000L);
                    OilDrillBlockEntity.serverTick(level, pos, drill.getBlockState(), drill);
                    check(level.getBlockState(pos.below()).is(ModBlocks.OIL_PIPE.get()), "source drill lays pipe through air for " + block);
                    check(drill.getPower() == cost * 2, "source air extension spends one working tick HE");
                    ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(24000L);
                    OilDrillBlockEntity.serverTick(level, pos, drill.getBlockState(), drill);
                    check(level.getBlockState(pos.below(2)).is(net.minecraft.world.level.block.Blocks.BEDROCK), "source resistance1000 gate stops next layer");
                    check(drill.getPower() == cost, "source blocked attempt still spends working tick HE");
                    check(splashes.isEmpty(), "pipe extension and resistant blocks do not play an extraction splash");
                } finally {
                    level.removeBlock(pos, false); level.removeBlock(pos.below(), false); level.removeBlock(pos.below(2), false);
                }
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicArc")
    public static void arcFurnaceKeepsSourceFloatWorkAndFreezesUnpoweredLidAndDelay(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(164000, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
        var furnace = (ArcFurnaceBlockEntity) level.getBlockEntity(pos);
        var items = furnace.getItems();
        var ioSignal = arcFurnaceSignalPos(furnace);
        level.setBlock(ioSignal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            for (int i = 0; i < 3; i++) items.setStackInSlot(i, new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get()));
            items.setStackInSlot(5, new ItemStack(Items.SAND));
            var initial = furnace.saveWithoutMetadata();
            initial.putFloat("progress", 0.25F);
            initial.putFloat("lid", 0.0F);
            furnace.load(initial);
            furnace.setPower(0L);
            ArcFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
            check(furnace.saveWithoutMetadata().getFloat("progress") == 0.25F && furnace.getLid() == 0.0F,
                    "zero power freezes closed lid and partial source work");
            float expected = 0.25F;
            for (int i = 0; i < 37; i++) {
                furnace.setPower(100000L);
                expected += 1.0F / 400;
                ArcFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
            }
            items.setStackInSlot(4, new ItemStack(ModItems.UPGRADE_SPEED_2.get()));
            furnace.setPower(100000L);
            expected += 1.0F / (400 / 5);
            ArcFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
            check(Float.floatToIntBits(furnace.saveWithoutMetadata().getFloat("progress")) == Float.floatToIntBits(expected),
                    "changing speed preserves source fraction and adds only the new tick fraction");
            var saved = furnace.saveWithoutMetadata();
            var restored = new ArcFurnaceBlockEntity(pos, furnace.getBlockState());
            restored.load(saved);
            check(Float.floatToIntBits(restored.saveWithoutMetadata().getFloat("progress")) == Float.floatToIntBits(expected),
                    "fresh serializer preserves exact fractional work with installed upgrade");
            var snapshotReceiver = new ArcFurnaceBlockEntity(pos, furnace.getBlockState());
            snapshotReceiver.handleClientSyncTag(furnace.getClientSyncTag());
            check(snapshotReceiver.getClientSyncTag().getFloat("progress") == expected,
                    "client snapshot receives normalized work without tick-counter rounding");
            saved.putFloat("lid", 0.3F); saved.putInt("delay", 17);
            furnace.load(saved); furnace.setPower(0L);
            ArcFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
            check(furnace.getDelay() == 17 && furnace.getLid() == 0.3F,
                    "zero power freezes reopening lid and post-process delay");
            furnace.setPower(1L);
            ArcFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
            check(furnace.getDelay() == 16 && furnace.getLid() > 0.3F,
                    "any positive power restores source delay/reopening branch even below processing cost");
            // A whole unupgraded cycle includes the source float accumulation boundary, not an assumed400 ticks.
            items.setStackInSlot(4, ItemStack.EMPTY);
            items.setStackInSlot(5, new ItemStack(Items.SAND));
            var reset = furnace.saveWithoutMetadata(); reset.putFloat("progress", 0F); reset.putFloat("lid", 0F); reset.putInt("delay", 0);
            furnace.load(reset);
            float work = 0F; int steps = 0;
            while (work < 1F) {
                work += 1F / 400; steps++;
                furnace.setPower(100000L);
                ArcFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                check(items.getStackInSlot(5).is(Items.SAND) == (work < 1F), "actual completion tick matches source float arithmetic");
            }
            check(steps <= 401 && furnace.getDelay() == 120 && furnace.saveWithoutMetadata().getFloat("progress") == 0F,
                    "source full cycle completes once and establishes source delay");
        } finally {
            level.removeBlock(ioSignal, false);
            for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLogicKeys")
    public static void keyForgePreservesSourceNameAndCopiesAndRandomizesOnlyTransferablePins(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(164020, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_KEYFORGE.get().defaultBlockState(), Block.UPDATE_ALL);
        var forge = (KeyForgeBlockEntity) level.getBlockEntity(pos); var items = forge.getItems();
        try {
            forge.setCustomName("Source forge");
            var source = new ItemStack(ModItems.KEY.get());
            com.hbm.ntm.item.KeyPinItem.setPins(source, 321);
            items.setStackInSlot(0, source);
            items.setStackInSlot(1, new ItemStack(ModItems.KEY.get()));
            items.setStackInSlot(2, new ItemStack(ModItems.KEY.get()));
            KeyForgeBlockEntity.serverTick(level, pos, forge.getBlockState(), forge);
            check(com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(1)) == 321, "source pins copied without consuming template");
            int random = com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(2));
            check(random >= 100 && random <= 999 && items.getStackInSlot(0).getCount() == 1, "randomized key uses exact source range");
            var saved = forge.saveWithoutMetadata();
            var restored = new KeyForgeBlockEntity(pos, forge.getBlockState()); restored.load(saved);
            check(restored.getDisplayName().getString().equals("Source forge") && restored.saveWithoutMetadata().getString("name").equals("Source forge"),
                    "source custom name reaches fresh restored menu title");
            var fake = new ItemStack(ModItems.KEY_FAKE.get()); com.hbm.ntm.item.KeyPinItem.setPins(fake, 456);
            items.setStackInSlot(1, fake.copy()); items.setStackInSlot(2, fake.copy());
            KeyForgeBlockEntity.serverTick(level, pos, forge.getBlockState(), forge);
            check(com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(1)) == 456 && com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(2)) == 456,
                    "non-transferable fake key pins survive both paths");
        } finally {
            for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyRustedCallbacks")
    public static void rustedLaunchPadOutputKeepsSourceCountedPickupAndSilentShift(GameTestHelper helper) {
        var level=helper.getLevel();var crafted=new java.util.concurrent.atomic.AtomicInteger();var player=new net.minecraftforge.common.util.FakePlayer(level,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"rusted_output_io")) {
            @Override @SuppressWarnings("rawtypes") public void awardStat(net.minecraft.stats.Stat stat,int amount){if(stat==net.minecraft.stats.Stats.ITEM_CRAFTED.get(Items.IRON_INGOT))crafted.addAndGet(amount);}
        };
        var pos=helper.absolutePos(new BlockPos(167300,200,160000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.LAUNCH_PAD_RUSTED.get().defaultBlockState(),Block.UPDATE_ALL);var machine=(RustedLaunchPadBlockEntity)level.getBlockEntity(pos);player.setPos(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5);var menu=machine.createMenu(0,player.getInventory(),player);
        try {
            machine.getItems().setStackInSlot(0,new ItemStack(Items.IRON_INGOT,4));check(!menu.getSlot(0).mayPlace(new ItemStack(Items.STONE)),"source released missile slot remains output-only");
            menu.clicked(0,1,net.minecraft.world.inventory.ClickType.PICKUP,player);equal(2,menu.getCarried().getCount(),"right click takes half released stack");equal(2,crafted.get(),"source SlotCraftingOutput counts actual half pickup");menu.setCarried(ItemStack.EMPTY);menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);equal(4,crafted.get(),"remaining pickup counts once");menu.setCarried(ItemStack.EMPTY);
            // ContainerLaunchPadRusted.transferStackInSlot never invokes
            // onPickupFromSlot/onSlotChange, so Shift has no crafting callback.
            machine.getItems().setStackInSlot(0,new ItemStack(Items.IRON_INGOT,3));menu.clicked(0,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,player);equal(4,crafted.get(),"source Shift changes inventory without another crafting callback");check(machine.getItems().getStackInSlot(0).isEmpty()&&player.getInventory().getItem(8).getCount()==3,"source reverse-hotbar Shift receives exact released output");
        }finally{menu.setCarried(ItemStack.EMPTY);for(int slot=0;slot<machine.getItems().getSlots();slot++)machine.getItems().setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyLauncherRetired")
    public static void satelliteDockAndLaunchPadItemViewsKeepSourceSlotsAndRetireTheirOriginalInventory(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.SAT_DOCK.get(),ModBlocks.LAUNCH_PAD.get(),ModBlocks.LAUNCH_PAD_LARGE.get())) {
            var pos=helper.absolutePos(new BlockPos(167000+index++*64,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);boolean dock=host instanceof SatelliteDockBlockEntity;var items=dock?((SatelliteDockBlockEntity)host).getItems():((LaunchPadBlockEntity)host).getItems();var views=new ArrayList<IItemHandler>();var offer=new ItemStack(ModItems.MISSILE_GENERIC.get());var product=new ItemStack(Items.DIAMOND,17);product.getOrCreateTag().putString("launch_io","exact");
            try {
                for(var face:Direction.values()) {
                    var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);equal(dock?15:1,view.getSlots(),"source dock cargo-only or pad missile-only slot count");
                    if(dock)for(int slot=0;slot<15;slot++){items.setStackInSlot(slot,product.copy());check(!view.isItemValid(slot,offer)&&view.insertItem(slot,offer.copy(),false).is(ModItems.MISSILE_GENERIC.get())&&ItemStack.matches(product.copyWithCount(1),view.extractItem(slot,1,false)),"every dock output preserves exact NBT and forbids insertion");}
                    else{items.setStackInSlot(0,ItemStack.EMPTY);check(view.isItemValid(0,offer)&&!view.isItemValid(0,new ItemStack(Items.STONE))&&view.insertItem(0,offer.copy(),false).isEmpty()&&view.extractItem(0,1,false).isEmpty(),"source pad accepts only launchable missile into slot0 without extraction");}
                }
                var snapshot=items.serializeNBT().copy();host.setRemoved();boolean bad=false;for(var view:views)for(int slot=0;slot<view.getSlots();slot++){bad|=view.isItemValid(slot,offer);bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),true));bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),false));bad|=!view.extractItem(slot,64,true).isEmpty();bad|=!view.extractItem(slot,64,false).isEmpty();}if(bad||!snapshot.equals(items.serializeNBT()))failures.add(block.toString());
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }check(failures.isEmpty(),"retired dock/pad source inventory cannot be modified: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgySubstationWorld", timeoutTicks = 300)
    public static void substationFourActualYawPlacementsKeepSourceAliasesAndBridgeItsExposedCablePorts(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        try {
            for(var facing:Direction.Plane.HORIZONTAL) {
                var clicked=helper.absolutePos(new BlockPos(166600+index++*64,200,160000));var pos=clicked.relative(facing,-1);for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
                level.setBlock(clicked.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);player.setPos(pos.getX()+8.5,pos.getY(),pos.getZ()+8.5);player.setYRot(facing.getOpposite().toYRot());player.setXRot(0);player.setShiftKeyDown(false);var stack=new ItemStack(ModBlocks.SUBSTATION.get());player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,stack);
                check(stack.useOn(new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked.below()).add(0,0.5,0),Direction.UP,clicked.below(),false))).consumesAction(),"actual source substation BlockItem places");
                var station=(SubstationBlockEntity)level.getBlockEntity(pos);check(station!=null&&station.getBlockState().getValue(HorizontalMachineBlock.FACING)==facing,"source substation actual core is clicked minus facing offset1");var layout=((com.hbm.ntm.multiblock.MultiblockCoreBlock)station.getBlockState().getBlock()).getMultiblockLayout(station.getBlockState(),level,pos);var cables=new ArrayList<BlockPos>();
                try {
                    check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"source substation real full structure");HbmLegacyWireNodeBlockEntity.serverTick(level,pos,station.getBlockState(),station);var node=station.getEnergyNode();equal(5,node.getPositions().size(),"source node occupies core and four corner aliases");equal(9,node.getConnectionPoints().size(),"source node declares center plus eight fixed local endpoints");equal(4,station.getWireMountPoints().size(),"source four wire mounts");check(station.getMaxWireLength()==20&&station.getWireConnectionPoint().equals(new Vec3(pos.getX()+0.5,pos.getY()+5.25,pos.getZ()+0.5)),"source wire range and mount height");
                    for(var offset:List.of(new BlockPos(1,0,1),new BlockPos(1,0,-1),new BlockPos(-1,0,1),new BlockPos(-1,0,-1)))check(com.hbm.ntm.energy.HbmEnergyNodespace.getNode(level,pos.offset(offset))==node,"each source conductor corner aliases same node");
                    for(var port:node.getConnectionPoints())if(port.direction()!=null&&level.isEmptyBlock(port.pos())){level.setBlock(port.pos(),ModBlocks.RED_CABLE.get().defaultBlockState(),Block.UPDATE_ALL);((RedCableBlockEntity)level.getBlockEntity(port.pos())).refreshEnergyNode();cables.add(port.pos());}
                    equal(4,cables.size(),"source rotated 3x5 footprint leaves four of eight declared side contacts physically exposed");com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);
                    for(int port=0;port<cables.size();port++) {
                        var input=com.hbm.ntm.energy.HbmEnergyNodespace.getNode(level,cables.get(port));var output=com.hbm.ntm.energy.HbmEnergyNodespace.getNode(level,cables.get((port+1)%cables.size()));check(input.getPowerNet()==node.getPowerNet()&&output.getPowerNet()==node.getPowerNet(),"actual two outer cables bridge through source corner-node aliases");
                        var source=new com.hbm.ntm.energy.HbmEnergyStorage(7);source.setPower(7);var sink=new com.hbm.ntm.energy.HbmEnergyStorage(7);var net=input.getPowerNet();net.addProvider(source);net.addReceiver(sink);equal(7,net.update(),"each exposed cable port transfers actual exact7 HE through substation");equal(0,source.getPower(),"source exact HE debit");equal(7,sink.getPower(),"source exact HE sink credit");net.removeProvider(source);net.removeReceiver(sink);
                    }
                    for(var offset:layout.checkOffsets()){var host=level.getBlockEntity(pos.offset(offset));if(host==null)continue;check(!(host instanceof net.minecraft.world.MenuProvider),"substation no inventory menu");for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source passive conductor adds no item/fluid/Forge storage port");}
                }finally{for(var cable:cables)level.removeBlock(cable,false);level.removeBlock(pos,false);level.removeBlock(clicked.below(),false);}
            }
        }finally{player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);player.setShiftKeyDown(false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgySocketRetired")
    public static void batterySocketCachedCoreAndProxyItemsRejectRetiredHost(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(166000,200,160000));level.getChunkAt(pos);var block=(com.hbm.ntm.block.MachineBatterySocketBlock)ModBlocks.MACHINE_BATTERY_SOCKET.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);block.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var socket=(MachineBatterySocketBlockEntity)level.getBlockEntity(pos);var battery=new ItemStack(ModItems.BATTERY_REDSTONE.get());var charge=(com.hbm.ntm.energy.HbmChargeableItem)battery.getItem();charge.setCharge(battery,charge.getMaxCharge(battery));socket.getItems().setStackInSlot(0,battery.copy());var views=new ArrayList<IItemHandler>();
        try{for(var face:Direction.values()){views.add(socket.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new));for(var offset:com.hbm.ntm.block.MachineBatterySocketBlock.socketProxyOffsets(state.getValue(HorizontalMachineBlock.FACING)))views.add(level.getBlockEntity(pos.offset(offset)).getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new));}
            var snapshot=socket.getItems().serializeNBT().copy();socket.setRemoved();for(var view:views)check(!view.isItemValid(0,battery)&&view.insertItem(0,battery.copy(),false).is(ModItems.BATTERY_REDSTONE.get())&&view.extractItem(0,1,true).isEmpty()&&view.extractItem(0,1,false).isEmpty(),"retired socket cannot alter battery through retained core/proxy view");check(snapshot.equals(socket.getItems().serializeNBT()),"retired socket battery/NBT unchanged");}
        finally{socket.getItems().setStackInSlot(0,ItemStack.EMPTY);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyProxyRetired")
    public static void retiredDummyCachedItemEnergyAndFluidViewsCannotReachStillLiveCores(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.MACHINE_BATTERY_SOCKET.get(),ModBlocks.MACHINE_HEPHAESTUS.get())) {
            var pos=helper.absolutePos(new BlockPos(166100+index++*64,200,160000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var place=(com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block;place.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var core=level.getBlockEntity(pos);var layout=((com.hbm.ntm.multiblock.MultiblockCoreBlock)block).getMultiblockLayout(state,level,pos);var targets=new ArrayList<MultiblockDummyBlockEntity>();
            for(var offset:layout.checkOffsets())if(level.getBlockEntity(pos.offset(offset)) instanceof MultiblockDummyBlockEntity dummy&&dummy.getProxyMode().isProxy())targets.add(dummy);
            try {
                check(!targets.isEmpty(),"actual source resource proxies exist");
                for(var dummy:targets) {
                    if(core instanceof MachineBatterySocketBlockEntity socket) {
                        var battery=new ItemStack(ModItems.BATTERY_REDSTONE.get());var charge=(com.hbm.ntm.energy.HbmChargeableItem)battery.getItem();charge.setCharge(battery,charge.getMaxCharge(battery));socket.getItems().setStackInSlot(0,battery);var view=dummy.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);check(view.extractItem(0,1,true).getCount()==1,"live source proxy can extract full battery");var energy=dummy.getCapability(ForgeCapabilities.ENERGY,Direction.NORTH).orElseThrow(AssertionError::new);charge.setCharge(battery,0);check(energy.receiveEnergy(7,true)==7,"live source proxy receives energy into same battery");dummy.setRemoved();boolean bad=view.isItemValid(0,battery)||energy.receiveEnergy(7,false)!=0||charge.getCharge(battery)!=0;charge.setCharge(battery,charge.getMaxCharge(battery));bad|=!view.extractItem(0,1,false).isEmpty();if(bad)failures.add("socket "+dummy.getBlockPos());
                        dummy.clearRemoved();socket.getItems().setStackInSlot(0,battery);charge.setCharge(battery,charge.getMaxCharge(battery));var fresh=dummy.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);check(fresh.extractItem(0,1,true).getCount()==1&&view.extractItem(0,1,false).isEmpty(),"fresh proxy session works while original item view stays retired");var originalMode=dummy.getProxyMode();dummy.configure(pos,com.hbm.ntm.multiblock.LegacyProxyMode.none(),false);check(fresh.extractItem(0,1,false).isEmpty(),"reconfiguration immediately retires previously live view");dummy.configure(pos,originalMode,true);check(dummy.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new).extractItem(0,1,true).getCount()==1&&fresh.extractItem(0,1,false).isEmpty(),"restoring source mode grants a new session without reviving an old one");
                    }else {
                        var machine=(HephaestusBlockEntity)core;machine.getInputTank().setFill(0);machine.getOutputTank().setFill(17);var view=dummy.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);var oil=HbmFluidForgeMappings.toForge(HbmFluids.OIL,7);check(view.fill(oil,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)==7,"live source proxy can fill input");dummy.setRemoved();if(view.fill(oil,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)!=0||!view.drain(7,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty()||machine.getInputTank().getFill()!=0||machine.getOutputTank().getFill()!=17)failures.add("fluid "+dummy.getBlockPos());
                        dummy.clearRemoved();machine.getInputTank().setFill(0);machine.getOutputTank().setFill(17);check(dummy.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new).fill(oil,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)==7&&view.fill(oil,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)==0,"fresh fluid proxy session works without reviving original cached view");
                    }
                    check(!core.isRemoved()&&level.getBlockEntity(pos)==core,"only dummy retired; original core still alive");
                }
            }finally{if(core instanceof MachineBatterySocketBlockEntity m)m.getItems().setStackInSlot(0,ItemStack.EMPTY);else{((HephaestusBlockEntity)core).getInputTank().setFill(0);((HephaestusBlockEntity)core).getOutputTank().setFill(0);}level.removeBlock(pos,false);}
        }check(failures.isEmpty(),"retired proxy references preserve live core resources: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyRebarReplace", timeoutTicks = 300)
    public static void rebarTopConcretePipeReplacementsRestoreExactLowestLayerRate(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var side:List.of(Direction.UP)) {
            var pos = helper.absolutePos(new BlockPos(165500 + index++ * 48, 200, 160000));
            // Alternate between a scheduled subscription retry and an ordinary tick.
            // Keep both cases off the separate 40-tick node refresh boundary.
            int phase = index % 2 == 0 ? 20 : 1;
            pos = pos.east(Math.floorMod(phase - level.getGameTime() - pos.hashCode(), 40));
            var pipePos = pos.relative(side);
            level.getChunkAt(pos);
            level.getChunkAt(pipePos);
            level.setBlock(pos, ModBlocks.legacyBlock("rebar").get().defaultBlockState(), Block.UPDATE_ALL);
            var rebar = (RebarBlockEntity) level.getBlockEntity(pos);
            try {
                HbmFluidNet previous=null;HbmFluidTank previousTank=null;TrackedFluidSource previousSource=null;
                for(int pass=0;pass<3;pass++) {
                    if(pass>0){previousSource.loaded=false;level.removeBlock(pipePos,false);}
                    level.setBlock(pipePos,ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(),Block.UPDATE_ALL);var pipe=(FluidPipeBlockEntity)level.getBlockEntity(pipePos);pipe.setFluidType(HbmFluids.CONCRETE);pipe.refreshFluidNode();
                    RebarBlockEntity.serverTick(level,pos,rebar.getBlockState(),rebar);com.hbm.ntm.uninos.networkproviders.RebarNodespace.tick(level);HbmFluidNodespace.tick(level);
                    var source=new HbmFluidTank(HbmFluids.CONCRETE,100);source.setFill(100);var provider=new TrackedFluidSource(source);check(HbmFluidUtil.subscribeProviderToNetwork(level,pipePos,side.getOpposite(),HbmFluids.CONCRETE,provider),"replacement native concrete source subscribes");
                    var network = pipe.getFluidNet();
                    check(network != null && network != previous, "replacement owns a fresh network");
                    check(network.isSubscribed(rebar), "missing concrete receiver on " + side + " pass " + pass);
                    equal(50, network.update(), "every reconnected source obeys old single-lowest cap50");
                    equal((pass + 1) * 50, rebar.getProgress(), "same rebar preserves previous credited fluid across replacement");
                    equal(50, source.getFill(), "only exact accepted fluid leaves new source");
                    if (previousTank != null) equal(50, previousTank.getFill(), "retired source is not silently replayed");
                    previous = network;
                    previousTank = source;
                    previousSource = provider;
                }
            }finally{level.removeBlock(pipePos,false);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    private static final class TrackedFluidSource implements HbmStandardFluidSender,com.hbm.ntm.api.tile.LoadedTile {
        private final HbmFluidTank tank;private boolean loaded=true;
        private TrackedFluidSource(HbmFluidTank tank){this.tank=tank;}
        @Override public boolean isLoaded(){return loaded;}
        @Override public List<HbmFluidTank> getAllTanks(){return List.of(tank);}
        @Override public List<HbmFluidTank> getSendingTanks(){return List.of(tank);}
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgySupportRetired", timeoutTicks = 300)
    public static void productionSupportCachedItemViewsCannotMutateRetiredStorageOrTransportInventories(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failed=new ArrayList<String>();
        var blocks=List.of(ModBlocks.CRATE_IRON.get(),ModBlocks.CRATE_STEEL.get(),ModBlocks.CRATE_DESH.get(),ModBlocks.CRATE_TUNGSTEN.get(),ModBlocks.SAFE.get(),ModBlocks.MACHINE_ASHPIT.get(),ModBlocks.MACHINE_WASTE_DRUM.get(),ModBlocks.MACHINE_STORAGE_DRUM.get(),ModBlocks.CRANE_EXTRACTOR.get(),ModBlocks.CRANE_INSERTER.get(),ModBlocks.CRANE_GRABBER.get(),ModBlocks.CRANE_ROUTER.get(),ModBlocks.CRANE_BOXER.get(),ModBlocks.CRANE_UNBOXER.get(),ModBlocks.CRANE_PARTITIONER.get());
        for(var block:blocks) {
            var pos=helper.absolutePos(new BlockPos(164000+index++*48,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);var views=new ArrayList<IItemHandler>();
            var raw=host instanceof StorageCrateBlockEntity m?m.getItems():host instanceof AshpitBlockEntity m?m.getItems():host instanceof WasteDrumBlockEntity m?m.getItems():host instanceof StorageDrumBlockEntity m?m.getItems():host instanceof CraneLogisticsBlockEntity m?m.getItems():null;
            var product=host instanceof StorageDrumBlockEntity?new ItemStack(ModItems.legacyItem("nuclear_waste_long_depleted").get()):new ItemStack(Items.DIAMOND);product.getOrCreateTag().putString("support_io","retired");
            try {
                check(raw!=null,"source support inventory present: "+block);
                for(int slot=0;slot<raw.getSlots();slot++)raw.setStackInSlot(slot,product.copy());
                for(var face:Direction.values()) {var option=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face);if(option.isPresent())views.add(option.orElseThrow(AssertionError::new));}
                var snapshot=raw.serializeNBT().copy();host.setRemoved();boolean bad=false;
                var offer=host instanceof StorageDrumBlockEntity?new ItemStack(ModItems.legacyItem("nuclear_waste_long").get()):host instanceof WasteDrumBlockEntity?com.hbm.ntm.recipe.FuelPoolRecipes.displayRecipes(level).get(0).input().copy():new ItemStack(Items.IRON_INGOT);
                for(var view:views)for(int slot=0;slot<view.getSlots();slot++){bad|=view.isItemValid(slot,offer);bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),true));bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),false));bad|=!view.extractItem(slot,64,true).isEmpty();bad|=!view.extractItem(slot,64,false).isEmpty();}
                if(bad||!snapshot.equals(raw.serializeNBT()))failed.add(block.toString());
            }finally{if(raw!=null)for(int slot=0;slot<raw.getSlots();slot++)raw.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }check(failed.isEmpty(),"retired support inventory conservation: "+failed);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyNonInventorySupport")
    public static void supplyCratesAndCargoElevatorKeepSourceNoResourcePortContract(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.CRATE_SUPPLY.get(),ModBlocks.CARGO_ELEVATOR.get())) {
            var pos=helper.absolutePos(new BlockPos(165000+index++*48,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            try{check(host!=null&&!(host instanceof net.minecraft.world.MenuProvider),"source support has no machine menu");for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source non-inventory support has no resource port on any side");}
            finally{level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyHephaestusPorts", timeoutTicks = 300)
    public static void hephaestusAllEightRealFluidNetworksTransferBothDirectionsAndRetireCachedViews(GameTestHelper helper) {
        var level=helper.getLevel();int delay=20-(int)(level.getGameTime()%20L);
        helper.startSequence().thenIdle(delay).thenExecute(()->{
            int index=0;
            for(var facing:Direction.Plane.HORIZONTAL) {
                var pos=helper.absolutePos(new BlockPos(163000+index++*64,200,160000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,facing),Block.UPDATE_ALL);
                var machine=(HephaestusBlockEntity)level.getBlockEntity(pos);var ports=new ArrayList<HbmFluidUtil.FluidPort>();ports.addAll(HbmFluidPortLayouts.cardinal(2,0));ports.addAll(HbmFluidPortLayouts.cardinal(2,11));
                try {
                    for(var port:ports)for(boolean output:List.of(false,true)) {
                        var type=output?HbmFluids.HOTOIL:HbmFluids.OIL;var pipePos=port.connectorPos(pos);level.getChunkAt(pipePos);level.setBlock(pipePos,ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(),Block.UPDATE_ALL);var pipe=(FluidPipeBlockEntity)level.getBlockEntity(pipePos);pipe.setFluidType(type);pipe.refreshFluidNode();HbmFluidNodespace.tick(level);
                        machine.getInputTank().setFill(0);machine.getOutputTank().setFill(output?7:0);HephaestusBlockEntity.serverTick(level,pos,machine.getBlockState(),machine);
                        var otherTank=new HbmFluidTank(type,7);otherTank.setFill(output?0:7);var other=new TestFluidTanks(otherTank);
                        boolean subscribed=output?HbmFluidUtil.subscribeReceiverToNetwork(level,pipePos,port.connectorSide(),type,other):HbmFluidUtil.subscribeProviderToNetwork(level,pipePos,port.connectorSide(),type,other);check(subscribed,"actual source remote port accepts network peer");
                        check(pipe.getFluidNet()!=null&&pipe.getFluidNet().update()>0,"every ring endpoint transfers through actual FluidNet");
                        equal(output?7:0,otherTank.getFill(),"remote peer exact seven fluid conservation");equal(output?0:7,output?machine.getOutputTank().getFill():machine.getInputTank().getFill(),"actual machine remote tank exact credit/debit");
                        check(HbmFluidNodespace.getNode(level,pos,type)==null,"source never creates ordinary core node");level.removeBlock(pipePos,false);
                    }
                    var cached=machine.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);machine.getInputTank().setFill(11);machine.getOutputTank().setFill(17);
                    for(var face:Direction.values())check(!machine.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!machine.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source Hephaestus has no item/HE port");machine.setRemoved();
                    check(cached.fill(HbmFluidForgeMappings.toForge(HbmFluids.OIL,9),net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)==0&&cached.drain(9,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty()&&machine.getInputTank().getFill()==11&&machine.getOutputTank().getFill()==17,"retired forge view cannot credit/debit tanks");
                }finally{for(var port:ports)level.removeBlock(port.connectorPos(pos),false);machine.getInputTank().setFill(0);machine.getOutputTank().setFill(0);level.removeBlock(pos,false);}
            }
        }).thenSucceed();
    }

    private record TestFluidTanks(HbmFluidTank tank) implements HbmStandardFluidTransceiver {
        @Override public List<HbmFluidTank> getAllTanks(){return List.of(tank);}
        @Override public List<HbmFluidTank> getSendingTanks(){return List.of(tank);}
        @Override public List<HbmFluidTank> getReceivingTanks(){return List.of(tank);}
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyExcavatorEjection")
    public static void excavatorActuallyPushesBufferAtTwentiethTickAndKeepsPartialChestRemainder(GameTestHelper helper) {
        var level=helper.getLevel();int delay=20-(int)(level.getGameTime()%20L);
        helper.startSequence().thenIdle(delay).thenExecute(()->{
            int index=0;
            for(var facing:Direction.Plane.HORIZONTAL) {
                var pos=helper.absolutePos(new BlockPos(162600+index++*64,200,160000));level.getChunkAt(pos);var out=pos.relative(facing,4).below(3);level.getChunkAt(out);
                level.setBlock(pos,ModBlocks.MACHINE_EXCAVATOR.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,facing),Block.UPDATE_ALL);
                level.setBlock(out,net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(),Block.UPDATE_ALL);
                var machine=(ExcavatorBlockEntity)level.getBlockEntity(pos);var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(out);var items=machine.getItems();
                var product=new ItemStack(Items.DIAMOND,17);product.getOrCreateTag().putString("excavator_io","source");
                try {
                    for(int slot=0;slot<chest.getContainerSize();slot++)chest.setItem(slot,new ItemStack(Items.STONE,64));chest.setItem(0,product.copyWithCount(61));items.setStackInSlot(5,product.copy());
                    ExcavatorBlockEntity.serverTick(level,pos,machine.getBlockState(),machine);
                    equal(64,chest.getItem(0).getCount(),"source real output chest accepts only its remaining capacity");
                    equal(14,java.util.stream.IntStream.rangeClosed(5,13).mapToObj(items::getStackInSlot).filter(stack->ItemStack.isSameItemSameTags(stack,product)).mapToInt(ItemStack::getCount).sum(),"source exact remainder stays in internal buffer");
                    ExcavatorBlockEntity.serverTick(level,pos,machine.getBlockState(),machine);equal(14,items.getStackInSlot(5).getCount(),"full neighbor cannot debit buffer twice");
                    chest.setItem(0,ItemStack.EMPTY);ExcavatorBlockEntity.serverTick(level,pos,machine.getBlockState(),machine);check(ItemStack.matches(product.copyWithCount(14),chest.getItem(0))&&items.getStackInSlot(5).isEmpty(),"source later free chest receives exact tagged remainder");
                }finally{chest.clearContent();for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(out,false);level.removeBlock(pos,false);}
            }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyMiningCollection")
    public static void miningLaserActuallyCollectsBrokenBlockAndNearbyDropsIntoProtectedOutputSlots(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(162000,200,160000));level.getChunkAt(pos);
        level.setBlock(pos,ModBlocks.MACHINE_MINING_LASER.get().defaultBlockState(),Block.UPDATE_ALL);
        var laser=(MiningLaserBlockEntity)level.getBlockEntity(pos);var items=laser.getItems();var target=pos.below(2);
        var diamonds=new ItemStack(Items.DIAMOND,5);diamonds.getOrCreateTag().putString("mining_io","exact");
        try {
            for(int slot=9;slot<=29;slot++)items.setStackInSlot(slot,new ItemStack(Items.STONE,64));
            items.setStackInSlot(9,diamonds.copyWithCount(63));items.setStackInSlot(10,ItemStack.EMPTY);items.setStackInSlot(11,ItemStack.EMPTY);
            level.setBlock(target,net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(),Block.UPDATE_ALL);
            var entity=new net.minecraft.world.entity.item.ItemEntity(level,target.getX()+0.5,target.getY()+0.5,target.getZ()+0.5,diamonds.copy());level.addFreshEntity(entity);
            var state=laser.saveWithoutMetadata();state.putBoolean("isOn",true);state.putDouble("breakProgress",1.0);laser.load(state);laser.setPower(20000);
            MiningLaserBlockEntity.serverTick(level,pos,laser.getBlockState(),laser);
            check(level.getBlockState(target).isAir(),"source laser really breaks the target block");
            equal(68,java.util.stream.IntStream.rangeClosed(9,29).mapToObj(items::getStackInSlot).filter(stack->ItemStack.isSameItemSameTags(stack,diamonds)).mapToInt(ItemStack::getCount).sum(),"internal source drop insertion stacks63+5 across protected output slots");
            equal(1,java.util.stream.IntStream.rangeClosed(9,29).mapToObj(items::getStackInSlot).filter(stack->stack.is(Items.OAK_LOG)).mapToInt(ItemStack::getCount).sum(),"normal datapack block drop reaches output inventory");
            check(!entity.isAlive(),"collected item entity is consumed once");
            for(var face:Direction.values())check(laser.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new).insertItem(0,new ItemStack(Items.DIAMOND),false).is(Items.DIAMOND),"internal collection keeps external output insertion forbidden");
        }finally{for(var entity:level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(target).inflate(4)))entity.discard();for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(target,false);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyMiningRetired")
    public static void miningItemViewsRespectSourceSlotMapsAndPreserveRetiredInventories(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_MINING_LASER.get(),ModBlocks.MACHINE_ORE_SLOPPER.get(),ModBlocks.MACHINE_EXCAVATOR.get(),ModBlocks.MACHINE_WELL.get(),ModBlocks.MACHINE_PUMPJACK.get(),ModBlocks.MACHINE_FRACKING_TOWER.get())) {
            var pos=helper.absolutePos(new BlockPos(162100+index++*48,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);var items=host instanceof MiningLaserBlockEntity m?m.getItems():host instanceof OreSlopperBlockEntity m?m.getItems():host instanceof ExcavatorBlockEntity m?m.getItems():((OilDrillBlockEntity)host).getItems();
            int visible=host instanceof MiningLaserBlockEntity?21:host instanceof OreSlopperBlockEntity?7:0;int output=host instanceof MiningLaserBlockEntity?9:3;
            var views=new ArrayList<IItemHandler>();var input=new ItemStack(ModItems.BEDROCK_ORE_BASE.get());var product=new ItemStack(Items.DIAMOND,17);product.getOrCreateTag().putString("mining_io","retired");
            try {
                for(var face:Direction.values()) {
                    var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);equal(visible,view.getSlots(),"source external slot count");
                    if(visible==0){check(!view.isItemValid(0,input)&&view.getSlotLimit(0)==0&&view.extractItem(0,1,false).isEmpty(),"source empty sided inventory has no valid hidden slot");continue;}
                    for(int slot=0;slot<visible;slot++) {
                        if(host instanceof OreSlopperBlockEntity&&slot==0){items.setStackInSlot(2,ItemStack.EMPTY);check(view.isItemValid(slot,input)&&!view.isItemValid(slot,new ItemStack(Items.STONE))&&view.insertItem(slot,input.copy(),false).isEmpty()&&view.extractItem(slot,1,false).isEmpty(),"source bedrock input insert only");}
                        else{int mapped=output+slot-(host instanceof OreSlopperBlockEntity?1:0);items.setStackInSlot(mapped,product.copy());check(!view.isItemValid(slot,input)&&view.insertItem(slot,input.copy(),false).is(ModItems.BEDROCK_ORE_BASE.get())&&ItemStack.matches(product.copyWithCount(1),view.extractItem(slot,1,false)),"every output slot extracts exact tagged product only");}
                    }
                }
                var snapshot=items.serializeNBT().copy();host.setRemoved();
                for(var view:views)for(int slot=0;slot<Math.max(1,visible);slot++)check(!view.isItemValid(slot,input)&&view.insertItem(slot,input.copy(),false).is(ModItems.BEDROCK_ORE_BASE.get())&&view.extractItem(slot,64,true).isEmpty()&&view.extractItem(slot,64,false).isEmpty(),"retired view rejects all operations");
                check(snapshot.equals(items.serializeNBT()),"all retired source inventories remain exact");
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFunnelKeyIo")
    public static void funnelAndKeyForgeKeepProtectedOutputOnlyFacesAndRetiredItemAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_FUNNEL.get(),ModBlocks.MACHINE_KEYFORGE.get())) {
            var pos=helper.absolutePos(new BlockPos(161800+index++*48,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);boolean funnel=host instanceof FunnelBlockEntity;
            var items=funnel?((FunnelBlockEntity)host).getItems():((KeyForgeBlockEntity)host).getItems();
            var views=new ArrayList<IItemHandler>();var offer=new ItemStack(Items.IRON_INGOT);var product=new ItemStack(Items.DIAMOND,17);
            product.getOrCreateTag().putString("output_policy","protected");
            try {
                for(var face:Direction.values()) {
                    check(!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"no invented HE/fluid role");
                    var option=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face);
                    if(!funnel&&face==Direction.UP){check(!option.isPresent(),"protected template top is not an automation output");continue;}
                    var view=option.orElseThrow(AssertionError::new);views.add(view);
                    equal(funnel?9:1,view.getSlots(),"protected side maps correct number of source slots");
                    int target=funnel?(face==Direction.DOWN?9:0):(face==Direction.DOWN?1:2);
                    if(funnel&&face!=Direction.DOWN) {
                        items.setStackInSlot(target,ItemStack.EMPTY);
                        check(view.insertItem(0,offer.copy(),false).isEmpty()&&items.getStackInSlot(target).is(Items.IRON_INGOT),"funnel real input enters matching input grid");
                        check(view.extractItem(0,1,false).isEmpty(),"protected funnel input cannot be extracted");
                    }else {
                        items.setStackInSlot(target,product.copy());
                        check(ItemStack.matches(offer,view.insertItem(0,offer.copy(),false)),"output-only view rejects insertion");
                        check(ItemStack.matches(product.copyWithCount(1),view.extractItem(0,1,false))&&items.getStackInSlot(target).getCount()==16,"protected product exact extraction");
                    }
                }
                if(!funnel) {
                    var source=new ItemStack(ModItems.KEY.get());com.hbm.ntm.item.KeyPinItem.setPins(source,567);
                    items.setStackInSlot(0,source);items.setStackInSlot(1,new ItemStack(ModItems.KEY.get()));items.setStackInSlot(2,new ItemStack(ModItems.KEY.get()));
                    KeyForgeBlockEntity.serverTick(level,pos,host.getBlockState(),(KeyForgeBlockEntity)host);
                    check(com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(0))==567&&com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(1))==567,"key copying preserves source and copies pins exactly");
                    int pins=com.hbm.ntm.item.KeyPinItem.getPins(items.getStackInSlot(2));check(pins>=100&&pins<=999,"source random pins range");
                }
                var snapshot=items.serializeNBT().copy();host.setRemoved();
                for(var view:views)for(int slot=0;slot<view.getSlots();slot++) {
                    check(!view.isItemValid(slot,offer),"retired view cannot advertise input");
                    check(ItemStack.matches(offer,view.insertItem(slot,offer.copy(),false)),"retired view returns exact offer");
                    check(view.extractItem(slot,64,true).isEmpty()&&view.extractItem(slot,64,false).isEmpty(),"retired product cannot be extracted");
                }
                check(snapshot.equals(items.serializeNBT()),"retired inventory snapshot remains unchanged");
            }finally{for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgySawmillRetained")
    public static void sawmillRetiredItemViewsPreserveResourcesAndFullInventoryTakeoutDropsExactlyOnce(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var pos=helper.absolutePos(new BlockPos(161500,200,160000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_SAWMILL.get().defaultBlockState(),Block.UPDATE_ALL);
        var saw=(SawmillBlockEntity)level.getBlockEntity(pos);var items=saw.getItems();var retained=new ArrayList<IItemHandler>();
        var main=new ItemStack(Items.OAK_PLANKS,6);main.getOrCreateTag().putString("saw_io","main");var bonus=new ItemStack(Items.STICK,3);bonus.getOrCreateTag().putString("saw_io","bonus");
        player.setPos(Vec3.atCenterOf(pos));
        try {
            for(var face:Direction.values()) {
                var view=saw.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);retained.add(view);
                check(view.isItemValid(0,new ItemStack(Items.OAK_LOG))&&view.insertItem(0,new ItemStack(Items.OAK_LOG),true).isEmpty(),"live source exact-one saw input");
            }
            items.setStackInSlot(1,main.copy());items.setStackInSlot(2,bonus.copy());
            for(int slot=0;slot<36;slot++)player.getInventory().setItem(slot,new ItemStack(Items.STONE,64));
            check(saw.takeOutputs(player),"actual full inventory manual take consumes saw product path");
            var entities=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,player.getBoundingBox().inflate(4));
            int mainCount=entities.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(stack->ItemStack.isSameItemSameTags(stack,main)).mapToInt(ItemStack::getCount).sum();
            int bonusCount=entities.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem).filter(stack->ItemStack.isSameItemSameTags(stack,bonus)).mapToInt(ItemStack::getCount).sum();
            check(mainCount==6&&bonusCount==3&&!saw.takeOutputs(player),"all full-inventory products drop with exact NBT/count once");
            for(var entity:entities)entity.discard();items.setStackInSlot(1,main.copy());items.setStackInSlot(2,bonus.copy());
            var snapshot=items.serializeNBT().copy();saw.setRemoved();
            for(var view:retained)for(int slot=0;slot<3;slot++) {
                check(!view.isItemValid(slot,new ItemStack(Items.OAK_LOG)),"retired saw cannot advertise valid input");
                check(view.insertItem(slot,new ItemStack(Items.OAK_LOG),false).is(Items.OAK_LOG),"retired saw returns caller input");
                check(view.extractItem(slot,64,true).isEmpty()&&view.extractItem(slot,64,false).isEmpty(),"retired saw cannot debit products");
            }
            check(snapshot.equals(items.serializeNBT()),"retired saw inventory snapshot remains exact");
        }finally{for(int slot=0;slot<3;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyHarvestSuspend")
    public static void automaticHarvestersSuspendFuelUseThenResumeAtSourceTwentiethTickAndRetireFluidViews(GameTestHelper helper) {
        var level=helper.getLevel();int delay=20-(int)(level.getGameTime()%20L);
        helper.startSequence().thenIdle(delay).thenExecute(()->{
            int index=0;
            for(var block:List.of(ModBlocks.MACHINE_AUTOSAW.get(),ModBlocks.MACHINE_THRESHER.get())) {
                var pos=helper.absolutePos(new BlockPos(161600+index++*48,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
                var host=level.getBlockEntity(pos);var saw=host instanceof AutosawBlockEntity?(AutosawBlockEntity)host:null;var thresher=host instanceof ThresherBlockEntity?(ThresherBlockEntity)host:null;
                var tank=saw!=null?saw.getTank():thresher.getTank();tank.setFill(17);
                var suspended=host.saveWithoutMetadata();suspended.putBoolean("isSuspended",true);host.load(suspended);
                if(saw!=null)AutosawBlockEntity.serverTick(level,pos,host.getBlockState(),saw);else ThresherBlockEntity.serverTick(level,pos,host.getBlockState(),thresher);
                check(tank.getFill()==17&&!(saw!=null?saw.isOn():thresher.isOn()),"suspension does not consume fuel at actual20tick boundary");
                var resumed=host.saveWithoutMetadata();resumed.putBoolean("isSuspended",false);host.load(resumed);
                if(saw!=null)AutosawBlockEntity.serverTick(level,pos,host.getBlockState(),saw);else ThresherBlockEntity.serverTick(level,pos,host.getBlockState(),thresher);
                check(tank.getFill()==16&&(saw!=null?saw.isOn():thresher.isOn()),"resume consumes exactly one fuel on source20tick");
                for(var face:Direction.values()) {
                    check(host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()==(saw!=null&&face==Direction.DOWN),"protected autosaw bottom-only output; source thresher has no item interface");
                    check(!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source harvesters have no HE interface");
                }
                var view=host.getCapability(ForgeCapabilities.FLUID_HANDLER,Direction.DOWN).orElseThrow(AssertionError::new);
                var offer=com.hbm.ntm.fluid.HbmFluidForgeMappings.toForge(tank.getTankType(),7);host.setRemoved();
                check(view.fill(offer,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE)==0&&view.fill(offer,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)==0&&tank.getFill()==16,"cached harvester fluid cannot credit retired tank");
                tank.setFill(0);level.removeBlock(pos,false);
            }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgySlagFall")
    public static void foundrySlagFallsToSupportAndPreservesMaterialAcrossNaturalTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var landing = helper.absolutePos(new BlockPos(2, 3, 2));
        var source = landing.above(4);
        var slagBlock = ModBlocks.FOUNDRY_SLAG.get();
        helper.startSequence().thenExecute(() -> {
            level.setBlock(landing.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (int y = 0; y <= 4; y++) level.removeBlock(landing.above(y), false);
            level.setBlock(source, slagBlock.defaultBlockState(), Block.UPDATE_ALL);
            var slag = (FoundrySlagBlockEntity) level.getBlockEntity(source);
            helper.assertTrue(slag.addMaterial(Mats.MAT_COPPER, 37) == 37, "initial copper spill accepted");
            helper.assertTrue(slag.addMaterial(Mats.MAT_IRON, 19) == 0 && slag.getAmount() == 37,
                    "different material cannot overwrite an existing spill");
        }).thenIdle(12).thenExecute(() -> {
            helper.assertTrue(level.getBlockEntity(landing) instanceof FoundrySlagBlockEntity,
                    "natural scheduled ticks move slag through four air blocks to support");
            var slag = (FoundrySlagBlockEntity) level.getBlockEntity(landing);
            helper.assertTrue(slag.getMaterialType() == Mats.MAT_COPPER && slag.getAmount() == 37,
                    "falling preserves exact material and amount");
            for (int y = 1; y <= 4; y++) helper.assertTrue(level.isEmptyBlock(landing.above(y)), "no suspended residue");
            level.removeBlock(landing.below(), false);
            level.setBlock(landing.below(3), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.removeBlock(landing.below(2), false);
        }).thenIdle(12).thenExecute(() -> {
            var slag = (FoundrySlagBlockEntity) level.getBlockEntity(landing.below(2));
            helper.assertTrue(slag != null && slag.getAmount() == 37 && slag.getMaterialType() == Mats.MAT_COPPER,
                    "removing support restarts natural falling without losing material");
            level.removeBlock(landing.below(2), false);
            level.removeBlock(landing.below(3), false);
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgySlagSpread")
    public static void foundrySlagNaturalMergingAndSpreadingConserveQuanta(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(2, 4, 2));
        var spread = base.offset(5, 0, 0);
        var state = ModBlocks.FOUNDRY_SLAG.get().defaultBlockState();
        int offered = FoundrySlagBlockEntity.MAX_AMOUNT / 5 + 11;
        helper.startSequence().thenExecute(() -> {
            level.setBlock(base.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(base, state, Block.UPDATE_ALL);
            ((FoundrySlagBlockEntity) level.getBlockEntity(base)).addMaterial(Mats.MAT_IRON, 17);
            level.setBlock(base.above(), state, Block.UPDATE_ALL);
            ((FoundrySlagBlockEntity) level.getBlockEntity(base.above())).addMaterial(Mats.MAT_IRON, 23);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                level.setBlock(spread.offset(x, -1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                level.removeBlock(spread.offset(x, 0, z), false);
            }
            level.setBlock(spread, state, Block.UPDATE_ALL);
            ((FoundrySlagBlockEntity) level.getBlockEntity(spread)).addMaterial(Mats.MAT_COPPER, offered);
        }).thenIdle(8).thenExecute(() -> {
            var merged = (FoundrySlagBlockEntity) level.getBlockEntity(base);
            helper.assertTrue(merged != null && merged.getAmount() == 40 && merged.getMaterialType() == Mats.MAT_IRON,
                    "natural same-material downward merge preserves 17+23");
            helper.assertTrue(level.isEmptyBlock(base.above()), "merged source disappears");
            var center = (FoundrySlagBlockEntity) level.getBlockEntity(spread);
            int each = offered / 8;
            helper.assertTrue(center != null && center.getAmount() == offered - each * 4, "sideways spreading keeps source remainder at " + spread + "; actual=" + (center == null ? "missing" : center.getAmount()) + "; expected=" + (offered - each * 4));
            int total = center.getAmount();
            for (var side : Direction.Plane.HORIZONTAL) {
                var child = (FoundrySlagBlockEntity) level.getBlockEntity(spread.relative(side));
                helper.assertTrue(child != null && child.getAmount() == each && child.getMaterialType() == Mats.MAT_COPPER,
                        "four new sides each receive the original quarter-of-half share");
                total += child.getAmount();
            }
            helper.assertTrue(total == offered, "sideways spread conserves every quantum");
            level.removeBlock(base, false);
            level.removeBlock(base.below(), false);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                level.removeBlock(spread.offset(x, 0, z), false);
                level.removeBlock(spread.offset(x, -1, z), false);
            }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyFoundryChain")
    public static void foundryChannelsActuallyFeedOutletCastingAndSlagtapPartialOverflowWithoutLosingMaterial(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var facing:Direction.Plane.HORIZONTAL)for(boolean slagTap:List.of(false,true)) {
            var pos=helper.absolutePos(new BlockPos(161000+index++*32,200,160000));level.getChunkAt(pos);
            var outletBlock=slagTap?ModBlocks.FOUNDRY_SLAGTAP.get():ModBlocks.FOUNDRY_OUTLET.get();
            level.setBlock(pos,outletBlock.defaultBlockState().setValue(com.hbm.ntm.block.FoundryOutletBlock.FACING,facing),Block.UPDATE_ALL);
            var channelPos=pos.relative(facing.getOpposite());level.setBlock(channelPos,ModBlocks.FOUNDRY_CHANNEL.get().defaultBlockState(),Block.UPDATE_ALL);
            var channel=(FoundryChannelBlockEntity)level.getBlockEntity(channelPos);var targetPos=pos.below(2);
            try {
                com.hbm.ntm.uninos.networkproviders.FoundryNodespace.tick(level);
                if(slagTap) {
                    level.setBlock(targetPos,ModBlocks.FOUNDRY_SLAG.get().defaultBlockState(),Block.UPDATE_ALL);
                    var target=(FoundrySlagBlockEntity)level.getBlockEntity(targetPos);target.addMaterial(Mats.MAT_IRON,FoundrySlagBlockEntity.MAX_AMOUNT-9);
                    check(channel.pour(level,channelPos,Vec3.atCenterOf(channelPos),Direction.UP,new MaterialStack(Mats.MAT_IRON,17))==null,"source channel accepts bounded slag supply");
                    FoundryChannelBlockEntity.serverTick(level,channelPos,channel.getBlockState(),channel);
                    check(target.getAmount()==FoundrySlagBlockEntity.MAX_AMOUNT,"actual slagtap first fills nine free units in hit slag");
                    check(level.getBlockEntity(targetPos.above()) instanceof FoundrySlagBlockEntity,"remaining molten creates actual overflow slag above hit");
                    var upper=(FoundrySlagBlockEntity)level.getBlockEntity(targetPos.above());
                    check(channel.getAmount()==0&&upper.getAmount()==8,"channel17 exactly splits9+8 without duplicating or dropping residue");
                    var emptyTarget=target.saveWithoutMetadata();emptyTarget.putInt("amount",0);target.load(emptyTarget);
                    var emptyUpper=upper.saveWithoutMetadata();emptyUpper.putInt("amount",0);upper.load(emptyUpper);
                } else {
                    level.setBlock(targetPos,ModBlocks.FOUNDRY_MOLD.get().defaultBlockState(),Block.UPDATE_ALL);
                    var target=(FoundryCastingBlockEntity)level.getBlockEntity(targetPos);target.installMold(FoundryMoldItem.stackForId(2));int cost=target.getCapacity();
                    check(channel.pour(level,channelPos,Vec3.atCenterOf(channelPos),Direction.UP,new MaterialStack(Mats.MAT_IRON,cost))==null,"source channel accepts actual ingot supply");
                    FoundryChannelBlockEntity.serverTick(level,channelPos,channel.getBlockState(),channel);
                    check(channel.getAmount()==0&&target.getAmount()==cost,"channel normal ticker passes all molten through outlet into real cast");
                    for(int tick=0;tick<100;tick++)FoundryCastingBlockEntity.serverTick(level,targetPos,target.getBlockState(),target);
                    check(target.getOutputStack().is(Items.IRON_INGOT)&&target.getOutputStack().getCount()==1,"upstream channel-outlet chain completes physical output exactly once");
                    target.removeOutput();target.clearMaterial();target.removeMold();
                }
            }finally{channel.clearMaterial();level.removeBlock(targetPos.above(),false);level.removeBlock(targetPos,false);level.removeBlock(channelPos,false);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyArcManual")
    public static void arcFurnaceManualGridKeepsSourceModeCountLimitsAndIndependentShiftRoutes(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var pos=helper.absolutePos(new BlockPos(160300,200,160000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState(),Block.UPDATE_ALL);
        var furnace=(ArcFurnaceBlockEntity)level.getBlockEntity(pos);var menu=new com.hbm.ntm.menu.ArcFurnaceMenu(1,player.getInventory(),furnace);var items=furnace.getItems();
        var plugSounds = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        var listener = collectSound(level, ModSounds.ITEM_UPGRADE_PLUG.get(), plugSounds);
        MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            check(menu.getSlot(5).mayPlace(new ItemStack(Items.SAND))&&!menu.getSlot(5).mayPlace(new ItemStack(Items.SAND,2)),"solid manual grid validates entire offered count against unupgraded batch size");
            check(!menu.getSlot(5).mayPlace(new ItemStack(Items.BARRIER)),"solid grid rejects recipe-less ordinary stack");
            furnace.handleLegacyButton(player,0,ArcFurnaceBlockEntity.CONTROL_LIQUID_MODE);
            var cargo=new ItemStack(Items.BARRIER,7);cargo.getOrCreateTag().putString("arc_manual","source");
            check(menu.getSlot(5).mayPlace(cargo),"source liquid-mode grid accepts ordinary manual items independently of automation");
            menu.setCarried(cargo.copy());menu.clicked(5,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            check(items.getStackInSlot(5).getCount()==1&&menu.getCarried().getCount()==6,"empty source grid limits actual hand insertion to one");
            menu.setCarried(ItemStack.EMPTY);menu.clicked(5,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            check(ItemStack.matches(cargo.copyWithCount(1),menu.getCarried())&&items.getStackInSlot(5).isEmpty(),"manual ordinary liquid-mode entry can be withdrawn");
            menu.setCarried(ItemStack.EMPTY);furnace.handleLegacyButton(player,0,ArcFurnaceBlockEntity.CONTROL_LIQUID_MODE);
            var offers=List.of(new ItemStack(ModItems.BATTERY_LEAD.get()),new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get()),new ItemStack(ModItems.UPGRADE_SPEED_1.get()),new ItemStack(Items.SAND));
            int[] targets={3,0,4,25};
            for(int offer=0;offer<offers.size();offer++) {
                for(int slot=0;slot<30;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();
                player.getInventory().setItem(9,offers.get(offer).copy());menu.clicked(30,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,player);
                check(ItemStack.matches(offers.get(offer),items.getStackInSlot(targets[offer]))&&player.getInventory().getItem(9).isEmpty(),"source dedicated actual Shift destination");
                if (targets[offer] == ArcFurnaceBlockEntity.SLOT_UPGRADE) {
                    check(plugSounds.size() == 1, "one plug sound when shift-clicking the arc furnace upgrade");
                    var sound = plugSounds.get(0);
                    check(sound.getPosition().equals(Vec3.atCenterOf(pos)) && sound.getSource() == SoundSource.PLAYERS
                            && sound.getNewVolume() == 1.0F && sound.getNewPitch() == 1.0F, "arc furnace upgrade sound at core center");
                    plugSounds.clear();
                    var saved = furnace.saveWithoutMetadata();
                    items.setStackInSlot(ArcFurnaceBlockEntity.SLOT_UPGRADE, ItemStack.EMPTY);
                    furnace.load(saved);
                    check(ItemStack.matches(offers.get(offer), items.getStackInSlot(targets[offer])), "arc furnace restores upgrade");
                }
                check(plugSounds.isEmpty(), "no plug sound for other slots, removal or inventory load");
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
            for (int i = 0; i < 30; i++) items.setStackInSlot(i, ItemStack.EMPTY);
            menu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyArcSolidCapacity")
    public static void arcFurnaceModeSwitchPreservesOversizedGridAndCompletesOtherSlots(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(160325, 200, 160000));
        level.getChunkAt(pos);
        var state = ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var furnace = (ArcFurnaceBlockEntity) level.getBlockEntity(pos);
        var items = furnace.getItems();
        var player = FakePlayerFactory.getMinecraft(level);
        var menu = new com.hbm.ntm.menu.ArcFurnaceMenu(1, player.getInventory(), furnace);
        var pipe = furnace.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
        var quartz = new ItemStack(Items.QUARTZ_BLOCK, 8);
        quartz.getOrCreateTag().putString("arc_feed", "retained");
        var silicon = ModItems.legacyItem("nugget_silicon").get();
        var ioSignal = arcFurnaceSignalPos(furnace);
        level.setBlock(ioSignal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            items.setStackInSlot(4, new ItemStack(ModItems.UPGRADE_SPEED_2.get()));
            for (int i = 0; i < 3; i++) items.setStackInSlot(i, new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get()));
            furnace.handleLegacyButton(player, 0, ArcFurnaceBlockEntity.CONTROL_LIQUID_MODE);
            check(pipe.insertItem(23, quartz.copy(), false).isEmpty(), "liquid queue accepts eight quartz blocks");
            ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            check(ItemStack.matches(items.getStackInSlot(5), quartz) && items.getStackInSlot(25).isEmpty(),
                    "liquid mode loads all eight blocks into one grid slot");
            furnace.handleLegacyButton(player, 0, ArcFurnaceBlockEntity.CONTROL_LIQUID_MODE);
            var ready = furnace.saveWithoutMetadata();
            ready.putFloat("progress", 0.9999F);
            ready.putFloat("lid", 0F);
            furnace.load(ready);
            furnace.setPower(100000L);
            ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            check(!furnace.isProgressing() && furnace.getPower() == 100000L && furnace.getLid() > 0F
                    && ItemStack.matches(items.getStackInSlot(5), quartz) && pipe.extractItem(3, 8, true).isEmpty(),
                    "an oversized batch stays protected as feed and blocks work without spending HE");
            for (int i = 0; i < 3; i++) check(com.hbm.ntm.item.ArcElectrodeItem.getDurability(items.getStackInSlot(i)) == 0,
                    "a blocked batch leaves each electrode untouched");

            check(pipe.insertItem(23, quartz.copy(), false).isEmpty(), "solid queue still accepts a whole stack");
            furnace.setPower(0L);
            ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            check(items.getStackInSlot(6).getCount() == 5 && items.getStackInSlot(7).getCount() == 3,
                    "solid queue distributes eight blocks by the twelve-nugget product limit");
            menu.setCarried(quartz.copyWithCount(1));
            for (int slot : new int[]{5, 6}) {
                menu.clicked(slot, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                check(ItemStack.matches(menu.getCarried(), quartz.copyWithCount(1))
                        && !items.insertItem(slot, quartz.copyWithCount(1), true).isEmpty(),
                        "a single click cannot grow a full or oversized grid stack");
            }
            menu.setCarried(ItemStack.EMPTY);
            for (int pass = 0; pass < 2; pass++) {
                ready = furnace.saveWithoutMetadata();
                ready.putFloat("progress", 0.9999F);
                ready.putFloat("lid", 0F);
                ready.putInt("delay", 0);
                furnace.load(ready);
                furnace.setPower(100000L);
                ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                check(furnace.getPower() == 75000L, "one actual speed II processing tick");
                ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                if (pass == 0) {
                    check(ItemStack.matches(items.getStackInSlot(5), quartz)
                            && ItemStack.matches(pipe.extractItem(4, 64, false), new ItemStack(silicon, 60))
                            && ItemStack.matches(pipe.extractItem(5, 64, false), new ItemStack(silicon, 36)),
                            "other slots yield all 96 nuggets and preserve the oversized stack");
                    menu.clicked(5, 1, net.minecraft.world.inventory.ClickType.PICKUP, player);
                    check(ItemStack.matches(menu.getCarried(), quartz.copyWithCount(4)), "manual split retains input NBT");
                    menu.clicked(25, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                    check(menu.getCarried().isEmpty(), "the four removed blocks return to the feed queue");
                    ArcFurnaceBlockEntity.serverTick(level, pos, state, furnace);
                } else {
                    check(ItemStack.matches(pipe.extractItem(3, 64, false), new ItemStack(silicon, 60))
                            && ItemStack.matches(pipe.extractItem(4, 64, false), new ItemStack(silicon, 36))
                            && items.getStackInSlot(25).isEmpty(), "the original eight blocks also yield exactly 96 nuggets");
                }
            }
        } finally {
            level.removeBlock(ioSignal, false);
            menu.setCarried(ItemStack.EMPTY);
            for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machineStableSwitch")
    public static void assemblyAutoSwitchRejectsShadowedInputsAndKeepsAnOverlappingSelection(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var state = ModBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var machine = GenericMachineRecipe.Machine.ASSEMBLY_MACHINE;
        var first = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "switch_first"), machine,
                "test.first", 1, 13, List.of(HbmIngredient.of(Items.IRON_INGOT, 1)), List.of(),
                List.of(HbmItemOutput.of(new ItemStack(Items.DIAMOND))), List.of(), List.of(), ItemStack.EMPTY, false,
                null, "test.cross", null, 0);
        var hidden = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "switch_shadow"), machine,
                "test.first", 1, 71, List.of(HbmIngredient.of(Items.DIRT, 1)), List.of(),
                List.of(HbmItemOutput.of(new ItemStack(Items.STONE))), List.of(), List.of(), ItemStack.EMPTY, false,
                null, "test.cross", null, 1);
        var either = HbmIngredient.of(net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.COPPER_INGOT), 2);
        var second = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "switch_shared"), machine,
                "test.second", 1, 19, List.of(either), List.of(),
                List.of(HbmItemOutput.of(new ItemStack(Items.EMERALD))), List.of(), List.of(), ItemStack.EMPTY, false,
                null, "test.cross", null, 2);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var assembler = (AssemblyMachineBlockEntity) level.getBlockEntity(pos);
        try {
            manager.replaceRecipes(List.of(first, hidden, second));
            check(com.hbm.ntm.recipe.GenericMachineRecipeSelector.recipes(level, machine, ItemStack.EMPTY)
                    .equals(List.of(first, second)), "the selector lists each reachable internal name once");
            assembler.setSelectedRecipe(first.getInternalName());
            assembler.setPower(100);
            var pipe = assembler.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            check(!pipe.isItemValid(0, new ItemStack(Items.DIRT))
                    && !pipe.insertItem(0, new ItemStack(Items.DIRT), false).isEmpty(),
                    "a hidden duplicate must not accept an input its selected name cannot process");
            check(pipe.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "first delivery");
            AssemblyMachineBlockEntity.serverTick(level, pos, state, assembler);
            check(assembler.getSelectedRecipeDefinition() == first && assembler.getPower() == 87
                    && pipe.extractItem(12, 1, false).is(Items.DIAMOND), "matching selection keeps its recipe and price");
            check(pipe.insertItem(0, new ItemStack(Items.COPPER_INGOT), false).isEmpty(), "partial new delivery");
            AssemblyMachineBlockEntity.serverTick(level, pos, state, assembler);
            check(assembler.getSelectedRecipeDefinition() == second && assembler.getPower() == 87 && !assembler.isProcessing(),
                    "a new material still switches before processing");
            check(pipe.insertItem(0, new ItemStack(Items.COPPER_INGOT), false).isEmpty(), "complete switched batch");
            AssemblyMachineBlockEntity.serverTick(level, pos, state, assembler);
            check(pipe.extractItem(12, 1, false).is(Items.EMERALD) && assembler.getPower() == 68, "exact switched cost");
            check(pipe.insertItem(0, new ItemStack(Items.IRON_INGOT, 2), false).isEmpty(), "shared alternative delivery");
            AssemblyMachineBlockEntity.serverTick(level, pos, state, assembler);
            check(assembler.getSelectedRecipeDefinition() == second && assembler.getPower() == 49
                    && pipe.extractItem(12, 1, false).is(Items.EMERALD) && pipe.getStackInSlot(0).isEmpty(),
                    "the second matching selection stays stable and debits its own two units");
        } finally {
            manager.replaceRecipes(saved);
            assembler.getItems().setStackInSlot(AssemblyMachineBlockEntity.SLOT_INPUT_START, ItemStack.EMPTY);
            assembler.getItems().setStackInSlot(AssemblyMachineBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "factorySwitchCoolingAndBlueprint")
    public static void factoryAutoSwitchWaitsForCoolingAndUsesEachModulesOwnBlueprint(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var machine = GenericMachineRecipe.Machine.ASSEMBLY_MACHINE;
        var fluids = List.of(new HbmFluidStack(HbmFluids.WATER, 7));
        var base = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "factory_switch_base"), machine,
                "test.base", 1, 3, List.of(HbmIngredient.of(Items.IRON_INGOT, 1)), fluids,
                List.of(HbmItemOutput.of(new ItemStack(Items.STONE))), List.of(), List.of(), ItemStack.EMPTY,
                false, null, "test.factory", null, 0);
        var restricted = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "factory_switch_pooled"), machine,
                "test.pooled", 1, 13, List.of(HbmIngredient.of(
                        net.minecraft.world.item.crafting.Ingredient.of(Items.COPPER_INGOT, Items.GOLD_INGOT), 1)), fluids,
                List.of(HbmItemOutput.of(new ItemStack(Items.EMERALD))), List.of(), List.of("alt.plates"), ItemStack.EMPTY,
                false, null, "test.factory", null, 1);
        var open = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "factory_switch_open"), machine,
                "test.open", 1, 19, List.of(HbmIngredient.of(Items.COPPER_INGOT, 1)), fluids,
                List.of(HbmItemOutput.of(new ItemStack(Items.DIAMOND))), List.of(), List.of(), ItemStack.EMPTY,
                false, null, "test.factory", null, 2);
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var state = ModBlocks.MACHINE_ASSEMBLY_FACTORY.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var factory = (AssemblyFactoryBlockEntity) level.getBlockEntity(pos);
        var items = factory.getItems();
        try {
            manager.replaceRecipes(List.of(base, restricted, open));
            var pipe = factory.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
            items.setStackInSlot(AssemblyFactoryBlockEntity.blueprintSlot(1), com.hbm.ntm.item.ItemBlueprints.make("alt.plates"));
            factory.setPower(100L);
            for (int module = 0; module < 2; module++) {
                check(factory.selectRecipe(module, base.getInternalName()), "both modules accept the starting recipe");
                factory.getInputTank(module).setFill(7);
                var gold = new ItemStack(Items.GOLD_INGOT);
                check(pipe.isItemValid(module * 13, gold) == (module == 1)
                        && pipe.insertItem(module * 13, gold.copy(), true).isEmpty() == (module == 1),
                        "only the module with the blueprint accepts the restricted material");
                check(pipe.insertItem(module * 13, new ItemStack(Items.COPPER_INGOT), false).isEmpty(),
                        "both modules accept the shared material");
            }
            AssemblyFactoryBlockEntity.serverTick(level, pos, state, factory);
            check(factory.getSelectedRecipeDefinition(0) == base && factory.getSelectedRecipeDefinition(1) == base
                    && factory.getInputTank(0).getFill() == 7 && factory.getInputTank(1).getFill() == 7
                    && factory.getPower() == 100L, "no cooling prevents switching or spending");
            factory.getWaterTank().setFill(200);
            factory.getSpentSteamTank().setFill(factory.getSpentSteamTank().getMaxFill());
            AssemblyFactoryBlockEntity.serverTick(level, pos, state, factory);
            check(factory.getSelectedRecipeDefinition(0) == base && factory.getSelectedRecipeDefinition(1) == base
                    && factory.getWaterTank().getFill() == 200, "blocked exhaust also prevents switching");
            factory.getSpentSteamTank().setFill(0);
            AssemblyFactoryBlockEntity.serverTick(level, pos, state, factory);
            check(factory.getSelectedRecipeDefinition(0) == open && factory.getSelectedRecipeDefinition(1) == restricted
                    && factory.getPower() == 100L && factory.getWaterTank().getFill() == 200,
                    "the first allowed match wins independently per module without work on the switching tick");
            AssemblyFactoryBlockEntity.serverTick(level, pos, state, factory);
            check(pipe.extractItem(12, 1, false).is(Items.DIAMOND) && pipe.extractItem(25, 1, false).is(Items.EMERALD)
                    && factory.getPower() == 36L && factory.getWaterTank().getFill() == 0
                    && factory.getSpentSteamTank().getFill() == 200 && factory.getInputTank(0).getFill() == 0
                    && factory.getInputTank(1).getFill() == 0 && pipe.getStackInSlot(0).isEmpty() && pipe.getStackInSlot(13).isEmpty(),
                    "both permitted recipes finish exactly once with their own inputs, cost and output");
        } finally {
            manager.replaceRecipes(saved);
            for (int slot = 0; slot < items.getSlots(); slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "machinePartialInputs")
    public static void filteredMachineInputsCheckEachAlternativeAgainstItsOwnStackLimit(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 5, 1));
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var choices = HbmIngredient.of(net.minecraft.world.item.crafting.Ingredient.of(Items.ENDER_PEARL, Items.IRON_INGOT), 17);
        var result = new ItemStack(Items.GOLD_INGOT);
        var products = List.of(HbmItemOutput.of(result));
        var blast = new BlastFurnaceRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_slot_blast"),
                List.of(choices), products, 1);
        var solder = new com.hbm.ntm.recipe.SolderingStationRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_slot_solder"),
                List.of(choices), List.of(choices), List.of(choices), java.util.Optional.empty(), result, 1, 10, 0);
        var assembly = new GenericMachineRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_slot_assembly"),
                GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, "test.input.limit", 1, 10, List.of(choices), List.of(),
                products, List.of(), List.of(), ItemStack.EMPTY, false, null, null, null);
        var mixerRecipe = new com.hbm.ntm.recipe.MixerRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_slot_mixer"),
                new HbmFluidStack(HbmFluids.PEROXIDE, 7), java.util.Optional.empty(), java.util.Optional.empty(),
                java.util.Optional.of(choices), 1, 0);
        var crystal = new com.hbm.ntm.recipe.ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_slot_crystal"),
                com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CRYSTALLIZER, choices, products,
                java.util.Optional.of(new HbmFluidStack(HbmFluids.PEROXIDE, 7)), 1, 0F, 0);
        try {
            manager.replaceRecipes(List.of(blast, solder, assembly, mixerRecipe, crystal));
            for (var block : List.of(ModBlocks.MACHINE_BLAST_FURNACE.get(), ModBlocks.MACHINE_SOLDERING_STATION.get(),
                    ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(), ModBlocks.MACHINE_MIXER.get(), ModBlocks.MACHINE_CRYSTALLIZER.get())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var host = level.getBlockEntity(pos);
                if (host instanceof AssemblyMachineBlockEntity assembler) assembler.setSelectedRecipe(assembly.getInternalName());
                if (host instanceof MixerBlockEntity mixer) mixer.getOutputTank().setTankType(mixerRecipe.output().type());
                var pipe = host.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
                for (int slot : host instanceof SolderingStationBlockEntity ? new int[]{0, 3, 5} : new int[]{0}) {
                    var pearl = new ItemStack(Items.ENDER_PEARL);
                    var ingot = new ItemStack(Items.IRON_INGOT);
                    check(!pipe.isItemValid(slot, pearl) && !pipe.insertItem(slot, pearl, true).isEmpty()
                            && !pipe.insertItem(slot, pearl, false).isEmpty() && pipe.getStackInSlot(slot).isEmpty(),
                            "a 16-stack alternative cannot start an unreachable batch of 17, " + block + " slot " + slot);
                    check(pipe.isItemValid(slot, ingot) && pipe.insertItem(slot, ingot, true).isEmpty()
                            && pipe.getStackInSlot(slot).isEmpty(), "the 64-stack alternative can arrive singly, " + block);
                }
                if (host instanceof MixerBlockEntity mixer) {
                    mixer.setPower(50);
                    for (int i = 0; i < 16; i++) {
                        check(pipe.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                                "the mixer accepts the viable choice one item at a time");
                    }
                    MixerBlockEntity.serverTick(level, pos, host.getBlockState(), mixer);
                    check(pipe.getStackInSlot(0).getCount() == 16 && pipe.extractItem(0, 1, false).isEmpty()
                            && mixer.getPower() == 50 && mixer.getOutputTank().getFill() == 0,
                            "the mixer keeps an incomplete input and waits for the full batch");
                    check(pipe.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "final mixer input");
                    MixerBlockEntity.serverTick(level, pos, host.getBlockState(), mixer);
                    check(pipe.getStackInSlot(0).isEmpty() && mixer.getPower() == 0
                            && mixer.getOutputTank().getFill() == mixerRecipe.output().amount(),
                            "the final delivery enables exactly one complete mixer cycle");
                }
                if (host instanceof ProcessingMachineBlockEntity machine) {
                    var small = new com.hbm.ntm.recipe.ItemProcessingRecipe(new ResourceLocation(HbmNtm.MOD_ID, "test_small_crystal"),
                            crystal.machine(), HbmIngredient.of(Items.ENDER_PEARL, 2), products, crystal.fluidInput(), 1, 0F, 1);
                    manager.replaceRecipes(List.of(crystal, small));
                    check(pipe.insertItem(0, new ItemStack(Items.ENDER_PEARL, 2), false).isEmpty(),
                            "an attainable second recipe permits delivery");
                    machine.getCrystallizerTank().setFill(7);
                    machine.setPower(2000);
                    for (int tick = 0; tick < 2; tick++) ProcessingMachineBlockEntity.serverTick(level, pos, host.getBlockState(), machine);
                    check(pipe.getStackInSlot(0).isEmpty() && ItemStack.matches(result, pipe.extractItem(1, 1, false))
                            && machine.getPower() == 0 && machine.getCrystallizerTank().getFill() == 0,
                            "the impossible first recipe cannot block the actual two-item cycle");
                }
                level.removeBlock(pos, false);
            }
        } finally {
            manager.replaceRecipes(saved);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "strandCasterReplacement")
    public static void strandCasterReplacementOwnsPoursAndProducts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 5, 2));
        var state = ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState();
        var chunk = level.getChunkAt(pos);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        try {
            var old = (StrandCasterBlockEntity) level.getBlockEntity(pos);
            old.setMold(FoundryMoldItem.stackForId(2));
            old.getItems().setStackInSlot(1, new ItemStack(Items.IRON_INGOT));
            var oldItems = old.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
            var offer = new MaterialStack(Mats.MAT_IRON, 13);
            var intake = pos.above(2);
            var hit = Vec3.atCenterOf(intake);
            check(old.canAcceptPartialPour(level, intake, hit, Direction.UP, offer)
                    && oldItems.extractItem(0, 1, true).is(Items.IRON_INGOT), "both channels work before replacement");
            var fresh = new StrandCasterBlockEntity(pos, state);
            fresh.load(old.saveWithoutMetadata());
            level.removeBlockEntity(pos);
            level.setBlockEntity(fresh);
            chunk.setUnsaved(false);
            for (boolean detached : new boolean[] {false, true}) {
                if (detached) old.clearRemoved();
                check(!old.canAcceptPartialPour(level, intake, hit, Direction.UP, offer)
                        && old.pour(level, intake, hit, Direction.UP, offer) == offer
                        && oldItems.extractItem(0, 1, false).isEmpty(), "retired caster rejects pouring and extraction");
                check(!chunk.isUnsaved() && old.getMoltenAmount() == 0 && fresh.getMoltenAmount() == 0
                        && old.getItems().getStackInSlot(1).is(Items.IRON_INGOT),
                        "retired calls cannot consume resources or dirty the chunk");
            }
            check(fresh.pour(level, intake, hit, Direction.UP, offer) == null
                    && fresh.getMoltenAmount() == 13 && chunk.isUnsaved(), "replacement receives one committed pour");
            var freshItems = fresh.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
            check(freshItems.extractItem(0, 1, false).is(Items.IRON_INGOT)
                    && freshItems.extractItem(0, 1, false).isEmpty(), "replacement publishes the saved product once");
        } finally {
            if (level.getBlockEntity(pos) instanceof StrandCasterBlockEntity caster) {
                caster.removeMold();
                caster.drainMoltenAsScrap();
                caster.getItems().setStackInSlot(1, ItemStack.EMPTY);
            }
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyStrandTimer")
    public static void strandCasterSmallBatchesKeepIndependentTwoHundredTickTimers(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(160350,200,160000));level.getChunkAt(pos);
        level.setBlock(pos,ModBlocks.MACHINE_STRAND_CASTER.get().defaultBlockState(),Block.UPDATE_ALL);
        var caster=(StrandCasterBlockEntity)level.getBlockEntity(pos);
        try {
            caster.setMold(FoundryMoldItem.stackForId(2));var mold=caster.getInstalledMold();
            var facing=caster.getBlockState().getValue(HorizontalMachineBlock.FACING);var rot=facing.getClockWise();
            var target=pos.relative(facing,-1).relative(rot).above(2);var hit=Vec3.atCenterOf(target);
            var offered=new MaterialStack(Mats.MAT_IRON,mold.cost());
            check(caster.pour(level,target,hit,Direction.UP,offered)==null,"one real ingot batch enters declared molten intake");
            var wrong=new MaterialStack(Mats.MAT_COPPER,1);
            check(caster.pour(level,target,hit,Direction.UP,wrong)==null,"mixed molten material enters independent buffer");
            caster.getWaterTank().setFill(64000);int required=caster.getWaterRequired();
            var before=caster.saveWithoutMetadata();before.getList("moltenMaterials",10).forEach(entry->((net.minecraft.nbt.CompoundTag)entry).putLong("t",level.getGameTime()-199L));caster.load(before);
            StrandCasterBlockEntity.serverTick(level,pos,caster.getBlockState(),caster);
            check(caster.getItems().getStackInSlot(1).isEmpty()&&caster.getMoltenAmount()==mold.cost()+1,"one small batch waits at199tick boundary");
            var ready=caster.saveWithoutMetadata();ready.getList("moltenMaterials",10).forEach(entry->((net.minecraft.nbt.CompoundTag)entry).putLong("t",level.getGameTime()-200L));caster.load(ready);
            StrandCasterBlockEntity.serverTick(level,pos,caster.getBlockState(),caster);
            check(caster.getItems().getStackInSlot(1).getCount()==1&&caster.getMoltenAmount()==1,"at200tick single batch publishes exactly once");
            check(caster.getWaterTank().getFill()==64000-required&&caster.getSteamTank().getFill()==required,"source water and steam debit exact for one batch");
        }finally{for(int i=0;i<7;i++)caster.getItems().setStackInSlot(i,ItemStack.EMPTY);caster.getWaterTank().setFill(0);caster.getSteamTank().setFill(0);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastFurnaceRepair")
    public static void blastFurnaceAirblastBalanceSurvivesReloadAndProcessesSteel(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(182040, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_BLAST_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
        var furnace = (BlastFurnaceBlockEntity) level.getBlockEntity(pos);
        for (int index = 0; index < furnace.getFloorCount(); index++) {
            level.setBlock(furnace.getFloorPosFromIndex(index), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        try {
            var items = furnace.getItems();
            items.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 2));
            items.setStackInSlot(2, new ItemStack(Items.SAND));
            var oldSave = furnace.saveWithoutMetadata();
            oldSave.putInt("fuel", 800);
            oldSave.putInt("t0_max", 4000);
            oldSave.putInt("t0", 4000);
            furnace.load(oldSave);
            check(furnace.getAirblastTank().getMaxFill() == 8000 && furnace.getAirblastTank().getFill() == 4000,
                    "previous modern saves gain the 8000 mB capacity while keeping their stored blast");
            check(furnace.saveWithoutMetadata().getInt("t0_max") == 8000, "new capacity persists");
            check(furnace.getAirblastTank().fill(HbmFluids.AIRBLAST, 5000, 0, false) == 4000,
                    "upgraded airblast tank accepts exactly its remaining capacity");
            check(furnace.getAirblastTank().fill(HbmFluids.AIRBLAST, 1000, 0, false) == 0,
                    "full airblast tank rejects excess supply");
            int[] fills = {0, 2000, 4000, 4750, 8000};
            float[] speeds = {0.5F, 4.5F, 8.5F, 10.0F, 10.0F};
            for (int i = 0; i < fills.length; i++) {
                var ready = furnace.saveWithoutMetadata();
                ready.putFloat("progress", 0);
                furnace.load(ready);
                furnace.getAirblastTank().setFill(fills[i]);
                BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                check(furnace.isProgressing() && furnace.getSpeed() == speeds[i]
                                && Math.abs(furnace.getProgress() - speeds[i] / 800.0F) < 0.000001F,
                        "published steel recipe advances at expected speed for airblast fill " + fills[i]);
                check(furnace.getSpeedPercent() == Math.round(speeds[i] * 100), "GUI speed percent follows runtime");
                check(furnace.getAirblastTank().getFill() == (int) (fills[i] * 0.95D), "existing airblast decay remains");
            }
            var ready = furnace.saveWithoutMetadata();
            ready.putFloat("progress", 0);
            furnace.load(ready);
            for (int tick = 0; tick < 81; tick++) {
                furnace.getAirblastTank().setFill(8000);
                BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                if (tick < 79) check(items.getStackInSlot(3).isEmpty(), "800-tick steel recipe needs 80 ticks at 10x");
            }
            check(items.getStackInSlot(3).is(ModItems.legacyItem("ingot_steel").get()) && items.getStackInSlot(3).getCount() == 2,
                    "full hot blast produces two steel ingots within 81 ticks including float rounding");
            check(items.getStackInSlot(4).is(ModItems.legacyItem("ingot_slag").get())
                            && items.getStackInSlot(4).getCount() == 1,
                    "steelmaking keeps its furnace slag byproduct");
            check(furnace.getFuel() == 0 && furnace.getFlueTank().getFill() == 100,
                    "speed increase preserves fuel cost and flue output per operation");
        } finally {
            for (int slot = 0; slot < 5; slot++) furnace.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            for (int index = 0; index < furnace.getFloorCount(); index++) level.removeBlock(furnace.getFloorPosFromIndex(index), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastFurnaceRepair")
    public static void blastFurnaceAcceptsSingleItemsBeforeRecipeQuantityIsReached(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var recipe = new BlastFurnaceRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "audit_blast_feed"),
                List.of(HbmIngredient.of(Items.IRON_INGOT, 2), HbmIngredient.of(Items.SAND, 1)),
                List.of(HbmItemOutput.of(new ItemStack(Items.GOLD_INGOT, 2))), 1);
        var pos = helper.absolutePos(new BlockPos(182000, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_BLAST_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
        var furnace = (BlastFurnaceBlockEntity) level.getBlockEntity(pos);
        var items = furnace.getItems();
        for (int index = 0; index < furnace.getFloorCount(); index++) {
            level.setBlock(furnace.getFloorPosFromIndex(index), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        try {
            manager.replaceRecipes(List.of(recipe));
            for (Direction side : Direction.values()) {
                for (int input = 0; input < 2; input++) {
                    for (int slot = 0; slot < 5; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
                    var ready = furnace.saveWithoutMetadata();
                    ready.putInt("fuel", 800);
                    ready.putFloat("progress", 0);
                    furnace.load(ready);
                    var external = furnace.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElseThrow(AssertionError::new);
                    check(external.isItemValid(input, new ItemStack(Items.IRON_INGOT)), "single iron is valid before the required two accumulate");
                    check(external.insertItem(input, new ItemStack(Items.IRON_INGOT), true).isEmpty(), "single-item simulation accepts");
                    check(items.getStackInSlot(input + 1).isEmpty(), "simulation does not insert");
                    check(external.insertItem(input, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "first actual iron inserts");
                    check(!external.isItemValid(1 - input, new ItemStack(Items.IRON_INGOT)), "duplicate input guard remains");
                    check(!external.isItemValid(input, new ItemStack(Items.DIAMOND)), "non-recipe item is rejected");
                    check(external.insertItem(1 - input, new ItemStack(Items.SAND), false).isEmpty(), "other ingredient inserts in either input order");
                    BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                    check(items.getStackInSlot(input + 1).getCount() == 1 && items.getStackInSlot(3).isEmpty()
                            && furnace.getFuel() == 800 && !furnace.isProgressing(), "insufficient recipe quantity neither processes nor spends fuel");
                    check(external.extractItem(input, 1, false).isEmpty(), "external input extraction remains forbidden");
                    check(external.insertItem(input, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "second single iron accumulates");
                    ready = furnace.saveWithoutMetadata();
                    ready.putFloat("progress", 0.999F);
                    furnace.load(ready);
                    BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                    check(items.getStackInSlot(1).isEmpty() && items.getStackInSlot(2).isEmpty(), "completion consumes two iron and one sand");
                    check(furnace.getFuel() == 0 && items.getStackInSlot(3).is(Items.GOLD_INGOT)
                            && items.getStackInSlot(3).getCount() == 2, "exact fuel debit and product on all six faces and both input orders");
                }
            }
            var single = new BlastFurnaceRecipe(recipe.getId(), List.of(HbmIngredient.of(Items.IRON_INGOT, 2)),
                    recipe.outputs(), 1);
            manager.replaceRecipes(List.of(single));
            for (int slot = 1; slot <= 2; slot++) {
                items.setStackInSlot(3, ItemStack.EMPTY);
                items.setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, 2));
                items.setStackInSlot(3 - slot, new ItemStack(Items.SAND));
                var ready = furnace.saveWithoutMetadata();
                ready.putInt("fuel", 800);
                ready.putFloat("progress", 0.999F);
                furnace.load(ready);
                BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                check(furnace.getFuel() == 800 && items.getStackInSlot(3).isEmpty(), "extra item blocks single input");
                items.setStackInSlot(3 - slot, ItemStack.EMPTY);
                for (int tick = 0; tick < 2; tick++) {
                    BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                }
                check(furnace.getFuel() == 0 && items.getStackInSlot(slot).isEmpty()
                        && items.getStackInSlot(3).is(Items.GOLD_INGOT), "single ingredient in either input slot");
            }
            var either = net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.COPPER_INGOT);
            var overlap = new BlastFurnaceRecipe(recipe.getId(),
                    List.of(HbmIngredient.of(either, 2), HbmIngredient.of(either, 1)), recipe.outputs(), 1);
            manager.replaceRecipes(List.of(overlap));
            items.setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 3));
            items.setStackInSlot(2, new ItemStack(Items.COPPER_INGOT, 3));
            items.setStackInSlot(3, ItemStack.EMPTY);
            var ready = furnace.saveWithoutMetadata();
            ready.putInt("fuel", 800);
            ready.putFloat("progress", 0.999F);
            furnace.load(ready);
            BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
            check(items.getStackInSlot(1).getCount() == 1 && items.getStackInSlot(2).getCount() == 2
                    && items.getStackInSlot(3).is(Items.GOLD_INGOT), "ambiguous inputs debit one consistent recipe order");
        } finally {
            manager.replaceRecipes(saved);
            for (int slot = 0; slot < 5; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            for (int index = 0; index < furnace.getFloorCount(); index++) level.removeBlock(furnace.getFloorPosFromIndex(index), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastFurnaceRepair")
    public static void blastFurnaceKeepsEachProductInItsAssignedOutputSlot(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(182032, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_BLAST_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
        var furnace = (BlastFurnaceBlockEntity) level.getBlockEntity(pos);
        var items = furnace.getItems();
        for (int index = 0; index < furnace.getFloorCount(); index++) {
            level.setBlock(furnace.getFloorPosFromIndex(index), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        try {
            for (int scenario = 0; scenario < 12; scenario++) {
                for (int slot = 0; slot < 5; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
                var secondaryItem = scenario == 5 ? Items.IRON_INGOT : Items.GOLD_INGOT;
                var outputs = new ArrayList<HbmItemOutput>();
                var iron = new ItemStack(Items.IRON_INGOT, 2);
                outputs.add(switch (scenario) {
                    case 8 -> HbmItemOutput.oneOf(List.of(
                            new HbmItemOutput.Entry(new ItemStack(Items.ENDER_PEARL, 17), 1F, 0),
                            new HbmItemOutput.Entry(iron, 1F, 1)));
                    case 9 -> HbmItemOutput.chance(iron, 0F);
                    case 10 -> HbmItemOutput.oneOf(List.of(new HbmItemOutput.Entry(iron, 1F, 1),
                            new HbmItemOutput.Entry(new ItemStack(Items.ENDER_PEARL, 17), 1F, 1)));
                    case 11 -> HbmItemOutput.oneOf(List.of(new HbmItemOutput.Entry(iron, 1F, 1),
                            new HbmItemOutput.Entry(new ItemStack(Items.IRON_INGOT), 1F, 1)));
                    default -> HbmItemOutput.of(iron);
                });
                if (scenario != 7) outputs.add(HbmItemOutput.of(new ItemStack(secondaryItem)));
                var recipe = new BlastFurnaceRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "audit_blast_outputs"),
                        List.of(HbmIngredient.of(Items.DIRT, 1)), outputs, 1);
                manager.replaceRecipes(List.of(recipe));
                items.setStackInSlot(1, new ItemStack(Items.DIRT));
                switch (scenario) {
                    case 0 -> items.setStackInSlot(3, new ItemStack(Items.GOLD_INGOT));
                    case 1, 7 -> items.setStackInSlot(3, new ItemStack(Items.IRON_INGOT, 63));
                    case 2 -> items.setStackInSlot(4, new ItemStack(Items.IRON_INGOT));
                    case 4 -> {
                        var primary = new ItemStack(Items.IRON_INGOT, 10);
                        primary.getOrCreateTag().putString("owner", "existing primary");
                        items.setStackInSlot(3, primary);
                        var secondary = new ItemStack(Items.GOLD_INGOT, 3);
                        secondary.getOrCreateTag().putString("owner", "existing secondary");
                        items.setStackInSlot(4, secondary);
                    }
                    case 5 -> items.setStackInSlot(3, new ItemStack(Items.IRON_INGOT, 10));
                    case 6 -> items.setStackInSlot(4, new ItemStack(Items.GOLD_INGOT, 64));
                    case 11 -> items.setStackInSlot(3, new ItemStack(Items.IRON_INGOT));
                    default -> { }
                }
                furnace.getFlueTank().setFill(0);
                var ready = furnace.saveWithoutMetadata();
                ready.putInt("fuel", 800);
                ready.putFloat("progress", 0.999F);
                furnace.load(ready);
                var before = items.serializeNBT();
                if (scenario == 9) level.random.setSeed(123L);
                BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                if (scenario < 3 || scenario == 6 || scenario == 7 || scenario >= 10) {
                    check(before.equals(items.serializeNBT()) && furnace.getFuel() == 800
                            && furnace.getFlueTank().getFill() == 0 && furnace.getProgress() == 0,
                            "blocked assigned slot cannot spill to its neighbor, consume input/fuel, or emit flue: " + scenario);
                } else {
                    check(items.getStackInSlot(1).isEmpty() && furnace.getFuel() == 0
                            && furnace.getFlueTank().getFill() == 100, "successful batch consumes exactly one input/800 fuel and emits100 flue");
                    if (scenario == 9) {
                        check(items.getStackInSlot(3).isEmpty(), "empty chance result leaves its own slot empty");
                    } else {
                        check(items.getStackInSlot(3).is(Items.IRON_INGOT)
                                && items.getStackInSlot(3).getCount() == (scenario == 3 || scenario == 8 ? 2 : 12),
                                "real weighted product stays in slot3, scenario " + scenario);
                    }
                    check(items.getStackInSlot(4).is(secondaryItem)
                            && items.getStackInSlot(4).getCount() == (scenario == 4 ? 4 : 1), "secondary stays in slot4 even when both products are iron");
                    if (scenario == 4) {
                        check(items.getStackInSlot(3).getTag().getString("owner").equals("existing primary")
                                && items.getStackInSlot(4).getTag().getString("owner").equals("existing secondary"),
                                "source item/metadata merge retains existing ordinary NBT");
                    }
                }
            }
        } finally {
            manager.replaceRecipes(saved);
            for (int slot = 0; slot < 5; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            for (int index = 0; index < furnace.getFloorCount(); index++) level.removeBlock(furnace.getFloorPosFromIndex(index), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "blastFurnaceRepair")
    public static void blastFurnaceMufflingSuppressesActualBurningSound(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var recipe = new BlastFurnaceRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "audit_blast_sound"),
                List.of(HbmIngredient.of(Items.DIRT, 1)), List.of(HbmItemOutput.of(new ItemStack(Items.IRON_INGOT))), 1000000);
        var pos = helper.absolutePos(new BlockPos(182064, 200, 160000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.MACHINE_BLAST_FURNACE.get().defaultBlockState(), Block.UPDATE_ALL);
        var furnace = (BlastFurnaceBlockEntity) level.getBlockEntity(pos);
        var items = furnace.getItems();
        for (int index = 0; index < furnace.getFloorCount(); index++) {
            level.setBlock(furnace.getFloorPosFromIndex(index), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        }
        int[] sounds = {0};
        java.util.function.Consumer<net.minecraftforge.event.PlayLevelSoundEvent> listener = event -> {
            if (event.getLevel() == level && event.getSound().value().getLocation().toString().equals("minecraft:block.fire.ambient")) sounds[0]++;
        };
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            manager.replaceRecipes(List.of(recipe));
            items.setStackInSlot(1, new ItemStack(Items.DIRT));
            var ready = furnace.saveWithoutMetadata();
            ready.putInt("fuel", 800);
            furnace.load(ready);
            long seed = 0;
            while (net.minecraft.util.RandomSource.create(seed).nextInt(10) != 0) seed++;
            for (boolean muffled : new boolean[] {false, true}) {
                furnace.setMuffled(muffled);
                furnace.load(furnace.saveWithoutMetadata());
                sounds[0] = 0;
                level.random.setSeed(seed);
                BlastFurnaceBlockEntity.serverTick(level, pos, furnace.getBlockState(), furnace);
                check(furnace.isProgressing() && furnace.isMuffled() == muffled, "working and muffle states survive save/load");
                check(sounds[0] == (muffled ? 0 : 1), "real fire sound is present normally and absent when muffled");
                var expectedRandom = net.minecraft.util.RandomSource.create(seed);
                expectedRandom.nextInt(10);
                if (!muffled) expectedRandom.nextFloat();
                check(level.random.nextLong() == expectedRandom.nextLong(), "source sound RNG order is preserved");
            }
        } finally {
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(listener);
            manager.replaceRecipes(saved);
            for (int slot = 0; slot < 5; slot++) items.setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            for (int index = 0; index < furnace.getFloorCount(); index++) level.removeBlock(furnace.getFloorPosFromIndex(index), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyBlastFilters")
    public static void blastFurnaceDuplicateGuardUsesSourceMetadataAndKeepsActualFuelOutputDebit(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());
        var recipe=new BlastFurnaceRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"audit_metal_blast"),
                List.of(HbmIngredient.of(Items.DIRT,1)),List.of(HbmItemOutput.of(new ItemStack(Items.IRON_INGOT,2))),1);
        var pos=helper.absolutePos(new BlockPos(160400,200,160000));level.getChunkAt(pos);
        level.setBlock(pos,ModBlocks.MACHINE_BLAST_FURNACE.get().defaultBlockState(),Block.UPDATE_ALL);
        var furnace=(BlastFurnaceBlockEntity)level.getBlockEntity(pos);var items=furnace.getItems();
        try {
            var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);recipes.add(recipe);manager.replaceRecipes(recipes);
            var view=furnace.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);
            var first=new ItemStack(Items.DIRT);first.getOrCreateTag().putString("identity","first");items.setStackInSlot(2,first);
            var same=new ItemStack(Items.DIRT);same.getOrCreateTag().putString("identity","different ordinary NBT");
            check(!view.isItemValid(0,same)&&ItemStack.matches(same,view.insertItem(0,same.copy(),false)),"same source metadata is duplicate despite ordinary NBT");
            var different=same.copy();different.setDamageValue(1);
            check(view.isItemValid(0,different)&&view.insertItem(0,different.copy(),true).isEmpty(),"different source metadata is not duplicate");
            items.setStackInSlot(2,ItemStack.EMPTY);items.setStackInSlot(1,new ItemStack(Items.DIRT));
            var ready=furnace.saveWithoutMetadata();ready.putInt("fuel",800);ready.putFloat("progress",0.999F);furnace.load(ready);
            BlastFurnaceBlockEntity.serverTick(level,pos,furnace.getBlockState(),furnace);
            check(items.getStackInSlot(1).isEmpty()&&items.getStackInSlot(3).getCount()==2,"actual source operation consumes one input and credits both products");
            check(furnace.saveWithoutMetadata().getInt("fuel")==0,"actual source operation spends exactly800 fuel");
            var external=view.extractItem(3,2,false);check(external.is(Items.IRON_INGOT)&&external.getCount()==2,"real product extraction releases exact source output");
        } finally {manager.replaceRecipes(saved);for(int i=0;i<5;i++)items.setStackInSlot(i,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyArcGates")
    public static void arcFurnaceSidedElectrodeGridAndQueueRulesKeepSourceLidAndRecipeGates(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(160500,200,160000));level.getChunkAt(pos);
        level.setBlock(pos,ModBlocks.MACHINE_ARC_FURNACE.get().defaultBlockState(),Block.UPDATE_ALL);
        var furnace=(ArcFurnaceBlockEntity)level.getBlockEntity(pos);var items=furnace.getItems();
        var ioSignal = arcFurnaceSignalPos(furnace);
        level.setBlock(ioSignal, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            var fresh=new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get());var burnt=new ItemStack(ModItems.ARC_ELECTRODE_BURNT_GRAPHITE.get());
            var raw=new ItemStack(Items.SAND);var product=new ItemStack(Items.BARRIER);
            for(var face:Direction.values()) {
                for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
                var view=furnace.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);check(view.getSlots()==28,"source hides battery and upgrade from all faces");
                check(view.insertItem(0,fresh.copy(),true).isEmpty()&&!view.insertItem(0,burnt.copy(),true).isEmpty(),"only fresh electrode can be supplied");
                check(!view.insertItem(3,raw.copy(),true).isEmpty()&&view.insertItem(23,raw.copy(),true).isEmpty(),"grid cannot be inserted while queue accepts recipe input");
                for(float lid:new float[]{0F,0.5F,1F}) {
                    var data=furnace.saveWithoutMetadata();data.putFloat("lid",lid);furnace.load(data);
                    items.setStackInSlot(0,burnt.copy());items.setStackInSlot(5,product.copy());items.setStackInSlot(25,product.copy());
                    check(!view.extractItem(0,1,true).isEmpty()==(lid>=1F),"burnt electrode requires fully open lid");
                    check(!view.extractItem(3,1,true).isEmpty()==(lid>0F),"grid product requires any open lid");
                    check(!view.extractItem(23,1,true).isEmpty(),"invalid queue entry can be extracted independently of lid");
                    items.setStackInSlot(0,fresh.copy());items.setStackInSlot(5,raw.copy());items.setStackInSlot(25,raw.copy());
                    check(view.extractItem(0,1,true).isEmpty()&&view.extractItem(3,1,true).isEmpty()&&view.extractItem(23,1,true).isEmpty(),"fresh electrode and valid feed cannot be extracted");
                }
            }
            for(int i=0;i<items.getSlots();i++)items.setStackInSlot(i,ItemStack.EMPTY);
            for(int i=0;i<3;i++)items.setStackInSlot(i,fresh.copy());items.setStackInSlot(5,raw.copy());
            var ready=furnace.saveWithoutMetadata();ready.putFloat("lid",0F);ready.putInt("progress",furnace.processTime()-1);furnace.load(ready);furnace.setPower(100000);
            long before=furnace.getPower();int cost=furnace.consumption();
            ArcFurnaceBlockEntity.serverTick(level,pos,furnace.getBlockState(),furnace);
            check(furnace.getPower()==before-cost,"actual arc final pass spends exact source HE");
            check(!items.getStackInSlot(5).isEmpty()&&!items.getStackInSlot(5).is(Items.SAND),"source solid output replaces processed grid feed");
        } finally {
            level.removeBlock(ioSignal, false);for(int i=0;i<items.getSlots();i++)items.setStackInSlot(i,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyCastingCooldown")
    public static void bothFoundryCastingSizesUseFirstHundredThenTwoHundredTicksAndBlockOccupiedOutput(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.FOUNDRY_MOLD.get(),ModBlocks.FOUNDRY_BASIN.get())) {
            var pos=helper.absolutePos(new BlockPos(160600+index++*32,200,160000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var cast=(FoundryCastingBlockEntity)level.getBlockEntity(pos);
            try {
                check(cast.installMold(FoundryMoldItem.stackForId(cast.getMoldSize()==0?2:10)),"install matching actual mold");
                int capacity=cast.getCapacity();
                for(int cycle=0;cycle<2;cycle++) {
                    check(cast.pour(level,pos,Vec3.atCenterOf(pos),Direction.UP,new MaterialStack(Mats.MAT_IRON,capacity))==null,"exact molten input accepted");
                    int duration=cycle==0?100:200;
                    for(int tick=1;tick<duration;tick++)FoundryCastingBlockEntity.serverTick(level,pos,cast.getBlockState(),cast);
                    check(cast.getOutputStack().isEmpty()&&cast.getAmount()==capacity,"molten remains until source cooldown boundary");
                    FoundryCastingBlockEntity.serverTick(level,pos,cast.getBlockState(),cast);
                    check(!cast.getOutputStack().isEmpty()&&cast.getAmount()==0,"source cooldown publishes once and consumes reservoir");
                    var offered=new MaterialStack(Mats.MAT_IRON,capacity);
                    check(cast.pour(level,pos,Vec3.atCenterOf(pos),Direction.UP,offered)==offered,"occupied product blocks another molten input");
                    var output=cast.getExternalItemHandler().extractItem(0,64,false);
                    check(output.getCount()==(cast.getMoldSize()==0?1:9),"actual cast output count matches mold");
                    check(cast.getExternalItemHandler().extractItem(0,64,false).isEmpty(),"no duplicated cast output");
                }
            }finally{cast.clearMaterial();cast.removeOutput();cast.removeMold();level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyCruciblePour")
    public static void crucibleActualRearWasteAndForwardUnselectedRecipePoursConserveMoltenMaterial(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var facing:Direction.Plane.HORIZONTAL) {
            var pos=helper.absolutePos(new BlockPos(160700+index++*40,200,160000));level.getChunkAt(pos);
            level.setBlock(pos,ModBlocks.MACHINE_CRUCIBLE.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,facing),Block.UPDATE_ALL);
            var machine=(CrucibleBlockEntity)level.getBlockEntity(pos);
            var front=pos.relative(facing,2).below(2);var rear=pos.relative(facing.getOpposite(),2).below(2);
            level.setBlock(front,ModBlocks.FOUNDRY_MOLD.get().defaultBlockState(),Block.UPDATE_ALL);level.setBlock(rear,ModBlocks.FOUNDRY_MOLD.get().defaultBlockState(),Block.UPDATE_ALL);
            var frontCast=(FoundryCastingBlockEntity)level.getBlockEntity(front);var rearCast=(FoundryCastingBlockEntity)level.getBlockEntity(rear);
            try {
                frontCast.installMold(FoundryMoldItem.stackForId(2));rearCast.installMold(FoundryMoldItem.stackForId(2));
                var data=machine.saveWithoutMetadata();data.putString("recipe","null");data.put("rec",Mats.writeList(List.of(new MaterialStack(Mats.MAT_IRON,31))));
                data.put("was",Mats.writeList(List.of(new MaterialStack(Mats.MAT_IRON,31))));machine.load(data);
                CrucibleBlockEntity.serverTick(level,pos,machine.getBlockState(),machine);
                check(machine.getRecipeAmount()+frontCast.getAmount()==31&&machine.getWasteAmount()+rearCast.getAmount()==31,"both actual source pours conserve separate pools");
                check(frontCast.getAmount()>0&&rearCast.getAmount()>0,"forward recipe pool and rear waste reach real receivers");
                frontCast.clearMaterial();rearCast.clearMaterial();
                level.removeBlock(front,false);level.removeBlock(rear,false);
                int before=machine.getRecipeAmount()+machine.getWasteAmount();
                CrucibleBlockEntity.serverTick(level,pos,machine.getBlockState(),machine);
                check(machine.getRecipeAmount()+machine.getWasteAmount()==before,"absent recipients do not consume source molten material");
            }finally{machine.drainAllAsScraps();frontCast.clearMaterial();rearCast.clearMaterial();level.removeBlock(front,false);level.removeBlock(rear,false);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "metallurgyRetainedItems")
    public static void metallurgySevenExternalItemViewsCannotAlterRetiredInventories(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0; var failures = new ArrayList<String>();
        for (var block : List.of(ModBlocks.MACHINE_BLAST_FURNACE.get(), ModBlocks.MACHINE_ARC_FURNACE.get(),
                ModBlocks.MACHINE_ROTARY_FURNACE.get(), ModBlocks.MACHINE_STRAND_CASTER.get(), ModBlocks.MACHINE_CRUCIBLE.get(),
                ModBlocks.FOUNDRY_MOLD.get(), ModBlocks.FOUNDRY_BASIN.get())) {
            var pos = helper.absolutePos(new BlockPos(160000 + index++ * 48, 200, 160000));
            level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos); var views = new ArrayList<IItemHandler>();
            ItemStack offered = host instanceof ArcFurnaceBlockEntity ? new ItemStack(ModItems.ARC_ELECTRODE_GRAPHITE.get())
                    : host instanceof BlastFurnaceBlockEntity ? new ItemStack(Items.COAL) : new ItemStack(Items.IRON_INGOT);
            if (host instanceof FoundryCastingBlockEntity) {
                var data = host.saveWithoutMetadata(); var seed = new ItemStackHandler(2);
                var product = new ItemStack(Items.IRON_INGOT, 17); product.getOrCreateTag().putString("metal_io", "preserve");
                seed.setStackInSlot(1, product); HbmInventoryMenuHelper.saveLegacyItemsToTag(data, "items", seed); host.load(data);
            } else if (host instanceof StrandCasterBlockEntity caster) caster.getItems().setStackInSlot(1,new ItemStack(Items.IRON_INGOT,17));
            else if (host instanceof BlastFurnaceBlockEntity furnace) furnace.getItems().setStackInSlot(3,new ItemStack(Items.IRON_INGOT,17));
            if (host instanceof RotaryFurnaceBlockEntity rotary) {
                var facing = host.getBlockState().getValue(HorizontalMachineBlock.FACING); var rot = facing.getClockWise();
                var delegate = rotary.getLegacyProxyDelegate(pos.relative(facing,-1).relative(rot,-2));
                check(delegate != null,"source rotary hatch delegate exists");
                views.add(delegate.getCapability(ForgeCapabilities.ITEM_HANDLER,facing.getOpposite()).orElseThrow(AssertionError::new));
            } else for (var face : Direction.values()) views.add(host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new));
            int input = host instanceof BlastFurnaceBlockEntity ? 2 : 0;
            boolean outputOnly = host instanceof FoundryCastingBlockEntity || host instanceof StrandCasterBlockEntity;
            for (var view : views) {
                if (outputOnly) check(view.extractItem(0,1,true).getCount()==1,"live source product exists");
                else check(view.isItemValid(input,offered) && view.insertItem(input,offered.copy(),true).isEmpty(),"live source input accepts valid offer " + block);
            }
            var snapshot = host.saveWithoutMetadata().copy(); host.setRemoved(); boolean bad = false;
            for (var view : views) for(int slot=0;slot<view.getSlots();slot++) {
                bad |= view.isItemValid(slot,offered);
                bad |= !ItemStack.matches(offered,view.insertItem(slot,offered.copy(),true));
                bad |= !ItemStack.matches(offered,view.insertItem(slot,offered.copy(),false));
                bad |= !view.extractItem(slot,1,true).isEmpty(); bad |= !view.extractItem(slot,1,false).isEmpty();
            }
            if (bad || !snapshot.equals(host.saveWithoutMetadata())) failures.add(block.toString());
            if (host instanceof FoundryCastingBlockEntity cast) {cast.removeOutput();cast.removeMold();}
            else {var items=items(host);for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);}
            level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"retired metallurgy inventories must remain unchanged: "+failures); helper.succeed();
    }

    private static ItemStackHandler items(BlockEntity host) {
        if(host instanceof BlastFurnaceBlockEntity machine)return machine.getItems();
        if(host instanceof ArcFurnaceBlockEntity machine)return machine.getItems();
        if(host instanceof RotaryFurnaceBlockEntity machine)return machine.getItems();
        if(host instanceof StrandCasterBlockEntity machine)return machine.getItems();
        return ((CrucibleBlockEntity)host).getItems();
    }
    private static Consumer<PlayLevelSoundEvent.AtPosition> collectSound(Level level, SoundEvent sound,
            List<PlayLevelSoundEvent.AtPosition> events) {
        return event -> {
            if (event.getLevel() == level && event.getSound() != null && event.getSound().value() == sound) {
                events.add(event);
            }
        };
    }

    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}
    private static void equal(long expected,long actual,String message){check(expected==actual,message+": expected "+expected+", got "+actual);}
    private static BlockPos arcFurnaceSignalPos(ArcFurnaceBlockEntity furnace) {
        var facing = furnace.getBlockState().getValue(HorizontalMachineBlock.FACING);
        return furnace.getBlockPos().relative(facing, 2).relative(facing.getClockWise()).above();
    }

}
