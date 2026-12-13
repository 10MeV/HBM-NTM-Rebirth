package com.hbm.ntm.blockentity;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Physical slot types shared by the menus and the automation views. */
final class SemiconductorItemInputs {
    private static final TagKey<Item> WAFERS = ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "wafers"));
    private static final TagKey<Item> LITHOGRAPHED = ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "lithographed_wafers"));

    private SemiconductorItemInputs() {}

    static boolean blank(ItemStack stack) { return stack.is(WAFERS); }
    static boolean patterned(ItemStack stack) { return stack.is(LITHOGRAPHED); }
    static boolean filter(ItemStack stack) { return stack.is(ModItems.ULTRAPURE_WATER_FILTER.get()); }

    static boolean monocrystal(ItemStack stack) {
        return stack.is(ModItems.legacyItem("silicon_monocrystal").get())
                || stack.is(ModItems.legacyItem("silicon_monocrystal_phosphorus_doped").get())
                || stack.is(ModItems.legacyItem("silicon_monocrystal_sa326_doped").get());
    }

    // The grower and lithography machine keep general material slots, even without a recipe selected.
    static boolean material(ItemStack stack) {
        return !stack.isEmpty() && !blank(stack) && !patterned(stack) && !stack.is(ModItems.legacyItem("wafer_scrapped").get())
                && !monocrystal(stack) && !filter(stack) && !EuvLithographyBlockEntity.isLightSource(stack)
                && !HbmInventoryMenuHelper.isBatteryLike(stack);
    }
}
