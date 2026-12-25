package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.block.RadioAutocalBlock;
import com.hbm.ntm.blockentity.RBMKPanelBlockEntity;
import com.hbm.ntm.blockentity.RadioAutocalBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.neutron.RBMKPanelPlanner;
import com.hbm.ntm.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Latest source contracts at the AUTOCAL numeric-output and panel-control boundary. */
@PrefixGameTestTemplate(false)
public final class PanelRadioGameTests {
    private PanelRadioGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalPanels")
    public static void actualPanelsRoundDecimalSignalsAndKeepTheirSourceIntegerWidths(GameTestHelper helper) {
        var level = helper.getLevel();
        long originalTime = level.getGameTime();
        var blocks = List.of(ModBlocks.RBMK_GAUGE.get(), ModBlocks.RBMK_GRAPH.get(),
                ModBlocks.RBMK_INDICATOR.get(), ModBlocks.RBMK_NUMITRON.get());
        try {
            ((ServerLevelData) level.getLevelData()).setGameTime(120);
            for (int i = 0; i < blocks.size(); i++) {
                var pos = helper.absolutePos(new BlockPos(1 + i, 6, 1));
                var state = blocks.get(i).defaultBlockState();
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var panel = (RBMKPanelBlockEntity) level.getBlockEntity(pos);
                var config = panel.getClientSyncTag();
                config.putBoolean("active0", true);
                config.putString("rtty0", "decimal-panel");
                config.putLong("min0", 13);
                config.putLong("max0", 13);
                panel.handleClientSyncTag(config);
                RTTYSystem.broadcast(level, "decimal-panel", "12.6");
                RTTYSystem.updateBroadcastQueue(level.getServer());
                RBMKPanelBlockEntity.serverTick(level, pos, state, panel);
                var result = panel.getClientSyncTag();
                switch (panel.panelType()) {
                    case GAUGE, NUMITRON -> require(result.getLong("value0") == 13, "decimal output rounds to 13");
                    case GRAPH -> require(result.getLong("value0_29") == 13, "graph receives rounded decimal");
                    case INDICATOR -> require(result.getBoolean("light0"), "indicator tests rounded value");
                    default -> throw new AssertionError("unexpected numeric panel");
                }
                RTTYSystem.broadcast(level, "decimal-panel", "4294967311");
                RTTYSystem.updateBroadcastQueue(level.getServer());
                RBMKPanelBlockEntity.serverTick(level, pos, state, panel);
                result = panel.getClientSyncTag();
                switch (panel.panelType()) {
                    case GAUGE -> require(result.getLong("value0") == 15, "source int fallback casts rounded long");
                    case NUMITRON -> require(result.getLong("value0") == 4294967311L, "numitron retains exact long");
                    case GRAPH -> require(result.getLong("value0_29") == 4294967311L, "graph retains exact long");
                    default -> { }
                }
            }
            require(RORInteractive.parseLong("9007199254740993") == 9007199254740993L,
                    "integer-first parsing preserves bits beyond double precision");
            require(RORInteractive.parseLong("-1.5") == -1, "source Math.round negative tie");
            require(api.hbm.redstoneoverradio.IRORInteractive.parseLong("1.6") == 2,
                    "legacy package bridge retains decimal fallback");
        } finally {
            for (int i = 0; i < blocks.size(); i++) level.removeBlock(helper.absolutePos(new BlockPos(1 + i, 6, 1)), false);
            ((ServerLevelData) level.getLevelData()).setGameTime(originalTime);
            RTTYSystem.clear(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalPanels")
    public static void actualPanelAcceptsPreviousTickThenResetsOnlyWhenPolling(GameTestHelper helper) {
        var level = helper.getLevel();
        long originalTime = level.getGameTime();
        var pos = helper.absolutePos(new BlockPos(1, 6, 1));
        var state = ModBlocks.RBMK_GAUGE.get().defaultBlockState();
        try {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var panel = (RBMKPanelBlockEntity) level.getBlockEntity(pos);
            var config = panel.getClientSyncTag();
            config.putBoolean("active0", true);
            config.putBoolean("polling0", false);
            config.putString("rtty0", "fresh-panel");
            panel.handleClientSyncTag(config);
            ((ServerLevelData) level.getLevelData()).setGameTime(120);
            RTTYSystem.broadcast(level, "fresh-panel", "17");
            RTTYSystem.updateBroadcastQueue(level.getServer());
            ((ServerLevelData) level.getLevelData()).setGameTime(121);
            RBMKPanelBlockEntity.serverTick(level, pos, state, panel);
            require(panel.gauges()[0].value() == 17, "timestamp now-1 is accepted");
            ((ServerLevelData) level.getLevelData()).setGameTime(122);
            RBMKPanelBlockEntity.serverTick(level, pos, state, panel);
            require(panel.gauges()[0].value() == 17, "nonpolling holds stale value");
            config = panel.getClientSyncTag();
            config.putBoolean("polling0", true);
            panel.handleClientSyncTag(config);
            RBMKPanelBlockEntity.serverTick(level, pos, state, panel);
            require(panel.gauges()[0].value() == 0, "polling zeroes timestamp now-2");
            config = panel.getClientSyncTag();
            config.putLong("value0", 9);
            config.putString("rtty0", "");
            panel.handleClientSyncTag(config);
            RBMKPanelBlockEntity.serverTick(level, pos, state, panel);
            require(panel.gauges()[0].value() == 9, "empty channel retains source early return");
        } finally {
            level.removeBlock(pos, false);
            ((ServerLevelData) level.getLevelData()).setGameTime(originalTime);
            RTTYSystem.clear(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalPanels")
    public static void keyPulsesRepeatAndLeverPollingStartsOnTheTickAfterArrival(GameTestHelper helper) {
        var key = new RBMKPanelPlanner.KeyUnit(true, false, false, 0, "", "command", "enable", 0);
        for (int pulse = 0; pulse < 2; pulse++) {
            var click = RBMKPanelPlanner.clickKey(key);
            require(click.broadcast() != null && "enable".equals(click.broadcast().command()), "each click sends identical pulse");
            key = click.unit();
            for (int tick = 0; tick < 8; tick++) {
                var plan = RBMKPanelPlanner.tickKey(key);
                require(plan.broadcast() == null, "single pulse never repeats during button animation");
                require(plan.unit().isPressed() == (tick < 7), "postdecrement seven timer releases on eighth update");
                key = plan.unit();
            }
        }
        key = new RBMKPanelPlanner.KeyUnit(true, true, false, 0, "", "command", "enable", 0);
        key = RBMKPanelPlanner.clickKey(key).unit();
        require(RBMKPanelPlanner.tickKey(key).broadcast() != null, "locked key broadcasts each tick");
        key = RBMKPanelPlanner.clickKey(key).unit();
        require(RBMKPanelPlanner.tickKey(key).broadcast() == null, "release stops without sending extra signal");
        for (boolean polling : new boolean[] {false, true}) {
            var lever = new RBMKPanelPlanner.LeverUnit(0, true, polling, "", "command", "on", "off", true, 0, 0);
            for (int tick = 0; tick < 10; tick++) {
                var plan = RBMKPanelPlanner.tickLever(lever);
                require((plan.broadcast() != null) == (polling ? tick == 0 : tick == 9), "source endpoint send cadence");
                if (plan.broadcast() != null) require((polling ? "off" : "on").equals(plan.broadcast().command()), "correct endpoint command");
                lever = plan.unit();
            }
            require(lever.flipProgress() == 1F, "ten updates reach on endpoint");
            require((RBMKPanelPlanner.tickLever(lever).broadcast() != null) == polling, "polling starts next update after arrival");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocalPanels")
    public static void autocalItemPlacesVerticalTwoBlocksAndRejectsBlockedTop(GameTestHelper helper) {
        var level = helper.getLevel();
        var block = (RadioAutocalBlock) ModBlocks.RADIO_AUTOCAL.get();
        var player = FakePlayerFactory.getMinecraft(level);
        var originalPosition = player.position();
        float originalYaw = player.getYRot();
        float originalPitch = player.getXRot();
        boolean originalCreative = player.getAbilities().instabuild;
        var originalStack = player.getMainHandItem();
        try {
            player.getAbilities().instabuild = false;
            for (var facing : Direction.Plane.HORIZONTAL) {
                var pos = helper.absolutePos(new BlockPos(1 + facing.get2DDataValue() * 3, 6, 1));
                try {
                    player.moveTo(pos.getX() + 8, pos.getY(), pos.getZ() + 8, facing.getOpposite().toYRot(), 0);
                    var stack = new ItemStack(block);
                    player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                    level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    require(!((BlockItem) stack.getItem()).place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit)).consumesAction(),
                            "source top obstruction rejects placement");
                    require(level.isEmptyBlock(pos) && stack.getCount() == 1, "failed preflight leaves core and item untouched");
                    level.removeBlock(pos.above(), false);
                    require(((BlockItem) stack.getItem()).place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit)).consumesAction(),
                            "normal item placement succeeds");
                    var state = level.getBlockState(pos);
                    var core = level.getBlockEntity(pos);
                    require(state.is(block) && state.getValue(RadioAutocalBlock.FACING) == facing, "source offset zero and facing");
                    require(core instanceof RadioAutocalBlockEntity, "registered AUTOCAL core BE");
                    require(block.getMultiblockLayout(state, level, pos).offsets().size() == 2, "exact two-block footprint");
                    require(MultiblockHelper.resolveCoreBlockEntity(level, pos.above()) == core, "upper dummy resolves to core");
                    require(stack.isEmpty(), "one item consumed");
                    level.destroyBlock(pos.above(), false);
                    require(level.isEmptyBlock(pos), "removing upper dummy removes core");
                } finally {
                    level.removeBlock(pos, false);
                    level.removeBlock(pos.above(), false);
                }
            }
            var recipe = level.getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID, "redstone_over_radio/radio_autocal"));
            require(recipe.isPresent() && recipe.get().getResultItem(level.registryAccess()).is(block.asItem()), "published recipe loads with AUTOCAL output");
        } finally {
            player.moveTo(originalPosition.x, originalPosition.y, originalPosition.z, originalYaw, originalPitch);
            player.getAbilities().instabuild = originalCreative;
            player.setItemInHand(InteractionHand.MAIN_HAND, originalStack);
        }
        helper.succeed();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
