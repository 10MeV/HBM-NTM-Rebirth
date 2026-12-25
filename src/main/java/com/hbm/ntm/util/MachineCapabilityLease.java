package com.hbm.ntm.util;

import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraftforge.common.util.LazyOptional;

/** Binds a resolved view to its original optional, including during invalidation callbacks. */
public final class MachineCapabilityLease {
    private MachineCapabilityLease() { }

    public static <T> LazyOptional<T> create(Function<BooleanSupplier, T> factory) {
        var lease = new Lease<T>();
        lease.optional = LazyOptional.of(() -> factory.apply(lease::isAvailable));
        return lease.optional;
    }

    private static final class Lease<T> {
        private LazyOptional<T> optional;

        private boolean isAvailable() {
            // A retired optional stays invalid even if its owner later publishes a new one.
            return optional != null && optional.isPresent();
        }
    }
}
