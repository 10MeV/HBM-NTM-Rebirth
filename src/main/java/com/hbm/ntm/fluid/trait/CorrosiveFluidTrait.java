package com.hbm.ntm.fluid.trait;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class CorrosiveFluidTrait extends FluidTrait {
    private final int rating;

    public CorrosiveFluidTrait(int rating) {
        this.rating = rating;
    }

    public int getRating() {
        return rating;
    }

    public boolean isHighlyCorrosive() {
        return rating > 50;
    }

    @Override
    public void addInfo(List<Component> info) {
        if (isHighlyCorrosive()) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.250bc12b1844").withStyle(ChatFormatting.GOLD));
        } else {
            info.add(Component.translatable("text.hbm_ntm_rebirth.b52729433c88").withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("rating", rating);
    }
}
