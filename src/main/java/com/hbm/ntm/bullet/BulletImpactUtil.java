package com.hbm.ntm.bullet;

import com.hbm.saveddata.satellites.SatelliteDetector;
import com.hbm.saveddata.satellites.SatelliteDetector.BurstIntensity;
import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.ntm.block.LegacyLayeringBlock;
import com.hbm.ntm.block.ShotDetonatableBlock;
import com.hbm.ntm.compat.CompatExternal;
import com.hbm.ntm.damage.DamageClass;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.entity.effect.EmpBlastEntity;
import com.hbm.ntm.entity.effect.FireLingeringEntity;
import com.hbm.ntm.explosion.ExplosionLarge;
import com.hbm.ntm.explosion.ExplosionNukeGeneric;
import com.hbm.ntm.explosion.NuclearExplosionUtil;
import com.hbm.ntm.explosion.vnt.ExplosionVnt;
import com.hbm.ntm.explosion.vnt.WeaponExplosionUtil;
import com.hbm.ntm.explosion.vnt.standard.BlockAllocatorBulkie;
import com.hbm.ntm.explosion.vnt.standard.BlockAllocatorStandard;
import com.hbm.ntm.explosion.vnt.standard.BlockMutatorBalefire;
import com.hbm.ntm.explosion.vnt.standard.BlockMutatorDebris;
import com.hbm.ntm.explosion.vnt.standard.BlockMutatorFire;
import com.hbm.ntm.explosion.vnt.standard.BlockProcessorStandard;
import com.hbm.ntm.explosion.vnt.standard.EntityProcessorCrossSmooth;
import com.hbm.ntm.explosion.vnt.standard.ExplosionEffectStandard;
import com.hbm.ntm.explosion.vnt.standard.ExplosionEffectWeapon;
import com.hbm.ntm.explosion.vnt.standard.PlayerProcessorStandard;
import com.hbm.ntm.fluid.HbmExtinguishType;
import com.hbm.ntm.fluid.HbmFluidRepairable;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.particle.LegacyConfettiUtil;
import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.radiation.ArmorUtil;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModEffects;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.LegacyPolaroidVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class BulletImpactUtil {
    public static BlockImpactResult applyBlockImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable BlockPos hitBlock) {
        return applyBlockImpactEffects(config, level, position, source, hitBlock, false);
    }

    public static BlockImpactResult applyBlockImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable BlockPos hitBlock, boolean inGround) {
        return applyBlockImpactEffects(config, level, position, source, hitBlock, null, inGround);
    }

    public static BlockImpactResult applyBlockImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable BlockPos hitBlock, @Nullable Direction hitSide, boolean inGround) {
        return applyBlockImpactEffects(config, level, position, source, hitBlock, hitSide, inGround, 0.0F);
    }

    public static BlockImpactResult applyBlockImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable BlockPos hitBlock, @Nullable Direction hitSide, boolean inGround,
            float impactDamage) {
        return applyBlockImpactEffects(config, level, position, source, hitBlock, hitSide, inGround, impactDamage,
                true);
    }

    static BlockImpactResult applyBlockImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable BlockPos hitBlock, @Nullable Direction hitSide, boolean inGround,
            float impactDamage, boolean touchBlock) {
        return applyBlockImpactEffects(config, level, position, source, hitBlock, hitSide, inGround, impactDamage,
                touchBlock, null);
    }

    static BlockImpactResult applyBlockImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable BlockPos hitBlock, @Nullable Direction hitSide, boolean inGround,
            float impactDamage, boolean touchBlock, @Nullable Entity projectile) {
        if (config == null || level == null || position == null) {
            return BlockImpactResult.NONE;
        }

        boolean discard = shouldDiscardAfterBlockImpact(config, hitBlock != null, inGround);
        if (level.isClientSide()) {
            return new BlockImpactResult(discard, false, false, false, false, false, false, false, false, false,
                    false, Collections.emptyList());
        }

        if (config.hasBehavior(BulletBehaviorTag.SHREDDER_BEAM_SPLIT)) {
            return applyShredderBeamImpact(config, level, projectile, source, position,
                    hitBlock == null ? null : hitSide, impactDamage);
        }

        if (hitBlock != null) {
            position = legacyBeamBlockImpactPosition(config, position, hitSide);
        }

        boolean fire = applyIncendiaryBlocks(config, level, position);
        boolean extinguish = applyFireExtinguishBlocks(config, level, hitBlock, position);
        boolean extinguisherRepair = applyFireExtinguisherRepair(config, level, hitBlock);
        boolean extinguisherPlacement = !extinguisherRepair
                && applyFireExtinguisherPlacement(config, level, hitBlock, hitSide, position);
        boolean emp = applyEmp(config, level, position);
        boolean jolt = applyJolt(config, level, position);
        boolean explosion = applyExplosion(config, level, position, source, hitSide,
                impactDamage(config, impactDamage));
        boolean shrapnel = applyShrapnel(config, level, position, source);
        boolean nuke = applyNuke(config, level, position);
        boolean flameBlockIgnited = applyFlameBlockImpact(config, level, hitBlock, hitSide);
        fire |= flameBlockIgnited;
        boolean lingeringFire = applyLegacyExplosiveLingeringFire(config, level, position);
        lingeringFire |= applyLegacyFlamerLingeringFire(config, level, position, hitBlock, flameBlockIgnited);
        lingeringFire |= applyLegacyBeamLingeringFire(config, level, position, hitBlock, flameBlockIgnited);
        boolean specialBehavior = applyTaggedImpactEffects(config, level, position, source, hitSide,
                impactDamage(config, impactDamage));
        List<BulletSpecialSpawnUtil.SpawnRequest> spawnRequests =
                BulletSpecialSpawnUtil.collectImpactSpawnRequests(config, level, source, position, null, hitSide,
                        impactDamage(config, impactDamage), true);
        BlockBreakResult blockBreak = touchBlock ? applyBlockBreak(config, level, hitBlock, source)
                : BlockBreakResult.NONE;
        return new BlockImpactResult(discard, fire || lingeringFire, emp, jolt, explosion, shrapnel, nuke,
                specialBehavior || lingeringFire || extinguish || extinguisherRepair || extinguisherPlacement,
                blockBreak.destroyedBlock() || blockBreak.brokeGlass() || blockBreak.shotDetonated(),
                blockBreak.shotDetonated(), extinguish, spawnRequests,
                hitBlock != null && config.plink() == BulletPlink.ENERGY ? position : null);
    }

    public static EntityImpactResult applyEntityImpactEffects(BulletConfig config, Entity target,
            @Nullable Entity source, @Nullable Vec3 position) {
        return applyEntityImpactEffects(config, target, source, position, null);
    }

    public static EntityImpactResult applyEntityImpactEffects(BulletConfig config, Entity target,
            @Nullable Entity source, @Nullable Vec3 position, @Nullable RandomSource random) {
        return applyEntityImpactEffects(config, target, source, position, random, 0.0F);
    }

    public static EntityImpactResult applyEntityImpactEffects(BulletConfig config, Entity target,
            @Nullable Entity source, @Nullable Vec3 position, @Nullable RandomSource random, float impactDamage) {
        return applyEntityImpactEffects(config, target, source, position, random, impactDamage, null);
    }

    static EntityImpactResult applyEntityImpactEffects(BulletConfig config, Entity target,
            @Nullable Entity source, @Nullable Vec3 position, @Nullable RandomSource random, float impactDamage,
            @Nullable Entity projectile) {
        if (config == null || target == null) {
            return EntityImpactResult.NONE;
        }
        if (config.hasBehavior(BulletBehaviorTag.SHREDDER_BEAM_SPLIT)) {
            BlockImpactResult block = applyShredderBeamImpact(config, target.level(), projectile, source,
                    position == null ? target.position() : position, null, impactDamage);
            return new EntityImpactResult(false, EntityHurtResult.NONE, block);
        }
        boolean lightning = hasAnyBehavior(config, BulletBehaviorTag.LIGHTNING_BEAM_HIT,
                BulletBehaviorTag.LIGHTNING_BEAM_SPLIT);
        EntityHurtResult hurt = lightning ? EntityHurtResult.NONE : applyEntityHurtEffects(config, target, random);
        Vec3 impact = position == null ? target.position() : position;
        BlockImpactResult block = applyBlockImpactEffects(config, target.level(), impact, source, null, null,
                false, impactDamage);
        if (lightning) {
            // XFactoryEnergy applies slowdown only after the explosion, sounds and plasma packets.
            hurt = applyEntityHurtEffects(config, target, random);
        }
        // Each child hits synchronously before the next target's position/range is read.
        BulletSpecialSpawnUtil.spawnLightningSplitSubBeams(config, target.level(), source, target, impact,
                impactDamage(config, impactDamage));
        return new EntityImpactResult(block.discardProjectile(), hurt, block);
    }

    public static EntityHurtResult applyEntityHurtEffects(BulletConfig config, Entity target) {
        return applyEntityHurtEffects(config, target, null);
    }

    public static EntityHurtResult applyEntityHurtEffects(BulletConfig config, Entity target, @Nullable RandomSource random) {
        if (config == null || target == null || target.level().isClientSide()) {
            return EntityHurtResult.NONE;
        }

        boolean fire = false;
        boolean lead = false;
        boolean instakill = false;
        boolean caustic = false;
        boolean extinguished = false;
        int customEffects = 0;
        if (config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_ENTITY)) {
            extinguished = applyEntityExtinguish(target);
        }
        if (config.hasBehavior(BulletBehaviorTag.ENTITY_IGNITE) && target instanceof LivingEntity living
                && !skipsLegacyEntityIgnite(config)) {
            applyEntityIgnite(config, living);
            fire = true;
        }
        if (config.incendiaryTicks() > 0 && !hasAnyBehavior(config,
                BulletBehaviorTag.INCENDIARY_EXPLODE,
                BulletBehaviorTag.PHOSPHORUS_EXPLODE)) {
            target.setSecondsOnFire(config.incendiaryTicks());
            fire = true;
        }
        if (config.hasBehavior(BulletBehaviorTag.INCENDIARY_PHOSPHORUS) && target instanceof LivingEntity living) {
            HbmLivingProperties.ensurePhosphorus(living, 300);
            fire = true;
        }
        if (config.hasBehavior(BulletBehaviorTag.INFRARED_BEAM_HIT) && target instanceof LivingEntity living) {
            HbmLivingProperties.ensureFire(living, 100);
            fire = true;
        }
        if (config.hasBehavior(BulletBehaviorTag.BLACK_FIRE_BEAM_HIT) && target instanceof LivingEntity living) {
            HbmLivingProperties.addBlackFire(living, 200);
            fire = true;
        }
        if (hasAnyBehavior(config, BulletBehaviorTag.LIGHTNING_BEAM_HIT,
                BulletBehaviorTag.LIGHTNING_BEAM_SPLIT) && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 9));
            living.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 9));
            customEffects += 2;
        }

        RandomSource roll = random == null ? target.level().random : random;
        if (config.leadChance() > 0 && target instanceof LivingEntity living
                && roll.nextInt(100) < config.leadChance()) {
            living.addEffect(new MobEffectInstance(ModEffects.LEAD.get(), 10 * 20, 0));
            lead = true;
        }

        if (config.instakill() && target instanceof LivingEntity living
                && !(target instanceof Player player && player.isCreative())) {
            living.setHealth(0.0F);
            instakill = true;
        }

        if (config.caustic() > 0 && target instanceof Player player) {
            ArmorUtil.damageSuitAll(player, config.caustic());
            caustic = true;
        }

        if (!config.effects().isEmpty() && target instanceof LivingEntity living) {
            for (MobEffectInstance effect : config.effects()) {
                living.addEffect(new MobEffectInstance(effect));
                customEffects++;
            }
        }

        return new EntityHurtResult(fire, lead, instakill, caustic, extinguished, customEffects);
    }

    public static boolean shouldDiscardAfterBlockImpact(BulletConfig config, boolean hasBlockHit, boolean inGround) {
        if (config == null) {
            return false;
        }
        if (hasBlockHit && config.hasBehavior(BulletBehaviorTag.CHARGE_HOOK_STICK)) {
            return false;
        }
        if (hasBlockHit) {
            return !config.liveAfterImpact() && !config.spectral() && !inGround;
        }
        return !config.penetrates();
    }

    /** XFactoryTool's onImpact runs before MK4's inGround/dead dispatcher gate. */
    static BlockImpactResult applyLegacyChargeHookImpact(Entity projectile, Vec3 hitPosition,
            BlockPos hitBlock, @Nullable Direction side) {
        Vec3 motion = projectile.getDeltaMovement();
        com.hbm.ntm.util.Vec3NT offset = new com.hbm.ntm.util.Vec3NT(-motion.x, -motion.y, -motion.z)
                .normalizeSelf().multiply(0.05D);
        Vec3 stuckPosition = hitPosition.add(offset.xCoord, offset.yCoord, offset.zCoord);
        projectile.setPos(stuckPosition.x, stuckPosition.y, stuckPosition.z);
        if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
            bullet.getStuck(hitBlock, side);
        }
        return new BlockImpactResult(false, false, false, false, false, false, false, false,
                false, false, false, Collections.emptyList(), stuckPosition);
    }

    public static boolean shouldDiscardAfterEntityImpact(BulletConfig config) {
        return config != null && !config.penetrates();
    }

    static boolean usesLegacyFireExtinguisher(BulletConfig config) {
        return config.hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)
                && hasAnyBehavior(config, BulletBehaviorTag.FIRE_EXTINGUISH_WATER,
                        BulletBehaviorTag.FIRE_EXTINGUISH_FOAM, BulletBehaviorTag.FIRE_EXTINGUISH_SAND);
    }

    /** Complete XFactoryTool onRicochet callback, including the entity-hit MOP's zero block fields. */
    static BlockImpactResult applyLegacyFireExtinguisherImpact(BulletConfig config, Level level,
            @Nullable Entity projectile, BlockPos hitBlock, @Nullable Direction side) {
        if (level.isClientSide() || projectile == null || projectile.isRemoved()
                || projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet && bullet.inGround()) {
            return BlockImpactResult.NONE;
        }
        boolean water = config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_WATER);
        boolean foam = config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_FOAM);
        boolean fizz = false;
        if (water || foam) {
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = hitBlock.offset(dx, dy, dz);
                BlockState state = level.getBlockState(pos);
                if (water ? state.is(Blocks.FIRE) || isLegacyFoam(state) : isLegacyFireMaterial(state)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    fizz = true;
                }
            }
        }
        BlockEntity core = CompatExternal.getCoreFromPos(level, hitBlock);
        if (core instanceof HbmFluidRepairable repairable) {
            repairable.tryExtinguish(water ? HbmExtinguishType.WATER
                    : foam ? HbmExtinguishType.FOAM : HbmExtinguishType.SAND);
            if (!water) return fireExtinguisherResult(false, fizz, true);
        }
        boolean placed = false;
        if (!water) {
            BlockPos target = hitBlock;
            if (level.random.nextBoolean() && side != null) target = target.relative(side);
            BlockState state = level.getBlockState(target);
            BlockState layer = (foam ? ModBlocks.FOAM_LAYER.get() : ModBlocks.SAND_BORON_LAYER.get()).defaultBlockState();
            boolean sameLayer = state.is(layer.getBlock());
            // Legacy foam is always replaceable; sand explicitly accepts its own layer.
            if ((state.canBeReplaced() || sameLayer) && layer.canSurvive(level, target)) {
                BlockState next = sameLayer
                        ? state.getValue(LegacyLayeringBlock.LAYERS) < 7
                                ? state.setValue(LegacyLayeringBlock.LAYERS, state.getValue(LegacyLayeringBlock.LAYERS) + 1)
                                : (foam ? ModBlocks.BLOCK_FOAM.get() : ModBlocks.SAND_BORON.get()).defaultBlockState()
                        : layer;
                level.setBlock(target, next, 3);
                placed = true;
                if (!foam && isLegacyFireMaterial(state)) fizz = true;
            }
        }
        if (fizz) {
            LegacySoundPlayer.playSoundEffect(level, projectile.getX(), projectile.getY(), projectile.getZ(),
                    "random.fizz", 1.0F, 1.5F + level.random.nextFloat() * 0.5F);
        }
        if (water) {
            if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
                bullet.applyLegacyExplosionDeath();
            } else projectile.discard();
        }
        return fireExtinguisherResult(water, fizz, placed || core instanceof HbmFluidRepairable);
    }

    private static BlockImpactResult fireExtinguisherResult(boolean discard, boolean fizz, boolean special) {
        return new BlockImpactResult(discard, false, false, false, false, false, false, special,
                false, false, fizz, Collections.emptyList());
    }

    private static boolean isLegacyFireMaterial(BlockState state) {
        return state.getBlock() instanceof BaseFireBlock || state.is(ModBlocks.FIRE_DIGAMMA.get());
    }

    private static boolean applyIncendiaryBlocks(BulletConfig config, Level level, Vec3 position) {
        if (config.incendiaryTicks() <= 0 || hasAnyBehavior(config,
                BulletBehaviorTag.INCENDIARY_EXPLODE,
                BulletBehaviorTag.PHOSPHORUS_EXPLODE)) {
            return false;
        }
        BlockPos base = legacyCastPos(position.x, position.y, position.z);
        boolean placed = false;
        placed |= maybeSetFire(level, base);
        placed |= maybeSetFire(level, base.east());
        placed |= maybeSetFire(level, base.west());
        placed |= maybeSetFire(level, base.above());
        placed |= maybeSetFire(level, base.below());
        placed |= maybeSetFire(level, base.south());
        placed |= maybeSetFire(level, base.north());
        return placed;
    }

    private static boolean applyLegacyExplosiveLingeringFire(BulletConfig config, Level level, Vec3 position) {
        if (!hasAnyBehavior(config, BulletBehaviorTag.INCENDIARY_EXPLODE,
                BulletBehaviorTag.PHOSPHORUS_EXPLODE)) {
            return false;
        }
        LegacyLingeringFire fire = legacyLingeringFire(config);
        if (fire == null) {
            return false;
        }
        FireLingeringEntity entity = FireLingeringEntity.create(level, position.x, position.y, position.z,
                fire.fireType(), fire.width(), fire.height(), fire.duration());
        boolean spawned = level.addFreshEntity(entity);
        boolean placed = placeLegacyLingeringFireBlocks(level, position, fire.blockRadius());
        return spawned || placed;
    }

    @Nullable
    private static LegacyLingeringFire legacyLingeringFire(BulletConfig config) {
        boolean phosphorus = config.hasBehavior(BulletBehaviorTag.PHOSPHORUS_EXPLODE);
        String legacyName = config.legacyName();
        if (legacyName.startsWith("g40_")) {
            return new LegacyLingeringFire(5.0F, 2.0F, phosphorus ? 400 : 200, 1,
                    phosphorus ? FireLingeringEntity.TYPE_PHOSPHORUS : FireLingeringEntity.TYPE_DIESEL);
        }
        if (legacyName.startsWith("rocket_")) {
            return new LegacyLingeringFire(6.0F, 2.0F, phosphorus ? 600 : 300, 2,
                    phosphorus ? FireLingeringEntity.TYPE_PHOSPHORUS : FireLingeringEntity.TYPE_DIESEL);
        }
        return null;
    }

    private static boolean applyLegacyFlamerLingeringFire(BulletConfig config, Level level, Vec3 position,
            @Nullable BlockPos hitBlock, boolean flameBlockIgnited) {
        if (hitBlock == null) {
            return false;
        }
        LegacyLingeringFire fire = legacyFlamerLingeringFire(config, flameBlockIgnited);
        if (fire == null) {
            return false;
        }
        FireLingeringEntity entity = FireLingeringEntity.create(level, position.x, position.y, position.z,
                fire.fireType(), fire.width(), fire.height(), fire.duration());
        AABB duplicateCheck = new AABB(position, position)
                .inflate(fire.width() / 2.0D + 0.5D, fire.height() / 2.0D + 0.5D,
                        fire.width() / 2.0D + 0.5D);
        if (!level.getEntitiesOfClass(FireLingeringEntity.class, duplicateCheck).isEmpty()) {
            return true;
        }
        return level.addFreshEntity(entity);
    }

    static EntityHurtResult applyLegacyFlamerEntityIgnite(BulletConfig config, Entity target) {
        if (!(target instanceof LivingEntity living) || target.level().isClientSide()) return EntityHurtResult.NONE;
        applyEntityIgnite(config, living);
        return new EntityHurtResult(true, false, false, false, false, 0);
    }

    static BlockImpactResult applyLegacyFlamerImpact(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity owner, Vec3 position, @Nullable BlockPos hitBlock, @Nullable Direction side, float damage) {
        if (level.isClientSide()) return BlockImpactResult.NONE;
        boolean daybreaker = config.hasBehavior(BulletBehaviorTag.STANDARD_EXPLODE);
        boolean gas = config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_GAS);
        boolean balefire = config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_BALEFIRE);
        if (daybreaker) {
            WeaponExplosionUtil.smooth(level, position.x, position.y, position.z, config.explosive(), owner,
                    damage, 1.0D, false, config.armorThresholdNegation(), config.armorPiercingPercent()).explode();
            if (!gas && hitBlock != null) spawnLegacyFlamerFire(config, level, projectile, position);
            killLegacyFlamer(projectile);
        } else {
            if (hitBlock == null || side == null || projectile != null && (projectile.isRemoved()
                    || projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet
                    && bullet.inGround())) return BlockImpactResult.NONE;
            if (!balefire) {
                BlockState block = level.getBlockState(hitBlock);
                if (block.isFlammable(level, hitBlock, side.getOpposite())) {
                    BlockPos firePosition = hitBlock.relative(side);
                    if (level.getBlockState(firePosition).isAir()) {
                        level.setBlock(firePosition, Blocks.FIRE.defaultBlockState(), 3);
                        return new BlockImpactResult(false, true, false, false, false, false, false, false,
                                false, false, false, Collections.emptyList(),
                                projectile == null ? null : projectile.position());
                    }
                }
                killLegacyFlamer(projectile);
            }
            if (!gas) spawnLegacyFlamerFire(config, level, projectile, position);
        }
        return new BlockImpactResult(true, !gas, false, false, daybreaker, false, false, !gas,
                false, false, false, Collections.emptyList(), projectile == null ? null : projectile.position());
    }

    private static void killLegacyFlamer(@Nullable Entity projectile) {
        if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
            bullet.applyLegacyExplosionDeath();
        }
    }

    private static void spawnLegacyFlamerFire(BulletConfig config, Level level, @Nullable Entity projectile,
            Vec3 position) {
        LegacyLingeringFire fire = legacyFlamerLingeringFire(config, false);
        if (fire == null) return;
        AABB bounds = new AABB(position, position).inflate((double) (fire.width() / 2.0F) + 0.5D,
                (double) (fire.height() / 2.0F) + 0.5D, (double) (fire.width() / 2.0F) + 0.5D);
        if (level.getEntitiesOfClass(FireLingeringEntity.class, bounds).isEmpty()) {
            FireLingeringEntity entity = FireLingeringEntity.create(level, position.x, position.y, position.z,
                    fire.fireType(), fire.width(), fire.height(), fire.duration());
            level.addFreshEntity(entity);
        }
        killLegacyFlamer(projectile);
    }

    @Nullable
    private static LegacyLingeringFire legacyFlamerLingeringFire(BulletConfig config, boolean flameBlockIgnited) {
        String legacyName = config.legacyName();
        if (legacyName.contains("_gas")) {
            return null;
        }
        if (legacyName.startsWith("flame_daybreaker_diesel")) {
            return new LegacyLingeringFire(6.0F, 2.0F, 200, 0, FireLingeringEntity.TYPE_DIESEL);
        }
        if (legacyName.startsWith("flame_daybreaker_napalm")) {
            return new LegacyLingeringFire(6.0F, 2.0F, 300, 0, FireLingeringEntity.TYPE_DIESEL);
        }
        if (legacyName.startsWith("flame_daybreaker_balefire")) {
            return new LegacyLingeringFire(7.5F, 2.5F, 400, 0, FireLingeringEntity.TYPE_BALEFIRE);
        }
        if (config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_BALEFIRE)) {
            return new LegacyLingeringFire(3.0F, 1.0F, 300, 0, FireLingeringEntity.TYPE_BALEFIRE);
        }
        if (flameBlockIgnited) {
            return null;
        }
        if (config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_DIESEL)) {
            return new LegacyLingeringFire(2.0F, 1.0F, 100, 0, FireLingeringEntity.TYPE_DIESEL);
        }
        if (config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_NAPALM)) {
            return new LegacyLingeringFire(2.5F, 1.0F, 200, 0, FireLingeringEntity.TYPE_DIESEL);
        }
        return null;
    }

    private static boolean applyLegacyBeamLingeringFire(BulletConfig config, Level level, Vec3 position,
            @Nullable BlockPos hitBlock, boolean flameBlockIgnited) {
        if (hitBlock == null) {
            return false;
        }
        LegacyLingeringFire fire = legacyBeamLingeringFire(config, flameBlockIgnited);
        if (fire == null) {
            return false;
        }
        FireLingeringEntity entity = FireLingeringEntity.create(level, position.x, position.y, position.z,
                fire.fireType(), fire.width(), fire.height(), fire.duration());
        return level.addFreshEntity(entity);
    }

    @Nullable
    private static LegacyLingeringFire legacyBeamLingeringFire(BulletConfig config, boolean flameBlockIgnited) {
        if (config.hasBehavior(BulletBehaviorTag.BLACK_FIRE_BEAM_HIT)) {
            return new LegacyLingeringFire(7.5F, 2.0F, 200, 0, FireLingeringEntity.TYPE_BLACK);
        }
        if (config.hasBehavior(BulletBehaviorTag.INFRARED_BEAM_HIT) && !flameBlockIgnited) {
            return new LegacyLingeringFire(2.0F, 1.0F, 100, 0, FireLingeringEntity.TYPE_DIESEL);
        }
        return null;
    }

    private static boolean placeLegacyLingeringFireBlocks(Level level, Vec3 position, int radius) {
        BlockPos center = legacyFloorPos(position.x, position.y, position.z);
        boolean placed = false;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.getBlockState(pos).isAir()) {
                        continue;
                    }
                    for (Direction direction : Direction.values()) {
                        BlockPos neighbor = pos.relative(direction);
                        if (level.getBlockState(neighbor).isFlammable(level, neighbor, direction.getOpposite())) {
                            placed |= level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 3);
                            break;
                        }
                    }
                }
            }
        }
        return placed;
    }

    private static boolean maybeSetFire(Level level, BlockPos pos) {
        if (level.random.nextInt(3) != 0 || !level.getBlockState(pos).isAir()) {
            return false;
        }
        return level.setBlock(pos, Blocks.FIRE.defaultBlockState(), 3);
    }

    private static boolean applyFlameBlockImpact(BulletConfig config, Level level, @Nullable BlockPos hitBlock,
            @Nullable Direction hitSide) {
        if (hitBlock == null || hitSide == null || !hasAnyBehavior(config,
                BulletBehaviorTag.FLAME_LINGER_DIESEL,
                BulletBehaviorTag.FLAME_LINGER_GAS,
                BulletBehaviorTag.FLAME_LINGER_NAPALM,
                BulletBehaviorTag.INFRARED_BEAM_HIT)) {
            return false;
        }
        boolean legacyFlamer = hasAnyBehavior(config,
                BulletBehaviorTag.FLAME_LINGER_DIESEL,
                BulletBehaviorTag.FLAME_LINGER_GAS,
                BulletBehaviorTag.FLAME_LINGER_NAPALM,
                BulletBehaviorTag.FLAME_LINGER_BALEFIRE);
        if (legacyFlamer && config.legacyName().startsWith("flame_daybreaker_")) {
            return false;
        }
        BlockState hitState = level.getBlockState(hitBlock);
        Direction flammableSide = hitSide.getOpposite();
        if (!hitState.isFlammable(level, hitBlock, flammableSide)) {
            return false;
        }
        BlockPos firePos = hitBlock.relative(hitSide);
        if (!level.getBlockState(firePos).isAir()) {
            return false;
        }
        if (config.hasBehavior(BulletBehaviorTag.INFRARED_BEAM_HIT)) {
            // XFactoryEnergy.LAMBDA_IR_HIT returns after this attempt, irrespective
            // of setBlock's result. It uses ordinary fire without an extra sound.
            level.setBlock(firePos, Blocks.FIRE.defaultBlockState(), 3);
            return true;
        }
        BlockState fireState = BaseFireBlock.getState(level, firePos);
        if (!fireState.canSurvive(level, firePos)) {
            return false;
        }
        boolean placed = level.setBlock(firePos, fireState, 3);
        return placed;
    }

    private static boolean skipsLegacyEntityIgnite(BulletConfig config) {
        return config.legacyName().startsWith("flame_daybreaker_");
    }

    private static boolean applyEntityExtinguish(Entity target) {
        boolean changed = target.getRemainingFireTicks() > 0;
        target.clearFire();
        if (target instanceof LivingEntity living) {
            changed |= HbmLivingProperties.hasTemperatureEffects(living);
            HbmLivingProperties.clearTemperatureEffects(living);
        }
        return changed;
    }

    private static boolean applyFireExtinguisherRepair(BulletConfig config, Level level, @Nullable BlockPos hitBlock) {
        HbmExtinguishType type = extinguisherRepairType(config);
        if (type == null || hitBlock == null) {
            return false;
        }
        BlockEntity core = CompatExternal.getCoreFromPos(level, hitBlock);
        if (!(core instanceof HbmFluidRepairable repairable)) {
            return false;
        }
        repairable.tryExtinguish(type);
        return true;
    }

    @Nullable
    private static HbmExtinguishType extinguisherRepairType(BulletConfig config) {
        if (config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_WATER)) {
            return HbmExtinguishType.WATER;
        }
        if (config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_FOAM)) {
            return HbmExtinguishType.FOAM;
        }
        if (config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_SAND)) {
            return HbmExtinguishType.SAND;
        }
        return null;
    }

    private static void applyEntityIgnite(BulletConfig config, LivingEntity target) {
        if (config.hasBehavior(BulletBehaviorTag.BALEFIRE_VISUAL)
                || config.hasBehavior(BulletBehaviorTag.FLAME_LINGER_BALEFIRE)) {
            HbmLivingProperties.ensureBalefire(target, 200);
            return;
        }
        if (isLegacyG26Flare(config)) {
            HbmLivingProperties.addFire(target, 200);
            return;
        }
        HbmLivingProperties.ensureFire(target, hasAnyBehavior(config,
                BulletBehaviorTag.FLAME_LINGER_DIESEL,
                BulletBehaviorTag.FLAME_LINGER_GAS,
                BulletBehaviorTag.FLAME_LINGER_NAPALM) ? 100 : 200);
    }

    private static boolean isLegacyG26Flare(BulletConfig config) {
        return config.legacyName().startsWith("g26_flare");
    }

    private static boolean applyFireExtinguishBlocks(BulletConfig config, Level level, @Nullable BlockPos hitBlock,
            Vec3 position) {
        if (!hasAnyBehavior(config, BulletBehaviorTag.FIRE_EXTINGUISH_WATER,
                BulletBehaviorTag.FIRE_EXTINGUISH_FOAM, BulletBehaviorTag.FIRE_EXTINGUISH_SAND)) {
            return false;
        }
        BlockPos center = hitBlock == null ? legacyFloorPos(position.x, position.y, position.z) : hitBlock;
        boolean changed = false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (isExtinguishableFire(state)
                    || (config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_WATER) && isLegacyFoam(state))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                changed = true;
            }
        }
        if (changed) {
            level.playSound(null, center, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
                    1.0F, 1.5F + level.random.nextFloat() * 0.5F);
        }
        return changed;
    }

    private static boolean applyFireExtinguisherPlacement(BulletConfig config, Level level,
            @Nullable BlockPos hitBlock, @Nullable Direction hitSide, Vec3 position) {
        if (!hasAnyBehavior(config, BulletBehaviorTag.FIRE_EXTINGUISH_FOAM,
                BulletBehaviorTag.FIRE_EXTINGUISH_SAND)) {
            return false;
        }
        BlockPos target = hitBlock == null ? legacyFloorPos(position.x, position.y, position.z) : hitBlock;
        if (hitSide != null && level.random.nextBoolean()) {
            target = target.relative(hitSide);
        }
        boolean foam = config.hasBehavior(BulletBehaviorTag.FIRE_EXTINGUISH_FOAM);
        BlockState layerState = foam ? ModBlocks.FOAM_LAYER.get().defaultBlockState()
                : ModBlocks.SAND_BORON_LAYER.get().defaultBlockState();
        BlockState fullState = foam ? ModBlocks.BLOCK_FOAM.get().defaultBlockState()
                : ModBlocks.SAND_BORON.get().defaultBlockState();
        BlockState currentState = level.getBlockState(target);
        if (currentState.is(layerState.getBlock())) {
            int layers = currentState.getValue(LegacyLayeringBlock.LAYERS);
            // XFactoryTool increments legacy metadata 0..6, then replaces the
            // seventh thin layer with the full foam/boron-sand block. Metadata
            // 7 remains representable by LegacyLayeringBlock for generic legacy
            // state fidelity, but this fire-extinguisher path never creates it.
            return level.setBlock(target, layers < 7
                    ? currentState.setValue(LegacyLayeringBlock.LAYERS, layers + 1)
                    : fullState, 3);
        }
        if (!currentState.canBeReplaced() || !layerState.canSurvive(level, target)) {
            return false;
        }
        return level.setBlock(target, layerState, 3);
    }

    private static boolean isExtinguishableFire(BlockState state) {
        return state.is(Blocks.FIRE)
                || state.is(Blocks.SOUL_FIRE)
                || state.is(ModBlocks.FIRE_DIGAMMA.get())
                || state.is(ModBlocks.BALEFIRE.get());
    }

    private static boolean isLegacyFoam(BlockState state) {
        return state.is(ModBlocks.BLOCK_FOAM.get()) || state.is(ModBlocks.FOAM_LAYER.get());
    }

    private static boolean applyEmp(BulletConfig config, Level level, Vec3 position) {
        if (config.emp() <= 0) {
            return false;
        }
        ExplosionNukeGeneric.empBlast(level, legacyRoundPos(position.x), legacyRoundPos(position.y),
                legacyRoundPos(position.z), config.emp());
        if (config.emp() > 3) {
            level.addFreshEntity(EmpBlastEntity.create(level, position.x, position.y + 0.5D, position.z,
                    config.emp()));
        }
        return true;
    }

    private static boolean applyJolt(BulletConfig config, Level level, Vec3 position) {
        if (config.jolt() <= 0.0D) {
            return false;
        }
        ExplosionLarge.jolt(level, position.x, position.y, position.z, config.jolt(), 150, 0.25D);
        return true;
    }

    private static boolean applyExplosion(BulletConfig config, Level level, Vec3 position, @Nullable Entity source,
            @Nullable Direction hitSide, float impactDamage) {
        if (applyMiniNukeImpact(config, level, position, impactDamage)) {
            return true;
        }
        if (applyLegacySpecialVntImpact(config, level, position, source, impactDamage)) {
            return true;
        }
        if (config.explosive() <= 0.0F) {
            return false;
        }
        if (hasAnyBehavior(config, BulletBehaviorTag.TINY_EXPLODE,
                BulletBehaviorTag.GRENADE_TINY_EXPLOSIVE_PELLET)) {
            Vec3 explosionPosition = tinyExplosionPosition(position, hitSide);
            WeaponExplosionUtil.explodeTinySmooth(level, explosionPosition.x, explosionPosition.y, explosionPosition.z,
                    config.explosive(), source, Math.max(1.0F, impactDamage), 0.5D,
                    config.armorThresholdNegation(), config.armorPiercingPercent(), 0.25D);
            return true;
        }
        if (hasAnyBehavior(config, BulletBehaviorTag.DEMO_EXPLODE,
                BulletBehaviorTag.TURRET_240_VNT_EXPLODE,
                BulletBehaviorTag.CHARGE_MORTAR_EXPLODE,
                BulletBehaviorTag.CHARGE_MORTAR_CHARGE_EXPLODE,
                BulletBehaviorTag.MINI_NUKE_DEMO,
                BulletBehaviorTag.MINI_NUKE_BALEFIRE)) {
            WeaponExplosionUtil.smooth(level, position.x, position.y, position.z,
                    config.explosive(), source, Math.max(1.0F, impactDamage), 1.0D, true,
                    config.armorThresholdNegation(), config.armorPiercingPercent()).explode();
            return true;
        }
        if (hasAnyBehavior(config, BulletBehaviorTag.STANDARD_EXPLODE,
                BulletBehaviorTag.HEAT_EXPLODE,
                BulletBehaviorTag.INCENDIARY_EXPLODE,
                BulletBehaviorTag.PHOSPHORUS_EXPLODE,
                BulletBehaviorTag.TURRET_240_STANDARD_EXPLODE,
                BulletBehaviorTag.MINI_NUKE_STANDARD,
                BulletBehaviorTag.MINI_NUKE_TINYTOT,
                BulletBehaviorTag.MINI_NUKE_HIVE)) {
            WeaponExplosionUtil.smooth(level, position.x, position.y, position.z,
                    config.explosive(), source, Math.max(1.0F, impactDamage), 1.0D, false,
                    config.armorThresholdNegation(), config.armorPiercingPercent()).explode();
            return true;
        }
        WeaponExplosionUtil.explodeStandard(level, position.x, position.y, position.z, config.explosive(), source,
                config.blockDamage(), config.incendiaryTicks() > 0);
        return true;
    }

    /** Complete simple Lego onImpact callbacks; death remains at the bullet's current position. */
    static BlockImpactResult applyLegacyLegoExplosion(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity owner, @Nullable Entity target, Vec3 hitPosition, @Nullable Direction side, float damage) {
        if (level.isClientSide()) return BlockImpactResult.NONE;
        if (config.hasBehavior(BulletBehaviorTag.FOLLY_NUKE_IMPACT)) {
            if (projectile != null && (target != null && projectile.tickCount < 2 || projectile.isRemoved())) {
                return BlockImpactResult.NONE;
            }
            if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
                bullet.applyLegacyExplosionDeath();
            }
            NuclearExplosionUtil.spawnNuclearCore(level, 100, hitPosition.x, hitPosition.y, hitPosition.z);
            NuclearExplosionUtil.spawnStandardNuclearCloud(level, 100, hitPosition.x, hitPosition.y, hitPosition.z);
            return new BlockImpactResult(true, false, false, false, false, false, true, false,
                    false, false, false, Collections.emptyList(),
                    projectile == null ? null : projectile.position());
        }
        if (BulletDamageUtil.usesLegacyMiniNuke(config)) {
            return applyLegacyMiniNukeImpact(config, level, projectile, owner, target, hitPosition, damage);
        }
        if (hasAnyBehavior(config, BulletBehaviorTag.CHARGE_MORTAR_EXPLODE,
                BulletBehaviorTag.CHARGE_MORTAR_CHARGE_EXPLODE)) {
            if (target != null && target == owner && projectile != null && projectile.tickCount < 3) {
                return BlockImpactResult.NONE;
            }
            applyLegacySpecialVntImpact(config, level, hitPosition, owner, damage);
            if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
                bullet.applyLegacyExplosionDeath();
            }
            return new BlockImpactResult(true, false, false, false, true, false, false, false,
                    false, false, false, Collections.emptyList(),
                    projectile == null ? null : projectile.position());
        }
        LegacyLingeringFire lingering = hasAnyBehavior(config, BulletBehaviorTag.INCENDIARY_EXPLODE,
                BulletBehaviorTag.PHOSPHORUS_EXPLODE) ? legacyLingeringFire(config) : null;
        boolean grenadePellet = config.hasBehavior(BulletBehaviorTag.GRENADE_TINY_EXPLOSIVE_PELLET)
                || config.hasBehavior(BulletBehaviorTag.GRENADE_HEAVY_EXPLOSIVE_PELLET);
        if (grenadePellet && projectile != null && projectile.tickCount < 2) {
            return BlockImpactResult.NONE;
        }
        if (target != null && projectile != null && projectile.tickCount < 3
                && (config.legacyName().startsWith("rocket_")
                || target == owner && (config.hasBehavior(BulletBehaviorTag.TINY_EXPLODE) && !grenadePellet
                || config.hasBehavior(BulletBehaviorTag.HEAT_EXPLODE)
                || lingering != null
                || config.hasBehavior(BulletBehaviorTag.DEMO_EXPLODE)
                && !"cluster_submunition".equals(config.legacyName())))) {
            return BlockImpactResult.NONE;
        }
        if (config.hasBehavior(BulletBehaviorTag.TINY_EXPLODE)) {
            Vec3 position = tinyExplosionPosition(hitPosition, side);
            WeaponExplosionUtil.explodeTinySmooth(level, position.x, position.y, position.z, config.explosive(),
                    owner, damage, 0.5D, config.armorThresholdNegation(), config.armorPiercingPercent(), 0.25D);
        } else {
            boolean demo = config.hasBehavior(BulletBehaviorTag.DEMO_EXPLODE);
            WeaponExplosionUtil.smooth(level, hitPosition.x, hitPosition.y, hitPosition.z,
                    config.explosive(), owner, damage, 1.0D, demo,
                    demo ? 0.0F : config.armorThresholdNegation(), demo ? 0.0F : config.armorPiercingPercent()).explode();
        }
        if (lingering != null) {
            FireLingeringEntity fire = FireLingeringEntity.create(level, hitPosition.x, hitPosition.y,
                    hitPosition.z, lingering.fireType(), lingering.width(), lingering.height(), lingering.duration());
            level.addFreshEntity(fire);
        }
        if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
            bullet.applyLegacyExplosionDeath(hitPosition);
        }
        if (lingering != null) placeLegacyLingeringFireBlocks(level, hitPosition, lingering.blockRadius());
        return new BlockImpactResult(true, lingering != null, false, false, true, false, false, lingering != null,
                false, false, false,
                Collections.emptyList(), projectile == null ? null : projectile.position());
    }

    private static Vec3 tinyExplosionPosition(Vec3 position, @Nullable Direction hitSide) {
        if (hitSide == null) {
            return position;
        }
        return position.add(hitSide.getStepX() * 0.25D, hitSide.getStepY() * 0.25D,
                hitSide.getStepZ() * 0.25D);
    }

    private static boolean applyLegacySpecialVntImpact(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, float impactDamage) {
        String legacyName = config.legacyName();
        if ("cluster_submunition".equals(legacyName)) {
            explodeLegacyBlockVnt(level, position, source, 7.5F, 1.0D, impactDamage);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.DEMO_EXPLODE)) {
            explodeLegacyBlockVnt(level, position, source, config.explosive(), 1.0D, impactDamage);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.TURRET_240_VNT_EXPLODE)) {
            explodeLegacyBlockVnt(level, position, source, 10.0F, 1.0D, impactDamage);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.CHARGE_MORTAR_EXPLODE)) {
            ExplosionVnt explosion = new ExplosionVnt(level, position.x, position.y, position.z, 5.0F, source);
            explosion.setBlockAllocator(new BlockAllocatorBulkie(60.0D, 8))
                    .setBlockProcessor(new BlockProcessorStandard())
                    .setEntityProcessor(new EntityProcessorCrossSmooth(1.0D, impactDamage)
                            .setupPiercing(config.armorThresholdNegation(), config.armorPiercingPercent()))
                    .setPlayerProcessor(new PlayerProcessorStandard())
                    .setEffects(new ExplosionEffectWeapon(10, 2.5F, 1.0F))
                    .explode();
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.CHARGE_MORTAR_CHARGE_EXPLODE)) {
            BlockProcessorStandard processor = new BlockProcessorStandard().setNoDrop();
            processor.withBlockEffect(new BlockMutatorDebris(ModBlocks.legacyBlock("block_slag").get(), 1));
            ExplosionVnt explosion = new ExplosionVnt(level, position.x, position.y, position.z, 15.0F, source);
            explosion.setBlockAllocator(new BlockAllocatorStandard())
                    .setBlockProcessor(processor)
                    .setEntityProcessor(new EntityProcessorCrossSmooth(1.0D, impactDamage)
                            .setupPiercing(config.armorThresholdNegation(), config.armorPiercingPercent()))
                    .setPlayerProcessor(new PlayerProcessorStandard());
            ParticleUtil.spawnLegacyExplosionSmall(level, position.x, position.y + 0.5D, position.z, 15.0F * 2.0F);
            explosion.explode();
            return true;
        }
        return false;
    }

    private static void explodeLegacyBlockVnt(Level level, Vec3 position, @Nullable Entity source, float radius,
            double nodeDistance, float damage) {
        EntityProcessorCrossSmooth entityProcessor =
                new EntityProcessorCrossSmooth(nodeDistance, Math.max(1.0F, damage));
        new ExplosionVnt(level, position.x, position.y, position.z, radius, source)
                .setBlockAllocator(new BlockAllocatorStandard())
                .setBlockProcessor(new BlockProcessorStandard())
                .setEntityProcessor(entityProcessor)
                .setPlayerProcessor(new PlayerProcessorStandard())
                .setEffects(new ExplosionEffectWeapon(10, 2.5F, 1.0F))
                .explode();
    }

    private static BlockImpactResult applyLegacyMiniNukeImpact(BulletConfig config, Level level,
            @Nullable Entity projectile, @Nullable Entity owner, @Nullable Entity target, Vec3 position, float damage) {
        if (projectile != null && (projectile.isRemoved()
                || target != null && target == owner && projectile.tickCount < 3)) {
            return BlockImpactResult.NONE;
        }
        if (projectile instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet) {
            bullet.applyLegacyExplosionDeath();
        }
        boolean high = config.hasBehavior(BulletBehaviorTag.MINI_NUKE_HIGH);
        boolean hive = config.hasBehavior(BulletBehaviorTag.MINI_NUKE_HIVE);
        boolean demo = config.hasBehavior(BulletBehaviorTag.MINI_NUKE_DEMO);
        boolean balefire = config.hasBehavior(BulletBehaviorTag.MINI_NUKE_BALEFIRE);
        boolean tiny = config.hasBehavior(BulletBehaviorTag.MINI_NUKE_TINYTOT);
        if (high) {
            NuclearExplosionUtil.spawnMiniNukeCore(level, 35, position.x, position.y, position.z);
        } else {
            explodeMiniNukeVnt(level, position, demo ? 15.0F : tiny || hive ? 5.0F : 10.0F,
                    hive ? 1.0D : 2.0D, damage, demo || balefire, hive || balefire);
            if (!hive) incrementMiniNukeRadiation(level, position, demo || balefire ? 1.5F : tiny ? 0.25F : 1.0F);
        }
        if (!hive) {
            Vec3 bulletPosition = projectile == null ? position : projectile.position();
            SatelliteDetector.reportEvent(level, SatelliteDetector.DURATION_LOW, BurstIntensity.LOW,
                    bulletPosition.x, bulletPosition.z);
            LegacySoundPlayer.playLegacyMukeExplosion(level, position.x, position.y + 0.5D, position.z);
            CompoundTag data = new CompoundTag();
            data.putString("type", tiny ? ParticleUtil.TYPE_TINY_TOT : ParticleUtil.TYPE_MUKE);
            data.putBoolean("balefire", balefire || LegacyPolaroidVariant.isActive(LegacyPolaroidVariant.P11)
                    || level.random.nextInt(100) == 0);
            // HIGH changes the damage backend, but still renders the same mini-nuke Muke effect.
            data.putBoolean("continuousShockwave", true);
            ParticleUtil.spawnAux(level, position.x, position.y + 0.5D, position.z,
                    position.x, position.y, position.z, data, 250.0D);
        }
        return new BlockImpactResult(true, false, false, false, !high, false, high, false, false, false, false,
                Collections.emptyList(), projectile == null ? null : projectile.position());
    }

    private static boolean applyMiniNukeImpact(BulletConfig config, Level level, Vec3 position, float impactDamage) {
        if (config.hasBehavior(BulletBehaviorTag.MINI_NUKE_STANDARD)) {
            explodeMiniNukeVnt(level, position, 10.0F, 2.0D, impactDamage, false, false);
            incrementMiniNukeRadiation(level, position, 1.0F);
            spawnMiniNukeMush(level, position, false);
            SatelliteDetector.reportEvent(level, SatelliteDetector.DURATION_LOW, BurstIntensity.LOW, position.x,
                    position.z);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.MINI_NUKE_DEMO)) {
            explodeMiniNukeVnt(level, position, 15.0F, 2.0D, impactDamage, true, false);
            incrementMiniNukeRadiation(level, position, 1.5F);
            spawnMiniNukeMush(level, position, false);
            SatelliteDetector.reportEvent(level, SatelliteDetector.DURATION_LOW, BurstIntensity.LOW, position.x,
                    position.z);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.MINI_NUKE_TINYTOT)) {
            explodeMiniNukeVnt(level, position, 5.0F, 2.0D, impactDamage, false, false);
            incrementMiniNukeRadiation(level, position, 0.25F);
            spawnMiniNukeTinyTot(level, position);
            SatelliteDetector.reportEvent(level, SatelliteDetector.DURATION_LOW, BurstIntensity.LOW, position.x,
                    position.z);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.MINI_NUKE_HIVE)) {
            explodeMiniNukeVnt(level, position, 5.0F, 1.0D, impactDamage, false, true);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.MINI_NUKE_BALEFIRE)) {
            explodeMiniNukeVnt(level, position, 10.0F, 2.0D, impactDamage, true, true);
            incrementMiniNukeRadiation(level, position, 1.5F);
            spawnMiniNukeMush(level, position, true);
            return true;
        }
        return false;
    }

    private static void explodeMiniNukeVnt(Level level, Vec3 position, float radius, double nodeDistance,
            float damage, boolean blockDamage, boolean specialEffect) {
        ExplosionVnt explosion = new ExplosionVnt(level, position.x, position.y, position.z, radius);
        if (blockDamage) {
            explosion.setBlockAllocator(new BlockAllocatorStandard(64));
            explosion.setBlockProcessor(new BlockProcessorStandard().withBlockEffect(specialEffect
                    ? new BlockMutatorBalefire()
                    : new BlockMutatorFire()));
        }
        explosion.setEntityProcessor(new EntityProcessorCrossSmooth(nodeDistance, damage)
                .withRangeMod(1.5F))
                .setPlayerProcessor(new PlayerProcessorStandard());
        if (specialEffect && !blockDamage) {
            explosion.setEffects(new ExplosionEffectWeapon(10, 2.5F, 1.0F));
        }
        explosion.explode();
    }

    private static void incrementMiniNukeRadiation(Level level, Vec3 position, float multiplier) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                int distance = Math.abs(x) + Math.abs(z);
                if (distance < 4) {
                    float radiation = 50.0F / (distance + 1.0F) * multiplier;
                    ChunkRadiationManager.proxy.incrementRad(level,
                            BlockPos.containing(Math.floor(position.x + x * 16.0D),
                                    Math.floor(position.y), Math.floor(position.z + z * 16.0D)),
                            radiation);
                }
            }
        }
    }

    private static void spawnMiniNukeMush(Level level, Vec3 position, boolean balefire) {
        LegacySoundPlayer.playLegacyMukeExplosion(level, position.x, position.y + 0.5D, position.z);
        ParticleUtil.spawnMiniNukeVisual(level, position.x, position.y + 0.5D, position.z, ParticleUtil.TYPE_MUKE,
                balefire || level.random.nextInt(100) == 0);
    }

    private static void spawnMiniNukeTinyTot(Level level, Vec3 position) {
        LegacySoundPlayer.playLegacyMukeExplosion(level, position.x, position.y + 0.5D, position.z);
        ParticleUtil.spawnTinyTot(level, position.x, position.y + 0.5D, position.z);
    }

    private static float fixedExplosionDamage(BulletConfig config) {
        return Math.max(1.0F, config.damageMax());
    }

    private static boolean hasAnyBehavior(BulletConfig config, BulletBehaviorTag... behaviors) {
        for (BulletBehaviorTag behavior : behaviors) {
            if (config.hasBehavior(behavior)) {
                return true;
            }
        }
        return false;
    }

    private static boolean applyShrapnel(BulletConfig config, Level level, Vec3 position, @Nullable Entity source) {
        if (config.shrapnel() <= 0) {
            return false;
        }
        ExplosionLarge.spawnShrapnels(level, position.x, position.y, position.z, config.shrapnel(), 1.0F, source);
        return true;
    }

    private static boolean applyNuke(BulletConfig config, Level level, Vec3 position) {
        if (config.nuke() <= 0) {
            return false;
        }
        if (config.hasBehavior(BulletBehaviorTag.FOLLY_NUKE_IMPACT)) {
            return NuclearExplosionUtil.spawnNuclear(level, config.nuke(), position.x, position.y, position.z);
        }
        boolean spawned = NuclearExplosionUtil.spawnNuclearCore(level, config.nuke(), position.x, position.y, position.z);
        if (spawned) {
            ParticleUtil.spawnMuke(level, position.x, position.y + 0.5D, position.z,
                    level.random.nextInt(100) == 0);
            LegacySoundPlayer.playLegacyMukeExplosion(level, position.x, position.y + 0.5D, position.z);
        }
        return spawned;
    }

    private static boolean applyTaggedImpactEffects(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, @Nullable Direction hitSide, float impactDamage) {
        if (hasAnyBehavior(config, BulletBehaviorTag.LIGHTNING_BEAM_HIT,
                BulletBehaviorTag.LIGHTNING_BEAM_SPLIT)) {
            applyLightningBeamHit(level, position, source, impactDamage);
            return true;
        }
        if (config.hasBehavior(BulletBehaviorTag.BATTERY_SOCKET_DISCHARGE_BEAM)) {
            applyBatterySocketDischarge(level, position, source);
            return true;
        }
        return false;
    }

    static Vec3 legacyBeamBlockImpactPosition(BulletConfig config, Vec3 position, @Nullable Direction hitSide) {
        if (hitSide == null) return position;
        double offset = hasAnyBehavior(config, BulletBehaviorTag.LIGHTNING_BEAM_HIT,
                BulletBehaviorTag.LIGHTNING_BEAM_SPLIT) ? 0.5D
                : config.hasBehavior(BulletBehaviorTag.SHREDDER_BEAM_SPLIT) ? 0.1D : 0.0D;
        return offset == 0.0D ? position : position.add(hitSide.getStepX() * offset,
                hitSide.getStepY() * offset, hitSide.getStepZ() * offset);
    }

    private static void applyLightningBeamHit(Level level, Vec3 position, @Nullable Entity source,
            float impactDamage) {
        if (level == null || level.isClientSide() || position == null) {
            return;
        }
        new ExplosionVnt(level, position.x, position.y, position.z, 2.0F, source, false,
                Explosion.BlockInteraction.KEEP)
                .setEntityProcessor(new EntityProcessorCrossSmooth(1.0D, impactDamage)
                        .setDamageClass(DamageClass.ELECTRIC))
                .setPlayerProcessor(new PlayerProcessorStandard())
                .explode();
        LegacySoundPlayer.playLegacyUfoBlast(level, position, 5.0F, 0.9F, 0.2F);
        LegacySoundPlayer.playLegacyFireworksBlast(level, position, 5.0F, 0.5F);

        float yaw = level.random.nextFloat() * 180.0F;
        for (int i = 0; i < 3; i++) {
            ParticleUtil.spawnMovingPlasmaBlast(level, position.x, position.y, position.z,
                    0.5F, 0.5F, 1.0F, -60.0F + 60.0F * i, yaw, 2.0F, 100.0D);
        }
    }

    public static void applyBatterySocketDischarge(Level level, Vec3 position, @Nullable Entity source) {
        if (level == null || level.isClientSide() || position == null) {
            return;
        }
        new ExplosionVnt(level, position.x, position.y, position.z, 5.0F, source, false,
                Explosion.BlockInteraction.KEEP)
                .setEntityProcessor(new EntityProcessorCrossSmooth(1.0D, 20.0F)
                        .setDamageClass(DamageClass.ELECTRIC))
                .setPlayerProcessor(new PlayerProcessorStandard())
                .setEffects(new ExplosionEffectStandard())
                .explode();
        LegacySoundPlayer.playLegacyUfoBlast(level, position, 5.0F, 0.9F, 0.2F);
    }

    public static void applyShredderPulse(Level level, Vec3 position, @Nullable Direction hitSide) {
        applyShredderPulse(level, position, hitSide, 0.0F, 0.0F);
    }

    private static void applyShredderPulse(Level level, Vec3 position, @Nullable Direction hitSide,
            float yaw, float pitch) {
        if (level == null || level.isClientSide() || position == null) {
            return;
        }
        Vec3 pulse = hitSide == null ? position : position.add(hitSide.getStepX() * 0.05D,
                hitSide.getStepY() * 0.05D, hitSide.getStepZ() * 0.05D);
        if (hitSide != null) {
            yaw = 0.0F;
            pitch = 0.0F;
            switch (hitSide) {
                case NORTH -> pitch = 90.0F;
                case SOUTH -> {
                    yaw = 180.0F;
                    pitch = 90.0F;
                }
                case EAST -> {
                    yaw = 90.0F;
                    pitch = 90.0F;
                }
                case WEST -> {
                    yaw = 270.0F;
                    pitch = 90.0F;
                }
                default -> {
                }
            }
        }
        ParticleUtil.spawnMovingPlasmaBlast(level, pulse.x, pulse.y, pulse.z, 0.5F, 0.5F, 1.0F, pitch, yaw, 0.75F, 100.0D);
    }

    public static int applyShredderPulseDamage(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, float impactDamage, double radius) {
        return applyShredderPulseDamage(config, level, position, source, impactDamage, radius, null);
    }

    static int applyShredderPulseDamage(BulletConfig config, Level level, Vec3 position,
            @Nullable Entity source, float impactDamage, double radius, @Nullable Entity projectile) {
        if (config == null || level == null || level.isClientSide() || position == null) {
            return 0;
        }
        AABB area = new AABB(position, position).inflate(radius);
        int damaged = 0;
        java.util.List<Entity> candidates = level.getEntities(projectile, area);
        DamageSource damageSource = config.damageSource(level, projectile, source);
        for (Entity entity : candidates) {
            if (!entity.isAlive()) continue;
            boolean applied;
            if (entity instanceof LivingEntity living) {
                applied = EntityDamageUtil.attackEntityFromNt(living, damageSource, impactDamage,
                        true, false, 0.0D, 0.0F, 0.0F);
                if (!living.isAlive()) LegacyConfettiUtil.decideConfetti(living, damageSource);
            } else {
                applied = entity.hurt(damageSource, impactDamage);
            }
            if (applied) {
                damaged++;
            }
        }
        return damaged;
    }

    private static BlockImpactResult applyShredderBeamImpact(BulletConfig config, Level level,
            @Nullable Entity projectile, @Nullable Entity source, Vec3 position, @Nullable Direction side,
            float damage) {
        if (level.isClientSide()) return BlockImpactResult.NONE;
        BulletConfig submunition = BulletSpecialSpawnUtil.shredderSubmunition(config);
        if (submunition == null) return BlockImpactResult.NONE;
        int projectiles = BulletLaunchUtil.rollProjectileCount(submunition, level.random);
        Vec3 impact = legacyBeamBlockImpactPosition(config, position, side);
        applyShredderPulse(level, impact, side, projectile == null ? 0.0F : -projectile.getYRot(),
                projectile == null ? 0.0F : -projectile.getXRot());
        if (side != null) {
            applyShredderPulseDamage(config, level, impact, source, damage, 0.75D, projectile);
        }
        BulletSpecialSpawnUtil.spawnShredderSubmunitions(submunition, level, source, impact, side, damage, projectiles);
        return new BlockImpactResult(false, false, false, false, false, false, false, true, false, false, false,
                Collections.emptyList(), side == null ? null : impact);
    }

    private static BlockBreakResult applyBlockBreak(BulletConfig config, Level level,
            @Nullable BlockPos hitBlock, @Nullable Entity source) {
        if (hitBlock == null) {
            return BlockBreakResult.NONE;
        }
        BlockState state = level.getBlockState(hitBlock);
        if (state.isAir()) {
            return BlockBreakResult.NONE;
        }
        if (config.hasBehavior(BulletBehaviorTag.BATTERY_SOCKET_DISCHARGE_BEAM)) {
            return new BlockBreakResult(level.destroyBlock(hitBlock, false), false, false);
        }
        if (config.destroysBlocks() && com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, level, hitBlock) <= 120.0F) {
            return new BlockBreakResult(level.destroyBlock(hitBlock, false), false, false);
        }
        if (config.breaksGlass() && isLegacyGlass(state)) {
            return new BlockBreakResult(false, level.destroyBlock(hitBlock, false), false);
        }
        if (config.breaksGlass() && state.getBlock() instanceof ShotDetonatableBlock detonatable) {
            return new BlockBreakResult(false, false,
                    detonatable.detonateFromShot(level, hitBlock, state, source));
        }
        return BlockBreakResult.NONE;
    }

    private static boolean isLegacyGlass(BlockState state) {
        Block block = state.getBlock();
        return state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || block instanceof StainedGlassBlock
                || block instanceof StainedGlassPaneBlock;
    }

    private static BlockPos legacyCastPos(double x, double y, double z) {
        return new BlockPos((int) x, (int) y, (int) z);
    }

    private static BlockPos legacyFloorPos(double x, double y, double z) {
        return new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
    }

    private static int legacyRoundPos(double value) {
        return (int) (value + 0.5D);
    }

    private static float impactDamage(BulletConfig config, float impactDamage) {
        if (hasAnyBehavior(config, BulletBehaviorTag.LIGHTNING_BEAM_HIT,
                BulletBehaviorTag.LIGHTNING_BEAM_SPLIT)) {
            return impactDamage;
        }
        return impactDamage > 0.0F ? impactDamage : fixedExplosionDamage(config);
    }

    public record BlockImpactResult(boolean discardProjectile, boolean placedFire, boolean emp, boolean jolt,
            boolean explosion, boolean shrapnel, boolean nuke, boolean specialBehavior,
            boolean brokeOrDestroyedBlock, boolean shotDetonated,
            boolean extinguishedFire,
            List<BulletSpecialSpawnUtil.SpawnRequest> spawnRequests, @Nullable Vec3 impactPosition) {
        public BlockImpactResult(boolean discardProjectile, boolean placedFire, boolean emp, boolean jolt,
                boolean explosion, boolean shrapnel, boolean nuke, boolean specialBehavior,
                boolean brokeOrDestroyedBlock, boolean shotDetonated, boolean extinguishedFire,
                List<BulletSpecialSpawnUtil.SpawnRequest> spawnRequests) {
            this(discardProjectile, placedFire, emp, jolt, explosion, shrapnel, nuke, specialBehavior,
                    brokeOrDestroyedBlock, shotDetonated, extinguishedFire, spawnRequests, null);
        }
        public static final BlockImpactResult NONE = new BlockImpactResult(false, false, false, false, false, false,
                false, false, false, false, false, Collections.emptyList());
    }

    public record EntityImpactResult(boolean discardProjectile, EntityHurtResult hurt, BlockImpactResult blockImpact) {
        public static final EntityImpactResult NONE = new EntityImpactResult(false, EntityHurtResult.NONE,
                BlockImpactResult.NONE);
    }

    public record EntityHurtResult(boolean setOnFire, boolean leadApplied, boolean instakilled,
            boolean damagedArmor, boolean extinguishedFire, int customEffectsApplied) {
        public static final EntityHurtResult NONE = new EntityHurtResult(false, false, false, false, false, 0);
    }

    private record BlockBreakResult(boolean destroyedBlock, boolean brokeGlass, boolean shotDetonated) {
        private static final BlockBreakResult NONE = new BlockBreakResult(false, false, false);
    }

    private record LegacyLingeringFire(float width, float height, int duration, int blockRadius, int fireType) {
    }

    private BulletImpactUtil() {
    }
}
