package com.hbm.ntm.fluid.trait;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class PoisonFluidTrait extends FluidTrait {
    private final boolean withering;
    private final int level;

    public PoisonFluidTrait(boolean withering, int level) {
        this.withering = withering;
        this.level = level;
    }

    public boolean isWithering() {
        return withering;
    }

    public int getLevel() {
        return level;
    }

    @Override
    public void addHiddenInfo(List<Component> info) {
        info.add(Component.translatable("text.hbm_ntm_rebirth.7841e19f132d").withStyle(ChatFormatting.GREEN));
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("level", level);
        object.addProperty("withering", withering);
    }
}
