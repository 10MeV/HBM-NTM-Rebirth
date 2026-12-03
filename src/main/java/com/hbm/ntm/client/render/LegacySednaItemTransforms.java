package com.hbm.ntm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;

/** Exact setupThirdPerson/setupThirdPersonAkimbo/setupEntity from GunFactoryClient's 1.7.10 renderers. */
public final class LegacySednaItemTransforms {
    private static final Map<String, Display> DISPLAYS = Map.ofEntries(
            // ItemRenderAberrator
            Map.entry("gun_aberrator", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, -1.0F, 4.0F).scale(1.5F, 1.5F, 1.5F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderEOTT
            Map.entry("gun_aberrator_eott", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, -1.0F, 4.0F).scale(1.5F, 1.5F, 1.5F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F).translate(0.0F, -1.0F, 4.0F).scale(1.5F, 1.5F, 1.5F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderAm180
            Map.entry("gun_am180", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.0F, 1.0F, 1.0F).translate(0.0F, -0.5F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderAmat
            Map.entry("gun_amat", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, 0.5F, 6.75F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderAmat
            Map.entry("gun_amat_penance", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, 0.5F, 6.75F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderAmat
            Map.entry("gun_amat_subtlety", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, 0.5F, 6.75F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderShredder
            Map.entry("gun_autoshotgun", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.5F, 1.5F, 1.5F).translate(0.0F, 0.5F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderSexy
            Map.entry("gun_autoshotgun_heretic", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(1.0F, 1.0F, 6.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderSexy
            Map.entry("gun_autoshotgun_sexy", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(1.0F, 1.0F, 6.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderShredder
            Map.entry("gun_autoshotgun_shredder", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.5F, 1.5F, 1.5F).translate(0.0F, 0.5F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderBolter
            Map.entry("gun_bolter", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.5F, 2.5F, 2.5F).translate(0.0F, -0.75F, 1.25F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderCarbine
            Map.entry("gun_carbine", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.375F, 1.375F, 1.375F).translate(0.0F, 0.0F, 2.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderChargeThrower
            Map.entry("gun_charge_thrower", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.5F, 1.5F, 1.5F).translate(0.75F, 1.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderChemthrower
            Map.entry("gun_chemthrower", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.0F, 2.0F, 2.0F).translate(0.0F, -2.5F, 0.5F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderCoilgun
            Map.entry("gun_coilgun", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(3.0F, 3.0F, 3.0F).translate(0.0F, 0.25F, 1.25F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderCongoLake
            Map.entry("gun_congolake", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, -2.5F, 4.0F).scale(2.5F, 2.5F, 2.5F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderDebug
            Map.entry("gun_debug", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.75F, 0.75F, 0.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderDoubleBarrel
            Map.entry("gun_double_barrel", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderDoubleBarrel
            Map.entry("gun_double_barrel_sacred_dragon", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderDrill
            Map.entry("gun_drill", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.25F, 2.25F, 2.25F).translate(1.0F, -2.0F, 6.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderFatMan
            Map.entry("gun_fatman", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.5F, 2.5F, 2.5F).translate(-0.5F, 0.5F, -3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderFireExt
            Map.entry("gun_fireext", new Display(
                    transform(new Matrix4f().scale(0.5F, 0.5F, 0.5F).rotateZ(20F * Mth.DEG_TO_RAD).rotate(new Quaternionf().rotationAxis(-5F * Mth.DEG_TO_RAD, new Vector3f(0F, 1F, 1F).normalize())).rotateY(10F * Mth.DEG_TO_RAD).rotateX(15F * Mth.DEG_TO_RAD).translate(0.75F, -2.75F, 0.5F)),
                    transform(new Matrix4f().scale(0.5F, 0.5F, 0.5F).rotateZ(20F * Mth.DEG_TO_RAD).rotate(new Quaternionf().rotationAxis(-5F * Mth.DEG_TO_RAD, new Vector3f(0F, 1F, 1F).normalize())).rotateY(10F * Mth.DEG_TO_RAD).rotateX(15F * Mth.DEG_TO_RAD).translate(0.75F, -2.75F, 0.5F)),
                    transform(new Matrix4f().scale(0.3F, 0.3F, 0.3F)))),
            // ItemRenderFlamer
            Map.entry("gun_flamer", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, -3.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderFlamer
            Map.entry("gun_flamer_daybreaker", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, -3.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderFlamer
            Map.entry("gun_flamer_topaz", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, -3.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderFlaregun
            Map.entry("gun_flaregun", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.5F, 0.5F, 0.5F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD).scale(0.5F, 0.5F, 0.5F)))),
            // ItemRenderFolly
            Map.entry("gun_folly", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(3.0F, 3.0F, 3.0F).translate(-0.25F, 0.5F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderG3
            Map.entry("gun_g3", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.0F, 1.0F, 1.0F).translate(0.0F, 2.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderG3
            Map.entry("gun_g3_zebra", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.0F, 1.0F, 1.0F).translate(0.0F, 2.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderGreasegun
            Map.entry("gun_greasegun", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderHangman
            Map.entry("gun_hangman", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.5F, 0.5F, 0.5F).translate(0.0F, 4.25F, 11.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.0625F, 0.0625F, 0.0625F)))),
            // ItemRenderHeavyRevolver
            Map.entry("gun_heavy_revolver", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.75F, 0.75F, 0.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderHeavyRevolver
            Map.entry("gun_heavy_revolver_lilmac", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.75F, 0.75F, 0.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderHeavyRevolver
            Map.entry("gun_heavy_revolver_protege", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.75F, 0.75F, 0.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderHenry
            Map.entry("gun_henry", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderHenry
            Map.entry("gun_henry_lincoln", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderLAG
            Map.entry("gun_lag", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderLaserPistol
            Map.entry("gun_laser_pistol", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, -0.5F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderLaserPistol
            Map.entry("gun_laser_pistol_morning_glory", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, -0.5F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderLaserPistol
            Map.entry("gun_laser_pistol_pew_pew", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, -0.5F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderLasrifle
            Map.entry("gun_lasrifle", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.25F, 1.25F, 1.25F).translate(0.0F, 0.0F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderLiberator
            Map.entry("gun_liberator", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderAtlas
            Map.entry("gun_light_revolver", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.75F, 0.75F, 0.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderAtlas
            Map.entry("gun_light_revolver_atlas", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(0.75F, 0.75F, 0.75F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderDANI
            Map.entry("gun_light_revolver_dani", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderM2
            Map.entry("gun_m2", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(5.0F, 5.0F, 5.0F).translate(0.5F, -2.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMaresleg
            Map.entry("gun_maresleg", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMareslegAkimbo
            Map.entry("gun_maresleg_akimbo", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMaresleg
            Map.entry("gun_maresleg_broken", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, 0.25F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMAS36
            Map.entry("gun_mas36", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.5F, 1.5F, 1.5F).translate(0.0F, 0.5F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMinigun
            Map.entry("gun_minigun", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(1.0F, -3.5F, 8.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMinigunDual
            Map.entry("gun_minigun_dual", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(-1.0F, -3.5F, 8.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(2.0F, -3.5F, 8.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMinigun
            Map.entry("gun_minigun_lacunae", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(1.0F, -3.5F, 8.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMissileLauncher
            Map.entry("gun_missile_launcher", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.5F, 2.5F, 2.5F).translate(0.0F, -0.5F, -2.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderMK108
            Map.entry("gun_mk108", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.0F, 2.0F, 2.0F).translate(1.0F, -2.5F, 4.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderNI4NI
            Map.entry("gun_n_i_4_n_i", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 0.25F, 3.0F).scale(1.5F, 1.5F, 1.5F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderPanzerschreck
            Map.entry("gun_panzerschreck", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(3.0F, 3.0F, 3.0F).translate(0.0F, 0.5F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderPepperbox
            Map.entry("gun_pepperbox", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 3.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderQuadro
            Map.entry("gun_quadro", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(7.5F, 7.5F, 7.5F).translate(0.0F, -0.5F, -0.25F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderSPAS12
            Map.entry("gun_spas12", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.75F, 1.75F, 1.75F).translate(0.0F, -0.75F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderStarF
            Map.entry("gun_star_f", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, -0.25F, 1.75F).scale(0.75F, 0.75F, 0.75F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderStarFAkimbo
            Map.entry("gun_star_f_akimbo", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, -0.25F, 1.75F).scale(0.75F, 0.75F, 0.75F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F).translate(0.0F, -0.25F, 1.75F).scale(0.75F, 0.75F, 0.75F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderSTG77
            Map.entry("gun_stg77", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.5F, 1.5F, 1.5F).translate(0.0F, 1.0F, 2.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderStinger
            Map.entry("gun_stinger", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(1.5F, 1.5F, 1.5F).translate(0.0F, -2.5F, -3.5F).rotateY(180.0F * Mth.DEG_TO_RAD)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderTau
            Map.entry("gun_tau", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.5F, 2.5F, 2.5F).translate(0.0F, 1.0F, 2.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderTeslaCannon
            Map.entry("gun_tesla_cannon", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).scale(2.75F, 2.75F, 2.75F).translate(0.0F, 1.5F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderUzi
            Map.entry("gun_uzi", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))),
            // ItemRenderUziAkimbo
            Map.entry("gun_uzi_akimbo", new Display(
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(15.0F * Mth.DEG_TO_RAD).translate(3.5F, 0.0F, 0.0F).translate(0.0F, 1.0F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateZ(15.0F * Mth.DEG_TO_RAD).rotateY(12.5F * Mth.DEG_TO_RAD).rotateX(10.0F * Mth.DEG_TO_RAD).translate(5.0F, 0.0F, 0.0F).translate(0.0F, 1.0F, 1.0F)),
                    transform(new Matrix4f().scale(0.125F, 0.125F, 0.125F).rotateY(-90.0F * Mth.DEG_TO_RAD)))));

    private LegacySednaItemTransforms() {
    }

    public static void thirdPerson(String name, boolean leftHand, boolean secondary, PoseStack poses) {
        thirdPerson(name, leftHand, secondary, false, poses);
    }

    public static void thirdPerson(String name, boolean leftHand, boolean secondary, boolean mirrorSource,
            PoseStack poses) {
        Display display = DISPLAYS.get(name);
        if (display == null) return;
        // Invert ItemRenderer's centering and ItemInHandLayer's caller, leaving the arm ModelPart matrix.
        poses.translate(0.5, 0.5, 0.5);
        poses.translate(leftHand ? 1.0 / 16.0 : -1.0 / 16.0, -0.125, 0.625);
        LegacyPoseRotations.rotateYDegrees(poses, -180);
        LegacyPoseRotations.rotateXDegrees(poses, 90);
        if (mirrorSource) LegacyPoseRotations.mirrorX(poses);
        // Legacy ordinary-item vanilla + Forge caller, also recorded verbatim in onRenderAkimbo.
        poses.translate(-0.0625, 0.4375, 0.0625);
        poses.translate(0.25, 0.1875, -0.1875);
        poses.scale(0.375F, 0.375F, 0.375F);
        LegacyPoseRotations.rotateZDegrees(poses, 60);
        LegacyPoseRotations.rotateXDegrees(poses, -90);
        LegacyPoseRotations.rotateZDegrees(poses, 20);
        poses.translate(0, -0.3, 0);
        poses.scale(1.5F, 1.5F, 1.5F);
        LegacyPoseRotations.rotateYDegrees(poses, 50);
        LegacyPoseRotations.rotateZDegrees(poses, 335);
        poses.translate(-0.9375, -0.0625, 0);
        apply(secondary ? display.secondary() : display.primary(), poses);
    }

    public static void ground(String name, PoseStack poses) {
        Display display = DISPLAYS.get(name);
        if (display == null) return;
        poses.translate(0.5, 0.5, 0.5);
        // ForgeHooksClient.renderEntityItem's non-BLOCK_3D branch, before renderer.setupEntity.
        poses.scale(0.5F, 0.5F, 0.5F);
        apply(display.ground(), poses);
    }

    private static Transform transform(Matrix4f matrix) {
        // Every source setup uses a positive uniform scale. Rescale normals exactly as the old GL helper did.
        float scale = new Vector3f(matrix.m00(), matrix.m01(), matrix.m02()).length();
        return new Transform(matrix, new Matrix3f(matrix).scale(1.0F / scale));
    }

    private static void apply(Transform transform, PoseStack poses) {
        poses.mulPoseMatrix(transform.matrix());
        poses.last().normal().mul(transform.normal());
    }

    private record Transform(Matrix4f matrix, Matrix3f normal) {
    }

    private record Display(Transform primary, Transform secondary, Transform ground) {
    }
}
