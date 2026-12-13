package com.hbm.ntm.dyson.client;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.ClientPermaSyncData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

/** Only overlays the source three orbital point rings around the overworld sun. */
@Mod.EventBusSubscriber(modid=HbmNtm.MOD_ID,value=Dist.CLIENT)
public final class DysonSky {
    private static ShaderInstance shader;
    private static VertexBuffer vertices;
    private static int capacity;
    private static final int RING_BATCH=8192;
    private DysonSky() {}
    public static void registerShader(RegisterShadersEvent event) throws IOException {
        if(vertices!=null) {vertices.close();vertices=null;capacity=0;}
        event.registerShader(new ShaderInstance(event.getResourceProvider(),new ResourceLocation(HbmNtm.MOD_ID,"dyson_swarm"),DefaultVertexFormat.POSITION_COLOR),value->shader=value);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var mc=Minecraft.getInstance();var level=mc.level;
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY || level==null || level.dimension()!=Level.OVERWORLD || shader==null) return;
        int count=ClientPermaSyncData.get().getInt("dysonMembers");
        if(count<=0) return;
        ensureVertices();
        PoseStack pose=event.getPoseStack();pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-90));pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(event.getPartialTick())*360));
        float fov=mc.options.fov().get();
        float alpha=Math.min(1,(mc.getWindow().getHeight()/fov)*15*.002F)*(1-level.getRainLevel(event.getPartialTick()));
        // Solar position follows dayTime; the satellites keep orbiting when
        // doDaylightCycle is disabled or /time set resets the sun. Reduce the
        // double phase before converting to float, so old worlds also animate.
        float orbitTime=(float)((((double)level.getGameTime()+event.getPartialTick())/800D)%(Math.PI*2D));
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableDepthTest();RenderSystem.depthMask(false);
        try {
            vertices.bind();
            for(int ring=0;ring<3;ring++) {
                int ringCount=(int)Math.max(0,((long)count+2-ring)/3);
                for(int start=0;start<ringCount;start+=RING_BATCH) {
                    int batch=Math.min(RING_BATCH,ringCount-start);
                    shader.safeGetUniform("ModelViewMat").set(pose.last().pose());
                    shader.safeGetUniform("ProjMat").set(event.getProjectionMatrix());
                    shader.safeGetUniform("iTime").set(orbitTime);
                    shader.safeGetUniform("Ring").set((float)ring);
                    shader.safeGetUniform("Start").set((float)start);
                    shader.safeGetUniform("Alpha").set(alpha);
                    shader.apply();
                    // VertexFormat has no POINTS mode. The vanilla-owned VBO and
                    // ShaderInstance still own upload/layout/lifecycle; only draw mode is GL_POINTS.
                    GL11.glDrawArrays(GL11.GL_POINTS,0,batch);
                    shader.clear();
                }
            }
        } finally {
            VertexBuffer.unbind();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.disableBlend();pose.popPose();
        }
    }
    private static void ensureVertices() {
        if(vertices!=null && capacity==RING_BATCH) return;
        BufferBuilder builder=new BufferBuilder(RING_BATCH*16);
        builder.begin(VertexFormat.Mode.DEBUG_LINES,DefaultVertexFormat.POSITION_COLOR);
        for(int i=0;i<RING_BATCH;i++) builder.vertex(0,0,0).color(0,0,0,255).endVertex();
        vertices=new VertexBuffer(VertexBuffer.Usage.STATIC);vertices.bind();vertices.upload(builder.end());VertexBuffer.unbind();capacity=RING_BATCH;
    }
}
