package com.hbm.ntm.cleanroom;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.HbmNtm;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** External per-recipe requirements, following the space fork's machine ->
 * environment query -> canProcess contract, without importing vacuum gameplay. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class CleanroomRecipeRules extends SimpleJsonResourceReloadListener {
    private static volatile RuleIndex rules = new RuleIndex(Map.of());
    public CleanroomRecipeRules() { super(new Gson(), "cleanroom/recipe_requirements"); }

    @SubscribeEvent public static void register(AddReloadListenerEvent event) {
        event.addListener(new CleanroomRecipeRules());
    }

    public record Rule(Set<ResourceLocation> recipes, Set<ResourceLocation> machines) {
        public Rule { recipes = Set.copyOf(recipes); machines = Set.copyOf(machines); }
        public boolean matches(ResourceLocation recipe, ResourceLocation machine) {
            return recipes.contains(recipe) && (machines.isEmpty() || machine != null && machines.contains(machine));
        }
    }

    /** One immutable publication keeps reloads transactional and query cost
     * independent of the number of unrelated recipe requirements. */
    private record Requirement(boolean anyMachine, Set<ResourceLocation> machines) { }
    private record RuleIndex(Map<ResourceLocation, Requirement> recipes) { }
    private static final class RequirementBuilder {
        boolean anyMachine;
        final Set<ResourceLocation> machines = new HashSet<>();
    }

    public static Rule parse(JsonObject json) {
        Set<ResourceLocation> recipes = ids(json, "recipes");
        if (recipes.isEmpty()) throw new JsonSyntaxException("Cleanroom requirement needs at least one recipe ID");
        return new Rule(recipes, ids(json, "machines"));
    }

    private static Set<ResourceLocation> ids(JsonObject json, String field) {
        Set<ResourceLocation> result = new HashSet<>();
        if (json.has(field)) {
            for (JsonElement element : GsonHelper.getAsJsonArray(json, field)) {
                if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString())
                    throw new JsonSyntaxException("Expected a string " + field + " ID: " + element);
                ResourceLocation id = ResourceLocation.tryParse(element.getAsString());
                if (id == null || id.getPath().isEmpty()) throw new JsonSyntaxException("Invalid " + field + " ID: " + element);
                result.add(id);
            }
        }
        return result;
    }

    @Override protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, RequirementBuilder> builders = new java.util.HashMap<>();
        // Reject malformed requirements rather than silently allowing their recipes.
        for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
            try {
                Rule rule = parse(entry.getValue().getAsJsonObject());
                for (ResourceLocation recipe : rule.recipes()) {
                    RequirementBuilder builder = builders.computeIfAbsent(recipe, ignored -> new RequirementBuilder());
                    builder.anyMachine |= rule.machines().isEmpty();
                    builder.machines.addAll(rule.machines());
                }
            }
            catch (RuntimeException exception) { throw new JsonSyntaxException("Invalid cleanroom rule " + entry.getKey(), exception); }
        }
        Map<ResourceLocation, Requirement> indexed = new java.util.HashMap<>();
        builders.forEach((recipe, builder) -> indexed.put(recipe,
                new Requirement(builder.anyMachine, Set.copyOf(builder.machines))));
        rules = new RuleIndex(Map.copyOf(indexed));
    }

    public static boolean required(Recipe<?> recipe, net.minecraft.world.level.block.state.BlockState machine) {
        if (recipe instanceof CleanroomRecipeRequirement demand && demand.requiresCleanroom()) return true;
        Requirement requirement = rules.recipes().get(recipe.getId());
        if (requirement == null) return false;
        if (machine == null || requirement.anyMachine()) return true;
        ResourceLocation machineId = ForgeRegistries.BLOCKS.getKey(machine.getBlock());
        // Without a machine position, a matching scoped requirement must not
        // become an accidental bypass through the legacy runtime overload.
        return machineId == null || requirement.machines().contains(machineId);
    }

    public static boolean permits(BlockEntity machine, Recipe<?> recipe) {
        return recipe != null && CleanroomEnvironment.permits(machine, required(recipe, machine == null ? null : machine.getBlockState()));
    }

    public static boolean permits(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos, Recipe<?> recipe) {
        if (recipe == null) return false;
        // Ordinary recipes need no world access. Resolve scoped rules only on the server thread.
        if (!required(recipe, null)) return true;
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !server.getServer().isSameThread()
                || pos == null || !server.hasChunkAt(pos)) return false;
        return CleanroomEnvironment.permits(server, pos, required(recipe, server.getBlockState(pos)));
    }
}
