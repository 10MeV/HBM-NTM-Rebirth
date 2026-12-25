package com.hbm.ntm.item;

import net.minecraft.world.item.Item;

public class ShredderBladeItem extends Item {
    private final int speedMultiplier;

    public ShredderBladeItem(int durability) {
        this(durability, 1);
    }

    public ShredderBladeItem(int durability, int speedMultiplier) {
        super(new Item.Properties().stacksTo(1).durability(durability));
        this.speedMultiplier = Math.max(1, Math.min(3, speedMultiplier));
    }

    public int speedMultiplier() {
        return speedMultiplier;
    }
}
