package com.hbm.ntm.turret;

import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import org.jetbrains.annotations.Nullable;

public class TurretJeremyBlockEntity extends TurretBlockEntityBase {
    private static final List<BulletConfig> CONFIGS = List.of(
            LegacySednaRuntimeBulletConfigs.SHELL_NORMAL,
            LegacySednaRuntimeBulletConfigs.SHELL_EXPLOSIVE,
            LegacySednaRuntimeBulletConfigs.SHELL_AP,
            LegacySednaRuntimeBulletConfigs.SHELL_DU,
            LegacySednaRuntimeBulletConfigs.SHELL_W9);

    private int timer;
    private int reload;

    public TurretJeremyBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TURRET_JEREMY.get(), pos, state, 10_000L);
    }

    @Override
    protected String getContainerKey() {
        return "container.hbm_ntm_rebirth.turret_jeremy";
    }

    @Override
    protected String getGuiTextureFile() {
        return "gui_turret_cannon.png";
    }

    @Override
    protected List<BulletConfig> getAmmoConfigs() {
        return CONFIGS;
    }

    @Override
    protected double getDetectorGrace() {
        return 16.0D;
    }

    @Override
    protected double getDetectorRange() {
        return 80.0D;
    }

    @Override
    protected double getTurretDepression() {
        return 45.0D;
    }

    @Override
    protected double getBarrelLength() {
        return 4.25D;
    }

    @Override
    @Nullable
    protected Entity selectNewTarget() {
        Entity selected = null;
        float highestHealth = Float.NEGATIVE_INFINITY;
        int highestArmor = Integer.MIN_VALUE;
        int tiedTargets = 0;
        Vec3 pos = getTurretPos();
        double range = getDetectorRange();
        for (Entity candidate : getTargetCandidates()) {
            LivingEntity living = candidate instanceof LivingEntity entity ? entity
                    : candidate instanceof EnderDragonPart part ? part.parentMob : null;
            float health = living == null ? 0.0F : living.getHealth();
            int healthOrder = Float.compare(health, highestHealth);
            if (healthOrder < 0) {
                continue;
            }
            int armor = living == null ? 0 : living.getArmorValue();
            if (healthOrder == 0 && armor < highestArmor) {
                continue;
            }
            if (!isAcquirableTarget(candidate, getEntityPos(candidate).distanceTo(pos), range)) {
                continue;
            }
            if (healthOrder > 0 || (healthOrder == 0 && armor > highestArmor)) {
                selected = candidate;
                highestHealth = health;
                highestArmor = armor;
                tiedTargets = 1;
            } else if (healthOrder == 0 && armor == highestArmor
                    && level.random.nextInt(++tiedTargets) == 0) {
                // Reservoir sampling gives every equally ranked target the same chance.
                selected = candidate;
            }
        }
        return selected;
    }

    @Override
    protected void updateServerTick() {
        if (reload > 0) {
            reload--;
            if (reload == 1) {
                playTurretSound("hbm:turret.jeremy_reload", 2.0F, 1.0F);
            }
        }
    }

    @Override
    protected void updateFiringTick() {
        timer++;
        if (timer % 40 != 0) {
            return;
        }
        BulletConfig config = getFirstConfigLoaded();
        if (config == null || !hasAmmo(config)) {
            return;
        }
        spawnBullet(config, com.hbm.ntm.bullet.SednaDamageScaling.turretBaseDamage("turret_jeremy"));
        scheduleCasing(config);
        consumeAmmo(config);
        playTurretSound("hbm:turret.jeremy_fire", 4.0F, 1.0F);
        reload = 20;
        spawnMuzzleLargeExplode(0.0F, 5);
    }

    @Override
    protected boolean usesCasings() {
        return true;
    }

    @Override
    protected Vec3 getCasingSpawnPos() {
        Vec3 pos = getTurretPos();
        Vec3 vec = new Vec3(-2.0D, 0.0D, 0.0D)
                .zRot((float) -getRotationPitch())
                .yRot((float) -(getRotationYaw() + Math.PI * 0.5D));
        return pos.add(vec);
    }

    @Override
    protected void spawnLegacyCasing(BulletConfig config) {
        spawnDirectCasing(getCasingSpawnPos(),
                (float) Math.toDegrees(getRotationYaw()),
                (float) -Math.toDegrees(getRotationPitch()),
                -0.2D, -0.2D, 0.0D, 0.01D, -5.0F, 0.0F,
                config.spentCasingName(), true, 100, 0.5D, 20);
    }

    @Override
    protected int casingDelay() {
        return 22;
    }
}
