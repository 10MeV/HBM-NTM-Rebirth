package com.hbm.ntm.sound;

import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.HbmEnergyBlockEntity;
import com.hbm.ntm.registry.ModSounds;
import java.util.Arrays;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** One audible layer per core, driven by the same playhead as the model. No sound timers on the server. */
public enum SemiconductorSound {
    SILENT(null, 0, 1),
    CARRIAGE(ModSounds.BLOCK_MOTOR.getId(), .13F, 1.04F),
    ROTATION(ModSounds.BLOCK_MOTOR.getId(), .085F, .72F),
    PULL(ModSounds.BLOCK_MOTOR.getId(), .11F, .82F),
    WIRE_CUT(ModSounds.BLOCK_WAFER_CUT.getId(), .35F, .87F),
    DICE_CUT(ModSounds.BLOCK_WAFER_CUT.getId(), .4F, 1.16F),
    FILTRATION(ModSounds.BLOCK_ELECTRIC_HUM.getId(), .045F, .95F),
    ALARM(ModSounds.BLOCK_LITHOGRAPHY_ALARM.getId(), .35F, 1);

    public static final int RANGE = 10;
    private final ResourceLocation sound;
    private final float volume;
    private final float pitch;

    SemiconductorSound(ResourceLocation sound, float volume, float pitch) {
        this.sound = sound;
        this.volume = volume;
        this.pitch = pitch;
    }

    // One-based 24 fps source frames, half-open. Only frames removing silicon count as cutting.
    // These are the volume changes of WD_C_CuttingStage_01..18, not the spindle rotation windows.
    private static final int[] DICER_CONTACT = {
            110, 148, 199, 237, 311, 355, 400, 444, 515, 559, 604, 648, 722, 760, 811, 849,
            956, 982, 1045, 1071, 1153, 1193, 1242, 1282, 1355, 1399, 1444, 1488, 1561, 1601,
            1650, 1690, 1772, 1798, 1861, 1887
    };

    public static SemiconductorSound forFrame(SemiconductorMachineKind kind, int frame) {
        if (frame < 1) return SILENT;
        return switch (kind) {
            case WAFER_SAW -> {
                // The 8..348 s feed also includes approach and clearance before retraction.
                if (frame < 13 || frame >= 8593) yield SILENT;
                yield frame >= 256 && frame < 8212 ? WIRE_CUT : CARRIAGE;
            }
            case WAFER_DICER -> {
                if (frame >= 2113 || frame >= 2099 && frame < 2101
                        || frame >= 2029 && frame < 2039 || frame >= 2005 && frame < 2017) yield SILENT;
                int index = Arrays.binarySearch(DICER_CONTACT, frame);
                int edges = index >= 0 ? index + 1 : ~index;
                yield (edges & 1) != 0 ? DICE_CUT : CARRIAGE;
            }
            case SILICON_CRYSTAL_GROWER -> {
                // Crucible spin, then shaft movement. The stationary cooling and display holds are silent.
                if (frame >= 289 && frame < 7045) yield frame < 577 ? ROTATION : PULL;
                if (frame >= 7681 && frame < 8425 || frame >= 8545 && frame < 8617) yield CARRIAGE;
                yield SILENT;
            }
            case ULTRAPURE_WATER_MACHINE -> SILENT;
        };
    }

    public static SemiconductorSound alarm(long elapsedTicks) {
        return elapsedTicks >= 0 && elapsedTicks % 80 < 20 ? ALARM : SILENT;
    }

    /** Rotate the source around the block centre exactly as the multiblock model does. */
    public Object update(Object current, HbmEnergyBlockEntity host, Direction facing, double x, double y, double z) {
        if (this == SILENT && current == null) return null;
        double dx = x - .5, dz = z - .5;
        double ox = .5 - facing.getStepZ() * dx - facing.getStepX() * dz;
        double oz = .5 + facing.getStepX() * dx - facing.getStepZ() * dz;
        return LegacyMachineAudioBridge.updateLoop(current, host, sound, this != SILENT, RANGE, RANGE,
                host.getVolume(volume), pitch, ox, y, oz);
    }
}
