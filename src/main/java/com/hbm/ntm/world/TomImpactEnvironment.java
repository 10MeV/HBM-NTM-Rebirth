package com.hbm.ntm.world;

import com.hbm.ntm.world.saveddata.TomImpactSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** WorldProviderNTM's world-wide daytime contract, without replacing a dimension. */
public final class TomImpactEnvironment {
    public static boolean isDay(boolean original, Level level) {
        if (!original || level.dimension() != Level.OVERWORLD) {
            return original;
        }
        float dust = level instanceof ServerLevel serverLevel
                ? TomImpactSavedData.dustForEnvironment(serverLevel)
                : ClientAccess.dust(level);
        return dust < 0.75F;
    }

    private static final class ClientAccess {
        private static float dust(Level level) {
            return com.hbm.ntm.client.ClientTomImpactData.getDustForClient(level);
        }
    }

    private TomImpactEnvironment() { }
}
