package com.hbm.ntm.compat;

import com.hbm.ntm.HbmNtm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import java.lang.reflect.Method;
import java.util.Optional;

/** Read-only access to carried storage, before upgrades combine nested inventories. */
public final class CarriedContainerInventory {
    private static final ClassValue<Optional<BackpackAccess>> BACKPACK_ACCESS = new ClassValue<>() {
        @Override
        protected Optional<BackpackAccess> computeValue(Class<?> type) {
            boolean backpack = false;
            for (Class<?> parent = type; parent != null; parent = parent.getSuperclass()) {
                if (parent.getName().equals("net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackItem")) {
                    backpack = true;
                    break;
                }
            }
            if (!backpack) {
                return Optional.empty();
            }
            try {
                ClassLoader loader = type.getClassLoader();
                Class<?> capabilityApi = Class.forName(
                        "net.p3pp3rf1y.sophisticatedbackpacks.api.CapabilityBackpackWrapper", false, loader);
                Class<?> storageApi = Class.forName(
                        "net.p3pp3rf1y.sophisticatedcore.api.IStorageWrapper", false, loader);
                Capability<?> capability = (Capability<?>) capabilityApi.getMethod("getCapabilityInstance").invoke(null);
                return Optional.of(new BackpackAccess(capability, storageApi.getMethod("getInventoryHandler")));
            } catch (ReflectiveOperationException | LinkageError exception) {
                HbmNtm.LOGGER.warn("Cannot resolve raw backpack inventory API for {}; skipping its contents", type.getName(), exception);
                return Optional.of(new BackpackAccess(null, null));
            }
        }
    };

    public static IItemHandler get(ItemStack stack) {
        BackpackAccess access = BACKPACK_ACCESS.get(stack.getItem().getClass()).orElse(null);
        if (access != null) {
            if (access.capability() == null) {
                return null;
            }
            Object wrapper = stack.getCapability(access.capability()).resolve().orElse(null);
            if (wrapper != null) {
                try {
                    return (IItemHandler) access.getInventory().invoke(wrapper);
                } catch (ReflectiveOperationException exception) {
                    // Preserve gameplay when an optional mod's implementation changes.
                    HbmNtm.LOGGER.debug("Cannot read raw backpack inventory", exception);
                }
            }
            // Do not substitute a combined/upgrade inventory when the raw
            // public API is unavailable, or inspect the mod's private storage.
            return null;
        }
        return stack.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
    }

    private record BackpackAccess(Capability<?> capability, Method getInventory) {
    }

    private CarriedContainerInventory() {
    }
}
