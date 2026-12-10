package com.hbm.ntm.neutron;

public final class RBMKDebrisPlanner {
    public static final double GRAVITY = 0.04D;
    public static final double GROUND_HORIZONTAL_DAMPING = 0.85D;
    public static final double GROUND_VERTICAL_BOUNCE = -0.5D;
    public static final float AIR_ROTATION_STEP = 10.0F;
    public static final double RADIATION_RADIUS = 2.5D;
    public static final int RADIATION_DURATION_TICKS = 60 * 20;
    public static final int DESPAWN_ENTITY_ID_STAGGER = 50;

    // These records describe immutable type properties, not per-entity state.
    private static final java.util.List<DebrisTypeSelection<RBMKDebrisType>> RBMK_TYPES =
            java.util.Arrays.stream(RBMKDebrisType.values())
                    .map(type -> new DebrisTypeSelection<>(type, type.ordinal())).toList();
    private static final java.util.List<DebrisTypeSelection<ZirnoxDebrisType>> ZIRNOX_TYPES =
            java.util.Arrays.stream(ZirnoxDebrisType.values())
                    .map(type -> new DebrisTypeSelection<>(type, type.ordinal())).toList();
    private static final java.util.List<RBMKDebrisPlan> RBMK_PLANS =
            RBMK_TYPES.stream().map(type -> createRbmkPlan(type.type())).toList();
    private static final java.util.List<ZirnoxDebrisPlan> ZIRNOX_PLANS =
            ZIRNOX_TYPES.stream().map(type -> createZirnoxPlan(type.type())).toList();

    private RBMKDebrisPlanner() {
    }

    public static RBMKDebrisPlan rbmk(RBMKDebrisType type) {
        RBMKDebrisType safeType = type == null ? RBMKDebrisType.BLANK : type;
        return RBMK_PLANS.get(safeType.ordinal());
    }

    private static RBMKDebrisPlan createRbmkPlan(RBMKDebrisType type) {
        return switch (type) {
            case BLANK -> new RBMKDebrisPlan(0.5F, 0.5F, 3 * 60 * 20, "debris_metal", null, false);
            case ELEMENT -> new RBMKDebrisPlan(1.0F, 1.0F, 3 * 60 * 20, "debris_metal", null, false);
            case FUEL -> new RBMKDebrisPlan(0.25F, 0.25F, 10 * 60 * 20, "debris_fuel", 9, false);
            case ROD -> new RBMKDebrisPlan(0.75F, 0.5F, 60 * 20, "debris_metal", null, false);
            case GRAPHITE -> new RBMKDebrisPlan(0.25F, 0.25F, 15 * 60 * 20, "debris_graphite", 4, false);
            case LID -> new RBMKDebrisPlan(1.0F, 0.5F, 30 * 20, "rbmk_lid", null, true);
        };
    }

    public static ZirnoxDebrisPlan zirnox(ZirnoxDebrisType type) {
        ZirnoxDebrisType safeType = type == null ? ZirnoxDebrisType.BLANK : type;
        return ZIRNOX_PLANS.get(safeType.ordinal());
    }

    private static ZirnoxDebrisPlan createZirnoxPlan(ZirnoxDebrisType type) {
        return switch (type) {
            case BLANK -> new ZirnoxDebrisPlan(0.5F, 0.5F, 3 * 60 * 20, "debris_metal", null, false);
            case ELEMENT -> new ZirnoxDebrisPlan(0.75F, 0.5F, 10 * 60 * 20, "debris_element", 7, false);
            case SHRAPNEL -> new ZirnoxDebrisPlan(0.5F, 0.5F, 15 * 60 * 20, "debris_shrapnel", null, false);
            case GRAPHITE -> new ZirnoxDebrisPlan(0.25F, 0.25F, 15 * 60 * 20, "debris_graphite", 4, false);
            case CONCRETE -> new ZirnoxDebrisPlan(0.75F, 0.5F, 60 * 20, "debris_concrete", null, true);
            case EXCHANGER -> new ZirnoxDebrisPlan(1.0F, 0.5F, 60 * 20, "debris_exchanger", null, true);
        };
    }

    public static MotionPlan tickMotion(double motionX, double motionY, double motionZ, float rotation, float lastRotation,
            boolean onGround) {
        double nextMotionY = motionY - GRAVITY;
        double nextMotionX = motionX;
        double nextMotionZ = motionZ;
        float nextRotation = rotation;
        float nextLastRotation = rotation;

        if (onGround) {
            nextMotionX *= GROUND_HORIZONTAL_DAMPING;
            nextMotionZ *= GROUND_HORIZONTAL_DAMPING;
            nextMotionY *= GROUND_VERTICAL_BOUNCE;
        } else {
            nextRotation += AIR_ROTATION_STEP;
            if (nextRotation >= 360.0F) {
                nextRotation -= 360.0F;
                nextLastRotation -= 360.0F;
            }
        }

        return new MotionPlan(nextMotionX, nextMotionY, nextMotionZ, nextRotation, nextLastRotation);
    }

    public static boolean shouldDespawn(int ticksExisted, int entityId, int lifetime, boolean permanentScrap) {
        return !permanentScrap && ticksExisted > lifetime + Math.floorMod(entityId, DESPAWN_ENTITY_ID_STAGGER);
    }

    public static boolean shouldTraceBlockBreak(boolean destructiveType, double motionY) {
        return destructiveType && motionY > 0.0D;
    }

    public static DebrisTypeSelection<RBMKDebrisType> rbmkTypeFromLegacyOrdinal(int ordinal) {
        int index = (int) (Math.abs((long) ordinal) % RBMK_TYPES.size());
        return RBMK_TYPES.get(index);
    }

    public static DebrisTypeSelection<ZirnoxDebrisType> zirnoxTypeFromLegacyOrdinal(int ordinal) {
        int index = (int) (Math.abs((long) ordinal) % ZIRNOX_TYPES.size());
        return ZIRNOX_TYPES.get(index);
    }

    public enum RBMKDebrisType {
        BLANK,
        ELEMENT,
        FUEL,
        ROD,
        GRAPHITE,
        LID
    }

    public enum ZirnoxDebrisType {
        BLANK,
        ELEMENT,
        SHRAPNEL,
        GRAPHITE,
        CONCRETE,
        EXCHANGER
    }

    public record RBMKDebrisPlan(
            float width,
            float height,
            int lifetimeTicks,
            String pickupItemId,
            Integer radiationAmplifier,
            boolean breaksBlocksOnUpwardHit) {
    }

    public record ZirnoxDebrisPlan(
            float width,
            float height,
            int lifetimeTicks,
            String pickupItemId,
            Integer radiationAmplifier,
            boolean breaksBlocksOnUpwardHit) {
    }

    public record MotionPlan(
            double motionX,
            double motionY,
            double motionZ,
            float rotation,
            float lastRotation) {
    }

    public record DebrisTypeSelection<T extends Enum<T>>(T type, int legacyIndex) {
    }
}
