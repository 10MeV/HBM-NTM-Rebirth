package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyBeamRenderer;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.renderer.LegacyBlockEntityRenderCulling;
import com.hbm.ntm.client.renderer.LegacyRenderLighting;
import com.hbm.ntm.dyson.DysonMachineBlock.Kind;
import com.hbm.ntm.dyson.DysonMachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Source part order/transforms submitted through the shared optimized OBJ library. */
public final class DysonRenderer implements BlockEntityRenderer<DysonMachineBlockEntity> {
    private static final EnumMap<Kind,LegacyWavefrontModel> MODELS=new EnumMap<>(Kind.class);
    static {for(var kind:Kind.values()) MODELS.put(kind,new LegacyWavefrontModel(
            new ResourceLocation(HbmNtm.MOD_ID,"models/machines/"+kind.model+".obj"),
            new ResourceLocation(HbmNtm.MOD_ID,"textures/models/machines/"+kind.model+".png")).asVBO());}
    public DysonRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public int getViewDistance() {return 512;}
    @Override public boolean shouldRenderOffScreen(DysonMachineBlockEntity machine) {return true;}
    @Override public boolean shouldRender(DysonMachineBlockEntity machine,Vec3 camera) {
        return machine.getBlockPos().distToCenterSqr(camera)<262144 && LegacyBlockEntityRenderCulling.shouldRenderMachine(machine,512);
    }
    @Override public void render(DysonMachineBlockEntity machine,float partial,PoseStack pose,MultiBufferSource buffer,int light,int overlay) {
        if(!LegacyBlockEntityRenderCulling.shouldRenderMachine(machine,512)) return;
        pose.pushPose();pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(yaw(machine.facing())));
        try(var scope=LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(machine)) {
            renderModel(machine,partial,pose,buffer,LegacyRenderLighting.resolveBlockEntityLight(machine,light),overlay);
        }
        pose.popPose();
    }
    private static void renderModel(DysonMachineBlockEntity machine,float partial,PoseStack pose,MultiBufferSource buffer,int light,int overlay) {
        Kind kind=machine.kind();var model=MODELS.get(kind);
        if(kind==Kind.TU) {model.renderAll(pose,buffer,light,overlay,com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL);return;}
        if(kind==Kind.LAUNCHER) {
            part(model,"Launch",pose,buffer,light,overlay);
            pose.pushPose();pose.translate(0,8.5,0);pose.mulPose(Axis.XP.rotationDegrees(45));
            pose.mulPose(Axis.YP.rotationDegrees(machine.lastRotation+(machine.rotation-machine.lastRotation)*partial));
            pose.mulPose(Axis.XP.rotationDegrees(-45));pose.translate(0,-8.5,0);
            part(model,"The_Thing_That_Rotates",pose,buffer,light,overlay);
            if(!machine.spinningDown&&!machine.inventory().getStackInSlot(0).isEmpty()) part(model,"Payload",pose,buffer,light,overlay);
            pose.popPose();
            if(machine.spinningDown) {
                pose.pushPose();pose.translate(1,8.5,0);pose.mulPose(Axis.XP.rotationDegrees(45));pose.mulPose(Axis.YP.rotationDegrees(90));
                pose.translate((machine.payloadTicks+partial)*10,0,0);pose.mulPose(Axis.XP.rotationDegrees(-45));pose.translate(0,-8.5,0);
                part(model,"Payload",pose,buffer,light,overlay);pose.popPose();
            }
            return;
        }
        part(model,kind==Kind.HE?"HE_Converter":"DysonReceiver",pose,buffer,light,overlay);
        float time=(kind==Kind.HE?machine.converting:machine.receiving)?machine.getLevel().getGameTime()+partial:0;
        pose.translate(0,1.5,0);
        pose.pushPose();pose.mulPose(Axis.ZP.rotationDegrees(time));pose.translate(0,-1.5,0);
        part(model,"Coil1",pose,buffer,light,overlay);part(model,"Coil3",pose,buffer,light,overlay);pose.popPose();
        pose.pushPose();pose.mulPose(Axis.ZP.rotationDegrees(-time));pose.translate(0,-1.5,0);part(model,"Coil2",pose,buffer,light,overlay);pose.popPose();
        if(kind==Kind.RECEIVER&&machine.receiving) {
            LegacyBeamRenderer.solidBeamWithDepth(pose,buffer,0,0,machine.beamLength,LegacyBeamRenderer.WaveType.SPIRAL,0xff8800,0xff8800,0,1,0,2,.4F,.5F);
            LegacyBeamRenderer.solidBeamWithDepth(pose,buffer,0,0,machine.beamLength,LegacyBeamRenderer.WaveType.RANDOM,0xff8800,0xff8800,(int)(machine.getLevel().getGameTime()%1000),machine.beamLength/2,.0625F,2,.4F,.5F);
        }
    }
    public static void renderItem(Kind kind,PoseStack pose,MultiBufferSource buffer,int light,int overlay,net.minecraft.world.item.ItemDisplayContext context) {
        var previousContext=LegacyItemRenderContext.enter(context);
        try {
            pose.pushPose();
            if(context.firstPerson() || context==net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    || context==net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
                LegacyVisibleMachineItemRenderer.applyDisplayTransform(context,pose,MODELS.get(kind).boundsAll(),.75F,0);
                MODELS.get(kind).renderAll(pose,buffer,light,overlay,com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL);
                pose.popPose();
                return;
            }
            if(context==net.minecraft.world.item.ItemDisplayContext.GUI) {
                LegacyDecoItemRenderer.applyLegacyItemGuiBase(pose);
                if(kind==Kind.LAUNCHER) pose.translate(0,-2,0);
                else if(kind==Kind.RECEIVER) pose.translate(0,-4,0);
                else if(kind==Kind.HE) pose.translate(0,-1,0);
                else pose.translate(3,1,0);
                float scale=kind==Kind.RECEIVER?1.5F:3F;pose.scale(scale,scale,scale);
            } else {
                pose.translate(.5,.5,.5);
                if(context==net.minecraft.world.item.ItemDisplayContext.GROUND || context==net.minecraft.world.item.ItemDisplayContext.FIXED) {
                    pose.scale(.5F,.5F,.5F);pose.scale(1.5F,1.5F,1.5F);
                } else {
                    pose.translate(0,-.3,0);pose.scale(1.5F,1.5F,1.5F);pose.mulPose(Axis.YP.rotationDegrees(50));pose.mulPose(Axis.ZP.rotationDegrees(335));
                    pose.translate(-.9375,-.0625,0);pose.translate(.5,.25,0);
                }
                pose.scale(.25F,.25F,.25F);
                if(context.firstPerson() || context==net.minecraft.world.item.ItemDisplayContext.GROUND || context==net.minecraft.world.item.ItemDisplayContext.FIXED)
                    pose.mulPose(Axis.YP.rotationDegrees(90));
            }
            float common=kind==Kind.LAUNCHER?.25F:.55F;pose.scale(common,common,common);
            MODELS.get(kind).renderAll(pose,buffer,light,overlay,com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL);
            pose.popPose();
        } finally {LegacyItemRenderContext.restore(previousContext);}
    }
    private static void part(LegacyWavefrontModel model,String name,PoseStack pose,MultiBufferSource buffer,int light,int overlay) {
        model.renderPart(name,model.textureLocation(),pose,buffer,light,overlay,255,255,255,255,false,
                com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL,LegacyWavefrontModel.UvTransform.DEFAULT);
    }
    private static float yaw(Direction dir) {return switch(dir){case NORTH->0;case WEST->90;case SOUTH->180;case EAST->270;default->0;};}
}
