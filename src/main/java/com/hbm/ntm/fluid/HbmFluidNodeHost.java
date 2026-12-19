package com.hbm.ntm.fluid;

public interface HbmFluidNodeHost {
    HbmFluidNode getFluidNode();

    /** Whether a missing node can be activated by a tick or a remote port. */
    default boolean canActivateFluidNode() {
        return true;
    }

    void refreshFluidNode();

    void removeFluidNode();
}
