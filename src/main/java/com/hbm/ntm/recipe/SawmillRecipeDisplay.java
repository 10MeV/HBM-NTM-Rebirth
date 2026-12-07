package com.hbm.ntm.recipe;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.itempool.HbmItemPoolDisplaySync;
import com.hbm.ntm.registry.ModBlocks;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** Current server recipe and loot data, projected through the existing panel sync. */
public final class SawmillRecipeDisplay {
    public static CompoundTag snapshot(MinecraftServer server) {
        var level = server.overworld(); var rows = new ListTag(); var seen = new HashSet<String>();
        var omitted = new HashSet<net.minecraft.resources.ResourceLocation>();
        for (var recipe : SawmillRecipeRuntime.recipes(level)) for (var input : recipe.input().displayStacks()) {
            if (!seen.add(input.save(new CompoundTag()).toString())) continue;
            var match = SawmillRecipeRuntime.find(level, input);
            if (match.isEmpty()) continue;
            var selected = match.get(); var output = selected.output(); ListTag bonuses = new ListTag();
            try {
                if (selected.recipe().byproductTable() != null) {
                    var params = new LootParams.Builder(level)
                            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(BlockPos.ZERO))
                            .withParameter(LootContextParams.BLOCK_STATE, ModBlocks.MACHINE_SAWMILL.get().defaultBlockState())
                            .withParameter(LootContextParams.TOOL, output)
                            .create(LootContextParamSets.BLOCK);
                    bonuses = HbmItemPoolDisplaySync.projectSingleSlot(server, selected.recipe().byproductTable(), params);
                }
            } catch (RuntimeException unsupported) {
                if (omitted.add(selected.recipe().byproductTable())) HbmNtm.LOGGER.warn(
                        "Sawmill display omitted context-dependent table {}: {}", selected.recipe().byproductTable(), unsupported.getMessage());
                continue;
            }
            CompoundTag row = new CompoundTag(); row.put("input", input.save(new CompoundTag()));
            row.put("output", output.save(new CompoundTag())); row.put("bonuses", bonuses); rows.add(row);
        }
        CompoundTag snapshot = new CompoundTag(); snapshot.put("recipes", rows); return snapshot;
    }

    private SawmillRecipeDisplay() {}
}
