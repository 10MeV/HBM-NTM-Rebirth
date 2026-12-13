package com.hbm.ntm.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Source ParticleGlow, using the existing shared particle-sheet submission. */
public final class DysonGlowParticle extends TextureSheetParticle {
    private static SpriteSet sprites;
    private final float peakScale;
    private DysonGlowParticle(ClientLevel level,double x,double y,double z,double mx,double my,double mz,float scale) {
        super(level,x,y,z,0,0,0);pickSprite(sprites);
        peakScale=scale*.1F;quadSize=peakScale;xd=mx;yd=my;zd=mz;age=1;lifetime=50+level.random.nextInt(50);
        alpha=.8F;hasPhysics=false;friction=.98F;
    }
    @Override public void tick() {
        super.tick();float t=(float)age/lifetime;t=Math.abs(.5F-(t-.5F))*2;
        quadSize=peakScale*(float)Math.sin(t*Math.PI/2);
    }
    @Override public int getLightColor(float partial) {return 15728880;}
    @Override public ParticleRenderType getRenderType() {return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;}
    @Override public void render(VertexConsumer consumer,Camera camera,float partial) {
        HbmDeferredParticleRenderer.emitTextureSheetParticleQuad(consumer,camera,partial,xo,yo,zo,x,y,z,oRoll,roll,getQuadSize(partial),
                getU0(),getU1(),getV0(),getV1(),rCol,gCol,bCol,alpha,getLightColor(partial));
    }
    public static DysonGlowParticle create(ClientLevel level,double x,double y,double z,double mx,double my,double mz,float scale) {
        return sprites==null?null:new DysonGlowParticle(level,x,y,z,mx,my,mz,scale);
    }
    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        public Provider(SpriteSet spriteSet) {sprites=spriteSet;}
        public DysonGlowParticle createParticle(SimpleParticleType type,ClientLevel level,double x,double y,double z,double mx,double my,double mz) {
            return create(level,x,y,z,mx,my,mz,1);
        }
    }
}
