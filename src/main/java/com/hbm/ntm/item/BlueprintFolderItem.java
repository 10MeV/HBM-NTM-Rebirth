package com.hbm.ntm.item;

import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.recipe.LegacyBlueprintPools;
import com.hbm.ntm.util.HbmItemStackUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class BlueprintFolderItem extends Item {
    private final Kind kind;

    public BlueprintFolderItem(Properties properties, Kind kind) {
        super(properties.stacksTo(1));
        this.kind = kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (LegacyBlueprintPools.matchingPools(level.getRecipeManager(), kind.prefix).isEmpty()) {
            return InteractionResultHolder.pass(stack);
        }

        if (level instanceof ServerLevel server) {
            ItemStack consumed = stack.copy();
            stack.shrink(1);
            HbmItemStackUtil.giveOrDropAllAfterConsumption(player, stack, consumed,
                    HbmItemPoolRegistry.rollConsumptionTable(server, kind.action, consumed, player));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public enum Kind {
        ALT(LegacyBlueprintPools.PREFIX_ALT, "blueprint_folder"),
        DISCOVER(LegacyBlueprintPools.PREFIX_DISCOVER, "blueprint_folder_discover"),
        SECRET(LegacyBlueprintPools.PREFIX_SECRET, "blueprint_folder_secret");

        private final String prefix;
        private final String action;

        Kind(String prefix, String action) {
            this.prefix = prefix;
            this.action = action;
        }
    }
}
