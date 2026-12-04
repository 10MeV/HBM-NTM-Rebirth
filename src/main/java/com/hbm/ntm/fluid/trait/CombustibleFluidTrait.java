package com.hbm.ntm.fluid.trait;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class CombustibleFluidTrait extends FluidTrait {
    private final FuelGrade grade;
    private final long combustionEnergyPerBucket;

    public CombustibleFluidTrait(FuelGrade grade, long combustionEnergyPerBucket) {
        this.grade = grade;
        this.combustionEnergyPerBucket = combustionEnergyPerBucket;
    }

    public FuelGrade getGrade() {
        return grade;
    }

    public long getCombustionEnergyPerBucket() {
        return combustionEnergyPerBucket;
    }

    @Override
    public void addInfo(List<Component> info) {
        info.add(Component.translatable("text.hbm_ntm_rebirth.b4908992386a").withStyle(ChatFormatting.GOLD));
        if (combustionEnergyPerBucket > 0) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.c90aede70db6").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(FluidTooltipUtil.shortNumber(combustionEnergyPerBucket) + "HE ").withStyle(ChatFormatting.RED))
                    .append(Component.translatable("text.hbm_ntm_rebirth.bb124e5867fd").withStyle(ChatFormatting.GOLD)));
            info.add(Component.translatable("text.hbm_ntm_rebirth.aceeacc7525e").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(grade.displayName()).withStyle(ChatFormatting.RED)));
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("energy", combustionEnergyPerBucket);
        object.addProperty("grade", grade.name());
    }

    public enum FuelGrade {
        LOW("hbmfluid.trait.fuel.low"),
        MEDIUM("hbmfluid.trait.fuel.medium"),
        HIGH("hbmfluid.trait.fuel.high"),
        AERO("hbmfluid.trait.fuel.aviation"),
        GAS("hbmfluid.trait.fuel.gaseous");

        private final String displayName;

        FuelGrade(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return Component.translatable(displayName).getString();
        }
    }
}
