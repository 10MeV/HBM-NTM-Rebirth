package com.hbm.ntm.client;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LightLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Shared, lazy light sample for the sixteen pre-baked legacy sprite frames. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT)
public final class AlexandriteItemClient {
    private static boolean sampled;
    private static float light;

    private AlexandriteItemClient() {
    }

    private static float blockLight() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            sampled = false;
            return 0.0F;
        }
        if (!sampled) {
            // Legacy uses the local player's feet, even for other entities' items and GUI icons.
            light = minecraft.level.getBrightness(LightLayer.BLOCK, minecraft.player.blockPosition()) / 15.0F;
            sampled = true;
        }
        return light;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            sampled = false;
        }
    }

    @Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(ModItems.legacyItem("gem_alexandrite").get(),
                    new ResourceLocation(HbmNtm.MOD_ID, "block_light"),
                    (stack, level, entity, seed) -> blockLight()));
        }
    }
}
