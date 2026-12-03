package com.hbm.ntm.item;

import com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog;
import java.util.function.Consumer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class HimarsAmmoItem extends LegacyArtilleryAmmoItem {
    public HimarsAmmoItem(Properties properties, LegacyArtilleryAmmoCatalog.HimarsRocket type) {
        super(properties, type);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        // Forge calls this during Item construction, before the ammo type field is assigned.
        ClientItemRendererBridge.accept("acceptHimarsAmmo", consumer);
    }
}
