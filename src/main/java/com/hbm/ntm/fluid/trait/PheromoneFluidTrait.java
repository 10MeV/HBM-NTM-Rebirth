package com.hbm.ntm.fluid.trait;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class PheromoneFluidTrait extends FluidTrait {
    private final int type;

    public PheromoneFluidTrait(int type) {
        this.type = type;
    }

    public int getType() {
        return type;
    }

    @Override
    public void addInfo(List<Component> info) {
        if (type == 1) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.d8a9c2046c63").withStyle(ChatFormatting.AQUA));
        } else {
            info.add(Component.translatable("text.hbm_ntm_rebirth.75c8d54351ce").withStyle(ChatFormatting.BLUE));
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("type", type);
    }
}
