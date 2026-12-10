package com.hbm.ntm.util;

import com.hbm.ntm.entity.projectile.RBMKDebrisEntity;
import com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;

/** Exact broad-phase filter for the two non-solid reactor debris classes. */
public final class HbmDebrisCollisionQuery {
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    private HbmDebrisCollisionQuery() { }

    static boolean active() {
        return ACTIVE.get();
    }

    static boolean isNonSolidDebris(Object value) {
        return value != null && (value.getClass() == RBMKDebrisEntity.class
                || value.getClass() == ZirnoxDebrisEntity.class);
    }

    /** Called only at EntityGetter#getEntityCollisions' existing getEntities invocation. */
    public static List<Entity> getEntities(EntityGetter getter, Entity mover, AABB bounds,
            Predicate<? super Entity> predicate) {
        if (!isNonSolidDebris(mover)) {
            return getter.getEntities(mover, bounds, predicate);
        }
        boolean previous = ACTIVE.get();
        ACTIVE.set(true);
        try {
            return getter.getEntities(mover, bounds, candidate -> {
                // A mod's canBeCollidedWith may make nested world queries. Those
                // queries must see the complete native entity collection.
                ACTIVE.set(false);
                try {
                    return predicate.test(candidate);
                } finally {
                    ACTIVE.set(true);
                }
            });
        } finally {
            // Only Boolean values are retained. Reuse the slot across debris
            // queries instead of allocating a new ThreadLocal entry each move.
            ACTIVE.set(previous);
        }
    }
}
