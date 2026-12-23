package com.hbm.ntm.explosion;

import com.hbm.ntm.config.BombConfig;
import com.hbm.ntm.explosion.ExplosionNT.ExAttrib;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.sound.LegacySoundPlayer;
import net.minecraft.world.level.Level;

import java.util.Arrays;

public final class ExplosionNukeSmall {
    public static final MukeParams PARAMS_SAFE = params().safe().killRadius(45.0F).radiationLevel(2.0F);
    public static final MukeParams PARAMS_TOTS = params().blastRadius(10.0F).killRadius(30.0F).particle("tinytot")
            .shrapnelCount(0).resolution(32).radiationLevel(1.0F);
    public static final MukeParams PARAMS_LOW = params().blastRadius(15.0F).killRadius(45.0F).radiationLevel(2.0F);
    public static final MukeParams PARAMS_MEDIUM = params().blastRadius(20.0F).killRadius(55.0F).radiationLevel(3.0F);
    public static final MukeParams PARAMS_HIGH = params().largeNuke().blastRadius(BombConfig.fatmanRadius())
            .shrapnelCount(0);

    public static void explode(Level level, double x, double y, double z, MukeParams params) {
        if (level == null || params == null || level.isClientSide()) {
            return;
        }

        if (params.particle != null) {
            // miniNuke selects the damage/radiation backend; HIGH still uses Muke visuals, not Torex.
            ParticleUtil.spawnMiniNukeVisual(level, x, y + 0.5D, z, params.particle,
                    ParticleUtil.TYPE_MUKE.equals(params.particle) && level.random.nextInt(100) == 0);
        }

        LegacySoundPlayer.playLegacyMukeExplosion(level, x, y, z);

        if (params.shrapnelCount > 0) {
            ExplosionLarge.spawnShrapnels(level, x, y, z, params.shrapnelCount);
        }
        if (params.miniNuke && !params.safe) {
            new ExplosionNT(level, x, y, z, params.blastRadius)
                    .addAttrib(params.explosionAttribs)
                    .overrideResolution(params.resolution)
                    .explode();
        }
        if (params.killRadius > 0.0F) {
            ExplosionNukeGeneric.dealDamage(level, x, y, z, params.killRadius, ExplosionNukeGeneric.SMALL_NUKE_DAMAGE);
        }
        if (params.miniNuke) {
            irradiateMiniNukeFootprint(level, x, y, z, params.radiationLevel);
        } else {
            NuclearExplosionUtil.spawnMiniNukeCoreLoaded(level, (int) params.blastRadius, x, y, z);
        }
    }

    private static void irradiateMiniNukeFootprint(Level level, double x, double y, double z, float radiationLevel) {
        float radMod = radiationLevel / 3.0F;
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                int distance = Math.abs(i) + Math.abs(j);
                if (distance < 4) {
                    // Legacy divides integers before applying the radiation-level multiplier.
                    float amount = (50 / (distance + 1)) * radMod;
                    com.hbm.handler.radiation.ChunkRadiationManager.proxy.incrementRad(level,
                            (int) Math.floor(x + i * 16.0D),
                            (int) Math.floor(y),
                            (int) Math.floor(z + j * 16.0D),
                            amount);
                }
            }
        }
    }

    public static MukeParams configuredHighParams() {
        return PARAMS_HIGH.copy().blastRadius(BombConfig.fatmanRadius());
    }

    public static void explodeConfiguredHigh(Level level, double x, double y, double z) {
        explode(level, x, y, z, configuredHighParams());
    }

    private static MukeParams params() {
        return new MukeParams();
    }

    public static class MukeParams {
        public boolean miniNuke = true;
        public boolean safe = false;
        public float blastRadius;
        public float killRadius;
        public float radiationLevel = 1.0F;
        public String particle = "muke";
        public int shrapnelCount = 25;
        public int resolution = 64;
        public ExAttrib[] explosionAttribs = new ExAttrib[] {
                ExAttrib.FIRE,
                ExAttrib.NOPARTICLE,
                ExAttrib.NOSOUND,
                ExAttrib.NODROP,
                ExAttrib.NOHURT
        };

        public MukeParams copy() {
            MukeParams copy = new MukeParams();
            copy.miniNuke = miniNuke;
            copy.safe = safe;
            copy.blastRadius = blastRadius;
            copy.killRadius = killRadius;
            copy.radiationLevel = radiationLevel;
            copy.particle = particle;
            copy.shrapnelCount = shrapnelCount;
            copy.resolution = resolution;
            copy.explosionAttribs = Arrays.copyOf(explosionAttribs, explosionAttribs.length);
            return copy;
        }

        public MukeParams largeNuke() {
            this.miniNuke = false;
            return this;
        }

        public MukeParams safe() {
            this.safe = true;
            return this;
        }

        public MukeParams blastRadius(float blastRadius) {
            this.blastRadius = blastRadius;
            return this;
        }

        public MukeParams killRadius(float killRadius) {
            this.killRadius = killRadius;
            return this;
        }

        public MukeParams radiationLevel(float radiationLevel) {
            this.radiationLevel = radiationLevel;
            return this;
        }

        public MukeParams particle(String particle) {
            this.particle = particle;
            return this;
        }

        public MukeParams shrapnelCount(int shrapnelCount) {
            this.shrapnelCount = shrapnelCount;
            return this;
        }

        public MukeParams resolution(int resolution) {
            this.resolution = resolution;
            return this;
        }

        public MukeParams explosionAttribs(ExAttrib... explosionAttribs) {
            this.explosionAttribs = Arrays.copyOf(explosionAttribs, explosionAttribs.length);
            return this;
        }
    }

    private ExplosionNukeSmall() {
    }
}
