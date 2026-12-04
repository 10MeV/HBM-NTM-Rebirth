package com.hbm.ntm.fluid.trait;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class FlammableFluidTrait extends FluidTrait {
    private final long heatEnergyPerBucket;

    public FlammableFluidTrait(long heatEnergyPerBucket) {
        this.heatEnergyPerBucket = heatEnergyPerBucket;
    }

    public long getHeatEnergyPerBucket() {
        return heatEnergyPerBucket;
    }

    @Override
    public void addInfo(List<Component> info) {
        info.add(Component.translatable("text.hbm_ntm_rebirth.5ac87dac5576").withStyle(ChatFormatting.YELLOW));
        if (heatEnergyPerBucket > 0) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.c90aede70db6").withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(FluidTooltipUtil.shortNumber(heatEnergyPerBucket) + "TU ").withStyle(ChatFormatting.RED))
                    .append(Component.translatable("text.hbm_ntm_rebirth.bb124e5867fd").withStyle(ChatFormatting.YELLOW)));
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("energy", heatEnergyPerBucket);
    }
}
