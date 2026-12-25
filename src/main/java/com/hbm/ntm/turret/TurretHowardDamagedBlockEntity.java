package com.hbm.ntm.turret;

import com.hbm.ntm.bullet.BulletCasingEjectUtil;
import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs;
import com.hbm.ntm.config.WeaponConfig;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.particle.LegacyCasingEjectors;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.List;

public class TurretHowardDamagedBlockEntity extends DamagedTurretBlockEntityBase {
    private int timer;
    private int loaded;

    public TurretHowardDamagedBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TURRET_HOWARD_DAMAGED.get(), pos, state);
    }

    @Override
    protected List<BulletConfig> getAmmoConfigs() {
        return List.of(LegacySednaRuntimeBulletConfigs.DGK_NORMAL);
    }

    @Override
    protected void updateServerTick() {
        // The damaged source still inherits Howard's one-time magazine load,
        // although its own firing routine never spends the loaded counter.
        if (loaded <= 0) {
            BulletConfig config = getFirstConfigLoaded();
            if (config != null) {
                consumeAmmo(config);
                loaded = 200;
                playTurretSound("hbm:turret.howard_reload", 4.0F, 1.0F);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("loaded", loaded);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loaded = tag.getInt("loaded");
    }

    @Override
    protected double getDetectorRange() {
        return 16.0D;
    }

    @Override
    protected double getDetectorGrace() {
        return 5.0D;
    }

    @Override
    protected double getTurretYawSpeed() {
        return 3.0D;
    }

    @Override
    protected double getTurretPitchSpeed() {
        return 2.0D;
    }

    @Override
    protected double getTurretDepression() {
        return 50.0D;
    }

    @Override
    protected double getTurretElevation() {
        return 90.0D;
    }

    @Override
    protected double getHeightOffset() {
        return 2.25D;
    }

    @Override
    protected double getBarrelLength() {
        return 3.25D;
    }

    @Override
    protected boolean hasThermalVision() {
        return false;
    }

    @Override
    protected void tickClientSpecificAnimations() {
        if (getTargetPos() != null) {
            triggerClientBarrelSpin(45.0F);
        }
    }

    @Override
    protected void updateFiringTick() {
        if (level == null) {
            return;
        }
        timer++;
        if (getTargetPos() == null || timer % 4 != 0) {
            return;
        }
        playTurretSound("hbm:turret.howard_fire", 4.0F, 0.7F + level.random.nextFloat() * 0.3F);
        spawnHowardCasing();
        Entity target = getTarget();
        if (target != null && level.random.nextInt(100) + 1 <= WeaponConfig.ciwsHitrate() * 0.5D) {
            EntityDamageUtil.attackEntityFromIgnoreIFrame(target, ModDamageSources.shrapnel(level),
                    com.hbm.ntm.bullet.SednaDamageScaling.turretBaseDamage("turret_howard_damaged") + level.random.nextInt(6));
        }
        spawnMuzzleLargeExplodeAt(getMuzzlePos().add(rotateLegacyLocal(new Vec3(0.0D, 0.25D, 0.0D))), 1.5F, 1);
    }

    private void spawnHowardCasing() {
        if (level == null || level.isClientSide) {
            return;
        }
        BulletCasingEjectUtil.execute(level, BulletCasingEjectUtil.legacyEjectorRequest(getCasingSpawnPos(),
                LegacyCasingEjectors.TURRET_HOWARD, "DGK", (float) -getRotationPitch(), (float) getRotationYaw(),
                false));
    }

    @Override
    protected Vec3 getCasingSpawnPos() {
        Vec3 pos = getTurretPos();
        Vec3 vec = new Vec3(-0.875D, 0.2D, -0.125D)
                .zRot((float) -getRotationPitch())
                .yRot((float) -(getRotationYaw() + Math.PI * 0.5D));
        return pos.add(vec);
    }
}
