package com.hbm.ntm.itempool;

import com.hbm.ntm.HbmNtm;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class HbmItemPoolRegistry {
    public static ResourceLocation lootTableId(String legacyPoolId) {
        return HbmItemPoolIds.tableFor(legacyPoolId);
    }

    public static ItemStack getStack(ServerLevel level, String legacyPoolId, Vec3 origin) {
        List<ItemStack> stacks = rollStacks(level, legacyPoolId, origin).stacks();
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.get(0).copy();
    }

    public static List<ItemStack> getStacks(ServerLevel level, String legacyPoolId, Vec3 origin) {
        return rollStacks(level, legacyPoolId, origin).stacks();
    }

    public static RollResult rollStacks(ServerLevel level, String legacyPoolId, Vec3 origin) {
        ResourceLocation id = lootTableId(legacyPoolId);
        if (!isKnownPoolId(legacyPoolId)) {
            HbmNtm.LOGGER.warn("Ignored inactive or excluded Item Pool '{}' ({}).", legacyPoolId, id);
            return new RollResult(legacyPoolId, id, id, false, List.of());
        }
        List<ItemStack> stacks = roll(level, id, origin);
        if (!stacks.isEmpty()) {
            return new RollResult(legacyPoolId, id, id, false, stacks);
        }

        if (!id.equals(HbmItemPoolIds.backupTable())) {
            HbmNtm.LOGGER.warn("Item pool '{}' produced no loot from {}, falling back to backup pool.", legacyPoolId, id);
            ResourceLocation backupId = HbmItemPoolIds.backupTable();
            return new RollResult(legacyPoolId, id, backupId, true, roll(level, backupId, origin));
        }
        return new RollResult(legacyPoolId, id, id, false, List.of());
    }

    public static boolean hasTable(ServerLevel level, String legacyPoolId) {
        ResourceLocation id = lootTableId(legacyPoolId);
        return hasTable(level, id);
    }

    public static boolean isKnownPoolId(String legacyPoolId) {
        return HbmItemPoolIds.knownPoolIds().contains(legacyPoolId);
    }

    public static boolean hasTable(ServerLevel level, ResourceLocation id) {
        return level.getServer().getLootData().getElement(new LootDataId<>(LootDataType.TABLE, id)) != null;
    }

    /** Rolls an ordinary datapack table without the legacy item-pool backup policy.
     * Empty entity-drop rolls are valid results, never a request for backup items.
     */
    public static List<ItemStack> rollTable(ServerLevel level, ResourceLocation id, LootParams params) {
        LootTable table = level.getServer().getLootData().getElement(new LootDataId<>(LootDataType.TABLE, id));
        if (table == null) {
            HbmNtm.LOGGER.warn("Missing gameplay loot table {}.", id);
            return List.of();
        }
        return table.getRandomItems(params);
    }

    /** Uses the caller's existing random stream, including every draw made by the live table. */
    public static List<ItemStack> rollTable(ServerLevel level, ResourceLocation id, LootParams params,
            RandomSource random) {
        java.util.Objects.requireNonNull(random, "random");
        var data = level.getServer().getLootData();
        LootTable table = data.getElement(new LootDataId<>(LootDataType.TABLE, id));
        if (table == null) {
            HbmNtm.LOGGER.warn("Missing gameplay loot table {}.", id);
            return List.of();
        }
        LootContext context = new LootContext(params, random, data);
        context.setQueriedLootTableId(id);
        List<ItemStack> stacks = new ArrayList<>();
        table.getRandomItems(context, stack -> {
            // A count function may emit a zero-count stack. It is no gameplay output.
            if (!stack.isEmpty()) stacks.add(stack);
        });
        return stacks;
    }

    public static Set<String> knownPoolIds() {
        return HbmItemPoolIds.knownPoolIds();
    }

    /** The RTTY library can print without requiring a block-entity wrapper at the supplied origin. */
    public static List<ItemStack> rollPrintedDocument(ServerLevel level, net.minecraft.core.BlockPos pos, String[] lines) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LegacyLootOperators.PRINTED_LINES, lines.clone())
                .create(LootContextParamSets.CHEST);
        return rollTable(level, new ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/radio_telex_print"), params);
    }

    /** Source-owned playerWillDestroy/core-removal drops that precede vanilla playerDestroy. */
    public static List<ItemStack> rollRemovalTable(ServerLevel level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.entity.Entity actor) {
        return rollBlockActionTable(level, state.getBlock().getLootTable(), pos, state, actor);
    }

    /** Explicit block actions share removal context, but may use a dedicated table. */
    public static List<ItemStack> rollBlockActionTable(ServerLevel level, ResourceLocation id,
            net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.world.entity.Entity actor) {
        return rollBlockActionTable(level, id, pos, state, actor,
                actor instanceof net.minecraft.world.entity.LivingEntity living ? living.getMainHandItem() : ItemStack.EMPTY);
    }

    public static List<ItemStack> rollBlockActionTable(ServerLevel level, ResourceLocation id,
            net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
            net.minecraft.world.entity.Entity actor, ItemStack tool) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, tool)
                .withOptionalParameter(LootContextParams.THIS_ENTITY, actor)
                .withOptionalParameter(LootContextParams.BLOCK_ENTITY, level.getBlockEntity(pos))
                .create(LootContextParamSets.BLOCK);
        return rollTable(level, id, params);
    }

    /** Dedicated defuser action table, separate from ordinary block-break loot. */
    public static List<ItemStack> rollDefuseTable(ServerLevel level, net.minecraft.core.BlockPos pos,
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.entity.Entity actor) {
        ResourceLocation blockId = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return rollBlockActionTable(level, new ResourceLocation(blockId.getNamespace(),
                "blocks/actions/" + blockId.getPath() + "_defuse"), pos, state, actor);
    }

    /** Source-owned hurt/death actions, independent of ordinary mob-death loot. */
    public static List<ItemStack> rollEntityActionTable(ServerLevel level, ResourceLocation id,
            net.minecraft.world.entity.Entity entity, net.minecraft.world.damagesource.DamageSource source) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, entity.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.KILLER_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_KILLER_ENTITY, source.getDirectEntity())
                .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER,
                        source.getEntity() instanceof net.minecraft.world.entity.player.Player player ? player : null)
                .create(LootContextParamSets.ENTITY);
        return rollTable(level, id, params);
    }

    /** Consumption snapshots use TOOL, like the existing player smelting reward context. */
    public static List<ItemStack> rollConsumptionTable(ServerLevel level, String action, ItemStack consumed,
            net.minecraft.world.entity.LivingEntity user) {
        return rollItemActionTable(level, action, consumed, user);
    }

    /** Item-entity conversions share the same immutable input snapshot as consumed items. */
    public static List<ItemStack> rollItemActionTable(ServerLevel level, String action, ItemStack input,
            net.minecraft.world.entity.Entity actor) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.TOOL, input.copy())
                .withParameter(LootContextParams.THIS_ENTITY, actor)
                .withParameter(LootContextParams.ORIGIN, actor.position())
                .create(LootContextParamSets.FISHING);
        return rollTable(level, new ResourceLocation(HbmNtm.MOD_ID, "gameplay/consumables/" + action), params);
    }

    /** Source interaction rewards use the interacted entity, without a fabricated damage source. */
    public static void collectEntityInteractionTable(ServerLevel level, ResourceLocation id,
            net.minecraft.world.entity.Entity entity, net.minecraft.world.entity.player.Player player) {
        if (entity.isRemoved()) return;
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, entity.position())
                .create(LootContextParamSets.GIFT);
        List<ItemStack> stacks = rollTable(level, id, params);
        if (com.hbm.ntm.util.HbmInventoryUtil.tryAddAllToInventory(player.getInventory(), stacks)) {
            entity.discard();
        }
        player.inventoryMenu.broadcastChanges();
    }

    /** Evaluates the source-backed Foundry molten-state snapshot before the BE is cleared. */
    public static List<ItemStack> rollFoundryScrapTable(ServerLevel level,
            net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        return rollFoundryScrapTable(level, blockEntity, null);
    }

    /** A multi-material reservoir evaluates the same live table once per immutable material snapshot. */
    public static List<ItemStack> rollFoundryScrapTable(ServerLevel level,
            net.minecraft.world.level.block.entity.BlockEntity blockEntity,
            com.hbm.inventory.material.Mats.MaterialStack material) {
        var pos = blockEntity.getBlockPos();
        var state = blockEntity.getBlockState();
        ResourceLocation blockId = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
        ResourceLocation id = new ResourceLocation(blockId.getNamespace(), "blocks/" + blockId.getPath() + "_scrap");
        LootParams.Builder builder = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withParameter(LootContextParams.BLOCK_ENTITY, blockEntity);
        if (material != null) {
            builder.withParameter(LegacyLootOperators.FOUNDRY_MATERIAL, material.copy());
        }
        LootParams params = builder.create(LootContextParamSets.BLOCK);
        return rollTable(level, id, params);
    }

    public static Map<String, ResourceLocation> knownTables() {
        return HbmItemPoolIds.explicitTables();
    }

    public static List<MissingTable> missingKnownTables(ServerLevel level) {
        List<MissingTable> missing = new ArrayList<>();
        HbmItemPoolIds.explicitTables().forEach((legacyPoolId, tableId) -> {
            if (!hasTable(level, tableId)) {
                missing.add(new MissingTable(legacyPoolId, tableId));
            }
        });
        return List.copyOf(missing);
    }

    public static List<TableStatus> knownTableStatuses(ServerLevel level) {
        List<TableStatus> statuses = new ArrayList<>();
        HbmItemPoolIds.explicitTables().forEach((legacyPoolId, tableId) ->
                statuses.add(new TableStatus(legacyPoolId, tableId, hasTable(level, tableId))));
        return statuses.stream()
                .sorted((left, right) -> left.legacyPoolId().compareTo(right.legacyPoolId()))
                .toList();
    }

    public static long availableKnownTableCount(ServerLevel level) {
        return knownTableStatuses(level).stream().filter(TableStatus::available).count();
    }

    private static List<ItemStack> roll(ServerLevel level, ResourceLocation id, Vec3 origin) {
        LootTable table = level.getServer().getLootData().getElement(new LootDataId<>(LootDataType.TABLE, id));
        if (table == null) {
            return List.of();
        }
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, origin)
                .create(LootContextParamSets.CHEST);
        return table.getRandomItems(params);
    }

    public record MissingTable(String legacyPoolId, ResourceLocation tableId) {
    }

    public record TableStatus(String legacyPoolId, ResourceLocation tableId, boolean available) {
    }

    public record RollResult(String legacyPoolId, ResourceLocation requestedTableId, ResourceLocation rolledTableId,
                             boolean usedBackup, List<ItemStack> stacks) {
    }

    private HbmItemPoolRegistry() {
    }
}
