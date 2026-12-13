package com.hbm.ntm.block;

import com.hbm.ntm.HbmNtm;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** Geometry and source time axes only. Processing storage and recipes are separate design contracts. */
public enum SemiconductorMachineKind {
    SILICON_CRYSTAL_GROWER("silicon_crystal_grower", 3, 6, 3, 360_000,
            new AABB(-.375001, 0, -.000001, 3.000001, 6.062501, 3.663468)),
    WAFER_SAW("wafer_saw", 4, 3, 3, 360_000,
            new AABB(0, 0, -.000001, 4, 2.937501, 3)),
    WAFER_DICER("wafer_dicer", 3, 3, 3, 90_000,
            new AABB(0, 0, -.000001, 3, 2.8125, 3)),
    ULTRAPURE_WATER_MACHINE("ultrapure_water_machine", 5, 3, 3, 0,
            new AABB(0, 0, 0, 5, 2.8125, 3));

    private final String id;
    private final int width;
    private final int height;
    private final int depth;
    private final int cycleMillis;
    private final ResourceLocation scene;
    private final AABB localRenderBounds;

    SemiconductorMachineKind(String id, int width, int height, int depth, int cycleMillis, AABB bounds) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.cycleMillis = cycleMillis;
        this.scene = new ResourceLocation(HbmNtm.MOD_ID, "models/machines/" + id + ".scene.json");
        this.localRenderBounds = bounds;
    }

    public String id() { return id; }
    public int width() { return width; }
    public int height() { return height; }
    public int depth() { return depth; }
    public int cycleMillis() { return cycleMillis; }
    public ResourceLocation scene() { return scene; }

    public int inventorySize() {
        return switch (this) {
            case SILICON_CRYSTAL_GROWER -> 6;
            case ULTRAPURE_WATER_MACHINE -> 2;
            default -> 11;
        };
    }

    public int batterySlot() { return inventorySize() - 1; }
    public boolean hasMenu() { return true; }

    /** Source geometry, corrected where WS/WD custom properties copied an incorrect west-port label. */
    public List<Port> ports() {
        if (this == ULTRAPURE_WATER_MACHINE) return List.of(
                new Port(new BlockPos(0, 0, 0), Direction.WEST), new Port(new BlockPos(0, 0, 1), Direction.WEST),
                new Port(new BlockPos(0, 0, 2), Direction.WEST), new Port(new BlockPos(4, 0, 0), Direction.EAST),
                new Port(new BlockPos(4, 0, 1), Direction.EAST), new Port(new BlockPos(4, 0, 2), Direction.EAST));
        return List.of(new Port(new BlockPos(0, 0, 1), Direction.WEST),
                new Port(new BlockPos(width - 1, 0, 1), Direction.EAST),
                new Port(new BlockPos(1, 0, 0), Direction.NORTH),
                new Port(new BlockPos(this == WAFER_SAW ? 2 : 1, 0, 2), Direction.SOUTH));
    }

    public record Port(BlockPos cell, Direction outward) { }

    /** Rotate continuous geometry around (.5,.5), matching the integer cell rotation and renderer. */
    public AABB renderBounds(Direction facing) {
        AABB b = localRenderBounds;
        return switch (facing) {
            case EAST -> new AABB(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX);
            case SOUTH -> new AABB(1 - b.maxX, b.minY, 1 - b.maxZ, 1 - b.minX, b.maxY, 1 - b.minZ);
            case WEST -> new AABB(b.minZ, b.minY, 1 - b.maxX, b.maxZ, b.maxY, 1 - b.minX);
            default -> b;
        };
    }
}
