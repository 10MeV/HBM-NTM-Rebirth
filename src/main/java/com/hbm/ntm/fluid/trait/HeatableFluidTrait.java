package com.hbm.ntm.fluid.trait;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.fluid.FluidType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public class HeatableFluidTrait extends FluidTrait {
    private final List<HeatingStep> steps = new ArrayList<>();
    private final Map<HeatingType, Double> efficiencies = new EnumMap<>(HeatingType.class);

    public HeatableFluidTrait addStep(int heatRequired, int amountRequired, FluidType producedType, int amountProduced) {
        steps.add(new HeatingStep(amountRequired, heatRequired, producedType, amountProduced));
        return this;
    }

    public HeatableFluidTrait setEfficiency(HeatingType type, double efficiency) {
        efficiencies.put(type, efficiency);
        return this;
    }

    public double getEfficiency(HeatingType type) {
        Double efficiency = efficiencies.get(type);
        return efficiency == null ? 0.0D : efficiency;
    }

    public List<HeatingStep> getSteps() {
        return Collections.unmodifiableList(steps);
    }

    public HeatingStep getFirstStep() {
        return steps.isEmpty() ? null : steps.get(0);
    }

    @Override
    public void addHiddenInfo(List<Component> info) {
        HeatingStep first = getFirstStep();
        if (first != null) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.8129e1a099bd", first.heatRequired(), first.amountRequired()).withStyle(ChatFormatting.RED));
        }
        for (HeatingType type : HeatingType.values()) {
            double efficiency = getEfficiency(type);
            if (efficiency > 0.0D) {
                info.add(FluidTooltipUtil.efficiency(type.displayName(), efficiency));
            }
        }
    }

    @Override
    public void writeJson(JsonObject object) {
        JsonArray stepsJson = new JsonArray();
        for (HeatingStep step : steps) {
            JsonObject stepJson = new JsonObject();
            stepJson.addProperty("typeProduced", step.producedType().getName());
            stepJson.addProperty("amountReq", step.amountRequired());
            stepJson.addProperty("amountProd", step.amountProduced());
            stepJson.addProperty("heatReq", step.heatRequired());
            stepsJson.add(stepJson);
        }
        object.add("steps", stepsJson);
        for (HeatingType type : HeatingType.values()) {
            double efficiency = getEfficiency(type);
            if (efficiency > 0.0D) {
                object.addProperty(type.name(), efficiency);
            }
        }
    }

    public record HeatingStep(int amountRequired, int heatRequired, FluidType producedType, int amountProduced) {
    }

    public enum HeatingType {
        BOILER("text.hbm_ntm_rebirth.210e8d953550"),
        HEATEXCHANGER("text.hbm_ntm_rebirth.161a10fae123"),
        PWR("text.hbm_ntm_rebirth.1b5cb6d499be"),
        ICF("text.hbm_ntm_rebirth.0786d3e4a491"),
        PA("text.hbm_ntm_rebirth.3360f495b64d");

        private final String displayName;

        HeatingType(String displayName) {
            this.displayName = displayName;
        }

        public String displayName() {
            return displayName;
        }
    }
}
