package com.hbm.ntm.util;


import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Legacy-name mob equipment utility facade.
 */
@Deprecated(forRemoval = false)
public final class MobUtil extends com.hbm.ntm.util.LegacyMobEquipmentFacade {
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolCommonS = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolRangedS = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolCommon = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolRanged = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolAdv = new HashMap<>();
    public static Map<Integer, List<WeightedRandomObject>> slotPoolAdvRanged = new HashMap<>();
    public static final HashMap<Double, List<WeightedRandomObject>> slotPoolGuns = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolGunsTier1 = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolGunsTier2 = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolGunsTier3 = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolMasks = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolHelms = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolTierArmor = new HashMap<>();
    public static final Map<Integer, List<WeightedRandomObject>> slotPoolMelee = new HashMap<>();

    private MobUtil() {
    }

    public static void intializeMobPools() {
        slotPoolAdvRanged = new HashMap<>(slotPoolAdv);
        slotPoolAdvRanged.remove(0);
    }

    public static List<WeightedRandomObject> createSlotPool(int nullWeight, Object[][] items) {
        return com.hbm.ntm.util.LegacyMobEquipmentFacade.createSlotPool(nullWeight, items, WeightedRandomObject::new);
    }

    public static List<WeightedRandomObject> createSlotPool(Object[][] items) {
        return com.hbm.ntm.util.LegacyMobEquipmentFacade.createSlotPool(items, WeightedRandomObject::new);
    }
}
