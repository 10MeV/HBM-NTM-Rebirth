package com.hbm.hazard.type;

import com.hbm.ntm.radiation.HazardType;

/** Modern cleanroom material exposure, sharing the ordinary hazard pipeline. */
public final class HazardTypeCleanroomSensitive extends HazardTypeBase {
    public HazardTypeCleanroomSensitive() {
        super(HazardType.CLEANROOM_SENSITIVE);
    }
}
