package com.hbm.ntm.radiation;

import com.hbm.ntm.compat.Compat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class MeRadiationHazardTransformer implements HazardTransformer {
    private static final ClassValue<Boolean> ME_STORAGE_TYPES = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return isMeStorageType(type);
        }
    };

    @Override
    public void transformPost(ItemStack stack, List<HazardEntry> entries) {
        if (!isMeStorageItem(stack.getItem())) {
            return;
        }

        float radiation = readStoredRadiation(stack);
        if (radiation > 0.0F) {
            entries.add(new HazardEntry(HazardType.RADIATION, radiation));
        }
    }

    static boolean isMeStorageItem(Item item) {
        return ME_STORAGE_TYPES.get(item.getClass());
    }

    private static boolean isMeStorageType(Class<?> type) {
        if (type == null) {
            return false;
        }
        // Interface-name lookup keeps AE2 optional and includes basic-cell
        // subclasses from addons, without loading any external API classes.
        if (type.getName().equals("appeng.api.storage.cells.IBasicCellItem")) {
            return true;
        }
        for (Class<?> contract : type.getInterfaces()) {
            if (isMeStorageType(contract)) {
                return true;
            }
        }
        return isMeStorageType(type.getSuperclass());
    }

    private static float readStoredRadiation(ItemStack stack) {
        double[] radiation = {0.0D};
        Compat.forEachItemInMeCell(stack, (held, amount) ->
                radiation[0] += (double) HazardRegistry.getStackRadiation(held) * amount);
        return (float) radiation[0];
    }
}
