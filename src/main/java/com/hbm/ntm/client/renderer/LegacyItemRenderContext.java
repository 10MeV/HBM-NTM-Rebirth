package com.hbm.ntm.client.renderer;

import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

/**
 * Carries the active BEWLR display context into the shared OBJ backend.
 *
 * <p>The OBJ backend is also used by block-entity renderers and therefore
 * cannot infer an item display context from its own arguments. Keep this
 * scope thread-local and nestable because item rendering can be re-entrant.
 */
public final class LegacyItemRenderContext {
    private static final ThreadLocal<ItemDisplayContext> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<HumanoidArm> MAIN_ARM = new ThreadLocal<>();
    private static final ThreadLocal<LivingEntity> HOLDER = new ThreadLocal<>();

    /** Entity ownership is absent from BEWLR's signature; held-item callers supply this narrow scope. */
    public static MainArmScope withMainArm(HumanoidArm mainArm) {
        return withMainArm(mainArm, null);
    }

    static MainArmScope withHolder(LivingEntity holder) {
        return withMainArm(holder.getMainArm(), holder);
    }

    static LivingEntity holder() {
        return HOLDER.get();
    }

    private static MainArmScope withMainArm(HumanoidArm mainArm, LivingEntity holder) {
        HumanoidArm previous = MAIN_ARM.get();
        LivingEntity previousHolder = HOLDER.get();
        MAIN_ARM.set(mainArm);
        HOLDER.set(holder);
        return new MainArmScope(previous, previousHolder);
    }

    public static boolean mirroredMainArm() {
        return MAIN_ARM.get() == HumanoidArm.LEFT;
    }

    /** Map physical display hand back into the legacy right-main-arm model/config convention. */
    public static boolean sourceLeftHand(boolean physicalLeftHand) {
        return physicalLeftHand ^ mirroredMainArm();
    }

    public static final class MainArmScope implements AutoCloseable {
        private final HumanoidArm previous;
        private final LivingEntity previousHolder;

        private MainArmScope(HumanoidArm previous, LivingEntity previousHolder) {
            this.previous = previous;
            this.previousHolder = previousHolder;
        }

        @Override
        public void close() {
            if (previous == null) MAIN_ARM.remove();
            else MAIN_ARM.set(previous);
            if (previousHolder == null) HOLDER.remove();
            else HOLDER.set(previousHolder);
        }
    }

    static ItemDisplayContext enter(ItemDisplayContext displayContext) {
        ItemDisplayContext previous = CURRENT.get();
        CURRENT.set(displayContext);
        return previous;
    }

    public static boolean isGui() {
        return CURRENT.get() == ItemDisplayContext.GUI;
    }

    /**
     * Returns whether the shared OBJ backend is currently being called from a BEWLR.
     *
     * <p>Every item display context is rendered into a caller-owned buffer lifecycle. This is
     * broader than {@link #isGui()}: dropped items, item frames and both hand views can also be
     * submitted outside the block-entity backend's queued-flush window.</p>
     */
    public static boolean isActive() {
        return CURRENT.get() != null;
    }

    static void restore(ItemDisplayContext previous) {
        if (previous == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(previous);
        }
    }

    private LegacyItemRenderContext() {
    }
}
