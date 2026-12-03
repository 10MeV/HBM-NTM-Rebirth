package com.hbm.ntm.client.model;

import com.hbm.ntm.client.obj.LegacyIsbrhBlockPlans;
import com.hbm.ntm.client.obj.LegacyAtlasCuboidRenderer;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.obj.LegacyIsbrhBlockPlans.UvRotationPlan;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraftforge.client.model.IQuadTransformer;

/** Carries RenderBoxDuct's shared UV plan onto chunk-baked cuboids. */
public final class LegacyBoxDuctFaceBaker {
    private LegacyBoxDuctFaceBaker() {
    }

    public static Plan rotations(int metadata, int mask, boolean power) {
        if (mask < 0) {
            return new Plan((power ? LegacyIsbrhBlockPlans.powerBoxDuctInventoryPlan(metadata)
                    : LegacyIsbrhBlockPlans.fluidBoxDuctInventoryPlan(metadata, metadata % 3))
                    .inventoryCuboids().get(0).uvRotations(), true);
        }
        var plan = power
                ? LegacyIsbrhBlockPlans.powerBoxDuctWorldPlan(metadata,
                        (mask & 32) != 0, (mask & 16) != 0, (mask & 8) != 0,
                        (mask & 4) != 0, (mask & 2) != 0, (mask & 1) != 0)
                : LegacyIsbrhBlockPlans.fluidBoxDuctWorldPlan(metadata, false, 0xFFFFFF,
                        (mask & 32) != 0, (mask & 16) != 0, (mask & 8) != 0,
                        (mask & 4) != 0, (mask & 2) != 0, (mask & 1) != 0);
        // Legacy RenderBlocks retains the core's UV rotation while drawing all arms.
        return new Plan(plan.worldCuboids().get(0).uvRotations(), false);
    }

    static BakedQuad apply(BakedQuad source, Direction face, TextureAtlasSprite sprite, Plan plan) {
        int[] vertices = source.getVertices().clone();
        float[] min = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY};
        float[] max = {Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        for (int vertex = 0; vertex < 4; vertex++) {
            for (int axis = 0; axis < 3; axis++) {
                float value = Float.intBitsToFloat(vertices[vertex * IQuadTransformer.STRIDE
                        + IQuadTransformer.POSITION + axis]) * 16;
                min[axis] = Math.min(min[axis], value);
                max[axis] = Math.max(max[axis], value);
            }
        }
        PixelBounds bounds = new PixelBounds(min[0] + max[0], min[1] + max[1], min[2] + max[2]);
        for (int vertex = 0; vertex < 4; vertex++) {
            int offset = vertex * IQuadTransformer.STRIDE;
            float x = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION]) * 16.0F;
            float y = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 1]) * 16.0F;
            float z = Float.intBitsToFloat(vertices[offset + IQuadTransformer.POSITION + 2]) * 16.0F;
            PixelUv uv = pixelUv(face, x, y, z, plan, bounds);
            vertices[offset + IQuadTransformer.UV0] = Float.floatToRawIntBits(sprite.getU(uv.u()));
            vertices[offset + IQuadTransformer.UV0 + 1] = Float.floatToRawIntBits(sprite.getV(uv.v()));
        }
        return new BakedQuad(vertices, source.getTintIndex(), face, sprite, source.isShade(),
                source.hasAmbientOcclusion());
    }

    private static int faceRotation(Direction face, UvRotationPlan rotation) {
        return switch (face) {
            case UP -> rotation.top();
            case DOWN -> rotation.bottom();
            // Old RenderBlocks field names refer to the other horizontal axis.
            case NORTH -> rotation.east();
            case SOUTH -> rotation.west();
            case WEST -> rotation.north();
            case EAST -> rotation.south();
        };
    }

    private static PixelUv pixelUv(Direction face, float x, float y, float z, Plan plan, PixelBounds bounds) {
        int rotation = faceRotation(face, plan.rotations());
        if (face == Direction.UP || face == Direction.DOWN) {
            boolean clockwise = face == Direction.UP ? rotation == 1 : rotation == 2;
            return switch (rotation) {
                case 1, 2 -> clockwise ? new PixelUv(z, 16 - x) : new PixelUv(16 - z, x);
                case 3 -> new PixelUv(16 - x, 16 - z);
                default -> new PixelUv(x, z);
            };
        }
        boolean reversed = face == Direction.NORTH || face == Direction.EAST;
        float axis = face == Direction.NORTH || face == Direction.SOUTH ? x : z;
        float axisSum = face == Direction.NORTH || face == Direction.SOUTH ? bounds.sumX() : bounds.sumZ();
        // RenderBlocks swaps cropped bounds as well as UV axes. RenderBlocksNT fixes
        // the unrotated NORTH/EAST faces only; inventory uses vanilla RenderBlocks.
        return switch (rotation) {
            case 1 -> reversed ? new PixelUv(y + 16 - bounds.sumY(), axis)
                    : new PixelUv(bounds.sumY() - y, 16 - axis);
            case 2 -> reversed ? new PixelUv(bounds.sumY() - y, 16 - axis)
                    : new PixelUv(y + 16 - bounds.sumY(), axis);
            case 3 -> new PixelUv(reversed ? axis + 16 - axisSum : 16 - axis, y);
            default -> new PixelUv(reversed ? (plan.inventory() ? axisSum : 16) - axis : axis, 16 - y);
        };
    }

    /** Submit the same UV contract through the existing optimized sprite-quad library. */
    public static void renderCuboid(TextureAtlasSprite top, TextureAtlasSprite bottom,
            TextureAtlasSprite north, TextureAtlasSprite south, TextureAtlasSprite east, TextureAtlasSprite west,
            LegacyTexturedQuadRenderer.SpriteQuadBatch batch,
            int packedLight, int packedOverlay, int color, int alpha, Plan plan,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        var bounds = new LegacyAtlasCuboidRenderer.CuboidBounds(
                minX, minY, minZ, maxX, maxY, maxZ);
        PixelBounds pixelBounds = new PixelBounds((float) (minX + maxX) * 16,
                (float) (minY + maxY) * 16, (float) (minZ + maxZ) * 16);
        for (var face : LegacyAtlasCuboidRenderer.croppedCuboidPlan(bounds).faces()) {
            TextureAtlasSprite sprite = switch (face.direction()) {
                case UP -> top;
                case DOWN -> bottom;
                case NORTH -> north;
                case SOUTH -> south;
                case EAST -> east;
                case WEST -> west;
            };
            var a = face.vertices().get(0);
            var b = face.vertices().get(1);
            var c = face.vertices().get(2);
            var d = face.vertices().get(3);
            PixelUv ua = pixelUv(face.direction(), (float) a.x() * 16, (float) a.y() * 16, (float) a.z() * 16, plan, pixelBounds);
            PixelUv ub = pixelUv(face.direction(), (float) b.x() * 16, (float) b.y() * 16, (float) b.z() * 16, plan, pixelBounds);
            PixelUv uc = pixelUv(face.direction(), (float) c.x() * 16, (float) c.y() * 16, (float) c.z() * 16, plan, pixelBounds);
            PixelUv ud = pixelUv(face.direction(), (float) d.x() * 16, (float) d.y() * 16, (float) d.z() * 16, plan, pixelBounds);
            LegacyTexturedQuadRenderer.spritePixelQuadDirect(sprite, batch,
                    packedLight, packedOverlay, face.normalX(), face.normalY(), face.normalZ(),
                    a.x(), a.y(), a.z(), ua.u(), ua.v(),
                    b.x(), b.y(), b.z(), ub.u(), ub.v(),
                    c.x(), c.y(), c.z(), uc.u(), uc.v(),
                    d.x(), d.y(), d.z(), ud.u(), ud.v(), color, alpha);
        }
    }

    public static void renderCuboid(TextureAtlasSprite sprite, LegacyTexturedQuadRenderer.SpriteQuadBatch batch,
            int packedLight, int packedOverlay, int color, int alpha, Plan plan,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        renderCuboid(sprite, sprite, sprite, sprite, sprite, sprite, batch, packedLight, packedOverlay,
                color, alpha, plan, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public record Plan(UvRotationPlan rotations, boolean inventory) {
    }

    private record PixelBounds(float sumX, float sumY, float sumZ) {
    }

    private record PixelUv(float u, float v) {
    }

}
