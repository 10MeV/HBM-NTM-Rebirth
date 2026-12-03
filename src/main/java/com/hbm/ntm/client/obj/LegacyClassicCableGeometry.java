package com.hbm.ntm.client.obj;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Exact RenderCableClassic world face order/UVs, emitted through the shared atlas renderer. */
public final class LegacyClassicCableGeometry {
    private LegacyClassicCableGeometry() { }

    public static void render(int mask, boolean inventory, TextureAtlasSprite sprite, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        if (inventory) {
            renderInventory(sprite, pose, buffer, light, overlay);
            return;
        }
        boolean pX = (mask & 32) != 0, nX = (mask & 16) != 0;
        boolean pY = (mask & 8) != 0, nY = (mask & 4) != 0;
        boolean pZ = (mask & 2) != 0, nZ = (mask & 1) != 0;
        double x = 0, y = 0, z = 0;
        var emitter = new FaceEmitter(sprite, pose, buffer, light, overlay, inventory);
        double uv_cL = 0;
        double uv_cR = 5;
        double uv_cT = 0;
        double uv_cB = 5;

        double uv_sL = 5;
        double uv_sR = 10;
        double uv_sT = 0;
        double uv_sB = 5;

        double pos_nil = 0D;
        double pos_one = 1D;
        double pos_min = 0.34375D;
        double pos_max = 0.65625D;

        float topColor = 1.0F;
        float brightColor = 0.8F;
        float darkColor = 0.6F;
        float bottomColor = 0.5F;

        //this is a lot less tedious than it looks when you draw a 3D cube to take the vertex positions from
        if(!pY) {
            emitter.setColorOpaque_F(topColor, topColor, topColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_cR, uv_cT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_cL, uv_cT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_cL, uv_cB);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_cR, uv_cB);
        } else {
            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_one, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_one, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_one, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_one, z + pos_max, uv_sR, uv_sT);

            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_one, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_one, z + pos_max, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_one, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_one, z + pos_min, uv_sR, uv_sT);
        }

        if(!nY) {
            emitter.setColorOpaque_F(bottomColor, bottomColor, bottomColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_cL, uv_cT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_cR, uv_cT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_cR, uv_cB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_cL, uv_cB);
        } else {
            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_nil, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_nil, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_nil, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_nil, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_nil, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_nil, z + pos_max, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_nil, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_nil, z + pos_max, uv_sR, uv_sT);
        }

        if(!pX) {
            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_cR, uv_cT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_cL, uv_cT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_cL, uv_cB);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_cR, uv_cB);
        } else {
            emitter.setColorOpaque_F(topColor, topColor, topColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_max, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_max, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_max, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_min, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(bottomColor, bottomColor, bottomColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_min, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_min, z + pos_max, uv_sR, uv_sT);

            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_min, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_one, y + pos_max, z + pos_max, uv_sR, uv_sT);
        }

        if(!nX) {
            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_cR, uv_cT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_cL, uv_cT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_cL, uv_cB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_cR, uv_cB);
        } else {
            emitter.setColorOpaque_F(topColor, topColor, topColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_max, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_max, z + pos_max, uv_sR, uv_sT);

            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_min, z + pos_min, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_max, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(bottomColor, bottomColor, bottomColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_min, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_min, z + pos_min, uv_sR, uv_sT);

            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_max, z + pos_max, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_nil, y + pos_min, z + pos_max, uv_sR, uv_sT);
        }

        if(!pZ) {
            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_cR, uv_cT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_cL, uv_cT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_cL, uv_cB);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_cR, uv_cB);
        } else {
            emitter.setColorOpaque_F(topColor, topColor, topColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_one, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_one, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_one, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_one, uv_sR, uv_sT);

            emitter.setColorOpaque_F(bottomColor, bottomColor, bottomColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_one, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_one, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_max, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_max, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_one, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_one, uv_sR, uv_sT);
        }

        if(!nZ) {
            emitter.setColorOpaque_F(brightColor, brightColor, brightColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_cR, uv_cT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_cL, uv_cT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_cL, uv_cB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_cR, uv_cB);
        } else {
            emitter.setColorOpaque_F(topColor, topColor, topColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_nil, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_nil, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_max, z + pos_nil, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_nil, uv_sR, uv_sT);

            emitter.setColorOpaque_F(bottomColor, bottomColor, bottomColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_min, y + pos_min, z + pos_nil, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_nil, uv_sR, uv_sT);

            emitter.setColorOpaque_F(darkColor, darkColor, darkColor);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_min, uv_sL, uv_sT);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_min, uv_sL, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_min, z + pos_nil, uv_sR, uv_sB);
            emitter.addVertexWithUV(x + pos_max, y + pos_max, z + pos_nil, uv_sR, uv_sT);
        }


    }

    private static void renderInventory(TextureAtlasSprite sprite, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        var emitter = new FaceEmitter(sprite, pose, buffer, light, overlay, true);
        double uv_cL = 0;
        double uv_cR = 5;
        double uv_cT = 0;
        double uv_cB = 5;

        double uv_sL = 5;
        double uv_sR = 10;
        double uv_sT = 0;
        double uv_sB = 5;

        double pos_nil = 0D;
        double pos_one = 1D;
        double pos_min = 0.34375D;
        double pos_max = 0.65625D;

        emitter.setColorOpaque_F(1F, 1F, 1F);
        emitter.addVertexWithUV(pos_max, pos_max, pos_min, uv_cR, uv_cT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_min, uv_cL, uv_cT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_max, uv_cL, uv_cB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_max, uv_cR, uv_cB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_max, pos_max, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_max, pos_min, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_max, pos_min, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_max, pos_max, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_max, pos_one, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_one, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_nil, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_max, pos_nil, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_min, uv_cL, uv_cT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_min, uv_cR, uv_cT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_max, uv_cR, uv_cB);
        emitter.addVertexWithUV(pos_min, pos_min, pos_max, uv_cL, uv_cB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_min, pos_min, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_min, pos_max, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_min, pos_max, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_min, pos_min, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_one, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_min, pos_one, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_min, pos_nil, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_nil, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_one, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_one, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_nil, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_nil, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_one, pos_max, pos_min, uv_cR, uv_cT);
        emitter.addVertexWithUV(pos_one, pos_max, pos_max, uv_cL, uv_cT);
        emitter.addVertexWithUV(pos_one, pos_min, pos_max, uv_cL, uv_cB);
        emitter.addVertexWithUV(pos_one, pos_min, pos_min, uv_cR, uv_cB);
        emitter.addVertexWithUV(pos_min, pos_max, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_min, pos_one, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_max, pos_one, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_max, pos_nil, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_min, pos_min, pos_nil, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_nil, pos_max, pos_max, uv_cR, uv_cT);
        emitter.addVertexWithUV(pos_nil, pos_max, pos_min, uv_cL, uv_cT);
        emitter.addVertexWithUV(pos_nil, pos_min, pos_min, uv_cL, uv_cB);
        emitter.addVertexWithUV(pos_nil, pos_min, pos_max, uv_cR, uv_cB);
        emitter.addVertexWithUV(pos_max, pos_max, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_min, pos_max, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_max, pos_max, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_max, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_max, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_max, pos_max, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_min, pos_max, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_one, uv_cR, uv_cT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_one, uv_cL, uv_cT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_one, uv_cL, uv_cB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_one, uv_cR, uv_cB);
        emitter.addVertexWithUV(pos_max, pos_min, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_max, pos_min, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_one, pos_min, pos_min, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_min, uv_sL, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_min, pos_min, uv_sL, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_min, pos_min, uv_sR, uv_sB);
        emitter.addVertexWithUV(pos_nil, pos_max, pos_min, uv_sR, uv_sT);
        emitter.addVertexWithUV(pos_min, pos_max, pos_nil, uv_cR, uv_cT);
        emitter.addVertexWithUV(pos_max, pos_max, pos_nil, uv_cL, uv_cT);
        emitter.addVertexWithUV(pos_max, pos_min, pos_nil, uv_cL, uv_cB);
        emitter.addVertexWithUV(pos_min, pos_min, pos_nil, uv_cR, uv_cB);


    }

    private static final class FaceEmitter {
        private final TextureAtlasSprite sprite;
        private final PoseStack pose;
        private final MultiBufferSource buffer;
        private final int light, overlay;
        private final boolean inventory;
        private final double[] vertices = new double[20];
        private int index, color = 0xFFFFFF;

        private FaceEmitter(TextureAtlasSprite sprite, PoseStack pose, MultiBufferSource buffer,
                int light, int overlay, boolean inventory) {
            this.sprite = sprite; this.pose = pose; this.buffer = buffer;
            this.light = light; this.overlay = overlay; this.inventory = inventory;
        }

        void setColorOpaque_F(float r, float g, float b) {
            color = inventory ? 0xFFFFFF : Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
        }

        void addVertexWithUV(double x, double y, double z, double u, double v) {
            vertices[index++] = x; vertices[index++] = y; vertices[index++] = z;
            vertices[index++] = u; vertices[index++] = v;
            if (index != 20) return;
            double ax = vertices[5] - vertices[0], ay = vertices[6] - vertices[1], az = vertices[7] - vertices[2];
            double bx = vertices[10] - vertices[0], by = vertices[11] - vertices[1], bz = vertices[12] - vertices[2];
            double nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
            double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
            LegacyTexturedQuadRenderer.spritePixelQuadDirect(sprite, pose, buffer, light, overlay,
                    LegacyTexturedRenderMode.CUTOUT_CULL, (float) (nx / length), (float) (ny / length), (float) (nz / length),
                    vertices[0], vertices[1], vertices[2], vertices[3], vertices[4],
                    vertices[5], vertices[6], vertices[7], vertices[8], vertices[9],
                    vertices[10], vertices[11], vertices[12], vertices[13], vertices[14],
                    vertices[15], vertices[16], vertices[17], vertices[18], vertices[19], color, 255);
            index = 0;
        }
    }
}
