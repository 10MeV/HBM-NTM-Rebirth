package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.PneumaticTubeBlockEntity;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticEndpoint;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticItemAccess;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNetwork;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticReceiver;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;

@PrefixGameTestTemplate(false)
public final class PneumaticLibraryCompletionGameTests {
    private PneumaticLibraryCompletionGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticNetworkKeepsFiveCandidateAttemptBudget(GameTestHelper helper) {
        var network = new PneumaticNetwork();
        var source = new ItemStackHandler(1);
        source.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 8));
        var origin = helper.absolutePos(new BlockPos(1, 2, 1));
        ItemStackHandler sixth = null;
        for (int index = 1; index <= 6; index++) {
            var target = new ItemStackHandler(1);
            if (index < 6) target.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 64));
            else sixth = target;
            var pos = origin.east(index);
            network.addReceiver(new PneumaticReceiver(target, Direction.EAST, endpoint(pos),
                    new PneumaticItemAccess(target, pos)));
        }
        require(!network.send(new PneumaticItemAccess(source, origin), endpoint(origin),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "one send may test only the five nearest candidates");
        require(source.getStackInSlot(0).getCount() == 8 && sixth.getStackInSlot(0).isEmpty(),
                "sixth candidate is not reached early");
        require(network.send(new PneumaticItemAccess(source, origin), endpoint(origin),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 1),
                "next round-robin start reaches the sixth receiver within five attempts");
        require(source.getStackInSlot(0).isEmpty() && sixth.getStackInSlot(0).getCount() == 8,
                "successful next attempt preserves exact quantity");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticReceiversTrackInventoryOwnerAcrossFacesAndRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var chest = (ChestBlockEntity) level.getBlockEntity(pos);
        var north = PneumaticUtil.itemAccess(level, pos, Direction.NORTH).orElseThrow();
        var south = PneumaticUtil.itemAccess(level, pos, Direction.SOUTH).orElseThrow();
        var network = new PneumaticNetwork();
        var first = endpoint(pos.north());
        var latest = endpoint(pos.south());
        network.addReceiver(new PneumaticReceiver(north.handler(), Direction.SOUTH, first, north));
        network.addReceiver(new PneumaticReceiver(south.handler(), Direction.NORTH, latest, south));
        require(network.getReceiverCount() == 1 && network.receivers.keySet().iterator().next().endpoint() == latest,
                "same actual inventory replaces receiver face/filter carrier instead of creating two targets");
        level.removeBlock(pos, false);
        var source = new ItemStackHandler(1);
        source.setStackInSlot(0, new ItemStack(Items.DIAMOND, 3));
        require(!network.send(new PneumaticItemAccess(source, pos.west()), endpoint(pos.west()),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "removed actual inventory is reaped before using its cached capability");
        require(chest.isEmpty() && source.getStackInSlot(0).getCount() == 3 && network.getReceiverCount() == 0,
                "removed chest object never receives items and source is unchanged");
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var replacement = PneumaticUtil.itemAccess(level, pos, Direction.NORTH).orElseThrow();
        network.addReceiver(new PneumaticReceiver(replacement.handler(), Direction.SOUTH, first, replacement));
        require(network.send(new PneumaticItemAccess(source, pos.west()), endpoint(pos.west()),
                PneumaticNetwork.SEND_FIRST, PneumaticNetwork.RECEIVE_ROBIN, 32, 0),
                "replacement inventory obtains its own valid lease and accepts the transfer");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion", timeoutTicks = 160)
    public static void pneumaticAirSubscriptionHonorsCompressorRedstoneGate(GameTestHelper helper) {
        var level = helper.getLevel();
        boolean[] ran = {false};
        helper.onEachTick(() -> {
            if (ran[0] || level.getGameTime() % 10L != 0L) return;
            ran[0] = true;
            int index = 0;
            for (var raw : List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get())) {
                var pos = helper.absolutePos(new BlockPos(8 + index++ * 12, 3, 8));
                level.setBlock(pos, raw.defaultBlockState(), Block.UPDATE_ALL);
                var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(pos);
                level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                CompoundTag state = tube.saveWithoutMetadata();
                state.putByte("insertionDir", (byte) Direction.EAST.ordinal());
                state.putByte("ejectionDir", (byte) -1);
                tube.load(state);
                var airPos = pos.north();
                level.setBlock(airPos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
                var air = (FluidPipeBlockEntity) level.getBlockEntity(airPos);
                air.setFluidType(HbmFluids.AIR);
                FluidPipeBlockEntity.serverTick(level, airPos, air.getBlockState(), air);
                HbmFluidNodespace.tick(level);
                level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                tube.setRedstone(false);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                require(HbmFluidNodespace.getNetworkReceiverCount(level, airPos, HbmFluids.AIR) == 0,
                        "powered compressor in default redstone mode cannot create AIR subscription");
                tube.setRedstone(true);
                PneumaticTubeBlockEntity.serverTick(level, pos, tube.getBlockState(), tube);
                require(HbmFluidNodespace.getNetworkReceiverCount(level, airPos, HbmFluids.AIR) == 1,
                        "matching inverted redstone mode restores AIR subscription on ten-tick boundary");
                level.removeBlock(pos.above(), false);
                level.removeBlock(airPos, false);
                level.removeBlock(pos.east(), false);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticLibraryCompletion")
    public static void pneumaticTubeSelectionBoundsDoNotFillArmCollisionCorners(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        level.setBlock(pos, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.north(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.east(), ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        var state = level.getBlockState(pos);
        Vec3 corner = new Vec3(.9D, .5D, .1D);
        var outline = state.getShape(level, pos);
        var collision = state.getCollisionShape(level, pos);
        require(outline.toAabbs().stream().anyMatch(box -> box.contains(corner)),
                "legacy selected bounding AABB includes the space between north/east arms");
        require(collision.toAabbs().stream().noneMatch(box -> box.contains(corner)),
                "legacy per-arm collision leaves the corner free");
        level.removeBlock(pos.north(), false);
        level.removeBlock(pos.east(), false);
        level.setBlock(pos.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(pos);
        CompoundTag settings = tube.saveWithoutMetadata();
        settings.putByte("insertionDir", (byte) Direction.EAST.ordinal());
        settings.putByte("ejectionDir", (byte) -1);
        tube.load(settings);
        Vec3 port = new Vec3(.9D, .5D, .5D);
        require(state.getShape(level, pos).toAabbs().stream().anyMatch(box -> box.contains(port)),
                "selected bounds include the configured item inventory port");
        require(state.getCollisionShape(level, pos).toAabbs().stream().noneMatch(box -> box.contains(port)),
                "legacy addCollisionBoxesToList did not add an arm solely for an item inventory endpoint");
        helper.succeed();
    }

    private static PneumaticEndpoint endpoint(BlockPos pos) {
        return new PneumaticEndpoint() {
            @Override public boolean matchesFilter(ItemStack stack) { return false; }
            @Override public boolean isWhitelist() { return false; }
            @Override public BlockPos getPneumaticPos() { return pos; }
        };
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
