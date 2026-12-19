package com.hbm.ntm.util;

import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.util.NonNullConsumer;

/** Bounded, weak forwarding of capability invalidation, including older Forge-compatible loaders. */
public final class CapabilityInvalidation {
    // A dispatcher never holds its source, downstream view, or owning block entity strongly.
    private static final Map<LazyOptional<?>, Dispatcher<?>> SOURCES = new WeakHashMap<>();

    private CapabilityInvalidation() {}

    /** Retire this owned view with its source. The cleanup runs once, on either retirement path. */
    public static <T> void forward(LazyOptional<T> source, LazyOptional<T> view, Runnable cleanup) {
        Binding<T> binding = new Binding<>(view, cleanup);
        // The live downstream optional owns the binding. A weak source subscription alone
        // would allow a live connection to lose its invalidation notification after GC.
        view.addListener(binding);
        if (binding.retired) return;
        binding.attach(dispatcher(source));
    }

    @SuppressWarnings("unchecked")
    private static <T> Dispatcher<T> dispatcher(LazyOptional<T> source) {
        synchronized (SOURCES) {
            Dispatcher<T> dispatcher = (Dispatcher<T>) SOURCES.get(source);
            if (dispatcher == null) {
                dispatcher = new Dispatcher<>();
                SOURCES.put(source, dispatcher);
                // Only the long-standing addListener API is required. Older loaders
                // have no removeListener, so keep just this one dispatcher per source.
                source.addListener(dispatcher);
            }
            return dispatcher;
        }
    }

    private static final class Dispatcher<T> implements NonNullConsumer<LazyOptional<T>> {
        private final ReferenceQueue<Binding<T>> collected = new ReferenceQueue<>();
        private final Set<WeakReference<Binding<T>>> bindings = new HashSet<>();
        private boolean invalidated;

        private synchronized boolean add(Binding<T> binding, WeakReference<Binding<T>> reference) {
            for (var stale = collected.poll(); stale != null; stale = collected.poll()) {
                bindings.remove(stale);
            }
            if (invalidated) return false;
            if (!binding.retired) bindings.add(reference);
            return true;
        }

        private synchronized void remove(WeakReference<Binding<T>> binding) {
            bindings.remove(binding);
        }

        @Override
        public void accept(LazyOptional<T> source) {
            ArrayList<WeakReference<Binding<T>>> snapshot;
            synchronized (this) {
                invalidated = true;
                snapshot = new ArrayList<>(bindings);
                bindings.clear();
            }
            synchronized (SOURCES) {
                SOURCES.remove(source, this);
            }
            // A listener may request new capabilities. Neither mutate the current
            // snapshot nor let retirement of an old view remove its replacement.
            for (var reference : snapshot) {
                Binding<T> binding = reference.get();
                if (binding != null) binding.invalidate();
            }
        }
    }

    private static final class Binding<T> implements NonNullConsumer<LazyOptional<T>> {
        private final WeakReference<LazyOptional<T>> view;
        private Runnable cleanup;
        private Dispatcher<T> dispatcher;
        private WeakReference<Binding<T>> reference;
        private volatile boolean retired;

        private Binding(LazyOptional<T> view, Runnable cleanup) {
            this.view = new WeakReference<>(view);
            this.cleanup = cleanup;
        }

        private void attach(Dispatcher<T> dispatcher) {
            WeakReference<Binding<T>> reference;
            synchronized (this) {
                if (retired) return;
                this.dispatcher = dispatcher;
                this.reference = reference = new WeakReference<>(this, dispatcher.collected);
            }
            if (!dispatcher.add(this, reference)) invalidate();
        }

        private void invalidate() {
            LazyOptional<T> current = view.get();
            if (current != null) current.invalidate();
        }

        @Override
        public void accept(LazyOptional<T> ignored) {
            Dispatcher<T> previous;
            WeakReference<Binding<T>> registration;
            Runnable callback;
            synchronized (this) {
                if (retired) return;
                retired = true;
                previous = dispatcher;
                registration = reference;
                callback = cleanup;
                dispatcher = null;
                reference = null;
                cleanup = null;
                view.clear();
            }
            if (previous != null) previous.remove(registration);
            callback.run();
        }
    }
}
