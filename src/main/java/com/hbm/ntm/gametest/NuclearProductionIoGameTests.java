package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.BreedingReactorBlockEntity;
import com.hbm.ntm.blockentity.PWRControllerBlockEntity;
import com.hbm.ntm.blockentity.ZirnoxDestroyedBlockEntity;
import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModBlocks;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

@PrefixGameTestTemplate(false)
public final class NuclearProductionIoGameTests {
    private NuclearProductionIoGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingRootPhysicalViews", timeoutTicks = 400)
    public static void remainingRootPhysicalViewsPreserveResourceOwnersInEveryFacing(GameTestHelper helper) throws Exception {
        var fields = java.util.List.of("BASIC_MACHINE", "ELECTRIC_PRESS", "CONVEYOR_PRESS", "SIREN", "TESLA",
                "MACHINE_BATTERY", "MACHINE_FENSU", "MASS_STORAGE", "TURRET_CHEKHOV", "TURRET_FRIENDLY",
                "TURRET_JEREMY", "TURRET_RICHARD", "TURRET_TAUON", "TURRET_HOWARD", "TURRET_SENTRY",
                "TURRET_HOWARD_DAMAGED", "TURRET_SENTRY_DAMAGED", "TURRET_MAXWELL", "TURRET_ARTY", "TURRET_HIMARS", "TURRET_FRITZ",
                "MACHINE_RADAR", "MACHINE_RADAR_LARGE", "MACHINE_SATLINKER", "SAT_DOCK", "SOYUZ_LAUNCHER",
                "LAUNCH_PAD", "LAUNCH_PAD_LARGE", "LAUNCH_PAD_RUSTED", "LAUNCH_TABLE", "COMPACT_LAUNCHER",
                "ASSEMBLY_MACHINE", "CHEMICAL_PLANT", "ASSEMBLY_FACTORY", "CHEMICAL_FACTORY", "FLUID_TANK",
                "BAT9000", "BIG_ASS_TANK", "ORBUS", "BREEDING_REACTOR", "ICF_PRESS", "RADIOBOX", "TELEPORTER", "FORCE_FIELD");
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(660000, 190, 230000));
        int instances = 0, totalViews = 0;
        for (String field : fields) {
            var registered = (net.minecraftforge.registries.RegistryObject<?>) com.hbm.ntm.registry.ModBlockEntities.class.getField(field).get(null);
            var type = (net.minecraft.world.level.block.entity.BlockEntityType<?>) registered.get();
            for (var block : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues()) {
                if (!type.isValid(block.defaultBlockState())) continue;
                var property = block.getStateDefinition().getProperties().stream()
                        .filter(p -> p.getName().equals("facing") && p instanceof net.minecraft.world.level.block.state.properties.DirectionProperty)
                        .map(p -> (net.minecraft.world.level.block.state.properties.DirectionProperty) p).findFirst().orElse(null);
                var facings = property == null ? java.util.List.of(Direction.SOUTH) : property.getPossibleValues();
                for (Direction facing : facings) {
                    var state = block.defaultBlockState();
                    if (property != null) state = state.setValue(property, facing);
                    var layout = block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core ? core.getMultiblockLayout(state, level, pos) : null;
                    level.getChunkAt(pos);
                    if (layout != null) for (var offset : layout.checkOffsets()) {
                        level.getChunkAt(pos.offset(offset)); level.removeBlock(pos.offset(offset), false);
                    }
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)
                        placeable.completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
                    var host = level.getBlockEntity(pos);
                    String label = field + " " + block + " " + facing;
                    check(host != null && host.getType() == type, label + " registered host and full structure");
                    var cells = new java.util.LinkedHashSet<BlockPos>(); cells.add(pos);
                    if (layout != null) for (var offset : layout.offsets()) cells.add(pos.offset(offset));
                    var itemViews = new ArrayList<IItemHandler>();
                    var fluidViews = new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
                    var energyViews = new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
                    net.minecraftforge.items.ItemStackHandler raw = null;
                    try {
                        try { if (host.getClass().getMethod("getItems").invoke(host) instanceof net.minecraftforge.items.ItemStackHandler handler) raw = handler; }
                        catch (NoSuchMethodException ignored) { }
                        if (raw != null) for (int slot = 0; slot < raw.getSlots(); slot++) {
                            var seed = new ItemStack(Items.DIAMOND, Math.min(7, Math.max(1, raw.getSlotLimit(slot))));
                            seed.getOrCreateTag().putString("root_physical_io_owner", label); raw.setStackInSlot(slot, seed);
                        }
                        if (host instanceof com.hbm.ntm.energy.HbmEnergyHandler energy) energy.setPower(Math.min(100, energy.getMaxPower()));
                        if (host instanceof com.hbm.ntm.fluid.HbmFluidUser user) for (var tank : user.getAllTanks()) {
                            if (tank.getTankType() == com.hbm.ntm.fluid.HbmFluids.NONE) tank.setTankType(com.hbm.ntm.fluid.HbmFluids.WATER);
                            tank.setFill(Math.min(100, tank.getMaxFill()));
                        }
                        for (var cell : cells) {
                            var target = level.getBlockEntity(cell); if (target == null) continue;
                            for (Direction face : Direction.values()) {
                                target.getCapability(ForgeCapabilities.ITEM_HANDLER, face).ifPresent(itemViews::add);
                                target.getCapability(ForgeCapabilities.FLUID_HANDLER, face).ifPresent(fluidViews::add);
                                target.getCapability(ForgeCapabilities.ENERGY, face).ifPresent(energyViews::add);
                            }
                        }
                        totalViews += itemViews.size() + fluidViews.size() + energyViews.size();
                        var offer = new ItemStack(Items.IRON_INGOT, 3);
                        var water = new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 3);
                        var before = host.saveWithoutMetadata().copy();
                        for (var view : itemViews) for (int slot = 0; slot < view.getSlots(); slot++) {
                            view.insertItem(slot, offer.copy(), true); view.extractItem(slot, 3, true);
                        }
                        for (var view : fluidViews) {
                            view.fill(water.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                            view.drain(3, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE);
                        }
                        for (var view : energyViews) { view.receiveEnergy(3, true); view.extractEnergy(3, true); }
                        check(before.equals(host.saveWithoutMetadata()), label + " simulated core/proxy IO never moves resources");
                        host.setRemoved();
                        before = host.saveWithoutMetadata().copy();
                        for (var view : itemViews) for (int slot = 0; slot < view.getSlots(); slot++) {
                            check(ItemStack.matches(offer, view.insertItem(slot, offer.copy(), false)) && view.extractItem(slot, 3, false).isEmpty(), label + " retired proxy item refusal");
                        }
                        for (var view : fluidViews) check(view.fill(water.copy(), net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) == 0
                                && view.drain(3, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(), label + " retired proxy fluid refusal");
                        for (var view : energyViews) check(view.receiveEnergy(3, false) == 0 && view.extractEnergy(3, false) == 0, label + " retired proxy FE refusal");
                        check(before.equals(host.saveWithoutMetadata()), label + " retirement preserves exact owned resources");
                        instances++;
                    } finally {
                        if (raw != null) for (int slot = 0; slot < raw.getSlots(); slot++) raw.setStackInSlot(slot, ItemStack.EMPTY);
                        if (host instanceof com.hbm.ntm.fluid.HbmFluidUser user) for (var tank : user.getAllTanks()) tank.setFill(0);
                        level.removeBlock(pos, false);
                        if (layout != null) for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
                    }
                }
            }
        }
        System.out.println("REMAINING_ROOT_PHYSICAL_INSTANCES=" + instances + " VIEWS=" + totalViews);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingRootCapabilityLifecycle", timeoutTicks = 400)
    public static void remainingRootExternalViewsStayRetiredAndFreshViewsReopen(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX() + 610000,
                level.getMaxBuildHeight() - 100, helper.absolutePos(BlockPos.ZERO).getZ() + 210000);
        var fields = java.util.List.of("BASIC_MACHINE", "ELECTRIC_PRESS", "CONVEYOR_PRESS", "SIREN",
                "MK2_PILE_DEVICE", "MACHINE_BATTERY", "MACHINE_FENSU", "MASS_STORAGE", "TURRET_CHEKHOV",
                "TURRET_FRIENDLY", "TURRET_JEREMY", "TURRET_RICHARD", "TURRET_TAUON", "TURRET_HOWARD",
                "TURRET_SENTRY", "TURRET_MAXWELL", "TURRET_ARTY", "TURRET_HIMARS", "TURRET_FRITZ",
                "MACHINE_SATLINKER", "SAT_DOCK", "LAUNCH_PAD", "LAUNCH_PAD_LARGE", "LAUNCH_PAD_RUSTED",
                "LAUNCH_TABLE", "COMPACT_LAUNCHER", "ASSEMBLY_MACHINE", "CHEMICAL_PLANT", "ASSEMBLY_FACTORY",
                "CHEMICAL_FACTORY", "FLUID_TANK", "BAT9000", "BIG_ASS_TANK", "ORBUS", "BREEDING_REACTOR",
                "ICF_PRESS", "FORCE_FIELD", "LEGACY_LIGHT", "PNEUMATIC_STORAGE_CLUTTER", "PNEUMATIC_STORAGE_MONO");
        var failures = new java.util.TreeSet<String>();
        int variants = 0;
        for (String field : fields) {
            var registered = (net.minecraftforge.registries.RegistryObject<?>) com.hbm.ntm.registry.ModBlockEntities.class.getField(field).get(null);
            var type = (net.minecraft.world.level.block.entity.BlockEntityType<?>) registered.get();
            for (var block : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValues()) {
                if (!type.isValid(block.defaultBlockState())) continue;
                variants++;
                var state = block.defaultBlockState();
                var layout = block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core ? core.getMultiblockLayout(state, level, pos) : null;
                for (int x = -32; x <= 32; x += 16) for (int z = -32; z <= 32; z += 16) level.getChunkAt(pos.offset(x, 0, z));
                if (layout != null) for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                if (block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)
                    placeable.completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
                var host = level.getBlockEntity(pos);
                String label = field + ":" + net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(block);
                if (host == null && field.equals("LEGACY_LIGHT")) {
                    // LegacyLight's shared type accepts several state-only spotlights; only floodlight owns HE.
                    System.out.println("REMAINING_ROOT_NO_TILE_VARIANT " + label);
                    level.removeBlock(pos, false);
                    continue;
                }
                check(host != null, label + " current registered host exists");
                net.minecraftforge.items.ItemStackHandler raw = null;
                try {
                    try {
                        var value = host.getClass().getMethod("getItems").invoke(host);
                        if (value instanceof net.minecraftforge.items.ItemStackHandler handler) raw = handler;
                    } catch (NoSuchMethodException ignored) { }
                    if (raw != null) for (int slot = 0; slot < raw.getSlots(); slot++) {
                        var seed = new ItemStack(Items.DIAMOND, Math.min(7, Math.max(1, raw.getSlotLimit(slot))));
                        seed.getOrCreateTag().putString("root_io_owner", label);
                        raw.setStackInSlot(slot, seed);
                    }
                    if (host instanceof com.hbm.ntm.energy.HbmEnergyHandler energy) energy.setPower(Math.min(100, energy.getMaxPower()));
                    if (host instanceof com.hbm.ntm.fluid.HbmFluidUser user) for (var tank : user.getAllTanks()) {
                        if (tank.getTankType() == com.hbm.ntm.fluid.HbmFluids.NONE) tank.setTankType(com.hbm.ntm.fluid.HbmFluids.WATER);
                        tank.setFill(Math.min(100, tank.getMaxFill()));
                    }
                    var itemViews = new java.util.EnumMap<Direction, IItemHandler>(Direction.class);
                    var energyViews = new java.util.EnumMap<Direction, net.minecraftforge.energy.IEnergyStorage>(Direction.class);
                    var fluidViews = new java.util.EnumMap<Direction, net.minecraftforge.fluids.capability.IFluidHandler>(Direction.class);
                    for (Direction side : Direction.values()) {
                        host.getCapability(ForgeCapabilities.ITEM_HANDLER, side).ifPresent(v -> itemViews.put(side, v));
                        host.getCapability(ForgeCapabilities.ENERGY, side).ifPresent(v -> energyViews.put(side, v));
                        host.getCapability(ForgeCapabilities.FLUID_HANDLER, side).ifPresent(v -> fluidViews.put(side, v));
                    }
                    host.invalidateCaps();
                    for (int phase = 0; phase < 2; phase++) {
                        if (phase == 1) host.reviveCaps();
                        var before = host.saveWithoutMetadata().copy();
                        for (var view : itemViews.values()) for (int slot = 0; slot < view.getSlots(); slot++) {
                            var offer = new ItemStack(Items.IRON_INGOT, 3);
                            if (!ItemStack.matches(offer, view.insertItem(slot, offer.copy(), true))
                                    || !ItemStack.matches(offer, view.insertItem(slot, offer.copy(), false))
                                    || !view.extractItem(slot, 1, true).isEmpty() || !view.extractItem(slot, 1, false).isEmpty())
                                failures.add(label + " old item view active phase=" + phase);
                        }
                        for (var view : energyViews.values()) if (view.receiveEnergy(3, true) != 0 || view.receiveEnergy(3, false) != 0
                                || view.extractEnergy(3, true) != 0 || view.extractEnergy(3, false) != 0)
                            failures.add(label + " old FE view active phase=" + phase);
                        for (var view : fluidViews.values()) {
                            var sample = new net.minecraftforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 3);
                            if (view.fill(sample, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE) != 0
                                    || view.fill(sample, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) != 0
                                    || !view.drain(3, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE).isEmpty()
                                    || !view.drain(3, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty())
                                failures.add(label + " old fluid view active phase=" + phase);
                        }
                        if (!before.equals(host.saveWithoutMetadata())) failures.add(label + " retired actions changed resources phase=" + phase);
                    }
                    for (Direction side : itemViews.keySet()) if (!host.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent()) failures.add(label + " no fresh item view");
                    for (Direction side : energyViews.keySet()) if (!host.getCapability(ForgeCapabilities.ENERGY, side).isPresent()) failures.add(label + " no fresh FE view");
                    for (Direction side : fluidViews.keySet()) if (!host.getCapability(ForgeCapabilities.FLUID_HANDLER, side).isPresent()) failures.add(label + " no fresh fluid view");
                } finally {
                    if (raw != null) for (int slot = 0; slot < raw.getSlots(); slot++) raw.setStackInSlot(slot, ItemStack.EMPTY);
                    if (host instanceof com.hbm.ntm.fluid.HbmFluidUser user) for (var tank : user.getAllTanks()) tank.setFill(0);
                    level.removeBlock(pos, false);
                    if (layout != null) for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
                }
                System.out.println("REMAINING_ROOT_LIFECYCLE " + label);
            }
        }
        for (String failure : failures) System.out.println("REMAINING_ROOT_LIFECYCLE_FAILURE " + failure);
        System.out.println("REMAINING_ROOT_LIFECYCLE_VARIANTS=" + variants);
        check(failures.isEmpty(), "Root external lifecycle failures: " + failures);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingMachineEnergyLifetime")
    public static void sharedMachineEnergyViewsRetireAcrossInvalidationAndRevival(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(16, 8, 16));
        var failures = new ArrayList<String>();
        int index = 0;
        for (var block : java.util.List.of(ModBlocks.MACHINE_EPRESS.get(), ModBlocks.MACHINE_PYROOVEN.get(),
                ModBlocks.MACHINE_TURBINEGAS.get())) {
            var pos = origin.east(index++ * 20);
            level.getChunkAt(pos);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            var energy = (com.hbm.ntm.energy.HbmEnergyHandler) host;
            boolean input = block != ModBlocks.MACHINE_TURBINEGAS.get();
            energy.setPower(input ? 0 : 100);
            var old = host.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(AssertionError::new);
            long before = energy.getPower();
            int simulated = input ? old.receiveEnergy(7, true) : old.extractEnergy(7, true);
            check(simulated == 7 && energy.getPower() == before, "live FE simulation keeps authority " + block);
            int transferred = input ? old.receiveEnergy(7, false) : old.extractEnergy(7, false);
            check(transferred == 7 && energy.getPower() == before + (input ? 7 : -7), "live FE transfer " + block);
            try {
                host.invalidateCaps();
                before = energy.getPower();
                int retiredSimulation = input ? old.receiveEnergy(11, true) : old.extractEnergy(11, true);
                int retiredActual = input ? old.receiveEnergy(11, false) : old.extractEnergy(11, false);
                if (retiredSimulation != 0 || retiredActual != 0 || energy.getPower() != before
                        || (input ? old.canReceive() : old.canExtract())) failures.add(block + " cached FE remains active after invalidation");
                energy.setPower(input ? 20 : 100);
                host.reviveCaps();
                before = energy.getPower();
                int revivedOld = input ? old.receiveEnergy(13, false) : old.extractEnergy(13, false);
                if (revivedOld != 0 || energy.getPower() != before) failures.add(block + " retired FE reopens after reviveCaps");
                var fresh = host.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElse(null);
                if (fresh == null) failures.add(block + " fresh FE is absent after reviveCaps");
                else {
                    int freshAmount = input ? fresh.receiveEnergy(17, false) : fresh.extractEnergy(17, false);
                    if (freshAmount != 17) failures.add(block + " fresh FE rejects live transfer after reviveCaps");
                }
            } finally {
                level.removeBlock(pos, false);
            }
        }
        check(failures.isEmpty(), "Machine FE lifecycle: " + failures);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedVolcanoFinite")
    public static void classifiedVolcanoTenModesKeepSourceLavaShellTimerTransitionsAndGlassMelting(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();int index=0;var particles=new java.util.ArrayList<com.hbm.ntm.entity.projectile.ShrapnelEntity>();java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observer=e->{if(e.getLevel()==level&&e.getEntity() instanceof com.hbm.ntm.entity.projectile.ShrapnelEntity debris)particles.add(debris);};net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);var type=com.hbm.ntm.blockentity.LegacyVolcanoCoreBlockEntity.class;var surround=type.getDeclaredMethod("surroundLava",net.minecraft.world.level.Level.class,BlockPos.class,net.minecraft.world.level.block.state.BlockState.class);surround.setAccessible(true);var blobs=type.getDeclaredMethod("spawnBlobs",net.minecraft.world.level.Level.class,BlockPos.class,net.minecraft.world.level.block.state.BlockState.class);blobs.setAccessible(true);var melt=type.getDeclaredMethod("meltSurface",net.minecraft.world.level.Level.class,BlockPos.class,net.minecraft.world.level.block.state.BlockState.class,int.class,double.class,double.class);melt.setAccessible(true);
        try{for(var block:java.util.List.of(ModBlocks.VOLCANO_CORE.get(),ModBlocks.VOLCANO_RAD_CORE.get()))for(int mode=0;mode<5;mode++){
            var pos=helper.absolutePos(new BlockPos(106600+index++*16,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState().setValue(com.hbm.ntm.block.LegacyVolcanoCoreBlock.MODE,mode);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.LegacyVolcanoCoreBlockEntity)level.getBlockEntity(pos);var seed=new net.minecraft.nbt.CompoundTag();seed.putInt("timer",mode==1?71998:mode==2||mode==3?286:8);host.load(seed);com.hbm.ntm.blockentity.LegacyVolcanoCoreBlockEntity.serverTick(level,pos,state,host);equal(seed.getInt("timer")+1,host.saveWithoutMetadata().getInt("timer"),"source phase beforeevery10tick eruption");var fresh=new com.hbm.ntm.blockentity.LegacyVolcanoCoreBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());equal(host.saveWithoutMetadata().getInt("timer"),fresh.saveWithoutMetadata().getInt("timer"),"source partialphase disk exactly");var lava=block==ModBlocks.VOLCANO_CORE.get()?ModBlocks.VOLCANIC_LAVA_BLOCK.get():ModBlocks.RAD_LAVA_BLOCK.get();if(mode==1||mode==2||mode==3){com.hbm.ntm.blockentity.LegacyVolcanoCoreBlockEntity.serverTick(level,pos,state,host);check(level.getBlockState(pos).is(lava),"source period boundary converts retiredcore to correctlava");if(mode==2||mode==3)check(level.getBlockState(pos.above()).is(block),"source growing mode movescoreoneup");}surround.invoke(host,level,pos,state);for(var target:BlockPos.betweenClosed(pos.offset(-1,-1,-1),pos.offset(1,1,1)))if(!target.equals(pos))check(level.getBlockState(target).is(lava),"source26point correct lavafamily");if(mode!=4){particles.clear();blobs.invoke(host,level,pos,state);equal(3,particles.size(),"source three volcanicfragments");particles.forEach(net.minecraft.world.entity.Entity::discard);}for(var target:BlockPos.betweenClosed(pos.offset(-1,-1,-1),pos.offset(1,2,1)))level.removeBlock(target,false);
        }
            var pos=helper.absolutePos(new BlockPos(106900,180,98000));level.getChunkAt(pos);var state=ModBlocks.VOLCANO_CORE.get().defaultBlockState();var host=new com.hbm.ntm.blockentity.LegacyVolcanoCoreBlockEntity(pos,state);host.setLevel(level);level.setBlock(pos.below(2),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.removeBlock(pos.below(),false);level.setBlock(pos,net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(),Block.UPDATE_ALL);melt.invoke(host,level,pos,state,1,0D,0D);check(level.getBlockState(pos).isAir(),"source nonnormal glass removed notconverted lava; actual="+level.getBlockState(pos));level.removeBlock(pos.below(2),false);
        }finally{net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);particles.forEach(net.minecraft.world.entity.Entity::discard);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedGlyphidFinite")
    public static void classifiedGlyphidSpawnerKeepsInitialFlagCooldownAndEightSourceSpawnFamilies(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(107000,180,98000));level.getChunkAt(pos);var state=ModBlocks.GLYPHID_SPAWNER.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.GlyphidSpawnerBlockEntity)level.getBlockEntity(pos);check(host!=null,"registeredsource glyphid carrier");long time=level.getGameTime();double cap=com.hbm.ntm.config.RadiationConfig.GLYPHID_SPAWN_MAX.get();var make=host.getClass().getDeclaredMethod("createSwarm",net.minecraft.world.level.Level.class,float.class,int.class);make.setAccessible(true);
        try{com.hbm.ntm.config.RadiationConfig.GLYPHID_SPAWN_MAX.set(0D);com.hbm.config.MobConfig.syncFromModern();check(host.saveWithoutMetadata().getBoolean("initialSpawn"),"new sourceinitialtrue");com.hbm.ntm.blockentity.GlyphidSpawnerBlockEntity.serverTick(level,pos,state,host);check(!host.saveWithoutMetadata().getBoolean("initialSpawn"),"source attempt consumesinitial even blockedglobalcap");var fresh=new com.hbm.ntm.blockentity.GlyphidSpawnerBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());check(!fresh.saveWithoutMetadata().getBoolean("initialSpawn"),"fresh no replayfirstswarm");((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time-time%com.hbm.config.MobConfig.swarmCooldown+1);com.hbm.ntm.blockentity.GlyphidSpawnerBlockEntity.serverTick(level,pos,state,fresh);check(!fresh.saveWithoutMetadata().getBoolean("initialSpawn"),"noncooldowntick preservesphase");
            for(int subtype=0;subtype<3;subtype++){@SuppressWarnings("unchecked")var swarm=(java.util.List<com.hbm.entity.mob.glyphid.EntityGlyphid>)make.invoke(host,level,0F,subtype);check(!swarm.isEmpty(),"source baseline swarm haseligible carrier");for(var glyphid:swarm)equal(subtype,glyphid.getSubtype(),"source subtype assigned to each swarmmember");}
        }finally{com.hbm.ntm.config.RadiationConfig.GLYPHID_SPAWN_MAX.set(cap);com.hbm.config.MobConfig.syncFromModern();((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedDestroyedRadiation", timeoutTicks = 100)
    public static void classifiedDestroyedCoreUsesSourceInverseSquareRadiationAndCooledDiskState(GameTestHelper helper) {
        var level = helper.getLevel();
        // Build both rows traversed by the eye ray independently of terrain and the template's origin.
        var pos = helper.absolutePos(new BlockPos(3, 0, 3)).atY(level.getMaxBuildHeight() - 16);
        var path = BlockPos.betweenClosedStream(pos.east(), pos.east(8).above()).map(BlockPos::immutable).toList();
        var original = path.stream().map(level::getBlockState).toList();
        for (var cell : path) level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        var state = ModBlocks.ZIRNOX_DESTROYED.get().defaultBlockState();
        var host = new ZirnoxDestroyedBlockEntity(pos, state);
        host.setLevel(level);
        var cow = EntityType.COW.create(level);
        check(cow != null, "destroyed core radiation target");
        cow.setNoAi(true);
        cow.setNoGravity(true);
        cow.setPos(pos.getX() + 8.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        check(level.addFreshEntity(cow), "target entered the level");
        helper.runAfterDelay(2, () -> {
            try {
                for (int i = 1; i <= 8; i++) {
                    check(level.isEmptyBlock(pos.east(i)) && level.isEmptyBlock(pos.east(i).above()),
                            "unobstructed test ray at offset " + i);
                }
                double dy = cow.getEyeY() - (pos.getY() + 0.5D);
                double distanceSquared = 64.0D + dy * dy;
                host.setOnFire(false);
                HbmLivingProperties.setRadiation(cow, 0);
                ZirnoxDestroyedBlockEntity.serverTick(level, pos, state, host);
                double expected = 75_000.0D / distanceSquared;
                check(Math.abs(HbmLivingProperties.getRadiation(cow) - expected) < 0.01D,
                        "cooled dose in air expected " + expected + " got " + HbmLivingProperties.getRadiation(cow));
                var fresh = new ZirnoxDestroyedBlockEntity(pos, state);
                fresh.load(host.saveWithoutMetadata());
                check(!fresh.isOnFire(), "cooled state on disk");
                var client = new ZirnoxDestroyedBlockEntity(pos, state);
                client.handleUpdateTag(host.getUpdateTag());
                check(!client.isOnFire(), "cooled state in initial update");

                // The last five samples are in the upper row. Clearing only the lower row loses this shielding.
                for (int i = 4; i <= 8; i++) {
                    level.setBlock(pos.east(i).above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                double resistance = 5 * Blocks.STONE.getExplosionResistance();
                for (boolean burning : new boolean[] {false, true}) {
                    host.setOnFire(burning);
                    HbmLivingProperties.setRadiation(cow, 0);
                    ZirnoxDestroyedBlockEntity.serverTick(level, pos, state, host);
                    expected = (burning ? 500_000.0D : 75_000.0D) / resistance / distanceSquared;
                    check(Math.abs(HbmLivingProperties.getRadiation(cow) - expected) < 0.01D,
                            "shielded dose expected " + expected + " got " + HbmLivingProperties.getRadiation(cow));
                }
                helper.succeed();
            } catch (AssertionError failure) {
                helper.fail(failure.getMessage());
            } finally {
                cow.discard();
                for (int i = 0; i < path.size(); i++) {
                    level.setBlock(path.get(i), original.get(i), Block.UPDATE_CLIENTS);
                }
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxRayBoundary", timeoutTicks = 240)
    public static void zirnoxRemnantRayWaitsForShieldingAndReadsEachChunk(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(1_871_880, level.getMaxBuildHeight() - 16, 1_208_008);
        var target = pos.east(96);
        var middle = pos.east(40);
        var chunk = new net.minecraft.world.level.ChunkPos(target);
        level.setChunkForced(chunk.x, chunk.z, true);
        helper.runAfterDelay(220, () -> {
            level.setChunkForced(chunk.x, chunk.z, false);
            helper.fail("remote Zirnox target chunk was not ready");
        });
        helper.onEachTick(() -> {
            if (!level.areEntitiesLoaded(chunk.toLong())) return;
            var cow = EntityType.COW.create(level);
            try {
                level.getChunkAt(pos);
                check(cow != null, "Zirnox ray target");
                cow.setNoAi(true);
                cow.setNoGravity(true);
                cow.setPos(target.getX() + 0.5D, target.getY() + 0.5D - cow.getEyeHeight(), target.getZ() + 0.5D);
                check(level.addFreshEntity(cow), "loaded target");
                var state = ModBlocks.ZIRNOX_DESTROYED.get().defaultBlockState();
                var host = new ZirnoxDestroyedBlockEntity(pos, state);
                host.setOnFire(false);
                host.setLevel(level);
                HbmLivingProperties.setRadiation(cow, 0);
                check(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, middle), "unloaded middle chunk");
                ZirnoxDestroyedBlockEntity.serverTick(level, pos, state, host);
                check(HbmLivingProperties.getRadiation(cow) == 0
                        && !com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, middle), "no guessed air or chunk load");

                for (int x = 0; x <= 96; x += 16) level.getChunkAt(pos.east(x));
                double expected = 75_000.0D / (96 * 96);
                ZirnoxDestroyedBlockEntity.serverTick(level, pos, state, host);
                check(Math.abs(HbmLivingProperties.getRadiation(cow) - expected) < 0.001D, "complete air path");
                var old = level.getBlockState(middle);
                try {
                    level.setBlock(middle, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    HbmLivingProperties.setRadiation(cow, 0);
                    ZirnoxDestroyedBlockEntity.serverTick(level, pos, state, host);
                    expected /= Blocks.STONE.getExplosionResistance();
                    check(Math.abs(HbmLivingProperties.getRadiation(cow) - expected) < 0.001D,
                            "stone at first block of intermediate chunk takes effect next tick");
                } finally {
                    level.setBlock(middle, old, Block.UPDATE_CLIENTS);
                }
                helper.succeed();
            } catch (AssertionError failure) {
                helper.fail(failure.getMessage());
            } finally {
                if (cow != null) cow.discard();
                level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedWorldFlow")
    public static void classifiedSlagFlowsDownMergesAndSpreadsWithoutCreatingMaterial(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(106200,180,98000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var block=(com.hbm.ntm.block.FoundrySlagBlock)ModBlocks.FOUNDRY_SLAG.get();var state=block.defaultBlockState();var mat=com.hbm.inventory.material.Mats.MAT_COPPER;int max=com.hbm.ntm.blockentity.FoundrySlagBlockEntity.MAX_AMOUNT;
        try{level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.blockentity.FoundrySlagBlockEntity)level.getBlockEntity(pos)).addMaterial(mat,37);block.tick(state,level,pos,level.random);check(level.getBlockState(pos).isAir(),"source gravity moves owning slagblock");var below=(com.hbm.ntm.blockentity.FoundrySlagBlockEntity)level.getBlockEntity(pos.below());equal(37,below.getAmount(),"source gravity exact37");level.setBlock(pos,state,Block.UPDATE_ALL);var top=(com.hbm.ntm.blockentity.FoundrySlagBlockEntity)level.getBlockEntity(pos);top.addMaterial(mat,37);below.addMaterial(mat,max-47);block.tick(state,level,pos,level.random);equal(max,below.getAmount(),"merge only remaining10 capacity");equal(27,top.getAmount(),"source merge leaves27 owned above");
            level.removeBlock(pos,false);level.removeBlock(pos.below(),false);level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);for(var face:Direction.Plane.HORIZONTAL)level.removeBlock(pos.relative(face),false);level.setBlock(pos,state,Block.UPDATE_ALL);top=(com.hbm.ntm.blockentity.FoundrySlagBlockEntity)level.getBlockEntity(pos);top.addMaterial(mat,max);block.tick(state,level,pos,level.random);long sum=top.getAmount();for(var face:Direction.Plane.HORIZONTAL){var spread=(com.hbm.ntm.blockentity.FoundrySlagBlockEntity)level.getBlockEntity(pos.relative(face));check(spread!=null&&spread.getMaterialType()==mat,"allfour source sideways material");sum+=spread.getAmount();}equal(max,sum,"source sideways transfer conservesexacttotal");var fresh=new com.hbm.ntm.blockentity.FoundrySlagBlockEntity(pos,state);fresh.load(top.saveWithoutMetadata());check(fresh.getAmount()==top.getAmount()&&fresh.getMaterialType()==mat,"source mat/amount freshdisk");var client=new com.hbm.ntm.blockentity.FoundrySlagBlockEntity(pos,state);client.handleUpdateTag(top.getUpdateTag());equal(top.getAmount(),client.getAmount(),"slag fullstate initialsync");
        }finally{for(var target:BlockPos.betweenClosed(pos.offset(-2,-2,-2),pos.offset(2,1,2)))level.removeBlock(target,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedGeysirCycle")
    public static void classifiedGeysirUsesOldToggleStateAndOnlyRunsWithOpenTop(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(106300,180,98000));level.getChunkAt(pos);var state=ModBlocks.GEYSIR_CHLORINE.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.LegacyGeysirBlockEntity)level.getBlockEntity(pos);var timer=host.getClass().getDeclaredField("timer");timer.setAccessible(true);var clouds=new java.util.ArrayList<com.hbm.entity.particle.EntityOrangeFX>();java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> watch=e->{if(e.getLevel()==level&&e.getEntity() instanceof com.hbm.entity.particle.EntityOrangeFX cloud)clouds.add(cloud);};net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(watch);
        try{level.setBlock(pos.above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);com.hbm.ntm.blockentity.LegacyGeysirBlockEntity.tick(level,pos,state,host);equal(0,timer.getInt(host),"closedtop freezes sessiontimer");level.removeBlock(pos.above(),false);com.hbm.ntm.blockentity.LegacyGeysirBlockEntity.tick(level,pos,state,host);equal(20,timer.getInt(host),"inactive state selects20 beforetoggle");check(level.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)&&clouds.isEmpty(),"toggling on still executes oldinactive state");var active=level.getBlockState(pos);com.hbm.ntm.blockentity.LegacyGeysirBlockEntity.tick(level,pos,active,host);equal(3,clouds.size(),"source active emits3clouds");check(Math.abs(clouds.get(0).getDeltaMovement().y-19*.3D)<1E-9,"source plume velocity derives countdown19");for(int i=0;i<19;i++)com.hbm.ntm.blockentity.LegacyGeysirBlockEntity.tick(level,pos,level.getBlockState(pos),host);check(!level.getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)&&timer.getInt(host)>=400&&timer.getInt(host)<=499,"source oldactive chooses400..499 then off");var fresh=new com.hbm.ntm.blockentity.LegacyGeysirBlockEntity(pos,level.getBlockState(pos));fresh.load(host.saveWithoutMetadata());equal(0,timer.getInt(fresh),"source no world timer persistence");}finally{net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(watch);clouds.forEach(net.minecraft.world.entity.Entity::discard);level.removeBlock(pos,false);level.removeBlock(pos.above(),false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedVineAndReeds")
    public static void classifiedVineReedsAndPlatemetalKeepSourceStateAndCurrentShearLoot(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(106400,180,98000));level.getChunkAt(pos);var vine=(com.hbm.ntm.block.PhosphorVineBlock)ModBlocks.VINE_PHOSPHOR.get();var state=vine.defaultBlockState();level.setBlock(pos.above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,state,Block.UPDATE_ALL);var item=new net.minecraft.world.entity.item.ItemEntity(level,pos.getX(),pos.getY(),pos.getZ(),new ItemStack(Items.DIRT));item.setDeltaMovement(2,4,-6);item.fallDistance=17;vine.entityInside(state,level,pos,item);check(item.getDeltaMovement().equals(new net.minecraft.world.phys.Vec3(1,2,-3))&&item.fallDistance==0,"source vine halvesxyz and clears fall");var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var drops=vine.onSheared(player,new ItemStack(Items.SHEARS),level,pos,0);equal(1,drops.stream().filter(a->a.is(vine.asItem())).mapToInt(ItemStack::getCount).sum(),"source shear self1 throughcurrentloot");var manager=level.getServer().getLootData();var field=java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields()).filter(f->java.util.Map.class.isAssignableFrom(f.getType())&&f.getGenericType().getTypeName().contains("LootDataId")).findFirst().orElseThrow();field.setAccessible(true);Object previous=field.get(manager);try{@SuppressWarnings("unchecked")var replacement=new java.util.HashMap<>((java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>,Object>)previous);replacement.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE,vine.getLootTable()),net.minecraft.world.level.storage.loot.LootTable.EMPTY);field.set(manager,replacement);check(vine.onSheared(player,new ItemStack(Items.SHEARS),level,pos,0).isEmpty(),"empty currentloot shear override has no Javafallback");}finally{field.set(manager,previous);}level.removeBlock(pos.above(),false);check(level.getBlockState(pos).isAir(),"source losttopsupport disappears");
        var reeds=ModBlocks.PLANT_REEDS.get();for(int i=1;i<=4;i++)level.setBlock(pos.below(i),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,reeds.defaultBlockState(),Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.LegacyReedsBlockEntity)level.getBlockEntity(pos);equal(4,host.waterDepth(),"source continuouswaterdepth4");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);check(level.getBlockState(pos).isAir(),"source reeds losewater disappear withoutfalsecrop; actual="+level.getBlockState(pos));for(int i=1;i<=4;i++)level.removeBlock(pos.below(i),false);
        var plate=ModBlocks.PLATEMETAL.get();for(int variant=0;variant<15;variant++){var ps=plate.defaultBlockState().setValue(com.hbm.ntm.block.PlatemetalBlock.VARIANT,variant);level.setBlock(pos,ps,Block.UPDATE_ALL);var clone=plate.getCloneItemStack(level,pos,ps);check(clone.getTag()!=null&&clone.getTag().getInt(com.hbm.ntm.item.LegacyStateBlockItem.TAG_VARIANT)==variant,"source eachplate clonevariant");var loot=Block.getDrops(ps,level,pos,level.getBlockEntity(pos));check(loot.size()==1&&loot.get(0).getTag()!=null&&loot.get(0).getTag().getInt(com.hbm.ntm.item.LegacyStateBlockItem.TAG_VARIANT)==variant,"source eachplate currentloot variant");}level.setBlock(pos.east(),plate.defaultBlockState().setValue(com.hbm.ntm.block.PlatemetalBlock.VARIANT,3),Block.UPDATE_ALL);check(!com.hbm.ntm.block.RedWireCoatedCt.compute(level,pos,level.getBlockState(pos)).isFaceVisible(Direction.EAST),"sameplate differentcolor connects CT");level.removeBlock(pos.east(),false);level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedRootSnapshotRepro")
    public static void classifiedBedrockAndDestroyedCoreSnapshotsCarryAuthoritativeState(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(106000,180,98000));var state=ModBlocks.ORE_BEDROCK.get().defaultBlockState();var host=new com.hbm.ntm.blockentity.BedrockOreDepositBlockEntity(pos,state);var resource=new ItemStack(ModItems.BEDROCK_ORE_BASE.get(),7);resource.getOrCreateTag().putString("deposit","template-not-cargo");host.configure(resource,com.hbm.ntm.fluid.HbmFluids.WATER,137,4,0x123456,7);var client=new com.hbm.ntm.blockentity.BedrockOreDepositBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check(ItemStack.matches(resource,client.getResource())&&client.getRequiredFluidAmount()==137&&client.getTier()==4&&client.getShape()==7,"source bedrock initial packet carries resource/acid/tier/color/shape");var disk=new com.hbm.ntm.blockentity.BedrockOreDepositBlockEntity(pos,state);disk.load(host.saveWithoutMetadata());check(ItemStack.matches(resource,disk.getResource()),"fresh actual deposit template NBT");var cold=new com.hbm.ntm.blockentity.ZirnoxDestroyedBlockEntity(pos,ModBlocks.ZIRNOX_DESTROYED.get().defaultBlockState());cold.setOnFire(false);var coldClient=new com.hbm.ntm.blockentity.ZirnoxDestroyedBlockEntity(pos,cold.getBlockState());coldClient.handleUpdateTag(cold.getUpdateTag());check(!coldClient.isOnFire(),"source protected cooled destroyedcore initial snapshot");coldClient.onDataPacket(null,cold.getUpdatePacket());check(!coldClient.isOnFire(),"cooled core BE packet remains cooled");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "classifiedBedrockCreativeRepro")
    public static void classifiedBedrockCreativeControlsConfigureWithoutConsumingHeldResources(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(106050,180,98000));level.getChunkAt(pos);var state=ModBlocks.ORE_BEDROCK.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.BedrockOreDepositBlockEntity)level.getBlockEntity(pos);var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);boolean priorCreative=player.getAbilities().instabuild;var priorHeld=player.getMainHandItem().copy();var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false);
        try{player.getAbilities().instabuild=true;player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(ModItems.DRILLBIT_FERRO.get()));state.getBlock().use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);equal(5,host.getTier(),"source creative drillbit tier control");var acid=new ItemStack(Items.WATER_BUCKET);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,acid);state.getBlock().use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);check(host.getRequiredFluid()==com.hbm.ntm.fluid.HbmFluids.WATER&&host.getRequiredFluidAmount()==1000&&player.getMainHandItem().is(Items.WATER_BUCKET),"source creative fullcontainer requirement copy no debit");var held=new ItemStack(Items.DIRT,17);held.getOrCreateTag().putString("template","source");player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,held);state.getBlock().use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);check(ItemStack.matches(held,host.getResource())&&player.getMainHandItem().getCount()==17,"source creative arbitraryresource template copy no debit");player.getAbilities().instabuild=false;player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.STONE));state.getBlock().use(state,level,pos,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);check(ItemStack.matches(held,host.getResource()),"source survival cannot edit deposit");}finally{player.getAbilities().instabuild=priorCreative;player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,priorHeld);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreConsoleActualControl")
    public static void noncoreConsoleSelectedControlCommandsReachActualColumnAndStopAfterTeardown(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 18, 2));
        var block = (com.hbm.ntm.block.RBMKConsoleBlock) ModBlocks.RBMK_CONSOLE.get();
        var state = block.defaultBlockState();
        RBMKConsoleGameTests.placeFormedConsole(level, pos, state);
        var console = (com.hbm.ntm.blockentity.RBMKConsoleBlockEntity) level.getBlockEntity(pos);
        var columnPos = pos.east(12);
        var column = RBMKFluidGameTests.placeColumn(level, columnPos, ModBlocks.RBMK_CONTROL);
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        try {
            check(console != null && console.setTarget(columnPos), "actual complete console links real control column");
            var control = new net.minecraft.nbt.CompoundTag();
            control.putDouble("level", .375D);
            control.putInt("sel_0", 112);
            console.handleClientControl(player, control);
            check(column.controlState().targetLevel() == .375D,
                    "source selected center level reaches only actual manual control");
            var color = new net.minecraft.nbt.CompoundTag();
            color.putByte("assignColor", (byte) 2);
            color.putIntArray("cols", new int[] {112});
            console.handleClientControl(player, color);
            equal(2, column.color().ordinal(), "source selected color assignment reaches manual column");
            var fresh = new com.hbm.ntm.blockentity.RBMKConsoleBlockEntity(pos, state);
            fresh.load(console.saveWithoutMetadata());
            check(fresh.target().equals(columnPos), "fresh console preserves target configuration");
            level.removeBlock(pos, false);
            control.putDouble("level", .75D);
            console.handleClientControl(player, control);
            check(column.controlState().targetLevel() == .375D, "retired console cannot retarget live control rods");
        } finally {
            level.removeBlock(pos, false);
            level.removeBlock(columnPos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreGeigerLogic")
    public static void noncoreGeigerSamplesEveryTenTicksButComparatorReadsCurrentSourceRadiation(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(105600,180,98000));level.getChunkAt(pos);var state=ModBlocks.GEIGER.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.GeigerBlockEntity)level.getBlockEntity(pos);float old=com.hbm.handler.radiation.ChunkRadiationManager.getRadiation(level,pos);
        try{com.hbm.handler.radiation.ChunkRadiationManager.setRadiation(level,pos,2.5F);for(int tick=0;tick<9;tick++)com.hbm.ntm.blockentity.GeigerBlockEntity.tick(level,pos,state,host);check("0".equals(host.provideRORValue("VAL:rad")),"source ROR retains sample untiltick10");com.hbm.ntm.blockentity.GeigerBlockEntity.tick(level,pos,state,host);check("3".equals(host.provideRORValue("VAL:rad")),"source tick10 ceiling sample");equal(1,state.getAnalogOutputSignal(level,pos),"source comparator ceil currentrad/5");com.hbm.handler.radiation.ChunkRadiationManager.setRadiation(level,pos,11.25F);equal(3,state.getAnalogOutputSignal(level,pos),"comparator reads changed world radiation without waiting");check("3".equals(host.provideRORValue("VAL:rad")),"ROR uses cached source sample");var disk=host.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.GeigerBlockEntity(pos,state);fresh.load(disk);check("0".equals(fresh.provideRORValue("VAL:rad"))&&!disk.contains("timer")&&!disk.contains("ticker"),"source no persistent sample or cadence");for(int tick=0;tick<10;tick++)com.hbm.ntm.blockentity.GeigerBlockEntity.tick(level,pos,state,host);check("12".equals(host.provideRORValue("VAL:rad")),"next sample uses current chunk rad");for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source geiger no material ports");}finally{com.hbm.handler.radiation.ChunkRadiationManager.setRadiation(level,pos,old);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreDeconLogic", timeoutTicks = 100)
    public static void noncoreDeconClearsActualContaminationAndHalfRadOnlyInsideSourceBox(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(3,3,3));var state=ModBlocks.DECON.get().defaultBlockState();var host=new com.hbm.ntm.blockentity.DeconBlockEntity(pos,state);host.setLevel(level);var inside=net.minecraft.world.entity.EntityType.COW.create(level);var outside=net.minecraft.world.entity.EntityType.COW.create(level);check(inside!=null&&outside!=null,"source decon actualentities create");inside.setNoAi(true);outside.setNoAi(true);inside.setPos(pos.getX()+.5D,pos.getY()+.2D,pos.getZ()+.5D);outside.setPos(pos.getX()+3.5D,pos.getY()+.2D,pos.getZ()+.5D);level.addFreshEntity(inside);level.addFreshEntity(outside);
        helper.runAfterDelay(2,()->{try{for(var entity:java.util.List.of(inside,outside)){com.hbm.ntm.player.HbmLivingProperties.setRadiation(entity,17F);com.hbm.ntm.player.HbmLivingProperties.addCont(entity,3F,100,false);entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.hbm.ntm.registry.ModEffects.RADIATION.get(),100,0));}com.hbm.ntm.blockentity.DeconBlockEntity.tick(level,pos,state,host);check(com.hbm.ntm.player.HbmLivingProperties.getRadiation(inside)==16.5F&&com.hbm.ntm.player.HbmLivingProperties.getContaminationCount(inside)==0&&!inside.hasEffect(com.hbm.ntm.registry.ModEffects.RADIATION.get()),"source decon exact-.5+clearcont+removeeffect");check(com.hbm.ntm.player.HbmLivingProperties.getRadiation(outside)==17F&&com.hbm.ntm.player.HbmLivingProperties.getContaminationCount(outside)==1,"outside sourcebox unchanged");var fresh=new com.hbm.ntm.blockentity.DeconBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());check(!fresh.getCapability(ForgeCapabilities.ENERGY).isPresent()&&!fresh.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent(),"source pureeffect carrier no hidden resource authority");helper.succeed();}catch(Throwable error){helper.fail(error.getMessage()==null?error.toString():error.getMessage());}finally{inside.discard();outside.discard();}});
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreRadioboxEffects", timeoutTicks = 100)
    public static void noncoreRadioboxDebitsExactTickAndOnlyHitsEligibleEnemiesInSourceBounds(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(3,3,3));var state=ModBlocks.RADIOBOX.get().defaultBlockState().setValue(com.hbm.ntm.block.RadioboxBlock.ACTIVE,true);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.RadioboxBlockEntity)level.getBlockEntity(pos);host.setPower(25000);
        var near=net.minecraft.world.entity.EntityType.ZOMBIE.create(level);var far=net.minecraft.world.entity.EntityType.ZOMBIE.create(level);var cow=net.minecraft.world.entity.EntityType.COW.create(level);var fbi=com.hbm.ntm.registry.ModEntityTypes.FBI.get().create(level);check(near!=null&&far!=null&&cow!=null&&fbi!=null,"actual source entity targets create");var entities=java.util.List.of(near,far,cow,fbi);int index=0;for(var entity:entities){entity.setNoAi(true);entity.setInvulnerable(false);entity.setPos(pos.getX()+2.5D+index++,pos.getY()+.5D,pos.getZ()+.5D);level.addFreshEntity(entity);}far.setPos(pos.getX()+16.5D,pos.getY()+.5D,pos.getZ()+.5D);
        helper.runAfterDelay(2,()->{try{float farHealth=far.getHealth(),cowHealth=cow.getHealth(),fbiHealth=fbi.getHealth();com.hbm.ntm.blockentity.RadioboxBlockEntity.serverTick(level,pos,state,host);equal(0,host.getPower(),"source active tick consumes25000 once");check(near.isDeadOrDying(),"source eligible hostile receives20 enervation");check(far.getHealth()==farHealth&&cow.getHealth()==cowHealth&&fbi.getHealth()==fbiHealth,"outside15/passive/FBI spared");host.setPower(24999);com.hbm.ntm.blockentity.RadioboxBlockEntity.serverTick(level,pos,state,host);equal(24999,host.getPower(),"underpowered tick cannot spend partialHE");host.setInfinite(true);host.setPower(137);var fresh=new com.hbm.ntm.blockentity.RadioboxBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());fresh.setLevel(level);check(fresh.isInfinite()&&fresh.getPower()==137,"source exact power/infinite disk");com.hbm.ntm.blockentity.RadioboxBlockEntity.serverTick(level,pos,state,fresh);equal(137,fresh.getPower(),"source infinite mode bypasses consumption");helper.succeed();}catch(Throwable error){helper.fail(error.getMessage()==null?error.toString():error.getMessage());}finally{entities.forEach(net.minecraft.world.entity.Entity::discard);level.removeBlock(pos,false);}});
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncorePanelActualSignals")
    public static void noncorePanelNumericSamplingKeyAndLeverBroadcastUseTheirFiniteSourceCadences(GameTestHelper helper) {
        var level=helper.getLevel();long time=level.getGameTime();int index=0;
        try{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(120);
            for(var block:java.util.List.of(ModBlocks.RBMK_GAUGE.get(),ModBlocks.RBMK_GRAPH.get(),ModBlocks.RBMK_INDICATOR.get(),ModBlocks.RBMK_NUMITRON.get(),ModBlocks.RBMK_KEY_PAD.get(),ModBlocks.RBMK_LEVER.get())){
                var pos = helper.absolutePos(new BlockPos(1 + index++, 18, 2));
                var state = block.defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var host = (com.hbm.ntm.blockentity.RBMKPanelBlockEntity) level.getBlockEntity(pos);
                var config=host.getClientSyncTag();config.putBoolean("active0",true);config.putBoolean("polling0",false);config.putString("rtty0","ncpanel");config.putLong("min0",10);config.putLong("max0",20);config.putString("command0","keync");config.putString("commandOn0","onnc");config.putString("commandOff0","offnc");host.handleClientSyncTag(config);
                com.hbm.ntm.api.redstoneoverradio.RTTYSystem.broadcast(level,"ncpanel","17");com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());com.hbm.ntm.blockentity.RBMKPanelBlockEntity.serverTick(level,pos,state,host);var result=host.getClientSyncTag();
                switch(host.panelType()){
                    case GAUGE,NUMITRON -> equal(17,result.getLong("value0"),"actual source numeric sample");
                    case GRAPH -> {var all=result.getAllKeys().stream().filter(k->k.startsWith("value0_")).mapToLong(result::getLong).sum();equal(17,all,"source one graph sample pushes exactlyone17");}
                    case INDICATOR -> check(result.getBoolean("light0"),"source inclusive range indicator");
                    case KEYPAD -> {host.clickKey(0);check(host.getClientSyncTag().getBoolean("isPressed0"),"source key pressed");for(int i=0;i<8;i++)com.hbm.ntm.blockentity.RBMKPanelBlockEntity.serverTick(level,pos,state,host);check(!host.getClientSyncTag().getBoolean("isPressed0"),"source key7timer releases onfollowing evaluation");com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());check("keync".equals(com.hbm.ntm.api.redstoneoverradio.RTTYSystem.listen(level,"ncpanel").signalString()),"actual key command broadcast");}
                    case LEVER -> {host.clickLever(0);for(int i=0;i<10;i++)com.hbm.ntm.blockentity.RBMKPanelBlockEntity.serverTick(level,pos,state,host);check(host.getClientSyncTag().getFloat("flipProgress0")==1F,"source lever traverses10ticks");com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());check("onnc".equals(com.hbm.ntm.api.redstoneoverradio.RTTYSystem.listen(level,"ncpanel").signalString()),"source lever endpoint broadcasts once");}
                    default -> throw new AssertionError("unexpected panel fixture");
                }
            }
        } finally {
            for (int i = 0; i < index; i++) level.removeBlock(helper.absolutePos(new BlockPos(1 + i, 18, 2)), false);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(time);
            com.hbm.ntm.api.redstoneoverradio.RTTYSystem.clear(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreTorchActualChain")
    public static void noncoreSixTorchesUseActualSignalsGhostCountsAndSavedRorDeduplication(GameTestHelper helper) {
        var level=helper.getLevel();var base=helper.absolutePos(new BlockPos(105000,180,98000));var positions=new java.util.ArrayList<BlockPos>();long original=level.getGameTime();
        try {
            var hosts=new java.util.ArrayList<com.hbm.ntm.blockentity.RadioTorchBlockEntity>();int i=0;for(var block:java.util.List.of(ModBlocks.RADIO_TORCH_SENDER.get(),ModBlocks.RADIO_TORCH_RECEIVER.get(),ModBlocks.RADIO_TORCH_LOGIC.get(),ModBlocks.RADIO_TORCH_COUNTER.get())){var pos=base.east(i++*8);level.getChunkAt(pos);level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);positions.add(pos.below());level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);positions.add(pos);hosts.add((com.hbm.ntm.blockentity.RadioTorchBlockEntity)level.getBlockEntity(pos));}
            var sender=(com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity)hosts.get(0);var receiver=(com.hbm.ntm.blockentity.RadioTorchReceiverBlockEntity)hosts.get(1);var logic=(com.hbm.ntm.blockentity.RadioTorchLogicBlockEntity)hosts.get(2);var counter=(com.hbm.ntm.blockentity.RadioTorchCounterBlockEntity)hosts.get(3);sender.radioState().setChannel("nc-s");receiver.radioState().setChannel("nc-s");level.setBlock(sender.attachedPos(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);
            ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(100);com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity.serverTick(level,sender.getBlockPos(),sender.getBlockState(),sender);com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(101);com.hbm.ntm.blockentity.RadioTorchReceiverBlockEntity.serverTick(level,receiver.getBlockPos(),receiver.getBlockState(),receiver);equal(15,receiver.redstoneOutput(),"real sender attached power reaches receiver");
            logic.logicState().setChannel("nc-s");logic.logicState().setRule(4,"15",4);logic.logicState().setRule(7,"15",4);logic.logicState().setDescending(true);com.hbm.ntm.blockentity.RadioTorchLogicBlockEntity.serverTick(level,logic.getBlockPos(),logic.getBlockState(),logic);equal(7,logic.redstoneOutput(),"source descending matching rule wins");logic.logicState().setPolling(true);logic.logicState().setDescending(false);com.hbm.ntm.blockentity.RadioTorchLogicBlockEntity.serverTick(level,logic.getBlockPos(),logic.getBlockState(),logic);equal(4,logic.redstoneOutput(),"source ascending matching rule wins");receiver.radioState().setPolling(true);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(104);com.hbm.ntm.blockentity.RadioTorchReceiverBlockEntity.serverTick(level,receiver.getBlockPos(),receiver.getBlockState(),receiver);equal(0,receiver.redstoneOutput(),"source stale polling signal becomes0");
            var chestPos=counter.attachedPos();level.setBlock(chestPos,net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(),Block.UPDATE_ALL);var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(chestPos);chest.setItem(0,new ItemStack(Items.DIRT,17));counter.counterState().setChannel(0,"nccount");counter.getFilterItems().setStackInSlot(0,new ItemStack(Items.DIRT));com.hbm.ntm.blockentity.RadioTorchCounterBlockEntity.serverTick(level,counter.getBlockPos(),counter.getBlockState(),counter);equal(17,counter.counterState().lastCount(0),"actual chest count without consuming inventory");equal(17,chest.getItem(0).getCount(),"counter never debits source");var counterClient=new com.hbm.ntm.blockentity.RadioTorchCounterBlockEntity(counter.getBlockPos(),counter.getBlockState());counterClient.getFilterItems().setStackInSlot(0,new ItemStack(Items.DIRT));counterClient.onDataPacket(null,counter.getUpdatePacket());check(counterClient.getFilterItems().getStackInSlot(0).is(Items.DIRT),"compact BE packet must not erase menu filters");
            var poolPos=base.south(12);level.getChunkAt(poolPos);level.setBlock(poolPos,ModBlocks.MASS_STORAGE.get().defaultBlockState(),Block.UPDATE_ALL);positions.add(poolPos);var pool=(com.hbm.ntm.blockentity.MassStorageBlockEntity)level.getBlockEntity(poolPos);pool.setFilter(new ItemStack(Items.IRON_INGOT));pool.items().setStackInSlot(0,new ItemStack(Items.IRON_INGOT,17));pool.tick();
            var readerPos=poolPos.west();var readerState=ModBlocks.RADIO_TORCH_READER.get().defaultBlockState().setValue(com.hbm.ntm.block.RadioTorchBlock.FACING,Direction.WEST);level.setBlock(readerPos,readerState,Block.UPDATE_ALL);positions.add(readerPos);var reader=(com.hbm.ntm.blockentity.RadioTorchReaderBlockEntity)level.getBlockEntity(readerPos);reader.readerState().setSlot(0,"ncread","fill");com.hbm.ntm.blockentity.RadioTorchReaderBlockEntity.serverTick(level,readerPos,readerState,reader);com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());check("17".equals(com.hbm.ntm.api.redstoneoverradio.RTTYSystem.listen(level,"ncread").signalString()),"actual attached provider read publishes17");
            var controllerPos=poolPos.east();var controllerState=ModBlocks.RADIO_TORCH_CONTROLLER.get().defaultBlockState().setValue(com.hbm.ntm.block.RadioTorchBlock.FACING,Direction.EAST);level.setBlock(controllerPos,controllerState,Block.UPDATE_ALL);positions.add(controllerPos);var controller=(com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity)level.getBlockEntity(controllerPos);controller.controllerState().setChannel("ncctrl");controller.controllerState().setPolling(false);com.hbm.ntm.api.redstoneoverradio.RTTYSystem.broadcast(level,"ncctrl","toggleoutput");com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity.serverTick(level,controllerPos,controllerState,controller);check(pool.output(),"actual controller runs target command");var saved=controller.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity(controllerPos,controllerState);fresh.load(saved);fresh.setLevel(level);com.hbm.ntm.blockentity.RadioTorchControllerBlockEntity.serverTick(level,controllerPos,controllerState,fresh);check(pool.output(),"source saved prev prevents duplicate toggle after disk");equal(17,pool.stockpile(),"ROR control itself cannot move material");
            for(var host:java.util.List.of(sender,receiver,logic,counter,reader,controller)){var clone=host.getType().create(host.getBlockPos(),host.getBlockState());check(clone!=null,"fresh kind carrier");clone.load(host.saveWithoutMetadata());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(data);((com.hbm.ntm.blockentity.RadioTorchBlockEntity)clone).deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"complete runtime kind payload");}finally{data.release();}}
            ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(200);com.hbm.ntm.api.redstoneoverradio.RTTYSystem.broadcast(level,"nc-s","selfdestruct");com.hbm.ntm.api.redstoneoverradio.RTTYSystem.updateBroadcastQueue(level.getServer());com.hbm.ntm.blockentity.RadioTorchReceiverBlockEntity.serverTick(level,receiver.getBlockPos(),receiver.getBlockState(),receiver);check(receiver.isRemoved(),"source selfdestruct retires receiver through existing explosion bridge");
            pool.clearForRemoval();
        }finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(original);com.hbm.ntm.api.redstoneoverradio.RTTYSystem.clear(level);for(var pos:positions)level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncorePanelsDiskRuntime")
    public static void noncoreEightPanelsKeepSourceSavedValuesButSeparateInterpolationAndSampleCaches(GameTestHelper helper) {
        int index=0;for(var block:java.util.List.of(ModBlocks.RBMK_GAUGE.get(),ModBlocks.RBMK_GRAPH.get(),ModBlocks.RBMK_INDICATOR.get(),ModBlocks.RBMK_KEY_PAD.get(),ModBlocks.RBMK_LEVER.get(),ModBlocks.RBMK_NUMITRON.get(),ModBlocks.RBMK_TERMINAL.get(),ModBlocks.RBMK_DISPLAY.get())){
            var pos=helper.absolutePos(new BlockPos(104300+index++*16,180,98000));var state=block.defaultBlockState();var host=new com.hbm.ntm.blockentity.RBMKPanelBlockEntity(pos,state);var seed=host.getClientSyncTag();seed.putBoolean("active0",true);seed.putString("label0","source-panel");seed.putString("rtty0","panelnc");seed.putLong("value0",4294967311L);seed.putLong("value0_0",4294967312L);seed.putDouble("renderValue0",.375D);seed.putDouble("lastRenderValue0",.25D);seed.putInt("clickTimer0",6);seed.putFloat("flipProgress0",.6F);seed.putFloat("prevFlipProgress0",.5F);seed.putBoolean("isPressed0",true);seed.putString("history0","saved-line");seed.putInt("tX",173);seed.putByte("columnType0",(byte)1);seed.put("columnData0",new net.minecraft.nbt.CompoundTag());host.handleClientSyncTag(seed);
            var disk=host.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.RBMKPanelBlockEntity(pos,state);fresh.load(disk);var value=fresh.getClientSyncTag();var client=new com.hbm.ntm.blockentity.RBMKPanelBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check(host.getUpdatePacket()!=null,"source panel initial BE packet exists");client.onDataPacket(null,host.getUpdatePacket());var runtime=client.getClientSyncTag();
            switch(host.panelType()){
                case GAUGE -> {check(!disk.contains("renderValue0")&&!disk.contains("lastRenderValue0"),"source gauge interpolation not disk");equal(4294967311L,value.getLong("value0"),"source gauge longvalue disk");check(value.getDouble("renderValue0")==0D&&runtime.getDouble("renderValue0")==.375D,"gauge world/runtime paths independent");}
                case GRAPH -> equal(4294967312L,value.getLong("value0_0"),"source graph longhistory explicitly disk");
                case KEYPAD -> check(!disk.contains("clickTimer0")&&value.getBoolean("isPressed0")&&value.getInt("clickTimer0")==0&&runtime.getInt("clickTimer0")==6,"source keypad pressed disk but click timer session");
                case LEVER -> check(!disk.contains("prevFlipProgress0")&&value.getFloat("flipProgress0")==.6F&&runtime.getFloat("prevFlipProgress0")==.5F,"source lever saves stroke but previous render is session");
                case NUMITRON -> equal(4294967311L,value.getLong("value0"),"source numitron longvalue disk");
                case TERMINAL -> check("saved-line".equals(value.getString("history0")),"source terminal history explicitly disk");
                case DISPLAY -> check(disk.getInt("tX")==173&&!disk.contains("columnType0")&&value.getByte("columnType0")==-1&&runtime.getByte("columnType0")==1,"source display target disk and column snapshot runtime");
                default -> check(value.getBoolean("active0"),"source indicator settings disk");
            }
            var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{host.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"each panel runtime complete without overreading");}finally{data.release();}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreSirenState")
    public static void noncoreSirenEdgeLockAndCassetteDiskRemainIndependentOfSoundPlayback(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(104500,180,98000));level.getChunkAt(pos);var state=ModBlocks.MACHINE_SIREN.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.SirenBlockEntity)level.getBlockEntity(pos);var lock=host.getClass().getDeclaredField("lock");lock.setAccessible(true);var cassette=com.hbm.ntm.item.SirenCassetteItem.stackForTrack(ModItems.SIREN_TRACK.get(),com.hbm.ntm.sound.LegacySirenTrack.RAZORTRAIN);cassette.getOrCreateTag().putString("owner","siren-cassette");host.getItems().setStackInSlot(0,cassette);
        try{level.setBlock(pos.east(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);com.hbm.ntm.blockentity.SirenBlockEntity.serverTick(level,pos,state,host);check(lock.getBoolean(host),"nonloop rising signal locks once");com.hbm.ntm.blockentity.SirenBlockEntity.serverTick(level,pos,state,host);check(lock.getBoolean(host),"continuous signal keeps one source edge lock");var disk=host.saveWithoutMetadata();check(!disk.contains("lock"),"source lock session only");var fresh=new com.hbm.ntm.blockentity.SirenBlockEntity(pos,state);fresh.load(disk);check(ItemStack.matches(cassette,fresh.getItems().getStackInSlot(0))&&!lock.getBoolean(fresh),"fresh exactcassette but new edge session");level.removeBlock(pos.east(),false);com.hbm.ntm.blockentity.SirenBlockEntity.serverTick(level,pos,state,host);check(!lock.getBoolean(host),"falling signal unlocks next edge");}finally{host.getItems().setStackInSlot(0,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(pos.east(),false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreRadioState")
    public static void noncoreAutocalContinuesSavedProgramWhileTelexRestartsSessionWithSavedText(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(104600,180,98000));var astate=ModBlocks.RADIO_AUTOCAL.get().defaultBlockState();var auto=new com.hbm.ntm.blockentity.RadioAutocalBlockEntity(pos,astate);auto.setLevel(level);auto.autocalState().uploadScript("eval 7%3\nnop\nnop");auto.autocalState().setOn(true);auto.autocalState().context().setClockSpeed(1);com.hbm.ntm.blockentity.RadioAutocalBlockEntity.serverTick(level,pos,astate,auto);equal(1,auto.autocalState().context().current(),"one source clock instruction");check("1.0".equals(auto.autocalState().context().buffer()),"actual source evaluator result");var disk=auto.saveWithoutMetadata();check(!disk.contains("history"),"source autocal history transient");var fresh=new com.hbm.ntm.blockentity.RadioAutocalBlockEntity(pos,astate);fresh.load(disk);fresh.setLevel(level);com.hbm.ntm.blockentity.RadioAutocalBlockEntity.serverTick(level,pos,astate,fresh);equal(2,fresh.autocalState().context().current(),"fresh continues exact next saved instruction");equal(1,auto.autocalState().context().current(),"fresh cannot advance old program");var client=new com.hbm.ntm.blockentity.RadioAutocalBlockEntity(pos,astate);client.handleClientSyncTag(auto.getClientSyncTag());check(java.util.Arrays.equals(auto.autocalState().historyCopy(),client.autocalState().historyCopy()),"autocal history runtime stays visible");
        var tstate=ModBlocks.RADIO_TELEX.get().defaultBlockState();var telex=new com.hbm.ntm.blockentity.RadioTelexBlockEntity(pos,tstate);telex.setLevel(level);var control=new net.minecraft.nbt.CompoundTag();control.putString("cmd","sve");control.putString("txChan","nctxt");control.putString("rxChan","ncrxt");control.putString("tx0","A"+com.hbm.ntm.api.redstoneoverradio.RTTYTelexState.PAUSE+"B");telex.sendControl(control);control=new net.minecraft.nbt.CompoundTag();control.putString("cmd","snd");telex.sendControl(control);com.hbm.ntm.blockentity.RadioTelexBlockEntity.serverTick(level,pos,tstate,telex);check(telex.telexState().sendingChar()=='A',"source sends one char per tick");com.hbm.ntm.blockentity.RadioTelexBlockEntity.serverTick(level,pos,tstate,telex);for(int i=0;i<20;i++){com.hbm.ntm.blockentity.RadioTelexBlockEntity.serverTick(level,pos,tstate,telex);check(telex.telexState().sendingChar()==' ',"source pause holds exactly20 ticks");}com.hbm.ntm.blockentity.RadioTelexBlockEntity.serverTick(level,pos,tstate,telex);check(telex.telexState().sendingChar()=='B',"source next character after20 pause ticks");var restored=new com.hbm.ntm.blockentity.RadioTelexBlockEntity(pos,tstate);restored.load(telex.saveWithoutMetadata());check(!restored.telexState().isSending()&&restored.telexState().txLine(0).equals(telex.telexState().txLine(0)),"fresh keeps text but source session does not auto-resend");
        var rec=new com.hbm.ntm.blockentity.RadioReceiverBlockEntity(pos,ModBlocks.RADIOREC.get().defaultBlockState());var tune=new net.minecraft.nbt.CompoundTag();tune.putString("channel","ncrxt");tune.putBoolean("isOn",true);rec.receiveControl(tune);var rec2=new com.hbm.ntm.blockentity.RadioReceiverBlockEntity(pos,rec.getBlockState());rec2.load(rec.saveWithoutMetadata());check(rec2.isOn()&&"ncrxt".equals(rec2.channel()),"source receiver tuning disk");com.hbm.ntm.api.redstoneoverradio.RTTYSystem.clear(level);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreRadioCounterPermission")
    public static void noncoreCounterControlUsesMachineBaseIdentityAndSquaredDistance128(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(104000,180,98000));level.getChunkAt(pos);level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
        var state=ModBlocks.RADIO_TORCH_COUNTER.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.RadioTorchCounterBlockEntity)level.getBlockEntity(pos);check(host!=null,"real source counter host");var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);var old=player.position();var tag=new net.minecraft.nbt.CompoundTag();tag.putString("c0","audit");
        try{player.setPos(pos.getX()+.5D+12D,pos.getY()+.5D,pos.getZ()+.5D);check(!host.canReceiveClientControl(player,tag),"source counter distanceSqr144 is outside128");player.setPos(pos.getX()+.5D+8D,pos.getY()+.5D+8D,pos.getZ()+.5D);check(host.canReceiveClientControl(player,tag),"source inclusive128 accepted");level.removeBlock(pos,false);check(!host.canReceiveClientControl(player,tag),"source removed counter cannot receive settings");}finally{player.setPos(old.x,old.y,old.z);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreConsoleDiskSource")
    public static void noncoreConsoleDiskKeepsConfigurationWhileCachesStayInRuntime(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(104100,180,98000));var state=ModBlocks.RBMK_CONSOLE.get().defaultBlockState();var host=new com.hbm.ntm.blockentity.RBMKConsoleBlockEntity(pos,state);var seed=host.getClientSyncTag();seed.putInt("tX",173);seed.putInt("tY",91);seed.putInt("tZ",77);seed.putByte("rotation",(byte)3);seed.putByte("t0",(byte)1);seed.putIntArray("s0",new int[]{112,113});seed.putString("display0","cached173");int[] flux=new int[com.hbm.ntm.neutron.RBMKConsolePlanner.FLUX_BUFFER_SIZE];java.util.Arrays.fill(flux,173);seed.putIntArray("fluxBuffer",flux);host.handleClientSyncTag(seed);
        var disk=host.saveWithoutMetadata();check(!disk.contains("fluxBuffer")&&!disk.contains("display0")&&!disk.contains("columnType0"),"source console disk excludes sampled caches");var fresh=new com.hbm.ntm.blockentity.RBMKConsoleBlockEntity(pos,state);fresh.load(disk);check(fresh.target().equals(new BlockPos(173,91,77))&&fresh.rotation()==3,"source console target/rotation disk");check(java.util.Arrays.equals(fresh.screens()[0].columns(),new int[]{112,113}),"source screen selected columns disk");check(fresh.screens()[0].display()==null,"fresh source screen starts without stale sampled text");var client=new com.hbm.ntm.blockentity.RBMKConsoleBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check("cached173".equals(client.screens()[0].display()),"initial update tag carries derived screen text");client.onDataPacket(null,host.getUpdatePacket());check("cached173".equals(client.screens()[0].display()),"BE packet continues runtime reader without disk reset");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "noncoreCraneDiskSource")
    public static void noncoreCraneDiskKeepsOneHeldRodAndGeometryWithoutSessionStroke(GameTestHelper helper) {
        var pos=helper.absolutePos(new BlockPos(104200,180,98000));var state=ModBlocks.RBMK_CRANE_CONSOLE.get().defaultBlockState();var host=new com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity(pos,state);var seed=host.getClientSyncTag();seed.putBoolean("crane",true);seed.putInt("centerX",173);seed.putInt("centerY",91);seed.putInt("centerZ",77);seed.putDouble("posFront",1.25D);seed.putDouble("posLeft",-.75D);seed.putDouble("progress",.375D);seed.putDouble("loadedHeat",721D);seed.putDouble("loadedEnrichment",.25D);seed.putBoolean("hasLoaded",true);var held=new ItemStack(Items.DIRT);held.getOrCreateTag().putString("singleOwner","crane-disk");seed.put("held",held.save(new net.minecraft.nbt.CompoundTag()));host.handleClientSyncTag(seed);
        var disk=host.saveWithoutMetadata();check(!disk.contains("progress")&&!disk.contains("loadedHeat")&&!disk.contains("loadedEnrichment")&&!disk.contains("hasLoaded"),"source crane world excludes session stroke/derived indicators");check(ItemStack.matches(held,ItemStack.of(disk.getCompound("held"))),"source crane saves exactly one held stack NBT");var fresh=new com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity(pos,state);fresh.load(disk);var read=fresh.getClientSyncTag();check(read.getDouble("progress")==1D&&read.getDouble("posFront")==1.25D&&read.getDouble("posLeft")==-.75D,"fresh crane resumes idle with exact saved horizontal geometry");check(ItemStack.matches(held,ItemStack.of(fresh.saveWithoutMetadata().getCompound("held"))),"fresh only held rod owner remains intact");check(host.getClientSyncTag().getDouble("progress")==.375D,"saving does not change live stroke");var client=new com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check(client.getClientSyncTag().getDouble("progress")==.375D,"initial chunk runtime preserves live stroke");client.onDataPacket(null,host.getUpdatePacket());check(client.getClientSyncTag().getDouble("progress")==.375D,"BE runtime does not restart client stroke as disk");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileFiniteFaultLogic")
    public static void pileStrictMeltdownBoundaryAndSourceFifteenFragmentsUseExistingEffects(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(97300,180,98000));level.getChunkAt(pos);
        var state=ModBlocks.PILE_BLOCK.get().defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileStructureBlock.ROLE,com.hbm.ntm.block.Mk2PileStructureBlock.Role.CORE);level.setBlock(pos,state,Block.UPDATE_ALL);
        var host=(com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity)level.getBlockEntity(pos);host.configure(5,5,5,2,2,Direction.NORTH);var entry=pos.east();for(int i=0;i<5;i++)level.setBlock(entry.north(i),ModBlocks.PILE_BLOCK.get().defaultBlockState(),Block.UPDATE_ALL);check(host.drillChannel(entry,Direction.NORTH),"actual meltdown channel");
        var blasts=new java.util.ArrayList<net.minecraft.world.level.Explosion>();var debris=new java.util.ArrayList<com.hbm.ntm.entity.projectile.BulletProjectileEntity>();
        var radius=net.minecraft.world.level.Explosion.class.getDeclaredField("radius");radius.setAccessible(true);
        boolean[] brickBeforeBlast={false};
        java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Detonate> explosion=e->{if(e.getLevel()==level){blasts.add(e.getExplosion());brickBeforeBlast[0]=host.isRemoved()&&level.getBlockState(pos).is(ModBlocks.PILE_BRICK.get());}};
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> spawn=e->{if(e.getLevel()==level&&e.getEntity() instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet)debris.add(bullet);};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(explosion);net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(spawn);
        try {
            var disk=host.saveWithoutMetadata();disk.getList("fuel",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).putDouble("heat",800D/.999D);host.load(disk);
            com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity.serverTick(level,pos,state,host);check(host.highestHeat()==800D&&blasts.isEmpty()&&!host.isRemoved(),"exact800 remains safe after source passive cooling");
            disk=host.saveWithoutMetadata();disk.getList("fuel",net.minecraft.nbt.Tag.TAG_COMPOUND).getCompound(0).putDouble("heat",801D/.999D);host.load(disk);
            com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity.serverTick(level,pos,state,host);check(host.isRemoved()&&brickBeforeBlast[0],"source greater800 retires core into brick before destructive blast");
            equal(1,blasts.size(),"one source meltdown blast");check(radius.getFloat(blasts.get(0))==15F,"source15 explosion uses existing VNT engine");equal(15,debris.size(),"exact source fifteen debris");for(var bullet:debris)check(bullet.overrideDamage==100F&&bullet.config()==com.hbm.ntm.bullet.LegacyBulletConfigs.PILE_DEBRIS,"source debris damage100 and config");
        }finally{net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(explosion);net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(spawn);debris.forEach(net.minecraft.world.entity.Entity::discard);for(int i=0;i<5;i++)level.removeBlock(entry.north(i),false);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileRealFormationLogic")
    public static void pileRealFiveCubeFourYawFormationBreakRestoresBricksAndEjectsOneFuelOwner(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var spawned=new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        java.util.function.Consumer<net.minecraftforge.event.entity.EntityJoinLevelEvent> observe=e->{if(e.getLevel()==level&&e.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item&&item.getItem().is(ModItems.PILE_ROD.get()))spawned.add(item);};net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        try {for(var facing:Direction.Plane.HORIZONTAL){
            var pos=helper.absolutePos(new BlockPos(96900+index++*64,180,98000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var side=facing.getCounterClockWise();
            for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++)for(int z=0;z<5;z++)level.setBlock(pos.relative(side,x).relative(facing,z).above(y),ModBlocks.PILE_BRICK.get().defaultBlockState(),Block.UPDATE_ALL);
            var brick=(com.hbm.ntm.block.Mk2PileBrickBlock)ModBlocks.PILE_BRICK.get();check(brick.onToolUse(level,null,pos,facing.getOpposite(),net.minecraft.world.phys.Vec3.atCenterOf(pos),com.hbm.ntm.api.block.Toolable.ToolType.HAND_DRILL),"actual handdrill forms source fivecube");
            var host=(com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity)level.getBlockEntity(pos);check(host!=null,"actual coreformed");var entry=pos.relative(side);check(host.drillChannel(entry,facing),"actual fullcube fuelpath");var rod=new ItemStack(ModItems.PILE_ROD.get());rod.setDamageValue(com.hbm.ntm.item.Mk2PileRodItem.RodType.ZR.ordinal());rod.getOrCreateTag().putString("singleOwner","break-pile");check(host.loadFuelRod(entry,rod),"one exact loaded rod");
            spawned.clear();level.removeBlock(pos.above(),false);check(host.isRemoved(),"normal member break retires sourcecore");long count=spawned.stream().filter(e->e.getItem().getOrCreateTag().getString("singleOwner").equals("break-pile")).mapToLong(e->e.getItem().getCount()).sum();equal(1,count,"normal pile teardown ejects one fuel owner");
            for(int y=-2;y<=2;y++)for(int x=-2;x<=2;x++)for(int z=0;z<5;z++){var target=pos.relative(side,x).relative(facing,z).above(y);if(!target.equals(pos.above()))check(level.getBlockState(target).is(ModBlocks.PILE_BRICK.get()),"all surviving source members restored to bricks");level.removeBlock(target,false);}
            spawned.forEach(net.minecraft.world.entity.Entity::discard);
        }}finally{net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);spawned.forEach(net.minecraft.world.entity.Entity::discard);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileNaturalOwnershipLogic", timeoutTicks = 900)
    public static void pileCoreNaturalUnloadRetainsOneRodOwnerAndReloadsTheSavedChannel(GameTestHelper helper) {
        var level=helper.getLevel();var pos=new BlockPos(96608,180,98008);var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,true);level.getChunkAt(pos);var state=ModBlocks.PILE_BLOCK.get().defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileStructureBlock.ROLE,com.hbm.ntm.block.Mk2PileStructureBlock.Role.CORE);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity)level.getBlockEntity(pos);host.configure(5,5,5,2,2,Direction.NORTH);var entry=pos.east();for(int i=0;i<5;i++)level.setBlock(entry.north(i),ModBlocks.PILE_BLOCK.get().defaultBlockState(),Block.UPDATE_ALL);check(host.drillChannel(entry,Direction.NORTH),"natural actual fuel channel");
        var rod=new ItemStack(ModItems.PILE_ROD.get());rod.setDamageValue(com.hbm.ntm.item.Mk2PileRodItem.RodType.RA226BE.ordinal());rod.getOrCreateTag().putString("ownership","natural-pile-one");check(host.loadFuelRod(entry,rod),"source rod enters actual channel");
        int[] phase={0};long[] start={0};
        helper.onEachTick(()->{try{
            if(phase[0]==0){start[0]=level.getGameTime();phase[0]=1;}
            else if(phase[0]==1){if(level.getGameTime()-start[0]<5)return;host.setChanged();level.setChunkForced(chunk.x,chunk.z,false);phase[0]=2;}
            else if(phase[0]==2){if(level.getChunkSource().hasChunk(chunk.x,chunk.z)||!host.isRemoved())return;level.setChunkForced(chunk.x,chunk.z,true);level.getChunkAt(pos);phase[0]=3;}
            else if(phase[0]==3){var fresh=(com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity)level.getBlockEntity(pos);if(fresh==null||fresh==host)return;var fuel=fresh.saveWithoutMetadata().getList("fuel",net.minecraft.nbt.Tag.TAG_COMPOUND);int retained=0;for(int i=0;i<fuel.size();i++){var items=fuel.getCompound(i).getList("items",net.minecraft.nbt.Tag.TAG_COMPOUND);for(int j=0;j<items.size();j++){var stack=ItemStack.of(items.getCompound(j));if(stack.is(ModItems.PILE_ROD.get())&&stack.getOrCreateTag().getString("ownership").equals("natural-pile-one"))retained+=stack.getCount();}}
                equal(1,retained,"fresh channel retains exactly one saved rod");long loose=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(12)).stream().filter(e->e.getItem().is(ModItems.PILE_ROD.get())&&e.getItem().getOrCreateTag().getString("ownership").equals("natural-pile-one")).mapToLong(e->e.getItem().getCount()).sum();equal(0,loose,"natural unload must not eject a second rod owner");
                fresh.drillChannel(entry,Direction.NORTH);level.removeBlock(pos,false);for(int i=0;i<5;i++)level.removeBlock(entry.north(i),false);level.setChunkForced(chunk.x,chunk.z,false);phase[0]=4;helper.succeed();}
        }catch(Throwable failure){level.setChunkForced(chunk.x,chunk.z,false);helper.fail(failure.getMessage()==null?failure.toString():failure.getMessage());}});
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileDeviceRuntimeLogic")
    public static void pileDeviceSnapshotsAndBinaryCarrySourceActuatorsWithoutOverwritingDiskCargo(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var kind:com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.values()) {
            var pos=helper.absolutePos(new BlockPos(96000+index++*32,180,98000));level.getChunkAt(pos);var state=ModBlocks.PILE_DEVICE.get().defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileDeviceBlock.KIND,kind);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity)level.getBlockEntity(pos);
            try {
                var disk=host.saveWithoutMetadata();disk.putDouble("level",.375D);disk.putDouble("targetLevel",.75D);disk.putBoolean("loading",true);disk.putInt("delay",3);
                var rod=new ItemStack(ModItems.PILE_ROD.get());rod.setDamageValue(com.hbm.ntm.item.Mk2PileRodItem.RodType.NU.ordinal());rod.getOrCreateTag().putString("savedOwner","device-cargo");
                if(kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.LOADER)disk.put("stack",rod.save(new net.minecraft.nbt.CompoundTag()));host.load(disk);
                if(kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.VENT)host.compressedAirTank().setFill(137);
                var client=new com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity(pos,state);client.handleClientSyncTag(host.getClientSyncTag());
                if(kind!=com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.VENT)check(client.getActuatorLevel()==.375D,"source first device snapshot carries actuator level for "+kind);
                var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try {host.serializeLegacyBufPacket(data);var binary=new com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity(pos,state);binary.deserializeLegacyBufPacket(data);if(kind!=com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.VENT)check(binary.getActuatorLevel()==.375D,"source continuous binary actuator for "+kind);equal(0,data.readableBytes(),"exact finite kind source binary consumed");}finally{data.release();}
                var saved=host.saveWithoutMetadata();
                check(!saved.contains("redstone"),"source retains wasRedstone write / redstone read mismatch");
                var fresh=new com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity(pos,state);fresh.load(saved);
                double expectedLevel=kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.VENT?0D:.375D;
                double expectedTarget=kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.CONTROL?.75D:0D;
                check(fresh.getActuatorLevel()==expectedLevel&&fresh.getTargetLevel()==expectedTarget,"fresh saved device keeps only own source fields: "+kind);
                check(saved.contains("targetLevel")== (kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.CONTROL),"only control saves target");
                check(saved.contains("loading")== (kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.LOADER),"only loader saves loading");
                check(saved.contains("wasRedstone")== (kind!=com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.VENT),"source own redstone write field");
                if(kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.LOADER){
                    check(ItemStack.matches(rod,fresh.getLoaderStack()),"fresh preserves exact single loader NBT rod");
                    check(client.getLoaderStack().isEmpty(),"runtime display never credits real inventory");fresh.setLevel(level);
                    for(int tick=0;tick<3;tick++)com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity.tick(level,pos,state,fresh);
                    check(fresh.getActuatorLevel()==.375D,"saved delay3 holds exact partial movement");com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity.tick(level,pos,state,fresh);
                    check(Math.abs(fresh.getActuatorLevel()-(.375D+1D/7D))<1E-12D&&ItemStack.matches(rod,fresh.getLoaderStack()),"fresh resumes source movement with one owned rod");
                }
                if(kind==com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.VENT)equal(137,fresh.compressedAirTank().getFill(),"fresh preserves exact pressure1 AIR");
            }finally{level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "bigTankFoundationLogic")
    public static void bigTankSamplesSixteenFoundationPointsAndRecoversAtSourceBoundary(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(95700,180,98000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var block=ModBlocks.MACHINE_BIGASSTANK.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var host=(com.hbm.ntm.blockentity.BigAssTankBlockEntity)level.getBlockEntity(pos);
        long time=level.getGameTime();long identity=(pos.getY()+pos.getZ()*27644437)*27644437+pos.getX();
        try {
            for(int x=-3;x<=3;x+=2)for(int z=-3;z<=3;z+=2)level.setBlock(pos.offset(x,-1,z),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
            for(int sample=0;sample<17;sample++){long tick=time+sample*20L;while((tick+identity)%20!=0)tick++;((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(tick);com.hbm.ntm.blockentity.BigAssTankBlockEntity.serverTick(level,pos,state,host);}
            check(host.isTilted(),"source invalid16point foundation tilts after full sample window");
            for(int x=-3;x<=3;x+=2)for(int z=-3;z<=3;z+=2)level.setBlock(pos.offset(x,-1,z),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
            for(int sample=17;sample<51;sample++){long tick=time+sample*20L;while((tick+identity)%20!=0)tick++;((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(tick);com.hbm.ntm.blockentity.BigAssTankBlockEntity.serverTick(level,pos,state,host);}
            check(!host.isTilted(),"source repaired fullfoundation recovers at sample boundary");
            var fresh=new com.hbm.ntm.blockentity.BigAssTankBlockEntity(pos,level.getBlockState(pos));fresh.load(host.saveWithoutMetadata());check(!fresh.isTilted(),"fresh keeps source settled tilt state");
        } finally {((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);level.removeBlock(pos,false);for(int x=-3;x<=3;x+=2)for(int z=-3;z<=3;z+=2)level.removeBlock(pos.offset(x,-1,z),false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileMemberOrphanLogic")
    public static void pileMemberLoadedMissingCoreRestoresBrickThroughItsActualTicker(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(95400,180,98000));level.getChunkAt(pos);var state=ModBlocks.PILE_BLOCK.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        level.getChunkAt(pos.east(3)); // The source contract under test requires the referenced core chunk to be loaded.
        var host=(com.hbm.ntm.blockentity.Mk2PileMemberBlockEntity)level.getBlockEntity(pos);host.setCorePos(pos.east(3));var saved=host.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.Mk2PileMemberBlockEntity(pos,state);fresh.load(saved);check(fresh.corePos().equals(pos.east(3)),"source member pointer persists exactly");
        var ticker=((net.minecraft.world.level.block.EntityBlock)state.getBlock()).getTicker(level,state,host.getType());check(ticker!=null,"source non-core pile member has server validation ticker");
        ((net.minecraft.world.level.block.entity.BlockEntityTicker)ticker).tick(level,pos,state,host);check(level.getBlockState(pos).is(ModBlocks.PILE_BRICK.get())&&host.isRemoved(),"source loaded missing core restores member brick");level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileSignedSegmentLogic")
    public static void pileOppositeFuelSegmentsKeepSignedSourcePositionsAndControlAttenuation(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var facing:Direction.Plane.HORIZONTAL) {
            var pos=helper.absolutePos(new BlockPos(95000+index++*64,180,98000));level.getChunkAt(pos);var state=ModBlocks.PILE_BLOCK.get().defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileStructureBlock.ROLE,com.hbm.ntm.block.Mk2PileStructureBlock.Role.CORE);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity)level.getBlockEntity(pos);host.configure(5,5,5,2,2,facing);
            var right=facing.getClockWise();var source=pos.relative(right);var target=pos.relative(right.getOpposite());var control=pos.relative(facing,2).below(2);
            for(var entry:java.util.List.of(source,target))for(int i=0;i<5;i++)level.setBlock(entry.relative(facing,i),ModBlocks.PILE_BLOCK.get().defaultBlockState(),Block.UPDATE_ALL);
            for(int i=0;i<5;i++)level.setBlock(control.above(i),ModBlocks.PILE_BLOCK.get().defaultBlockState(),Block.UPDATE_ALL);
            try {
                check(host.drillChannel(source,facing)&&host.drillChannel(target,facing)&&host.drillChannel(control,Direction.UP),"actual source separated fuel and control channels");
                var neutronSource=new ItemStack(ModItems.PILE_ROD.get());neutronSource.setDamageValue(com.hbm.ntm.item.Mk2PileRodItem.RodType.RA226BE.ordinal());check(host.loadFuelRod(source,neutronSource),"source channel actual neutron rod");
                var zircon=new ItemStack(ModItems.PILE_ROD.get());zircon.setDamageValue(com.hbm.ntm.item.Mk2PileRodItem.RodType.ZR.ordinal());check(host.loadFuelRod(target,zircon),"passive target channel actual rod");check(host.setControlLevel(control,1D),"actual control channel fully withdrawn");
                com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity.serverTick(level,pos,state,host);
                var list=host.saveWithoutMetadata().getList("fuel",net.minecraft.nbt.Tag.TAG_COMPOUND);double incoming=-1D;
                for(int i=0;i<list.size();i++)if(BlockPos.of(list.getCompound(i).getLong("entry")).equals(target))incoming=list.getCompound(i).getDouble("incoming");
                check(Math.abs(incoming-.25D)<1E-12D,"signed source slices cross control attenuation: expected .25, got "+incoming+" yaw="+facing);
                var fresh=new com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());fresh.setLevel(level);check(fresh.lastFuelRod(source).isEmpty()&&fresh.fuelHeat(source)==host.fuelHeat(source),"fresh channels retain source partial state");
            }finally{for(var entry:java.util.List.of(source,target))for(int i=0;i<5;i++)level.removeBlock(entry.relative(facing,i),false);for(int i=0;i<5;i++)level.removeBlock(control.above(i),false);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "breederSavedCycleLogic")
    public static void breedingPartialCycleFreshDiskAndClientWordsKeepOneBatchAtIntegerFlux(GameTestHelper helper) {
        var level=helper.getLevel();var manager=level.getRecipeManager();var recipes=java.util.List.copyOf(manager.getRecipes());var fixtures=new java.util.ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(recipes);
        var recipe=new com.hbm.ntm.recipe.BreedingReactorRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"logic_breeding_restore"),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.IRON_INGOT)),200);fixtures.add(recipe);manager.replaceRecipes(fixtures);
        var pos=helper.absolutePos(new BlockPos(94100,180,98000));level.getChunkAt(pos);var block=ModBlocks.MACHINE_REACTOR_BREEDING.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var host=(com.hbm.ntm.blockentity.BreedingReactorBlockEntity)level.getBlockEntity(pos);var researchPos=pos.east();var researchState=ModBlocks.REACTOR_RESEARCH.get().defaultBlockState();level.setBlock(researchPos,researchState,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)ModBlocks.REACTOR_RESEARCH.get()).completeDirectMultiblockPlacement(level,researchPos,researchState,null,new ItemStack(ModBlocks.REACTOR_RESEARCH.get()));var research=(com.hbm.ntm.blockentity.ResearchReactorBlockEntity)level.getBlockEntity(researchPos);
        try {
            var flux=new net.minecraft.nbt.CompoundTag();flux.putInt("totalFlux",399);research.handleClientSyncTag(flux);host.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,2));
            for(int i=0;i<10;i++)com.hbm.ntm.blockentity.BreedingReactorBlockEntity.serverTick(level,pos,state,host);
            check(host.getProgress()>0F&&host.getProgress()<1F,"real partial breeder cycle");float partial=host.getProgress();var saved=host.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.BreedingReactorBlockEntity(pos,state);fresh.load(saved);fresh.setLevel(level);check(fresh.getProgress()==partial,"disk exact float progress");equal(399,fresh.getFlux(),"source persists instantaneous flux explicitly");
            var client=new com.hbm.ntm.blockentity.BreedingReactorBlockEntity(pos,state);client.handleClientSyncTag(fresh.getClientSyncTag());check(client.getProgress()==partial&&client.getItems().getStackInSlot(0).isEmpty(),"runtime snapshot fraction separate from cargo");
            var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try{fresh.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);check(client.getProgress()==partial&&data.readableBytes()==0,"source parent+int+float binary exact");}finally{data.release();}
            for(int i=0;i<450&&fresh.getItems().getStackInSlot(1).isEmpty();i++)com.hbm.ntm.blockentity.BreedingReactorBlockEntity.serverTick(level,pos,state,fresh);
            equal(1,fresh.getItems().getStackInSlot(1).getCount(),"resumed partial cycle makes one product");equal(1,fresh.getItems().getStackInSlot(0).getCount(),"resumed cycle consumes one input");equal(2,host.getItems().getStackInSlot(0).getCount(),"fresh cannot spend old inventory");
            fresh.getItems().setStackInSlot(0,ItemStack.EMPTY);fresh.getItems().setStackInSlot(1,ItemStack.EMPTY);
        }finally{manager.replaceRecipes(recipes);host.getItems().setStackInSlot(0,ItemStack.EMPTY);host.getItems().setStackInSlot(1,ItemStack.EMPTY);level.removeBlock(researchPos,false);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelTomFireLogic", timeoutTicks = 150)
    public static void waterBarrelTomFirestormUsesSourceSkyThresholdAndFlamingBlast(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(94600,250,98000));level.setChunkForced(pos.getX()>>4,pos.getZ()>>4,true);level.getChunkAt(pos);var state=ModBlocks.BARREL_STEEL.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        var host=(com.hbm.ntm.blockentity.FluidBarrelBlockEntity)level.getBlockEntity(pos);host.getTank().setTankType(com.hbm.ntm.fluid.HbmFluids.WATER);host.getTank().setFill(37);
        var data=com.hbm.ntm.world.saveddata.TomImpactSavedData.forLevel(level);float previousFire=data.fire;var seen=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.level.Explosion>();java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Start> observe=e->{if(e.getLevel()==level){seen.set(e.getExplosion());e.setCanceled(true);}};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);
        helper.runAfterDelay(40,()->{
            try {
                check(level.getBrightness(net.minecraft.world.level.LightLayer.SKY,pos)>7,"actual source skylit fixture");
                data.fire=0;com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,host);check(seen.get()==null&&!host.isRemoved(),"water barrel remains safe below source fire threshold");
                data.fire=0.1F;com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,host);check(seen.get()!=null,"source water+sky+TOM fire triggers explosion");var fire=net.minecraft.world.level.Explosion.class.getDeclaredField("fire");fire.setAccessible(true);check(fire.getBoolean(seen.get()),"TOM water barrel blast is flaming");helper.succeed();
            }catch(Throwable failure){helper.fail(failure.getMessage()==null?failure.toString():failure.getMessage());}
            finally {data.fire=previousFire;net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);level.removeBlock(pos,false);level.setChunkForced(pos.getX()>>4,pos.getZ()>>4,false);}
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkEndpointStateLogic")
    public static void rbmkFluidEndpointsRestoreSingleAuthoritativeBufferAndExactBinary(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:java.util.List.of(ModBlocks.RBMK_STEAM_INLET.get(),ModBlocks.RBMK_STEAM_OUTLET.get())) {
            var pos=helper.absolutePos(new BlockPos(93800+index++*48,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);var tank=host instanceof com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity i?i.waterTank():((com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity)host).steamTank();tank.setFill(32123>tank.getMaxFill()?tank.getMaxFill()-7:32123);
            int stored=tank.getFill();var saved=host.saveWithoutMetadata();
            try {
                var fresh=host.getType().create(pos,state);fresh.load(saved);fresh.setLevel(level);var freshTank=fresh instanceof com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity i?i.waterTank():((com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity)fresh).steamTank();equal(stored,freshTank.getFill(),"source endpoint fresh saved exact buffer");check(tank.getTankType()==freshTank.getTankType(),"source endpoint fixed fluid identity");
                var client=host.getType().create(pos,state);((com.hbm.ntm.network.HbmLegacyLoadedTile)client).handleClientSyncTag(((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).getClientSyncTag());var clientTank=client instanceof com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity i?i.waterTank():((com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity)client).steamTank();equal(stored,clientTank.getFill(),"first snapshot exact endpoint buffer");
                var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());try {((com.hbm.ntm.network.HbmLegacyBufPacketReceiver)fresh).serializeLegacyBufPacket(data);clientTank.setFill(0);((com.hbm.ntm.network.HbmLegacyBufPacketReceiver)client).deserializeLegacyBufPacket(data);equal(stored,clientTank.getFill(),"source binary exact endpoint buffer");equal(0,data.readableBytes(),"binary consumes single tank schema");}finally{data.release();}
                if(fresh instanceof com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity i)com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity.serverTick(level,pos,state,i);else com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity.serverTick(level,pos,state,(com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity)fresh);
                equal(stored,freshTank.getFill(),"fresh endpoint without adjacent consumers retains authority");equal(stored,tank.getFill(),"fresh operation cannot mutate old buffer");
            }finally{level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileCoreSyncLogic")
    public static void pileCorePublishesSourceHighestHeatThroughInitialAndContinuousPackets(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(93500,180,98000));level.getChunkAt(pos);
        var state=ModBlocks.PILE_BLOCK.get().defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileStructureBlock.ROLE,com.hbm.ntm.block.Mk2PileStructureBlock.Role.CORE);level.setBlock(pos,state,Block.UPDATE_ALL);
        var host=(com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity)level.getBlockEntity(pos);
        try {
            var field=host.getClass().getDeclaredField("highestHeat");field.setAccessible(true);field.setDouble(host,777.25D);
            check(host.getUpdatePacket()!=null,"source changing heat has real initial/current BE packet");
            var client=new com.hbm.ntm.blockentity.Mk2PileCoreBlockEntity(pos,state);client.handleUpdateTag(host.getUpdateTag());check(client.highestHeat()==777.25D,"first chunk packet exact heat");
            check((Object)host instanceof com.hbm.ntm.network.HbmLegacyBufPacketReceiver,"source core is a continuous binary packet sender");
            var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {((com.hbm.ntm.network.HbmLegacyBufPacketReceiver)(Object)host).serializeLegacyBufPacket(buf);((com.hbm.ntm.network.HbmLegacyBufPacketReceiver)(Object)client).deserializeLegacyBufPacket(buf);check(client.highestHeat()==777.25D&&buf.readableBytes()==0,"source only double heat binary exact");}finally{buf.release();}
            check(!host.saveWithoutMetadata().contains("highestHeat"),"derived highest heat is not persisted as another resource");
        }finally{level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "persistentStorageItemLogic")
    public static void batteryAndMassStorageCurrentLootKeepOnePersistentOwnerAcrossRealPlacement(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:java.util.List.of(ModBlocks.MACHINE_BATTERY.get(),ModBlocks.MACHINE_FENSU.get(),ModBlocks.MASS_STORAGE.get())) {
            var pos=helper.absolutePos(new BlockPos(92000+index++*96,180,98000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(16*x,0,16*z));var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
            if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable p)p.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var host=level.getBlockEntity(pos);player.setPos(pos.getX()+.5D,pos.getY()+.5D,pos.getZ()+.5D);
            try {
                if(host instanceof com.hbm.ntm.blockentity.MachineBatteryBlockEntity battery){battery.setPower(173);battery.setCustomName("persistent source battery");}
                else {var mass=(com.hbm.ntm.blockentity.MassStorageBlockEntity)host;mass.setFilter(new ItemStack(Items.IRON_INGOT));mass.items().setStackInSlot(0,new ItemStack(Items.IRON_INGOT,17));mass.tick();}
                var drops=com.hbm.ntm.itempool.HbmItemPoolRegistry.rollRemovalTable(level,pos,state,player);equal(1,drops.size(),"current server loot has one resource carrying machine item");var dropped=drops.get(0);check(dropped.is(block.asItem()),"persistent machine drop identity");
                level.removeBlock(pos,false);level.setBlock(pos,state,Block.UPDATE_ALL);
                if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable p)p.completeDirectMultiblockPlacement(level,pos,state,player,dropped);
                block.setPlacedBy(level,pos,state,player,dropped);
                var fresh=com.hbm.ntm.multiblock.MultiblockHelper.resolveCoreBlockEntity(level,pos);check(host!=fresh&&host.isRemoved(),"new block placement owns independent resources");
                if(fresh instanceof com.hbm.ntm.blockentity.MachineBatteryBlockEntity battery){equal(173,battery.getPower(),"placed battery restores exact persistent HE");if(block==ModBlocks.MACHINE_BATTERY.get())check("persistent source battery".equals(battery.getDisplayName().getString()),"source ordinary battery custom title restores");}
                else {var mass=(com.hbm.ntm.blockentity.MassStorageBlockEntity)fresh;equal(17,mass.stockpile(),"placed mass item restores exact stockpile");check(mass.type().is(Items.IRON_INGOT),"placed mass restores ghost type");mass.clearForRemoval();}
            } finally {if(level.getBlockEntity(pos) instanceof com.hbm.ntm.blockentity.MassStorageBlockEntity m)m.clearForRemoval();level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "barrelFiniteHazardsLogic")
    public static void barrelMaterialsAndOrbusKeepFiniteSourceHazardExceptions(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();int index=0;var hot=com.hbm.ntm.fluid.HbmFluids.all().stream().filter(f->!f.isAntimatter()&&f.isHot()).findFirst().orElseThrow();
        var corrosive=com.hbm.ntm.fluid.HbmFluids.all().stream().filter(f->!f.isAntimatter()&&f.hasTrait(com.hbm.ntm.fluid.trait.CorrosiveFluidTrait.class)).findFirst().orElseThrow();
        for(var fluid:java.util.List.of(hot,corrosive)) {
            var pos=helper.absolutePos(new BlockPos(92400+index++*16,180,98000));level.getChunkAt(pos);var state=ModBlocks.BARREL_PLASTIC.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.FluidBarrelBlockEntity)level.getBlockEntity(pos);host.getTank().setTankType(fluid);host.getTank().setFill(37);
            com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,host);check(host.isRemoved()&&level.isEmptyBlock(pos),"source plastic rejects hot or corrosive material");
        }
        var amat=com.hbm.ntm.fluid.HbmFluids.all().stream().filter(com.hbm.ntm.fluid.FluidType::isAntimatter).findFirst().orElseThrow();
        for(var block:java.util.List.of(ModBlocks.BARREL_ANTIMATTER.get(),ModBlocks.MACHINE_ORBUS.get())) {
            var pos=helper.absolutePos(new BlockPos(92500+index++*64,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable p)p.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var host=(com.hbm.ntm.blockentity.FluidTankBlockEntity)level.getBlockEntity(pos);host.getTank().setTankType(amat);host.getTank().setFill(37);com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,host);check(!host.isRemoved()&&level.getBlockEntity(pos)==host,"source AMAT barrel/Orbus hazard exception");equal(37,host.getTank().getFill(),"exception keeps exact antimatter");level.removeBlock(pos,false);
        }
        var pos=helper.absolutePos(new BlockPos(92900,180,98000));level.getChunkAt(pos);var state=ModBlocks.MACHINE_FLUIDTANK.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var tank=(com.hbm.ntm.blockentity.FluidTankBlockEntity)level.getBlockEntity(pos);tank.getTank().setTankType(corrosive);tank.getTank().setFill(133);tank.explodeTank();check(tank.isExploded(),"source damaged flag");tank.tryExtinguish(com.hbm.ntm.fluid.HbmExtinguishType.CO2);tank.repairTank();check(!tank.isExploded()&&!tank.isOnFire(),"source repair clears damage/fire");equal(133,tank.getTank().getFill(),"repair retains exact content");level.removeBlock(pos,false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageStateLogic")
    public static void pneumaticStorageTwoHostsKeepFreshDiskMenuSnapshotAndPopulatedBlockItems(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:java.util.List.of(ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get(),ModBlocks.PNEUMATIC_STORAGE_MONO.get())) {
            var pos=helper.absolutePos(new BlockPos(91600+index++*64,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);player.setPos(pos.getX()+.5D,pos.getY()+.5D,pos.getZ()+.5D);
            var host=level.getBlockEntity(pos);var type=new ItemStack(Items.IRON_INGOT);type.getOrCreateTag().putString("storageLogic","exactNbt");
            boolean mono=host instanceof com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity;
            var tank=mono?((com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)host).compair():((com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)host).compair();
            tank.withPressure(4);tank.setFill(1234);
            if(mono) {var m=(com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)host;m.getFilters().setStackInSlot(0,type.copy());equal(0,m.addItem(0,99999),"mono owns exact near capacity pool");}
            else ((com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)host).getItems().setStackInSlot(0,type.copyWithCount(37));
            try {
                var saved=host.saveWithoutMetadata();var fresh=host.getType().create(pos,state);fresh.load(saved);fresh.setLevel(level);
                var freshTank=mono?((com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)fresh).compair():((com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)fresh).compair();equal(1234,freshTank.getFill(),"fresh disk exact air");equal(4,freshTank.getPressure(),"fresh disk exact pressure");
                if(mono) {var m=(com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)fresh;equal(99999,m.getAmount(0),"fresh mono independent pool");check(ItemStack.matches(type,m.getFilters().getStackInSlot(0)),"fresh ghost NBT");}
                else check(ItemStack.matches(type.copyWithCount(37),((com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)fresh).getItems().getStackInSlot(0)),"fresh clutter NBT");
                var client=fresh.getType().create(pos,state);((com.hbm.ntm.network.HbmLegacyLoadedTile)client).handleClientSyncTag(((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).getClientSyncTag());
                var clientTank=mono?((com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)client).compair():((com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)client).compair();equal(1234,clientTank.getFill(),"first runtime snapshot exact air");equal(4,clientTank.getPressure(),"first snapshot exact pressure");
                net.minecraft.world.inventory.AbstractContainerMenu serverMenu=mono?new com.hbm.ntm.menu.PneumaticStorageMonoMenu(1,player.getInventory(),(com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)fresh):new com.hbm.ntm.menu.PneumaticStorageClutterMenu(1,player.getInventory(),(com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)fresh);
                net.minecraft.world.inventory.AbstractContainerMenu clientMenu=mono?new com.hbm.ntm.menu.PneumaticStorageMonoMenu(2,player.getInventory(),(com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)client):new com.hbm.ntm.menu.PneumaticStorageClutterMenu(2,player.getInventory(),(com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)client);
                serverMenu.addSlotListener(new net.minecraft.world.inventory.ContainerListener(){public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu m,int i,ItemStack stack){}public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu m,int i,int value){clientMenu.setData(i,(short)value);}});serverMenu.broadcastFullState();
                var menuTank=mono?((com.hbm.ntm.menu.PneumaticStorageMonoMenu)clientMenu).getTankData():((com.hbm.ntm.menu.PneumaticStorageClutterMenu)clientMenu).getTankData();equal(1234,menuTank.fill(),"actual signed-short menu air");equal(4,menuTank.pressure(),"actual menu pressure");if(mono)equal(99999,((com.hbm.ntm.menu.PneumaticStorageMonoMenu)clientMenu).getAmount(0),"actual menu full32bit stock");
                var drops=com.hbm.ntm.itempool.HbmItemPoolRegistry.rollRemovalTable(level,pos,state,player);equal(1,drops.size(),"current loot yields one populated block item");var dropped=drops.get(0);check(dropped.is(block.asItem()),"source populated block identity");
                var replacement=host.getType().create(pos,state);
                if(mono) {var m=(com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)replacement;m.loadFromPlacedStack(dropped);equal(99999,m.getAmount(0),"populated mono item restores pool");check(ItemStack.matches(type,m.getFilters().getStackInSlot(0)),"populated mono item restores ghost NBT");}
                else {var c=(com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)replacement;c.loadFromPlacedStack(dropped);check(ItemStack.matches(type.copyWithCount(37),c.getItems().getStackInSlot(0)),"populated clutter item restores exact stack NBT");}
            } finally {if(mono)((com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity)host).clearForRemoval();else((com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity)host).clearForRemoval();level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tankSourceFireLogic", timeoutTicks = 150)
    public static void damagedLiquidTankIgnitesNearbyEntitiesOnlyWhileBurningAndResumesAfterDisk(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(4,4,4));level.getChunkAt(pos);
        var state=ModBlocks.MACHINE_FLUIDTANK.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        var host=(com.hbm.ntm.blockentity.FluidTankBlockEntity)level.getBlockEntity(pos);
        var type=com.hbm.ntm.fluid.HbmFluids.all().stream().filter(f->!f.isAntimatter()&&f.hasTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class)&&f.hasTrait(com.hbm.ntm.fluid.trait.SimpleFluidTraits.Liquid.class)&&!f.hasTrait(com.hbm.ntm.fluid.trait.SimpleFluidTraits.Gaseous.class)).findFirst().orElseThrow();
        host.getTank().setTankType(type);host.getTank().setFill(1000);host.explodeTank();
        var cow=new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW,level);cow.setPos(pos.getX()+.5D,pos.getY()+1D,pos.getZ()+.5D);cow.setNoAi(true);check(level.addFreshEntity(cow),"real entity enters loaded tank region");
        helper.runAfterDelay(10,()->{
            try {
                cow.clearFire();int before=host.getTank().getFill();com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,host);
                check(cow.isOnFire(),"source burning leak ignites entities for five seconds");equal(Math.max(0,before-host.getTank().getMaxFill()/10000),host.getTank().getFill(),"source liquid leak debits exact rate");
                var saved=host.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.FluidTankBlockEntity(pos,state);fresh.load(saved);fresh.setLevel(level);cow.clearFire();
                com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,fresh);check(cow.isOnFire(),"fresh saved burning tank retains exact hazard state");
                fresh.tryExtinguish(com.hbm.ntm.fluid.HbmExtinguishType.FOAM);cow.clearFire();com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,fresh);check(!cow.isOnFire(),"source foam ends entity ignition while leaking continues");
                helper.succeed();
            } catch (Throwable failure) {helper.fail(failure.getMessage()==null?failure.toString():failure.getMessage());}
            finally {cow.discard();level.removeBlock(pos,false);}
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "tankSourceExtinguishLogic")
    public static void waterExtinguishingBurningLiquidTankUsesSourceFlamingExplosion(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(91300,180,98000));level.getChunkAt(pos);var state=ModBlocks.MACHINE_FLUIDTANK.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        var host=(com.hbm.ntm.blockentity.FluidTankBlockEntity)level.getBlockEntity(pos);var type=com.hbm.ntm.fluid.HbmFluids.all().stream().filter(f->f.hasTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class)&&f.hasTrait(com.hbm.ntm.fluid.trait.SimpleFluidTraits.Liquid.class)).findFirst().orElseThrow();
        host.getTank().setTankType(type);host.getTank().setFill(1000);host.explodeTank();
        var seen=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.level.Explosion>();java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Start> observer=e->{if(e.getLevel()==level){seen.set(e.getExplosion());e.setCanceled(true);}};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observer);
        try {
            host.tryExtinguish(com.hbm.ntm.fluid.HbmExtinguishType.WATER);check(seen.get()!=null,"source water-on-burning-liquid triggers blast");
            var fire=net.minecraft.world.level.Explosion.class.getDeclaredField("fire");fire.setAccessible(true);check(fire.getBoolean(seen.get()),"source liquid water-extinguish blast starts fires");
            equal(1000,host.getTank().getFill(),"extinguish branch itself retains source fluid");
        } finally {net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observer);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "storageFiniteLogic")
    public static void massStorageSourceRorControlsReadTheActualPoolAndToggleWithoutMovingCargo(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(90500,180,98000));level.getChunkAt(pos);
        var state=ModBlocks.MASS_STORAGE.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        var host=(com.hbm.ntm.blockentity.MassStorageBlockEntity)level.getBlockEntity(pos);
        try {
            var type=new ItemStack(Items.IRON_INGOT);type.getOrCreateTag().putString("sourceRor","preserved");host.setFilter(type);
            host.items().setStackInSlot(0,type.copyWithCount(17));host.tick();equal(17,host.stockpile(),"actual input owned by stockpile");
            check((Object)host instanceof com.hbm.ntm.api.redstoneoverradio.RORInteractive,"source MassStorage exposes internal ROR functions");
            check((Object)host instanceof com.hbm.ntm.api.redstoneoverradio.RORValueProvider,"source MassStorage exposes internal ROR values");
            var ror=(com.hbm.ntm.api.redstoneoverradio.RORInteractive)(Object)host;var values=(com.hbm.ntm.api.redstoneoverradio.RORValueProvider)(Object)host;
            check(java.util.Arrays.equals(new String[]{"VAL:type","VAL:fill","VAL:fillpercent","FUN:toggleoutput"},ror.getFunctionInfo()),"exact finite source command names");
            check("17".equals(values.provideRORValue("VAL:fill"))&&"0".equals(values.provideRORValue("VAL:fillpercent")),"source ROR reads pool and integer percentage");
            check(type.getHoverName().getString().equals(values.provideRORValue("VAL:type")),"source ROR type display name");
            var before=host.items().serializeNBT().copy();ror.runRORFunction("FUN:unknown",new String[0]);check(!host.output(),"unknown command is inert");
            ror.runRORFunction("FUN:toggleoutput",new String[]{"ignored"});check(host.output(),"source toggle ignores extra arguments");
            equal(17,host.stockpile(),"toggle itself cannot debit cargo");check(before.equals(host.items().serializeNBT()),"toggle cannot mutate slots");
            host.tick();equal(0,host.stockpile(),"next normal tick emits available pool");equal(17,host.items().getStackInSlot(2).getCount(),"source output credits exact pool once");
            check(ItemStack.matches(type.copyWithCount(17),host.items().getStackInSlot(2)),"output keeps exact source tags");
            var saved=host.saveWithoutMetadata();var fresh=new com.hbm.ntm.blockentity.MassStorageBlockEntity(pos,state);fresh.load(saved);
            check(fresh.output()&&fresh.stockpile()==0&&ItemStack.matches(type.copyWithCount(17),fresh.items().getStackInSlot(2)),"fresh disk keeps emitted ownership and mode");
        } finally {host.clearForRemoval();level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "batteryTransientLogic")
    public static void ordinaryBatteriesKeepRuntimeDeltaOutOfDiskButPreservePersistentItemPreviousPower(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();int index=0;
        for(var block:java.util.List.of(ModBlocks.MACHINE_BATTERY.get(),ModBlocks.MACHINE_BATTERY_POTATO.get(),ModBlocks.MACHINE_DINEUTRONIUM_BATTERY.get(),ModBlocks.MACHINE_FENSU.get())) {
            var pos=helper.absolutePos(new BlockPos(90800+index++*64,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
            if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable p)p.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var host=(com.hbm.ntm.blockentity.MachineBatteryBlockEntity)level.getBlockEntity(pos);
            try {
                host.setPower(Math.min(173L,host.getMaxPower()));
                var snapshot=host.getClientSyncTag();snapshot.putLong("Delta",4_294_967_321L);host.handleClientSyncTag(snapshot);
                var previous=host.getClass()==com.hbm.ntm.blockentity.MachineBatteryBlockEntity.class?host.getClass().getDeclaredField("previousPowerState"):host.getClass().getSuperclass().getDeclaredField("previousPowerState");previous.setAccessible(true);previous.setLong(host,91L);
                var saved=host.saveWithoutMetadata();for(String key:java.util.List.of("Delta","PowerLog","prevPowerState","lastMode"))check(!saved.contains(key),"source world NBT excludes session field "+key);
                var fresh=(com.hbm.ntm.blockentity.MachineBatteryBlockEntity)host.getType().create(pos,state);fresh.load(saved);
                equal(host.getPower(),fresh.getPower(),"world restore retains HE");equal(0,fresh.getDeltaPerSecond(),"world reload starts fresh delta window");
                var client=(com.hbm.ntm.blockentity.MachineBatteryBlockEntity)host.getType().create(pos,state);client.handleClientSyncTag(host.getClientSyncTag());equal(4_294_967_321L,client.getDeltaPerSecond(),"runtime snapshot retains long delta");
                var persistent=new net.minecraft.nbt.CompoundTag();host.writePersistentState(persistent);equal(91L,persistent.getLong("prevPowerState"),"source persistent item explicitly includes previousPowerState");
                fresh.readPersistentState(persistent);equal(91L,previous.getLong(fresh),"persistent block item keeps its different source contract");
            } finally {level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "genericOutputMetadataLogic")
    public static void genericAssemblerMergesSourceMetadataOutputAndPreservesExistingOrdinaryNbt(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(90100,180,98000));
        level.getChunkAt(pos); var block = ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(); var state = block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var host = (com.hbm.ntm.blockentity.AssemblyMachineBlockEntity)level.getBlockEntity(pos);
        var recipe = com.hbm.ntm.recipe.GenericMachineRecipeRuntime.findByInternalName(level,com.hbm.ntm.recipe.GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,"ass.atomicClock");
        check(recipe != null && host.selectRecipe("ass.atomicClock"), "actual source atomic clock recipe");
        var items = host.getItems(); var oldOutput = recipe.getItemOutputs().get(0).copyWithCount(63);
        oldOutput.getOrCreateTag().putString("ordinaryNbt", "keep-existing");
        for (int i=0;i<recipe.getItemInputs().size();i++) {
            var ingredient = recipe.getItemInputs().get(i); var stack = ingredient.displayStacks().get(0).copyWithCount(ingredient.count()); items.setStackInSlot(4+i, stack);
        }
        try {
            host.getEnergyStorage().setMaxPower(1_000_000L); host.getEnergyStorage().setPower(1_000_000L);
            var wrong = oldOutput.copy(); wrong.setDamageValue(5); items.setStackInSlot(16,wrong);
            com.hbm.ntm.blockentity.AssemblyMachineBlockEntity.serverTick(level,pos,state,host);
            equal(1_000_000L, host.getPower(), "different source metadata blocks without spending HE");
            items.setStackInSlot(16,oldOutput.copy());
            for (int tick=0;tick<310 && items.getStackInSlot(16).getCount()==63;tick++) com.hbm.ntm.blockentity.AssemblyMachineBlockEntity.serverTick(level,pos,state,host);
            equal(64,items.getStackInSlot(16).getCount(), "source item+metadata accepts unrelated ordinary NBT");
            check(ItemStack.matches(oldOutput.copyWithCount(64),items.getStackInSlot(16)), "existing output NBT retained");
            for(int i=0;i<recipe.getItemInputs().size();i++)check(items.getStackInSlot(4+i).isEmpty(), "one exact ingredient batch consumed");
        } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dynamicPowerRestoreLogic")
    public static void dynamicRecipeMachinesRestoreStoredLongPowerBeforeCapacityClamping(GameTestHelper helper) throws Exception {
        int index = 0;
        for (var block : java.util.List.of(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(), ModBlocks.MACHINE_CHEMICAL_PLANT.get(), ModBlocks.MACHINE_ASSEMBLY_FACTORY.get(), ModBlocks.MACHINE_CHEMICAL_FACTORY.get(), ModBlocks.MACHINE_ARC_WELDER.get())) {
            var pos = helper.absolutePos(new BlockPos(89700 + index++ * 64, 180, 98000));
            var state = block.defaultBlockState();
            var type = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, state).getType();
            long stored = 4_294_967_311L;
            for (boolean compound : new boolean[] {false, true}) {
                var saved = new net.minecraft.nbt.CompoundTag();
                saved.putLong("power", compound ? 7L : stored); saved.putLong("maxPower", 2_000L);
                if (compound) {var tag = new net.minecraft.nbt.CompoundTag(); tag.putLong("Power", stored); saved.put("Energy", tag);}
                var fresh = type.create(pos, state); fresh.load(saved);
                var field = fresh.getClass().getDeclaredField("energy"); field.setAccessible(true);
                var energy = (com.hbm.ntm.energy.HbmEnergyStorage) field.get(fresh);
                equal(stored, energy.getPower(), "raw and nested long HE survive dynamic host restore");
                check(energy.getMaxPower() >= stored, "dynamic capacity retains stored HE");
                var client = type.create(pos, state);
                ((com.hbm.ntm.network.HbmLegacyLoadedTile)client).handleClientSyncTag(((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).getClientSyncTag());
                equal(stored, ((com.hbm.ntm.energy.HbmEnergyStorage)field.get(client)).getPower(), "snapshot retains long HE");
                equal(stored, fresh.saveWithoutMetadata().getLong("power"), "natural re-save retains HE");
                var binary = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    ((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).serializeLegacyBufPacket(binary);
                    var binaryClient = type.create(pos,state);
                    ((com.hbm.ntm.network.HbmLegacyLoadedTile)binaryClient).deserializeLegacyBufPacket(binary);
                    equal(stored,((com.hbm.ntm.energy.HbmEnergyStorage)field.get(binaryClient)).getPower(),"binary retains long dynamic HE");
                    equal(0,binary.readableBytes(),"binary consumes exact source field order");
                } finally {binary.release();}
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "assemblyFiniteLogic")
    public static void assemblyAndChemicalFourHostsKeepBlockedResetCoolingAndFreshCycleOwnership(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();int index=0;
        for(var block:java.util.List.of(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(),ModBlocks.MACHINE_CHEMICAL_PLANT.get(),ModBlocks.MACHINE_ASSEMBLY_FACTORY.get(),ModBlocks.MACHINE_CHEMICAL_FACTORY.get())) {
            var pos=helper.absolutePos(new BlockPos(88600+index++*64,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
            if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placed)placed.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var host=level.getBlockEntity(pos);boolean chemical=host instanceof com.hbm.ntm.blockentity.ChemicalPlantBlockEntity||host instanceof com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity;
            boolean factory=host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity||host instanceof com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity;
            var items=assemblyLogicItems(host);String name=chemical?"chem.stone":"ass.atomicClock";
            int blueprint=factory?4:1;int[] inputs=factory?(chemical?com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity.inputSlots(0):com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity.inputSlots(0)):chemical?new int[]{4,5,6}:new int[]{4,5,6,7,8,9,10,11,12,13,14,15};
            int output=factory?(chemical?com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity.outputStart(0):com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity.outputSlot(0)):chemical?7:16;
            if(chemical)items.setStackInSlot(blueprint,com.hbm.ntm.item.ItemBlueprints.make("discover.stone"));
            boolean selected=host instanceof com.hbm.ntm.blockentity.AssemblyMachineBlockEntity a?a.selectRecipe(name):host instanceof com.hbm.ntm.blockentity.ChemicalPlantBlockEntity c?c.selectRecipe(name):host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.selectRecipe(0,name):((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).selectRecipe(0,name);
            check(selected,"source recipe selection for actual host");
            var recipe=com.hbm.ntm.recipe.GenericMachineRecipeRuntime.findByInternalName(level,chemical?com.hbm.ntm.recipe.GenericMachineRecipe.Machine.CHEMICAL_PLANT:com.hbm.ntm.recipe.GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,name);check(recipe!=null,"source representative recipe loaded");
            for(int i=0;i<recipe.getItemInputs().size();i++) {var input=recipe.getItemInputs().get(i).displayStacks().stream().findFirst().orElseThrow().copy();input.setCount(recipe.getItemInputs().get(i).count());items.setStackInSlot(inputs[i],input);}
            if(chemical)for(int i=0;i<3;i++) {var tank=host instanceof com.hbm.ntm.blockentity.ChemicalPlantBlockEntity c?c.getInputTank(i):((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).getInputTank(0,i);var fluid=recipe.getFluidInputs().get(i);tank.setTankType(fluid.type());tank.setFill(fluid.amount());}
            var energyField=host.getClass().getDeclaredField("energy");energyField.setAccessible(true);var energy=(com.hbm.ntm.energy.HbmEnergyStorage)energyField.get(host);
            if (energy != null) energy.setPower(0);
            try {
                assemblyLogicTick(level,pos,state,host);
                energy.setMaxPower(2_000_000L);energy.setPower(2_000_000L);
                var expected=recipe.getItemOutputs().get(0).copy();items.setStackInSlot(output,expected.copyWithCount(64));
                long before=energy == null ? (host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getPower():((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).getPower()) : energy.getPower();assemblyLogicTick(level,pos,state,host);long after=energy == null ? (host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getPower():((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).getPower()) : energy.getPower();equal(before,after,"full output cannot spend machine HE");check(assemblyLogicProgress(host)==0D,"source blocked output resets cycle");items.setStackInSlot(output,ItemStack.EMPTY);
                if(factory) {assemblyLogicTick(level,pos,state,host);check(assemblyLogicProgress(host)==0D,"factory needs actual cooling before processing");var water=host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getWaterTank():((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).getWaterTank();water.setFill(water.getMaxFill());}
                for(int tick=0;tick<5;tick++)assemblyLogicTick(level,pos,state,host);
                check(assemblyLogicProgress(host)>0D&&assemblyLogicProgress(host)<1D,"live partial cycle exists before save");var saved=host.saveWithoutMetadata();double partial=assemblyLogicProgress(host);long stored=energy.getPower();
                var fresh=host.getType().create(pos,state);check(fresh!=null,"fresh machine creates");fresh.load(saved.copy());fresh.setLevel(level);equal(stored,((com.hbm.ntm.energy.HbmEnergyStorage)energyField.get(fresh)).getPower(),"fresh restore retains dynamic HE");check(assemblyLogicProgress(fresh)==partial,"source partial cycle restored exactly");
                var client=fresh.getType().create(pos,state);check(client!=null,"client carrier creates");((com.hbm.ntm.network.HbmLegacyLoadedTile)client).handleClientSyncTag(((com.hbm.ntm.network.HbmLegacyLoadedTile)fresh).getClientSyncTag());check(assemblyLogicProgress(client)==partial,"source progress snapshot preserves fraction");check(assemblyLogicItems(client).getStackInSlot(output).isEmpty(),"snapshot cannot manufacture cargo");
                var freshItems=assemblyLogicItems(fresh);long coolingDebit=0L;
                for(int tick=0;tick<500&&freshItems.getStackInSlot(output).isEmpty();tick++) {
                    com.hbm.ntm.fluid.HbmFluidTank cooling=null;
                    if(factory) {
                        cooling=fresh instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getWaterTank():((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)fresh).getWaterTank();
                        var spent=fresh instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getSpentSteamTank():((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)fresh).getSpentSteamTank();
                        cooling.setFill(cooling.getMaxFill());spent.setFill(0);
                    }
                    int waterBefore=cooling==null?0:cooling.getFill();assemblyLogicTick(level,pos,state,fresh);
                    if(cooling!=null)coolingDebit+=waterBefore-cooling.getFill();
                }
                if(factory)check(coolingDebit>0L&&coolingDebit%100L==0L,"resumed modules debit source cooling in exact 100mB batches");
                check(ItemStack.matches(expected,freshItems.getStackInSlot(output)),"fresh cycle credits one exact source result: "+host.getClass().getSimpleName()+" expected="+expected+" actual="+freshItems.getStackInSlot(output)+" progress="+assemblyLogicProgress(fresh)+" saved="+saved);for(int slot:inputs)check(freshItems.getStackInSlot(slot).isEmpty(),"fresh completed cycle consumes each ordered input once");
                equal(0,items.getStackInSlot(output).getCount(),"fresh host cannot debit old inventory");check(assemblyLogicProgress(host)==partial,"old partial state remains independent");
                for(int slot=0;slot<freshItems.getSlots();slot++)freshItems.setStackInSlot(slot,ItemStack.EMPTY);fresh.setRemoved();
            } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    private static net.minecraftforge.items.ItemStackHandler assemblyLogicItems(net.minecraft.world.level.block.entity.BlockEntity host) {
        return host instanceof com.hbm.ntm.blockentity.AssemblyMachineBlockEntity a?a.getItems():host instanceof com.hbm.ntm.blockentity.ChemicalPlantBlockEntity c?c.getItems():host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getItems():((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).getItems();
    }

    private static double assemblyLogicProgress(net.minecraft.world.level.block.entity.BlockEntity host) {
        return host instanceof com.hbm.ntm.blockentity.AssemblyMachineBlockEntity a?a.getProgress():host instanceof com.hbm.ntm.blockentity.ChemicalPlantBlockEntity c?c.getProgress():host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a?a.getProgress(0):((com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host).getProgress(0);
    }

    private static void assemblyLogicTick(net.minecraft.world.level.Level level,BlockPos pos,net.minecraft.world.level.block.state.BlockState state,net.minecraft.world.level.block.entity.BlockEntity host) {
        if(host instanceof com.hbm.ntm.blockentity.AssemblyMachineBlockEntity a)com.hbm.ntm.blockentity.AssemblyMachineBlockEntity.serverTick(level,pos,state,a);
        else if(host instanceof com.hbm.ntm.blockentity.ChemicalPlantBlockEntity c)com.hbm.ntm.blockentity.ChemicalPlantBlockEntity.serverTick(level,pos,state,c);
        else if(host instanceof com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity a)com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity.serverTick(level,pos,state,a);
        else com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity.serverTick(level,pos,state,(com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity)host);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourceDummyTeardownLogic")
    public static void ordinaryDummyRemovalRetiresProductionCoreAndRebuildCreatesFreshAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:java.util.List.of(ModBlocks.MACHINE_PRESS.get(),ModBlocks.MACHINE_EPRESS.get(),ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(),ModBlocks.MACHINE_CHEMICAL_PLANT.get(),ModBlocks.MACHINE_ASSEMBLY_FACTORY.get(),ModBlocks.MACHINE_CHEMICAL_FACTORY.get(),ModBlocks.MACHINE_REFINERY.get(),ModBlocks.MACHINE_COMPRESSOR.get(),ModBlocks.MACHINE_COMPRESSOR_COMPACT.get(),ModBlocks.MACHINE_ARC_WELDER.get(),ModBlocks.MACHINE_PYROOVEN.get(),ModBlocks.REACTOR_RESEARCH.get(),ModBlocks.MACHINE_REACTOR_BREEDING.get())) {
            var pos=helper.absolutePos(new BlockPos(87600+index++*64,180,98000));
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));
            var state=block.defaultBlockState();var core=(com.hbm.ntm.multiblock.MultiblockCoreBlock)block;
            var layout=core.getMultiblockLayout(state,level,pos);check(layout!=null,"fixed source structure exists");
            for(var offset:layout.checkOffsets())level.setBlock(pos.offset(offset),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
            level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var old=level.getBlockEntity(pos);check(old!=null&&com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level,pos),"actual complete initial structure");
            var retained=new ArrayList<IItemHandler>();for(var face:Direction.values())old.getCapability(ForgeCapabilities.ITEM_HANDLER,face).ifPresent(retained::add);
            var dummy=layout.offsets().stream().map(pos::offset).filter(p->!p.equals(pos)&&level.getBlockEntity(p) instanceof com.hbm.ntm.blockentity.MultiblockDummyBlockEntity).findFirst().orElseThrow();
            level.removeBlock(dummy,false);
            check(old.isRemoved()&&level.getBlockEntity(pos)!=old,"ordinary dummy onRemove destroys its owning core");
            for(var offset:layout.checkOffsets())level.setBlock(pos.offset(offset),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
            level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            check(level.getBlockEntity(pos)!=old&&com.hbm.ntm.multiblock.MultiblockHelper.isCoreLayoutComplete(level,pos),"rebuild is a fresh complete core");
            var cargo=new ItemStack(Items.DIRT,7);for(var view:retained)for(int slot=0;slot<view.getSlots();slot++)check(!view.isItemValid(slot,cargo)&&ItemStack.matches(cargo,view.insertItem(slot,cargo.copy(),false))&&view.extractItem(slot,1,false).isEmpty(),"old authority cannot act on rebuilt machine");
            level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "storageHazardLogic")
    public static void matterBarrelAndBigTanksKeepSourceFlamingAntimatterFailure(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var seen=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.level.Explosion>();
        java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Start> observe=event->{if(event.getLevel()==level){seen.set(event.getExplosion());event.setCanceled(true);}};
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);int index=0;
        var fire=net.minecraft.world.level.Explosion.class.getDeclaredField("fire");fire.setAccessible(true);
        var radius=net.minecraft.world.level.Explosion.class.getDeclaredField("radius");radius.setAccessible(true);
        var type=com.hbm.ntm.fluid.HbmFluids.all().stream().filter(com.hbm.ntm.fluid.FluidType::isAntimatter).findFirst().orElseThrow();
        try {
            for(var block:java.util.List.of(ModBlocks.BARREL_STEEL.get(),ModBlocks.MACHINE_BAT9000.get(),ModBlocks.MACHINE_BIGASSTANK.get())) {
                var pos=helper.absolutePos(new BlockPos(87300+index++*48,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
                if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placed)placed.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
                var host=(com.hbm.ntm.blockentity.FluidTankBlockEntity)level.getBlockEntity(pos);host.getTank().setTankType(type);host.getTank().setFill(17);seen.set(null);
                com.hbm.ntm.blockentity.FluidTankBlockEntity.serverTick(level,pos,state,host);
                check(seen.get()!=null&&fire.getBoolean(seen.get()),"source matter-tank antimatter failure starts a flaming explosion");
                equal(block==ModBlocks.BARREL_STEEL.get()?5:10,(long)radius.getFloat(seen.get()),"source barrel5 and bigtank10 explosion size");
                check(level.getBlockEntity(pos)!=host&&host.isRemoved(),"source failure removes owning core before blast");equal(0,host.getTank().getFill(),"removed failure buffer cannot retain duplicate fluid");level.removeBlock(pos,false);
            }
        } finally {net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pressStateLogic")
    public static void storagePressSavedCycleAndClientSnapshotKeepIndependentStateAndExactInputs(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:java.util.List.of(ModBlocks.MACHINE_PRESS.get(),ModBlocks.MACHINE_EPRESS.get())) {
            var pos=helper.absolutePos(new BlockPos(87000+index++*32,180,98000));level.getChunkAt(pos);var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
            if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placed)placed.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
            var original=level.getBlockEntity(pos);boolean burner=original instanceof com.hbm.ntm.blockentity.BasicMachineBlockEntity;
            var items=burner?((com.hbm.ntm.blockentity.BasicMachineBlockEntity)original).getItems():((com.hbm.ntm.blockentity.ElectricPressBlockEntity)original).getItems();
            var stamp=new ItemStack(ModItems.IRON_PLATE_STAMP.get());var input=new ItemStack(Items.IRON_INGOT,2);input.getOrCreateTag().putString("cycle","preserve");
            items.setStackInSlot(1,stamp.copy());items.setStackInSlot(2,input.copy());
            if(burner) {var host=(com.hbm.ntm.blockentity.BasicMachineBlockEntity)original;host.setProgress(73);host.setSpeed(200);host.setBurnTime(1600);}
            else {var host=(com.hbm.ntm.blockentity.ElectricPressBlockEntity)original;host.setPress(73);host.setPower(49000);}
            var saved=original.saveWithoutMetadata();
            var loaded=original.getType().create(pos,state);check(loaded!=null,"fresh typed host can restore saved cycle");loaded.load(saved.copy());loaded.setLevel(level);
            var restored=burner?((com.hbm.ntm.blockentity.BasicMachineBlockEntity)loaded).getItems():((com.hbm.ntm.blockentity.ElectricPressBlockEntity)loaded).getItems();
            try {
                check(ItemStack.matches(input,restored.getStackInSlot(2))&&ItemStack.matches(stamp,restored.getStackInSlot(1)),"fresh disk restore keeps exact input and stamp ownership");
                equal(73,burner?((com.hbm.ntm.blockentity.BasicMachineBlockEntity)loaded).getProgress():((com.hbm.ntm.blockentity.ElectricPressBlockEntity)loaded).getPress(),"saved partial stroke restores exactly");
                var server=(com.hbm.ntm.network.HbmLegacyLoadedTile)loaded;var snapshot=server.getClientSyncTag();
                var client=loaded.getType().create(pos,state);check(client!=null,"client carrier creates");((com.hbm.ntm.network.HbmLegacyLoadedTile)client).handleClientSyncTag(snapshot.copy());
                equal(73,burner?((com.hbm.ntm.blockentity.BasicMachineBlockEntity)client).getProgress():((com.hbm.ntm.blockentity.ElectricPressBlockEntity)client).getPress(),"first client snapshot copies runtime stroke");
                var clientItems=burner?((com.hbm.ntm.blockentity.BasicMachineBlockEntity)client).getItems():((com.hbm.ntm.blockentity.ElectricPressBlockEntity)client).getItems();
                check(clientItems.getStackInSlot(2).isEmpty(),"render snapshot must not duplicate authoritative inventory into client cargo");
                for(int tick=0;tick<500&&restored.getStackInSlot(3).getCount()<2;tick++) {
                    if(burner)com.hbm.ntm.blockentity.BasicMachineBlockEntity.serverTick(level,pos,state,(com.hbm.ntm.blockentity.BasicMachineBlockEntity)loaded);
                    else com.hbm.ntm.blockentity.ElectricPressBlockEntity.serverTick(level,pos,state,(com.hbm.ntm.blockentity.ElectricPressBlockEntity)loaded);
                }
                equal(2,restored.getStackInSlot(3).getCount(),"resumed partial cycle produces exactly two products");check(restored.getStackInSlot(2).isEmpty(),"resumed cycle consumes exact two inputs");equal(2,restored.getStackInSlot(1).getDamageValue(),"stamp wears once per finished input");
                check(ItemStack.matches(input,items.getStackInSlot(2))&&items.getStackInSlot(3).isEmpty(),"fresh restored instance never spends old host inventory");
            } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);for(int slot=0;slot<restored.getSlots();slot++)restored.setStackInSlot(slot,ItemStack.EMPTY);loaded.setRemoved();level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pressFuelTickOrder")
    public static void fuelPressRefuelsAfterMotionAndCannotUseNewCoalToFinishSameTick(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(86800,180,98000));level.getChunkAt(pos);
        var block=ModBlocks.MACHINE_PRESS.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placed)placed.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var host=(com.hbm.ntm.blockentity.BasicMachineBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        try {
            items.setStackInSlot(0,new ItemStack(Items.COAL));items.setStackInSlot(1,new ItemStack(ModItems.IRON_PLATE_STAMP.get()));items.setStackInSlot(2,new ItemStack(Items.IRON_INGOT));
            host.setSpeed(400);host.setProgress(190);host.setBurnTime(0);
            com.hbm.ntm.blockentity.BasicMachineBlockEntity.serverTick(level,pos,state,host);
            equal(190,host.getProgress(),"source initial zero fuel prevents forward motion before end-of-tick refuel");
            equal(1,items.getStackInSlot(2).getCount(),"new coal cannot immediately consume input");check(items.getStackInSlot(3).isEmpty(),"new coal cannot credit a same-tick product");
            equal(1600,host.getBurnTime(),"coal is stored in full at source end-of-tick refuel");check(items.getStackInSlot(0).isEmpty(),"exactly one coal consumed");
            com.hbm.ntm.blockentity.BasicMachineBlockEntity.serverTick(level,pos,state,host);
            check(host.getProgress()<190&&items.getStackInSlot(3).isEmpty(),"source next tick retracts rather than duplicate finishing old motion");
            equal(1600,host.getBurnTime(),"retraction does not spend another operation");
        } finally {for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkCraneClosure")
    public static void rbmkCraneActualRodRoundTripPreservesOneOwnerAndRetiredConsoleCannotRetarget(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(86200,180,98000));level.getChunkAt(pos);
        var block=ModBlocks.RBMK_CRANE_CONSOLE.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var host=(com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity)level.getBlockEntity(pos);
        var target=pos.east(12);level.getChunkAt(target);var column=RBMKFluidGameTests.placeColumn(level,target,ModBlocks.RBMK_STORAGE);
        for (Direction dir : Direction.Plane.HORIZONTAL) level.getChunkAt(target.relative(dir, 15));
        var cargo=new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());cargo.getOrCreateTag().putString("crane_io","one_owner");
        var down=com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.class.getDeclaredField("goesDown");down.setAccessible(true);
        try {
            check(host.setTarget(target),"live complete crane accepts actual complete column target");
            column.storageMenuItems().setStackInSlot(0,cargo.copy());
            var tag=host.getClientSyncTag();tag.putDouble("progress",0D);host.handleClientSyncTag(tag);down.setBoolean(host,true);
            com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.serverTick(level,pos,state,host);
            check(column.storageItems().getStackInSlot(0).isEmpty()&&ItemStack.matches(cargo,ItemStack.of(host.saveWithoutMetadata().getCompound("held"))),"source crane unload transfers exact rod to held ownership");
            tag=host.getClientSyncTag();tag.putDouble("progress",0D);host.handleClientSyncTag(tag);down.setBoolean(host,true);
            com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.serverTick(level,pos,state,host);
            check(ItemStack.matches(cargo,column.storageItems().getStackInSlot(11))&&!host.saveWithoutMetadata().contains("held"),"source crane loads exact held rod into storage11 without duplication");
            for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"crane uses mechanical rod interaction, no generic resource IO");
            host.setRemoved();check(!host.setTarget(target),"retired crane cannot accept new live resource target");
        } finally {for(int slot=0;slot<12;slot++)column.storageItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(target,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "manualBombSlotsClosure")
    public static void manualBombInventoriesKeepOrdinarySlotLimitsAndNoNetworkCapabilities(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:java.util.List.of(ModBlocks.NUKE_CUSTOM.get(),ModBlocks.BOMB_MULTI.get(),ModBlocks.NUKE_FSTBMB.get())) {
            var pos=helper.absolutePos(new BlockPos(86400+index++*32,180,98000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            var raw=host instanceof com.hbm.ntm.blockentity.CustomNukeBlockEntity c?c.getItems():host instanceof com.hbm.ntm.blockentity.BombMultiBlockEntity b?b.getItems():((com.hbm.ntm.blockentity.BalefireBombBlockEntity)host).getItems();
            net.minecraft.world.inventory.AbstractContainerMenu menu=host instanceof com.hbm.ntm.blockentity.CustomNukeBlockEntity c?new com.hbm.ntm.menu.CustomNukeMenu(1,player.getInventory(),c):host instanceof com.hbm.ntm.blockentity.BombMultiBlockEntity b?new com.hbm.ntm.menu.BombMultiMenu(1,player.getInventory(),b):new com.hbm.ntm.menu.BalefireBombMenu(1,player.getInventory(),(com.hbm.ntm.blockentity.BalefireBombBlockEntity)host);
            var cargo=new ItemStack(Items.DIRT,7);cargo.getOrCreateTag().putString("manual_inventory","ordinary");int limit=host instanceof com.hbm.ntm.blockentity.BombMultiBlockEntity?1:64;
            try {
                player.getInventory().clearContent();
                for(int slot=0;slot<raw.getSlots();slot++) {
                    menu.setCarried(cargo.copy());menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                    check(ItemStack.matches(cargo.copyWithCount(Math.min(limit,7)),raw.getStackInSlot(slot)),"source ordinary manual slot with source limit");menu.setCarried(ItemStack.EMPTY);
                    menu.quickMoveStack(player,slot);check(raw.getStackInSlot(slot).isEmpty(),"source machine cargo can Shift to player");
                }
                player.getInventory().clearContent();player.getInventory().setItem(9,cargo.copy());menu.quickMoveStack(player,raw.getSlots());
                if(host instanceof com.hbm.ntm.blockentity.CustomNukeBlockEntity)check(ItemStack.matches(cargo,raw.getStackInSlot(26))&&raw.getStackInSlot(0).isEmpty(),"source custom nuke player Shift reverse fills last slot26");
                else check(ItemStack.matches(cargo,player.getInventory().getItem(9)),"source BombMulti and Balefire player Shift disabled");
                for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"manual explosive inventories have no source resource network role");
            } finally {menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();for(int slot=0;slot<raw.getSlots();slot++)raw.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkKindsClosure")
    public static void rbmkAllEighteenKindsExposeOnlyTheirSourceResourceRoles(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var registry:java.util.List.of(ModBlocks.RBMK_BLANK,ModBlocks.RBMK_MODERATOR,ModBlocks.RBMK_REFLECTOR,ModBlocks.RBMK_ABSORBER,
                ModBlocks.RBMK_ROD,ModBlocks.RBMK_ROD_MOD,ModBlocks.RBMK_ROD_REASIM,ModBlocks.RBMK_ROD_REASIM_MOD,
                ModBlocks.RBMK_BOILER,ModBlocks.RBMK_HEATER,ModBlocks.RBMK_COOLER,ModBlocks.RBMK_OUTGASSER,ModBlocks.RBMK_STORAGE,
                ModBlocks.RBMK_CONTROL,ModBlocks.RBMK_CONTROL_MOD,ModBlocks.RBMK_CONTROL_AUTO,ModBlocks.RBMK_CONTROL_REASIM,ModBlocks.RBMK_CONTROL_REASIM_AUTO)) {
            var pos=helper.absolutePos(new BlockPos(85400+index++*32,180,98000));level.getChunkAt(pos);var host=RBMKFluidGameTests.placeColumn(level,pos,registry);
            var kind=host.kind();boolean fluid=kind==com.hbm.ntm.block.RBMKColumnBlock.Kind.BOILER||kind==com.hbm.ntm.block.RBMKColumnBlock.Kind.HEATER||kind==com.hbm.ntm.block.RBMKColumnBlock.Kind.COOLER||kind==com.hbm.ntm.block.RBMKColumnBlock.Kind.OUTGASSER;
            for(var face:Direction.values()) {
                boolean item=kind.storage()||kind==com.hbm.ntm.block.RBMKColumnBlock.Kind.OUTGASSER;
                check(host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()==item,"source sided inventory role: "+kind+" "+face);
                check(host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()==(host.isPoweredControlRod()&&face==Direction.DOWN),"source bottom-only reasim control HE role: "+kind);
                check(host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()==fluid,"source fluid role only four column kinds: "+kind);
                if(kind.storage()) {
                    var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);var rod=new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
                    equal(12,view.getSlots(),"source all12 storage slots");
                    for(int slot=0;slot<12;slot++) {
                        check(!view.isItemValid(slot,new ItemStack(Items.DIRT))&&view.isItemValid(slot,rod),"storage automation only rods at every slot");
                        check(view.insertItem(slot,rod.copy(),false).isEmpty(),"live rod storage insertion");
                        check(ItemStack.matches(rod,view.extractItem(slot,1,false)),"source storage all slots extract exact rod");
                    }
                }
            }
            host.setRemoved();check(!host.hasOperationalLayout(),"retired core cannot retain structure authority: "+kind);level.removeBlock(pos,false);
        }
        equal(18,index,"all source column kinds accounted");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dfcInjectionClosure")
    public static void dfcInjectorSixDirectionsKeepTypeCapacityBlockageAndExactCoreCredits(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var face:Direction.values()) {
            var pos=helper.absolutePos(new BlockPos(85000+index++*32,180,98000));level.getChunkAt(pos);
            var state=ModBlocks.DFC_INJECTOR.get().defaultBlockState().setValue(com.hbm.ntm.block.DfcMachineBlock.FACING,face);
            level.setBlock(pos,state,Block.UPDATE_ALL);var target=pos.relative(face,4);level.getChunkAt(target);
            level.setBlock(target,ModBlocks.DFC_CORE.get().defaultBlockState(),Block.UPDATE_ALL);
            var injector=(com.hbm.ntm.blockentity.DfcInjectorBlockEntity)level.getBlockEntity(pos);
            var core=(com.hbm.ntm.blockentity.DfcCoreBlockEntity)level.getBlockEntity(target);
            var a=injector.getFuel1();var b=injector.getFuel2();var x=core.getFuel1();var y=core.getFuel2();
            try {
                for(int step=1;step<4;step++)level.setBlock(pos.relative(face,step),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);
                a.setTankType(com.hbm.ntm.fluid.HbmFluids.DEUTERIUM);b.setTankType(com.hbm.ntm.fluid.HbmFluids.TRITIUM);a.setFill(17);b.setFill(17);
                x.setTankType(a.getTankType());x.setFill(x.getMaxFill()-7);y.setTankType(com.hbm.ntm.fluid.HbmFluids.WATER);y.setFill(31);
                com.hbm.ntm.blockentity.DfcInjectorBlockEntity.serverTick(level,pos,state,injector);
                equal(10,a.getFill(),"matching core only accepts remaining7 capacity");equal(x.getMaxFill(),x.getFill(),"core receives exact7 once");equal(17,b.getFill(),"nonempty wrong type blocks second fuel");equal(31,y.getFill(),"wrong core tank unchanged");
                y.setFill(0);com.hbm.ntm.blockentity.DfcInjectorBlockEntity.serverTick(level,pos,state,injector);
                equal(0,b.getFill(),"empty core changes type and accepts all17");equal(17,y.getFill(),"second core exact17 credit");check(y.getTankType()==b.getTankType(),"empty core adopts source type");
                y.setFill(0);b.setFill(17);level.setBlock(pos.relative(face),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);
                com.hbm.ntm.blockentity.DfcInjectorBlockEntity.serverTick(level,pos,state,injector);
                equal(17,b.getFill(),"opaque block stops source beam without debit");equal(0,y.getFill(),"blocked beam cannot credit core");
                level.removeBlock(pos.relative(face),false);com.hbm.ntm.blockentity.DfcInjectorBlockEntity.serverTick(level,pos,state,injector);
                equal(0,b.getFill(),"unblocked beam resumes source transfer");equal(17,y.getFill(),"resumed core credited once");
                var retained=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
                for(var side:Direction.values()) {
                    check(!core.getCapability(ForgeCapabilities.FLUID_HANDLER,side).isPresent()&&!core.getCapability(ForgeCapabilities.ENERGY,side).isPresent(),"core does not invent pipe or HE IO");
                    check(!injector.getCapability(ForgeCapabilities.ENERGY,side).isPresent(),"injector uses no HE");
                    injector.getCapability(ForgeCapabilities.FLUID_HANDLER,side).ifPresent(retained::add);
                }
                a.setFill(31);b.setFill(31);injector.setRemoved();
                var offer=com.hbm.ntm.fluid.HbmFluidForgeMappings.toForge(a.getTankType(),7);
                for(var view:retained) {equal(0,view.fill(offer,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE),"retired injector cannot accept fluid");check(view.drain(7,net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE).isEmpty(),"injector has no extraction role");}
                equal(31,a.getFill(),"retired injector fuel authority preserved");
            } finally {a.setFill(0);b.setFill(0);x.setFill(0);y.setFill(0);level.removeBlock(pos,false);level.removeBlock(target,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pileRetiredClosure")
    public static void pileLoaderAllFacesKeepOneRodAndCannotCreditRetiredHost(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(84600,180,98000));level.getChunkAt(pos);
        var state=ModBlocks.PILE_DEVICE.get().defaultBlockState().setValue(com.hbm.ntm.block.Mk2PileDeviceBlock.KIND,com.hbm.ntm.block.Mk2PileDeviceBlock.Kind.LOADER);
        level.setBlock(pos,state,Block.UPDATE_ALL);var host=(com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity)level.getBlockEntity(pos);
        var rod=new ItemStack(ModItems.PILE_ROD.get());var retained=new ArrayList<IItemHandler>();
        for(var face:Direction.values()) {
            var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);retained.add(view);
            equal(1,view.getSlots(),"source loader exposes single slot");equal(1,view.getSlotLimit(0),"source single rod limit");
            check(!view.isItemValid(0,new ItemStack(Items.DIRT))&&view.isItemValid(0,rod),"only pile rods accepted");
            check(view.insertItem(0,rod.copy(),true).isEmpty()&&host.getLoaderStack().isEmpty(),"live simulation cannot credit rod");
            check(view.extractItem(0,1,false).isEmpty(),"source never exposes extraction");
        }
        host.setRemoved();boolean bad=false;
        for(var view:retained) {bad|=view.isItemValid(0,rod);bad|=view.insertItem(0,rod.copy(),true).isEmpty();bad|=view.insertItem(0,rod.copy(),false).isEmpty();}
        boolean preserved=host.getLoaderStack().isEmpty();level.removeBlock(pos,false);
        check(!bad&&preserved,"all cached pile loader views must reject retired host credit");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dfcMenuClosure")
    public static void dfcMenusKeepSourceOrdinarySlotsAndDisabledInjectorShift(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:java.util.List.of(ModBlocks.DFC_CORE.get(),ModBlocks.DFC_INJECTOR.get(),ModBlocks.DFC_STABILIZER.get())) {
            var pos=helper.absolutePos(new BlockPos(84800+index++*32,180,98000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);
            net.minecraftforge.items.ItemStackHandler raw=host instanceof com.hbm.ntm.blockentity.DfcCoreBlockEntity c?c.getItems():host instanceof com.hbm.ntm.blockentity.DfcInjectorBlockEntity i?i.getItems():((com.hbm.ntm.blockentity.DfcStabilizerBlockEntity)host).getItems();
            net.minecraft.world.inventory.AbstractContainerMenu menu=host instanceof com.hbm.ntm.blockentity.DfcCoreBlockEntity c?new com.hbm.ntm.menu.DfcCoreMenu(1,player.getInventory(),c):host instanceof com.hbm.ntm.blockentity.DfcInjectorBlockEntity i?new com.hbm.ntm.menu.DfcInjectorMenu(1,player.getInventory(),i):new com.hbm.ntm.menu.DfcStabilizerMenu(1,player.getInventory(),(com.hbm.ntm.blockentity.DfcStabilizerBlockEntity)host);
            var cargo=new ItemStack(Items.DIRT,7);cargo.getOrCreateTag().putString("dfc","ordinary");boolean injector=host instanceof com.hbm.ntm.blockentity.DfcInjectorBlockEntity;
            try {
                player.getInventory().clearContent();
                for(int slot=0;slot<raw.getSlots();slot++) {
                    menu.setCarried(cargo.copy());menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                    if(injector&&slot%2==1) {check(raw.getStackInSlot(slot).isEmpty(),"source injector remainder rejects manual input");menu.setCarried(ItemStack.EMPTY);continue;}
                    check(ItemStack.matches(cargo,raw.getStackInSlot(slot)),"source DFC ordinary manual slot accepts non-special cargo");
                    menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);check(ItemStack.matches(cargo,menu.getCarried()),"manual withdrawal keeps cargo");menu.setCarried(ItemStack.EMPTY);
                }
                player.getInventory().setItem(9,cargo.copy());menu.quickMoveStack(player,raw.getSlots());
                check(injector?ItemStack.matches(cargo,player.getInventory().getItem(9)):ItemStack.matches(cargo,raw.getStackInSlot(0)),"source injector rejects player Shift; other two use ordinary first slot");
                for(var face:Direction.values())check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"source DFC empty sided slots stay inaccessible");
            } finally {menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();for(int slot=0;slot<raw.getSlots();slot++)raw.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkExchangeClosure")
    public static void rbmkAutoloaderExchangesActualColumnOnceAndPreservesBlockedRods(GameTestHelper helper) {
        var level=helper.getLevel();var core=helper.absolutePos(new BlockPos(84200,180,98000));level.getChunkAt(core);
        var column=RBMKFluidGameTests.placeColumn(level,core,ModBlocks.RBMK_ROD);
        var pos=core.above(com.hbm.ntm.neutron.RBMKStructureDimensions.columnHeightAboveCore()+1);
        var block=ModBlocks.RBMK_AUTOLOADER.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var host=(com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity)level.getBlockEntity(pos);
        check(host.hasCompleteLayout()&&column.hasOperationalLayout(),"actual loader above complete source fuel column");
        var items=(net.minecraftforge.items.IItemHandlerModifiable)host.items();
        var fresh=new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());var item=(com.hbm.ntm.item.RBMKFuelRodItem)fresh.getItem();item.setLegacyDefaultState(fresh);
        fresh.getOrCreateTag().putString("exchange","fresh");var old=fresh.copy();old.getOrCreateTag().putString("exchange","old");
        var spent=item.getState(old);spent.setRemainingYield(item.getSpec().totalYield()*0.49D);item.setState(old,spent);
        try {
            check(column.autoloaderLoadFuelRod(old),"seed actual cold depleted target");
            items.setStackInSlot(0,fresh.copy());
            for(int slot=9;slot<18;slot++)items.setStackInSlot(slot,old.copy());
            var tag=host.saveWithoutMetadata();tag.putDouble("piston",1D);tag.putBoolean("ret",false);tag.putInt("delay",0);host.load(tag);
            com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level,pos,state,host);
            check(ItemStack.matches(old,column.fuelRod())&&ItemStack.matches(fresh,items.getStackInSlot(0)),"full spent buffer cannot overwrite target or consume replacement");
            items.setStackInSlot(11,ItemStack.EMPTY);
            tag=host.saveWithoutMetadata();tag.putDouble("piston",1D);tag.putBoolean("ret",false);tag.putInt("delay",0);host.load(tag);
            com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level,pos,state,host);
            check(ItemStack.matches(fresh,column.fuelRod())&&items.getStackInSlot(0).isEmpty()&&ItemStack.matches(old,items.getStackInSlot(11)),"source first free output gets exact old rod and target gets exact replacement");
            com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level,pos,state,host);
            check(ItemStack.matches(fresh,column.fuelRod())&&ItemStack.matches(old,items.getStackInSlot(11))&&items.getStackInSlot(0).isEmpty(),"retraction cannot duplicate a second exchange");
        } finally {
            for(int slot=0;slot<18;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
            column.rodMenuItems().setStackInSlot(0,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(core,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkColumnRetiredClosure")
    public static void rbmkColumnRetiredViewsCannotSpendInventoryThroughIntactWorldLayout(GameTestHelper helper) {
        var level=helper.getLevel();var cargo=new ItemStack(Items.DIRT,7);boolean leaked=false;int index=0;
        for(var registry:java.util.List.of(ModBlocks.RBMK_STORAGE,ModBlocks.RBMK_OUTGASSER,ModBlocks.RBMK_ROD,ModBlocks.RBMK_HEATER)) {
            var pos=helper.absolutePos(new BlockPos(84400+index++*32,180,98000));level.getChunkAt(pos);
            var host=RBMKFluidGameTests.placeColumn(level,pos,registry);
            var views=new ArrayList<IItemHandler>();
            for(var face:Direction.values())host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).ifPresent(views::add);
            host.getCapability(ForgeCapabilities.ITEM_HANDLER,null).ifPresent(views::add);
            net.minecraftforge.items.IItemHandlerModifiable raw=host.kind().storage()?host.storageMenuItems():host.kind().rod()?host.rodMenuItems():host.kind()==com.hbm.ntm.block.RBMKColumnBlock.Kind.HEATER?host.heaterMenuItems():host.outgasserMenuItems();
            raw.setStackInSlot(0,cargo.copy());host.setRemoved();
            for(var view:views)for(int slot=0;slot<view.getSlots();slot++)leaked|=!view.extractItem(slot,1,true).isEmpty()||!view.extractItem(slot,1,false).isEmpty();
            level.removeBlock(pos,false);
        }
        check(!leaked,"retired RBMK column item views cannot spend inventory while its old structure remains intact");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkInletOutletClosure")
    public static void rbmkInletOutletSixFacesKeepOnlySourceFluidRoleAndRejectRetiredViews(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:java.util.List.of(ModBlocks.RBMK_STEAM_INLET.get(),ModBlocks.RBMK_STEAM_OUTLET.get())) {
            var pos=helper.absolutePos(new BlockPos(84000+index++*32,200,98000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);boolean inlet=host instanceof com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity;
            var tank=inlet?((com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity)host).waterTank():((com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity)host).steamTank();
            var type=inlet?com.hbm.ntm.fluid.HbmFluids.WATER:com.hbm.ntm.fluid.HbmFluids.SUPERHOTSTEAM;
            var offer=com.hbm.ntm.fluid.HbmFluidForgeMappings.toForge(type,17);var wrong=com.hbm.ntm.fluid.HbmFluidForgeMappings.toForge(com.hbm.ntm.fluid.HbmFluids.DIESEL,17);
            var views=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            var execute=net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
            for(var face:Direction.values()) {
                var view=host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);
                tank.setFill(inlet?0:31);equal(0,view.fill(wrong,execute),"source inlet/outlet cannot accept arbitrary fluid");
                equal(inlet?17:0,view.fill(offer,execute),"source input role only");
                equal(inlet?0:7,view.drain(7,execute).getAmount(),"source output role only");
                equal(inlet?17:24,tank.getFill(),"exact single tank authority");
                check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source inlet/outlet has no item or HE role");
            }
            tank.setFill(31);host.setRemoved();
            for(var view:views) {equal(0,view.fill(offer,execute),"retired inlet rejects old fill");check(view.drain(7,execute).isEmpty(),"retired outlet rejects old drain");}
            equal(31,tank.getFill(),"retired inlet/outlet authority preserved");tank.setFill(0);level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkAutoloaderClosure")
    public static void rbmkAutoloaderKeepsCyclePistonSlotsAndCannotSpendRetiredInventory(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(83800,200,98000));
        level.getChunkAt(pos);var block=ModBlocks.RBMK_AUTOLOADER.get();var state=block.defaultBlockState();
        level.setBlock(pos,state,Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));
        var host=(com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity)level.getBlockEntity(pos);
        check(host.hasCompleteLayout(),"source nine-block autoloader layout complete");
        var rod=new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var rodItem=(com.hbm.ntm.item.RBMKFuelRodItem)rod.getItem();rodItem.setLegacyDefaultState(rod);
        var spent=rod.copy();var spentState=rodItem.getState(spent);spentState.setRemainingYield(rodItem.getSpec().totalYield()*0.49D);rodItem.setState(spent,spentState);
        var items=(net.minecraftforge.items.IItemHandlerModifiable)host.items();var retained=new ArrayList<IItemHandler>();
        var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var menu=new com.hbm.ntm.menu.RBMKAutoloaderMenu(1,player.getInventory(),host);
        try {
            for(var face:Direction.values()) {
                var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);retained.add(view);
                equal(18,view.getSlots(),"fully retracted source autoloader exposes18 slots");
                for(int slot=0;slot<18;slot++) {
                    check(view.isItemValid(slot,rod)==(slot<9),"source only first9 input rods");
                    check(!view.isItemValid(slot,spent),"below50percent rejects replenishment");
                    items.setStackInSlot(slot,slot<9?ItemStack.EMPTY:spent.copy());
                    check(view.insertItem(slot,rod.copy(),true).isEmpty()==(slot<9),"simulation follows source input range");
                    check(view.extractItem(slot,1,true).isEmpty()==(slot<9),"simulation follows source output range");
                    items.setStackInSlot(slot,ItemStack.EMPTY);
                }
                check(!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"autoloader has no invented HE/fluid role");
            }
            player.getInventory().clearContent();player.getInventory().setItem(9,rod.copy());menu.quickMoveStack(player,18);
            check(ItemStack.matches(rod,items.getStackInSlot(0)),"source Shift inserts into first eligible input");items.setStackInSlot(0,ItemStack.EMPTY);
            var tag=host.saveWithoutMetadata();tag.putDouble("piston",0.5D);host.load(tag);
            for(var view:retained)check(!view.isItemValid(0,rod)&&!view.insertItem(0,rod.copy(),false).isEmpty()&&view.extractItem(9,1,false).isEmpty(),"extended piston blocks physical item automation");
            menu.setCarried(rod.copy());menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            check(ItemStack.matches(rod,items.getStackInSlot(0)),"source manual GUI input remains usable while piston moves");
            menu.setCarried(ItemStack.EMPTY);menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            check(ItemStack.matches(rod,menu.getCarried()),"source manual withdrawal while moving");menu.setCarried(ItemStack.EMPTY);
            tag=host.saveWithoutMetadata();tag.putDouble("piston",0D);host.load(tag);items.setStackInSlot(9,spent.copy());
            host.setRemoved();boolean bad=false;
            for(var view:retained) {bad|=view.isItemValid(0,rod);bad|=view.insertItem(0,rod.copy(),false).isEmpty();bad|=!view.extractItem(9,1,false).isEmpty();}
            check(!bad,"retired autoloader cannot use a complete layout still in the world as authorization");
        } finally {
            for(int slot=0;slot<18;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
            menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pwrMenuClosure")
    public static void pwrMenuKeepsOrdinaryManualSlotsAndIdentifierSpecificShiftWithNoFallback(GameTestHelper helper) {
        var level=helper.getLevel();var player=net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var pos=helper.absolutePos(new BlockPos(83500,200,98000));level.getChunkAt(pos);
        level.setBlock(pos,ModBlocks.PWR_CONTROLLER.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(PWRControllerBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        var menu=new com.hbm.ntm.menu.PWRMenu(1,player.getInventory(),host);
        var cargo=new ItemStack(Items.DIRT,7);cargo.getOrCreateTag().putString("pwr_menu","ordinary");
        try {
            player.getInventory().clearContent();
            for(int slot:new int[]{0,2}) {
                menu.setCarried(cargo.copy());menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                check(ItemStack.matches(cargo,items.getStackInSlot(slot)),"source ordinary manual PWR slot");
                menu.clicked(slot,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
                check(ItemStack.matches(cargo,menu.getCarried()),"manual removal preserves exact cargo");menu.setCarried(ItemStack.EMPTY);
            }
            player.getInventory().setItem(9,cargo.copy());menu.clicked(3,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,player);
            check(ItemStack.matches(cargo,items.getStackInSlot(0)),"nonidentifier Shift goes into source ordinary fuel slot");
            items.setStackInSlot(0,ItemStack.EMPTY);
            var identifier=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
            com.hbm.ntm.item.FluidIdentifierItem.setType(identifier,com.hbm.ntm.fluid.HbmFluids.COOLANT,true);
            player.getInventory().setItem(9,identifier.copy());menu.clicked(3,0,net.minecraft.world.inventory.ClickType.QUICK_MOVE,player);
            check(ItemStack.matches(identifier,items.getStackInSlot(2)),"identifier Shift uses dedicated slot2");
            items.setStackInSlot(2,new ItemStack(Items.STONE,64));player.getInventory().setItem(9,identifier.copy());
            menu.quickMoveStack(player,3);check(ItemStack.matches(identifier,player.getInventory().getItem(9))&&items.getStackInSlot(0).isEmpty(),"blocked identifier does not fall back to fuel slot");
            items.setStackInSlot(2,ItemStack.EMPTY);items.setStackInSlot(0,cargo.copyWithCount(63));
            player.getInventory().setItem(9,cargo.copy());menu.quickMoveStack(player,3);
            equal(64,items.getStackInSlot(0).getCount(),"source single target partial Shift");
            equal(6,player.getInventory().getItem(9).getCount(),"partial Shift leaves remainder in player");
            check(items.getStackInSlot(2).isEmpty(),"ordinary Shift does not spill to identifier");
            menu.setCarried(cargo.copy());menu.clicked(1,0,net.minecraft.world.inventory.ClickType.PICKUP,player);
            check(items.getStackInSlot(1).isEmpty(),"source output1 rejects manual placement");
        } finally {
            for(int slot=0;slot<3;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);
            menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pwrCoreRetainedClosure")
    public static void pwrControllerCachedItemViewKeepsSourceFuelAndRetiredAuthorityBoundary(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(83400,200,98000));
        level.getChunkAt(pos);level.setBlock(pos,ModBlocks.PWR_CONTROLLER.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(PWRControllerBlockEntity)level.getBlockEntity(pos);var items=host.getItems();
        var fuel=new ItemStack(ModItems.PWR_FUEL_ITEMS.get(0).get(),3);fuel.getOrCreateTag().putString("pwr_io","preserve");
        var output=new ItemStack(ModItems.PWR_FUEL_HOT_ITEMS.get(0).get(),7);var retained=new ArrayList<IItemHandler>();
        for(var face:Direction.values()) {
            var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);retained.add(view);
            items.setStackInSlot(0,ItemStack.EMPTY);items.setStackInSlot(1,output.copy());
            check(view.insertItem(0,fuel.copy(),false).isEmpty(),"live PWR only accepts source fuel");
            check(!view.isItemValid(0,new ItemStack(Items.DIRT)),"PWR rejects nonfuel external input");
            equal(1,view.extractItem(1,1,false).getCount(),"live hot PWR product extraction");
            equal(6,items.getStackInSlot(1).getCount(),"hot product debited once");
            check(!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source PWR exposes no HE role");
        }
        var before=items.serializeNBT().copy();host.setRemoved();boolean bad=false;
        for(var view:retained) {
            bad|=view.isItemValid(0,fuel);bad|=!ItemStack.matches(fuel,view.insertItem(0,fuel.copy(),true));
            bad|=!ItemStack.matches(fuel,view.insertItem(0,fuel.copy(),false));
            bad|=!view.extractItem(1,1,true).isEmpty();bad|=!view.extractItem(1,1,false).isEmpty();
        }
        boolean preserved=before.equals(items.serializeNBT());
        for(int slot=0;slot<3;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);
        check(!bad&&preserved,"cached PWR core inventory must not spend retired authority");helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "breedingRetainedClosure")
    public static void breedingReactorCachedExternalViewsCannotSpendRetiredInventory(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(83200,200,98000));
        level.getChunkAt(pos); level.setBlock(pos,ModBlocks.MACHINE_REACTOR_BREEDING.get().defaultBlockState(),Block.UPDATE_ALL);
        var host = (BreedingReactorBlockEntity) level.getBlockEntity(pos); var items = host.getItems();
        var offered = new ItemStack(Items.DIRT,7); offered.getOrCreateTag().putString("breeding_io","preserve");
        var output = new ItemStack(Items.IRON_INGOT,17); output.getOrCreateTag().putString("breeding_product","preserve");
        var retained = new ArrayList<IItemHandler>();
        for(var face:Direction.values()) {
            var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new); retained.add(view);
            items.setStackInSlot(0,ItemStack.EMPTY); items.setStackInSlot(1,output.copy());
            check(view.insertItem(0,offered.copy(),false).isEmpty(),"source arbitrary input0 remains valid");
            check(ItemStack.matches(offered,items.getStackInSlot(0)),"live input credits exact NBT/count");
            check(view.extractItem(0,1,false).isEmpty(),"source input0 cannot be extracted");
            check(ItemStack.matches(output.copyWithCount(1),view.extractItem(1,1,false)),"live product1 extraction keeps NBT");
            equal(16,items.getStackInSlot(1).getCount(),"live output debits once");
            check(!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source breeder has no standard energy/fluid role");
        }
        var before=items.serializeNBT().copy();host.setRemoved(); boolean bad=false;
        for(var view:retained) {
            bad|=view.isItemValid(0,offered);
            bad|=!ItemStack.matches(offered,view.insertItem(0,offered.copy(),true));
            bad|=!ItemStack.matches(offered,view.insertItem(0,offered.copy(),false));
            bad|=!view.extractItem(1,1,true).isEmpty();bad|=!view.extractItem(1,1,false).isEmpty();
        }
        boolean preserved=before.equals(items.serializeNBT());
        items.setStackInSlot(0,ItemStack.EMPTY);items.setStackInSlot(1,ItemStack.EMPTY);level.removeBlock(pos,false);
        check(!bad&&preserved,"retired breeding inventory remains intact through all six cached item views");helper.succeed();
    }

    private static void check(boolean condition,String message) {if(!condition)throw new AssertionError(message);}
    private static void equal(long expected,long actual,String message) {check(expected==actual,message+": expected "+expected+", got "+actual);}
}
