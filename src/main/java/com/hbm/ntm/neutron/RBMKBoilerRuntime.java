package com.hbm.ntm.neutron;

import java.util.function.IntSupplier;

public final class RBMKBoilerRuntime {
    private RBMKBoilerRuntime() {
    }

    public static BoilerTickResult tickBoiler(
            RBMKRuntimeSettings settings,
            RBMKThermalState thermalState,
            RBMKBoilerState boilerState,
            IntSupplier nextVentDelay) {
        boilerState.setConsumption(0);
        boilerState.setOutput(0);
        if (boilerState.ventDelay() > 0) {
            boilerState.setVentDelay(boilerState.ventDelay() - 1);
        }

        SteamGrade grade = boilerState.steamGrade();
        double heatProvided = thermalState.heat() - grade.minimumHeat();
        if (heatProvided <= 0.0D || settings.boilerHeatConsumption() <= 0.0D) {
            return new BoilerTickResult(0, 0, false);
        }

        int waterUsed;
        int steamProduced;
        if (grade == SteamGrade.ULTRAHOTSTEAM) {
            steamProduced = (int) Math.floor((heatProvided / settings.boilerHeatConsumption())
                    * 100.0D / grade.productionFactor());
            waterUsed = (int) Math.floor(steamProduced / 100.0D * grade.productionFactor());
            if (boilerState.feedFill() < waterUsed) {
                steamProduced = (int) Math.floor(boilerState.feedFill() * 100.0D / grade.productionFactor());
                waterUsed = (int) Math.floor(steamProduced / 100.0D * grade.productionFactor());
            }
        } else {
            waterUsed = (int) Math.floor(heatProvided / settings.boilerHeatConsumption());
            waterUsed = Math.min(waterUsed, boilerState.feedFill());
            steamProduced = (int) Math.floor((waterUsed * 100.0D) / grade.productionFactor());
        }

        boilerState.setConsumption(waterUsed);
        boilerState.setOutput(steamProduced);
        boilerState.setFeedFill(boilerState.feedFill() - waterUsed);
        // The state setter clamps to tank capacity. Test overflow before that
        // clamp, otherwise the legacy full-tank vent branch can never execute.
        long steamAfterProduction = (long) boilerState.steamFill() + steamProduced;
        boilerState.setSteamFill((int) Math.min(steamAfterProduction, boilerState.steamMax()));

        boolean vented = false;
        if (steamAfterProduction > boilerState.steamMax()) {
            if (boilerState.ventDelay() <= 0) {
                boilerState.setVentDelay(nextVentDelay == null ? 20 : nextVentDelay.getAsInt());
                vented = true;
            }
        }

        thermalState.setHeat(thermalState.heat() - waterUsed * settings.boilerHeatConsumption());
        return new BoilerTickResult(waterUsed, steamProduced, vented);
    }

    public static void cycleCompressor(RBMKBoilerState state) {
        switch (state.steamGrade()) {
            case STEAM -> {
                state.setSteamGrade(SteamGrade.HOTSTEAM);
                state.setSteamFill(state.steamFill() / 10);
            }
            case HOTSTEAM -> {
                state.setSteamGrade(SteamGrade.SUPERHOTSTEAM);
                state.setSteamFill(state.steamFill() / 10);
            }
            case SUPERHOTSTEAM -> {
                state.setSteamGrade(SteamGrade.ULTRAHOTSTEAM);
                state.setSteamFill(state.steamFill() / 10);
            }
            case ULTRAHOTSTEAM -> {
                state.setSteamGrade(SteamGrade.STEAM);
                state.setSteamFill((int) Math.min(state.steamFill() * 1000L, state.steamMax()));
            }
        }
    }

    public enum SteamGrade {
        STEAM(100.0D, 1.0D),
        HOTSTEAM(300.0D, 10.0D),
        SUPERHOTSTEAM(450.0D, 100.0D),
        ULTRAHOTSTEAM(600.0D, 1000.0D);

        private final double minimumHeat;
        private final double productionFactor;

        SteamGrade(double minimumHeat, double productionFactor) {
            this.minimumHeat = minimumHeat;
            this.productionFactor = productionFactor;
        }

        public double minimumHeat() {
            return minimumHeat;
        }

        public double productionFactor() {
            return productionFactor;
        }
    }

    public record BoilerTickResult(int waterUsed, int steamProduced, boolean vented) {
    }
}
