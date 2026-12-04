package com.hbm.ntm.api.entity;

@Deprecated
public interface LegacyRadarDetectable {
    RadarTargetType getTargetType();

    default boolean canBeDetectedByLegacyRadar() {
        return true;
    }

    enum RadarTargetType {
        MISSILE_TIER0(RadarDetectable.TARGET_TIER0),
        MISSILE_TIER1(RadarDetectable.TARGET_TIER1),
        MISSILE_TIER2(RadarDetectable.TARGET_TIER2),
        MISSILE_TIER3(RadarDetectable.TARGET_TIER3),
        MISSILE_TIER4(RadarDetectable.TARGET_TIER4),
        MISSILE_10(RadarDetectable.TARGET_CUSTOM_10),
        MISSILE_10_15(RadarDetectable.TARGET_CUSTOM_10_15),
        MISSILE_15(RadarDetectable.TARGET_CUSTOM_15),
        MISSILE_15_20(RadarDetectable.TARGET_CUSTOM_15_20),
        MISSILE_20(RadarDetectable.TARGET_CUSTOM_20),
        MISSILE_AB(RadarDetectable.TARGET_ABM),
        PLAYER("radar.target.player"),
        ARTILLERY("radar.target.artillery");

        /**
         * Legacy {@code IRadarDetectable.RadarTargetType} exposed this display value as a public field.
         * Keep that source-facing contract so old callers can use {@code type.name} without a second
         * compatibility enum. Modern display values are language keys, resolved by the receiving client.
         */
        public String name;

        RadarTargetType(String name) {
            this.name = name;
        }

        public String radarName() {
            return name;
        }
    }
}
