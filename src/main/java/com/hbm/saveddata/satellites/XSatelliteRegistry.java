package com.hbm.saveddata.satellites;

import com.hbm.ntm.satellite.LegacySatelliteType;
import com.hbm.ntm.satellite.SatelliteItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerLevel;
import com.hbm.ntm.satellite.SatelliteSavedData;

/** Stack-aware equivalent of the legacy XSatelliteRegistry ComparableStack map. */
public final class XSatelliteRegistry {
    private XSatelliteRegistry() {
    }

    public static boolean orbit(ServerLevel level, ItemStack stack, int frequency, double x, double y, double z) {
        var existing = SatelliteSavedData.get(level).getSatFromFreq(frequency);
        if (existing != null) {
            existing.onPartDelivered(level, stack);
            return true;
        }
        return com.hbm.ntm.satellite.Satellite.orbit(level, stack, frequency, x, y, z);
    }

    public static LegacySatelliteType typeFromItemStack(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof SatelliteItem
                ? SatelliteItem.variantOf(stack).satelliteType()
                : null;
    }
}
