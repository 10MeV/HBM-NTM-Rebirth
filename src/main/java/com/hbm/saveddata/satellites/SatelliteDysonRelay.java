package com.hbm.saveddata.satellites;

import com.hbm.ntm.satellite.LegacySatelliteType;

/** Source relay: shared target commands plus presence-based night reception. */
public final class SatelliteDysonRelay extends SatelliteBase {
    public SatelliteDysonRelay() { setSatelliteInterface(Interfaces.NONE); }
    @Override public LegacySatelliteType type() { return LegacySatelliteType.DYSON_RELAY; }
    @Override public String getType() { return "DYSON_RELAY"; }
}
