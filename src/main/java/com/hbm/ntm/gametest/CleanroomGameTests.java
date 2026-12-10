package com.hbm.ntm.gametest;

import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.GenericDoorBlock;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomRecipeRules;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.LegacyGenericRecipeFormat;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.RoomBoundaryPolicy;
import com.hbm.ntm.room.RoomDoors;
import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import com.hbm.ntm.room.SealedRoomScan;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;

/** Real server regressions through the same room, energy and recipe APIs used in play. */
@PrefixGameTestTemplate(false)
public final class CleanroomGameTests {
    private CleanroomGameTests() { }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroom")
    public static void roomScanBudgetsHeightAndUnloadedFailClosed(GameTestHelper helper) {
        BlockPos root = new BlockPos(-17, -32, 17);
        SealedRoomScan.View view = new SealedRoomScan.View() {
            public boolean inBuildHeight(BlockPos pos) { return pos.getY() >= -64 && pos.getY() < 320; }
            public boolean loaded(BlockPos pos) { return true; }
            public RoomBoundaryPolicy.Cell cell(BlockPos pos) {
                return Math.abs(pos.getX() - root.getX()) > 1 || Math.abs(pos.getY() - root.getY()) > 1
                        || Math.abs(pos.getZ() - root.getZ()) > 1 ? RoomBoundaryPolicy.Cell.WALL : RoomBoundaryPolicy.Cell.AIR;
            }
        };
        SealedRoomScan scan = new SealedRoomScan(root, 10, 100, view);
        check(scan.step(1) == 1 && scan.status() == RoomStatus.SCANNING && !scan.contains(root), "partial scan cannot authorize membership");
        while (scan.status() == RoomStatus.SCANNING) check(scan.step(3) <= 3, "per-step budget");
        check(scan.status() == RoomStatus.SEALED && scan.volume() == 27 && scan.contains(root), "negative Y six-direction room");
        SealedRoomScan oversize = new SealedRoomScan(root, 10, 10, view);
        oversize.step(1000);
        check(oversize.status() == RoomStatus.TOO_LARGE && !oversize.contains(root), "oversize is never sealed");
        SealedRoomScan unloaded = new SealedRoomScan(root, 10, 100, new SealedRoomScan.View() {
            public boolean inBuildHeight(BlockPos pos) { return true; }
            public boolean loaded(BlockPos pos) { return !pos.equals(root.east()); }
            public RoomBoundaryPolicy.Cell cell(BlockPos pos) { return view.cell(pos); }
        });
        unloaded.step(1000);
        check(unloaded.status() == RoomStatus.UNLOADED && !unloaded.contains(root), "unloaded neighbour cannot become a wall");
        SealedRoomScan outside = new SealedRoomScan(new BlockPos(0, -65, 0), 10, 100, view);
        outside.step(1);
        check(outside.status() == RoomStatus.OPEN, "dimension bottom, not legacy zero");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom")
    public static void concreteRoomsDetectNativeChunkMutationAndInteriorMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(1, 2, 1));
        shell(level, corner, 5, 5, 5);
        BlockPos root = corner.offset(2, 2, 2);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(root.east(), Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        AirPurifierBlockEntity purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
        var manager = SealedRoomManager.get(level);
        var room = manager.register(root, CleanroomBoundary.INSTANCE);
        finish(manager, room);
        check(room.status() == RoomStatus.SEALED && room.contains(root.east()) && room.volume() == 25,
                "interior machines belong to the room without qualifying as walls");
        BlockPos wall = corner.offset(0, 2, 2);
        // Deliberately bypass Level#setBlock, player events and neighbour updates.
        level.getChunkAt(wall).setBlockState(wall, Blocks.STONE.defaultBlockState(), false);
        check(room.status() == RoomStatus.INVALIDATED, "native chunk mutation must invalidate immediately (coremod loaded)");
        finish(manager, room);
        check(room.status() != RoomStatus.SEALED, "stone wall is not a cleanroom shell: status=" + room.status() + " volume=" + room.volume() + " root=" + room.root());
        level.setBlock(wall, ModBlocks.legacyBlock("concrete_colored").get().defaultBlockState(), Block.UPDATE_ALL);
        finish(manager, room);
        check(room.status() == RoomStatus.SEALED, "colored concrete restores the shell");
        purifier.setPower(10_000);
        for (int i = 0; i < 3; i++) AirPurifierBlockEntity.serverTick(level, root, purifier.getBlockState(), purifier);
        check(purifier.isRoomClean(), "powered purifier creates clean environment");
        purifier.getCapability(ForgeCapabilities.ENERGY, Direction.DOWN).ifPresent(energy ->
                check(!energy.canExtract(), "purifier receives but never exports stored energy"));
        level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        check(!CleanroomEnvironment.at(level, root).clean(), "dirty topology cannot keep cached clean authority");
        room.close();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom")
    public static void airlockDoorsMayBothOpenAndLoseCleanliness(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(1, 2, 1));
        shell(level, corner, 7, 5, 5);
        // Partition creates the inner room and entry vestibule.
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) {
            level.setBlock(corner.offset(3, y, z), ModBlocks.CONCRETE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockPos outer = corner.offset(0, 1, 2);
        BlockPos inner = corner.offset(3, 1, 2);
        door(level, outer, false);
        door(level, inner, false);
        BlockPos root = corner.offset(5, 2, 2);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        AirPurifierBlockEntity purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
        var manager = SealedRoomManager.get(level);
        var room = manager.register(root, CleanroomBoundary.INSTANCE);
        finish(manager, room);
        purify(level, purifier);
        check(purifier.isRoomClean(), "initial room clean");
        door(level, outer, true);
        check(RoomDoors.closed(level, inner), "opening outer door does not force inner open");
        finish(manager, room);
        check(room.status() == RoomStatus.SEALED && purifier.isRoomClean(), "closed inner door protects clean room");
        door(level, inner, true);
        check(!RoomDoors.closed(level, inner) && !RoomDoors.closed(level, outer),
                "both doors allowed open; no interlock");
        check(!purifier.isRoomClean(), "opening path immediately removes authorization");
        finish(manager, room);
        AirPurifierBlockEntity.serverTick(level, root, purifier.getBlockState(), purifier);
        check(!purifier.isRoomClean() && purifier.purifiedVolume() == 0, "outside connection destroys cleanliness: status=" + room.status() + " volume=" + room.volume() + " purified=" + purifier.purifiedVolume());
        door(level, outer, false);
        finish(manager, room);
        check(!purifier.isRoomClean(), "resealing requires purification");
        purify(level, purifier);
        check(purifier.isRoomClean(), "resealed combined volume can recover");
        purifier.setPower(0);
        check(!CleanroomEnvironment.at(level, root).clean(), "power loss immediately disables clean authorization");
        room.close();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom")
    public static void genericDoorAnimationParticipatesInRoomSeals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 3));
        level.setBlock(pos, ModBlocks.ROUND_AIRLOCK_DOOR.get().defaultBlockState(), Block.UPDATE_ALL);
        GenericDoorBlockEntity door = (GenericDoorBlockEntity) level.getBlockEntity(pos);
        check(RoomDoors.closed(level, pos), "existing generic door seals closed");
        var room = SealedRoomManager.get(level).register(pos.east(), (l, p, state) ->
                p.equals(pos.east()) ? RoomBoundaryPolicy.Cell.AIR : RoomDoors.closed(l, p) || !p.equals(pos)
                        ? RoomBoundaryPolicy.Cell.WALL : RoomBoundaryPolicy.Cell.AIR);
        finish(SealedRoomManager.get(level), room);
        check(room.status() == RoomStatus.SEALED, "closed boundary");
        door.open();
        check(!RoomDoors.closed(level, pos) && room.status() == RoomStatus.INVALIDATED,
                "opening animation removes seal before visual completion");
        room.close();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom")
    public static void cleanroomRecipeFlagRoundTripsAndGatesRuntime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ASSEMBLY_MACHINE);
        String body = """
                {"internal_name":"cleanroom_regression","duration":1,"power":10,
                 "input_items":[{"ingredient":{"item":"minecraft:iron_ingot"},"count":1}],
                 "output_items":[{"item":"minecraft:gold_ingot","count":1}],"requires_cleanroom":true}
                """;
        GenericMachineRecipe clean = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/cleanroom_regression"),
                JsonParser.parseString(body).getAsJsonObject());
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        serializer.toNetwork(buffer, clean);
        GenericMachineRecipe network = serializer.fromNetwork(clean.getId(), buffer);
        check(network != null && network.requiresCleanroom() && buffer.readableBytes() == 0, "network preserves clean demand");
        buffer.release();
        check(LegacyGenericRecipeFormat.writeLegacyRecipe(clean).get("requires_cleanroom").getAsBoolean(), "datagen preserves clean demand");
        var rule = CleanroomRecipeRules.parse(JsonParser.parseString("""
                {"recipes":["hbm_ntm_rebirth:test/cleanroom_regression"],"machines":["hbm_ntm_rebirth:machine_precass"]}
                """).getAsJsonObject());
        check(rule.matches(clean.getId(), new ResourceLocation(HbmNtm.MOD_ID, "machine_precass"))
                && !rule.matches(clean.getId(), new ResourceLocation(HbmNtm.MOD_ID, "machine_purex")), "external rule targets recipe and machine independently");
        List<Recipe<?>> before = new java.util.ArrayList<>(level.getRecipeManager().getRecipes());
        try {
            var recipes = new java.util.ArrayList<Recipe<?>>(before);
            recipes.add(clean);
            level.getRecipeManager().replaceRecipes(recipes);
            BlockPos corner = helper.absolutePos(new BlockPos(1, 2, 1));
            shell(level, corner, 5, 5, 5);
            BlockPos root = corner.offset(1, 2, 2);
            BlockPos machine = corner.offset(2, 2, 2);
            level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(machine, ModBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState(), Block.UPDATE_ALL);
            var purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
            var items = new ItemStackHandler(2);
            items.setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
            HbmEnergyStorage energy = new HbmEnergyStorage(1000);
            energy.setPower(1000);
            var blocked = run(level, clean, machine, items, energy);
            check(!blocked.didProcess() && items.getStackInSlot(0).is(Items.IRON_INGOT)
                    && items.getStackInSlot(1).isEmpty() && energy.getPower() == 1000, "unpurified recipe neither consumes nor produces");
            var manager = SealedRoomManager.get(level);
            var room = manager.register(root, CleanroomBoundary.INSTANCE);
            finish(manager, room);
            purify(level, purifier);
            check(CleanroomEnvironment.at(level, machine).clean(), "machine core reads purifier's shared room");
            check(run(level, clean, machine, items, energy).completed() && items.getStackInSlot(0).isEmpty()
                    && items.getStackInSlot(1).is(Items.GOLD_INGOT) && energy.getPower() == 990, "real runtime completes clean recipe exactly once");
            level.setBlock(machine, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            finish(manager, room);
            purify(level, purifier);
            items.setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
            check(!run(level, clean, machine, items, energy).didProcess(), "non-reader cannot use clean recipe even inside clean room");
            GenericMachineRecipe normal = serializer.fromJson(clean.getId(), JsonParser.parseString(body.replace("true", "false")).getAsJsonObject());
            recipes.remove(clean); recipes.add(normal); level.getRecipeManager().replaceRecipes(recipes);
            check(run(level, normal, machine, items, energy).completed(), "ordinary recipe on same runtime needs no clean environment");
            room.close();
        } finally { level.getRecipeManager().replaceRecipes(before); }
        helper.succeed();
    }

    private static GenericMachineRecipeRuntime.ProcessingResult run(ServerLevel level, GenericMachineRecipe recipe,
            BlockPos pos, ItemStackHandler items, HbmEnergyStorage energy) {
        return GenericMachineRecipeRuntime.update(level, recipe.getMachine(), recipe.getInternalName(), 0,
                ItemStack.EMPTY, energy, items, new int[] {0}, new int[] {1}, List.of(), List.of(),
                new GenericMachineRecipeRuntime.ProcessingFactors(1, 1), true, 1000, pos);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom")
    public static void purifierEnergyPortsAndSnapshotUseExistingLibraries(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        level.setBlock(pos, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        var purifier = (AirPurifierBlockEntity) level.getBlockEntity(pos);
        var manager = SealedRoomManager.get(level);
        BlockPos wire = pos.west();
        level.setBlock(wire, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        for (int i = 0; i < 3; i++) {
            purifier.refreshEnergyNode();
            com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);
            AirPurifierBlockEntity.serverTick(level, pos, purifier.getBlockState(), purifier);
        }
        check(purifier.getPowerNet() != null, "purifier joins actual red cable network");
        long left = purifier.getPowerNet().sendPowerDiode(500);
        check(left == 0 && purifier.getPower() == 500, "Energy MK2 registered receiver accepts delivered HE");
        var fe = purifier.getCapability(ForgeCapabilities.ENERGY, Direction.SOUTH).orElseThrow(AssertionError::new);
        check(fe.receiveEnergy(100, true) == 100 && purifier.getPower() == 500, "FE simulation has no side effects");
        check(fe.receiveEnergy(100, false) == 100 && purifier.getPower() == 600 && fe.extractEnergy(1, false) == 0,
                "FE is one-to-one input only");
        var clientCopy = new AirPurifierBlockEntity(pos, purifier.getBlockState());
        FriendlyByteBuf packet = new FriendlyByteBuf(Unpooled.buffer());
        purifier.serializeLegacyBufPacket(packet);
        clientCopy.deserializeLegacyBufPacket(packet);
        check(clientCopy.getPower() == 600 && packet.readableBytes() == 0, "existing binary state path delivers power and room UI state");
        packet.release();
        check(clientCopy.getClientSyncTag().equals(purifier.getClientSyncTag()), "initial chunk tag and ongoing packet state agree");
        purifier.onChunkUnloaded();
        check(!purifier.isRoomClean() && manager.at(pos, CleanroomBoundary.INSTANCE).isEmpty(), "unload removes environment provider");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroom")
    public static void externalCleanroomDatapackRulesReloadWithoutChangingRecipe(GameTestHelper helper) throws Exception {
        var type = CleanroomRecipeRules.class;
        var field = type.getDeclaredField("rules");
        field.setAccessible(true);
        Object before = field.get(null);
        var apply = type.getDeclaredMethod("apply", java.util.Map.class,
                net.minecraft.server.packs.resources.ResourceManager.class, net.minecraft.util.profiling.ProfilerFiller.class);
        apply.setAccessible(true);
        var id = new ResourceLocation(HbmNtm.MOD_ID, "test/external");
        var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ASSEMBLY_MACHINE);
        var recipe = serializer.fromJson(id, JsonParser.parseString("""
                {"duration":1,"power":10,"output_items":[{"item":"minecraft:iron_ingot"}]}
                """).getAsJsonObject());
        BlockState reader = ModBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState();
        BlockState other = ModBlocks.MACHINE_CHEMICAL_PLANT.get().defaultBlockState();
        try {
            var rule = JsonParser.parseString("""
                    {"recipes":["hbm_ntm_rebirth:test/external"],"machines":["hbm_ntm_rebirth:machine_assembly_machine"]}
                    """);
            apply.invoke(new CleanroomRecipeRules(), java.util.Map.of(id, rule),
                    helper.getLevel().getServer().getResourceManager(), net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
            check(!recipe.requiresCleanroom() && CleanroomRecipeRules.required(recipe, reader)
                    && !CleanroomRecipeRules.required(recipe, other), "loaded external rules add per-machine requirement without changing recipe");
            check(!CleanroomRecipeRules.permits(helper.getLevel(), null, recipe), "legacy no-position caller cannot bypass external machine-scoped requirement");
            apply.invoke(new CleanroomRecipeRules(), java.util.Map.of(),
                    helper.getLevel().getServer().getResourceManager(), net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
            check(!CleanroomRecipeRules.required(recipe, reader), "reload replaces removed rules instead of accumulating stale requirements");
        } finally { field.set(null, before); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom")
    public static void multiplePurifiersSplitRoomsAndUnloadIndependently(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(1, 2, 1));
        shell(level, corner, 7, 5, 5);
        BlockPos left = corner.offset(1, 2, 2);
        BlockPos right = corner.offset(5, 2, 2);
        level.setBlock(left, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(right, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        var first = (AirPurifierBlockEntity) level.getBlockEntity(left);
        var second = (AirPurifierBlockEntity) level.getBlockEntity(right);
        var manager = SealedRoomManager.get(level);
        var a = manager.register(left, CleanroomBoundary.INSTANCE);
        var b = manager.register(right, CleanroomBoundary.INSTANCE);
        finish(manager, a); finish(manager, b);
        purify(level, first); purify(level, second);
        check(CleanroomEnvironment.isClean(level, left) && CleanroomEnvironment.isClean(level, right), "multiple providers can serve one connected volume");
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) {
            level.setBlock(corner.offset(3, y, z), ModBlocks.CONCRETE.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        finish(manager, a); finish(manager, b);
        check(!a.contains(right) && !b.contains(left), "partition splits roots into distinct room membership");
        purify(level, first); purify(level, second);
        level.removeBlock(left, false);
        finish(manager, b);
        purify(level, second);
        check(CleanroomEnvironment.isClean(level, right) && !CleanroomEnvironment.isClean(level, left), "removing one provider cannot remove another room");
        SealedRoomManager.chunkChanged(level, new net.minecraft.world.level.ChunkPos(right));
        check(!second.isRoomClean(), "chunk transition invalidates clean authority");
        finish(manager, b); purify(level, second);
        SealedRoomManager.invalidateAll();
        check(!second.isRoomClean(), "tag reload invalidates cached boundary results");
        a.close(); b.close();
        helper.succeed();
    }
    private static void shell(ServerLevel level, BlockPos corner, int sx, int sy, int sz) {
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == sx - 1 || y == sy - 1 || z == sz - 1;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }
    private static void door(ServerLevel level, BlockPos pos, boolean open) {
        if (!level.getBlockState(pos).is(ModBlocks.SLIDING_SEAL_DOOR.get())) {
            BlockState base = ModBlocks.SLIDING_SEAL_DOOR.get().defaultBlockState().setValue(GenericDoorBlock.FACING, Direction.EAST);
            level.setBlock(pos, base, Block.UPDATE_CLIENTS);
            var block = (GenericDoorBlock) base.getBlock();
            com.hbm.ntm.multiblock.MultiblockHelper.fillOffsets(level, pos, block.getMultiblockLayout(base, level, pos).offsets());
        }
        GenericDoorBlockEntity door = (GenericDoorBlockEntity) level.getBlockEntity(pos);
        var tag = door.saveWithoutMetadata();
        tag.putByte("state", open ? GenericDoorBlockEntity.STATE_OPEN : GenericDoorBlockEntity.STATE_CLOSED);
        door.load(tag);
    }
    private static void finish(SealedRoomManager manager, SealedRoomManager.Handle room) {
        CleanroomAsyncTestSupport.finish(manager, java.util.List.of(room));
    }
    private static void purify(ServerLevel level, AirPurifierBlockEntity purifier) {
        purifier.setPower(10_000);
        for (int i = 0; i < 10; i++) AirPurifierBlockEntity.serverTick(level, purifier.getBlockPos(), purifier.getBlockState(), purifier);
    }
}
