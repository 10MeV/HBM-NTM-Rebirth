package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.ROR;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.blockentity.TurbineGasBlockEntity;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.CombustibleFluidTrait;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.network.packet.ClientInformPacket;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.api.redstoneoverradio.RTTYDeviceState;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.entity.logic.NukeExplosionMk3Entity;
import com.hbm.ntm.util.BufferUtil;
import com.hbm.ntm.world.BlockMigrationHelper;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Regression coverage for transient process-local state that is scoped to a level. */
@PrefixGameTestTemplate(false)
public final class RuntimeLifecycleGameTests {
    private RuntimeLifecycleGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(RuntimeLifecycleGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "capabilityLifecycle")
    public static void forwardedCapabilitiesKeepBoundedSourceListeners(GameTestHelper helper) throws Exception {
        var source = net.minecraftforge.common.util.LazyOptional.of(Object::new);
        var listenersField = source.getClass().getDeclaredField("listeners");
        listenersField.setAccessible(true);
        var listeners = (java.util.Set<?>) listenersField.get(source);
        int initial = listeners.size();
        int[] cleaned = {0};
        for (int i = 0; i < 4096; i++) {
            var view = net.minecraftforge.common.util.LazyOptional.of(Object::new);
            com.hbm.ntm.util.CapabilityInvalidation.forward(source, view, () -> cleaned[0]++);
            check(view.isPresent() && listeners.size() == initial + 1,
                    "a live source owns one dispatcher across repeated port reloads");
            view.invalidate();
            check(!view.isPresent() && cleaned[0] == i + 1, "each retired port cleans up exactly once");
        }
        var sourcesField = com.hbm.ntm.util.CapabilityInvalidation.class.getDeclaredField("SOURCES");
        sourcesField.setAccessible(true);
        var sources = (java.util.Map<?, ?>) sourcesField.get(null);
        Object dispatcher = sources.get(source);
        var bindingsField = dispatcher.getClass().getDeclaredField("bindings");
        bindingsField.setAccessible(true);
        check(((java.util.Set<?>) bindingsField.get(dispatcher)).isEmpty(),
                "retired ports are actually removed from the shared dispatcher");
        var view = net.minecraftforge.common.util.LazyOptional.of(Object::new);
        com.hbm.ntm.util.CapabilityInvalidation.forward(source, view, () -> cleaned[0]++);
        check(((java.util.Set<?>) bindingsField.get(dispatcher)).size() == 1,
                "a live downstream has an attached invalidation binding");
        source.invalidate();
        check(!view.isPresent() && cleaned[0] == 4097 && !sources.containsKey(source),
                "source retirement invalidates the final view and releases its index");
        var late = net.minecraftforge.common.util.LazyOptional.of(Object::new);
        com.hbm.ntm.util.CapabilityInvalidation.forward(source, late, () -> cleaned[0]++);
        check(!late.isPresent() && cleaned[0] == 4098 && !sources.containsKey(source),
                "an already retired source cannot create a live forwarded view");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "capabilityLifecycle")
    public static void forwardedCapabilityRetirementPreservesReentrantReplacement(GameTestHelper helper) {
        var source = net.minecraftforge.common.util.LazyOptional.of(Object::new);
        var replacementSource = net.minecraftforge.common.util.LazyOptional.of(Object::new);
        var old = net.minecraftforge.common.util.LazyOptional.of(Object::new);
        var cache = new java.util.HashMap<String, net.minecraftforge.common.util.LazyOptional<Object>>();
        cache.put("port", old);
        int[] cleaned = {0};
        com.hbm.ntm.util.CapabilityInvalidation.forward(source, old, () -> {
            cache.remove("port", old);
            cleaned[0]++;
        });
        old.addListener(ignored -> {
            var replacement = net.minecraftforge.common.util.LazyOptional.of(Object::new);
            cache.put("port", replacement);
            com.hbm.ntm.util.CapabilityInvalidation.forward(replacementSource, replacement, () -> {
                cache.remove("port", replacement);
                cleaned[0]++;
            });
        });
        source.invalidate();
        var replacement = cache.get("port");
        check(!old.isPresent() && replacement != null && replacement.isPresent() && cleaned[0] == 1,
                "old cleanup cannot erase a replacement created by a downstream listener");
        source.invalidate();
        check(replacement.isPresent() && cleaned[0] == 1, "repeated source retirement is harmless");
        replacementSource.invalidate();
        check(!replacement.isPresent() && cache.isEmpty() && cleaned[0] == 2,
                "the replacement follows only its own source lifetime");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "packetSync")
    public static void missileMultipartInitialChunkAndRangeStayExact(GameTestHelper helper) throws Exception {
        var assembly = packetAuditAssembly(helper);
        String[] parts = {"mp_warhead_10_he", "mp_fuselage_10_kerosene",
                "mp_stability_10_flat", "mp_thruster_10_kerosene"};
        for (int index = 0; index < parts.length; index++) {
            var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                    new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, parts[index]));
            if (!(item instanceof com.hbm.ntm.item.missile.MissilePartItem)) {
                throw new AssertionError("missing source-backed missile part " + parts[index]);
            }
            assembly.getItems().setStackInSlot(index + 1, new net.minecraft.world.item.ItemStack(item));
        }
        CompoundTag initialTag = assembly.getUpdateTag();
        var receiver = new com.hbm.ntm.blockentity.MissileAssemblyBlockEntity(
                assembly.getBlockPos(), assembly.getBlockState());
        receiver.handleUpdateTag(initialTag);
        var previewField = assembly.getClass().getDeclaredField("clientMultipart");
        previewField.setAccessible(true);
        var expected = com.hbm.ntm.network.MissileMultipartSnapshot.of(
                assembly.getItems().getStackInSlot(1), assembly.getItems().getStackInSlot(2),
                assembly.getItems().getStackInSlot(3), assembly.getItems().getStackInSlot(4));
        assertEquals(expected, previewField.get(receiver), "native initial chunk tag initializes all four preview parts");
        assembly.getItems().setStackInSlot(1, net.minecraft.world.item.ItemStack.EMPTY);
        receiver.handleUpdateTag(assembly.getUpdateTag());
        if (((com.hbm.ntm.network.MissileMultipartSnapshot) previewField.get(receiver)).warhead() != null) {
            throw new AssertionError("native initial tag failed to clear a removed part");
        }

        var player = packetAuditPlayer(helper);
        var eligible = assembly.getClass().getDeclaredMethod("isMultipartRecipient",
                ServerLevel.class, net.minecraft.server.level.ServerPlayer.class);
        eligible.setAccessible(true);
        BlockPos pos = assembly.getBlockPos();
        player.setPos(pos.getX() + 249.999D, pos.getY(), pos.getZ());
        assertEquals(true, eligible.invoke(assembly, helper.getLevel(), player), "inside original 250-block radius");
        player.setPos(pos.getX() + 250.0D, pos.getY(), pos.getZ());
        assertEquals(false, eligible.invoke(assembly, helper.getLevel(), player), "strict original radius boundary");
        player.setPos(pos.getX(), pos.getY() + 250.0D, pos.getZ());
        assertEquals(false, eligible.invoke(assembly, helper.getLevel(), player), "radius includes vertical distance");
        player.setPos(pos.getX() + 200.0D, pos.getY(), pos.getZ() + 200.0D);
        assertEquals(false, eligible.invoke(assembly, helper.getLevel(), player), "radius is spherical, not an axis box");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "packetSync")
    public static void missileMultipartWatchAndMachineLifecycleResend(GameTestHelper helper) throws Exception {
        var assembly = packetAuditAssembly(helper);
        var field = assembly.getClass().getDeclaredField("multipartSync");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var state = (com.hbm.ntm.network.HbmRecipientSnapshotState<net.minecraft.server.level.ServerPlayer,
                com.hbm.ntm.network.MissileMultipartSnapshot>) field.get(assembly);
        var player = packetAuditPlayer(helper);
        var snapshot = com.hbm.ntm.network.MissileMultipartSnapshot.EMPTY;
        java.util.function.Consumer<com.hbm.ntm.network.MissileMultipartSnapshot> sink = value -> { };
        assertEquals(true, state.sendIfChanged(player, snapshot, sink), "first empty preview is sent");
        assertEquals(false, state.sendIfChanged(player, snapshot, sink), "unchanged preview is suppressed");
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.level.ChunkWatchEvent.Watch(
                player, helper.getLevel().getChunkAt(assembly.getBlockPos()), helper.getLevel()));
        assertEquals(true, state.sendIfChanged(player, snapshot, sink), "registered Watch handler resets receiver state");
        assembly.load(assembly.saveWithoutMetadata());
        assertEquals(true, state.sendIfChanged(player, snapshot, sink), "machine load resets recipient state");
        assembly.setRemoved();
        assertEquals(true, state.sendIfChanged(player, snapshot, sink), "machine removal clears recipient state");
        helper.succeed();
    }

    private static com.hbm.ntm.blockentity.MissileAssemblyBlockEntity packetAuditAssembly(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(pos, ModBlocks.MACHINE_MISSILE_ASSEMBLY.get().defaultBlockState(),
                net.minecraft.world.level.block.Block.UPDATE_ALL);
        if (helper.getLevel().getBlockEntity(pos) instanceof com.hbm.ntm.blockentity.MissileAssemblyBlockEntity assembly) {
            return assembly;
        }
        throw new AssertionError("missing missile assembly fixture");
    }

    private static ServerPlayer packetAuditPlayer(GameTestHelper helper) {
        return net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "packet_audit"));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "packetSync")
    public static void oilDetectorSendsPrivateTranslatedResults(GameTestHelper helper) {
        ServerPlayer player = packetAuditPlayer(helper);
        List<ClientInformPacket> notices = captureNotices(player);
        // Keep all 13 sample columns inside this test's own workspace.
        BlockPos origin = helper.absolutePos(new BlockPos(14, 6, 14));
        player.moveTo(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D, 0, 0);
        HbmPlayerProperties.toggleHud(player);
        assertEquals(false, HbmPlayerProperties.isHudEnabled(player), "equipment HUD disabled");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.OIL_DETECTOR.get()));
        BlockPos direct = origin.below(2);
        BlockPos nearby = direct.offset(5, 0, 5);
        var oil = ModBlocks.legacyBlock("ore_oil").get().defaultBlockState();
        var level = helper.getLevel();
        var previousDirect = level.getBlockState(direct);
        var previousNearby = level.getBlockState(nearby);
        try {
            level.setBlockAndUpdate(direct, ModBlocks.legacyBlock("ore_oil_sand").get().defaultBlockState());
            new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1).handle(player.connection);
            level.setBlockAndUpdate(nearby, oil);
            new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 2).handle(player.connection);
            level.setBlockAndUpdate(direct, oil);
            player.setItemInHand(InteractionHand.OFF_HAND, player.getMainHandItem());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            new ServerboundUseItemPacket(InteractionHand.OFF_HAND, 3).handle(player.connection);
            var hudOff = Component.translatable("gui.hbm_ntm_rebirth.toggle_off",
                    Component.translatable("gui.hbm_ntm_rebirth.hud")).withStyle(ChatFormatting.RED);
            assertEquals(List.of(new ClientInformPacket(hudOff, 7, 1000), oilNotice("noOil", ChatFormatting.RED),
                    oilNotice("detected", ChatFormatting.GOLD), oilNotice("bullseye", ChatFormatting.DARK_GREEN)),
                    notices, "one reply per scan, direct beats nearby and oil sand does not count");
        } finally {
            level.setBlockAndUpdate(direct, previousDirect);
            level.setBlockAndUpdate(nearby, previousNearby);
        }
        helper.succeed();
    }

    private static ClientInformPacket oilNotice(String result, ChatFormatting color) {
        return new ClientInformPacket(Component.translatable("item.hbm_ntm_rebirth.oil_detector." + result)
                .withStyle(color), 8, 1000);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "packetSync")
    public static void rangefinderSendsTimedMeasurement(GameTestHelper helper) {
        ServerPlayer player = packetAuditPlayer(helper);
        List<ClientInformPacket> notices = captureNotices(player);
        BlockPos origin = helper.absolutePos(new BlockPos(8, 6, 8));
        player.moveTo(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D, 0, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RANGEFINDER.get()));
        BlockPos target = origin.above().south(4);
        var level = helper.getLevel();
        var previous = level.getBlockState(target);
        try {
            level.setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
            new ServerboundUseItemPacket(InteractionHand.MAIN_HAND, 1).handle(player.connection);
            assertEquals(List.of(new ClientInformPacket(Component.literal("3.5m"), 8, 5000)),
                    notices, "rangefinder measurement on the shared player notice channel");
        } finally {
            level.setBlockAndUpdate(target, previous);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "packetSync")
    public static void passiveScannersKeepSeparateNoticeRows(GameTestHelper helper) {
        ServerPlayer player = packetAuditPlayer(helper);
        List<ClientInformPacket> notices = captureNotices(player);
        HbmPlayerProperties.setHudEnabled(player, false);
        player.getInventory().setItem(9, new ItemStack(ModItems.POLLUTION_DETECTOR.get()));
        player.getInventory().setItem(10, new ItemStack(ModItems.ORE_DENSITY_SCANNER.get()));
        // Both scanners update on multiples of ten. Use the normal inventory path off the hotbar.
        helper.runAfterDelay(10L - helper.getLevel().getGameTime() % 10L, () -> {
            player.getInventory().tick();
            assertEquals(List.of(100, 101, 102, 777, 778, 779, 780, 781, 782, 783),
                    notices.stream().map(ClientInformPacket::id).toList(), "pollution, ore types and bore requirement");
            for (var notice : notices) {
                assertEquals(4000, notice.millis(), "scanner row duration");
            }
            helper.succeed();
        });
    }

    // Inspect the addressed player's actual SimpleChannel output, including the wire discriminator.
    private static List<ClientInformPacket> captureNotices(ServerPlayer player) {
        var notices = new ArrayList<ClientInformPacket>();
        int id = ModMessages.packetRegistration(ClientInformPacket.class).orElseThrow().id();
        Connection connection = new Connection(PacketFlow.SERVERBOUND) {
            @Override
            public void send(Packet<?> packet) {
                if (!(packet instanceof ClientboundCustomPayloadPacket payload)
                        || !payload.getIdentifier().equals(ModMessages.channelName())) {
                    return;
                }
                FriendlyByteBuf buffer = payload.getData();
                try {
                    if (buffer.readVarInt() == id) {
                        notices.add(ClientInformPacket.decode(buffer));
                        assertEquals(0, buffer.readableBytes(), "trailing player notice bytes");
                    }
                } finally {
                    buffer.release();
                }
            }
        };
        player.connection = new ServerGamePacketListenerImpl(player.serverLevel().getServer(), connection, player);
        return notices;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void gasTurbineEmptyStartSpamDoesNotAdvanceRotor(GameTestHelper helper) {
        TurbineGasBlockEntity turbine = gasTurbine(helper);
        for (int tick = 0; tick < 1_000; tick++) {
            turbine.handleLegacyButton(null, -1, TurbineGasBlockEntity.CONTROL_STATE);
            ROR.run(turbine, "setstate!1");
            tickGasTurbine(helper, turbine);
            assertEquals(0, turbine.getState(), "empty turbine stays offline");
            assertEquals(0, turbine.getCounter(), "empty start does not advance timer");
            assertEquals(0, turbine.getRpm(), "empty start does not advance rotor");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void gasTurbineRepeatedStartAndStopKeepsLegacyCycle(GameTestHelper helper) {
        TurbineGasBlockEntity turbine = gasTurbine(helper);
        turbine.getFuelTank().setFill(100_000);
        turbine.getLubricantTank().setFill(16_000);
        for (int cycle = 0; cycle < 3; cycle++) {
            for (int tick = 1; tick <= 580; tick++) {
                turbine.handleLegacyButton(null, -1, TurbineGasBlockEntity.CONTROL_STATE);
                ROR.run(turbine, "setstate!1");
                tickGasTurbine(helper, turbine);
                assertEquals(tick == 580 ? 1 : -1, turbine.getState(), "580 tick startup");
                if (turbine.getRpm() < 0 || turbine.getRpm() > 100) {
                    throw new AssertionError("startup gauge exceeded the legacy 0-100 range");
                }
            }
            assertEquals(10, turbine.getRpm(), "startup reaches idle RPM");
            assertEquals(300, turbine.getTemperature(), "startup reaches idle heat");
            ROR.run(turbine, "setstate!0");
            for (int tick = 0; tick < 225; tick++) {
                turbine.handleLegacyButton(null, -1, TurbineGasBlockEntity.CONTROL_STATE);
                ROR.run(turbine, "setstate!1");
                tickGasTurbine(helper, turbine);
                assertEquals(0, turbine.getState(), "restart waits for shutdown to finish");
            }
            assertEquals(0, turbine.getCounter(), "shutdown finishes after 225 ticks");
            assertEquals(0, turbine.getRpm(), "shutdown stops rotor");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void gasTurbineAbortedStartupAlwaysFinishesShutdown(GameTestHelper helper) {
        TurbineGasBlockEntity turbine = gasTurbine(helper);
        for (int abortAt : new int[] {5, 20, 51, 579}) {
            turbine.getFuelTank().setFill(100_000);
            turbine.getLubricantTank().setFill(16_000);
            ROR.run(turbine, "setstate!1");
            for (int tick = 0; tick < abortAt; tick++) {
                tickGasTurbine(helper, turbine);
            }
            turbine.getLubricantTank().setFill(0);
            tickGasTurbine(helper, turbine);
            assertEquals(0, turbine.getState(), "missing lube immediately aborts startup");
            for (int tick = 0; tick < 325; tick++) {
                ROR.run(turbine, "setstate!1");
                tickGasTurbine(helper, turbine);
                assertEquals(0, turbine.getState(), "aborted startup cannot restart without lube");
                if (turbine.getRpm() < 0 || turbine.getRpm() > 100) {
                    throw new AssertionError("aborted startup escaped the gauge range");
                }
            }
            assertEquals(0, turbine.getCounter(), "aborted startup completes cooldown");
            assertEquals(0, turbine.getRpm(), "aborted startup stops rotor");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void gasTurbineMissingSuppliesCannotGenerateAndColdHeatCannotConsumeSteam(GameTestHelper helper) {
        TurbineGasBlockEntity turbine = gasTurbine(helper);
        CompoundTag online = turbine.saveWithoutMetadata();
        online.putInt("state", 1);
        online.putInt("rpm", 100);
        online.putInt("temperature", 800);
        online.putInt("slidPos", 60);
        online.putInt("instPwr", 5_000);
        for (boolean missingFuel : new boolean[] {true, false}) {
            turbine.load(online);
            turbine.getFuelTank().setFill(missingFuel ? 0 : 100_000);
            turbine.getLubricantTank().setFill(missingFuel ? 16_000 : 0);
            turbine.getWaterTank().setFill(1_000);
            turbine.getSteamTank().setFill(0);
            tickGasTurbine(helper, turbine);
            assertEquals(0, turbine.getState(), "missing supplies stop online turbine");
            assertEquals(0, turbine.getInstantPowerOutput(), "missing supplies cannot generate power");
            assertEquals(0L, turbine.getPower(), "missing supplies cannot charge buffer");
            assertEquals(1_000, turbine.getWaterTank().getFill(), "offline turbine cannot boil water");
            assertEquals(0, turbine.getSteamTank().getFill(), "offline turbine cannot generate steam");
        }
        online.putInt("rpm", 0);
        online.putInt("temperature", 20);
        online.putInt("slidPos", 0);
        online.putInt("instPwr", 0);
        turbine.load(online);
        turbine.getFuelTank().setFill(100_000);
        turbine.getLubricantTank().setFill(16_000);
        turbine.getWaterTank().setFill(1_000);
        turbine.getSteamTank().setFill(10_000);
        tickGasTurbine(helper, turbine);
        assertEquals(0, turbine.getInstantPowerOutput(), "below idle cannot generate negative power");
        assertEquals(1_000, turbine.getWaterTank().getFill(), "cold heat cannot create water");
        assertEquals(10_000, turbine.getSteamTank().getFill(), "cold heat cannot destroy steam");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void gasTurbineReloadAndRorUseBoundedState(GameTestHelper helper) {
        TurbineGasBlockEntity turbine = gasTurbine(helper);
        CompoundTag online = turbine.saveWithoutMetadata();
        online.putInt("state", 1);
        online.putInt("rpm", Integer.MAX_VALUE);
        online.putInt("temperature", Integer.MAX_VALUE);
        online.putInt("slidPos", Integer.MAX_VALUE);
        online.putInt("counter", 42069);
        turbine.load(online);
        assertEquals(100, turbine.getRpm(), "reload repairs runaway RPM");
        assertEquals(800, turbine.getTemperature(), "reload repairs runaway heat");
        assertEquals(60, turbine.getSliderPos(), "reload bounds throttle slider");
        ROR.run(turbine, "setauto!1");
        assertEquals("1", ((RORValueProvider) turbine).provideRORValue("VAL:automode"), "RoR value interface");
        ROR.run(turbine, "setthrottle!50");
        assertEquals(30, turbine.getSliderPos(), "normalized RoR command reaches throttle");
        ROR.run(turbine, "setstate!invalid");
        assertEquals(1, turbine.getState(), "malformed RoR input cannot stop turbine");
        ROR.run(turbine, "setstate!0");
        turbine.getFuelTank().setFill(100_000);
        turbine.getLubricantTank().setFill(16_000);
        for (int tick = 0; tick < 315; tick++) {
            ROR.run(turbine, "setstate!1");
            tickGasTurbine(helper, turbine);
            assertEquals(0, turbine.getState(), "remote restart cannot reuse shutdown counter");
        }
        assertEquals(0, turbine.getCounter(), "full-speed shutdown finishes after 90 + 225 ticks");
        assertEquals(0, turbine.getRpm(), "full-speed shutdown stops rotor");
        helper.succeed();
    }

    private static TurbineGasBlockEntity gasTurbine(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlock(pos, ModBlocks.MACHINE_TURBINEGAS.get().defaultBlockState(), 3);
        return (TurbineGasBlockEntity) helper.getLevel().getBlockEntity(pos);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void gasTurbineRatedFuelsKeepPowerConsumptionAndSteamRatio(GameTestHelper helper) {
        TurbineGasBlockEntity turbine = gasTurbine(helper);
        CompoundTag online = turbine.saveWithoutMetadata();
        online.putInt("state", 1);
        online.putInt("rpm", 100);
        online.putInt("temperature", 800);
        online.putInt("slidPos", 60);
        for (FluidType fuel : new FluidType[] {HbmFluids.GAS, HbmFluids.SYNGAS,
                HbmFluids.OXYHYDROGEN, HbmFluids.REFORMGAS}) {
            double maxConsumption = TurbineGasBlockEntity.maxFuelConsumption(fuel);
            long energyPerMb = fuel.getTrait(CombustibleFluidTrait.class).getCombustionEnergyPerBucket() / 1_000L;
            int ratedPower = (int) (maxConsumption * energyPerMb);
            online.putInt("instPwr", ratedPower);
            turbine.load(online);
            turbine.getFuelTank().setTankType(fuel);
            turbine.getFuelTank().setFill(100_000);
            turbine.getLubricantTank().setFill(16_000);
            turbine.getWaterTank().setFill(1_000);
            turbine.getSteamTank().setFill(0);
            for (int tick = 0; tick < 2; tick++) {
                tickGasTurbine(helper, turbine);
                assertEquals(ratedPower, turbine.getInstantPowerOutput(), "rated fuel output stays source-backed");
                assertEquals(100, turbine.getRpm(), "full throttle holds rated RPM");
            }
            assertEquals((long) ratedPower * 2, turbine.getPower(), "two rated generation ticks");
            assertEquals(100_000 - (int) Math.floor(maxConsumption * 1.05D * 2),
                    turbine.getFuelTank().getFill(), "idle plus full-throttle fuel consumption");
            assertEquals((1_000 - turbine.getWaterTank().getFill()) * 10,
                    turbine.getSteamTank().getFill(), "water to hot-steam ratio remains 1:10");
            if (turbine.getSteamTank().getFill() <= 0) {
                throw new AssertionError("rated hot turbine must generate steam for " + fuel);
            }
        }
        helper.succeed();
    }

    private static void tickGasTurbine(GameTestHelper helper, TurbineGasBlockEntity turbine) {
        TurbineGasBlockEntity.serverTick(helper.getLevel(), turbine.getBlockPos(), turbine.getBlockState(), turbine);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void rttyLevelClearRemovesQueuedAndBroadcastSignals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String channel = "gametest_runtime_lifecycle";
        RTTYSystem.clear(level);
        RTTYSystem.broadcast(level, channel, "broadcast");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        RTTYSystem.broadcast(level, channel, "queued");
        RTTYSystem.Diagnostics beforeCleanup = RTTYSystem.diagnostics(level);
        if (beforeCleanup.levelQueuedMessages() != 1 || beforeCleanup.levelBroadcastChannels() == 0) {
            throw new AssertionError("RTTY queued and broadcast signals must be visible before level cleanup: "
                    + beforeCleanup.summary());
        }
        RTTYSystem.clear(level);
        RTTYSystem.Diagnostics diagnostics = RTTYSystem.diagnostics(level);
        if (diagnostics.levelQueuedMessages() != 0 || diagnostics.levelBroadcastChannels() != 0) {
            throw new AssertionError("RTTY level cleanup must remove all transient channels: " + diagnostics.summary());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void rttyStateTruncatesEveryPersistedAndWireStringIngress(GameTestHelper helper) {
        String expectedMapping = "0123456789abcdef0123456789abcdef";
        String overlong = expectedMapping + "!";
        String expected = "0123456789abcde";
        RTTYDeviceState state = new RTTYDeviceState();
        state.setChannel(overlong);
        state.setMapping(3, overlong);
        assertEquals(expected, state.channel(), "setter truncates channel");
        assertEquals(expectedMapping, state.mapping(3), "setter truncates mapping");

        CompoundTag saved = new CompoundTag();
        saved.putString("c", overlong);
        saved.putString("m3", overlong);
        state.load(saved);
        assertEquals(expected, state.channel(), "NBT load truncates channel");
        assertEquals(expectedMapping, state.mapping(3), "NBT load truncates mapping");

        CompoundTag control = new CompoundTag();
        control.putString("c", overlong);
        control.putString("m3", overlong);
        state.applyControl(control);
        assertEquals(expected, state.channel(), "control tag truncates channel");
        assertEquals(expectedMapping, state.mapping(3), "control tag truncates mapping");

        FriendlyByteBuf wire = new FriendlyByteBuf(Unpooled.buffer());
        wire.writeBoolean(false);
        wire.writeBoolean(false);
        BufferUtil.writeString(wire, overlong);
        for (int index = 0; index < 16; index++) {
            BufferUtil.writeString(wire, index == 3 ? overlong : "");
        }
        state.readLegacyWire(wire);
        assertEquals(expected, state.channel(), "legacy wire truncates channel");
        assertEquals(expectedMapping, state.mapping(3), "legacy wire truncates mapping");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void mk3LevelClearRemovesFleijaAntiTeleportMarkers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos marker = helper.absolutePos(new BlockPos(6, 4, 6));
        NukeExplosionMk3Entity.clearAntiTeleportEntries(level);
        NukeExplosionMk3Entity.registerAntiTeleportEntry(level, marker.getX(), marker.getY(), marker.getZ(), 20);
        if (!NukeExplosionMk3Entity.hasAntiTeleportOverlap(level, marker.getX(), marker.getY(), marker.getZ())) {
            throw new AssertionError("F.L.E.I.J.A. anti-teleport marker must exist before level cleanup");
        }
        NukeExplosionMk3Entity.clearAntiTeleportEntries(level);
        if (NukeExplosionMk3Entity.hasAntiTeleportOverlap(level, marker.getX(), marker.getY(), marker.getZ())) {
            throw new AssertionError("F.L.E.I.J.A. anti-teleport marker survived level cleanup");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle", timeoutTicks = 40)
    public static void mk3ExpiredFleijaAntiTeleportMarkersArePruned(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos marker = helper.absolutePos(new BlockPos(7, 4, 7));
        NukeExplosionMk3Entity.clearAntiTeleportEntries(level);
        NukeExplosionMk3Entity.registerAntiTeleportEntry(level, marker.getX(), marker.getY(), marker.getZ(), 1);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    NukeExplosionMk3Entity.pruneExpiredAntiTeleportEntries(level);
                    if (NukeExplosionMk3Entity.hasAntiTeleportOverlap(level, marker.getX(), marker.getY(), marker.getZ())) {
                        throw new AssertionError("expired F.L.E.I.J.A. anti-teleport marker survived pruning");
                    }
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "runtimeLifecycle")
    public static void chunkMigrationMarkerPreservesNativeSectionLists(GameTestHelper helper) {
        CompoundTag paletteEntry = new CompoundTag();
        paletteEntry.putString("Name", "minecraft:stone");
        ListTag palette = new ListTag();
        palette.add(paletteEntry);

        CompoundTag blockStates = new CompoundTag();
        blockStates.put("palette", palette);
        CompoundTag section = new CompoundTag();
        section.putByte("Y", (byte) 4);
        section.put("block_states", blockStates);
        ListTag sections = new ListTag();
        sections.add(section);
        CompoundTag chunkData = new CompoundTag();
        chunkData.put("sections", sections);
        int build = BlockMigrationHelper.buildNumber();
        var fresh = BlockMigrationHelper.load(null, chunkData);
        check(fresh.isFreshChunk() && fresh.currentBuild() == build, "unmarked chunk uses the process build");
        chunkData.putString(BlockMigrationHelper.NBT_KEY_BUILD_NUMBER, "wrong-type-marker");

        BlockMigrationHelper.MigrationMarker marker = BlockMigrationHelper.inspectTag(chunkData);
        if (!marker.hasLegacyMarker() || marker.previousBuild() != 0) {
            throw new AssertionError("wrong-type migration marker did not preserve legacy numeric-read semantics");
        }
        assertNativeChunkNbtUnchanged(chunkData, sections, section, blockStates, palette,
                "reading the migration marker");
        BlockMigrationHelper.save(chunkData);
        assertNativeChunkNbtUnchanged(chunkData, sections, section, blockStates, palette,
                "writing the migration marker");
        assertEquals(build, chunkData.getInt(BlockMigrationHelper.NBT_KEY_BUILD_NUMBER), "chunk migration build marker");
        var saved = BlockMigrationHelper.load(null, chunkData);
        check(saved.hadLegacyMarker() && !saved.migrated() && saved.previousBuild() == build
                && saved.currentBuild() == build && (build == -1
                ? "current_build_unknown".equals(saved.detail()) : saved.upToDate()), "saved build marker round trip");
        assertNativeChunkNbtUnchanged(chunkData, sections, section, blockStates, palette, "loading a saved chunk");
        helper.succeed();
    }

    private static void assertNativeChunkNbtUnchanged(CompoundTag chunkData, ListTag sections,
                                                       CompoundTag section, CompoundTag blockStates,
                                                       ListTag palette, String operation) {
        if (chunkData.get("sections") != sections || sections.get(0) != section
                || section.get("block_states") != blockStates || blockStates.get("palette") != palette) {
            throw new AssertionError(operation + " replaced native chunk NBT objects");
        }
        if (sections.getClass() != ListTag.class || palette.getClass() != ListTag.class) {
            throw new AssertionError(operation + " replaced native ListTag implementations");
        }
        if (chunkData.getList("sections", Tag.TAG_COMPOUND).getCompound(0).getByte("Y") != 4) {
            throw new AssertionError(operation + " changed typed section reads");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }
}
