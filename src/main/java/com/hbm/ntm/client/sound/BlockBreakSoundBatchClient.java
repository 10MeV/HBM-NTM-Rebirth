package com.hbm.ntm.client.sound;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One native block-break sound per bulk operation, for the operator and nearby listeners. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT)
public final class BlockBreakSoundBatchClient {
    private static final ArrayDeque<Batch> BATCHES = new ArrayDeque<>();

    public static void handle(CompoundTag data) {
        if (!data.getBoolean("begin")) {
            Batch completed = BATCHES.pollLast();
            if (completed != null && BATCHES.isEmpty() && completed.sound != null) {
                // Keep the nearest original native instance so a far tree branch
                // cannot consume the budget before a nearby trunk is broken.
                Minecraft.getInstance().getSoundManager().play(completed.sound);
            }
            return;
        }
        // A vein sub-operation extends its surrounding machine/tool operation's
        // budget rather than allowing another full-volume sound for every vein.
        Batch batch = BATCHES.peekLast();
        if (batch == null) {
            batch = new Batch();
        }
        var level = Minecraft.getInstance().level;
        long[] positions = data.getLongArray("positions");
        int[] states = data.getIntArray("states");
        if (level != null) {
            for (int i = 0; i < Math.min(positions.length, states.length); i++) {
                BlockPos pos = BlockPos.of(positions[i]);
                batch.sounds.put(positions[i], Block.stateById(states[i]).getSoundType(level, pos, null)
                        .getBreakSound().getLocation());
            }
        }
        BATCHES.addLast(batch);
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        var sound = event.getSound();
        Batch batch = BATCHES.peekLast();
        if (sound == null || batch == null || sound.getSource() != SoundSource.BLOCKS) {
            return;
        }
        ResourceLocation expected = batch.sounds.get(BlockPos.containing(sound.getX(), sound.getY(), sound.getZ()).asLong());
        if (!sound.getLocation().equals(expected)) {
            return;
        }
        var player = Minecraft.getInstance().player;
        double distance = player == null ? 0.0D : player.distanceToSqr(sound.getX(), sound.getY(), sound.getZ());
        if (batch.sound == null || distance < batch.distance) {
            batch.sound = sound;
            batch.distance = distance;
        }
        event.setSound(null);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            BATCHES.clear();
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        BATCHES.clear();
    }

    private static final class Batch {
        private final Map<Long, ResourceLocation> sounds = new HashMap<>();
        private SoundInstance sound;
        private double distance;
    }

    private BlockBreakSoundBatchClient() {
    }
}
