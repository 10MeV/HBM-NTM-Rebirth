package com.hbm.ntm.item;

import com.hbm.ntm.HbmNtm;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Native shears' removed Material.leaves speed branch, using the existing audited material tag. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class LegacyShearsMiningSpeed {
    private static final TagKey<Block> SOURCE_LEAVES = BlockTags.create(
            new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/leaves"));

    private LegacyShearsMiningSpeed() {
    }

    public static boolean isSourceLeaves(BlockState state) {
        return state.is(SOURCE_LEAVES);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void restoreSourceShearsSpeed(PlayerEvent.BreakSpeed event) {
        var player = event.getEntity();
        var stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof ShearsItem) || !isSourceLeaves(event.getState())) return;
        float raw = stack.getDestroySpeed(event.getState());
        // A tool override or a datapack that already supplies leaf speed owns its existing result.
        if (raw != 1.0F) return;
        int efficiency = EnchantmentHelper.getBlockEfficiency(player);
        float sourceRaw = 15.0F + (efficiency > 0 ? efficiency * efficiency + 1 : 0);
        // Forge emits BreakSpeed after vanilla water/air/potion modifiers. Their common
        // multiplicative factor stays intact; the source raw>1 branch also enables efficiency.
        event.setNewSpeed(event.getNewSpeed() * sourceRaw);
    }
}
