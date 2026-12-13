package com.hbm.ntm.dyson.client;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.sound.LegacyMachineAudio;
import com.hbm.ntm.dyson.DysonMachineBlock.Kind;
import com.hbm.ntm.dyson.DysonMachineBlockEntity;
import net.minecraft.resources.ResourceLocation;

public final class DysonClientEffects {
    private static final ResourceLocation BEAM=new ResourceLocation(HbmNtm.MOD_ID,"block.dysonbeam");
    private DysonClientEffects() {}
    public static void tick(DysonMachineBlockEntity machine) {
        if(machine.kind()==Kind.RECEIVER) {
            machine.audio(LegacyMachineAudio.updateLoop(machine.audio(),machine,BEAM,machine.receiving,512,20,.75F,.85F,
                    -machine.facing().getStepX()*8,0,-machine.facing().getStepZ()*8));
            var level=machine.getLevel();
            if(machine.receiving && level.random.nextInt(10)==0 && level instanceof net.minecraft.client.multiplayer.ClientLevel client) {
                var pos=machine.getBlockPos();
                var fx=com.hbm.ntm.client.particle.DysonGlowParticle.create(client,pos.getX()-5+level.random.nextDouble()*10,pos.getY()+11,
                        pos.getZ()-5+level.random.nextDouble()*10,0,.1+level.random.nextFloat()*.1,0,4+level.random.nextFloat()*2);
                if(fx!=null) net.minecraft.client.Minecraft.getInstance().particleEngine.add(fx);
            }
        }
    }
}
