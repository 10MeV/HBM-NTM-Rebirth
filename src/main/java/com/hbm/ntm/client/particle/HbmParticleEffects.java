package com.hbm.ntm.client.particle;

import com.hbm.ntm.client.ClientForgeEvents;
import com.hbm.ntm.entity.mob.EntityUndeadSoldier;
import com.hbm.ntm.client.render.HbmRenderEffects;
import com.hbm.ntm.client.render.HbmOverheadMarkers;
import com.hbm.ntm.particle.LegacyCasingEjectors;
import com.hbm.ntm.particle.LegacyBlockStateMappings;
import com.hbm.ntm.particle.ClientParticleBridge;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.client.sound.HbmDelayedSounds;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModParticleTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector3f;

@OnlyIn(Dist.CLIENT)
public final class HbmParticleEffects {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final DustParticleOptions BJ_JETPACK_DUST = new DustParticleOptions(new Vector3f(0.8F, 0.5F, 1.0F), 1.0F);
    private static final DustParticleOptions DNS_JETPACK_DUST = new DustParticleOptions(new Vector3f(0.01F, 1.0F, 1.0F), 1.0F);
    private static final DustParticleOptions BLUE_DUST = new DustParticleOptions(new Vector3f(0.01F, 0.01F, 1.0F), 1.0F);
    private static final DustParticleOptions GREEN_DUST = new DustParticleOptions(new Vector3f(0.01F, 0.5F, 0.1F), 1.0F);
    private static final BlockParticleOption STONE_BLOCK_DUST =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState());
    private static final double FAR_PARTICLE_DISTANCE_SQ = 350.0D * 350.0D;
    private static final ThreadLocal<BlockPos.MutableBlockPos> NEARBY_BLOCK_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    private static final ThreadLocal<BlockPos.MutableBlockPos> NEARBY_BLOCK_NEIGHBOR =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    private static final ThreadLocal<BlockPos.MutableBlockPos> DEBRIS_BLOCK_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    public static void handleAux(CompoundTag data) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || data == null) {
            return;
        }

        double x = data.getDouble("posX");
        double y = data.getDouble("posY");
        double z = data.getDouble("posZ");
        String type = data.getString("type");
        if ("spinlaunch".equals(type)) {
            for(int i=0;i<data.getInt("count");i++) {
                double ox=level.random.nextDouble()*2-1,oy=level.random.nextDouble()*2-1,oz=level.random.nextDouble()*2-1;
                double mult=1-level.random.nextDouble()*.1;
                var fx=RocketFlameParticle.createLegacy(level,x+ox,y+oy,z+oz,data.getDouble("moX")*mult+ox,
                        data.getDouble("moY")*mult+oy,data.getDouble("moZ")*mult+oz,data.getFloat("scale"),data.getInt("maxAge")+level.random.nextInt(5));
                if(fx!=null) Minecraft.getInstance().particleEngine.add(fx);
            }
        } else if (ParticleUtil.TYPE_GAS_FLAME.equals(type)) {
            spawnGasFlame(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_DEBUG_DRONE.equals(type)) {
            if (isHoldingDroneDebugItem()) {
                spawnDebugLine(level, x, y, z, data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"), data.getInt("color"));
            }
        } else if (ParticleUtil.TYPE_DEBUG_LINE.equals(type)) {
            spawnDebugLine(level, x, y, z, data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"), data.getInt("color"));
        } else if (ParticleUtil.TYPE_DEBUG_TEXT.equals(type)) {
            spawnDebugText(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_NETWORK.equals(type)) {
            spawnNetworkDebug(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_WATER_SPLASH.equals(type)) {
            spawnWaterSplash(level, x, y, z);
        } else if (ParticleUtil.TYPE_CLOUD_FX_2.equals(type)) {
            level.addParticle(ParticleTypes.CLOUD, x, y, z, 0.0D, 0.1D, 0.0D);
        } else if (ParticleUtil.TYPE_VANILLA.equals(type)) {
            spawnNamedVanilla(level, data.getString("mode"), x, y, z, data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"));
        } else if (ParticleUtil.TYPE_VANILLA_BURST.equals(type)) {
            spawnVanillaBurst(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_VANILLA_EXT.equals(type)) {
            spawnVanillaExt(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_SMOKE.equals(type)) {
            spawnSmoke(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_LAUNCH_SMOKE.equals(type)) {
            level.addParticle(ModParticleTypes.SMOKE_PLUME.get(), x, y, z, data.getDouble("moX"), data.getDouble("moY"), data.getDouble("moZ"));
        } else if (ParticleUtil.TYPE_MISSILE_CONTRAIL.equals(type) || ParticleUtil.TYPE_ABM_CONTRAIL.equals(type)
                || ParticleUtil.TYPE_EX_KEROSENE.equals(type) || ParticleUtil.TYPE_EX_SOLID.equals(type)
                || ParticleUtil.TYPE_EX_HYDROGEN.equals(type) || ParticleUtil.TYPE_EX_BALEFIRE.equals(type)) {
            spawnContrail(level, data, x, y, z, type);
        } else if (ParticleUtil.TYPE_EXHAUST.equals(type)) {
            spawnExhaust(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_FLAMETHROWER.equals(type)) {
            spawnFlamethrower(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_EXPLOSION_LARGE.equals(type)) {
            spawnExplosionLarge(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_EXPLOSION_SMALL.equals(type)) {
            spawnExplosionSmall(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_VNT_EXPLOSION.equals(type)) {
            spawnVntExplosion(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_BLACK_POWDER.equals(type)) {
            spawnBlackPowder(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_ASHES.equals(type)) {
            spawnAshes(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_CASING.equals(type) || ParticleUtil.TYPE_LEGACY_CASING.equals(type)) {
            spawnCasing(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_SKELETON.equals(type)) {
            spawnSkeleton(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_GIBLETS.equals(type)) {
            spawnGiblets(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_SWEAT.equals(type)) {
            spawnEntitySweat(level, data);
        } else if (ParticleUtil.TYPE_VOMIT.equals(type)) {
            spawnEntityVomit(level, data);
        } else if (ParticleUtil.TYPE_RADIATION_FOG.equals(type) || ParticleUtil.TYPE_RADIATION_FOG_SNAKE.equals(type)) {
            level.addParticle(ModParticleTypes.RADIATION_FOG.get(), x, y, z, 0.0D, 0.0D, 0.0D);
        } else if (ParticleUtil.TYPE_RAD_FOG.equals(type)) {
            level.addParticle(ModParticleTypes.RADIATION_FOG.get(), x, y, z, 0.0D, 0.0D, 0.0D);
        } else if (ParticleUtil.TYPE_SCHRAB_FOG.equals(type)) {
            level.addParticle(ModParticleTypes.SCHRAB_FOG.get(), x, y, z, 0.0D, 0.0D, 0.0D);
        } else if (ParticleUtil.TYPE_WEAPON_EXPLOSION.equals(type)) {
            spawnWeaponExplosion(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_TAU.equals(type)) {
            spawnTau(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_HADRON.equals(type)) {
            spawnHadron(level, x, y, z, false);
        } else if (ParticleUtil.TYPE_AMAT_FLASH.equals(type)) {
            spawnAmat(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_RBMK_FLAME.equals(type)) {
            spawnRbmkFlame(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_RBMK_STEAM.equals(type)) {
            spawnRbmkSteam(level, x, y, z);
        } else if (ParticleUtil.TYPE_RBMK_MUSH.equals(type)) {
            spawnRbmkMush(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_COOLING_TOWER.equals(type)) {
            spawnCoolingTower(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_SPLASH.equals(type)) {
            spawnSplash(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_RIFT.equals(type)) {
            spawnRift(level, x, y, z);
        } else if (ParticleUtil.TYPE_DEAD_LEAF.equals(type)) {
            if (legacyVisibleParticleSetting(level)) {
                level.addParticle(ModParticleTypes.DEAD_LEAF.get(), x, y, z, 0.0D, 0.0D, 0.0D);
            }
        } else if (ParticleUtil.TYPE_FLUID_FILL.equals(type)) {
            spawnFluidFill(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_FOUNDRY.equals(type)) {
            spawnFoundry(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_FIREWORKS.equals(type)) {
            spawnFireworks(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_HAZE.equals(type)) {
            spawnHaze(level, x, y, z);
        } else if (ParticleUtil.TYPE_PLASMA_BLAST.equals(type)) {
            spawnPlasmaBlast(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_JUST_TILT.equals(type)) {
            applyClientJolt(data.getInt("time"), data.getInt("time"));
        } else if (ParticleUtil.TYPE_PROPER_JOLT.equals(type)) {
            applyClientJolt(data.getInt("time"), data.getInt("maxTime"));
        } else if (ParticleUtil.TYPE_JETPACK.equals(type)) {
            spawnJetpack(level, data);
        } else if (ParticleUtil.TYPE_BNUUY.equals(type)) {
            spawnBnuuy(level, data);
        } else if (ParticleUtil.TYPE_JETPACK_BJ.equals(type) || ParticleUtil.TYPE_JETPACK_DNS.equals(type)) {
            spawnColoredJetpack(level, data, ParticleUtil.TYPE_JETPACK_DNS.equals(type));
        } else if (ParticleUtil.TYPE_VANISH.equals(type)) {
            ClientForgeEvents.vanishEntity(data.getInt("ent"));
        } else if (ParticleUtil.TYPE_MARKER.equals(type)) {
            HbmOverheadMarkers.queue(x, y, z, data.getInt("color"), data.getInt("expires"), data.getDouble("dist"),
                    data.getString("label"), data.getLongArray(ParticleUtil.MARKER_EXTRA_POSITIONS));
        } else if (ParticleUtil.TYPE_FROZEN.equals(type)) {
            applyClientFrozen();
        } else if (ParticleUtil.TYPE_MUKE.equals(type) || ParticleUtil.TYPE_TINY_TOT.equals(type)) {
            spawnMuke(level, data, x, y, z, ParticleUtil.TYPE_TINY_TOT.equals(type));
        } else if (ParticleUtil.TYPE_UFO.equals(type)) {
            spawnUfoCloud(level, data, x, y, z);
        } else if (ParticleUtil.TYPE_BALEFIRE_CLOUD.equals(type)) {
            MukeCloudParticle.add(level, x, y, z, 0.0D, 0.0D, 0.0D, true);
        } else if (ParticleUtil.TYPE_CHAOS_CLOUD.equals(type)) {
            spawnChaosCloud(level, data, x, y, z);
        }
    }

    /** Exact ClientProxy#effectNT allowlist for logistics-only debugdrone line visibility. */
    private static boolean isHoldingDroneDebugItem() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        Item held = player.getMainHandItem().getItem();
        return held == ModItems.DRONE.get()
                || held == ModBlocks.DRONE_CRATE_PROVIDER.get().asItem()
                || held == ModBlocks.DRONE_CRATE_REQUESTER.get().asItem()
                || held == ModBlocks.DRONE_DOCK.get().asItem()
                || held == ModBlocks.DRONE_WAYPOINT_REQUEST.get().asItem()
                || held == ModBlocks.DRONE_WAYPOINT.get().asItem()
                || held == ModItems.DRONE_LINKER.get();
    }

    public static boolean isLocalPlayerWithin(double x, double y, double z, double range) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        return player.distanceToSqr(x, y, z) < range * range;
    }

    public static boolean isLocalPlayerWithinInclusive(double x, double y, double z, double range) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        return ClientParticleBridge.isDistanceWithinInclusive(player.distanceToSqr(x, y, z), range);
    }

    public static boolean isLocalPlayerWearing(Item item, EquipmentSlot slot) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || item == null || slot == null) {
            return false;
        }
        ItemStack stack = player.getItemBySlot(slot);
        return stack.is(item);
    }

    public static void burst(BlockPos pos, BlockState state) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && state != null) {
            minecraft.particleEngine.destroy(pos, state);
        }
    }

    private static void spawnDebugLine(ClientLevel level, double x, double y, double z, double lineX, double lineY, double lineZ, int color) {
        Minecraft.getInstance().particleEngine.add(new DebugLineParticle(level, x, y, z, lineX, lineY, lineZ, color));
    }

    private static void spawnGasFlame(ClientLevel level, CompoundTag data, double x, double y, double z) {
        if (GasFlameParticle.sharedSprites() == null) {
            level.addParticle(ModParticleTypes.GAS_FLAME.get(), x, y, z, data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"));
            return;
        }
        Minecraft.getInstance().particleEngine.add(new GasFlameParticle(level, x, y, z,
                data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"),
                GasFlameParticle.sharedSprites(), data.contains("scale") ? data.getFloat("scale") : 6.5F));
    }

    private static void spawnDebugText(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Minecraft.getInstance().particleEngine.add(new DebugTextParticle(level, x, y, z,
                data.getInt("color"),
                data.getString("text"),
                Math.max(0.1F, getFloat(data, "scale", 1.0F))));
    }

    private static void spawnNetworkDebug(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Particle particle = null;
        double motionX = data.getDouble("mX");
        double motionY = data.getDouble("mY");
        double motionZ = data.getDouble("mZ");
        if ("power".equals(data.getString("mode"))) {
            particle = NetworkDebugParticle.power(level, x, y, z, motionX, motionY, motionZ);
        } else if ("fluid".equals(data.getString("mode"))) {
            particle = NetworkDebugParticle.fluid(level, x, y, z, motionX, motionY, motionZ, data.getInt("color"));
        }
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnFireworks(ClientLevel level, CompoundTag data, double x, double y, double z) {
        int color = data.getInt("color");
        Minecraft.getInstance().particleEngine.add(new FireworkLetterParticle(level, x, y, z, color, (char) data.getInt("char")));
        RandomSource random = level.random;
        for (int i = 0; i < 50; i++) {
            Particle spark = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.FIREWORK, x, y, z,
                    random.nextGaussian() * 0.4D,
                    random.nextGaussian() * 0.4D,
                    random.nextGaussian() * 0.4D);
            if (spark != null) {
                setParticleColor(spark, color);
            }
        }
    }

    private static void spawnHaze(ClientLevel level, double x, double y, double z) {
        Particle particle = HazeParticle.create(level, x, y, z);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnPlasmaBlast(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Particle particle = PlasmaBlastParticle.create(level, x, y, z,
                getFloat(data, "r", 1.0F),
                getFloat(data, "g", 1.0F),
                getFloat(data, "b", 1.0F),
                getFloat(data, "pitch", 0.0F),
                getFloat(data, "yaw", 0.0F),
                Math.max(0.1F, getFloat(data, "scale", 1.0F)), data.getBoolean("continuousShockwave"));
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void applyClientJolt(int time, int maxTime) {
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.hurtTime = time;
            Minecraft.getInstance().player.hurtDuration = Math.max(time, maxTime);
        }
    }

    private static void applyClientFrozen() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(0.0D, Math.min(motion.y, 0.0D), 0.0D);
        if (player.input != null) {
            player.input.forwardImpulse = 0.0F;
            player.input.leftImpulse = 0.0F;
        }
        player.zza = 0.0F;
        player.xxa = 0.0F;
    }

    private static void spawnJetpack(ClientLevel level, CompoundTag data) {
        if (minimalParticleSetting()) {
            return;
        }
        Entity entity = level.getEntity(data.getInt("player"));
        if (entity == null) {
            return;
        }
        double yaw = entity.getYRot() * Mth.DEG_TO_RAD;
        double sinYaw = Math.sin(yaw);
        double cosYaw = Math.cos(yaw);
        double centerX = entity.getX() + sinYaw * 0.25D;
        double centerY = entity.getY() + entity.getEyeHeight() - 1.0D;
        double centerZ = entity.getZ() - cosYaw * 0.25D;
        double sideX = cosYaw * 0.125D;
        double sideZ = sinYaw * 0.125D;
        int mode = data.getInt("mode");
        double thrustX = 0.0D;
        double thrustY = 0.0D;
        double thrustZ = 0.0D;
        if (mode == 0) {
            thrustY = -0.2D;
        } else if (mode == 1) {
            float pitchRad = entity.getXRot() * Mth.DEG_TO_RAD;
            float yawRad = -entity.getYRot() * Mth.DEG_TO_RAD;
            float lookX = Mth.sin(yawRad) * Mth.cos(pitchRad);
            float lookY = -Mth.sin(pitchRad);
            float lookZ = Mth.cos(yawRad) * Mth.cos(pitchRad);
            thrustX = -lookX * 0.1D;
            thrustY = -lookY * 0.1D;
            thrustZ = -lookZ * 0.1D;
        }
        Vec3 delta = entity.getDeltaMovement();
        double motionX = delta.x + thrustX * 2.0D;
        double motionY = delta.y + thrustY * 2.0D;
        double motionZ = delta.z + thrustZ * 2.0D;
        spawnDual(level, ParticleTypes.FLAME, centerX, centerY, centerZ, sideX, sideZ,
                clamp(motionX, 5.0D), clamp(motionY, 5.0D), clamp(motionZ, 5.0D));
        if (allParticleSetting()) {
            spawnGroundKick(level, centerX, centerY, centerZ, thrustX, thrustY, thrustZ);
            spawnDual(level, ParticleTypes.SMOKE, centerX, centerY, centerZ, sideX, sideZ,
                    clamp(motionX, 10.0D), clamp(motionY, 10.0D), clamp(motionZ, 10.0D));
        }
    }

    private static void spawnBnuuy(ClientLevel level, CompoundTag data) {
        if (minimalParticleSetting()) {
            return;
        }
        Entity entity = level.getEntity(data.getInt("player"));
        if (entity == null) {
            return;
        }
        double yaw = entity.getYRot() * Mth.DEG_TO_RAD;
        double sinYaw = Math.sin(yaw);
        double cosYaw = Math.cos(yaw);
        spawnDualScaled(level, ParticleTypes.SMOKE,
                entity.getX() + sinYaw * 0.6D,
                entity.getY() + entity.getEyeHeight() - 0.6D,
                entity.getZ() - cosYaw * 0.6D,
                cosYaw * 0.275D,
                sinYaw * 0.275D,
                sinYaw * 0.025D,
                0.0D,
                -cosYaw * 0.025D,
                0.5F);
    }

    private static void spawnColoredJetpack(ClientLevel level, CompoundTag data, boolean dns) {
        if (minimalParticleSetting()) {
            return;
        }
        Entity entity = level.getEntity(data.getInt("player"));
        if (entity == null) {
            return;
        }
        double yaw = entity.getYRot() * Mth.DEG_TO_RAD;
        double sinYaw = Math.sin(yaw);
        double cosYaw = Math.cos(yaw);
        double backwardOffset = dns ? 0.0D : 0.3125D;
        double centerX = entity.getX() + sinYaw * backwardOffset;
        double centerY = entity.getY() + (dns ? -0.5D : entity.getEyeHeight() - 0.9375D);
        double centerZ = entity.getZ() - cosYaw * backwardOffset;
        double sideX = cosYaw * 0.125D;
        double sideZ = sinYaw * 0.125D;
        if (allParticleSetting()) {
            spawnGroundKick(level, centerX, centerY, centerZ, 0.0D, -1.0D, 0.0D);
        }
        Vec3 motion = entity.getDeltaMovement();
        ParticleOptions dust = dns ? DNS_JETPACK_DUST : BJ_JETPACK_DUST;
        spawnDual(level, dust, centerX, centerY, centerZ, sideX, sideZ, motion.x, motion.y, motion.z);
    }

    private static void addLegacyAura(ClientLevel level, double x, double y, double z,
            double motionX, double motionY, double motionZ, float red, float green, float blue) {
        addLegacyAura(level, x, y, z, motionX, motionY, motionZ, red, green, blue, false);
    }

    private static void addLegacyAura(ClientLevel level, double x, double y, double z,
            double motionX, double motionY, double motionZ, float red, float green, float blue, boolean decon) {
        if (!legacyVisibleParticleSetting(level)) {
            return;
        }
        Particle particle = LegacyAuraParticle.create(level, x, y, z, motionX, motionY, motionZ, red, green, blue, decon);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        } else {
            level.addParticle(decon ? ModParticleTypes.DECON_AURA.get() : ModParticleTypes.TOWN_AURA.get(),
                    x, y, z, motionX, motionY, motionZ);
        }
    }

    private static void spawnDual(ClientLevel level, ParticleOptions particle, double centerX, double centerY,
            double centerZ, double sideX, double sideZ, double motionX, double motionY, double motionZ) {
        level.addParticle(particle, centerX + sideX, centerY, centerZ + sideZ, motionX, motionY, motionZ);
        level.addParticle(particle, centerX - sideX, centerY, centerZ - sideZ, motionX, motionY, motionZ);
    }

    private static void spawnDualScaled(ClientLevel level, ParticleOptions particle, double centerX, double centerY,
            double centerZ, double sideX, double sideZ, double motionX, double motionY, double motionZ, float scale) {
        spawnScaled(level, particle, centerX + sideX, centerY, centerZ + sideZ, motionX, motionY, motionZ, scale);
        spawnScaled(level, particle, centerX - sideX, centerY, centerZ - sideZ, motionX, motionY, motionZ, scale);
    }

    private static void spawnScaled(ClientLevel level, ParticleOptions particle, double x, double y, double z,
            double motionX, double motionY, double motionZ, float scale) {
        Particle created = Minecraft.getInstance().particleEngine.createParticle(particle,
                x, y, z, motionX, motionY, motionZ);
        if (created != null && scale != 1.0F) {
            created.scale(scale);
        }
    }

    private static void spawnGroundKick(ClientLevel level, double originX, double originY, double originZ,
            double thrustX, double thrustY, double thrustZ) {
        double thrustLengthSqr = thrustX * thrustX + thrustY * thrustY + thrustZ * thrustZ;
        if (thrustLengthSqr < 1.0E-6D) {
            return;
        }
        double thrustScale = 10.0D / Math.sqrt(thrustLengthSqr);
        Vec3 origin = new Vec3(originX, originY, originZ);
        Vec3 target = new Vec3(originX + thrustX * thrustScale, originY + thrustY * thrustScale, originZ + thrustZ * thrustScale);
        BlockHitResult hit = level.clip(new ClipContext(origin, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, Minecraft.getInstance().player));
        if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP) {
            return;
        }
        BlockState state = level.getBlockState(hit.getBlockPos());
        Vec3 hitLocation = hit.getLocation();
        double deltaX = originX - hitLocation.x;
        double deltaY = originY - hitLocation.y;
        double deltaZ = originZ - hitLocation.z;
        double distance = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
        int count = Math.max(0, (int) (10.0D - distance));
        double speed = 0.75D - distance * 0.075D;
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, state);
        for (int i = 0; i < count; i++) {
            double theta = level.random.nextDouble() * Math.PI * 2.0D;
            level.addParticle(dust,
                    hitLocation.x, hitLocation.y + 0.1D, hitLocation.z,
                    Math.cos(theta) * speed, 0.1D, Math.sin(theta) * speed);
        }
    }

    private static double clamp(double value, double max) {
        return Mth.clamp(value, -max, max);
    }

    private static void spawnVanillaBurst(ClientLevel level, CompoundTag data, double x, double y, double z) {
        double motion = data.getDouble("motion");
        int count = Math.max(0, data.getInt("count"));
        String mode = data.getString("mode");
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double motionX = random.nextGaussian() * motion;
            double motionY = random.nextGaussian() * motion;
            double motionZ = random.nextGaussian() * motion;
            if (ParticleUtil.VANILLA_BLOCK_DUST.equals(mode)) {
                Particle particle = new LegacyVanillaExtTerrainParticle(level, x, y, z, motionX, motionY + 0.2D, motionZ,
                        LegacyBlockStateMappings.fromParticleData(data));
                addWithLifetime(particle, 50 + random.nextInt(50));
            } else {
                spawnNamedVanilla(level, mode, x, y, z, motionX, motionY, motionZ);
            }
        }
    }

    private static void spawnVanillaExt(ClientLevel level, CompoundTag data, double x, double y, double z) {
        String mode = data.getString("mode");
        double motionX = data.getDouble("mX");
        double motionY = data.getDouble("mY");
        double motionZ = data.getDouble("mZ");
        if (ParticleUtil.VANILLA_VOLCANO.equals(mode)) {
            addExSmoke(level, x, y, z,
                    level.random.nextGaussian() * 0.2D,
                    2.5D + level.random.nextDouble(),
                    level.random.nextGaussian() * 0.2D,
                    100.0F,
                    200 + level.random.nextInt(50),
                    0.35F,
                    0.35F,
                    0.35F);
            return;
        }
        if (ParticleUtil.VANILLA_LARGE_EXPLODE.equals(mode)) {
            int count = data.contains("count") ? Byte.toUnsignedInt(data.getByte("count")) : 0;
            Particle primary = LargeExplodeParticle.primary(level, x, y, z, data.getFloat("size"));
            if (primary != null) {
                Minecraft.getInstance().particleEngine.add(primary);
            }
            for (int i = 0; i < count; i++) {
                Particle secondary = LargeExplodeParticle.secondary(level, x, y, z, i + 1.0F);
                if (secondary != null) {
                    Minecraft.getInstance().particleEngine.add(secondary);
                }
            }
            return;
        }
        if (ParticleUtil.VANILLA_TOWN_AURA.equals(mode)) {
            float color = 0.5F + level.random.nextFloat() * 0.5F;
            addLegacyAura(level, x, y, z, motionX, motionY, motionZ,
                    0.8F * color, 0.9F * color, color, data.getBoolean("deconColor"));
            return;
        }
        Particle particle = createVanillaExtParticle(level, data, x, y, z, motionX, motionY, motionZ);
        if (particle != null) {
            applyLegacyVanillaExtOverrides(particle, data);
            Minecraft.getInstance().particleEngine.add(particle);
        } else {
            Particle fallback = spawnNamedVanilla(level, mode, x, y, z, motionX, motionY, motionZ);
            if (fallback != null) {
                applyLegacyVanillaExtOverrides(fallback, data);
            }
        }
    }

    private static void spawnSmoke(ClientLevel level, CompoundTag data, double x, double y, double z) {
        String mode = data.getString("mode");
        int count = Math.max(1, data.getInt("count"));
        RandomSource random = level.random;
        if ("cloud".equals(mode) || "radial".equals(mode)) {
            double ySpread = "cloud".equals(mode) ? 1.0D + count / 100 : 1.0D + count / 50;
            double xzSpread = "cloud".equals(mode) ? 1.0D + count / 150 : 1.0D + count / 50;
            for (int i = 0; i < count; i++) {
                double motionY = random.nextGaussian() * ySpread;
                if ("cloud".equals(mode) && random.nextBoolean()) {
                    motionY = Math.abs(motionY);
                }
                level.addParticle(ModParticleTypes.EX_SMOKE.get(), x, y, z,
                        random.nextGaussian() * xzSpread, motionY, random.nextGaussian() * xzSpread);
            }
        } else if ("radialDigamma".equals(mode)) {
            spawnRadialDigamma(level, x, y, z, count);
        } else if ("shock".equals(mode)) {
            spawnRadial(level, ModParticleTypes.EX_SMOKE.get(), x, y, z, count, Math.max(0.1D, data.getDouble("strength")));
        } else if ("shockRand".equals(mode)) {
            spawnRadialRandom(level, ModParticleTypes.EX_SMOKE.get(), x, y, z, count, data.getDouble("strength"));
        } else if ("wave".equals(mode)) {
            spawnRing(level, ModParticleTypes.EX_SMOKE.get(), x, y, z, count, Math.max(0.1D, data.getDouble("range")), 50);
        } else if ("foamSplash".equals(mode)) {
            spawnRing(level, ModParticleTypes.FOAM.get(), x, y, z, count, Math.max(0.1D, data.getDouble("range")), 50);
        }
    }

    private static void spawnContrail(ClientLevel level, CompoundTag data, double x, double y, double z, String type) {
        double motionX = data.contains("moX") ? data.getDouble("moX") : 0.0D;
        double motionY = data.contains("moY") ? data.getDouble("moY") : 0.0D;
        double motionZ = data.contains("moZ") ? data.getDouble("moZ") : 0.0D;
        if (ParticleUtil.TYPE_MISSILE_CONTRAIL.equals(type)) {
            spawnMissileContrail(level, data, x, y, z, motionX, motionY, motionZ);
            return;
        }
        if (!spawnLegacyContrail(level, x, y, z, 0.0D, 0.0D, 0.0D, type)) {
            level.addParticle(ModParticleTypes.CONTRAIL.get(), x, y, z, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnMissileContrail(ClientLevel level, CompoundTag data, double x, double y, double z,
            double motionX, double motionY, double motionZ) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.distanceToSqr(x, y, z) > FAR_PARTICLE_DISTANCE_SQ) {
            return;
        }
        float scale = data.contains("scale") ? data.getFloat("scale") : 1.0F;
        int lifetime = data.contains("maxAge") ? Math.max(1, data.getInt("maxAge")) : 300 + level.random.nextInt(50);
        RocketFlameParticle particle = RocketFlameParticle.createLegacy(level, x, y, z, motionX, motionY, motionZ, scale, lifetime);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        } else {
            level.addParticle(ModParticleTypes.ROCKET_FLAME.get(), x, y, z, motionX, motionY, motionZ);
        }
    }

    private static boolean spawnLegacyContrail(ClientLevel level, double x, double y, double z,
            double motionX, double motionY, double motionZ, String type) {
        float red = 0.0F;
        float green = 0.0F;
        float blue = 0.0F;
        if (ParticleUtil.TYPE_EX_SOLID.equals(type)) {
            red = 0.3F;
            green = 0.2F;
            blue = 0.05F;
        } else if (ParticleUtil.TYPE_EX_HYDROGEN.equals(type)) {
            red = 0.7F;
            green = 0.7F;
            blue = 0.7F;
        } else if (ParticleUtil.TYPE_EX_BALEFIRE.equals(type)) {
            red = 0.2F;
            green = 0.7F;
            blue = 0.2F;
        }
        LegacyContrailParticle particle = LegacyContrailParticle.create(level, x, y, z, motionX, motionY, motionZ, red, green, blue, 1.0F);
        if (particle == null) {
            return false;
        }
        Minecraft.getInstance().particleEngine.add(particle);
        return true;
    }

    private static void spawnWaterSplash(ClientLevel level, double x, double y, double z) {
        RandomSource random = level.random;
        for (int i = 0; i < 10; i++) {
            level.addParticle(ParticleTypes.CLOUD, x + random.nextGaussian(), y + random.nextGaussian(), z + random.nextGaussian(),
                    0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnExhaust(ClientLevel level, CompoundTag data, double x, double y, double z) {
        String mode = data.getString("mode");
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.distanceToSqr(x, y, z) > FAR_PARTICLE_DISTANCE_SQ) {
            return;
        }
        int count = Math.max(1, data.getInt("count"));
        double width = data.getDouble("width");
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            if (ParticleUtil.EXHAUST_SOYUZ.equals(mode)) {
                double particleX = x + random.nextGaussian() * width;
                double particleZ = z + random.nextGaussian() * width;
                double motionY = -0.75D + random.nextDouble() * 0.5D;
                // ClientProxy adds this FX directly after its 350-block gate.
                // ClientLevel.addParticle would apply vanilla's 32-block gate
                // again, hiding the exhaust from ordinary launch spectators.
                Particle particle = RocketFlameParticle.createLegacy(level, particleX, y, particleZ,
                        0.0D, motionY, 0.0D, 1.0F, 300 + random.nextInt(50));
                if (particle != null) {
                    // The source assigns motion after construction. Modern
                    // Particle's velocity constructor normalizes/randomizes it.
                    particle.setParticleSpeed(0.0D, motionY, 0.0D);
                    Minecraft.getInstance().particleEngine.add(particle);
                }
            }
        }
    }

    private static void spawnFlamethrower(ClientLevel level, CompoundTag data, double x, double y, double z) {
        int meta = data.getInt("meta");
        ParticleOptions particle = switch (meta) {
            case FlamethrowerParticle.META_BALEFIRE -> ModParticleTypes.FLAMETHROWER_BALEFIRE.get();
            case FlamethrowerParticle.META_DIGAMMA -> ModParticleTypes.FLAMETHROWER_DIGAMMA.get();
            case FlamethrowerParticle.META_OXY -> ModParticleTypes.FLAMETHROWER_OXY.get();
            case FlamethrowerParticle.META_BLACK -> ModParticleTypes.FLAMETHROWER_BLACK.get();
            default -> ModParticleTypes.FLAMETHROWER.get();
        };
        // FlameCreator.makeParticle adds directly to the engine; its callers already
        // enforce their source range. ClientLevel adds a second, vanilla distance gate.
        Minecraft.getInstance().particleEngine.createParticle(particle, x, y, z, 0.0D, 0.0D, 0.0D);
    }

    private static void spawnEntitySweat(ClientLevel level, CompoundTag data) {
        Entity entity = level.getEntity(data.getInt("entity"));
        if (!(entity instanceof LivingEntity)) {
            return;
        }
        BlockState state = LegacyBlockStateMappings.fromParticleData(data);
        int count = data.getInt("count");
        for (int i = 0; i < count; i++) {
            double x = entity.getBoundingBox().minX - 0.2D + (entity.getBoundingBox().getXsize() + 0.4D) * level.random.nextDouble();
            double y = entity.getBoundingBox().minY + (entity.getBoundingBox().getYsize() + 0.2D) * level.random.nextDouble();
            double z = entity.getBoundingBox().minZ - 0.2D + (entity.getBoundingBox().getZsize() + 0.4D) * level.random.nextDouble();
            Particle particle = new LegacyVanillaExtTerrainParticle(level, x, y, z, 0.0D, 0.0D, 0.0D, state);
            addWithLifetime(particle, 150 + level.random.nextInt(50));
        }
    }

    private static void spawnEntityVomit(ClientLevel level, CompoundTag data) {
        Entity entity = level.getEntity(data.getInt("entity"));
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        int count = data.getInt("count") / particleSettingDivisor();
        String mode = data.getString("mode");
        if (count <= 0 || !(ParticleUtil.VOMIT_NORMAL.equals(mode) || ParticleUtil.VOMIT_BLOOD.equals(mode)
                || ParticleUtil.VOMIT_SMOKE.equals(mode))) {
            return;
        }

        Vec3 look = living.getLookAngle();
        // The old player's yOffset correction is already included in getEyeY().
        double x = living.getX();
        double y = living.getEyeY();
        double z = living.getZ();
        for (int i = 0; i < count; i++) {
            double randomX = level.random.nextGaussian();
            double randomY = level.random.nextGaussian();
            double randomZ = level.random.nextGaussian();

            if (ParticleUtil.VOMIT_SMOKE.equals(mode)) {
                if (HbmSmokeParticle.exSmokeSprites() != null) {
                    double motionX = (look.x + randomX * 0.1D) * 0.05D;
                    double motionY = (look.y + randomY * 0.1D) * 0.05D;
                    double motionZ = (look.z + randomZ * 0.1D) * 0.05D;
                    Particle particle = new HbmSmokeParticle(level, x, y, z,
                            motionX, motionY, motionZ,
                            HbmSmokeParticle.exSmokeSprites(), 0.2F, 10 + level.random.nextInt(10));
                    particle.setParticleSpeed(motionX, motionY, motionZ);
                    Minecraft.getInstance().particleEngine.add(particle);
                }
            } else {
                BlockState state = ParticleUtil.VOMIT_BLOOD.equals(mode)
                        ? Blocks.REDSTONE_BLOCK.defaultBlockState()
                        : (level.random.nextBoolean() ? Blocks.LIME_TERRACOTTA : Blocks.GREEN_TERRACOTTA).defaultBlockState();
                double motionX = (look.x + randomX * 0.2D) * 0.2D;
                double motionY = (look.y + randomY * 0.2D) * 0.2D;
                double motionZ = (look.z + randomZ * 0.2D) * 0.2D;
                Particle particle = new LegacyVanillaExtTerrainParticle(level, x, y, z,
                        motionX, motionY, motionZ, state);
                addWithLifetime(particle, 150 + level.random.nextInt(50));
            }
        }
    }

    private static int particleSettingDivisor() {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        return switch (status) {
            case DECREASED -> 2;
            case MINIMAL -> 3;
            default -> 1;
        };
    }

    private static boolean minimalParticleSetting() {
        return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL;
    }

    private static boolean allParticleSetting() {
        return Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL;
    }

    private static boolean legacyVisibleParticleSetting(ClientLevel level) {
        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        if (status == ParticleStatus.MINIMAL) {
            return false;
        }
        return status == ParticleStatus.ALL || level.random.nextBoolean();
    }

    private static void addWithLifetime(Particle particle, int lifetime) {
        if (particle == null) {
            return;
        }
        particle.setLifetime(lifetime);
        Minecraft.getInstance().particleEngine.add(particle);
    }

    private static void setParticleColor(Particle particle, int color) {
        float red = ((color >> 16) & 255) / 255.0F;
        float green = ((color >> 8) & 255) / 255.0F;
        float blue = (color & 255) / 255.0F;
        particle.setColor(red, green, blue);
    }

    private static void spawnWeaponExplosion(ClientLevel level, CompoundTag data, double x, double y, double z) {
        int count = Math.max(1, data.getInt("count"));
        double scale = Math.max(0.25D, data.getFloat("scale"));
        double speed = Math.max(0.05D, data.getFloat("speed"));
        level.addParticle(ParticleTypes.EXPLOSION, x, y, z, 0.0D, 0.0D, 0.0D);
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double mx = random.nextGaussian() * 0.15D * speed;
            double my = Math.abs(random.nextGaussian()) * 0.08D * speed;
            double mz = random.nextGaussian() * 0.15D * speed;
            level.addParticle(ParticleTypes.LARGE_SMOKE,
                    x + random.nextGaussian() * scale * 0.2D,
                    y + random.nextDouble() * scale * 0.25D,
                    z + random.nextGaussian() * scale * 0.2D,
                    mx, my, mz);
            if (i % 2 == 0) {
                level.addParticle(ParticleTypes.FLAME, x, y, z, mx * 0.5D, my * 0.5D, mz * 0.5D);
            }
        }
    }

    private static void spawnAmat(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Minecraft.getInstance().particleEngine.add(new AmatFlashParticle(level, x, y, z, Math.max(0.1F, data.getFloat("scale"))));
    }

    private static void spawnTau(ClientLevel level, CompoundTag data, double x, double y, double z) {
        boolean small = data.getBoolean("small");
        int count = data.contains("count") ? Byte.toUnsignedInt(data.getByte("count")) : 1;
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            Minecraft.getInstance().particleEngine.add(new TauSparkParticle(level, x, y, z,
                    random.nextGaussian() * 0.05D, 0.05D, random.nextGaussian() * 0.05D, small));
        }
        spawnHadron(level, x, y, z, small);
    }

    private static void spawnHadron(ClientLevel level, double x, double y, double z, boolean small) {
        Particle particle = HadronParticle.create(level, x, y, z, small);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnRbmkFlame(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Particle particle = RbmkAnimatedParticle.flame(level, x, y, z, Math.max(1, getInt(data, "maxAge", 40)));
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnRbmkSteam(ClientLevel level, double x, double y, double z) {
        Particle particle = RbmkAnimatedParticle.steam(level, x, y, z);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnRbmkMush(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Particle particle = RbmkAnimatedParticle.mush(level, x, y, z, Math.max(0.1F, getFloat(data, "scale", 1.0F)));
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnCoolingTower(ClientLevel level, CompoundTag data, double x, double y, double z) {
        if (!legacyVisibleParticleSetting(level)) {
            return;
        }
        int lifetime = Math.max(1, getInt(data, "life", 80) / particleSettingDivisor());
        Particle particle = data.getBoolean("fluidMist")
                ? CoolingTowerParticle.createFluidMist(level, x, y, z, lifetime, data.getInt("color"))
                : CoolingTowerParticle.create(level, x, y, z,
                getFloat(data, "lift", 0.3F),
                getFloat(data, "base", 1.0F),
                getFloat(data, "max", 1.0F),
                lifetime,
                !data.contains("noWind"),
                getFloat(data, "strafe", 0.075F),
                getFloat(data, "alpha", 0.25F),
                data.contains("color") ? data.getInt("color") : -1);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnSplash(ClientLevel level, CompoundTag data, double x, double y, double z) {
        if (!legacyVisibleParticleSetting(level)) {
            return;
        }
        Particle particle = LegacySplashParticle.create(level, x, y, z, data.contains("color") ? data.getInt("color") : -1);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnRift(ClientLevel level, double x, double y, double z) {
        Minecraft.getInstance().particleEngine.add(new RiftParticle(level, x, y, z));
    }

    private static void spawnFluidFill(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Particle particle = FluidFillParticle.create(level, x, y, z,
                data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"),
                data.contains("color") ? data.getInt("color") : -1);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnFoundry(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Minecraft.getInstance().particleEngine.add(new FoundryParticle(level, x, y, z,
                data.getInt("color"),
                data.getByte("dir"),
                getFloat(data, "len", 1.0F),
                getFloat(data, "base", 0.0F),
                getFloat(data, "off", 0.0F)));
    }

    private static void spawnMuke(ClientLevel level, CompoundTag data, double x, double y, double z, boolean tiny) {
        boolean balefire = data.getBoolean("balefire");
        boolean continuousShockwave = data.getBoolean("continuousShockwave");

        Particle wave = continuousShockwave
                ? MukeWaveParticle.createSmallNuke(level, x, y, z, 45.0F, 25)
                : MukeWaveParticle.create(level, x, y, z, 45.0F, 25);
        if (wave != null) {
            Minecraft.getInstance().particleEngine.add(wave);
            if (continuousShockwave) {
                HbmRenderEffects.spawnSmallNukeWarpShockwave(x, y, z, 45.0F, 25);
            } else {
                HbmRenderEffects.spawnNuclearWarpShockwave(x, y, z, 45.0F, 25);
            }
        }
        if (!tiny) {
            Minecraft.getInstance().particleEngine.add(new MukeFlashParticle(level, x, y, z, balefire, continuousShockwave));
            applyClientJolt(15, 15);
            return;
        }

        RandomSource random = level.random;
        for (double d = 0.0D; d <= 1.6D + 1.0E-9D; d += 0.1D) {
            spawnMukeCloud(level, x, y, z,
                    random.nextGaussian() * 0.05D,
                    d + random.nextGaussian() * 0.02D,
                    random.nextGaussian() * 0.05D,
                    false);
        }
        for (int i = 0; i < 50; i++) {
            spawnMukeCloud(level, x, y + 0.5D, z,
                    random.nextGaussian() * 0.5D,
                    random.nextInt(5) == 0 ? 0.02D : 0.0D,
                    random.nextGaussian() * 0.5D,
                    false);
        }
        for (int i = 0; i < 15; i++) {
            double motionX = random.nextGaussian() * 0.2D;
            double motionZ = random.nextGaussian() * 0.2D;
            if (motionX * motionX + motionZ * motionZ > 0.75D) {
                motionX *= 0.5D;
                motionZ *= 0.5D;
            }
            double motionY = 1.6D + (random.nextDouble() * 2.0D - 1.0D) * (0.75D - (motionX * motionX + motionZ * motionZ)) * 0.5D;
            spawnMukeCloud(level, x, y, z, motionX, motionY + random.nextGaussian() * 0.02D, motionZ, false);
        }
        applyClientJolt(15, 15);
    }

    private static void spawnMukeCloud(ClientLevel level, double x, double y, double z,
            double motionX, double motionY, double motionZ, boolean balefire) {
        MukeCloudParticle.add(level, x, y, z, motionX, motionY, motionZ, balefire);
    }

    private static void spawnUfoCloud(ClientLevel level, CompoundTag data, double x, double y, double z) {
        double motion = data.getDouble("motion");
        RandomSource random = level.random;
        spawnMukeCloud(level, x, y, z, random.nextGaussian() * motion, 0.0D, random.nextGaussian() * motion, false);
    }

    private static void spawnChaosCloud(ClientLevel level, CompoundTag data, double x, double y, double z) {
        ParticleOptions particle = switch (data.getString("mode")) {
            case ParticleUtil.CHAOS_CLOUD_GREEN -> ModParticleTypes.CHAOS_CLOUD_GREEN.get();
            case ParticleUtil.CHAOS_CLOUD_PINK -> ModParticleTypes.CHAOS_CLOUD_PINK.get();
            default -> ModParticleTypes.CHAOS_CLOUD_ORANGE.get();
        };
        level.addParticle(particle, x, y, z, data.getDouble("mX"), data.getDouble("mY"), data.getDouble("mZ"));
    }

    private static void spawnExplosionLarge(ClientLevel level, CompoundTag data, double x, double y, double z) {
        RandomSource random = level.random;
        int cloudCount = Math.max(1, getInt(data, "cloudCount", 15));
        int debrisCount = Math.max(0, getInt(data, "debrisCount", 10));
        int debrisSize = Math.max(0, getInt(data, "debrisSize", 16));
        int debrisRetry = Mth.clamp(getInt(data, "debrisRetry", 50), 0, 512);
        float cloudScale = Math.max(0.25F, getFloat(data, "cloudScale", 5.0F));
        float cloudSpeedMult = Math.max(0.1F, getFloat(data, "cloudSpeedMult", 1.0F));
        float waveScale = Math.max(4.0F, getFloat(data, "waveScale", 45.0F));
        float damageRadius = getFloat(data, "damageRadius", 0.0F);
        float debrisVelocity = Math.max(0.0F, getFloat(data, "debrisVelocity", 1.0F));
        float debrisHorizontalDeviation = Math.max(0.0F, getFloat(data, "debrisHorizontalDeviation", 3.0F));
        float debrisVerticalOffset = getFloat(data, "debrisVerticalOffset", -2.0F);
        float soundRange = data.getFloat("soundRange");

        HbmDelayedSounds.playExplosionLarge(x, y, z, soundRange);
        Particle wave = MukeWaveParticle.createConventional(level, x, y + 2.0D, z, waveScale,
                Math.max(1, (int) (25.0F * waveScale / 45.0F)), damageRadius);
        if (wave != null) {
            Minecraft.getInstance().particleEngine.add(wave);
        }

        for (int i = 0; i < cloudCount; i++) {
            double motionX = random.nextGaussian() * 0.5D * cloudSpeedMult;
            double motionY = random.nextDouble() * 3.0D * cloudSpeedMult;
            double motionZ = random.nextGaussian() * 0.5D * cloudSpeedMult;
            Particle particle = RocketFlameParticle.createLegacy(level, x, y, z,
                    motionX, motionY, motionZ, cloudScale, 70 + random.nextInt(20));
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
            } else {
                level.addParticle(ModParticleTypes.ROCKET_FLAME.get(), x, y, z, motionX, motionY, motionZ);
            }
        }

        for (int i = 0; i < debrisCount; i++) {
            if (debrisSize <= 0) {
                continue;
            }
            double offsetX = random.nextGaussian() * debrisHorizontalDeviation;
            double offsetZ = random.nextGaussian() * debrisHorizontalDeviation;
            BlockState[] debrisStates = sampleLegacyDebrisStates(level,
                    x + offsetX, y + debrisVerticalOffset, z + offsetZ,
                    debrisSize, debrisRetry, random);
            double angleZ = -(45.0D + random.nextFloat() * 25.0D) * Mth.DEG_TO_RAD;
            double angleY = random.nextDouble() * Math.PI * 2.0D;
            double baseX = debrisVelocity * Math.cos(angleZ);
            double motionY = debrisVelocity * Math.sin(angleZ);
            double cosY = Math.cos(angleY);
            double sinY = Math.sin(angleY);
            Particle particle = LegacyDebrisParticle.create(level, x, y, z,
                    baseX * cosY, motionY, -baseX * sinY, debrisStates, debrisSize);
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
            }
        }
    }

    private static void spawnExplosionSmall(ClientLevel level, CompoundTag data, double x, double y, double z) {
        RandomSource random = level.random;
        int cloudCount = Math.max(1, getInt(data, "cloudCount", 10));
        int debris = Math.max(0, getInt(data, "debris", 15));
        float cloudScale = Math.max(0.25F, getFloat(data, "cloudScale", 2.0F));
        float cloudSpeedMult = Math.max(0.1F, getFloat(data, "cloudSpeedMult", 0.5F));

        HbmDelayedSounds.playExplosionSmall(x, y, z);
        level.addParticle(ParticleTypes.EXPLOSION, x, y, z, 0.0D, 0.0D, 0.0D);
        for (int i = 0; i < cloudCount; i++) {
            Particle particle = ExplosionSmallParticle.create(level, x, y, z, cloudScale, cloudSpeedMult);
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
            }
        }

        BlockState debrisState = nearbyBlockState(level, x, y, z);
        if (debrisState.isAir()) {
            return;
        }
        for (int i = 0; i < debris; i++) {
            Particle particle = new TerrainParticle(level, x, y + 0.1D, z,
                    random.nextGaussian() * 0.2D,
                    0.5D + random.nextDouble() * 0.7D,
                    random.nextGaussian() * 0.2D,
                    debrisState);
            particle.scale(2.0F);
            addWithLifetime(particle, 50 + random.nextInt(20));
        }
    }

    private static void spawnVntExplosion(ClientLevel level, CompoundTag data, double x, double y, double z) {
        RandomSource random = level.random;
        float size = Math.max(0.0F, getFloat(data, "size", 0.0F));
        if (size >= 2.0F) {
            level.addParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1.0D, 0.0D, 0.0D);
        } else {
            level.addParticle(ParticleTypes.EXPLOSION, x, y, z, 1.0D, 0.0D, 0.0D);
        }

        long[] blocks = data.getLongArray("blocks");
        for (long packed : blocks) {
            BlockPos pos = BlockPos.of(packed);
            double originX = pos.getX() + random.nextFloat();
            double originY = pos.getY() + random.nextFloat();
            double originZ = pos.getZ() + random.nextFloat();
            double motionX = originX - x;
            double motionY = originY - y;
            double motionZ = originZ - z;
            double distance = Math.sqrt(motionX * motionX + motionY * motionY + motionZ * motionZ);
            if (distance < 1.0E-5D) {
                distance = 1.0D;
            }
            motionX /= distance;
            motionY /= distance;
            motionZ /= distance;
            double modifier = 0.5D / (distance / Math.max(size, 0.1D) + 0.1D);
            modifier *= random.nextFloat() * random.nextFloat() + 0.3F;
            motionX *= modifier;
            motionY *= modifier;
            motionZ *= modifier;

            Particle explode = LargeExplodeParticle.explode(level,
                    (originX + x) * 0.5D,
                    (originY + y) * 0.5D,
                    (originZ + z) * 0.5D,
                    motionX, motionY, motionZ);
            if (explode != null) {
                Minecraft.getInstance().particleEngine.add(explode);
            } else {
                level.addParticle(ParticleTypes.EXPLOSION, (originX + x) * 0.5D, (originY + y) * 0.5D, (originZ + z) * 0.5D,
                        motionX, motionY, motionZ);
            }
            level.addParticle(ParticleTypes.SMOKE, originX, originY, originZ, motionX, motionY, motionZ);
        }
    }

    private static void spawnBlackPowder(ClientLevel level, CompoundTag data, double x, double y, double z) {
        RandomSource random = level.random;
        double headingX = data.getDouble("hX");
        double headingY = data.getDouble("hY");
        double headingZ = data.getDouble("hZ");
        double length = Math.sqrt(headingX * headingX + headingY * headingY + headingZ * headingZ);
        if (length < 1.0E-5D) {
            headingY = 1.0D;
            length = 1.0D;
        }
        headingX /= length;
        headingY /= length;
        headingZ /= length;

        int cloudCount = Math.max(0, getInt(data, "cloudCount", 8));
        int sparkCount = Math.max(0, getInt(data, "sparkCount", 12));
        float cloudSpeedMult = Math.max(0.0F, getFloat(data, "cloudSpeedMult", 0.35F));
        float sparkSpeedMult = Math.max(0.0F, getFloat(data, "sparkSpeedMult", 0.5F));

        for (int i = 0; i < cloudCount; i++) {
            double speed = 0.85D + random.nextDouble() * 0.3D;
            Particle particle = BlackPowderSmokeParticle.create(level, x, y, z,
                    headingX * cloudSpeedMult * speed + random.nextGaussian() * 0.05D,
                    headingY * cloudSpeedMult * speed + random.nextGaussian() * 0.05D,
                    headingZ * cloudSpeedMult * speed + random.nextGaussian() * 0.05D,
                    getFloat(data, "cloudScale", 1.0F));
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
            }
        }
        for (int i = 0; i < sparkCount; i++) {
            double speed = 0.85D + random.nextDouble() * 0.3D;
            level.addParticle(ModParticleTypes.BLACK_POWDER_SPARK.get(), x, y, z,
                    headingX * sparkSpeedMult * speed + random.nextGaussian() * 0.02D,
                    headingY * sparkSpeedMult * speed + random.nextGaussian() * 0.02D,
                    headingZ * sparkSpeedMult * speed + random.nextGaussian() * 0.02D);
        }
    }

    private static void spawnAshes(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Entity entity = level.getEntity(data.getInt("entityID"));
        if (entity != null) {
            ClientForgeEvents.vanishEntity(entity.getId());
        }
        double centerX = entity == null ? x : entity.getX();
        double centerY = entity == null ? y : entity.getY();
        double centerZ = entity == null ? z : entity.getZ();
        double width = entity == null ? 0.6D : entity.getBbWidth();
        double height = entity == null ? 1.8D : entity.getBbHeight();
        int count = Math.max(1, getInt(data, "ashesCount", 16));
        float scale = Math.max(0.1F, getFloat(data, "ashesScale", 1.0F));
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            double px = centerX + (width + scale * 2.0D) * (random.nextDouble() - 0.5D);
            double py = centerY + height * random.nextDouble();
            double pz = centerZ + (width + scale * 2.0D) * (random.nextDouble() - 0.5D);
            Particle particle = AshesParticle.create(level, px, py, pz, scale);
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
            }
            level.addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void spawnCasing(ClientLevel level, CompoundTag data, double x, double y, double z) {
        if (ParticleUtil.TYPE_LEGACY_CASING.equals(data.getString("type"))) {
            spawnLegacyCasing(level, data, x, y, z);
            return;
        }
        double motionX = data.getDouble("mX");
        double motionY = data.getDouble("mY");
        double motionZ = data.getDouble("mZ");
        SpentCasingParticle particle = new SpentCasingParticle(level, x, y, z, motionX, motionY, motionZ,
                getFloat(data, "yaw", 0.0F),
                getFloat(data, "pitch", 0.0F),
                getFloat(data, "mPitch", 5.0F),
                getFloat(data, "mYaw", 10.0F),
                data.contains("name") ? data.getString("name") : "default",
                data.getBoolean("smoking"),
                getInt(data, "smokeLife", 0),
                data.contains("smokeLift") ? data.getDouble("smokeLift") : 0.5D,
                getInt(data, "nodeLife", 30));
        if (data.contains("portEntity")) particle.ejectFrom(data.getInt("portEntity"));
        Minecraft.getInstance().particleEngine.add(particle);
    }

    private static void spawnLegacyCasing(ClientLevel level, CompoundTag data, double x, double y, double z) {
        LegacyCasingEjectors.LegacyCasingEjector ejector = LegacyCasingEjectors.byId(data.getInt("ej"));
        if (ejector == null) {
            return;
        }
        String name = data.contains("name") ? data.getString("name") : "default";
        float pitch = getFloat(data, "pitch", 0.0F);
        float yaw = getFloat(data, "yaw", 0.0F);
        boolean crouched = data.getBoolean("crouched");
        int amount = Math.max(1, ejector.amount());
        double[] motionAndOffset = LegacyCasingEjectors.scratchMotionAndOffset();
        for (int i = 0; i < amount; i++) {
            ejector.writeMotionAndOffset(pitch, yaw, crouched, level.random, motionAndOffset);
            Particle particle = new SpentCasingParticle(level,
                    x + motionAndOffset[LegacyCasingEjectors.OFFSET_X],
                    y + motionAndOffset[LegacyCasingEjectors.OFFSET_Y],
                    z + motionAndOffset[LegacyCasingEjectors.OFFSET_Z],
                    motionAndOffset[LegacyCasingEjectors.MOTION_X],
                    motionAndOffset[LegacyCasingEjectors.MOTION_Y],
                    motionAndOffset[LegacyCasingEjectors.MOTION_Z],
                    (float) Math.toDegrees(yaw),
                    (float) Math.toDegrees(pitch),
                    (float) (level.random.nextGaussian() * 5.0D),
                    (float) (level.random.nextGaussian() * 10.0D),
                    name, false, 0, 0.0D, 0);
            Minecraft.getInstance().particleEngine.add(particle);
        }
    }

    private static void spawnSkeleton(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Entity entity = level.getEntity(data.getInt("entityID"));
        if (!(entity instanceof LivingEntity living)) {
            return;
        }
        // Raid beasts are not villager-shaped humanoids. Never attach the
        // skeleton/vanish path just because an entity participates in raids.
        if (living instanceof Ravager || living.getType() == EntityType.RAVAGER) {
            return;
        }
        ClientForgeEvents.vanishEntity(entity.getId());
        boolean gib = data.getBoolean("gib");
        boolean skeletonEntity = living instanceof AbstractSkeleton;
        float force = Math.max(0.0F, getFloat(data, "force", 0.15F));
        float brightness = Mth.clamp(getFloat(data, "brightness", 1.0F), 0.0F, 1.0F);
        RandomSource random = level.random;
        if (usesVillagerSkeleton(living)) {
            spawnVillagerSkeletonBones(level, living, gib, skeletonEntity, force, brightness, random);
        } else if (usesZombieSkeleton(living)) {
            spawnZombieSkeletonBones(level, living, gib, skeletonEntity, force, brightness, random);
        } else if (usesBipedSkeleton(living)) {
            spawnBipedSkeletonBones(level, living, gib, skeletonEntity, force, brightness, random);
        }
    }

    private static void spawnGiblets(ClientLevel level, CompoundTag data, double x, double y, double z) {
        Entity entity = level.getEntity(data.getInt("ent"));
        if (entity == null) {
            return;
        }
        ClientForgeEvents.vanishEntity(entity.getId());
        float width = entity.getBbWidth();
        float height = entity.getBbHeight();
        int gridWidth = (int) (width / 0.25F);
        int gridHeight = (int) (height / 0.25F);
        int count = (int) (gridWidth * 1.5D * gridHeight);
        if (data.contains("cDiv")) {
            count = (int) Math.ceil(count / (double) Math.max(1, data.getInt("cDiv")));
        }
        if (count <= 0) {
            return;
        }
        int gibType = Mth.clamp(data.getInt("gibType"), ParticleUtil.GIBLET_MEAT, ParticleUtil.GIBLET_METAL);
        ParticleOptions particle = switch (gibType) {
            case ParticleUtil.GIBLET_SLIME -> ModParticleTypes.GIBLET_SLIME.get();
            case ParticleUtil.GIBLET_METAL -> ModParticleTypes.GIBLET_METAL.get();
            default -> ModParticleTypes.GIBLET_MEAT.get();
        };
        RandomSource random = level.random;
        double multiplier = random.nextInt(15) == 0 ? 10.0D : 1.0D;
        for (int i = 0; i < count; i++) {
            level.addParticle(particle, x, y, z,
                    random.nextGaussian() * 0.25D * multiplier,
                    random.nextDouble() * multiplier,
                    random.nextGaussian() * 0.25D * multiplier);
        }
    }

    private static void spawnBipedSkeletonBones(ClientLevel level, LivingEntity entity, boolean gib, boolean skeletonEntity,
            float force, float brightness, RandomSource random) {
        float bodyYaw = entity.yBodyRot;
        double radians = -bodyYaw / 180.0D * Math.PI;
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double leftArmX = 0.375D * cos;
        double leftArmZ = -0.375D * sin;
        double leftLegX = 0.125D * cos;
        double leftLegZ = -0.125D * sin;
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.SKULL, -entity.yHeadRot, entity.getXRot(), x, y + 1.75D, z);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.TORSO, -bodyYaw, 0.0F, x, y + 1.125D, z);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x + leftArmX, y + 1.125D, z + leftArmZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x - leftArmX, y + 1.125D, z - leftArmZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x + leftLegX, y + 0.375D, z + leftLegZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x - leftLegX, y + 0.375D, z - leftLegZ);
    }

    private static void spawnZombieSkeletonBones(ClientLevel level, LivingEntity entity, boolean gib, boolean skeletonEntity,
            float force, float brightness, RandomSource random) {
        float bodyYaw = entity.yBodyRot;
        double radians = -bodyYaw / 180.0D * Math.PI;
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double leftArmX = 0.375D * cos;
        double leftArmZ = -0.375D * sin;
        double forwardX = 0.25D * sin;
        double forwardZ = 0.25D * cos;
        double leftLegX = 0.125D * cos;
        double leftLegZ = -0.125D * sin;
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        boolean villagerHead = entity instanceof ZombieVillager || entity.getType() == EntityType.ZOMBIE_VILLAGER;
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                villagerHead ? SkeletonParticle.BoneType.SKULL_VILLAGER : SkeletonParticle.BoneType.SKULL,
                -entity.yHeadRot, entity.getXRot(), x, y + (villagerHead ? 1.6875D : 1.75D), z);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.TORSO, -bodyYaw, 0.0F, x, y + 1.125D, z);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, -90.0F, x + leftArmX + forwardX, y + 1.375D, z + leftArmZ + forwardZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, -90.0F, x - leftArmX + forwardX, y + 1.375D, z - leftArmZ + forwardZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x + leftLegX, y + 0.375D, z + leftLegZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x - leftLegX, y + 0.375D, z - leftLegZ);
    }

    private static void spawnVillagerSkeletonBones(ClientLevel level, LivingEntity entity, boolean gib, boolean skeletonEntity,
            float force, float brightness, RandomSource random) {
        float bodyYaw = entity.yBodyRot;
        double radians = -bodyYaw / 180.0D * Math.PI;
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);
        double leftArmX = 0.375D * cos;
        double leftArmZ = -0.375D * sin;
        double forwardX = 0.25D * sin;
        double forwardZ = 0.25D * cos;
        double leftLegX = 0.125D * cos;
        double leftLegZ = -0.125D * sin;
        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.SKULL_VILLAGER, -entity.yHeadRot, entity.getXRot(), x, y + 1.6875D, z);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.TORSO, -bodyYaw, 0.0F, x, y + 1.0D, z);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, -45.0F, x + leftArmX + forwardX, y + 1.125D, z + leftArmZ + forwardZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, -45.0F, x - leftArmX + forwardX, y + 1.125D, z - leftArmZ + forwardZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x + leftLegX, y + 0.375D, z + leftLegZ);
        spawnSkeletonBone(level, random, gib, skeletonEntity, force, brightness,
                SkeletonParticle.BoneType.LIMB, -bodyYaw, 0.0F, x - leftLegX, y + 0.375D, z - leftLegZ);
    }

    private static void spawnSkeletonBone(ClientLevel level, RandomSource random, boolean gib, boolean skeletonEntity,
            float force, float brightness, SkeletonParticle.BoneType type, float yaw, float pitch, double x, double y, double z) {
        if (gib && random.nextBoolean() && !skeletonEntity) {
            return;
        }
        SkeletonParticle particle = new SkeletonParticle(level, x, y, z, brightness, type, yaw, pitch);
        if (gib) {
            particle.makeGib(skeletonEntity);
            particle.setParticleSpeed(random.nextGaussian() * force, (random.nextGaussian() + 1.0D) * force, random.nextGaussian() * force);
        }
        Minecraft.getInstance().particleEngine.add(particle);
    }

    private static boolean usesZombieSkeleton(LivingEntity entity) {
        EntityType<?> type = entity.getType();
        return entity instanceof ZombieVillager || type == EntityType.ZOMBIE || type == EntityType.HUSK || type == EntityType.DROWNED
                || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.ZOMBIFIED_PIGLIN
                || type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.WITHER_SKELETON
                || entity.getClass() == EntityUndeadSoldier.class;
    }

    private static boolean usesVillagerSkeleton(LivingEntity entity) {
        EntityType<?> type = entity.getType();
        return entity instanceof AbstractVillager || entity instanceof AbstractIllager
                || type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER || type == EntityType.WITCH
                || type == EntityType.VINDICATOR || type == EntityType.PILLAGER
                || type == EntityType.EVOKER || type == EntityType.ILLUSIONER;
    }

    private static boolean usesBipedSkeleton(LivingEntity entity) {
        // SkeletonCreator used an explicit skullanizer whitelist, never a generic living fallback.
        // Modern illagers and piglins are an explicit extension requested for this port.
        EntityType<?> type = entity.getType();
        return entity instanceof Player || type == EntityType.PIGLIN || type == EntityType.PIGLIN_BRUTE;
    }

    public static void spawnVanilla(String mode, double x, double y, double z) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) spawnNamedVanilla(level, mode, x, y, z, 0, 0, 0);
    }

    public static void spawnLegacyColoredGasCloud(double x, double y, double z, float red, float green, float blue) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Particle particle = createColoredGasCloud(level, x, y, z, red, green, blue);
        if (particle != null) Minecraft.getInstance().particleEngine.add(particle);
        else spawnNamedVanilla(level, ParticleUtil.VANILLA_CLOUD, x, y, z, 0, 0, 0);
    }

    private static Particle createColoredGasCloud(ClientLevel level, double x, double y, double z,
            float red, float green, float blue) {
        float rng = level.random.nextFloat() * 0.1F;
        return LegacyGasCloudParticle.create(level, x, y, z, red + rng, green + rng, blue + rng);
    }

    private static Particle spawnNamedVanilla(ClientLevel level, String mode, double x, double y, double z, double motionX, double motionY, double motionZ) {
        if (ParticleUtil.VANILLA_EXPLODE.equals(mode)) {
            Particle particle = LargeExplodeParticle.explode(level, x, y, z, motionX, motionY, motionZ);
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
                return particle;
            } else {
                return Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.EXPLOSION, x, y, z, motionX, motionY, motionZ);
            }
        }
        if (ParticleUtil.VANILLA_LARGE_EXPLODE.equals(mode)) {
            Particle particle = LargeExplodeParticle.largeVanilla(level, x, y, z, (float) motionX);
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
                return particle;
            } else {
                return Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.EXPLOSION, x, y, z, motionX, motionY, motionZ);
            }
        }
        if (ParticleUtil.VANILLA_HUGE_EXPLOSION.equals(mode)) {
            Particle particle = LargeExplodeParticle.hugeExplosionSeed(level, x, y, z);
            if (particle != null) {
                Minecraft.getInstance().particleEngine.add(particle);
                return particle;
            } else {
                return Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.EXPLOSION_EMITTER, x, y, z, motionX, motionY, motionZ);
            }
        }
        ParticleOptions particle = switch (mode) {
            case ParticleUtil.VANILLA_FLAME -> ParticleTypes.FLAME;
            case ParticleUtil.VANILLA_SMOKE -> ParticleTypes.SMOKE;
            case ParticleUtil.VANILLA_CLOUD -> ParticleTypes.CLOUD;
            case ParticleUtil.VANILLA_TOWN_AURA -> ModParticleTypes.TOWN_AURA.get();
            case ParticleUtil.VANILLA_RED_DUST -> DustParticleOptions.REDSTONE;
            case ParticleUtil.VANILLA_BLUE_DUST -> BLUE_DUST;
            case ParticleUtil.VANILLA_GREEN_DUST -> GREEN_DUST;
            case ParticleUtil.VANILLA_FIREWORKS -> ParticleTypes.FIREWORK;
            case ParticleUtil.VANILLA_BLOCK_DUST -> STONE_BLOCK_DUST;
            case ParticleUtil.VANILLA_COLOR_DUST -> DustParticleOptions.REDSTONE;
            default -> null;
        };
        if (particle == null) {
            return null;
        }
        return Minecraft.getInstance().particleEngine.createParticle(particle, x, y, z, motionX, motionY, motionZ);
    }

    private static Particle createVanillaExtParticle(ClientLevel level, CompoundTag data, double x, double y, double z,
            double motionX, double motionY, double motionZ) {
        String mode = data.getString("mode");
        if (ParticleUtil.VANILLA_CLOUD.equals(mode) && data.contains("r")) {
            return createColoredGasCloud(level, x, y, z, data.getFloat("r"), data.getFloat("g"), data.getFloat("b"));
        }
        if (ParticleUtil.VANILLA_SMOKE.equals(mode) && data.contains("overrideAge") && HbmSmokeParticle.exSmokeSprites() != null) {
            Particle particle = new HbmSmokeParticle(level, x, y, z, motionX, motionY, motionZ,
                    HbmSmokeParticle.exSmokeSprites(), 1.0F, Math.max(1, data.getInt("overrideAge")), true);
            particle.setParticleSpeed(motionX, motionY, motionZ);
            return particle;
        }
        if (ParticleUtil.VANILLA_BLOCK_DUST.equals(mode)) {
            Particle particle = new LegacyVanillaExtTerrainParticle(level, x, y, z, motionX, motionY + 0.2D, motionZ,
                    LegacyBlockStateMappings.fromParticleData(data));
            particle.setLifetime(10 + level.random.nextInt(20));
            return particle;
        }
        if (ParticleUtil.VANILLA_COLOR_DUST.equals(mode)) {
            Particle particle = new LegacyVanillaExtTerrainParticle(level, x, y, z, motionX, motionY + 0.2D, motionZ,
                    Blocks.WHITE_WOOL.defaultBlockState());
            particle.setColor(data.getFloat("r"), data.getFloat("g"), data.getFloat("b"));
            particle.setLifetime(10 + level.random.nextInt(20));
            return particle;
        }
        return null;
    }

    private static void applyLegacyVanillaExtOverrides(Particle particle, CompoundTag data) {
        if (data.getInt("overrideAge") > 0) {
            particle.setLifetime(data.getInt("overrideAge"));
        }
        if (data.getBoolean("noclip")) {
            if (particle instanceof LegacyVanillaExtPhysicsOverride override) {
                override.hbm$setPhysics(false);
            }
        }
    }

    private interface LegacyVanillaExtPhysicsOverride {
        void hbm$setPhysics(boolean hasPhysics);
    }

    private static class LegacyVanillaExtTerrainParticle extends TerrainParticle implements LegacyVanillaExtPhysicsOverride {
        protected LegacyVanillaExtTerrainParticle(ClientLevel level, double x, double y, double z,
                double xSpeed, double ySpeed, double zSpeed, net.minecraft.world.level.block.state.BlockState state) {
            super(level, x, y, z, xSpeed, ySpeed, zSpeed, state);
            // EntityBlockDustFX restores the supplied motion after EntityDiggingFX's
            // randomized constructor. TerrainParticle alone keeps that random motion.
            this.setParticleSpeed(xSpeed, ySpeed, zSpeed);
        }

        @Override
        public void hbm$setPhysics(boolean hasPhysics) {
            this.hasPhysics = hasPhysics;
        }
    }

    private static void burstSimple(ClientLevel level, ParticleOptions particle, double x, double y, double z, int count, double motion) {
        RandomSource random = level.random;
        for (int i = 0; i < count; i++) {
            level.addParticle(particle, x + random.nextGaussian(), y + random.nextGaussian(), z + random.nextGaussian(),
                    random.nextGaussian() * motion, random.nextGaussian() * motion, random.nextGaussian() * motion);
        }
    }

    private static Particle addExSmoke(ClientLevel level, double x, double y, double z, double motionX, double motionY, double motionZ,
            float scale, int lifetime, float red, float green, float blue) {
        Particle particle = createExSmoke(level, x, y, z, motionX, motionY, motionZ, scale, lifetime, red, green, blue);
        if (particle != null) {
            Minecraft.getInstance().particleEngine.add(particle);
            return particle;
        }
        level.addParticle(ModParticleTypes.EX_SMOKE.get(), x, y, z, motionX, motionY, motionZ);
        return null;
    }

    private static Particle createExSmoke(ClientLevel level, double x, double y, double z, double motionX, double motionY, double motionZ,
            float scale, int lifetime, float red, float green, float blue) {
        if (HbmSmokeParticle.exSmokeSprites() == null) {
            return null;
        }
        HbmSmokeParticle particle = new HbmSmokeParticle(level, x, y, z, motionX, motionY, motionZ,
                HbmSmokeParticle.exSmokeSprites(), scale, lifetime, true);
        particle.setColor(red, green, blue);
        return particle;
    }

    private static void addTownAuraWithVelocity(ClientLevel level, double x, double y, double z,
            double motionX, double motionY, double motionZ) {
        float color = 0.5F + level.random.nextFloat() * 0.5F;
        addLegacyAura(level, x, y, z, motionX, motionY, motionZ, 0.8F * color, 0.9F * color, color);
    }

    private static void spawnRadial(ClientLevel level, ParticleOptions particle, double x, double y, double z, int count, double strength) {
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < count; i++) {
            double theta = angle + Math.PI * 2.0D * i / count;
            level.addParticle(particle, x, y, z, Math.cos(theta) * strength, 0.0D, Math.sin(theta) * strength);
        }
    }

    private static void spawnRadialRandom(ClientLevel level, ParticleOptions particle, double x, double y, double z, int count, double strength) {
        // ClientProxy's shockRand rotates the strength vector by its sampled
        // integer angle, then rotates it once per particle. Preserve signed
        // strength and direct FX submission rather than vanilla's 32-block gate.
        Vec3 direction = new Vec3(strength, 0.0D, 0.0D).yRot(level.random.nextInt(360));
        for (int i = 0; i < count; i++) {
            double multiplier = level.random.nextDouble();
            Particle created = Minecraft.getInstance().particleEngine.createParticle(particle, x, y, z,
                    direction.x * multiplier, 0.0D, direction.z * multiplier);
            if (created != null) {
                created.setParticleSpeed(direction.x * multiplier, 0.0D, direction.z * multiplier);
            }
            direction = direction.yRot((float) Math.PI * 2.0F / (float) count);
        }
    }

    private static void spawnRadialDigamma(ClientLevel level, double x, double y, double z, int count) {
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < count; i++) {
            double theta = angle + Math.PI * 2.0D * i / count;
            level.addParticle(ModParticleTypes.DIGAMMA_SMOKE.get(), x, y, z, Math.cos(theta) * 2.0D, 0.0D, Math.sin(theta) * 2.0D);
        }
    }

    private static void spawnRing(ClientLevel level, ParticleOptions particle, double x, double y, double z, int count, double range, int lifetime) {
        for (int i = 0; i < count; i++) {
            double theta = level.random.nextDouble() * Math.PI * 2.0D;
            if (particle instanceof net.minecraft.core.particles.SimpleParticleType simpleParticle && simpleParticle == ModParticleTypes.EX_SMOKE.get()
                    && HbmSmokeParticle.exSmokeSprites() != null) {
                addExSmoke(level, x + Math.cos(theta) * range, y, z + Math.sin(theta) * range,
                        0.0D, 0.0D, 0.0D, 1.0F, lifetime, 0.35F, 0.35F, 0.35F);
            } else {
                Particle created = Minecraft.getInstance().particleEngine.createParticle(particle,
                        x + Math.cos(theta) * range, y, z + Math.sin(theta) * range, 0.0D, 0.0D, 0.0D);
                if (created != null) {
                    created.setLifetime(lifetime);
                }
            }
        }
    }

    private static BlockState nearbyBlockState(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos pos = NEARBY_BLOCK_POS.get().set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        // ExplosionSmallCreator samples only the six neighbours. The client can
        // still have the detonated block at the origin until its update arrives.
        BlockPos.MutableBlockPos neighbor = NEARBY_BLOCK_NEIGHBOR.get();
        for (Direction direction : DIRECTIONS) {
            BlockState state = level.getBlockState(neighbor.setWithOffset(pos, direction));
            if (!state.isAir()) {
                return state;
            }
        }
        return Blocks.AIR.defaultBlockState();
    }

    private static BlockState[] sampleLegacyDebrisStates(ClientLevel level, double x, double y, double z,
            int debrisSize, int debrisRetry, RandomSource random) {
        int size = Mth.clamp(debrisSize, 1, 32);
        BlockState[] states = new BlockState[size * size * size];

        int centerX = Mth.floor(x + 0.5D);
        int centerY = Mth.floor(y + 0.5D);
        int centerZ = Mth.floor(z + 0.5D);
        int middle = size / 2 - 1;
        boolean[] occupied = new boolean[size * size * size];
        BlockPos.MutableBlockPos pos = DEBRIS_BLOCK_POS.get();

        for (int ix = 0; ix < 2; ix++) {
            for (int iy = 0; iy < 2; iy++) {
                for (int iz = 0; iz < 2; iz++) {
                    int localX = middle + ix;
                    int localY = middle + iy;
                    int localZ = middle + iz;
                    BlockState state = level.getBlockState(pos.set(centerX + ix, centerY + iy, centerZ + iz));
                    if (!state.isAir()) {
                        int index = debrisIndex(size, localX, localY, localZ);
                        occupied[index] = true;
                        states[index] = state;
                    }
                }
            }
        }

        for (int layer = 2; layer <= size / 2; layer++) {
            for (int attempt = 0; attempt < debrisRetry; attempt++) {
                int localOffsetX = -layer + random.nextInt(layer * 2 + 1);
                int localOffsetY = -layer + random.nextInt(layer * 2 + 1);
                int localOffsetZ = -layer + random.nextInt(layer * 2 + 1);
                int localX = middle + localOffsetX;
                int localY = middle + localOffsetY;
                int localZ = middle + localOffsetZ;
                if (!debrisInBounds(size, localX, localY, localZ) || !hasLegacyDebrisNeighbor(occupied, size, localX, localY, localZ)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos.set(centerX + localOffsetX, centerY + localOffsetY, centerZ + localOffsetZ));
                if (!state.isAir()) {
                    int index = debrisIndex(size, localX, localY, localZ);
                    occupied[index] = true;
                    states[index] = state;
                }
            }
        }

        return states;
    }

    private static boolean hasLegacyDebrisNeighbor(boolean[] occupied, int size, int x, int y, int z) {
        return isLegacyDebrisOccupied(occupied, size, x + 1, y, z)
                || isLegacyDebrisOccupied(occupied, size, x - 1, y, z)
                || isLegacyDebrisOccupied(occupied, size, x, y + 1, z)
                || isLegacyDebrisOccupied(occupied, size, x, y - 1, z)
                || isLegacyDebrisOccupied(occupied, size, x, y, z + 1)
                || isLegacyDebrisOccupied(occupied, size, x, y, z - 1);
    }

    private static boolean isLegacyDebrisOccupied(boolean[] occupied, int size, int x, int y, int z) {
        return debrisInBounds(size, x, y, z) && occupied[debrisIndex(size, x, y, z)];
    }

    private static boolean debrisInBounds(int size, int x, int y, int z) {
        return x >= 0 && x < size && y >= 0 && y < size && z >= 0 && z < size;
    }

    private static int debrisIndex(int size, int x, int y, int z) {
        return (x * size + y) * size + z;
    }

    private static int getInt(CompoundTag data, String key, int fallback) {
        return data.contains(key) ? data.getInt(key) : fallback;
    }

    private static float getFloat(CompoundTag data, String key, float fallback) {
        return data.contains(key) ? data.getFloat(key) : fallback;
    }

    private HbmParticleEffects() {
    }
}
