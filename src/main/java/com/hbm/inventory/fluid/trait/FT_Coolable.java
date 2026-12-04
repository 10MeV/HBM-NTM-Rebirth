package com.hbm.inventory.fluid.trait;

import com.google.gson.JsonObject;
import com.google.gson.stream.JsonWriter;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidJsonUtil;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.CoolableFluidTrait;
import java.io.IOException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * Legacy package bridge for 1.7.10 FT_Coolable.
 */
@Deprecated(forRemoval = false)
public class FT_Coolable extends CoolableFluidTrait {
    public FluidType coolsTo;
    public int amountReq;
    public int amountProduced;
    public int heatEnergy;
    private final Map<CoolingType, Double> efficiency = new EnumMap<>(CoolingType.class);

    public FT_Coolable() {
        this(HbmFluids.NONE, 0, 0, 0);
    }

    public FT_Coolable(FluidType type, int req, int prod, int heat) {
        super(type == null ? HbmFluids.NONE : type, req, prod, heat);
        this.coolsTo = type == null ? HbmFluids.NONE : type;
        this.amountReq = req;
        this.amountProduced = prod;
        this.heatEnergy = heat;
    }

    public FT_Coolable setEff(CoolingType type, double eff) {
        if (type != null) {
            efficiency.put(type, eff);
        }
        return this;
    }

    public double getEfficiency(CoolingType type) {
        return efficiency.getOrDefault(type, 0.0D);
    }

    @Override
    public double getEfficiency(CoolableFluidTrait.CoolingType type) {
        if (type == null) {
            return 0.0D;
        }
        return getEfficiency(CoolingType.valueOf(type.name()));
    }

    @Override
    public FluidType getCoolsTo() {
        return coolsTo;
    }

    @Override
    public int getAmountRequired() {
        return amountReq;
    }

    @Override
    public int getAmountProduced() {
        return amountProduced;
    }

    @Override
    public int getHeatEnergy() {
        return heatEnergy;
    }

    @Override
    public String getLegacyName() {
        return "coolable";
    }

    @Override
    public void addHiddenInfo(List<Component> info) {
        info.add(Component.translatable("text.hbm_ntm_rebirth.8129e1a099bd", heatEnergy, amountReq)
                .withStyle(ChatFormatting.RED));
        for (CoolingType type : CoolingType.values()) {
            double eff = getEfficiency(type);
            if (eff > 0.0D) {
                info.add(Component.literal("[").append(Component.translatable(type.displayName)).append("] ")
                        .withStyle(ChatFormatting.YELLOW)
                        .append(Component.translatable("text.hbm_ntm_rebirth.12d367a804ab", (int) (eff * 100.0D))
                                .withStyle(ChatFormatting.AQUA)));
            }
        }
    }

    public void addInfoHidden(List<String> info) {
        if (info == null) {
            return;
        }
        info.add(ChatFormatting.RED + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.056f5fea1c7c").getString() + heatEnergy + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.41e1c090363b").getString() + amountReq + "mB");
        for (CoolingType type : CoolingType.values()) {
            double eff = getEfficiency(type);
            if (eff > 0.0D) {
                info.add(ChatFormatting.YELLOW + "[" + Component.translatable(type.displayName).getString() + "] " + ChatFormatting.AQUA
                        + Component.translatable("text.hbm_ntm_rebirth.12d367a804ab", (int) (eff * 100.0D)).getString());
            }
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        object.addProperty("coolsTo", coolsTo.getName());
        object.addProperty("amountReq", amountReq);
        object.addProperty("amountProd", amountProduced);
        object.addProperty("heatEnergy", heatEnergy);
        for (CoolingType type : CoolingType.values()) {
            double eff = getEfficiency(type);
            if (eff > 0.0D) {
                object.addProperty(type.name(), eff);
            }
        }
    }

    public void serializeJSON(JsonWriter writer) throws IOException {
        writer.name("coolsTo").value(coolsTo.getName());
        writer.name("amountReq").value(amountReq);
        writer.name("amountProd").value(amountProduced);
        writer.name("heatEnergy").value(heatEnergy);
        for (CoolingType type : CoolingType.values()) {
            double eff = getEfficiency(type);
            if (eff > 0.0D) {
                writer.name(type.name()).value(eff);
            }
        }
    }

    public void deserializeJSON(JsonObject object) {
        if (object == null) {
            return;
        }
        this.coolsTo = fluidValue(object, "coolsTo", "NONE");
        this.amountReq = LegacyFluidTraitJson.intValue(object, "amountReq", 0);
        this.amountProduced = LegacyFluidTraitJson.intValue(object, "amountProd", 0);
        this.heatEnergy = LegacyFluidTraitJson.intValue(object, "heatEnergy", 0);
        for (CoolingType type : CoolingType.values()) {
            if (object.has(type.name())) {
                setEff(type, LegacyFluidTraitJson.doubleValue(object, type.name(), 0.0D));
            }
        }
    }

    private static FluidType fluidValue(JsonObject object, String key, String fallback) {
        if (!object.has(key)) {
            return HbmFluidJsonUtil.readFluidReference(fallback);
        }
        FluidType type = HbmFluidJsonUtil.readFluidReference(object.get(key));
        if (type == HbmFluids.NONE && !HbmFluidJsonUtil.isExplicitNoneReference(object.get(key))) {
            throw HbmFluidJsonUtil.unknownFluidReference(key, object.get(key));
        }
        return type;
    }

    public enum CoolingType {
        TURBINE("text.hbm_ntm_rebirth.a567d5a4f236"),
        HEATEXCHANGER("text.hbm_ntm_rebirth.5d7fb76db7f2");

        public final String displayName;

        CoolingType(String displayName) {
            this.displayName = displayName;
        }
    }
}
