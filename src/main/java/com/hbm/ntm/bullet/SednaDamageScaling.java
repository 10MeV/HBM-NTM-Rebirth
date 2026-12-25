package com.hbm.ntm.bullet;

/** Damage rules shared by handheld fire, jetpack mounts, turrets, split projectiles and tooltips. */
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

    /** Shared bases for the user-approved turret balance; ammunition multiplies these once. */
    public static float turretBaseDamage(String turret) {
        return switch (turret) {
            case "turret_sentry", "turret_sentry_damaged" -> primaryDamage(LegacySednaGunConfigs.GUN_UZI);
            case "turret_friendly" -> primaryDamage(LegacySednaGunConfigs.GUN_G3);
            case "turret_chekhov" -> primaryDamage(LegacySednaGunConfigs.GUN_M2);
            case "turret_jeremy" -> primaryDamage(LegacySednaGunConfigs.GUN_AMAT) * 2;
            case "turret_richard" -> primaryDamage(LegacySednaGunConfigs.GUN_MISSILE_LAUNCHER);
            case "turret_tauon" -> primaryDamage(LegacySednaGunConfigs.GUN_TAU);
            case "turret_howard" -> primaryDamage(LegacySednaGunConfigs.GUN_M2) / 2;
            case "turret_howard_damaged" -> primaryDamage(LegacySednaGunConfigs.GUN_M2) / 4;
            case "turret_maxwell" -> primaryDamage(LegacySednaGunConfigs.GUN_G3) / 8;
            default -> throw new IllegalArgumentException("Unknown balanced turret " + turret);
        };
    }

    public static float tauChargeDamage(float baseDamage, int unitsUsed, float wearMultiplier) {
        // The original 25 HP receiver used 5 HP per charge unit.
        return baseDamage * (unitsUsed / 5.0F) * wearMultiplier;
    }
}
