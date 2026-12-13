package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.explosion.vnt.ExplosionVnt;
import com.hbm.ntm.explosion.vnt.standard.BlockMutatorErode;
import com.hbm.ntm.fluid.HbmFluidBlockImpactEffects.ChemicalImpactStyle;
import com.hbm.ntm.fluid.HbmFluidBlockImpactEffects;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.AnvilConstructionRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class ConcreteBrickGameTests {
    private ConcreteBrickGameTests() { }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "concreteBrickCleanroom", timeoutTicks = 1000000)
    public static void hbmBrickRoomAcceptsOnlyCompleteHbmConcreteAndLosesCleanlinessOnRealMutations(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2)), root = corner.offset(2, 2, 2);
        for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == 4 || y == 4 || z == 4;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.BRICK_CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
        var purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
        var manager = SealedRoomManager.get(level);
        var room = manager.register(root, CleanroomBoundary.INSTANCE);
        try {
            CleanroomAsyncTestSupport.finish(manager, List.of(room));
            check(room.status() == RoomStatus.SEALED && room.volume() == 26, "brick walls, floor and ceiling seal exactly");
            CleanroomAsyncTestSupport.purify(level, purifier);
            check(CleanroomEnvironment.isClean(level, root), "full ordinary brick room purifies through existing library");
            for (Direction side : Direction.values()) {
                BlockPos wall = root.relative(side, 2);
                level.setBlock(wall, Blocks.WHITE_CONCRETE.defaultBlockState(), 2);
                check(!purifier.isRoomClean(), "vanilla replacement revokes clean authority on " + side);
                // A deterministic custom view ends beyond the shell, avoiding
                // test structures/world terrain outside the fixture as a seal.
                var scan = new com.hbm.ntm.room.SealedRoomScan(root, 3, 1024, new com.hbm.ntm.room.SealedRoomScan.View() {
                    public boolean inBuildHeight(BlockPos p) { return !level.isOutsideBuildHeight(p); }
                    public boolean loaded(BlockPos p) { return true; }
                    public com.hbm.ntm.room.RoomBoundaryPolicy.Cell cell(BlockPos p) {
                        return p.getX() < corner.getX() || p.getX() > corner.getX() + 4
                                || p.getY() < corner.getY() || p.getY() > corner.getY() + 4
                                || p.getZ() < corner.getZ() || p.getZ() > corner.getZ() + 4
                                ? com.hbm.ntm.room.RoomBoundaryPolicy.Cell.AIR
                                : CleanroomBoundary.INSTANCE.classify(level, p, level.getBlockState(p));
                    }
                });
                while (scan.status() == RoomStatus.SCANNING) scan.step(256);
                check(scan.status() == RoomStatus.OPEN, "vanilla concrete cannot seal " + side);
                level.setBlock(wall, ModBlocks.BRICK_CONCRETE.get().defaultBlockState(), 2);
            }
            BlockPos probe = root.east(2);
            for (String id : List.of("concrete", "concrete_smooth", "concrete_colored", "concrete_colored_ext", "brick_concrete")) {
                Block allowed = ModBlocks.legacyBlock(id).get();
                for (var state : allowed.getStateDefinition().getPossibleStates()) {
                    check(CleanroomBoundary.INSTANCE.classify(level, probe, state).sealed(), "HBM full state allowed: " + state);
                    check(!state.isRandomlyTicking() && !(allowed instanceof com.hbm.ntm.block.LegacyUberConcreteBlock),
                            "allowed walls have no spontaneous concrete decay: " + state);
                }
            }
            for (String id : List.of("brick_concrete_marked", "brick_concrete_mossy", "brick_concrete_cracked", "brick_concrete_broken",
                    "concrete_asbestos", "concrete_rebar", "concrete_pillar", "concrete_super", "concrete_super_broken", "ducrete", "brick_ducrete",
                    "concrete_stairs", "brick_concrete_stairs", "concrete_slab", "concrete_double_slab", "concrete_brick_slab", "concrete_brick_double_slab")) {
                Block rejected = ModBlocks.legacyBlock(id).get();
                for (var state : rejected.getStateDefinition().getPossibleStates())
                    check(!CleanroomBoundary.INSTANCE.classify(level, probe, state).sealed(), "excluded HBM variant or shape: " + state);
            }
            CleanroomAsyncTestSupport.finish(manager, List.of(room));
            CleanroomAsyncTestSupport.purify(level, purifier);
            check(purifier.isRoomClean(), "resealed ordinary bricks recover after purification");
            HbmFluidBlockImpactEffects.applyChemicalProjectileImpact(level, probe, HbmFluids.SEEDSLURRY, ChemicalImpactStyle.LIQUID);
            check(level.getBlockState(probe).is(ModBlocks.BRICK_CONCRETE_MOSSY.get()) && !purifier.isRoomClean(),
                    "actual seed slurry mutation removes ordinary brick qualification immediately");
            for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
                if (x == 0 || y == 0 || z == 0 || x == 4 || y == 4 || z == 4)
                    level.setBlock(corner.offset(x, y, z), ModBlocks.BRICK_CONCRETE.get().defaultBlockState(), 2);
            }
            CleanroomAsyncTestSupport.finish(manager, List.of(room));
            check(room.status() == RoomStatus.SEALED, "complete shell repaired after area seed slurry");
            var erode = new BlockMutatorErode(true);
            var explosion = new ExplosionVnt(level, probe.getX(), probe.getY(), probe.getZ(), 1);
            var original = level.getBlockState(probe);
            check(erode.suppressDrops(explosion, original, probe), "source erosion replaces instead of dropping ordinary brick");
            erode.mutatePre(explosion, original, probe);
            check(level.getBlockState(probe).is(ModBlocks.BRICK_CONCRETE_BROKEN.get()) && room.status() == RoomStatus.INVALIDATED,
                    "actual erosion produces broken bricks and invalidates room");
            var broken = level.getBlockState(probe);
            erode.suppressDrops(explosion, broken, probe); erode.mutatePre(explosion, broken, probe);
            check(level.getBlockState(probe).is(Blocks.GRAVEL), "second source erosion produces gravel");
        } finally { room.close(); level.removeBlock(root, false); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "concreteBrickContracts", timeoutTicks = 1000000)
    public static void ordinaryConcreteBrickKeepsSourceMiningDropsTooltipsAndConstructionUse(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(0, 2, 0));
        var block = ModBlocks.BRICK_CONCRETE.get(); var state = block.defaultBlockState();
        check(state.getDestroySpeed(level, pos) == 15 && state.getExplosionResistance(level, pos, null) == 96,
                "source hardness15/effective resistance96, not setter input160");
        check(block.getSoundType(state, level, pos, null) == SoundType.STONE && !state.hasBlockEntity()
                && Block.isShapeFullBlock(state.getCollisionShape(level, pos)) && !state.isRandomlyTicking(), "source plain full stone block");
        for (var type : List.of(EntityType.ZOMBIE, EntityType.PIG, EntityType.SPIDER))
            check(!state.isValidSpawn(level, pos, type), "source all-family spawn rejection");
        var tooltip = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        block.appendHoverText(new ItemStack(block), level, tooltip, TooltipFlag.Default.NORMAL);
        check(tooltip.stream().anyMatch(line -> line.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text
                && text.getKey().equals("tile.nospawn") && net.minecraft.ChatFormatting.RED.getColor().equals(line.getStyle().getColor().getValue())),
                "source no-spawn tooltip is red");
        tooltip.clear(); com.hbm.ntm.util.BlockBlastInformation.appendTooltip(new ItemStack(block), tooltip);
        check(tooltip.size() == 1 && ((net.minecraft.network.chat.contents.TranslatableContents) tooltip.get(0).getContents()).getArgs()[0].equals("96"),
                "source blast tooltip displays effective resistance");
        for (var tool : List.of(new ItemStack(Items.WOODEN_PICKAXE), new ItemStack(Items.DIAMOND_PICKAXE))) {
            check(tool.isCorrectToolForDrops(state), "pickaxe harvest contract");
            var drops = Block.getDrops(state, level, pos, null, null, tool);
            check(drops.size() == 1 && drops.get(0).is(block.asItem()) && drops.get(0).getCount() == 1, "live datapack self drop");
        }
        var recipe = (AnvilConstructionRecipe) level.getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "anvil_construction/machines/machine_tower_small")).orElseThrow();
        var inventory = new SimpleContainer(new ItemStack(block, 64), new ItemStack(Items.IRON_BARS, 64),
                new ItemStack(Items.IRON_BARS, 64), new ItemStack(ModBlocks.legacyBlock("machine_condenser").get(), 4));
        check(!recipe.isTierValid(2) && recipe.isTierValid(3) && recipe.matches(inventory, level), "tier3 cooling tower source ingredients");
        check(recipe.assemble(inventory, level.registryAccess()).is(ModBlocks.legacyBlock("machine_tower_small").get().asItem()), "tower construction output");
        inventory.getItem(0).shrink(1);
        check(!recipe.matches(inventory, level), "construction requires full64 ordinary bricks");
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }
}
