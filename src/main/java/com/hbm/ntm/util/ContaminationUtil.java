package com.hbm.ntm.util;

import com.hbm.ntm.radiation.RadiationUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashSet;

/**
 * Legacy-name contamination/radiation facade.
 */
@Deprecated(forRemoval = false)
public final class ContaminationUtil extends com.hbm.ntm.util.LegacyContaminationFacade {
    @SuppressWarnings("rawtypes")
    public static HashSet<Class> immuneEntities = RadiationUtil.legacyImmuneEntitiesView();

    private ContaminationUtil() {
    }

    public static boolean isRadImmune(Entity entity) {
        return RadiationUtil.isRadImmune(entity, immuneEntities);
    }

    public static boolean contaminate(LivingEntity entity, HazardType hazard, ContaminationType contamination, float amount) {
        return RadiationUtil.contaminate(entity, com.hbm.ntm.radiation.HazardType.valueOf(hazard.name()),
                RadiationUtil.ContaminationType.valueOf(contamination.name()), amount);
    }

    public enum HazardType {
        RADIATION,
        DIGAMMA
    }

    public enum ContaminationType {
        FARADAY,
        HAZMAT,
        HAZMAT2,
        DIGAMMA,
        DIGAMMA2,
        CREATIVE,
        RAD_BYPASS,
        NONE
    }
}
