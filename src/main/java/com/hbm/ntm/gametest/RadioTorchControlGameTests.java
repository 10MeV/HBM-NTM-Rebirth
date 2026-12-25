package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.*;
import com.hbm.ntm.block.RadioTorchBlock;
import com.hbm.ntm.blockentity.*;
import com.hbm.ntm.config.ServerConfig;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Current 1.7.10 radio contracts, including restart and burst boundaries. */
@PrefixGameTestTemplate(false)
public final class RadioTorchControlGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void channelDirectoryTracksAssignmentsAndRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        var support = helper.absolutePos(new BlockPos(3, 3, 3));
        var input = support.above();
        var output = support.east();
        level.setBlockAndUpdate(support, ModBlocks.MACHINE_BATTERY.get().defaultBlockState());
        level.setBlockAndUpdate(input, ModBlocks.RADIO_TORCH_READER.get().defaultBlockState()
                .setValue(RadioTorchBlock.FACING, Direction.UP));
        level.setBlockAndUpdate(output, ModBlocks.RADIO_TORCH_CONTROLLER.get().defaultBlockState()
                .setValue(RadioTorchBlock.FACING, Direction.EAST));
        var reader = (RadioTorchReaderBlockEntity) level.getBlockEntity(input);
        var controller = (RadioTorchControllerBlockEntity) level.getBlockEntity(output);
        reader.readerState().setSlot(0, "主电池读数", "fillpercent");
        reader.readerState().setPolling(true);
        controller.controllerState().setChannel("主电池指令");
        helper.runAfterDelay(2, () -> {
            var tag = new CompoundTag();
            tag.put(RadioChannelDirectory.KEY, RadioChannelDirectory.snapshot(level));
            var ports = RadioChannelDirectory.read(tag);
            require(ports.stream().anyMatch(p -> !p.output() && p.channel().equals("主电池读数") && p.polling()
                    && p.field().equals("fillpercent")), "configured reader appears");
            require(ports.stream().anyMatch(p -> p.output() && p.channel().equals("主电池指令")
                    && p.field().startsWith("setmode!")), "controller advertises real actions");
            reader.readerState().setSlot(0, "新电量", "fill");
            level.removeBlock(output, false);
            tag.put(RadioChannelDirectory.KEY, RadioChannelDirectory.snapshot(level));
            var later = RadioChannelDirectory.read(tag);
            require(later.stream().anyMatch(p -> p.channel().equals("新电量"))
                    && later.stream().noneMatch(p -> p.channel().startsWith("主电池")), "rename and detach");
            level.removeBlock(support, false);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void localizedReaderGraphAndEngineControl(GameTestHelper helper) {
        var level = helper.getLevel();
        var battery = new MachineBatteryBlockEntity(BlockPos.ZERO, ModBlocks.MACHINE_BATTERY.get().defaultBlockState());
        var engine = new CombustionEngineBlockEntity(BlockPos.ZERO, ModBlocks.MACHINE_COMBUSTION_ENGINE.get().defaultBlockState());
        var reader = new RTTYReaderState();
        reader.setSlot(0, "电池一", "电量百分比");
        require(reader.broadcastSlot(level, battery, 0), "Chinese field resolves");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        var graph = new AutocalGraph(java.util.List.of(
                AutocalGraph.Kind.READ.create(0, 0).parameters(0, "电池一", "").edge(false, 1),
                AutocalGraph.Kind.TEST.create(100, 0).parameters(2, "30", "").edge(false, 2).edge(true, 3),
                AutocalGraph.Kind.OUTPUT.create(200, 0).parameters(0, "柴油机", "setstate!1"),
                AutocalGraph.Kind.OUTPUT.create(200, 45).parameters(0, "柴油机", "setstate!0")));
        var tag = new CompoundTag();
        tag.put(AutocalGraph.KEY, graph.save());
        var machine = new RTTYAutocalState();
        require(machine.applyControl(tag), "program accepted");
        machine.setOn(true);
        machine.tick(level);
        RTTYSystem.updateBroadcastQueue(level.getServer());
        var control = new RTTYControllerState();
        control.runFromChannel(engine, RTTYSystem.listen(level, "柴油机"), level.getGameTime());
        require(engine.isOn(), "actual engine received graph command");
        RORRemoteBridge.runCommand(engine, "设置油门！18");
        RORRemoteBridge.runCommand(engine, "开关!关");
        require(!engine.isOn() && engine.getThrottle() == 18, "localized commands");
        require("setmode!1:2".equals(RORChinese.command("设置模式！1：2")), "full width delimiters");
        require("write!温度：高".equals(RORChinese.command("写入！温度：高")), "literal punctuation unchanged");
        require("set17!中文".equals(RORChinese.command("设置行17！中文")), "numbered terminal");
        require("setrecipe!ass.AtomicClock".equals(RORChinese.command("设置配方!ass.AtomicClock")), "case preserved");
        machine.uploadScript("时钟 15\n跳转 入口\n关机\n标签 入口\n赋值 42\n发送 测试频道\n等待");
        machine.setOn(true);
        machine.tick(level);
        RTTYSystem.updateBroadcastQueue(level.getServer());
        require("42".equals(RTTYSystem.listen(level, "测试频道").signalString()), "Chinese script and jump label");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void factoryFieldsMatchDisplayedOneBasedModuleNumbers(GameTestHelper helper) {
        RORValueProvider[] factories = {
                new AssemblyFactoryBlockEntity(BlockPos.ZERO, ModBlocks.MACHINE_ASSEMBLY_FACTORY.get().defaultBlockState()),
                new ChemicalFactoryBlockEntity(BlockPos.ZERO, ModBlocks.MACHINE_CHEMICAL_FACTORY.get().defaultBlockState())
        };
        for (var factory : factories) {
            for (int i = 1; i <= 4; i++) {
                require("0".equals(RORRemoteBridge.readValue(factory, "进度" + i)), "progress " + i);
                require("0".equals(RORRemoteBridge.readValue(factory, "工作中" + i)), "active " + i);
                require(RORRemoteBridge.readValue(factory, "配方" + i) != null, "recipe " + i);
            }
        }
        helper.succeed();
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(RadioTorchControlGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void controllerFreshnessBurstReloadAndChannelChange(GameTestHelper helper) {
        int[] calls = {0};
        RORInteractive endpoint = new RORInteractive() {
            @Override public String[] getFunctionInfo() { return new String[0]; }
            @Override public String runRORFunction(String name, String[] params) {
                require("FUN:enable".equals(name) && params.length == 0, "command protocol");
                calls[0]++;
                return null;
            }
        };
        RTTYControllerState state = new RTTYControllerState();
        state.setPolling(false);
        state.setChannel("burst_a");
        require(!state.runFromChannel(endpoint, signal(7, "enable"), 10).ran(), "stale input never runs");
        require(!state.runFromChannel(endpoint, signal(-1, "enable"), 0).ran(), "sentinel never runs");
        require(state.runFromChannel(endpoint, signal(10, "enable"), 10).ran(), "new burst runs");
        require(!state.runFromChannel(endpoint, signal(11, "enable"), 11).ran(), "continuous same text runs once");
        CompoundTag saved = new CompoundTag();
        state.save(saved);
        require(saved.getBoolean("r"), "receiving burst is persisted");
        RTTYControllerState restored = new RTTYControllerState();
        restored.load(saved);
        restored.runFromChannel(endpoint, null, 12);
        require(restored.receiving(), "first empty queue tick preserves burst");
        require(!restored.runFromChannel(endpoint, signal(13, "enable"), 13).ran(), "reload does not duplicate burst");
        restored.runFromChannel(endpoint, signal(13, "enable"), 15);
        require(!restored.receiving(), "stale queue ends burst");
        require(restored.runFromChannel(endpoint, signal(16, "enable"), 16).ran(), "same text after interruption runs");
        CompoundTag changed = new CompoundTag();
        changed.putString("c", "burst_b");
        restored.applyControl(changed);
        require(restored.previous().isEmpty() && !restored.receiving(), "channel change clears burst");
        require(restored.runFromChannel(endpoint, signal(16, "enable"), 16).ran(), "same text on new channel runs");
        restored.setPolling(true);
        require(restored.runFromChannel(endpoint, signal(16, "enable"), 17).ran(), "polling accepts previous tick");
        require(!restored.runFromChannel(endpoint, signal(16, "enable"), 18).ran(), "polling rejects expired command");
        require(calls[0] == 4, "only four authorized command invocations");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void readerInitialReloadAndChangedConfigurationForceBroadcast(GameTestHelper helper) {
        RTTYReaderState reader = new RTTYReaderState();
        String[] requested = {""};
        String[] supplied = {"41"};
        RORValueProvider provider = new RORValueProvider() {
            @Override public String[] getFunctionInfo() { return new String[0]; }
            @Override public String provideRORValue(String name) { requested[0] = name; return supplied[0]; }
        };
        reader.setSlot(0, "reader_init", "TeMPerature");
        require(reader.broadcastSlot(helper.getLevel(), provider, 0), "initial sample sends");
        require("VAL:temperature".equals(requested[0]), "field names use Locale.US lower case");
        require(!reader.broadcastSlot(helper.getLevel(), provider, 0), "unchanged nonpoll sample stays quiet");
        CompoundTag saved = new CompoundTag();
        reader.save(saved);
        RTTYReaderState restored = new RTTYReaderState();
        restored.load(saved);
        require(restored.broadcastSlot(helper.getLevel(), provider, 0), "reload republishes unchanged sample");
        CompoundTag control = new CompoundTag();
        control.putString("c0", "reader_new");
        restored.applyControl(control);
        require(restored.broadcastSlot(helper.getLevel(), provider, 0), "new channel gets initial sample");
        control = new CompoundTag();
        control.putString("n0", "ABCDEFGHIJKLMNOPQRSTUVWXY");
        restored.applyControl(control);
        require(restored.name(0).length() == 25, "reader supports original 25-character field name");
        supplied[0] = null;
        require(!restored.broadcastSlot(helper.getLevel(), provider, 0), "undefined value does not send");
        supplied[0] = "41";
        require(restored.broadcastSlot(helper.getLevel(), provider, 0), "undefined value preserves pending force update");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void receiverAndLogicPollingMissingAndStaleInputs(GameTestHelper helper) {
        RTTYDeviceState receiver = new RTTYDeviceState();
        receiver.setPolling(true);
        require(receiver.receiveRedstoneSignal(signal(9, "15"), 10).redstoneLevel() == 15, "previous tick remains live");
        require(receiver.receiveRedstoneSignal(signal(8, "15"), 10).redstoneLevel() == 0, "two ticks old resets receiver");
        require(receiver.receiveRedstoneSignal(null, 10).received(), "missing polling input requests reset");
        receiver.setPolling(false);
        require(!receiver.receiveRedstoneSignal(null, 10).received(), "nonpoll receiver latches missing input");
        RTTYLogicState logic = new RTTYLogicState();
        logic.setPolling(true);
        logic.setRule(7, "1", 0); // input < 1
        require(logic.receiveLogicSignal(signal(8, "15"), 10).redstoneLevel() == 7, "stale logic evaluates the undefined input as zero");
        require(logic.receiveLogicSignal(null, 10).redstoneLevel() == 0, "missing channel resets output rather than evaluating zero");
        var level = helper.getLevel();
        BlockPos receiverPos = helper.absolutePos(new BlockPos(1, 2, 1));
        BlockPos logicPos = helper.absolutePos(new BlockPos(3, 2, 1));
        level.setBlockAndUpdate(receiverPos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(logicPos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(receiverPos, ModBlocks.RADIO_TORCH_RECEIVER.get().defaultBlockState());
        level.setBlockAndUpdate(logicPos, ModBlocks.RADIO_TORCH_LOGIC.get().defaultBlockState());
        var receiverTile = (RadioTorchReceiverBlockEntity) level.getBlockEntity(receiverPos);
        receiverTile.radioState().setPolling(true);
        receiverTile.radioState().setLastState(15);
        RadioTorchReceiverBlockEntity.serverTick(level, receiverPos, receiverTile.getBlockState(), receiverTile);
        require(receiverTile.redstoneOutput() == 0, "empty receiver channel clears persisted output");
        var logicTile = (RadioTorchLogicBlockEntity) level.getBlockEntity(logicPos);
        logicTile.logicState().setPolling(true);
        logicTile.logicState().applyLastState(15);
        logicTile.logicState().setChannel("missing_logic");
        RadioTorchLogicBlockEntity.serverTick(level, logicPos, logicTile.getBlockState(), logicTile);
        require(logicTile.redstoneOutput() == 0, "absent runtime channel clears logic output");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void counterChannelAndFilterChangesForceUnchangedCounts(GameTestHelper helper) {
        RTTYCounterState state = new RTTYCounterState();
        state.setChannel(0, "count_a");
        require(state.evaluateCount(0, 0).shouldBroadcast(), "new channel sends even zero");
        require(!state.evaluateCount(0, 0).shouldBroadcast(), "unchanged count stays quiet");
        CompoundTag config = new CompoundTag();
        config.putString("c0", "count_b");
        state.applyControl(config);
        require(state.evaluateCount(0, 0).shouldBroadcast(), "changing channel sends unchanged count");
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, ModBlocks.RADIO_TORCH_COUNTER.get().defaultBlockState());
        var counter = (RadioTorchCounterBlockEntity) level.getBlockEntity(pos);
        counter.counterState().setChannel(0, "count_filter");
        counter.counterState().evaluateCount(0, 0);
        counter.getFilterItems().setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        require(counter.counterState().evaluateCount(0, 0).shouldBroadcast(), "changing filter forces same count");
        counter.nextFilterMode(0);
        require(counter.counterState().evaluateCount(0, 0).shouldBroadcast(), "changing filter mode forces same count");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void radioQueueMergesIntegersAndPingRequiresFreshEnabledListener(GameTestHelper helper) {
        var level = helper.getLevel();
        RTTYSystem.broadcast(level, "queue_integer", "12");
        require(RTTYSystem.listen(level, "queue_integer") == null, "queue is not readable until publication");
        RTTYSystem.broadcast(level, "queue_integer", "-2");
        RTTYSystem.broadcast(level, "queue_float", "2.5");
        RTTYSystem.broadcast(level, "queue_float", "3.5");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        require("10".equals(RTTYSystem.listen(level, "queue_integer").signalString()), "same tick long values sum");
        require("3.5".equals(RTTYSystem.listen(level, "queue_float").signalString()), "nonlong input overwrites");
        boolean old = ServerConfig.rorAllowPing();
        try {
            ServerConfig.ROR_ALLOW_PING.set(true);
            RTTYSystem.broadcast(level, "queue_ping", "PiNg");
            RTTYSystem.updateBroadcastQueue(level.getServer());
            require("PiNg".equals(RTTYSystem.listen(level, "queue_ping").signalString()), "listen returns original ping");
            RTTYSystem.updateBroadcastQueue(level.getServer());
            require("pong".equals(RTTYSystem.listen(level, "queue_ping").signalString()), "listening queues next publication pong");
            ServerConfig.ROR_ALLOW_PING.set(false);
            RTTYSystem.broadcast(level, "queue_noping", "ping");
            RTTYSystem.updateBroadcastQueue(level.getServer());
            RTTYSystem.listen(level, "queue_noping");
            RTTYSystem.updateBroadcastQueue(level.getServer());
            require("ping".equals(RTTYSystem.listen(level, "queue_noping").signalString()), "disabled ping does not reply");
        } finally {
            ServerConfig.ROR_ALLOW_PING.set(old);
        }
        helper.runAfterDelay(3, () -> {
            boolean configured = ServerConfig.rorAllowPing();
            try {
                ServerConfig.ROR_ALLOW_PING.set(true);
                require("ping".equals(RTTYSystem.listen(level, "queue_noping").signalString()), "stale ping remains visible");
                RTTYSystem.updateBroadcastQueue(level.getServer());
                require("ping".equals(RTTYSystem.listen(level, "queue_noping").signalString()), "stale ping never queues pong");
            } finally {
                ServerConfig.ROR_ALLOW_PING.set(configured);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void allSixTorchAttachmentsAndUndiscoverableRorEndpoint(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos support = helper.absolutePos(new BlockPos(3, 3, 3));
        level.setBlockAndUpdate(support, ModBlocks.MACHINE_BATTERY.get().defaultBlockState());
        // Same real machine/interface, with the optional GUI listing hidden.
        var battery = new MachineBatteryBlockEntity(support, level.getBlockState(support)) {
            @Override public String[] getFunctionInfo() { return new String[0]; }
        };
        level.setBlockEntity(battery);
        Block[] blocks = {ModBlocks.RADIO_TORCH_SENDER.get(), ModBlocks.RADIO_TORCH_RECEIVER.get(),
                ModBlocks.RADIO_TORCH_COUNTER.get(), ModBlocks.RADIO_TORCH_LOGIC.get(),
                ModBlocks.RADIO_TORCH_READER.get(), ModBlocks.RADIO_TORCH_CONTROLLER.get()};
        Direction[] directions = Direction.values();
        for (int i = 0; i < blocks.length; i++) {
            BlockPos pos = support.relative(directions[i]);
            var state = blocks[i].defaultBlockState().setValue(RadioTorchBlock.FACING, directions[i]);
            require(state.canSurvive(level, pos), "attachment allowed for " + blocks[i]);
            level.setBlockAndUpdate(pos, state);
            require(((RadioTorchBlockEntity) level.getBlockEntity(pos)).attachedPos().equals(support), "attached face resolves support");
        }
        BlockPos readerPos = support.relative(directions[4]);
        var reader = (RadioTorchReaderBlockEntity) level.getBlockEntity(readerPos);
        reader.readerState().setSlot(0, "hidden_read", "FILL");
        RadioTorchReaderBlockEntity.serverTick(level, readerPos, reader.getBlockState(), reader);
        RTTYSystem.updateBroadcastQueue(level.getServer());
        require("0".equals(RTTYSystem.listen(level, "hidden_read").signalString()), "unlisted value remains readable");
        BlockPos controllerPos = support.relative(directions[5]);
        var controller = (RadioTorchControllerBlockEntity) level.getBlockEntity(controllerPos);
        controller.controllerState().setChannel("hidden_command");
        RTTYSystem.broadcast(level, "hidden_command", "setmode!1");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        RadioTorchControllerBlockEntity.serverTick(level, controllerPos, controller.getBlockState(), controller);
        require(battery.getRedLow() == 1, "unlisted function remains executable");
        level.setBlockAndUpdate(support, Blocks.AIR.defaultBlockState());
        for (Direction direction : directions) {
            require(level.isEmptyBlock(support.relative(direction)), "torch drops when attachment disappears");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void relayCalculationConcatenationCacheAndWire(GameTestHelper helper) {
        var level = helper.getLevel();
        RTTYRelayState relay = new RTTYRelayState();
        relay.setChannel("relay_result");
        relay.setExpression("$relay_a$+2*$relay_b$");
        require(relay.getVariablesFromExpression().equals(java.util.List.of("relay_a", "relay_b")), "extract source channel references");
        require(!relay.broadcast(level), "missing channels do not trigger evaluation");
        RTTYSystem.broadcast(level, "relay_a", "4");
        RTTYSystem.broadcast(level, "relay_b", "5");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        require(relay.broadcast(level) && "14.0".equals(relay.lastState()), "shared calculator evaluates substituted values");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        require("14.0".equals(RTTYSystem.listen(level, "relay_result").signalString()), "relay output uses normal delayed queue");
        require(relay.broadcast(level), "source sticky forceUpdate remains active after publication");
        CompoundTag saved = new CompoundTag();
        relay.save(saved);
        RTTYRelayState restored = new RTTYRelayState();
        restored.load(saved);
        require("4".equals(restored.variable("relay_a")) && "14.0".equals(restored.lastState()), "input caches and result persist");
        require(!restored.broadcast(level), "restored unchanged state does not force initial publication");
        restored.setConcat(true);
        require(restored.concat() && !restored.forceUpdate(), "source true mode assignment does not force update");
        restored.setExpression("setmode!$relay_a$:$unknown$ trailing$unterminated");
        require(restored.broadcast(level), "an existing channel triggers concatenation");
        require("setmode!4:0 trailing".equals(restored.lastState()), "concat substitutes missing variables and drops unmatched tail");
        restored.setConcat(false);
        require(restored.forceUpdate(), "source false mode forces an update");
        restored.setExpression("sqrt($relay_a$)");
        require(restored.broadcast(level) && "2.0".equals(restored.lastState()), "shared calculator functions are available");
        restored.setExpression("$relay_a$+");
        require(restored.broadcast(level) && "0".equals(restored.lastState()), "invalid expression falls back to source zero signal");
        var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            restored.writeLegacyWire(wire);
            RTTYRelayState client = new RTTYRelayState();
            client.readLegacyWire(wire);
            require(client.channel().equals(restored.channel()) && client.expression().equals(restored.expression())
                    && client.lastState().equals(restored.lastState()) && client.concat() == restored.concat()
                    && client.polling() == restored.polling() && wire.readableBytes() == 0, "relay wire order round trips exactly");
        } finally {
            wire.release();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radioControl")
    public static void relayPollingExpiryRealTickAndSupport(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(pos, ModBlocks.RADIO_TORCH_RELAY.get().defaultBlockState());
        var relay = (RadioTorchRelayBlockEntity) level.getBlockEntity(pos);
        CompoundTag configuration = new CompoundTag();
        configuration.putString("c", "relay_live");
        configuration.putString("e", "$relay_input$");
        configuration.putBoolean("p", true);
        require(relay.applyRadioConfiguration(configuration), "relay accepts original control keys");
        RTTYSystem.broadcast(level, "relay_input", "7");
        RTTYSystem.updateBroadcastQueue(level.getServer());
        RadioTorchRelayBlockEntity.serverTick(level, pos, relay.getBlockState(), relay);
        require("7.0".equals(relay.relayState().lastState()), "real block entity tick calculates fresh signal");
        require(relay.getUpdateTag().contains("l") && !relay.getUpdateTag().contains("v"), "chunk snapshot omits server-only input cache");
        require(ModBlocks.RADIO_TORCH_RELAY.get().asItem() instanceof com.hbm.ntm.item.RadioTorchBlockItem, "relay uses shared visible item renderer");
        helper.runAfterDelay(3, () -> {
            RadioTorchRelayBlockEntity.serverTick(level, pos, relay.getBlockState(), relay);
            require("0.0".equals(relay.relayState().lastState()), "polling treats expired existing channel as numeric zero");
            relay.relayState().setExpression("$relay_absent$");
            require(!relay.relayState().broadcast(level), "absent channel never fabricates a new broadcast");
            for (Direction direction : Direction.values()) {
                var state = ModBlocks.RADIO_TORCH_RELAY.get().defaultBlockState().setValue(RadioTorchBlock.FACING, direction);
                require(state.canSurvive(level, pos.below().relative(direction)), "relay supports every sturdy face");
            }
            level.setBlockAndUpdate(pos.below(), Blocks.AIR.defaultBlockState());
            require(level.isEmptyBlock(pos), "relay drops after support removal");
            helper.succeed();
        });
    }

    private static RTTYSystem.RTTYChannel signal(long time, String text) {
        return new RTTYSystem.RTTYChannel(time, text);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private RadioTorchControlGameTests() { }
}
