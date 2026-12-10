package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.ability.ToolAbilityConfiguration;
import com.hbm.ntm.ability.ToolAreaAbilities;
import com.hbm.ntm.ability.ToolHarvestAbilities;
import com.hbm.ntm.ability.ToolPreset;
import com.hbm.ntm.item.HbmAbilityToolItem;
import com.hbm.ntm.menu.ToolAbilityMenu;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Actual registered SA pickaxe, native player game mode and Forge break-event dispatch. */
@PrefixGameTestTemplate(false)
public final class AbilityAreaGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFlatNorthFace(GameTestHelper helper) { verifySaArea(helper, Direction.NORTH); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFlatSouthFace(GameTestHelper helper) { verifySaArea(helper, Direction.SOUTH); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFlatWestFace(GameTestHelper helper) { verifySaArea(helper, Direction.WEST); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFlatEastFace(GameTestHelper helper) { verifySaArea(helper, Direction.EAST); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFlatUpFace(GameTestHelper helper) { verifySaArea(helper, Direction.UP); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFlatDownFace(GameTestHelper helper) { verifySaArea(helper, Direction.DOWN); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeCubicNativeBreak(GameTestHelper helper) { verifySaArea(helper, null); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saFlatUsesCurrentNeighborHitFaceForNativeOrigin(GameTestHelper helper) {
        verifySaArea(helper, Direction.NORTH, false, false, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saFlatWestUsesCurrentBodyYawBeforeHeadAndPreviousCatchUp(GameTestHelper helper) {
        verifySaArea(helper, Direction.WEST, false, false, false, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saFlatEastUsesCurrentBodyYawBeforeHeadAndPreviousCatchUp(GameTestHelper helper) {
        verifySaArea(helper, Direction.EAST, false, false, false, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void lowestPriorityBreakCancellationPreventsAllSaHarvest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(6, 6, 6));
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            previous.put(pos.immutable(), level.getBlockState(pos));
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        }
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SaCancel"));
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.SCHRABIDIUM_PICKAXE.get());
        HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
        ToolAbilityConfiguration config = new ToolAbilityConfiguration();
        config.presets().add(new ToolPreset(ToolAreaAbilities.HAMMER, 0, ToolHarvestAbilities.NONE, 0));
        tool.setConfiguration(stack, config);
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.setPos(center.getX() + 0.5D, center.getY() - player.getEyeHeight() + 0.5D, center.getZ() - 3.5D);
        player.setYRot(0.0F); player.setYHeadRot(0.0F); player.setXRot(0.0F); player.setOldPosAndRot();
        int[] canceled = {0};
        java.util.function.Consumer<BlockEvent.BreakEvent> veto = event -> {
            if (event.getLevel() == level && event.getPlayer() == player && event.getPos().equals(center)) {
                canceled[0]++;
                event.setCanceled(true);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, BlockEvent.BreakEvent.class, veto);
        try {
            boolean result = player.gameMode.destroyBlock(center);
            for (BlockPos pos : previous.keySet()) {
                if (!level.getBlockState(pos).is(Blocks.STONE)) {
                    throw new AssertionError("LOWEST Forge veto must precede all SA area mutations: " + pos);
                }
            }
            if (result || canceled[0] != 1 || stack.getDamageValue() != 0) {
                throw new AssertionError("LOWEST veto must reject native origin exactly once and consume nothing: result="
                        + result + " callbacks=" + canceled[0] + " damage=" + stack.getDamageValue());
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(veto);
            previous.forEach((pos, state) -> level.setBlock(pos, state, 2));
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeCreativeAreaConsumesNoDurability(GameTestHelper helper) {
        verifySaArea(helper, null, true, false);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saPickaxeFinalDurabilityStopsExtrasAndRetainsOrigin(GameTestHelper helper) {
        verifySaArea(helper, null, false, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void recursionRechecksOriginAfterRealBreakCallback(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(6, 6, 6));
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            previous.put(pos.immutable(), level.getBlockState(pos));
            level.setBlock(pos, Blocks.DIAMOND_ORE.defaultBlockState(), 2);
        }
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SaRecursive"));
        player.setGameMode(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.SCHRABIDIUM_PICKAXE.get());
        HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
        ToolAbilityConfiguration config = new ToolAbilityConfiguration();
        config.presets().add(new ToolPreset(ToolAreaAbilities.RECURSION, 0, ToolHarvestAbilities.NONE, 0));
        tool.setConfiguration(stack, config);
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        player.setPos(center.getX() + 0.5D, center.getY() - player.getEyeHeight() + 0.5D, center.getZ() - 3.5D);
        player.setYRot(0.0F); player.setYHeadRot(0.0F); player.setXRot(0.0F); player.setOldPosAndRot();
        boolean[] changed = {false};
        java.util.function.Consumer<BlockEvent.BreakEvent> callback = event -> {
            if (event.getLevel() == level && event.getPlayer() == player && !event.getPos().equals(center) && !changed[0]) {
                changed[0] = true;
                level.setBlock(center, Blocks.DIRT.defaultBlockState(), 2);
            }
        };
        MinecraftForge.EVENT_BUS.addListener(callback);
        try {
            player.gameMode.destroyBlock(center);
            int removed = 0;
            for (BlockPos pos : previous.keySet()) if (level.getBlockState(pos).isAir()) removed++;
            if (!changed[0] || removed != 1 || !level.getBlockState(center).is(Blocks.DIRT)) {
                throw new AssertionError("recursive candidates must re-read changed origin, changed=" + changed[0]
                        + " removed=" + removed + " origin=" + level.getBlockState(center));
            }
        } finally {
            MinecraftForge.EVENT_BUS.unregister(callback);
            previous.forEach((pos, state) -> level.setBlock(pos, state, 2));
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void silkAreaRetainsLegacyExplicitPickaxeTierGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(6, 6, 6));
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            previous.put(pos.immutable(), level.getBlockState(pos));
        }
        try {
            for (boolean sufficientTier : new boolean[] {false, true}) {
                for (BlockPos pos : previous.keySet()) level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 2);
                FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SilkTier"));
                player.setGameMode(GameType.SURVIVAL);
                ItemStack stack = new ItemStack(sufficientTier ? ModItems.SCHRABIDIUM_PICKAXE.get() : ModItems.DESH_PICKAXE.get());
                HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
                ToolAbilityConfiguration config = new ToolAbilityConfiguration();
                config.presets().add(new ToolPreset(ToolAreaAbilities.HAMMER, 0, ToolHarvestAbilities.SILK, 0));
                tool.setConfiguration(stack, config);
                player.setItemSlot(EquipmentSlot.MAINHAND, stack);
                player.setPos(center.getX() + 0.5D, center.getY() - player.getEyeHeight() + 0.5D, center.getZ() - 3.5D);
                player.setYRot(0.0F); player.setYHeadRot(0.0F); player.setXRot(0.0F); player.setOldPosAndRot();
                player.gameMode.destroyBlock(center);
                int removed = 0;
                for (BlockPos pos : previous.keySet()) if (level.getBlockState(pos).isAir()) removed++;
                // Source extra-block Forge gate is independent from SILK's permissive ability-entry check.
                // onBlockStartBreak routes the reference through breakExtraBlock and the same Forge gate too.
                int expected = sufficientTier ? 27 : 0;
                if (removed != expected) throw new AssertionError("SILK explicit pickaxe tier gate sufficient="
                        + sufficientTier + " removed=" + removed + "/" + expected);
                player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        } finally {
            previous.forEach((pos, state) -> level.setBlock(pos, state, 2));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "abilitySaArea")
    public static void saAreaMenuSaveRetainsSelectedPresetAndToolLevel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SaMenu"));
        ItemStack stack = new ItemStack(ModItems.SCHRABIDIUM_PICKAXE.get());
        stack.getOrCreateTag().putString("menuSentinel", "preserve");
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        ToolAbilityMenu menu = new ToolAbilityMenu(1, player.getInventory(), InteractionHand.MAIN_HAND);
        player.containerMenu = menu;
        try {
            ToolAbilityConfiguration draft = new ToolAbilityConfiguration();
            draft.presets().add(new ToolPreset(ToolAreaAbilities.HAMMER, 0, ToolHarvestAbilities.NONE, 0));
            draft.presets().add(new ToolPreset(ToolAreaAbilities.HAMMER_FLAT, 1, ToolHarvestAbilities.SILK, 0));
            draft.setCurrentPreset(1);
            CompoundTag payload = new CompoundTag(); draft.writeToNBT(payload);
            if (!menu.canReceiveTypedMenuAction(player, HbmNetworkActions.TOOL_ABILITY_CONFIG, 0, payload)) {
                throw new AssertionError("SA active native menu must accept its typed configuration action");
            }
            menu.handleTypedMenuAction(player, HbmNetworkActions.TOOL_ABILITY_CONFIG, 0, payload);
            ToolAbilityConfiguration saved = ((HbmAbilityToolItem) stack.getItem()).getConfiguration(stack);
            ToolPreset active = saved.getActivePreset();
            if (saved.currentPreset() != 1 || saved.presets().size() != 2
                    || active.areaAbility != ToolAreaAbilities.HAMMER_FLAT || active.areaAbilityLevel != 1
                    || active.harvestAbility != ToolHarvestAbilities.SILK
                    || !"preserve".equals(stack.getTag().getString("menuSentinel"))) {
                throw new AssertionError("SA native menu configuration must preserve selected flat level and unrelated NBT");
            }
            draft.getActivePreset().areaAbilityLevel = 99;
            payload = new CompoundTag(); draft.writeToNBT(payload);
            menu.handleTypedMenuAction(player, HbmNetworkActions.TOOL_ABILITY_CONFIG, 0, payload);
            if (((HbmAbilityToolItem) stack.getItem()).getConfiguration(stack).getActivePreset().areaAbilityLevel != 1) {
                throw new AssertionError("SA native menu must clamp over-level submissions to source tool maximum 1");
            }
        } finally {
            player.containerMenu = player.inventoryMenu;
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    private static void verifySaArea(GameTestHelper helper, Direction face) {
        verifySaArea(helper, face, false, false);
    }

    private static void verifySaArea(GameTestHelper helper, Direction face, boolean creative, boolean finalDurability) {
        verifySaArea(helper, face, creative, finalDurability, false);
    }

    private static void verifySaArea(GameTestHelper helper, Direction face, boolean creative, boolean finalDurability,
                                     boolean neighborHit) {
        verifySaArea(helper, face, creative, finalDurability, neighborHit, false);
    }

    private static void verifySaArea(GameTestHelper helper, Direction face, boolean creative, boolean finalDurability,
                                     boolean neighborHit, boolean staleHeadAndPrevious) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(6, 6, 6));
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SaArea"));
        player.setGameMode(creative ? GameType.CREATIVE : GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ModItems.SCHRABIDIUM_PICKAXE.get());
        if (finalDurability) stack.setDamageValue(stack.getMaxDamage() - 1);
        HbmAbilityToolItem tool = (HbmAbilityToolItem) stack.getItem();
        ToolAbilityConfiguration config = new ToolAbilityConfiguration();
        config.presets().add(new ToolPreset(face == null ? ToolAreaAbilities.HAMMER : ToolAreaAbilities.HAMMER_FLAT,
                1, ToolHarvestAbilities.NONE, 0));
        tool.setConfiguration(stack, config);
        player.setItemSlot(EquipmentSlot.MAINHAND, stack);
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        try {
            // Clear only the finite fixture volume, preserving every original state for finally.
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -4, -4), origin.offset(4, 4, 4))) {
                previous.put(pos.immutable(), level.getBlockState(pos));
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
            int expected = 0;
            for (int x = -2; x <= 2; x++) {
                for (int y = -2; y <= 2; y++) {
                    for (int z = -2; z <= 2; z++) {
                        if (face == null || inPlane(face, x, y, z)) {
                            level.setBlock(origin.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
                            expected++;
                        }
                    }
                }
            }
            if (face != null) {
                level.setBlock(origin.relative(face.getOpposite()), Blocks.STONE.defaultBlockState(), 2);
            }
            Direction lookFrom = face == null ? Direction.NORTH : face;
            double eyeX = origin.getX() + 0.5D + lookFrom.getStepX() * 3.5D;
            if (neighborHit) eyeX += 1.0D;
            double eyeY = origin.getY() + 0.5D + lookFrom.getStepY() * 3.5D;
            double eyeZ = origin.getZ() + 0.5D + lookFrom.getStepZ() * 3.5D;
            player.setPos(eyeX, eyeY - player.getEyeHeight(), eyeZ);
            if (staleHeadAndPrevious) {
                player.setYRot(0.0F); player.setYHeadRot(0.0F); player.setXRot(0.0F);
                player.setOldPosAndRot();
            }
            player.setYRot(switch (lookFrom) {
                case NORTH, UP, DOWN -> 0.0F;
                case SOUTH -> 180.0F;
                case WEST -> -90.0F;
                case EAST -> 90.0F;
            });
            if (!staleHeadAndPrevious) player.setYHeadRot(player.getYRot());
            player.setXRot(lookFrom == Direction.UP ? 90.0F : lookFrom == Direction.DOWN ? -90.0F : 0.0F);
            if (!staleHeadAndPrevious) player.setOldPosAndRot();
            HitResult beforeHit;
            if (staleHeadAndPrevious) {
                Vec3 eye = player.getEyePosition();
                Vec3 end = eye.add(Vec3.directionFromRotation(player.getXRot(), player.getYRot()).scale(player.getBlockReach()));
                beforeHit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
                HitResult stalePick = player.pick(player.getBlockReach(), 1.0F, false);
                if (player.getYHeadRot() != 0.0F || player.yRotO != 0.0F || player.getYRot() == 0.0F
                        || stalePick.getType() != HitResult.Type.MISS) {
                    throw new AssertionError("SA rotation fixture must retain previous/head north while body faces " + face
                            + ": eye=" + eye + " bodyYaw=" + player.getYRot() + " oldYaw=" + player.yRotO
                            + " headYaw=" + player.getYHeadRot() + " headPick=" + stalePick);
                }
            } else {
                beforeHit = player.pick(player.getBlockReach(), 1.0F, false);
            }
            BlockPos expectedHit = neighborHit ? origin.east() : origin;
            if (face != null && (!(beforeHit instanceof BlockHitResult hit)
                    || beforeHit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(expectedHit)
                    || hit.getDirection() != face)) {
                throw new AssertionError("SA fixture must raytrace actual face " + face + ": " + beforeHit);
            }
            BlockState reference = level.getBlockState(origin);
            float referenceStrength = reference.getDestroyProgress(player, level, origin);
            boolean nativeResult = player.gameMode.destroyBlock(origin);
            if (finalDurability) expected = 1;
            int removed = 0;
            for (int x = -2; x <= 2; x++) {
                for (int y = -2; y <= 2; y++) {
                    for (int z = -2; z <= 2; z++) {
                        if (face == null || inPlane(face, x, y, z)) {
                            if (level.getBlockState(origin.offset(x, y, z)).isAir()) removed++;
                        }
                    }
                }
            }
            if (removed != expected) {
                throw new AssertionError("SA native area failure face=" + face + " removed=" + removed + "/" + expected
                        + " nativeResult=" + nativeResult + " referenceStrength=" + referenceStrength
                        + " tierCorrect=" + stack.isCorrectToolForDrops(reference)
                        + " stack=" + stack + " held=" + player.getMainHandItem()
                        + " activeArea=" + tool.getConfiguration(stack).getActivePreset().areaAbility.getName()
                        + " eye=" + player.getEyePosition() + " bodyYaw=" + player.getYRot()
                        + " headYaw=" + player.getYHeadRot() + " previousYaw=" + player.yRotO
                        + " hit=" + beforeHit);
            }
            if (face != null && !level.getBlockState(origin.relative(face.getOpposite())).is(Blocks.STONE)) {
                throw new AssertionError("SA flat mining must preserve block behind the selected plane: " + face);
            }
            if (finalDurability) {
                if (!player.getMainHandItem().isEmpty() || !level.getBlockState(origin).is(Blocks.STONE)
                        || !level.getBlockState(origin.offset(-2, -2, -2)).isAir()) {
                    throw new AssertionError("SA final wear must clear held stack, remove first ordered extra and retain reference block");
                }
            } else if (stack.getDamageValue() != (creative ? 0 : expected)) {
                throw new AssertionError("SA source one wear per harvested block face=" + face
                        + " creative=" + creative + " expected=" + (creative ? 0 : expected) + " actual=" + stack.getDamageValue());
            }
        } finally {
            previous.forEach((pos, state) -> level.setBlock(pos, state, 2));
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        helper.succeed();
    }

    private static boolean inPlane(Direction face, int x, int y, int z) {
        return switch (face.getAxis()) {
            case X -> x == 0;
            case Y -> y == 0;
            case Z -> z == 0;
        };
    }

    private AbilityAreaGameTests() { }
}
