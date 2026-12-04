import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Standalone differential probe; compile once against the pre-refactor classes and run unchanged on both versions. */
public final class CompatibilityRegression {
    private static final MessageDigest DIGEST;
    private static int checks;

    static {
        try {
            DIGEST = MessageDigest.getInstance("SHA-256");
        } catch (Exception exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    private static void record(Object value) {
        DIGEST.update((String.valueOf(value) + "\n").getBytes(StandardCharsets.UTF_8));
        checks++;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        record(message);
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("--manual-model-baseline")) {
            manualModels(java.nio.file.Path.of(args[1]));
            return;
        }
        coordinates();
        notes();
        chat();
        pools();
        selectors();
        System.out.println("COMPATIBILITY_RESULT checks=" + checks + " sha256="
                + HexFormat.of().formatHex(DIGEST.digest()));
    }

    private static void coordinates() {
        Random random = new Random(0x314159265358979L);
        for (int i = 0; i < 512; i++) {
            int x = i < 4 ? new int[] {Integer.MIN_VALUE, -1, 0, Integer.MAX_VALUE}[i] : random.nextInt(6000) - 3000;
            int z = random.nextInt(6000) - 3000;
            int y = random.nextInt(512) - 256;
            var modern = new com.hbm.ntm.util.SubChunkKey(x, z, y);
            var legacy = new com.hbm.util.SubChunkKey(x, z, y);
            require(!modern.equals(legacy) && !legacy.equals(modern), "namespace equality domain");
            require(modern.equals(new com.hbm.ntm.util.SubChunkKey(x, z, y)), "modern coordinate equality");
            require(legacy.equals(new com.hbm.util.SubChunkKey(x, z, y)), "legacy coordinate equality");
            require(modern.hashCode() == legacy.hashCode(), "coordinate hash agreement");
            require(modern.update(x, z, y) == modern && legacy.update(x, z, y) == legacy, "fluent identity");
            require(!modern.equals(null) && !legacy.equals("key"), "unrelated key equality");
            record(modern.toString()); record(legacy.toString()); record(modern.hashCode());
            record(modern.getChunkXPos()); record(modern.getChunkZPos()); record(modern.getSectionY());
            record(modern.getSubY()); record(modern.getMinBlockX()); record(modern.getMinBlockY());
            record(modern.getMinBlockZ()); record(modern.getMaxBlockX()); record(modern.getMaxBlockY());
            record(modern.getMaxBlockZ()); record(modern.chunkLong()); record(modern.sectionLong());
            record(modern.getPos().toString()); record(modern.modernPos().toString()); record(modern.sectionPos().toString());
            record(modern.modern().toString()); record(legacy.modern().toString());
            BlockPos block = new BlockPos(x, y, z);
            record(com.hbm.ntm.util.SubChunkKey.ofBlock(block));
            record(com.hbm.util.SubChunkKey.ofBlock(block));
            record(modern.containsBlock(block)); record(legacy.containsBlock(block));
            var first = new BlockPos(x % 4096, y, z);
            var last = first.offset(17, 18, -17);
            record(com.hbm.ntm.util.SubChunkKey.betweenBlocks(first, last));
            record(com.hbm.util.SubChunkKey.betweenBlocks(first, last));
            modern.update(-x, -z, -y); legacy.update(-x, -z, -y);
            record(modern); record(legacy); record(modern.hashCode()); record(legacy.hashCode());
        }
        for (int i = 0; i < 32; i++) {
            int x = random.nextInt(100) - 50, z = random.nextInt(100) - 50;
            record(com.hbm.ntm.util.ChunkShapeHelper.getChunksAlongLineSegment(x, z, -x, -z, i / 4.0D));
            record(com.hbm.util.ChunkShapeHelper.getChunksAlongLineSegment(x, z, -x, -z, i / 4.0D));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void notes() throws Exception {
        for (String prefix : List.of("com.hbm.util.", "com.hbm.ntm.util.")) {
            Class<?> type = Class.forName(prefix + "NoteBuilder");
            Class<?> instrument = Class.forName(type.getName() + "$Instrument");
            Class<?> note = Class.forName(type.getName() + "$Note");
            Class<?> octave = Class.forName(type.getName() + "$Octave");
            Method add = type.getMethod("add", instrument, note, octave);
            Method translate = type.getMethod("translate", String.class);
            for (Object a : instrument.getEnumConstants()) for (Object b : note.getEnumConstants()) {
                Object builder = type.getMethod("start").invoke(null);
                for (Object c : octave.getEnumConstants()) require(add.invoke(builder, a, b, c) == builder, "note fluent identity");
                String beat = (String) type.getMethod("end").invoke(builder);
                record(beat);
                Object decoded = translate.invoke(null, beat);
                record(decoded.getClass().getName()); record(Array.getLength(decoded));
                for (int index = 0; index < Array.getLength(decoded); index++) {
                    Object tuple = Array.get(decoded, index);
                    record(tuple.getClass().getName());
                    for (var field : tuple.getClass().getFields()) record(field.get(tuple));
                }
            }
            for (String malformed : new String[] {null, "", "-", "--", "0:0:0-", "0:0:0:extra", "x:0:0", "0:99:0",
                    "0:0:-1", " 0:0:0", "0:0", "0:0:", "0:0:0--1:1:1", "999999999999999999999:0:0"}) {
                Object result = translate.invoke(null, malformed);
                record(malformed); record(result.getClass().getName()); record(Array.getLength(result));
            }
        }
    }

    private static void chat() {
        for (int i = 0; i < 64; i++) {
            ChatFormatting color = ChatFormatting.values()[i % ChatFormatting.values().length];
            var a = com.hbm.ntm.util.ChatBuilder.start("root " + i).next("sibling").color(color)
                    .nextTranslation("probe.translation", i).colorAll(ChatFormatting.RED);
            var b = com.hbm.util.ChatBuilder.start("root " + i).next("sibling").color(color)
                    .nextTranslation("probe.translation", i).colorAll(ChatFormatting.RED);
            record(Component.Serializer.toJson(a.flush())); record(Component.Serializer.toJson(b.flush()));
            require(a.flush() == a.flush() && b.flush() == b.flush(), "chat flush identity");
            record(Component.Serializer.toJson(com.hbm.ntm.util.ChatBuilder.startTranslation("probe.translation", i)
                    .next("tail").color(color).flush()));
            record(Component.Serializer.toJson(com.hbm.util.ChatBuilder.startTranslation("probe.translation", i)
                    .next("tail").color(color).flush()));
        }
    }

    private static void pools() {
        require((Object) com.hbm.util.MobUtil.slotPoolCommon != com.hbm.ntm.util.MobUtil.slotPoolCommon,
                "namespace equipment pools remain distinct");
        var old = com.hbm.util.MobUtil.createSlotPool(3, null);
        var modern = com.hbm.ntm.util.MobUtil.createSlotPool(3, null);
        require(old.size() == 1 && modern.size() == 1, "null equipment entries");
        record(old.get(0).getClass().getName()); record(modern.get(0).getClass().getName());
        record(old.get(0).itemWeight()); record(modern.get(0).itemWeight());
        require(com.hbm.util.MobUtil.createSlotPool(new Object[][] {null, {}, {"ignored", "weight"}}).isEmpty(),
                "malformed equipment pool entries");
        com.hbm.util.MobUtil.intializeMobPools(); com.hbm.ntm.util.MobUtil.intializeMobPools();
        record(com.hbm.util.MobUtil.slotPoolAdvRanged.size()); record(com.hbm.ntm.util.MobUtil.slotPoolAdvRanged.size());
    }

    private static java.lang.reflect.Field field(Class<?> type, String name) throws Exception {
        while (type != null) {
            try {
                var result = type.getDeclaredField(name);
                result.setAccessible(true);
                return result;
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws Exception {
        while (type != null) {
            try {
                var result = type.getDeclaredMethod(name, parameters);
                result.setAccessible(true);
                return result;
            } catch (NoSuchMethodException ignored) {
                type = type.getSuperclass();
            }
        }
        throw new NoSuchMethodException(name);
    }

    @SuppressWarnings("unchecked")
    private static void selectors() throws Exception {
        var unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        var unsafe = (sun.misc.Unsafe) unsafeField.get(null);
        String[] names = {"AssemblyFactory", "Assembly", "ChemicalFactory", "ChemicalPlant", "FusionPlasmaForge",
                "FusionTorus", "Precass", "Purex"};
        for (String name : names) {
            Class<?> type = Class.forName("com.hbm.ntm.client.screen." + name + "RecipeSelectorScreen");
            Object screen = unsafe.allocateInstance(type);
            require(!(Boolean) type.getMethod("isPauseScreen").invoke(screen),
                    "public selector method remains reflectively callable");
            List<com.hbm.ntm.recipe.GenericMachineRecipe> all = new java.util.ArrayList<>();
            field(type, "allRecipes").set(screen, all);
            field(type, "visibleRecipes").set(screen, new java.util.ArrayList<>());
            field(type, "selection").set(screen, "recipe-7");
            field(type, "leftPos").setInt(screen, 23);
            field(type, "topPos").setInt(screen, 37);
            // Only the extracted superclass stores this existing per-screen policy.
            try { field(type, "highlightHelp").setBoolean(screen, !name.startsWith("Fusion")); }
            catch (NoSuchFieldException ignored) { }
            ProbeGraphics graphics = (ProbeGraphics) unsafe.allocateInstance(ProbeGraphics.class);
            for (int count : new int[] {0, 1, 39, 40, 41, 47, 48, 49, 97}) {
                all.clear();
                for (int i = 0; i < count; i++) {
                    ProbeRecipe recipe = (ProbeRecipe) unsafe.allocateInstance(ProbeRecipe.class);
                    recipe.index = i;
                    all.add(recipe);
                }
                for (String filter : List.of("", "even", "recipe-7", "missing")) {
                    method(type, "regenerateRecipes", String.class).invoke(screen, filter);
                    var visible = (List<com.hbm.ntm.recipe.GenericMachineRecipe>) field(type, "visibleRecipes").get(screen);
                    record(name); record(count); record(filter);
                    record(visible.stream().map(com.hbm.ntm.recipe.GenericMachineRecipe::getInternalName).toList());
                    int maxPage = (Integer) method(type, "maxPage").invoke(screen);
                    record(maxPage);
                    require(field(type, "page").getInt(screen) == 0, "search resets page");
                    for (int page = 0; page <= maxPage + 1; page++) {
                        field(type, "page").setInt(screen, page);
                        for (double x : new double[] {6, 7, 7.9, 24, 25, 150.9, 151})
                            for (double y : new double[] {16, 17, 34, 35, 106.9, 107})
                                record(method(type, "hoveredRecipeIndex", double.class, double.class)
                                        .invoke(screen, x + 23, y + 37));
                        method(type, "renderRecipeIcons", net.minecraft.client.gui.GuiGraphics.class).invoke(screen, graphics);
                        for (int[] hover : new int[][] {{0, 0}, {153, 19}, {153, 37}, {153, 91}, {135, 109}, {9, 109}})
                            method(type, "renderHighlights", net.minecraft.client.gui.GuiGraphics.class, int.class, int.class)
                                    .invoke(screen, graphics, hover[0] + 23, hover[1] + 37);
                        for (double delta : new double[] {-1, 0, 1, -0.5D, 0.5D}) {
                            ((net.minecraft.client.gui.screens.Screen) screen).mouseScrolled(0, 0, delta);
                            record(field(type, "page").getInt(screen));
                        }
                    }
                }
            }
        }
    }

    private static final class ProbeRecipe extends com.hbm.ntm.recipe.GenericMachineRecipe {
        private int index;

        private ProbeRecipe() {
            super(null, null, "probe", 0, 0, List.of(), List.of(), List.of(), List.of(), List.of(),
                    null, false, null, null, null);
        }

        @Override public String getInternalName() { return "recipe-" + index; }
        @Override public net.minecraft.world.item.ItemStack getIcon() { return null; }
        @Override public boolean matchesSearch(String filter) {
            return filter.isEmpty() || (filter.equals("even") ? index % 2 == 0 : getInternalName().equals(filter));
        }
    }

    private static final class ProbeGraphics extends net.minecraft.client.gui.GuiGraphics {
        private ProbeGraphics() { super(null, (net.minecraft.client.renderer.MultiBufferSource.BufferSource) null); }

        @Override public void blit(net.minecraft.resources.ResourceLocation texture, int x, int y,
                int u, int v, int width, int height) {
            record(texture + ":" + x + ":" + y + ":" + u + ":" + v + ":" + width + ":" + height);
        }

        @Override public void renderItem(net.minecraft.world.item.ItemStack stack, int x, int y) {
            record("item:" + x + ":" + y);
        }
    }

    private static void manualModels(java.nio.file.Path baseline) throws Exception {
        var root = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(baseline)).getAsJsonObject();
        Class<?> provider = Class.forName("com.hbm.ntm.datagen.HbmItemModelProvider");
        Method hasManual = provider.getDeclaredMethod("hasManualItemModel", String.class);
        hasManual.setAccessible(true);
        String prefix = "assets/hbm_ntm_rebirth/models/item/";
        int checked = 0;
        for (String name : root.keySet()) {
            if (name.startsWith(prefix) && name.endsWith(".json")) {
                String id = name.substring(prefix.length(), name.length() - 5);
                require((Boolean) hasManual.invoke(null, id), "original manual model remains manual: " + id);
                checked++;
            }
        }
        require(!(Boolean) hasManual.invoke(null, "__nonexistent_dedup_probe__"), "missing model stays missing");
        System.out.println("MANUAL_MODEL_SOURCE_REGRESSION PASS: " + checked + " original item models remain manual.");
    }

}
