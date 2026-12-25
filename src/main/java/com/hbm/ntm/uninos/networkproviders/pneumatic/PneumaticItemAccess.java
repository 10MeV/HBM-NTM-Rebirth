package com.hbm.ntm.uninos.networkproviders.pneumatic;

import com.hbm.ntm.uninos.HbmNodeNet;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Capability adaptation of a legacy pneumatic {@code IInventory} target.
 *
 * <p>The legacy sender applied its per-transfer hard cap to the destination
 * inventory itself (not to the endpoint tube).  Carry that source-backed
 * destination property alongside the modern handler so the network does not
 * need to infer a block entity from an arbitrary capability wrapper.</p>
 */
public record PneumaticItemAccess(IItemHandler handler, @Nullable BlockPos pos, int itemHardCap,
                                  @Nullable BlockEntity owner) {
    public PneumaticItemAccess(IItemHandler handler, @Nullable BlockPos pos) {
        this(handler, pos, PneumaticNetwork.ITEMS_PER_TRANSFER, null);
    }

    public PneumaticItemAccess(IItemHandler handler, @Nullable BlockPos pos, int itemHardCap) {
        this(handler, pos, itemHardCap, null);
    }

    public PneumaticItemAccess {
        itemHardCap = Math.max(1, itemHardCap);
    }

    public boolean isSameInventory(PneumaticItemAccess other) {
        return other != null && (owner != null && owner == other.owner || Objects.equals(handler, other.handler));
    }

    /** Carries legacy NodeNet.isBadLink across the cached capability boundary. */
    public boolean isLive() {
        if (owner == null) {
            return true;
        }
        var level = owner.getLevel();
        return !HbmNodeNet.isBadLink(owner) && level != null
                && com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, owner.getBlockPos())
                && level.getBlockEntity(owner.getBlockPos()) == owner;
    }
}
