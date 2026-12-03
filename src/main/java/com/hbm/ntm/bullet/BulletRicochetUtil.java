package com.hbm.ntm.bullet;

import com.hbm.ntm.block.ShotDetonatableBlock;
import com.hbm.ntm.block.DecoCrtBlock;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;

public final class BulletRicochetUtil {
    public static BlockHitResult applyBlockHit(BulletConfig config, Level level, Vec3 hitLocation, Vec3 motion,
            @Nullable Direction side, RandomSource random, @Nullable Entity source, @Nullable BlockPos hitBlock) {
        return applyBlockHit(config, level, hitLocation, motion, side, random, source, hitBlock, false);
    }

    public static BlockHitResult applyBlockHit(BulletConfig config, Level level, Vec3 hitLocation, Vec3 motion,
            @Nullable Direction side, RandomSource random, @Nullable Entity source, @Nullable BlockPos hitBlock,
            boolean inGround) {
        return applyBlockHit(config, level, hitLocation, motion, side, random, source, hitBlock, inGround, 0.0F);
    }

    public static BlockHitResult applyBlockHit(BulletConfig config, Level level, Vec3 hitLocation, Vec3 motion,
            @Nullable Direction side, RandomSource random, @Nullable Entity source, @Nullable BlockPos hitBlock,
            boolean inGround, float impactDamage) {
        return applyBlockHit(config, level, hitLocation, motion, side, random, source, hitBlock, inGround,
                impactDamage, null);
    }

    static BlockHitResult applyBlockHit(BulletConfig config, Level level, Vec3 hitLocation, Vec3 motion,
            @Nullable Direction side, RandomSource random, @Nullable Entity source, @Nullable BlockPos hitBlock,
            boolean inGround, float impactDamage, @Nullable Entity projectile) {
        if (config == null || level == null || hitLocation == null || motion == null) {
            return BlockHitResult.NONE;
        }
        if (level.isClientSide()) {
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D),
                    BulletImpactUtil.BlockImpactResult.NONE, false);
        }
        if (BulletImpactUtil.usesLegacyFireExtinguisher(config) && hitBlock != null) {
            BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyLegacyFireExtinguisherImpact(config,
                    level, projectile, hitBlock, side);
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), impact, false);
        }
        if (config.hasBehavior(BulletBehaviorTag.CHARGE_HOOK_STICK) && hitBlock != null && projectile != null) {
            BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyLegacyChargeHookImpact(projectile,
                    hitLocation, hitBlock, side);
            return new BlockHitResult(false, Vec3.ZERO, noRicochet(Vec3.ZERO, 0.0D), impact, false);
        }
        if (BulletDamageUtil.usesLegacyFlamer(config)) {
            BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyLegacyFlamerImpact(config,
                    level, projectile, source, hitLocation, hitBlock, side, impactDamage);
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), impact, false);
        }
        if (BulletDamageUtil.usesLegacyLegoExplosion(config)) {
            BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyLegacyLegoExplosion(config, level,
                    projectile, source, null, hitLocation, side, impactDamage);
            if (!impact.explosion() && !impact.nuke() && !level.isClientSide()
                    && config.hasBehavior(BulletBehaviorTag.STANDARD_RICOCHET) && hitBlock != null) {
                return continueStandardBlockHit(config, level, hitLocation, motion, side, source, hitBlock,
                        inGround, projectile, impact);
            }
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), impact, false);
        }

        if (config.plink() == BulletPlink.ENERGY) {
            BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyBlockImpactEffects(config, level,
                    hitLocation, source, hitBlock, side, inGround, impactDamage, true, projectile);
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), impact, false);
        }

        if (config.hasBehavior(BulletBehaviorTag.SHREDDER_RICOCHET)) {
            return applyShredderRicochet(config, level, hitLocation, motion, side, source, hitBlock, impactDamage,
                    projectile);
        }

        if (config.hasBehavior(BulletBehaviorTag.STANDARD_RICOCHET) && hitBlock != null) {
            return applyStandardBlockHit(config, level, hitLocation, motion, side, random, source, hitBlock,
                    inGround, impactDamage, projectile);
        }

        RandomSource rollRandom = random == null ? level.random : random;
        BulletRuntimeUtil.RicochetRoll ricochet = BulletRuntimeUtil.rollRicochet(config, motion, side, rollRandom);
        if (ricochet.ricochet()) {
            boolean playedSound = playRicochetSound(config, level, hitLocation);
            return new BlockHitResult(true, ricochet.motion(), ricochet, BulletImpactUtil.BlockImpactResult.NONE,
                    playedSound);
        }

        if (config.spectral()) {
            return new BlockHitResult(false, motion, ricochet, BulletImpactUtil.BlockImpactResult.NONE, false);
        }

        BulletImpactUtil.BlockImpactResult impact =
                BulletImpactUtil.applyBlockImpactEffects(config, level, hitLocation, source, hitBlock, side,
                        inGround, impactDamage);
        return new BlockHitResult(false, motion, ricochet, impact, false);
    }

    public static boolean playRicochetSound(BulletConfig config, Level level, Vec3 position) {
        SoundSpec sound = soundFor(config.plink());
        if (sound == null || level == null || position == null || level.isClientSide()) {
            return false;
        }
        LegacySoundPlayer.playSoundEffect(level, position, sound.id(), SoundSource.PLAYERS, sound.volume(), 1.0F);
        return true;
    }

    private static BlockHitResult applyStandardBlockHit(BulletConfig config, Level level, Vec3 hitLocation,
            Vec3 motion, @Nullable Direction side, @Nullable RandomSource random, @Nullable Entity source,
            BlockPos hitBlock, boolean inGround, float impactDamage, @Nullable Entity projectile) {
        // MK4 calls onImpact before onRicochet; explosive impacts end the bullet even at grazing angles.
        BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyBlockImpactEffects(config, level,
                hitLocation, source, hitBlock, side, inGround, impactDamage, false, projectile);
        if (BulletDamageUtil.hasExplosiveImpactBehavior(config)) {
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), impact, false);
        }
        return continueStandardBlockHit(config, level, hitLocation, motion, side, source, hitBlock,
                inGround, projectile, impact);
    }

    private static BlockHitResult continueStandardBlockHit(BulletConfig config, Level level, Vec3 hitLocation,
            Vec3 motion, @Nullable Direction side, @Nullable Entity source, BlockPos hitBlock, boolean inGround,
            @Nullable Entity projectile, BulletImpactUtil.BlockImpactResult impact) {
        if (side == null || inGround || projectile != null && (projectile.isRemoved()
                || projectile instanceof BulletProjectileEntity bullet && bullet.inGround())) {
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D),
                    standardImpactResult(impact, false, false, false, null),
                    false);
        }
        StandardBlockTouch touch = applyStandardBlockTouch(level, hitBlock, source);
        if (touch.brokeGlass()) {
            if (projectile != null) projectile.setPos(hitLocation.x, hitLocation.y, hitLocation.z);
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D),
                    standardImpactResult(impact, false, true, false, hitLocation), false);
        }
        // Standard MK4 and Shredder use the same legacy Vec3/BobMathUtil angle formula.
        double angle = legacyShredderSurfaceAngle(motion, side);
        boolean reflected = angle <= config.ricochetAngle();
        Vec3 nextMotion = reflected ? reflect(motion, side) : motion;
        if (projectile instanceof BulletProjectileEntity bullet) {
            bullet.applyLegacyStandardRicochetState(config, hitLocation, nextMotion, reflected);
        } else if (reflected) {
            LegacySoundPlayer.playSoundEffect(level, projectile == null ? hitLocation : projectile.position(),
                    "hbm:weapon.ricochet", SoundSource.PLAYERS, 0.25F, 1.0F);
        }
        return new BlockHitResult(reflected, nextMotion,
                new BulletRuntimeUtil.RicochetRoll(reflected, nextMotion, false, false, angle),
                standardImpactResult(impact, !reflected, false, touch.shotDetonated(), hitLocation), reflected);
    }

    private static BulletImpactUtil.BlockImpactResult standardImpactResult(BulletImpactUtil.BlockImpactResult impact,
            boolean discard, boolean glass, boolean detonated, @Nullable Vec3 position) {
        return new BulletImpactUtil.BlockImpactResult(discard, impact.placedFire(), impact.emp(), impact.jolt(),
                impact.explosion(), impact.shrapnel(), impact.nuke(), impact.specialBehavior(),
                glass, detonated, impact.extinguishedFire(), impact.spawnRequests(), position);
    }

    @Nullable
    private static SoundSpec soundFor(BulletPlink plink) {
        return switch (plink) {
            case BULLET -> new SoundSpec("hbm:weapon.ricochet", 0.25F);
            case GRENADE -> new SoundSpec("hbm:weapon.gBounce", 1.0F);
            default -> null;
        };
    }

    private static BlockHitResult applyShredderRicochet(BulletConfig config, Level level, Vec3 hitLocation,
            Vec3 motion, @Nullable Direction side, @Nullable Entity source, @Nullable BlockPos hitBlock,
            float impactDamage, @Nullable Entity projectile) {
        if (hitBlock == null || side == null) {
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), BulletImpactUtil.BlockImpactResult.NONE,
                    false);
        }

        // MK4 invokes onImpact before onRicochet and stops when the explosive callback kills it.
        if (BulletDamageUtil.hasExplosiveImpactBehavior(config)) {
            BulletImpactUtil.BlockImpactResult impact = BulletImpactUtil.applyBlockImpactEffects(config, level,
                    hitLocation, source, hitBlock, side, false, impactDamage, false, projectile);
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D), impact, false);
        }

        StandardBlockTouch touch = applyStandardBlockTouch(level, hitBlock, source);
        if (touch.brokeGlass()) {
            if (projectile != null) projectile.setPos(hitLocation.x, hitLocation.y, hitLocation.z);
            return new BlockHitResult(false, motion, noRicochet(motion, 0.0D),
                    new BulletImpactUtil.BlockImpactResult(false, false, false, false, false, false, false,
                            true, true, touch.shotDetonated(), false, Collections.emptyList(), hitLocation),
                    false);
        }

        double angle = legacyShredderSurfaceAngle(motion, side);
        if (angle <= config.ricochetAngle()) {
            BulletImpactUtil.applyShredderPulse(level, hitLocation, side);
            BulletImpactUtil.applyShredderPulseDamage(config, level,
                    projectile == null ? hitLocation : projectile.position(), source,
                    impactDamage, 0.5D, projectile);
            Vec3 reflected = reflect(motion, side);
            if (projectile instanceof BulletProjectileEntity bullet) {
                bullet.applyLegacyShredderRicochetState(config, hitLocation, reflected, true);
            }
            return new BlockHitResult(true, reflected, new BulletRuntimeUtil.RicochetRoll(true, reflected,
                    true, false, angle),
                    new BulletImpactUtil.BlockImpactResult(false, false, false, false, false, false, false,
                            true, touch.shotDetonated(), touch.shotDetonated(), false, Collections.emptyList(),
                            hitLocation),
                    false);
        }

        if (projectile instanceof BulletProjectileEntity bullet) {
            bullet.applyLegacyShredderRicochetState(config, hitLocation, motion, false);
        }
        return new BlockHitResult(false, motion, noRicochet(motion, angle),
                new BulletImpactUtil.BlockImpactResult(true, false, false, false, false, false, false,
                        touch.shotDetonated(), touch.shotDetonated(), touch.shotDetonated(), false,
                        Collections.emptyList(), hitLocation),
                false);
    }

    private static StandardBlockTouch applyStandardBlockTouch(Level level, BlockPos hitBlock,
            @Nullable Entity source) {
        if (level == null || hitBlock == null || level.isClientSide()) {
            return StandardBlockTouch.NONE;
        }
        BlockState state = level.getBlockState(hitBlock);
        if (state.isAir()) {
            return StandardBlockTouch.NONE;
        }
        if (isLegacyGlass(state)) {
            level.destroyBlock(hitBlock, false);
            return new StandardBlockTouch(true, false);
        }
        boolean detonated = state.getBlock() instanceof ShotDetonatableBlock detonatable
                && detonatable.detonateFromShot(level, hitBlock, state, source);
        if (state.is(ModBlocks.DECO_CRT.get())) {
            // 1.7.10 BulletConfig: meta % 4 + 4.  This preserves horizontal rotation and selects "broken".
            level.setBlock(hitBlock, state.setValue(DecoCrtBlock.VARIANT, 1), Block.UPDATE_ALL);
            return new StandardBlockTouch(false, detonated);
        }
        return new StandardBlockTouch(false, detonated);
    }

    private static boolean isLegacyGlass(BlockState state) {
        Block block = state.getBlock();
        return state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || block instanceof StainedGlassBlock
                || block instanceof StainedGlassPaneBlock
                || ModBlocks.GLASS_BORON.isPresent() && state.is(ModBlocks.GLASS_BORON.get())
                || ModBlocks.GLASS_LEAD.isPresent() && state.is(ModBlocks.GLASS_LEAD.get())
                || ModBlocks.GLASS_URANIUM.isPresent() && state.is(ModBlocks.GLASS_URANIUM.get())
                || ModBlocks.GLASS_TRINITITE.isPresent() && state.is(ModBlocks.GLASS_TRINITITE.get())
                || ModBlocks.GLASS_POLONIUM.isPresent() && state.is(ModBlocks.GLASS_POLONIUM.get())
                || ModBlocks.GLASS_ASH.isPresent() && state.is(ModBlocks.GLASS_ASH.get())
                || ModBlocks.GLASS_POLARIZED.isPresent() && state.is(ModBlocks.GLASS_POLARIZED.get());
    }

    private static Vec3 reflect(Vec3 motion, Direction side) {
        return switch (side.getAxis()) {
            case X -> new Vec3(-motion.x, motion.y, motion.z);
            case Y -> new Vec3(motion.x, -motion.y, motion.z);
            case Z -> new Vec3(motion.x, motion.y, -motion.z);
        };
    }

    private static BulletRuntimeUtil.RicochetRoll noRicochet(Vec3 motion, double angle) {
        return new BulletRuntimeUtil.RicochetRoll(false, motion, false, false, angle);
    }

    private static double legacyShredderSurfaceAngle(Vec3 motion, Direction side) {
        return BulletRuntimeUtil.legacyMk4SurfaceAngle(motion, side);
    }

    public record BlockHitResult(boolean ricocheted, Vec3 motion, BulletRuntimeUtil.RicochetRoll ricochet,
            BulletImpactUtil.BlockImpactResult blockImpact, boolean playedSound) {
        public static final BlockHitResult NONE = new BlockHitResult(false, Vec3.ZERO,
                new BulletRuntimeUtil.RicochetRoll(false, Vec3.ZERO, false, false, 0.0D),
                BulletImpactUtil.BlockImpactResult.NONE, false);
    }

    private record SoundSpec(String id, float volume) {
    }

    private record StandardBlockTouch(boolean brokeGlass, boolean shotDetonated) {
        private static final StandardBlockTouch NONE = new StandardBlockTouch(false, false);
    }

    private BulletRicochetUtil() {
    }
}
