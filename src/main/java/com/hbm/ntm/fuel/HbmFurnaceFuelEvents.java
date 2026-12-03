package com.hbm.ntm.fuel;

import com.hbm.ntm.HbmNtm;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Modern registration of the 1.7.10 FuelHandler used by vanilla furnaces. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class HbmFurnaceFuelEvents {
    private HbmFurnaceFuelEvents() {
    }

    @SubscribeEvent
    public static void onFuelBurnTime(FurnaceFuelBurnTimeEvent event) {
        int burnTime = LegacyBurnTimeModule.getHbmBurnTime(event.getItemStack());
        if (burnTime > 0) {
            event.setBurnTime(burnTime);
        }
    }
}
