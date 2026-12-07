package com.hbm.ntm.entity.mob;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** Retains EntityCreeper's 1.7.10 death hook separately from its ordinary mob loot. */
public abstract class LegacyCreeperMob extends Creeper {
    private static final ResourceLocation DEATH_LOOT = new ResourceLocation(HbmNtm.MOD_ID,
            "entities/shared/legacy_creeper_death");

    protected LegacyCreeperMob(EntityType<? extends Creeper> type, Level level) {
        super(type, level);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            // Old EntityCreeper#onDeath ran this after super, even with doMobLoot=false.
            // Item selection and the skeleton predicate remain reloadable datapack rules.
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, this)
                    .withParameter(LootContextParams.ORIGIN, position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                    .withOptionalParameter(LootContextParams.KILLER_ENTITY, source.getEntity())
                    .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, source.getDirectEntity())
                    .create(LootContextParamSets.ENTITY);
            HbmItemPoolRegistry.rollTable(level, DEATH_LOOT, params).forEach(this::spawnAtLocation);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        // Ordinary drops come from this entity's table. Modern charged-creeper heads
        // did not exist in 1.7.10; do not invoke Creeper's added custom drop branch.
    }
}
