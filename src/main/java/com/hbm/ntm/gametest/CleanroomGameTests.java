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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void solderingPrecassAndEuvUseDesignatedRecipeEnvironment(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        long beforeTime = level.getGameTime();
        List<Recipe<?>> beforeRecipes = new java.util.ArrayList<>(level.getRecipeManager().getRecipes());
        SealedRoomManager.Handle room = null;
        try {
            var solderSerializer = new com.hbm.ntm.recipe.SolderingStationRecipe.Serializer();
            var solderId = new ResourceLocation(HbmNtm.MOD_ID, "test/clean_soldering");
            String solderBody = """
                    {"toppings":[{"ingredient":{"item":"minecraft:iron_ingot"},"count":1}],
                     "pcb":[],"solder":[],"output":{"item":"minecraft:gold_ingot"},
                     "duration":1,"consumption":10,"source_order":-100,"requires_cleanroom":true}
                    """;
            var cleanSolder = solderSerializer.fromJson(solderId,
                    JsonParser.parseString(solderBody.replace("\"duration\":1", "\"duration\":2")).getAsJsonObject());
            var normalSolder = solderSerializer.fromJson(solderId,
                    JsonParser.parseString(solderBody.replace("true", "false")).getAsJsonObject());
            FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
            try {
                solderSerializer.toNetwork(data, cleanSolder);
                var copy = solderSerializer.fromNetwork(solderId, data);
                check(copy != null && copy.requiresCleanroom() && data.readableBytes() == 0,
                        "soldering recipe synchronizes cleanroom flag");
            } finally { data.release(); }
            String genericBody = """
                    {"internal_name":"clean_three_machine","duration":1,"power":10,
                     "input_items":[{"ingredient":{"item":"minecraft:iron_ingot"},"count":1}],
                     "output_items":[{"item":"minecraft:gold_ingot"}],"requires_cleanroom":true}
                    """;
            var precassRecipe = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PRECASS).fromJson(
                    new ResourceLocation(HbmNtm.MOD_ID, "test/clean_precass"),
                    JsonParser.parseString(genericBody.replace("\"duration\":1", "\"duration\":2")).getAsJsonObject());
            var euvRecipe = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.EUV_LITHOGRAPHY).fromJson(
                    new ResourceLocation(HbmNtm.MOD_ID, "test/clean_euv"), JsonParser.parseString(genericBody).getAsJsonObject());
            var recipes = new java.util.ArrayList<Recipe<?>>(beforeRecipes);
            recipes.add(cleanSolder); recipes.add(precassRecipe); recipes.add(euvRecipe);
            level.getRecipeManager().replaceRecipes(recipes);
            BlockPos corner = helper.absolutePos(new BlockPos(1, 150, 1));
            shell(level, corner, 5, 5, 5);
            BlockPos root = corner.offset(1, 2, 1);
            BlockPos solderPos = corner.offset(2, 2, 1);
            BlockPos precassPos = corner.offset(1, 2, 2);
            BlockPos euvPos = corner.offset(2, 2, 2);
            level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(solderPos, ModBlocks.MACHINE_SOLDERING_STATION.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(precassPos, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(euvPos, ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState(), Block.UPDATE_ALL);
            var solder = (com.hbm.ntm.blockentity.SolderingStationBlockEntity) level.getBlockEntity(solderPos);
            var precass = (com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity) level.getBlockEntity(precassPos);
            var euv = (com.hbm.ntm.blockentity.EuvLithographyBlockEntity) level.getBlockEntity(euvPos);
            for (BlockPos pos : List.of(solderPos, precassPos, euvPos))
                check(level.getBlockState(pos).is(CleanroomEnvironment.READERS), "all three registered readers");
            var selection = new net.minecraft.nbt.CompoundTag();
            selection.putString("Selection", euvRecipe.getInternalName());
            euv.load(selection);
            solder.getItems().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
            solder.setPower(1000);
            precass.setSelectedRecipe(precassRecipe.getInternalName());
            precass.getItems().setStackInSlot(4, new ItemStack(Items.IRON_INGOT));
            precass.setPower(1000);
            com.hbm.ntm.blockentity.SolderingStationBlockEntity.serverTick(level, solderPos, solder.getBlockState(), solder);
            com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity.serverTick(level, precassPos, precass.getBlockState(), precass);
            check(solder.getPower() == 1000 && solder.getItems().getStackInSlot(0).is(Items.IRON_INGOT)
                    && solder.getItems().getStackInSlot(6).isEmpty(), "unclean soldering consumes nothing");
            check(precass.getPower() == 1000 && precass.getItems().getStackInSlot(4).is(Items.IRON_INGOT)
                    && precass.getItems().getStackInSlot(13).isEmpty(), "unclean precass consumes nothing");
            check(!euv.permitsSelectedRecipeEnvironment(), "unclean EUV selected recipe cannot start");
            var warnings = List.of(new com.hbm.ntm.menu.CleanroomWarningSlot(euv, euv::needsCleanroomIndicator),
                    new com.hbm.ntm.menu.CleanroomWarningSlot(precass, precass::needsCleanroomIndicator),
                    new com.hbm.ntm.menu.CleanroomWarningSlot(solder, solder::needsCleanroomIndicator));
            check(warnings.stream().allMatch(w -> w.visible() && w.tooltipKey().endsWith(".unavailable")),
                    "all three menus warn outside a verified room");
            var manager = SealedRoomManager.get(level);
            room = manager.register(root, CleanroomBoundary.INSTANCE);
            finish(manager, room);
            var purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
            purify(level, purifier);
            check(euv.cleanroomEnvironment().clean() && !euv.permitsSelectedRecipeEnvironment(),
                    "display reaches full before EUV can start");
            check(warnings.stream().allMatch(w -> w.visible() && w.tooltipKey().endsWith(".purifying")),
                    "warning lasts through the refill tick");
            com.hbm.ntm.blockentity.SolderingStationBlockEntity.serverTick(level, solderPos, solder.getBlockState(), solder);
            check(solder.getProgress() == 0 && solder.getPower() == 1000 && solder.getItems().getStackInSlot(0).is(Items.IRON_INGOT),
                    "soldering cannot pay on the refill tick");
            // Production samples the low before this tick's purifier contribution. Start on the first fully clean tick.
            CleanroomAsyncTestSupport.tick(level, purifier);
            check(euv.permitsSelectedRecipeEnvironment() && CleanroomEnvironment.cycleSample(precass, null).fraction() == 1,
                    "first fully clean tick grants both recipe gates");
            check(warnings.stream().noneMatch(w -> w.visible()), "clean room hides all warnings");
            com.hbm.ntm.blockentity.SolderingStationBlockEntity.serverTick(level, solderPos, solder.getBlockState(), solder);
            com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity.serverTick(level, precassPos, precass.getBlockState(), precass);
            check(solder.getProgress() == 1 && precass.getProgress() == .5, "both designated recipes halfway");
            var chunk = new net.minecraft.world.level.ChunkPos(root);
            SealedRoomManager.chunkUnloaded(level, chunk);
            try {
                for (int step = 0; step < 3; step++) {
                    if (step == 1) SealedRoomManager.chunkLoaded(level, chunk);
                    if (step == 2) finish(manager, room);
                    CleanroomAsyncTestSupport.advance(level, 1);
                    check(!euv.permitsSelectedRecipeEnvironment(), "pending proof cannot run EUV");
                    if (step == 0) check(warnings.stream().allMatch(w -> w.visible() && w.tooltipKey().endsWith(".waiting")),
                            "unload warns of pending verification");
                    com.hbm.ntm.blockentity.SolderingStationBlockEntity.serverTick(level, solderPos, solder.getBlockState(), solder);
                    com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity.serverTick(level, precassPos, precass.getBlockState(), precass);
                    check(solder.getProgress() == 1 && precass.getProgress() == .5
                            && solder.getPower() == 990 && precass.getPower() == 990
                            && solder.getItems().getStackInSlot(0).is(Items.IRON_INGOT)
                            && precass.getItems().getStackInSlot(4).isEmpty()
                            && precass.getItems().getStackInSlot(13).isEmpty(),
                            "rechecking preserves paid precass work without any additional charge at step " + step);
                }
            } finally { SealedRoomManager.chunkLoaded(level, chunk); }
            CleanroomAsyncTestSupport.tick(level, purifier);
            com.hbm.ntm.blockentity.SolderingStationBlockEntity.serverTick(level, solderPos, solder.getBlockState(), solder);
            com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity.serverTick(level, precassPos, precass.getBlockState(), precass);
            check(solder.getItems().getStackInSlot(0).isEmpty() && solder.getItems().getStackInSlot(6).is(Items.GOLD_INGOT)
                    && solder.getPower() == 980, "100 percent soldering completes actual ticker");
            check(precass.getItems().getStackInSlot(4).isEmpty() && precass.getItems().getStackInSlot(13).is(Items.GOLD_INGOT)
                    && precass.getPower() == 980, "100 percent precass completes actual ticker");
            purifier.setPower(0);
            check(!euv.permitsSelectedRecipeEnvironment(), "EUV cannot reuse powered authority after outage");
            recipes.remove(cleanSolder); recipes.add(normalSolder);
            var normalPrecass = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PRECASS).fromJson(
                    precassRecipe.getId(), JsonParser.parseString(genericBody.replace("true", "false")).getAsJsonObject());
            var normalEuv = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.EUV_LITHOGRAPHY).fromJson(
                    euvRecipe.getId(), JsonParser.parseString(genericBody.replace("true", "false")).getAsJsonObject());
            recipes.remove(precassRecipe); recipes.add(normalPrecass);
            recipes.remove(euvRecipe); recipes.add(normalEuv);
            level.getRecipeManager().replaceRecipes(recipes);
            solder.getItems().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
            precass.getItems().setStackInSlot(4, new ItemStack(Items.IRON_INGOT));
            com.hbm.ntm.blockentity.SolderingStationBlockEntity.serverTick(level, solderPos, solder.getBlockState(), solder);
            com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity.serverTick(level, precassPos, precass.getBlockState(), precass);
            check(solder.getItems().getStackInSlot(6).getCount() == 2 && solder.getPower() == 970,
                    "ordinary soldering unaffected by environment");
            check(precass.getItems().getStackInSlot(13).getCount() == 2 && precass.getPower() == 970,
                    "ordinary precass unaffected by environment");
            check(euv.permitsSelectedRecipeEnvironment(), "ordinary EUV selected recipe needs no cleanroom");
            check(warnings.stream().noneMatch(w -> w.visible()), "ordinary recipes never report a cleanroom fault");
            helper.succeed();
        } finally {
            if (room != null) room.close();
            level.getRecipeManager().replaceRecipes(beforeRecipes);
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(beforeTime);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void roomScanBudgetsHeightAndUnloadedFailClosed(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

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

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void concreteRoomsDetectNativeChunkMutationAndInteriorMachines(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(1, 2, 1));
        shell(level, corner, 5, 5, 5);
        BlockPos root = corner.offset(2, 2, 2);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(root.east(), ModBlocks.CRATE_IRON.get().defaultBlockState(), Block.UPDATE_ALL);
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
        for (var allowed : java.util.List.of(ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get(), ModBlocks.CRATE_DESH.get())) {
            for (var variant : allowed.getStateDefinition().getPossibleStates()) {
                level.setBlock(wall, variant, Block.UPDATE_ALL);
                check(CleanroomBoundary.INSTANCE.classify(level, wall, level.getBlockState(wall)).sealed(),
                        "new shell equipment seals in every state: " + variant);
            }
            finish(manager, room);
            check(room.status() == RoomStatus.SEALED && room.volume() == 25,
                    "paintable pneumatic tube and Desh crate seal actual shell: " + allowed);
        }
        for (var interiorOnly : java.util.List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.CRATE_STEEL.get())) {
            level.setBlock(wall, interiorOnly.defaultBlockState(), Block.UPDATE_ALL);
            check(!CleanroomBoundary.INSTANCE.classify(level, wall, level.getBlockState(wall)).sealed(),
                    "other pneumatic tubes and crates remain interior only: " + interiorOnly);
        }
        level.setBlock(wall, ModBlocks.CRATE_DESH.get().defaultBlockState(), Block.UPDATE_ALL);
        finish(manager, room);
        check(room.status() == RoomStatus.SEALED, "Desh crate restores seal after unapproved replacements");
        CleanroomAsyncTestSupport.purify(level, purifier);
        check(purifier.isRoomClean(), "powered purifier creates clean environment");
        purifier.getCapability(ForgeCapabilities.ENERGY, Direction.DOWN).ifPresent(energy ->
                check(!energy.canExtract(), "purifier receives but never exports stored energy"));
        level.setBlock(wall, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        check(!CleanroomEnvironment.at(level, root).clean(), "dirty topology cannot keep cached clean authority");
        room.close();
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void airlockDoorsMayBothOpenAndLoseCleanliness(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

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
        CleanroomAsyncTestSupport.advance(level, 40);
        AirPurifierBlockEntity.serverTick(level, root, purifier.getBlockState(), purifier);
        check(!purifier.isRoomClean() && purifier.cleanlinessPercent() == 0, "outside connection destroys cleanliness: status=" + room.status() + " volume=" + room.volume() + " purified=" + purifier.purifiedVolume());
        door(level, outer, false);
        finish(manager, room);
        check(!purifier.isRoomClean(), "resealing requires a new paid operation");
        purify(level, purifier);
        check(purifier.isRoomClean(), "resealed combined volume can recover");
        purifier.setPower(0);
        check(!CleanroomEnvironment.at(level, root).clean(), "power loss immediately disables clean authorization");
        room.close();
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void genericDoorAnimationParticipatesInRoomSeals(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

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

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void cleanroomRecipeFlagRoundTripsAndGatesRuntime(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        ServerLevel level = helper.getLevel();
        var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PRECASS);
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
            level.setBlock(machine, ModBlocks.MACHINE_PRECASS.get().defaultBlockState(), Block.UPDATE_ALL);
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
            check(!run(level, clean, machine, items, energy).didProcess() && items.getStackInSlot(0).is(Items.IRON_INGOT)
                    && items.getStackInSlot(1).isEmpty() && energy.getPower() == 1000,
                    "generic recipe stays free on the refill tick");
            CleanroomAsyncTestSupport.tick(level, purifier);
            check(run(level, clean, machine, items, energy).completed() && items.getStackInSlot(0).isEmpty()
                    && items.getStackInSlot(1).is(Items.GOLD_INGOT) && energy.getPower() == 990, "real runtime completes clean recipe exactly once");
            level.setBlock(machine, ModBlocks.CRATE_IRON.get().defaultBlockState(), Block.UPDATE_ALL);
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

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    private static GenericMachineRecipeRuntime.ProcessingResult run(ServerLevel level, GenericMachineRecipe recipe,
            BlockPos pos, ItemStackHandler items, HbmEnergyStorage energy) {
        return GenericMachineRecipeRuntime.update(level, recipe.getMachine(), recipe.getInternalName(), 0,
                ItemStack.EMPTY, energy, items, new int[] {0}, new int[] {1}, List.of(), List.of(),
                new GenericMachineRecipeRuntime.ProcessingFactors(1, 1), true, 1000, pos);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void purifierEnergyPortsAndSnapshotUseExistingLibraries(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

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
        check(fe.getMaxEnergyStored() == 80_000 && purifier.getMaxPower() == 80_000,
                "nominal capacity funds the eight-second AIR reserve at the purification rate");
        check(fe.receiveEnergy(100_000, true) == 79_400 && purifier.getPower() == 600,
                "FE simulation honors remaining nominal capacity");
        check(purifier.getPowerNet().sendPowerDiode(100_000) == 20_600 && purifier.getPower() == 80_000,
                "MK2 fills to nominal capacity");

        var oldSave = purifier.saveWithoutMetadata();
        oldSave.getCompound("Energy").putLong("Power", 262_144_000);
        purifier.load(oldSave);
        check(purifier.getPower() == 262_144_000 && fe.getMaxEnergyStored() == 262_144_000
                        && fe.receiveEnergy(100, true) == 0 && fe.receiveEnergy(100, false) == 0
                        && purifier.getPowerNet().sendPowerDiode(100) == 100,
                "valid old reserve is restored without reopening input above nominal capacity");
        purifier.setPower(100_000);
        clientCopy.load(purifier.saveWithoutMetadata());
        check(clientCopy.getPower() == 100_000 && clientCopy.getMaxPower() == 100_000,
                "partially spent old charge survives another save");
        purifier.setPower(95_000);
        clientCopy.handleClientSyncTag(purifier.getClientSyncTag());
        check(clientCopy.getPower() == 95_000 && clientCopy.getMaxPower() == 95_000,
                "client displays remaining over-capacity charge");
        purifier.setPower(79_500);
        check(fe.getMaxEnergyStored() == 80_000 && fe.receiveEnergy(1_000, false) == 500
                        && purifier.getPowerNet().sendPowerDiode(1_000) == 1_000,
                "only the nominal capacity can be refilled after old charge is spent");
        // Intake -> actual AIR pipe network -> purifier input buffer, outside an enclosure so no air is consumed.
        for(int x=1;x<=3;x++) {
            BlockPos pipePos=pos.east(x);
            level.setBlock(pipePos,ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(),Block.UPDATE_ALL);
            ((com.hbm.ntm.blockentity.FluidPipeBlockEntity)level.getBlockEntity(pipePos)).setFluidType(com.hbm.ntm.fluid.HbmFluids.AIR);
        }
        BlockPos intakePos=pos.east(4);
        level.setBlock(intakePos,ModBlocks.legacyBlock("machine_intake").get().defaultBlockState().setValue(
                com.hbm.ntm.block.HorizontalMachineBlock.FACING,Direction.WEST),Block.UPDATE_ALL);
        var intake=(com.hbm.ntm.blockentity.IntakeBlockEntity)level.getBlockEntity(intakePos);
        for(int t=0;t<40;t++) {
            CleanroomAsyncTestSupport.advance(level,1);
            intake.setPower(intake.getMaxPower());
            AirPurifierBlockEntity.serverTick(level,pos,purifier.getBlockState(),purifier);
            com.hbm.ntm.blockentity.IntakeBlockEntity.serverTick(level,intakePos,intake.getBlockState(),intake);
            com.hbm.ntm.fluid.HbmFluidNodespace.tick(level);
        }
        check(purifier.getCompressedAirTank().getFill()==8000,"actual intake and AIR ducts fill purifier to8000mB");
        purifier.onChunkUnloaded();
        check(!purifier.isRoomClean() && manager.at(pos, CleanroomBoundary.INSTANCE).isEmpty(), "unload removes environment provider");
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void externalCleanroomDatapackRulesReloadWithoutChangingRecipe(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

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
            var solderId = new ResourceLocation(HbmNtm.MOD_ID, "test/external_solder");
            var solder = new com.hbm.ntm.recipe.SolderingStationRecipe.Serializer().fromJson(solderId,
                    JsonParser.parseString("""
                            {"toppings":[],"pcb":[],"solder":[],"output":{"item":"minecraft:iron_ingot"},
                             "duration":1,"consumption":10}
                            """).getAsJsonObject());
            var solderRule = JsonParser.parseString("""
                    {"recipes":["hbm_ntm_rebirth:test/external_solder"],"machines":["hbm_ntm_rebirth:machine_soldering_station"]}
                    """);
            apply.invoke(new CleanroomRecipeRules(), java.util.Map.of(id, rule, solderId, solderRule),
                    helper.getLevel().getServer().getResourceManager(), net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
            var solderState = ModBlocks.MACHINE_SOLDERING_STATION.get().defaultBlockState();
            check(!solder.requiresCleanroom() && CleanroomRecipeRules.required(solder, solderState)
                    && !CleanroomRecipeRules.required(solder, reader), "dedicated soldering recipe uses machine-scoped external rules");
            apply.invoke(new CleanroomRecipeRules(), java.util.Map.of(),
                    helper.getLevel().getServer().getResourceManager(), net.minecraft.util.profiling.InactiveProfiler.INSTANCE);
            check(!CleanroomRecipeRules.required(recipe, reader), "reload replaces removed rules instead of accumulating stale requirements");
            check(!CleanroomRecipeRules.required(solder, solderState), "reload removes dedicated soldering demand");
        } finally { field.set(null, before); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroom", timeoutTicks = 1000000)
    public static void multiplePurifiersSplitRoomsAndUnloadIndependently(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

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

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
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
        CleanroomAsyncTestSupport.purify(level, purifier);
    }
}
