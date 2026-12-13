package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.menu.EuvLithographyMenu;
import com.hbm.ntm.menu.SemiconductorMachineMenu;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.network.HbmTypedMenuActionReceiver;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Exercise the server menu action using published recipes without loading JEI on the test server. */
@PrefixGameTestTemplate(false)
public final class SemiconductorTransferGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void growerTransferUsesWholeBatches(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(36, 150, 36));
        var player = playerAt(level, pos);
        var inventory = player.getInventory();
        try {
            level.getChunkAt(pos);
            level.setBlock(pos, ModBlocks.SILICON_CRYSTAL_GROWER.get().defaultBlockState(), 2);
            var machine = (SemiconductorMachineBlockEntity) level.getBlockEntity(pos);
            var menu = new SemiconductorMachineMenu(7, inventory, machine);
            player.containerMenu = menu;
            var plain = recipe(level, "silicon_crystal_grower/silicon_monocrystal");
            var yellow = recipe(level, "silicon_crystal_grower/silicon_monocrystal_phosphorus_doped");
            var blue = recipe(level, "silicon_crystal_grower/silicon_monocrystal_sa326_doped");

            var misplaced = item("silicon_wafer", 1);
            machine.inventory().setStackInSlot(2, misplaced.copy());
            inventory.setItem(9, misplaced.copy());
            check(menu.quickMoveStack(player, 6).isEmpty() && ItemStack.matches(menu.getSlot(2).getItem(), misplaced)
                    && ItemStack.matches(inventory.getItem(9), misplaced), "shift-click cannot grow a legacy invalid stack");
            check(!menu.quickMoveStack(player, 2).isEmpty() && !menu.getSlot(2).hasItem()
                    && inventory.countItem(misplaced.getItem()) == 2, "both wafers can be recovered");
            inventory.clearContent();
            machine.inventory().setStackInSlot(3, item("ingot_silicon", 11));
            inventory.setItem(9, item("ingot_silicon", 25));
            inventory.setItem(8, item("ingot_silicon", 27));
            var before = snapshot(menu);
            dispatch(menu, player, plain, false, menu.containerId);
            unchanged(menu, before, "63 silicon must not cause a partial transfer");

            inventory.setItem(8, item("ingot_silicon", 28));
            before = snapshot(menu);
            check(!dispatch(menu, player, plain, false, menu.containerId + 1), "reject stale container id");
            player.containerMenu = player.inventoryMenu;
            check(!dispatch(menu, player, plain, false, menu.containerId), "reject closed grower menu");
            player.containerMenu = menu;
            unchanged(menu, before, "stale menu must not move a complete batch");
            check(dispatch(menu, player, plain, false, menu.containerId), "accept open grower menu");
            checkIngredients(menu, item("ingot_silicon", 64));
            check(menu.getSlot(3).getItem().getCount() == 64, "top up the original sparse input slot");
            check(inventory.isEmpty(), "combine existing silicon with both main inventory and hotbar");

            clearInputs(menu);
            inventory.setItem(0, item("ingot_bismuth", 2));
            inventory.setItem(1, item("ingot_silicon", 64));
            inventory.setItem(2, item("powder_fire", 3));
            machine.inventory().setStackInSlot(2, new ItemStack(Items.COBBLESTONE));
            before = snapshot(menu);
            dispatch(menu, player, yellow, false, menu.containerId);
            unchanged(menu, before, "unrelated charge blocks the transfer without being removed");
            machine.inventory().setStackInSlot(2, ItemStack.EMPTY);
            check(dispatch(menu, player, yellow, false, menu.containerId), "accept doped crystal recipe");
            checkIngredients(menu, item("ingot_bismuth", 1), item("ingot_silicon", 64), item("powder_fire", 2));
            check(inventory.countItem(ModItems.legacyItem("ingot_bismuth").get()) == 1
                    && inventory.countItem(ModItems.legacyItem("powder_fire").get()) == 1
                    && inventory.countItem(ModItems.legacyItem("ingot_silicon").get()) == 0,
                    "normal transfer leaves excess dopants with the player");

            clearInputs(menu);
            inventory.clearContent();
            inventory.setItem(9, item("pellet_charged", 4));
            inventory.setItem(10, item("powder_fire", 4));
            inventory.setItem(11, item("powder_schrabidium", 2));
            inventory.setItem(12, item("ingot_silicon", 63));
            before = snapshot(menu);
            dispatch(menu, player, blue, true, menu.containerId);
            unchanged(menu, before, "short final ingredient must preserve all three dopants");
            inventory.setItem(13, item("ingot_silicon", 1));
            check(dispatch(menu, player, blue, true, menu.containerId), "accept maximum SA326 transfer");
            checkIngredients(menu, item("pellet_charged", 4), item("powder_fire", 4),
                    item("powder_schrabidium", 2), item("ingot_silicon", 64));
            check(inventory.isEmpty(), "maximum transfer fills the complete SA326 batch");
        } finally {
            player.containerMenu = player.inventoryMenu;
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductor_slots", timeoutTicks = 200)
    public static void lithographyTransferRespectsSelectionAndAuxiliarySlots(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(60, 150, 60));
        var player = playerAt(level, pos);
        var inventory = player.getInventory();
        try {
            level.getChunkAt(pos);
            level.setBlock(pos, ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState(), 2);
            var machine = (EuvLithographyBlockEntity) level.getBlockEntity(pos);
            var menu = new EuvLithographyMenu(8, inventory, machine);
            player.containerMenu = menu;
            var cpu = recipe(level, "euv_lithography/wafer_cpu");
            var ram = recipe(level, "euv_lithography/wafer_ram");
            var source = item("light_source_near_uv", 1);
            var occupied = new ItemStack(Items.REDSTONE, 7);
            machine.inventory().setStackInSlot(0, source.copy());
            machine.handleClientControl(player, GenericMachineRecipeSelector.selectionTag(cpu.getInternalName()));
            check(machine.selectedRecipe() == cpu, "CPU mask installed");
            machine.inventory().setStackInSlot(3, occupied.copy());
            machine.inventory().setStackInSlot(9, new ItemStack(Items.GOLD_NUGGET));
            inventory.setItem(9, item("silicon_wafer", 1));
            machine.inventory().setStackInSlot(0, ItemStack.EMPTY);
            var unavailable = snapshot(menu);
            dispatch(menu, player, cpu, false, menu.containerId);
            unchanged(menu, unavailable, "an installed mask cannot be filled without a suitable light");
            check(machine.selectedRecipe() == cpu, "unpowered mask is retained");
            machine.inventory().setStackInSlot(0, source.copy());
            var before = snapshot(menu);
            check(!dispatch(menu, player, cpu, false, menu.containerId + 1), "reject stale EUV container id");
            dispatch(menu, player, ram, false, menu.containerId);
            unchanged(menu, before, "different mask with identical inputs must not move items");
            check(machine.selectedRecipe() == cpu, "transfer must not change the mask");

            check(dispatch(menu, player, cpu, false, menu.containerId), "accept selected EUV recipe");
            check(inventory.isEmpty() && ItemStack.matches(menu.getSlot(2).getItem(), item("silicon_wafer", 1)),
                    "use existing nugget in the seventh auxiliary slot");
            check(ItemStack.matches(menu.getSlot(9).getItem(), new ItemStack(Items.GOLD_NUGGET)),
                    "existing nugget stays in place until processing starts");
            for (int i = 4; i < 9; i++) check(!menu.getSlot(i).hasItem(), "no duplicate nugget in slot " + i);

            machine.inventory().setStackInSlot(2, ItemStack.EMPTY);
            machine.inventory().setStackInSlot(9, ItemStack.EMPTY);
            inventory.setItem(0, item("silicon_wafer", 1));
            inventory.setItem(1, new ItemStack(Items.GOLD_NUGGET));
            check(dispatch(menu, player, cpu, false, menu.containerId), "accept EUV transfer to an empty auxiliary slot");
            check(inventory.isEmpty() && ItemStack.matches(menu.getSlot(2).getItem(), item("silicon_wafer", 1))
                    && ItemStack.matches(menu.getSlot(4).getItem(), new ItemStack(Items.GOLD_NUGGET)),
                    "skip occupied slot 3 and use the first empty auxiliary slot");
            inventory.setItem(7, item("silicon_wafer", 5));
            inventory.setItem(20, new ItemStack(Items.GOLD_NUGGET, 2));
            check(dispatch(menu, player, cpu, true, menu.containerId), "accept maximum EUV transfer");
            check(ItemStack.matches(menu.getSlot(2).getItem(), item("silicon_wafer", 3))
                    && ItemStack.matches(menu.getSlot(4).getItem(), new ItemStack(Items.GOLD_NUGGET, 3))
                    && ItemStack.matches(inventory.getItem(7), item("silicon_wafer", 3))
                    && inventory.getItem(20).isEmpty(), "maximum transfer takes only complete wafer/nugget pairs");
            check(ItemStack.matches(menu.getSlot(0).getItem(), source)
                    && ItemStack.matches(menu.getSlot(3).getItem(), occupied)
                    && !menu.getSlot(1).hasItem() && !menu.getSlot(10).hasItem(),
                    "keep light source, occupied auxiliary slot, output and battery intact");
        } finally {
            player.containerMenu = player.inventoryMenu;
            level.removeBlockEntity(pos);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static boolean dispatch(AbstractContainerMenu menu, FakePlayer player, GenericMachineRecipe recipe,
            boolean max, int containerId) {
        var receiver = (HbmTypedMenuActionReceiver) menu;
        var data = new CompoundTag();
        data.putString("Recipe", recipe.getId().toString());
        data.putBoolean("Max", max);
        var action = HbmNetworkActions.SEMICONDUCTOR_TRANSFER;
        if (!receiver.canReceiveTypedMenuAction(player, action, containerId, data)) return false;
        receiver.handleTypedMenuAction(player, action, containerId, data);
        return true;
    }

    private static GenericMachineRecipe recipe(ServerLevel level, String path) {
        return (GenericMachineRecipe) level.getRecipeManager().byKey(new ResourceLocation(HbmNtm.MOD_ID, path))
                .orElseThrow(() -> new AssertionError("Missing published recipe " + path));
    }

    private static List<ItemStack> snapshot(AbstractContainerMenu menu) {
        return menu.slots.stream().map(slot -> slot.getItem().copy()).toList();
    }

    private static void unchanged(AbstractContainerMenu menu, List<ItemStack> before, String reason) {
        for (int i = 0; i < before.size(); i++)
            check(ItemStack.matches(before.get(i), menu.getSlot(i).getItem()), reason + " in slot " + i);
        check(menu.getCarried().isEmpty(), reason + " on cursor");
    }

    private static void checkIngredients(SemiconductorMachineMenu menu, ItemStack... expected) {
        var inputs = menu.slots.subList(0, 4).stream().filter(slot -> slot.hasItem()).toList();
        check(inputs.size() == expected.length, "one occupied slot per grower ingredient");
        for (var stack : expected) check(inputs.stream().anyMatch(slot -> ItemStack.matches(stack, slot.getItem())),
                "missing exact grower stack " + stack);
        check(!menu.getSlot(4).hasItem() && !menu.getSlot(5).hasItem(), "no transfer into output or battery");
    }

    private static void clearInputs(SemiconductorMachineMenu menu) {
        for (int i = 0; i < 4; i++) menu.machine().inventory().setStackInSlot(i, ItemStack.EMPTY);
    }

    private static FakePlayer playerAt(ServerLevel level, BlockPos pos) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "TransferFixture"));
        player.setPos(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5);
        return player;
    }

    private static ItemStack item(String name, int count) {
        return new ItemStack(ModItems.legacyItem(name).get(), count);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private SemiconductorTransferGameTests() { }
}
