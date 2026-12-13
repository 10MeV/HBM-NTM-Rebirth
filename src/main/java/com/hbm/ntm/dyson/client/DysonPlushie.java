package com.hbm.ntm.dyson.client;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import net.minecraft.resources.ResourceLocation;

/** Minimum source FATO dependency used by MachineDysonLauncher's overdrive interaction. */
public final class DysonPlushie {
    public static final ResourceLocation TEXTURE=new ResourceLocation(HbmNtm.MOD_ID,"textures/models/trinkets/teto.png");
    public static final ResourceLocation SQUISHED=new ResourceLocation(HbmNtm.MOD_ID,"textures/models/trinkets/teto_squished.png");
    public static final LegacyWavefrontModel MODEL=new LegacyWavefrontModel(new ResourceLocation(HbmNtm.MOD_ID,"models/trinkets/teto.obj"),TEXTURE).asVBO();
    private DysonPlushie() {}
}
