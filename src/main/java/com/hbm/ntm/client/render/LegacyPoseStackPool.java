package com.hbm.ntm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;

import java.util.ArrayDeque;

/** Scratch stacks for synchronous consumers that copy all submitted matrix data. */
public final class LegacyPoseStackPool {
    private static final int MAX_RETAINED_STACKS = 32;
    private static final ThreadLocal<ArrayDeque<PoseStack>> AVAILABLE =
            ThreadLocal.withInitial(ArrayDeque::new);

    private LegacyPoseStackPool() {
    }

    /** Must be released in finally; the returned stack must not escape the synchronous draw. */
    public static PoseStack acquire(PoseStack source) {
        PoseStack stack = AVAILABLE.get().pollFirst();
        if (stack == null) {
            stack = new PoseStack();
        }
        stack.last().pose().set(source.last().pose());
        stack.last().normal().set(source.last().normal());
        return stack;
    }

    public static void release(PoseStack stack) {
        // A consumer that left pushes unbalanced must not contaminate a later draw.
        if (!stack.clear()) {
            return;
        }
        ArrayDeque<PoseStack> available = AVAILABLE.get();
        if (available.size() < MAX_RETAINED_STACKS) {
            available.addFirst(stack);
        }
    }
}
