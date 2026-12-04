package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import java.util.Map;

/** Source face bounds swept through RenderDoor part transforms and seal.dae TRS intervals.
 * Values round outward to 1/16 block; collision layouts and the 512-block cutoff are independent.
 * Derivation: engineering record for door-seal-system-staged-migration, 2026-11-28 sweep follow-up.
 */
public final class LegacyDoorRenderBounds {
    private static final Map<String, AABB> SWEEPS = Map.ofEntries(
            Map.entry("vault_door", new AABB(-1.5D, -0.5625D, -3.0625D, 0.5D, 5.5625D, 8.0625D)),
            Map.entry("fire_door", new AABB(-0.5625D, 0.0D, -1.5D, 0.5625D, 5.75D, 2.5D)),
            Map.entry("sliding_blast_door", new AABB(-0.5D, 0.0D, -4.6875D, 0.5D, 4.0D, 4.625D)),
            Map.entry("sliding_seal_door", new AABB(0.25D, 0.0D, -0.5D, 0.5D, 2.0D, 1.375D)),
            Map.entry("secure_access_door", new AABB(-0.5D, 0.0D, -2.5D, 0.5D, 8.5D, 2.5D)),
            Map.entry("round_airlock_door", new AABB(-0.5625D, 0.0D, -2.9375D, 0.5625D, 4.0D, 3.9375D)),
            Map.entry("qe_sliding_door", new AABB(0.25D, 0.0D, -1.5D, 0.5D, 2.0625D, 2.5D)),
            Map.entry("qe_containment", new AABB(0.0D, 0.0D, -1.5D, 0.5D, 4.75D, 1.5D)),
            Map.entry("water_door", new AABB(-2.375D, 0.0D, -1.5625D, 3.125D, 3.0D, 3.9375D)),
            Map.entry("silo_hatch", new AABB(-2.5D, -2.8125D, -5.5625D, 2.5D, 4.5625D, 2.5D)),
            Map.entry("silo_hatch_large", new AABB(-3.5D, -4.8125D, -8.5625D, 3.5D, 6.5625D, 3.5D)),
            Map.entry("large_vehicle_door", new AABB(-0.625D, 0.0D, -6.375D, 0.625D, 6.0D, 6.375D)),
            Map.entry("cargo_door", new AABB(-0.3125D, 0.0D, -1.5D, 0.3125D, 3.9375D, 1.5D)),
            Map.entry("transition_seal", new AABB(-1.5D, -0.0625D, -12.5D, 9.1875D, 46.9375D, 13.5D)));

    private LegacyDoorRenderBounds() { }

    public static AABB localSweep(String id) {
        AABB bounds = SWEEPS.get(id);
        if (bounds == null) throw new IllegalArgumentException("No source door sweep: " + id);
        return bounds;
    }

    public static AABB worldSweep(String id, Direction facing, BlockPos core) {
        AABB box = localSweep(id);
        // RenderDoorGeneric's metadata direction is the modern FACING direction.
        AABB rotated = switch (facing) {
            case NORTH -> new AABB(box.minZ, box.minY, -box.maxX, box.maxZ, box.maxY, -box.minX);
            case EAST -> box;
            case SOUTH -> new AABB(-box.maxZ, box.minY, box.minX, -box.minZ, box.maxY, box.maxX);
            case WEST -> new AABB(-box.maxX, box.minY, -box.maxZ, -box.minX, box.maxY, -box.minZ);
            default -> throw new IllegalArgumentException("Door facing must be horizontal");
        };
        return rotated.move(core.getX() + 0.5D, core.getY(), core.getZ() + 0.5D);
    }
}
