package com.hbm.ntm.registry;

import com.hbm.ntm.HbmNtm;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModParticleTypes {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, HbmNtm.MOD_ID);

    public static final RegistryObject<SimpleParticleType> DYSON_GLOW = PARTICLE_TYPES.register("dyson_glow", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> RADIATION_FOG =
            PARTICLE_TYPES.register("radiation_fog", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> TOWN_AURA =
            PARTICLE_TYPES.register("town_aura", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> GAS_CLOUD =
            PARTICLE_TYPES.register("gas_cloud", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> DECON_AURA =
            PARTICLE_TYPES.register("decon_aura", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> SCHRAB_FOG =
            PARTICLE_TYPES.register("schrab_fog", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> ROCKET_FLAME =
            PARTICLE_TYPES.register("rocket_flame", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> GAS_FLAME =
            PARTICLE_TYPES.register("gas_flame", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> CONTRAIL =
            PARTICLE_TYPES.register("contrail", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> SMOKE_PLUME =
            PARTICLE_TYPES.register("smoke_plume", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> LAUNCH_SMOKE =
            PARTICLE_TYPES.register("launch_smoke", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> EX_SMOKE =
            PARTICLE_TYPES.register("ex_smoke", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> DIGAMMA_SMOKE =
            PARTICLE_TYPES.register("digamma_smoke", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FOAM =
            PARTICLE_TYPES.register("foam", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FLAMETHROWER =
            PARTICLE_TYPES.register("flamethrower", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FLAMETHROWER_BALEFIRE =
            PARTICLE_TYPES.register("flamethrower_balefire", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FLAMETHROWER_DIGAMMA =
            PARTICLE_TYPES.register("flamethrower_digamma", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FLAMETHROWER_OXY =
            PARTICLE_TYPES.register("flamethrower_oxy", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FLAMETHROWER_BLACK =
            PARTICLE_TYPES.register("flamethrower_black", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> BLACK_POWDER_SPARK =
            PARTICLE_TYPES.register("black_powder_spark", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> LARGE_EXPLODE =
            PARTICLE_TYPES.register("large_explode", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> EXPLOSION_SMALL =
            PARTICLE_TYPES.register("explosion_small", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> BLACK_POWDER_SMOKE =
            PARTICLE_TYPES.register("black_powder_smoke", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> ASHES =
            PARTICLE_TYPES.register("ashes", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> MUKE_WAVE =
            PARTICLE_TYPES.register("muke_wave", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> DEAD_LEAF =
            PARTICLE_TYPES.register("dead_leaf", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> GIBLET_MEAT =
            PARTICLE_TYPES.register("giblet_meat", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> GIBLET_SLIME =
            PARTICLE_TYPES.register("giblet_slime", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> GIBLET_METAL =
            PARTICLE_TYPES.register("giblet_metal", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> HADRON =
            PARTICLE_TYPES.register("hadron", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> RBMK_FLAME =
            PARTICLE_TYPES.register("rbmk_flame", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> RBMK_STEAM =
            PARTICLE_TYPES.register("rbmk_steam", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> RBMK_MUSH =
            PARTICLE_TYPES.register("rbmk_mush", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> COOLING_TOWER =
            PARTICLE_TYPES.register("cooling_tower", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> SPLASH =
            PARTICLE_TYPES.register("splash", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> FLUID_FILL =
            PARTICLE_TYPES.register("fluid_fill", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> NETWORK_POWER =
            PARTICLE_TYPES.register("network_power", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> NETWORK_FLUID =
            PARTICLE_TYPES.register("network_fluid", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> PLASMA_BLAST =
            PARTICLE_TYPES.register("plasma_blast", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> HAZE =
            PARTICLE_TYPES.register("haze", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> CHAOS_CLOUD_ORANGE =
            PARTICLE_TYPES.register("chaos_cloud_orange", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> CHAOS_CLOUD_GREEN =
            PARTICLE_TYPES.register("chaos_cloud_green", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> CHAOS_CLOUD_PINK =
            PARTICLE_TYPES.register("chaos_cloud_pink", () -> new SimpleParticleType(false));

    private ModParticleTypes() {
    }
}
