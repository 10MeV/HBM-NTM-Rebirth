package com.hbm.ntm.menu;

import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One menu value, synchronized on change only while a player is viewing the machine. */
public final class CleanroomWarningSlot extends DataSlot {
    private final BlockEntity machine;
    private final BooleanSupplier required;
    private int received;

    public CleanroomWarningSlot(BlockEntity machine, BooleanSupplier required) {
        this.machine = machine;
        this.required = required;
    }

    @Override public int get() {
        if (!(machine.getLevel() instanceof ServerLevel)) return received;
        if (!required.getAsBoolean()) return 0;
        var sample = CleanroomEnvironment.cycleSample(machine, null);
        if (sample.waiting()) return 2;
        if (!sample.verified()) return 1;
        return sample.fraction() < 1 ? 3 : 0;
    }

    @Override public void set(int value) { received = value; }

    public boolean visible() { return get() != 0; }

    public String tooltipKey() {
        return switch (get()) {
            case 2 -> "cleanroom.hbm_ntm_rebirth.warning.waiting";
            case 3 -> "cleanroom.hbm_ntm_rebirth.warning.purifying";
            default -> "cleanroom.hbm_ntm_rebirth.warning.unavailable";
        };
    }
}
