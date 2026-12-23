package com.hbm.ntm.bullet;

/** Damage rules shared by handheld fire, jetpack mounts, split projectiles and their tooltips. */
public final class SednaDamageScaling {
    private SednaDamageScaling() {
    }

    public static float projectileDamage(float baseDamage, float ammoMultiplier, int projectileCount) {
        float damage = baseDamage * ammoMultiplier;
        return projectileCount > 1 ? (float) Math.ceil(damage) : damage;
    }

    /** Per muzzle. The LMG spends two rounds, but the two laser beams share one cell. */
    public static float jetpackBaseDamage(SednaMagazineConfig magazine) {
        return switch (magazine.legacyKey()) {
            case "jetpack.lmg" -> primaryDamage(LegacySednaGunConfigs.GUN_G3);
            case "jetpack.hmg" -> primaryDamage(LegacySednaGunConfigs.GUN_M2);
            case "jetpack.laser" -> primaryDamage(LegacySednaGunConfigs.GUN_LASRIFLE) / 2;
            case "jetpack.rocket" -> primaryDamage(LegacySednaGunConfigs.GUN_MISSILE_LAUNCHER);
            case "jetpack.bomb" -> primaryDamage(LegacySednaGunConfigs.GUN_FATMAN);
            default -> throw new IllegalArgumentException("Unknown jetpack mount " + magazine.legacyKey());
        };
    }

    private static float primaryDamage(SednaGunConfig gun) {
        return gun.configs().get(0).receivers().get(0).baseDamage();
    }

    public static float tauChargeDamage(float baseDamage, int unitsUsed, float wearMultiplier) {
        // The original 25 HP receiver used 5 HP per charge unit.
        return baseDamage * (unitsUsed / 5.0F) * wearMultiplier;
    }
}
