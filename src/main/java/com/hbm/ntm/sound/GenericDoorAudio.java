package com.hbm.ntm.sound;

import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;

/** TileEntityDoorGeneric sound lifecycle, ticked independently of camera/frustum visibility. */
public final class GenericDoorAudio {
    private static final double AUDIO_DISTANCE = 160.0D;
    private final AudioState state = new AudioState();

    public void tick(GenericDoorBlockEntity door) {
        String id = door.definition().id();
        AudioState state = this.state;
        byte current = door.state();
        if (state.lastState != current) {
            if (state.lastState == GenericDoorBlockEntity.STATE_OPENING && current == GenericDoorBlockEntity.STATE_OPEN) {
                playEnd(door, id, true);
            } else if (state.lastState == GenericDoorBlockEntity.STATE_CLOSING && current == GenericDoorBlockEntity.STATE_CLOSED) {
                playEnd(door, id, false);
            } else if (current == GenericDoorBlockEntity.STATE_OPENING) {
                playStart(door, id, true);
            } else if (current == GenericDoorBlockEntity.STATE_CLOSING) {
                playStart(door, id, false);
            }
            state.lastState = current;
        }
        boolean transitioning = current == GenericDoorBlockEntity.STATE_OPENING
                || current == GenericDoorBlockEntity.STATE_CLOSING;
        ResourceLocation primary = transitioning ? loopSound(id, current == GenericDoorBlockEntity.STATE_OPENING) : null;
        // TileEntityDoorGeneric owns two independent AudioWrappers.  Fire uses
        // alarm6 as its second loop; the old sliding-blast declaration also
        // deliberately supplied the same movement loop twice, so preserve
        // that source behaviour instead of collapsing it into one instance.
        ResourceLocation secondary = transitioning ? switch (id) {
            case "fire_door" -> ModSounds.DOOR_ALARM6.get().getLocation();
            case "sliding_blast_door" -> ModSounds.DOOR_SLIDING_DOOR_OPENING.get().getLocation();
            default -> null;
        } : null;
        state.primary = LegacyMachineAudioBridge.updateLoop(state.primary, door, primary, transitioning,
                AUDIO_DISTANCE, 10.0F, door.getVolume(volume(id)), 1.0F, 0.0D, 0.0D, 0.0D);
        state.secondary = LegacyMachineAudioBridge.updateLoop(state.secondary, door, secondary, transitioning,
                AUDIO_DISTANCE, 10.0F, door.getVolume(volume(id)), 1.0F, 0.0D, 0.0D, 0.0D);
    }

    public void stop(GenericDoorBlockEntity door) {
        state.primary = LegacyMachineAudioBridge.updateLoop(state.primary, door, (ResourceLocation) null, false, AUDIO_DISTANCE, 10.0F);
        state.secondary = LegacyMachineAudioBridge.updateLoop(state.secondary, door, (ResourceLocation) null, false, AUDIO_DISTANCE, 10.0F);
    }

    private static ResourceLocation loopSound(String id, boolean opening) {
        return switch (id) {
            case "fire_door", "qe_containment" -> ModSounds.DOOR_WGH_START.get().getLocation();
            case "sliding_blast_door" -> ModSounds.DOOR_SLIDING_DOOR_OPENING.get().getLocation();
            case "secure_access_door", "round_airlock_door", "large_vehicle_door", "cargo_door" -> ModSounds.DOOR_GARAGE_MOVE.get().getLocation();
            case "qe_sliding_door" -> ModSounds.DOOR_QE_SLIDING_OPENING.get().getLocation();
            case "water_door", "silo_hatch", "silo_hatch_large" -> ModSounds.DOOR_WGH_BIG_START.get().getLocation();
            default -> null;
        };
    }

    private static void playStart(GenericDoorBlockEntity door, String id, boolean opening) {
        if ("transition_seal".equals(id)) {
            play(door, ModSounds.DOOR_TRANSITION_SEAL_OPEN.get().getLocation(), 6.0F);
        } else if ("sliding_seal_door".equals(id)) {
            play(door, ModSounds.DOOR_SLIDING_SEAL_OPEN.get().getLocation(), 2.0F);
        } else if (opening && "water_door".equals(id)) {
            play(door, ModSounds.DOOR_LEVER.get().getLocation(), 2.0F);
        }
    }

    private static void playEnd(GenericDoorBlockEntity door, String id, boolean opening) {
        ResourceLocation sound = switch (id) {
            case "fire_door", "qe_containment" -> ModSounds.DOOR_WGH_STOP.get().getLocation();
            case "sliding_blast_door" -> opening ? ModSounds.DOOR_SLIDING_DOOR_OPENED.get().getLocation()
                    : ModSounds.DOOR_SLIDING_DOOR_SHUT.get().getLocation();
            case "sliding_seal_door" -> ModSounds.DOOR_SLIDING_SEAL_STOP.get().getLocation();
            case "secure_access_door", "round_airlock_door", "large_vehicle_door", "cargo_door" -> ModSounds.DOOR_GARAGE_STOP.get().getLocation();
            case "qe_sliding_door" -> opening ? ModSounds.DOOR_QE_SLIDING_OPENED.get().getLocation()
                    : ModSounds.DOOR_QE_SLIDING_SHUT.get().getLocation();
            case "water_door" -> ModSounds.DOOR_LEVER.get().getLocation();
            case "silo_hatch", "silo_hatch_large" -> ModSounds.DOOR_WGH_BIG_STOP.get().getLocation();
            default -> null;
        };
        play(door, sound, volume(id));
    }

    private static void play(GenericDoorBlockEntity door, ResourceLocation sound, float volume) {
        LegacyMachineAudioBridge.playLocal(door, sound, door.getVolume(volume), 1.0F, AUDIO_DISTANCE);
    }

    private static float volume(String id) {
        return "vault_door".equals(id) ? 1.0F : 2.0F;
    }

    private static final class AudioState {
        private byte lastState = GenericDoorBlockEntity.STATE_CLOSED;
        private Object primary;
        private Object secondary;
    }
}
