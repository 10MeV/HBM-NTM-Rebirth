package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph;
import com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Kind;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import java.util.List;
import com.hbm.ntm.api.redstoneoverradio.RTTYAutocalState;
import com.hbm.ntm.api.redstoneoverradio.RTTYMses1Parser;
import com.hbm.ntm.api.redstoneoverradio.RTTYScriptParser.ParseContext;
import com.hbm.ntm.api.redstoneoverradio.RTTYScriptParser.StatementReturn;
import com.hbm.ntm.blockentity.RadioAutocalBlockEntity;
import com.hbm.ntm.registry.ModBlocks;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class AutocalGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void msesErrorsKeepSourceCategoriesAndBuffer(GameTestHelper helper) {
        var parser = new RTTYMses1Parser();
        var ctx = new ParseContext(helper.getLevel(), 256, 1);
        result(parser, ctx, "clockspeed ", StatementReturn.PARAMETER_MISSING);
        result(parser, ctx, "clockspeed 0", StatementReturn.PARAMETER_OOB);
        result(parser, ctx, "clockspeed abc", StatementReturn.PARAMETER_PARSE_ERROR);
        result(parser, ctx, "jmp absent", StatementReturn.NO_DESTINATION);
        result(parser, ctx, "save value", StatementReturn.BUFFER_EMPTY);
        result(parser, ctx, "eval", StatementReturn.BUFFER_EMPTY);
        result(parser, ctx, "push", StatementReturn.BUFFER_EMPTY);
        result(parser, ctx, "splitcount", StatementReturn.BUFFER_EMPTY);
        result(parser, ctx, "pop", StatementReturn.UNDEFINED);
        result(parser, ctx, "first -1", StatementReturn.PARAMETER_PARSE_ERROR);
        result(parser, ctx, "buffer retained", StatementReturn.OK);
        result(parser, ctx, "eval sqrt(", StatementReturn.ARITHMETIC_EXCEPTION);
        check("retained".equals(ctx.buffer()), "failed arithmetic preserves buffer");
        result(parser, ctx, "split 0", StatementReturn.PARAMETER_OOB);
        result(parser, ctx, "split 2", StatementReturn.PARAMETER_OOB);
        result(parser, ctx, "split bad", StatementReturn.PARAMETER_PARSE_ERROR);
        result(parser, ctx, "push first", StatementReturn.OK);
        result(parser, ctx, "push second", StatementReturn.STACK_EXCEEDED);
        result(parser, ctx, "not-a-command", StatementReturn.UNRECOGNIZED_COMMAND);
        result(parser, ctx, "endtick", StatementReturn.END_TICK);
        result(parser, ctx, "shutdown", StatementReturn.SHUTDOWN);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void msesArithmeticSubstitutionAndExtendedStrings(GameTestHelper helper) {
        var parser = new RTTYMses1Parser();
        var ctx = new ParseContext(helper.getLevel());
        String[][] expressions = {{"2+3*4", "14.0"}, {"2^3^2", "512.0"},
                {"sqrt(81)+floor(2.9)", "11.0"}, {"5!", "120.0"},
                {"7%3", "1.0"}, {"sin(pi/2)", "1.0"}, {"$missing$+2", "2.0"}};
        for (String[] expression : expressions) {
            result(parser, ctx, "eval " + expression[0], StatementReturn.OK);
            check(expression[1].equals(ctx.buffer()), "source calculator: " + expression[0]);
        }
        result(parser, ctx, "evalr 2.6", StatementReturn.OK);
        check("3".equals(ctx.buffer()), "evalr integer spelling");
        result(parser, ctx, "save X", StatementReturn.OK);
        result(parser, ctx, "concat $X$-$missing$-$buffer$", StatementReturn.OK);
        check("3--3".equals(ctx.buffer()), "source text substitution");
        result(parser, ctx, "buffer a;b;c;", StatementReturn.OK);
        result(parser, ctx, "push", StatementReturn.OK);
        result(parser, ctx, "splitcount", StatementReturn.OK);
        check("3".equals(ctx.buffer()), "trailing empty split fragments discarded");
        result(parser, ctx, "pop", StatementReturn.OK);
        result(parser, ctx, "split 2", StatementReturn.OK);
        check("b".equals(ctx.buffer()), "one based split");
        result(parser, ctx, "first 10", StatementReturn.OK);
        result(parser, ctx, "last 0", StatementReturn.OK);
        check(ctx.buffer().isEmpty(), "zero length substring");
        parser.generateJumpPoints(ctx, "dest Mixed", 9);
        result(parser, ctx, "JMP Mixed", StatementReturn.OK);
        check(ctx.current() == 9, "command case ignored and label case retained");
        result(parser, ctx, "jmp mixed", StatementReturn.NO_DESTINATION);
        check("a".equals(parser.substitute(ctx, "a$unterminated", false)), "source drops open substitution");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void ignoredErrorsExposeLastErrorAndNormalErrorsStop(GameTestHelper helper) {
        var state = new RTTYAutocalState();
        state.uploadScript("buffer unchanged\njmp absent\nload last_error\nendtick");
        state.setIgnoreError(true);
        state.setOn(true);
        state.context().setClockSpeed(10);
        state.tick(helper.getLevel());
        check(state.isOn(), "ignore error keeps execution running");
        check("no_destination".equals(state.context().buffer()), "last_error can be loaded by script");
        check("no_destination".equals(state.context().variables().getString("last_error")), "last_error is sticky after success");
        state.setIgnoreError(false);
        state.uploadScript("eval sqrt(");
        state.setOn(true);
        state.tick(helper.getLevel());
        check(!state.isOn(), "arithmetic error stops execution");
        check(state.context().current() == 0 && state.context().buffer().isEmpty(), "stop resets execution");
        check(Arrays.asList(state.historyCopy()).contains("autocal.error.arithmetic_exception"), "precise history reason");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void timingSkipBrakeEndtickAndRebootFollowSource(GameTestHelper helper) {
        var state = new RTTYAutocalState();
        state.uploadScript("# skipped\nclockspeed 3\nbuffer one\nendtick\nbuffer two\nshutdown");
        state.setOn(true);
        state.tick(helper.getLevel());
        check(state.context().current() == 4 && "one".equals(state.context().buffer()), "skip consumes no clock and endtick yields");
        state.tick(helper.getLevel());
        check(!state.isOn(), "shutdown ends program");
        state.setAutoReboot(true);
        state.tick(helper.getLevel());
        check(state.isOn() && state.context().current() == 4, "auto reboot begins on later tick");
        state.setAutoReboot(false);
        state.uploadScript(("# skipped\n").repeat(101) + "buffer after");
        state.setOn(true);
        state.tick(helper.getLevel());
        check(state.context().current() == 100 && state.context().buffer().isEmpty(), "emergency brake counts skipped lines");
        state.tick(helper.getLevel());
        check("after".equals(state.context().buffer()), "next tick continues after brake");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void internalRorSuspendsResumesAndGuiResumesWithoutReset(GameTestHelper helper) {
        var machine = new RadioAutocalBlockEntity(BlockPos.ZERO, ModBlocks.RADIO_AUTOCAL.get().defaultBlockState());
        var state = machine.autocalState();
        state.uploadScript("buffer first\nbuffer second\nnop");
        check(Arrays.equals(machine.getFunctionInfo(), new String[]{"FUN:enable", "FUN:disable", "FUN:suspend", "FUN:resume"}), "four internal capabilities");
        machine.runRORFunction("FUN:enable", new String[0]);
        state.tick(helper.getLevel());
        machine.runRORFunction("FUN:suspend", new String[0]);
        state.tick(helper.getLevel());
        check(state.isOn() && state.isSuspended() && state.context().current() == 1, "suspend preserves program position");
        check("first".equals(state.context().buffer()), "suspend preserves buffer");
        CompoundTag control = new CompoundTag();
        control.putBoolean("on", true);
        state.applyControl(control);
        check(state.isOn() && !state.isSuspended(), "GUI on action resumes paused program");
        state.tick(helper.getLevel());
        check("second".equals(state.context().buffer()), "resume continues next instruction");
        machine.runRORFunction("FUN:suspend", new String[0]);
        machine.runRORFunction("FUN:resume", new String[0]);
        check(!state.isSuspended(), "ROR resume clears pause");
        machine.runRORFunction("FUN:disable", new String[0]);
        check(!state.isOn() && state.context().current() == 0, "ROR disable resets runtime");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void suspendedRuntimePersistsAndFourthWireFlagRoundTrips(GameTestHelper helper) {
        var state = new RTTYAutocalState();
        state.uploadScript("buffer first\npush\nbuffer second\nnop");
        state.setOn(true);
        state.context().setClockSpeed(3);
        state.tick(helper.getLevel());
        state.suspend("autocal.suspended");
        state.setAutoReboot(true);
        state.setIgnoreError(true);
        var disk = new CompoundTag();
        state.save(disk);
        check(!disk.contains("history"), "history remains transient");
        var gui = new CompoundTag();
        state.saveClient(gui);
        check(gui.contains("script") && gui.contains("history"), "GUI receives script and history");
        check(!gui.contains("variables") && !gui.contains("st0") && !gui.contains("buffer"), "GUI never receives server runtime stack or variables");
        var loaded = new RTTYAutocalState();
        loaded.load(disk);
        loaded.tick(helper.getLevel());
        check(loaded.isOn() && loaded.isSuspended() && loaded.context().current() == 3, "paused save remains paused");
        check("first".equals(loaded.context().peek()) && "second".equals(loaded.context().buffer()), "saved stack and buffer retained");
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            state.writeLegacyWire(buffer);
            check(buffer.readBoolean() && buffer.readBoolean() && buffer.readBoolean() && buffer.readBoolean(), "wire starts with four flags");
            buffer.readerIndex(0);
            var client = new RTTYAutocalState();
            client.readLegacyWire(buffer);
            check(buffer.readableBytes() == 0 && client.isSuspended(), "four flag packet consumed fully");
            check(Arrays.equals(state.historyCopy(), client.historyCopy()), "history survives binary sync");
        } finally {
            buffer.release();
        }
        loaded.stop("stop");
        check("first".equals(loaded.context().peek()), "source shutdown retains stack");
        loaded.setAutoReboot(false);
        loaded.tick(helper.getLevel());
        check(!loaded.isSuspended(), "off tick clears suspended");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void configuredCapacitiesTruncateAndBoundStack(GameTestHelper helper) {
        var ctx = new ParseContext(helper.getLevel(), 3, 2);
        check(!ctx.setBuffer("abcdef") && "abc".equals(ctx.buffer()), "buffer reports truncation");
        check(ctx.push("first") && ctx.push("second") && !ctx.push("third"), "configured stack capacity");
        check("sec".equals(ctx.pop()) && "fir".equals(ctx.peek()), "stack entries obey buffer capacity");
        ctx.setSplitString("|");
        ctx.variables().putString("saved", "value");
        var tag = new CompoundTag();
        ctx.saveRuntime(tag);
        var copy = new ParseContext(helper.getLevel(), 3, 2);
        copy.loadRuntime(tag);
        check(copy.stackSize() == 1 && "fir".equals(copy.peek()), "configured stack save roundtrip");
        copy.turnOff();
        check(copy.buffer().isEmpty() && copy.variables().isEmpty(), "shutdown clears buffer and variables");
        check("|".equals(copy.splitString()) && copy.stackSize() == 1, "shutdown retains splitter and stack");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void radioMappingRetainsThirtyTwoCharactersAcrossSaveAndSync(GameTestHelper helper) {
        var state = new com.hbm.ntm.api.redstoneoverradio.RTTYDeviceState();
        var config = new CompoundTag();
        String command = "01234567890123456789012345678901";
        config.putString("m15", command + "!");
        config.putString("c", command);
        config.putBoolean("m", true);
        state.applyControl(config);
        var disk = new CompoundTag();
        state.save(disk);
        state.load(disk);
        var data = new FriendlyByteBuf(Unpooled.buffer());
        try {
            state.writeLegacyWire(data);
            state.clearMapping();
            state.readLegacyWire(data);
            helper.assertTrue(state.channel().length() == 15 && command.equals(state.evaluateBroadcastInput(15).signal()),
                    "32-character remap survives client control, disk and wire independently of channel length");
        } finally {
            data.release();
        }
        helper.succeed();
    }

    private static CompoundTag program(AutocalGraph graph) {
        CompoundTag tag = new CompoundTag();
        tag.put(AutocalGraph.KEY, graph.save());
        return tag;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void graphBranchesSendActualRadioSignals(GameTestHelper helper) {
        var level = helper.getLevel();
        var state = new RTTYAutocalState();
        check(state.applyControl(program(AutocalGraph.example())), "example installed");
        state.setOn(true);
        for (int value : new int[] {-1, 501, 500, 499}) {
            if (value != -1) RTTYSystem.broadcast(level, "level", value);
            RTTYSystem.updateBroadcastQueue(level.getServer());
            state.tick(level);
            RTTYSystem.updateBroadcastQueue(level.getServer());
            var signal = RTTYSystem.listen(level, "out");
            check(state.isOn() && signal != null && (value > 500 ? "15" : "0").equals(signal.signalString()),
                    "wrong output for " + value + " " + Arrays.toString(state.historyCopy()));
        }
        helper.runAfterDelay(4, () -> {
            state.tick(level);
            check("0".equals(state.context().variables().getString("~sample")), "poll defaults to zero on stale channel");
            var cached = new AutocalGraph(List.of(Kind.READ.create(0, 0).parameters(1, "level", "").edge(false, 1),
                    Kind.WAIT.create(0, 50)));
            check(state.applyControl(program(cached)), "cached installed");
            state.setOn(true);
            state.tick(level);
            check("499".equals(state.context().buffer()), "listen retains old signal");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void graphRejectsBrokenLinksAndRoundTrips(GameTestHelper helper) {
        var state = new RTTYAutocalState();
        var graph = AutocalGraph.example();
        state.applyControl(program(graph));
        state.setOn(true);
        var list = graph.nodes();
        for (var invalid : List.of(new AutocalGraph(List.of(Kind.TEST.create(0, 0))),
                new AutocalGraph(List.of(Kind.OUTPUT.create(0, 0), Kind.SEND.create(0, 40))),
                new AutocalGraph(List.of(list.get(0).edge(false, 0))),
                new AutocalGraph(List.of(list.get(2).parameters(0, "out", "1\nshutdown"))),
                new AutocalGraph(List.of(list.get(2).edge(false, 5))))) {
            check(!state.applyControl(program(invalid)), "invalid graph rejected");
        }
        var mixed = program(graph);
        mixed.putString("payload", "shutdown");
        check(!state.applyControl(mixed) && state.isOn() && graph.equals(state.graph()), "no partial mutation");
        var disk = new CompoundTag();
        state.save(disk);
        var loaded = new RTTYAutocalState();
        loaded.load(disk);
        var sync = new CompoundTag();
        loaded.saveClient(sync);
        var client = new RTTYAutocalState();
        client.loadClient(sync);
        check(graph.equals(client.graph()) && client.scriptText().equals(state.scriptText()), "editable disk and GUI");
        loaded.suspend("pause");
        loaded.uploadScript("nop");
        loaded.save(disk);
        check(!loaded.isSuspended() && !disk.contains(AutocalGraph.KEY) && loaded.graph() == null, "text replaces graph");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void graphPreservesValuesAtOneInstructionPerTick(GameTestHelper helper) {
        var graph = new AutocalGraph(List.of(Kind.VALUE.create(0, 0).parameters(0, "6", "").edge(false, 1),
                Kind.MATH.create(0, 0).parameters(2, "2", "").edge(false, 2),
                Kind.TEST.create(0, 0).parameters(1, "12", "").edge(false, 3).edge(true, 7),
                Kind.STORE.create(0, 0).edge(false, 4), Kind.WAIT.create(0, 0).edge(false, 5),
                Kind.VALUE.create(0, 0).edge(false, 6), Kind.LOAD.create(0, 0).edge(false, 7),
                Kind.SEND.create(0, 0).parameters(0, "graphTest", "")));
        var state = new RTTYAutocalState();
        state.setMaxClockSpeed(1);
        check(state.applyControl(program(graph)), "slow graph installed");
        state.setOn(true);
        for (int i = 0; i < 19; i++) state.tick(helper.getLevel());
        RTTYSystem.updateBroadcastQueue(helper.getLevel().getServer());
        check(state.isOn() && state.context().clockSpeed() == 1 && "12.0".equals(state.context().variables().getString("A"))
                && "12.0".equals(RTTYSystem.listen(helper.getLevel(), "graphTest").signalString()), "slow math and store");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void graphComparisonModesAndRuntimeReload(GameTestHelper helper) {
        var state = new RTTYAutocalState();
        String[][] pairs = {{"0", "-1"}, {"1", "1.00"}, {"0", "1"}, {"2", "2"}, {"hot", "hot"}, {"12.0", "12"}};
        for (int mode = 0; mode < pairs.length; mode++) {
            var graph = new AutocalGraph(List.of(
                    Kind.VALUE.create(2, 3).parameters(0, pairs[mode][0], "").edge(false, 1),
                    Kind.TEST.create(84, 3).parameters(mode, pairs[mode][1], "").edge(false, 2).edge(true, 3),
                    Kind.OUTPUT.create(160, 3).parameters(0, "graphMode", "yes"),
                    Kind.OUTPUT.create(160, 43).parameters(0, "graphMode", "no")));
            check(state.applyControl(program(graph)), "comparison accepted");
            state.setOn(true);
            state.tick(helper.getLevel());
            check("yes".equals(state.context().buffer()), "comparison mode " + mode);
        }
        var tag = new CompoundTag();
        state.save(tag);
        var reloaded = new RTTYAutocalState();
        reloaded.load(tag);
        reloaded.setMaxClockSpeed(1);
        int end = reloaded.context().current();
        check(reloaded.scriptText().startsWith("clockspeed 1\n") && reloaded.context().clockSpeed() == 1,
                "graph respects new clock after world reload");
        reloaded.tick(helper.getLevel());
        check(reloaded.isOn() && reloaded.context().current() < end, "restored loop returns to entry");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalRuntime")
    public static void graphDeletionAndValidationBoundaries(GameTestHelper helper) {
        var branch = Kind.TEST.create(20, 50).edge(false, 2).edge(true, 4).removed(2);
        check(branch.next() == -1 && branch.no() == 3, "deleted destination clears and following indices shift");
        var output = Kind.OUTPUT.create(10, 10);
        for (var bad : List.of(output.parameters(0, "$buffer$", "1"),
                output.parameters(0, "abc", " 15"), output.parameters(1, "out", "2"),
                output.parameters(0, "1234567890123456", "1"), output.edge(true, 0))) {
            check(new AutocalGraph(List.of(bad)).check() != null, "invalid parameters");
        }
        var invalidMath = Kind.MATH.create(30, 5).parameters(3, "-0.0", "").edge(false, 1);
        check(new AutocalGraph(List.of(invalidMath, output)).check().key().equals("zero"), "invalid divisor");
        var max = new java.util.ArrayList<AutocalGraph.Node>();
        for (int i = 1; i < AutocalGraph.LIMIT; i++) max.add(Kind.WAIT.create(0, i * 40).edge(false, i));
        max.add(output);
        check(new AutocalGraph(max).check() == null, "32 reachable nodes");
        max.add(output);
        check(AutocalGraph.read(new AutocalGraph(max).save()) == null, "oversize graph rejected");
        var future = AutocalGraph.example().save();
        future.putInt("version", 2);
        check(AutocalGraph.read(future) == null, "unrecognized format cannot be installed");
        helper.succeed();
    }

    private static void result(RTTYMses1Parser parser, ParseContext context, String line, StatementReturn expected) {
        var actual = parser.eval(context, line);
        check(actual == expected, line + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
