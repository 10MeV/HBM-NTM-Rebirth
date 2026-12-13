package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.CraneLogisticsBlock;
import com.hbm.ntm.blockentity.CraneLogisticsBlockEntity;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Regressions for source-backed activation, exact settings writes and placement. */
@PrefixGameTestTemplate(false)
public final class CraneCompletionGameTests {
    private CraneCompletionGameTests() {
    }

    private static List<Block> ordinaryCranes() {
        return List.of(ModBlocks.CRANE_EXTRACTOR.get(), ModBlocks.CRANE_INSERTER.get(),
                ModBlocks.CRANE_GRABBER.get(), ModBlocks.CRANE_BOXER.get(), ModBlocks.CRANE_UNBOXER.get());
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "craneCompletion")
    public static void craneSettingsPasteWritesExactPortsAndRemainsIdempotent(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        try {
            for (Block raw : ordinaryCranes()) {
                var block = (CraneLogisticsBlock) raw;
                for (Direction initial : Direction.values()) {
                    level.setBlock(pos, block.defaultBlockState().setValue(CraneLogisticsBlock.FACING, initial), Block.UPDATE_ALL);
                    var crane = (CraneLogisticsBlockEntity) level.getBlockEntity(pos);
                    for (Direction input : Direction.values()) for (Direction output : Direction.values()) {
                        var settings = new CompoundTag();
                        settings.putInt("inputSide", input.get3DDataValue());
                        settings.putInt("outputSide", output.get3DDataValue());
                        for (int repeat = 0; repeat < 2; repeat++) {
                            crane.pasteSettings(settings, 1, level, player, pos);
                            require(crane.getInputSide() == input && crane.getOutputSide() == output,
                                    "settings copying writes exact input/output, including equal ports");
                            require(level.getBlockState(pos).getValue(CraneLogisticsBlock.FACING) == input,
                                    "settings input also reaches the real block state");
                            require(crane.getOutputOverrideOrdinal() == output.get3DDataValue(),
                                    "settings copying retains an explicit output even when opposite input");
                        }
                        CompoundTag saved = crane.saveWithoutMetadata();
                        crane.load(saved);
                        require(crane.getInputSide() == input && crane.getOutputSide() == output,
                                "exact copied ports persist through modern save/load");
                    }
                    level.removeBlock(pos, false);
                }
            }
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "craneCompletion")
    public static void craneActivationYieldsToWandsAndSourceToolingBeforeOpeningMenu(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.EAST, pos, false);
        ItemStack previous = player.getMainHandItem();
        boolean sneaking = player.isShiftKeyDown();
        try {
            player.setShiftKeyDown(false);
            for (Block raw : ordinaryCranes()) {
                var block = (CraneLogisticsBlock) raw;
                var state = block.defaultBlockState().setValue(CraneLogisticsBlock.FACING, Direction.NORTH);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CONVEYOR_WAND.get()));
                require(block.use(state, level, pos, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS,
                        "normal wand click reaches its source item use instead of opening crane menu");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SCREWDRIVER.get()));
                require(block.use(state, level, pos, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS,
                        "normal screwdriver click reaches ItemTooling before crane menu");
                require(player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                        "actual screwdriver item handles the yielded normal click");
                var crane = (CraneLogisticsBlockEntity) level.getBlockEntity(pos);
                require(crane.getInputSide() == Direction.EAST && crane.getOutputSide() == Direction.SOUTH,
                        "normal tool input change preserves the previous output port");
                level.removeBlock(pos, false);
            }
            var router = (CraneLogisticsBlock) ModBlocks.CRANE_ROUTER.get();
            level.setBlock(pos, router.defaultBlockState(), Block.UPDATE_ALL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CONVEYOR_WAND.get()));
            require(router.use(router.defaultBlockState(), level, pos, player, InteractionHand.MAIN_HAND, hit) == InteractionResult.PASS,
                    "router has its own source wand bypass");
        } finally {
            level.removeBlock(pos, false);
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(sneaking);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "craneCompletion")
    public static void partitionerActualPlacementUsesYawAndRejectsInventedSettingsCopy(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos pos = helper.absolutePos(new BlockPos(167400, 200, 160000));
        Vec3 previousPosition = player.position();
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        boolean creative = player.getAbilities().instabuild;
        boolean mayBuild = player.getAbilities().mayBuild;
        boolean sneaking = player.isShiftKeyDown();
        ItemStack previous = player.getMainHandItem();
        try {
            player.getAbilities().instabuild = true;
            player.getAbilities().mayBuild = true;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-2, -4, -2), pos.offset(5, 4, 2)))
                level.setBlock(clear, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            player.setShiftKeyDown(false);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (Direction expected : Direction.Plane.HORIZONTAL) for (int lookPitch : new int[] {-89, -35, 0, 35, 89}) {
                player.setPos(Vec3.atCenterOf(pos).add(4, 0, 0));
                player.setYRot(expected.getOpposite().toYRot());
                player.setXRot(lookPitch);
                var offer = new ItemStack(ModBlocks.CRANE_PARTITIONER.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, offer);
                var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5D, 0), Direction.UP, pos.below(), false);
                require(offer.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                        "actual partitioner BlockItem placement succeeds");
                require(level.getBlockState(pos).getValue(CraneLogisticsBlock.FACING) == expected,
                        "partitioner source yaw direction is independent of look pitch");
                var crane = (CraneLogisticsBlockEntity) level.getBlockEntity(pos);
                require(!crane.supportsSettingsCopy(level, pos) && crane.infoForDisplay(level, pos).isEmpty()
                                && crane.getSettings(level, pos).isEmpty(),
                        "partitioner does not acquire the unrelated CraneBase ICopiable feature");
                var settings = new CompoundTag();
                settings.putInt("inputSide", expected.getOpposite().get3DDataValue());
                crane.pasteSettings(settings, 1, level, player, pos);
                require(level.getBlockState(pos).getValue(CraneLogisticsBlock.FACING) == expected,
                        "unsupported partitioner settings paste cannot rotate its belt");
                level.removeBlock(pos, false);
            }
        } finally {
            level.removeBlock(pos, false);
            level.removeBlock(pos.below(), false);
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setPos(previousPosition);
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.setShiftKeyDown(sneaking);
            player.getAbilities().instabuild = creative;
            player.getAbilities().mayBuild = mayBuild;
        }
        helper.succeed();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "craneCompletion")
    public static void craneActualPlacementUsesPistonRelativeHeightAndYawInsteadOfLookPitch(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos pos = helper.absolutePos(new BlockPos(167500, 200, 160000));
        Vec3 previousPosition = player.position();
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        boolean creative = player.getAbilities().instabuild;
        boolean mayBuild = player.getAbilities().mayBuild;
        boolean sneaking = player.isShiftKeyDown();
        ItemStack previous = player.getMainHandItem();
        try {
            player.getAbilities().instabuild = true;
            player.getAbilities().mayBuild = true;
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-2, -4, -2), pos.offset(5, 4, 2)))
                level.setBlock(clear, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            player.setShiftKeyDown(false);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (Block raw : ordinaryCranes()) for (Direction expected : Direction.values()) {
                // Looking vertically must not change the horizontal yaw branch when far away.
                player.setPos(pos.getX() + .5D + (expected.getAxis().isHorizontal() ? 4 : 0),
                        pos.getY() + (expected == Direction.UP ? 2 : expected == Direction.DOWN ? -3 : 0),
                        pos.getZ() + .5D);
                player.setYRot(expected.getAxis().isHorizontal() ? expected.getOpposite().toYRot() : 0);
                player.setXRot(expected.getAxis().isHorizontal() ? 89 : 0);
                var offer = new ItemStack(raw);
                player.setItemInHand(InteractionHand.MAIN_HAND, offer);
                var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0, .5D, 0), Direction.UP, pos.below(), false);
                require(offer.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                        "actual crane BlockItem placement succeeds");
                require(level.getBlockState(pos).getValue(CraneLogisticsBlock.FACING) == expected,
                        "five ordinary cranes retain the source piston relative-height/yaw placement");
                var crane = (CraneLogisticsBlockEntity) level.getBlockEntity(pos);
                require(crane.getInputSide() == expected && crane.getOutputSide() == expected.getOpposite(),
                        "newly placed crane ports follow the source placement immediately");
                level.removeBlock(pos, false);
            }
        } finally {
            level.removeBlock(pos, false);
            level.removeBlock(pos.below(), false);
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setPos(previousPosition);
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.setShiftKeyDown(sneaking);
            player.getAbilities().instabuild = creative;
            player.getAbilities().mayBuild = mayBuild;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "craneCompletion")
    public static void craneLiveStateRotationsKeepPortsSnapshotsAndExactSettersAligned(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos pos = helper.absolutePos(new BlockPos(6, 2, 6));
        try {
            for (Block raw : ordinaryCranes()) for (Direction initial : Direction.Plane.HORIZONTAL)
                    for (boolean explicitOutput : new boolean[] {false, true}) {
                var block = (CraneLogisticsBlock) raw;
                var initialState = block.defaultBlockState().setValue(CraneLogisticsBlock.FACING, initial);
                level.setBlock(pos, initialState, Block.UPDATE_ALL);
                var crane = (CraneLogisticsBlockEntity) level.getBlockEntity(pos);
                if (explicitOutput) {
                    CompoundTag config = new CompoundTag();
                    config.putInt("outputSide", Direction.UP.get3DDataValue());
                    crane.pasteSettings(config, 1, level, player, pos);
                }
                var rotated = initialState.rotate(Rotation.CLOCKWISE_90);
                Direction input = rotated.getValue(CraneLogisticsBlock.FACING);
                require(level.setBlock(pos, rotated, Block.UPDATE_ALL), "real same-ID state rotation succeeds");
                require(level.getBlockEntity(pos) == crane, "same-ID rotation preserves the existing block entity");
                require(crane.getInputSide() == input && crane.canItemEnter(input)
                                == (crane.kind() == CraneLogisticsBlockEntity.Kind.INSERTER
                                    || crane.kind() == CraneLogisticsBlockEntity.Kind.BOXER),
                        "live input follows state metadata and item-entry decisions use that input");
                require(crane.getOutputSide() == (explicitOutput ? Direction.UP : input.getOpposite()),
                        "rotation preserves explicit output but derives default output from live metadata");
                require(crane.getSettings(level, pos).getInt("inputSide") == input.get3DDataValue()
                                && crane.saveWithoutMetadata().getByte("inputSide") == input.get3DDataValue()
                                && crane.getUpdateTag().getByte("inputSide") == input.get3DDataValue(),
                        "copy, save and chunk snapshot all reflect the live rotated input");
                var clientSnapshot = new CraneLogisticsBlockEntity(pos, initialState);
                clientSnapshot.handleUpdateTag(crane.getUpdateTag());
                require(clientSnapshot.getInputSide() == input,
                        "unattached snapshot receiver keeps packet input even before state replacement");
                // This request equals the old cached input: it must still change the rotated state.
                require(crane.setLegacyInputSide(initial.get3DDataValue())
                                && level.getBlockState(pos).getValue(CraneLogisticsBlock.FACING) == initial
                                && crane.getInputSide() == initial,
                        "exact setter cannot early-return against an obsolete input cache");
                Direction oldOutput = crane.getOutputSide();
                crane.setInput(initial.getClockWise());
                require(crane.getInputSide() == initial.getClockWise()
                                && level.getBlockState(pos).getValue(CraneLogisticsBlock.FACING) == initial.getClockWise()
                                && crane.getOutputSide() == oldOutput,
                        "screwdriver setter sequencing still freezes output after authoritative-state reads");
                level.removeBlock(pos, false);
            }
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }
}
