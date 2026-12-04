package com.hbm.inventory.fluid.trait;

import com.google.gson.JsonObject;
import com.google.gson.stream.JsonWriter;
import com.hbm.ntm.fluid.trait.CombustibleFluidTrait;
import com.hbm.ntm.fluid.trait.FluidTooltipUtil;
import java.io.IOException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Legacy package bridge for 1.7.10 FT_Combustible.
 */
@Deprecated(forRemoval = false)
public class FT_Combustible extends CombustibleFluidTrait {
    private FuelGrade fuelGrade;
    private long combustionEnergy;

    public FT_Combustible() {
        this(FuelGrade.LOW, 0L);
    }

    public FT_Combustible(FuelGrade grade, long energy) {
        super(grade == null ? CombustibleFluidTrait.FuelGrade.LOW : grade.modern(), energy);
        this.fuelGrade = grade == null ? FuelGrade.LOW : grade;
        this.combustionEnergy = energy;
    }

    public long getCombustionEnergy() {
        return combustionEnergy;
    }

    @Override
    public long getCombustionEnergyPerBucket() {
        return combustionEnergy;
    }

    public FuelGrade getGradeLegacy() {
        return fuelGrade;
    }

    @Override
    public CombustibleFluidTrait.FuelGrade getGrade() {
        return fuelGrade.modern();
    }

    @Override
    public String getLegacyName() {
        return "combustible";
    }

    @Override
    public void addInfo(List<Component> info) {
        info.add(Component.translatable("text.hbm_ntm_rebirth.b4908992386a").withStyle(ChatFormatting.GOLD));
        if (combustionEnergy > 0) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.c90aede70db6").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(FluidTooltipUtil.shortNumber(combustionEnergy) + "HE ")
                            .withStyle(ChatFormatting.RED))
                    .append(Component.translatable("text.hbm_ntm_rebirth.bb124e5867fd").withStyle(ChatFormatting.GOLD)));
            info.add(Component.translatable("text.hbm_ntm_rebirth.aceeacc7525e").withStyle(ChatFormatting.GOLD)
                    .append(Component.literal(fuelGrade.getGrade()).withStyle(ChatFormatting.RED)));
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("energy", combustionEnergy);
        object.addProperty("grade", fuelGrade.name());
    }

    public void serializeJSON(JsonWriter writer) throws IOException {
        writer.name("energy").value(combustionEnergy);
        writer.name("grade").value(fuelGrade.name());
    }

    public void deserializeJSON(JsonObject object) {
        if (object == null) {
            return;
        }
        if (object.has("energy")) {
            this.combustionEnergy = LegacyFluidTraitJson.longValue(object, "energy", 0L);
        }
        if (object.has("grade")) {
            this.fuelGrade = FuelGrade.valueOf(object.get("grade").getAsString());
        }
    }

    public enum FuelGrade {
        LOW("hbmfluid.trait.fuel.low"),
        MEDIUM("hbmfluid.trait.fuel.medium"),
        HIGH("hbmfluid.trait.fuel.high"),
        AERO("hbmfluid.trait.fuel.aviation"),
        GAS("hbmfluid.trait.fuel.gaseous");

        private final String grade;

        FuelGrade(String grade) {
            this.grade = grade;
        }

        public String getGrade() {
            return Component.translatable(grade).getString();
        }

        private CombustibleFluidTrait.FuelGrade modern() {
            return CombustibleFluidTrait.FuelGrade.valueOf(name());
        }
    }
}
