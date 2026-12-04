package com.hbm.ntm.client;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

public final class ClientPanelData {
    private static final Map<ResourceLocation, PanelData> DATA = new HashMap<>();
    private static final List<ClientPanelDataListener> LISTENERS = new ArrayList<>();
    private static final Set<ResourceLocation> CONNECTION_PANELS = new HashSet<>();
    private static final List<ClientPanelDataListener> CONNECTION_LISTENERS = new ArrayList<>();

    public static void update(ResourceLocation panelType, int legacyType, CompoundTag tag) {
        boolean hasNbt = tag != null;
        CompoundTag safeTag = tag == null ? new CompoundTag() : tag.copy();
        DATA.put(panelType, new PanelData(legacyType, safeTag.copy(), hasNbt));
        for (ClientPanelDataListener listener : List.copyOf(LISTENERS)) {
            listener.onClientPanelData(panelType, legacyType, safeTag.copy());
        }
        for (ClientPanelDataListener listener : List.copyOf(CONNECTION_LISTENERS)) {
            listener.onClientPanelData(panelType, legacyType, safeTag.copy());
        }
    }

    public static Optional<PanelData> get(ResourceLocation panelType) {
        PanelData data = DATA.get(panelType);
        return data == null ? Optional.empty()
                : Optional.of(new PanelData(data.legacyType, data.data.copy(), data.hasNbt));
    }

    public static int panelCount() {
        return DATA.size();
    }

    public static void addListener(ClientPanelDataListener listener) {
        if (listener != null && !LISTENERS.contains(listener)) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(ClientPanelDataListener listener) {
        LISTENERS.remove(listener);
    }

    /** Server datapack metadata survives dimension changes, but never a disconnect. */
    public static void retainAcrossLevels(ResourceLocation panelType) {
        CONNECTION_PANELS.add(panelType);
    }

    public static void addConnectionListener(ClientPanelDataListener listener) {
        if (listener != null && !CONNECTION_LISTENERS.contains(listener)) {
            CONNECTION_LISTENERS.add(listener);
        }
    }

    public static void removeConnectionListener(ClientPanelDataListener listener) {
        CONNECTION_LISTENERS.remove(listener);
    }

    public static void clearLevelData() {
        DATA.keySet().removeIf(panel -> !CONNECTION_PANELS.contains(panel));
        LISTENERS.clear();
    }

    public static void clearListeners() {
        LISTENERS.clear();
        CONNECTION_LISTENERS.clear();
    }

    public static void clearAll() {
        DATA.clear();
        LISTENERS.clear();
        CONNECTION_LISTENERS.clear();
    }

    public record PanelData(int legacyType, CompoundTag data, boolean hasNbt) {
        public PanelData(int legacyType, CompoundTag data) {
            this(legacyType, data, true);
        }
    }

    private ClientPanelData() {
    }
}
