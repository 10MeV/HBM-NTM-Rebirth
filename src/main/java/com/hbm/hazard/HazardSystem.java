package com.hbm.hazard;

import com.hbm.ntm.recipe.LegacyOreDictionaryMappings;
import com.hbm.hazard.transformer.HazardTransformerBase;
import com.hbm.inventory.RecipesCommon.ComparableStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.AbstractCollection;
import java.util.AbstractList;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Legacy package facade for the 1.7.10 item hazard system.
 */
@Deprecated(forRemoval = false)
public final class HazardSystem {
    public static final HashMap<String, HazardData> oreMap = new LegacyOreMap();
    public static final HashMap<Item, HazardData> itemMap = new LegacyItemMap();
    public static final HashMap<ComparableStack, HazardData> stackMap = new LegacyStackMap();
    public static final HashSet<ComparableStack> stackBlacklist = new LegacyStackBlacklist();
    public static final HashSet<String> dictBlacklist = new LegacyDictBlacklist();

    public static final List<HazardTransformerBase> trafos = new AbstractList<>() {
        private final List<TransformerRegistration> backing = new ArrayList<>();

        @Override
        public HazardTransformerBase get(int index) {
            return backing.get(index).legacy();
        }

        @Override
        public int size() {
            return backing.size();
        }

        @Override
        public void add(int index, HazardTransformerBase element) {
            TransformerRegistration registration = TransformerRegistration.of(element);
            if (index < backing.size()) {
                com.hbm.ntm.radiation.HazardRegistry.registerTransformerBefore(registration.modern(), backing.get(index).modern());
            } else {
                com.hbm.ntm.radiation.HazardRegistry.registerTransformer(registration.modern());
            }
            backing.add(index, registration);
        }

        @Override
        public HazardTransformerBase set(int index, HazardTransformerBase element) {
            TransformerRegistration registration = TransformerRegistration.of(element);
            TransformerRegistration previous = backing.set(index, registration);
            com.hbm.ntm.radiation.HazardRegistry.replaceTransformer(previous.modern(), registration.modern());
            return previous.legacy();
        }

        @Override
        public HazardTransformerBase remove(int index) {
            TransformerRegistration removed = backing.remove(index);
            com.hbm.ntm.radiation.HazardRegistry.unregisterTransformer(removed.modern());
            return removed.legacy();
        }
    };

    public static void register(Object o, HazardData data) {
        if (o instanceof String oreName) {
            oreMap.put(oreName, data);
        } else if (o instanceof TagKey<?> tag) {
            registerTag(tag, data);
        } else if (o instanceof Item item) {
            itemMap.put(item, data);
        } else if (o instanceof Block block) {
            itemMap.put(block.asItem(), data);
        } else if (o instanceof ItemStack stack) {
            stackMap.put(new ComparableStack(stack), data);
        } else if (o instanceof ComparableStack stack) {
            stackMap.put(stack, data);
        }
    }

    public static void blacklist(Object o) {
        if (o instanceof String oreName) {
            dictBlacklist.add(oreName);
        } else if (o instanceof TagKey<?> tag) {
            blacklistTag(tag);
        } else if (o instanceof ItemStack stack) {
            stackBlacklist.add(new ComparableStack(stack).makeSingular());
        } else if (o instanceof ComparableStack stack) {
            stackBlacklist.add(stack);
        }
    }

    @SuppressWarnings("unchecked")
    private static void registerTag(TagKey<?> tag, HazardData data) {
        com.hbm.ntm.radiation.HazardRegistry.registerTag((TagKey<Item>) tag, data);
    }

    @SuppressWarnings("unchecked")
    private static void blacklistTag(TagKey<?> tag) {
        com.hbm.ntm.radiation.HazardRegistry.blacklist((TagKey<Item>) tag);
    }

    public static boolean isItemBlacklisted(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ComparableStack comp = new ComparableStack(stack).makeSingular();
        if (stackBlacklist.contains(comp)) {
            return true;
        }
        // Tags can be unloaded or replaced. Only explicit stack bans belong in stackBlacklist.
        return com.hbm.ntm.radiation.HazardRegistry.isBlacklisted(stack);
    }

    public static List<HazardEntry> getHazardsFromStack(ItemStack stack) {
        if (isItemBlacklisted(stack)) {
            return new ArrayList<>();
        }

        List<HazardEntry> entries = new ArrayList<>();
        for (com.hbm.ntm.radiation.HazardEntry entry : com.hbm.ntm.radiation.HazardRegistry.getHazards(stack)) {
            entries.add(HazardEntry.fromModern(entry));
        }
        return entries;
    }

    public static float getHazardLevelFromStack(ItemStack stack, com.hbm.hazard.type.HazardTypeBase hazard) {
        for (HazardEntry entry : getHazardsFromStack(stack)) {
            if (entry.type == hazard) {
                return entry.modifiedLevel(stack, null);
            }
        }
        return 0.0F;
    }

    public static void applyHazards(ItemStack stack, LivingEntity entity) {
        for (HazardEntry hazard : getHazardsFromStack(stack)) {
            hazard.applyHazard(stack, entity);
        }
    }

    public static void updatePlayerInventory(Player player) {
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            ItemStack stack = player.getInventory().items.get(i);
            applyHazards(stack, player);
            if (stack.isEmpty()) {
                player.getInventory().items.set(i, ItemStack.EMPTY);
            }
        }
        for (ItemStack stack : player.getInventory().armor) {
            applyHazards(stack, player);
        }
    }

    public static void updateLivingInventory(LivingEntity entity) {
        applyHazards(entity.getItemBySlot(EquipmentSlot.MAINHAND), entity);
        applyHazards(entity.getItemBySlot(EquipmentSlot.FEET), entity);
        applyHazards(entity.getItemBySlot(EquipmentSlot.LEGS), entity);
        applyHazards(entity.getItemBySlot(EquipmentSlot.CHEST), entity);
        applyHazards(entity.getItemBySlot(EquipmentSlot.HEAD), entity);
    }

    public static void updateDroppedItem(ItemEntity entity) {
        ItemStack stack = entity.getItem();
        if (entity.isRemoved() || stack.isEmpty()) {
            return;
        }
        for (HazardEntry entry : getHazardsFromStack(stack)) {
            entry.type.updateEntity(entity, entry.modifiedLevel(stack, null));
        }
    }

    public static void addFullTooltip(ItemStack stack, Player player, List<Component> list) {
        for (HazardEntry hazard : getHazardsFromStack(stack)) {
            hazard.type.addHazardInformation(player, list, hazard.baseLevel, stack, hazard.mods);
        }
    }

    public static void clearLegacyMirrors() {
        ((LegacyOreMap) oreMap).replaceMirror(Map.of());
        ((LegacyItemMap) itemMap).replaceMirror(Map.of());
        ((LegacyStackMap) stackMap).replaceMirror(Map.of());
        ((LegacyStackBlacklist) stackBlacklist).replaceMirror(Set.of());
        ((LegacyDictBlacklist) dictBlacklist).replaceMirror(Set.of());
    }

    public static com.hbm.ntm.radiation.HazardData mirrorTag(TagKey<Item> tag, com.hbm.ntm.radiation.HazardData data) {
        HazardData legacy = toLegacyData(data);
        for (String oreName : LegacyOreDictionaryMappings.legacyHazardNamesForTag(tag.location())) {
            ((LegacyOreMap) oreMap).mirrorPut(oreName, legacy);
        }
        return legacy;
    }

    public static void unmirrorTag(TagKey<Item> tag) {
        for (String oreName : LegacyOreDictionaryMappings.legacyHazardNamesForTag(tag.location())) {
            ((LegacyOreMap) oreMap).mirrorRemove(oreName);
        }
    }

    public static com.hbm.ntm.radiation.HazardData mirrorItem(Item item, com.hbm.ntm.radiation.HazardData data) {
        HazardData legacy = toLegacyData(data);
        ((LegacyItemMap) itemMap).mirrorPut(item, legacy);
        return legacy;
    }

    public static void unmirrorItem(Item item) {
        ((LegacyItemMap) itemMap).mirrorRemove(item);
    }

    public static com.hbm.ntm.radiation.HazardData mirrorStack(ItemStack stack, com.hbm.ntm.radiation.HazardData data) {
        HazardData legacy = toLegacyData(data);
        // Runtime keys are item + damage. Legacy lookups always make the key singular.
        ((LegacyStackMap) stackMap).mirrorPut(new ComparableStack(stack).makeSingular(), legacy);
        return legacy;
    }

    public static void unmirrorStack(ItemStack stack) {
        ((LegacyStackMap) stackMap).mirrorRemove(new ComparableStack(stack).makeSingular());
    }

    public static void mirrorTagBlacklist(TagKey<Item> tag) {
        for (String oreName : LegacyOreDictionaryMappings.legacyHazardNamesForTag(tag.location())) {
            ((LegacyDictBlacklist) dictBlacklist).mirrorAdd(oreName);
        }
    }

    public static void unmirrorTagBlacklist(TagKey<Item> tag) {
        for (String oreName : LegacyOreDictionaryMappings.legacyHazardNamesForTag(tag.location())) {
            ((LegacyDictBlacklist) dictBlacklist).mirrorRemove(oreName);
        }
    }

    public static void mirrorStackBlacklist(ItemStack stack) {
        ((LegacyStackBlacklist) stackBlacklist).mirrorAdd(new ComparableStack(stack).makeSingular());
    }

    public static void unmirrorStackBlacklist(ItemStack stack) {
        ((LegacyStackBlacklist) stackBlacklist).mirrorRemove(new ComparableStack(stack).makeSingular());
    }

    private static HazardData toLegacyData(com.hbm.ntm.radiation.HazardData data) {
        if (data instanceof HazardData legacy) {
            return legacy;
        }
        HazardData legacy = new HazardData()
                .setMutex(data.mutexBits())
                .setOverrides(data.overrides());
        for (com.hbm.ntm.radiation.HazardEntry entry : data.entries()) {
            legacy.addEntry(HazardEntry.fromModern(entry));
        }
        return legacy;
    }

    private record TransformerRegistration(HazardTransformerBase legacy, com.hbm.ntm.radiation.HazardTransformer modern) {
        private static TransformerRegistration of(HazardTransformerBase legacy) {
            return new TransformerRegistration(legacy, legacy.toModern());
        }
    }

    private static TagKey<Item> legacyTag(String oreName) {
        ResourceLocation id = LegacyOreDictionaryMappings.itemTagId(oreName);
        return TagKey.create(Registries.ITEM, id);
    }

    private static ComparableStack singularCopy(ComparableStack stack) {
        return stack == null ? null : stack.copy().makeSingular();
    }

    private static ItemStack runtimeStack(ComparableStack stack) {
        ComparableStack singular = singularCopy(stack);
        return singular == null ? ItemStack.EMPTY : singular.toStack();
    }

    private static boolean isRuntimeStackKey(ComparableStack stack) {
        return stack != null && stack.stacksize == 1 && !runtimeStack(stack).isEmpty();
    }

    private static void registerRuntimeStack(ComparableStack stack, HazardData data) {
        if (isRuntimeStackKey(stack)) {
            com.hbm.ntm.radiation.HazardRegistry.registerStack(runtimeStack(stack), data);
        }
    }

    private static void removeRuntimeStack(ComparableStack stack) {
        if (isRuntimeStackKey(stack)) {
            com.hbm.ntm.radiation.HazardRegistry.removeStack(runtimeStack(stack));
        }
    }

    private static void blacklistRuntimeStack(ComparableStack stack) {
        ComparableStack singular = singularCopy(stack);
        if (singular != null) {
            com.hbm.ntm.radiation.HazardRegistry.blacklist(runtimeStack(singular));
        }
    }

    private static void unblacklistRuntimeStack(ComparableStack stack) {
        ComparableStack singular = singularCopy(stack);
        if (singular != null) {
            com.hbm.ntm.radiation.HazardRegistry.unblacklist(runtimeStack(singular));
        }
    }

    // One Forge tag can mirror several names (nugget/tiny, plateTriple/plateCast).
    // Removing any one also removes its siblings. Walk a snapshot of the handles,
    // but read live values and skip handles already retired by the last removal.
    private static <T> Iterator<T> aliasIterator(Iterator<T> source, Predicate<T> present, Consumer<T> remove) {
        List<T> snapshot = new ArrayList<>();
        source.forEachRemaining(snapshot::add);
        return new Iterator<>() {
            private int index;
            private T current;

            @Override
            public boolean hasNext() {
                while (index < snapshot.size() && !present.test(snapshot.get(index))) index++;
                return index < snapshot.size();
            }

            @Override
            public T next() {
                if (!hasNext()) throw new NoSuchElementException();
                return current = snapshot.get(index++);
            }

            @Override
            public void remove() {
                if (current == null) throw new IllegalStateException();
                remove.accept(current);
                current = null;
            }
        };
    }

    private static <K> Set<Entry<K, HazardData>> liveHazardEntrySet(LegacyHazardMap<K> map) {
        return new AbstractSet<>() {
            @Override
            public Iterator<Entry<K, HazardData>> iterator() {
                Iterator<Entry<K, HazardData>> iterator = map.mirrorIterator();
                return new Iterator<>() {
                    private Entry<K, HazardData> current;

                    @Override
                    public boolean hasNext() {
                        return iterator.hasNext();
                    }

                    @Override
                    public Entry<K, HazardData> next() {
                        current = iterator.next();
                        return new LiveHazardEntry<>(current, map::registerRuntime);
                    }

                    @Override
                    public void remove() {
                        K key = current == null ? null : current.getKey();
                        iterator.remove();
                        if (current != null) {
                            map.removeRuntime(key);
                        }
                    }
                };
            }

            @Override
            public int size() {
                return map.size();
            }
        };
    }

    private static final class LiveHazardEntry<K> implements Entry<K, HazardData> {
        private final Entry<K, HazardData> delegate;
        private final BiConsumer<K, HazardData> registerRuntime;

        private LiveHazardEntry(Entry<K, HazardData> delegate, BiConsumer<K, HazardData> registerRuntime) {
            this.delegate = delegate;
            this.registerRuntime = registerRuntime;
        }

        @Override
        public K getKey() {
            return delegate.getKey();
        }

        @Override
        public HazardData getValue() {
            return delegate.getValue();
        }

        @Override
        public HazardData setValue(HazardData value) {
            HazardData previous = delegate.setValue(value);
            registerRuntime.accept(delegate.getKey(), value);
            return previous;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof Entry<?, ?> other)) {
                return false;
            }
            return Objects.equals(getKey(), other.getKey()) && Objects.equals(getValue(), other.getValue());
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(getKey()) ^ Objects.hashCode(getValue());
        }

        @Override
        public String toString() {
            return getKey() + "=" + getValue();
        }
    }

    private abstract static class LegacyHazardMap<K> extends HashMap<K, HazardData> {
        void mirrorPut(K key, HazardData value) {
            super.put(key, value);
        }

        void mirrorRemove(K key) {
            super.remove(key);
        }

        Iterator<Entry<K, HazardData>> mirrorIterator() {
            return super.entrySet().iterator();
        }

        void replaceMirror(Map<K, HazardData> mirror) {
            super.clear();
            super.putAll(mirror);
        }

        protected abstract void registerRuntime(K key, HazardData value);

        protected abstract void removeRuntime(K key);

        @Override
        public HazardData put(K key, HazardData value) {
            HazardData previous = super.put(key, value);
            registerRuntime(key, value);
            return previous;
        }

        @Override
        public void putAll(Map<? extends K, ? extends HazardData> map) {
            for (Entry<? extends K, ? extends HazardData> entry : map.entrySet()) {
                put(entry.getKey(), entry.getValue());
            }
        }

        // HashMap implements these operations directly on its nodes, bypassing put/remove.
        @Override
        public HazardData putIfAbsent(K key, HazardData value) {
            HazardData current = get(key);
            return current == null ? put(key, value) : current;
        }

        @Override
        public boolean remove(Object key, Object value) {
            if (!containsKey(key) || !Objects.equals(get(key), value)) return false;
            remove(key);
            return true;
        }

        @Override
        public HazardData replace(K key, HazardData value) {
            return containsKey(key) ? put(key, value) : null;
        }

        @Override
        public boolean replace(K key, HazardData oldValue, HazardData newValue) {
            if (!containsKey(key) || !Objects.equals(get(key), oldValue)) return false;
            put(key, newValue);
            return true;
        }

        @Override
        public void replaceAll(BiFunction<? super K, ? super HazardData, ? extends HazardData> function) {
            Objects.requireNonNull(function);
            // Writes mirror into sibling aliases. Evaluate every key against the original
            // value first, and don't let an unchanged alias undo another key's update.
            Map<K, HazardData> replacements = new LinkedHashMap<>();
            super.forEach((key, current) -> {
                HazardData replacement = function.apply(key, current);
                if (replacement != current) replacements.put(key, replacement);
            });
            putAll(replacements);
        }

        @Override
        public HazardData computeIfAbsent(K key, Function<? super K, ? extends HazardData> function) {
            return syncResult(key, get(key), super.computeIfAbsent(key, function));
        }

        @Override
        public HazardData computeIfPresent(K key, BiFunction<? super K, ? super HazardData, ? extends HazardData> function) {
            return syncResult(key, get(key), super.computeIfPresent(key, function));
        }

        @Override
        public HazardData compute(K key, BiFunction<? super K, ? super HazardData, ? extends HazardData> function) {
            return syncResult(key, get(key), super.compute(key, function));
        }

        @Override
        public HazardData merge(K key, HazardData value, BiFunction<? super HazardData, ? super HazardData, ? extends HazardData> function) {
            return syncResult(key, get(key), super.merge(key, value, function));
        }

        private HazardData syncResult(K key, HazardData previous, HazardData current) {
            if (current != previous) {
                if (current == null) removeRuntime(key);
                else registerRuntime(key, current);
            }
            return current;
        }

        @Override
        @SuppressWarnings("unchecked")
        public HazardData remove(Object key) {
            boolean hadKey = super.containsKey(key);
            HazardData previous = super.remove(key);
            if (hadKey) {
                removeRuntime((K) key);
            }
            return previous;
        }

        @Override
        public void clear() {
            for (K key : new ArrayList<>(super.keySet())) {
                remove(key);
            }
        }

        @Override
        public Set<Entry<K, HazardData>> entrySet() {
            return liveHazardEntrySet(this);
        }

        @Override
        public Set<K> keySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<K> iterator() {
                    Iterator<Entry<K, HazardData>> iterator = LegacyHazardMap.this.entrySet().iterator();
                    return new Iterator<>() {
                        @Override
                        public boolean hasNext() {
                            return iterator.hasNext();
                        }

                        @Override
                        public K next() {
                            return iterator.next().getKey();
                        }

                        @Override
                        public void remove() {
                            iterator.remove();
                        }
                    };
                }

                @Override
                public int size() {
                    return LegacyHazardMap.this.size();
                }

                @Override
                public boolean contains(Object value) {
                    return LegacyHazardMap.this.containsKey(value);
                }

                @Override
                public boolean remove(Object value) {
                    boolean hadKey = LegacyHazardMap.this.containsKey(value);
                    LegacyHazardMap.this.remove(value);
                    return hadKey;
                }

                @Override
                public void clear() {
                    LegacyHazardMap.this.clear();
                }
            };
        }

        @Override
        public Collection<HazardData> values() {
            return new AbstractCollection<>() {
                @Override
                public Iterator<HazardData> iterator() {
                    Iterator<Entry<K, HazardData>> iterator = LegacyHazardMap.this.entrySet().iterator();
                    return new Iterator<>() {
                        @Override
                        public boolean hasNext() {
                            return iterator.hasNext();
                        }

                        @Override
                        public HazardData next() {
                            return iterator.next().getValue();
                        }

                        @Override
                        public void remove() {
                            iterator.remove();
                        }
                    };
                }

                @Override
                public int size() {
                    return LegacyHazardMap.this.size();
                }

                @Override
                public boolean contains(Object value) {
                    return LegacyHazardMap.this.containsValue(value);
                }

                @Override
                public void clear() {
                    LegacyHazardMap.this.clear();
                }
            };
        }

        @Override
        public Object clone() {
            return new HashMap<>(this);
        }
    }

    private static final class LegacyOreMap extends LegacyHazardMap<String> {
        @Override
        Iterator<Entry<String, HazardData>> mirrorIterator() {
            return aliasIterator(super.mirrorIterator(), entry -> containsKey(entry.getKey()),
                    entry -> mirrorRemove(entry.getKey()));
        }

        @Override
        protected void registerRuntime(String oreName, HazardData data) {
            com.hbm.ntm.radiation.HazardRegistry.registerTag(legacyTag(oreName), data);
        }

        @Override
        protected void removeRuntime(String oreName) {
            com.hbm.ntm.radiation.HazardRegistry.removeTag(legacyTag(oreName));
        }
    }

    private static final class LegacyItemMap extends LegacyHazardMap<Item> {
        @Override
        protected void registerRuntime(Item item, HazardData data) {
            com.hbm.ntm.radiation.HazardRegistry.register(item, data);
        }

        @Override
        protected void removeRuntime(Item item) {
            com.hbm.ntm.radiation.HazardRegistry.remove(item);
        }
    }

    private static final class LegacyStackMap extends LegacyHazardMap<ComparableStack> {
        @Override
        void mirrorPut(ComparableStack key, HazardData value) {
            super.mirrorPut(key == null ? null : key.copy(), value);
        }

        @Override
        protected void registerRuntime(ComparableStack stack, HazardData data) {
            registerRuntimeStack(stack, data);
        }

        @Override
        protected void removeRuntime(ComparableStack stack) {
            removeRuntimeStack(stack);
        }
    }

    private static final class LegacyStackBlacklist extends HashSet<ComparableStack> {
        void mirrorAdd(ComparableStack stack) {
            super.add(singularCopy(stack));
        }

        void mirrorRemove(ComparableStack stack) {
            super.remove(singularCopy(stack));
        }

        void replaceMirror(Set<ComparableStack> mirror) {
            super.clear();
            super.addAll(mirror);
        }

        @Override
        public boolean add(ComparableStack stack) {
            ComparableStack singular = singularCopy(stack);
            boolean added = super.add(singular);
            blacklistRuntimeStack(singular);
            return added;
        }

        @Override
        public boolean remove(Object value) {
            if (!(value instanceof ComparableStack stack)) {
                return false;
            }
            ComparableStack singular = singularCopy(stack);
            boolean removed = super.remove(singular);
            unblacklistRuntimeStack(singular);
            return removed;
        }

        @Override
        public boolean contains(Object value) {
            return value instanceof ComparableStack stack && super.contains(singularCopy(stack));
        }

        @Override
        public Iterator<ComparableStack> iterator() {
            Iterator<ComparableStack> iterator = super.iterator();
            return new Iterator<>() {
                private ComparableStack current;

                @Override
                public boolean hasNext() {
                    return iterator.hasNext();
                }

                @Override
                public ComparableStack next() {
                    current = iterator.next();
                    return current;
                }

                @Override
                public void remove() {
                    iterator.remove();
                    if (current != null) {
                        unblacklistRuntimeStack(current);
                    }
                }
            };
        }

        @Override
        public void clear() {
            for (ComparableStack stack : new ArrayList<>(this)) {
                remove(stack);
            }
        }

        @Override
        public Object clone() {
            return new HashSet<>(this);
        }
    }

    private static final class LegacyDictBlacklist extends HashSet<String> {
        void mirrorAdd(String oreName) {
            if (oreName != null) {
                super.add(oreName);
            }
        }

        void mirrorRemove(String oreName) {
            super.remove(oreName);
        }

        void replaceMirror(Set<String> mirror) {
            super.clear();
            super.addAll(mirror);
        }

        @Override
        public boolean add(String oreName) {
            if (oreName == null) {
                return false;
            }
            boolean added = super.add(oreName);
            com.hbm.ntm.radiation.HazardRegistry.blacklist(legacyTag(oreName));
            return added;
        }

        @Override
        public boolean remove(Object value) {
            if (!(value instanceof String oreName)) {
                return false;
            }
            boolean removed = super.remove(oreName);
            com.hbm.ntm.radiation.HazardRegistry.unblacklist(legacyTag(oreName));
            return removed;
        }

        @Override
        public Iterator<String> iterator() {
            return aliasIterator(super.iterator(), this::contains, this::remove);
        }

        @Override
        public void clear() {
            for (String oreName : new ArrayList<>(this)) {
                remove(oreName);
            }
        }

        @Override
        public Object clone() {
            return new HashSet<>(this);
        }
    }

    private HazardSystem() {
    }
}
