package com.hbm.ntm.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import net.minecraft.util.ClassInstanceMultiMap;

/** Native section storage with a lazily maintained non-debris collision view. */
public final class HbmCollisionClassInstanceMultiMap<T> extends ClassInstanceMultiMap<T> {
    private List<T> collisionCandidates;
    private List<T> collisionView;

    public HbmCollisionClassInstanceMultiMap(Class<T> baseClass) {
        super(baseClass);
    }

    @Override
    public boolean add(T value) {
        boolean changed = super.add(value);
        if (changed && collisionCandidates != null && !HbmDebrisCollisionQuery.isNonSolidDebris(value)) {
            collisionCandidates.add(value);
        }
        return changed;
    }

    @Override
    public boolean remove(Object value) {
        boolean changed = super.remove(value);
        if (changed && collisionCandidates != null && !HbmDebrisCollisionQuery.isNonSolidDebris(value)) {
            collisionCandidates.remove(value);
        }
        return changed;
    }

    @Override
    public Iterator<T> iterator() {
        if (!HbmDebrisCollisionQuery.active()) return super.iterator();
        if (collisionCandidates == null) {
            collisionCandidates = new ArrayList<>();
            Iterator<T> all = super.iterator();
            while (all.hasNext()) {
                T value = all.next();
                if (!HbmDebrisCollisionQuery.isNonSolidDebris(value)) collisionCandidates.add(value);
            }
            collisionView = Collections.unmodifiableList(collisionCandidates);
        }
        return collisionView.iterator();
    }
}
