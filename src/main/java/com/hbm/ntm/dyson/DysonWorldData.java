package com.hbm.ntm.dyson;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.world.saveddata.WorldSavedDataHelper;
import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleSupplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Source CBT_Dyson swarm state, owned by the overworld. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class DysonWorldData extends SavedData {
    public static final String KEY = "hbm_dyson";
    private final Map<Integer, Swarm> swarms = new HashMap<>();

    private static final class Swarm {
        int members, consumers, addedConsumers;
        Swarm(int members) { this.members = members; }
    }

    public static DysonWorldData get(ServerLevel level) {
        return WorldSavedDataHelper.get(level.getServer(), KEY, DysonWorldData::load, DysonWorldData::new);
    }

    public int count(int id) { var swarm = swarms.get(id); return swarm == null ? 0 : swarm.members; }
    public int size() { int sum = 0; for (var swarm : swarms.values()) sum += swarm.members; return sum; }
    public int consumers(int id) {
        var swarm = swarms.get(id);
        if (swarm == null) return 0;
        swarm.addedConsumers++;
        return swarm.consumers;
    }
    public void launch(int id, int amount) {
        if (id <= 0 || amount <= 0) return;
        swarms.computeIfAbsent(id, unused -> new Swarm(0)).members += amount;
        setDirty();
    }

    public void attenuate(DoubleSupplier random) {
        for (var swarm : swarms.values()) {
            swarm.consumers = swarm.addedConsumers;
            swarm.addedConsumers = 0;
            if (swarm.members > 0 && random.getAsDouble() < (double) size() / (1024 * 5 * 20)) {
                swarm.members--;
                setDirty();
            }
        }
    }

    public static long energyOutput(int count) {
        double density = (double) count / 1024D;
        return (long) ((Long.MAX_VALUE / 10) * Math.exp(-32D * Math.exp(-1.3D * density))) / 20;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        int[] pairs = new int[swarms.size() * 2];
        int i = 0;
        for (var entry : swarms.entrySet()) { pairs[i++] = entry.getKey(); pairs[i++] = entry.getValue().members; }
        tag.putIntArray("swarm", pairs);
        return tag;
    }
    public static DysonWorldData load(CompoundTag tag) {
        DysonWorldData data = new DysonWorldData();
        int[] pairs = tag.getIntArray("swarm");
        for (int i = 0; i + 1 < pairs.length; i += 2) data.swarms.put(pairs[i], new Swarm(pairs[i + 1]));
        return data;
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        WorldSavedDataHelper.getExisting(event.getServer(), KEY, DysonWorldData::load)
                .ifPresent(data -> data.attenuate(Math::random));
    }
}
