package com.hbm.ntm.ability;

import com.hbm.ntm.config.ToolConfig;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipeRuntime;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;

public final class ToolHarvestAbilities {
    private static final ResourceLocation MERCURY_LOOT = new ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/ability_mercury");

    public static final IToolHarvestAbility NONE = new BaseHarvestAbility("", 0);
    public static final IToolHarvestAbility SILK = new SilkTouchAbility();
    public static final IToolHarvestAbility LUCK = new LuckAbility();
    public static final IToolHarvestAbility SMELTER = new SmelterAbility();
    public static final IToolHarvestAbility SHREDDER = new ShredderAbility();
    public static final IToolHarvestAbility CENTRIFUGE = new CentrifugeAbility();
    public static final IToolHarvestAbility CRYSTALLIZER = new CrystallizerAbility();
    public static final IToolHarvestAbility MERCURY = new MercuryAbility();

    public static final IToolHarvestAbility[] ABILITIES = { NONE, SILK, LUCK, SMELTER, SHREDDER, CENTRIFUGE, CRYSTALLIZER, MERCURY };

    public static IToolHarvestAbility getByName(String name) {
        for (IToolHarvestAbility ability : ABILITIES) {
            if (ability.getName().equals(name)) {
                return ability;
            }
        }
        return NONE;
    }

    private static class BaseHarvestAbility implements IToolHarvestAbility {
        private final String name;
        private final int sort;

        private BaseHarvestAbility(String name, int sort) {
            this.name = name;
            this.sort = sort;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public int sortOrder() {
            return SORT_ORDER_BASE + sort;
        }
    }

    private static class ConfigHarvestAbility extends BaseHarvestAbility {
        private final BooleanSupplier config;

        private ConfigHarvestAbility(String name, int sort, BooleanSupplier config) {
            super(name, sort);
            this.config = config;
        }

        @Override
        public boolean isAllowed() {
            return config.getAsBoolean();
        }
    }

    private static final class SilkTouchAbility extends ConfigHarvestAbility {
        private SilkTouchAbility() {
            super("tool.ability.silktouch", 1, ToolConfig::silkAbilityEnabled);
        }

        @Override
        public void preHarvestAll(int level, ToolHarvestContext context) {
            context.addTemporaryEnchantment(Enchantments.SILK_TOUCH, 1);
        }

        @Override
        public void postHarvestAll(int level, ToolHarvestContext context) {
            context.restoreEnchantments();
        }
    }

    private static final class LuckAbility extends ConfigHarvestAbility {
        private final int[] powerAtLevel = { 1, 2, 3, 4, 5, 9 };

        private LuckAbility() {
            super("tool.ability.luck", 2, ToolConfig::luckAbilityEnabled);
        }

        @Override
        public int levels() {
            return powerAtLevel.length;
        }

        @Override
        public String getExtension(int level) {
            return " (" + powerAtLevel[level] + ")";
        }

        @Override
        public void preHarvestAll(int level, ToolHarvestContext context) {
            context.addTemporaryEnchantment(Enchantments.BLOCK_FORTUNE, powerAtLevel[level]);
        }

        @Override
        public void postHarvestAll(int level, ToolHarvestContext context) {
            context.restoreEnchantments();
        }
    }

    private static final class SmelterAbility extends ConfigHarvestAbility {
        private SmelterAbility() {
            super("tool.ability.smelter", 3, ToolConfig::furnaceAbilityEnabled);
        }

        @Override
        public void onHarvestBlock(int level, ToolHarvestContext context) {
            if (!(context.level() instanceof ServerLevel serverLevel)) {
                context.harvestBlock(false);
                return;
            }

            // Source asks block.getDrops(..., fortune=0), independently of held enchantments.
            ItemStack baseTool = context.toolStack().copy();
            net.minecraft.world.item.enchantment.EnchantmentHelper.setEnchantments(Map.of(), baseTool);
            List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(
                    context.state(), serverLevel, context.pos(), context.blockEntity(), context.player(), baseTool);
            boolean smeltedAny = false;
            for (int i = 0; i < drops.size(); i++) {
                ItemStack drop = drops.get(i);
                Optional<SmeltingRecipe> recipe = serverLevel.getRecipeManager()
                        .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(drop), serverLevel);
                if (recipe.isPresent()) {
                    ItemStack result = recipe.get().getResultItem(serverLevel.registryAccess()).copy();
                    result.setCount(result.getCount() * drop.getCount());
                    drops.set(i, result);
                    smeltedAny = true;
                }
            }

            context.harvestBlock(smeltedAny);
            if (smeltedAny) {
                drops.forEach(context::drop);
            }
        }
    }

    private static final class MercuryAbility extends ConfigHarvestAbility {
        private MercuryAbility() {
            super("tool.ability.mercury", 7, ToolConfig::mercuryAbilityEnabled);
        }

        @Override
        public void onHarvestBlock(int level, ToolHarvestContext context) {
            if (!(context.level() instanceof ServerLevel serverLevel)) {
                context.harvestBlock(false);
                return;
            }
            LootParams params = new LootParams.Builder(serverLevel)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(context.pos()))
                    .withParameter(LootContextParams.BLOCK_STATE, context.state())
                    .withParameter(LootContextParams.TOOL, context.toolStack())
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, context.player())
                    .withOptionalParameter(LootContextParams.BLOCK_ENTITY, context.blockEntity())
                    .create(LootContextParamSets.BLOCK);
            List<ItemStack> outputs = HbmItemPoolRegistry.rollTable(serverLevel, MERCURY_LOOT, params,
                    context.player().getRandom());
            context.harvestBlock(!outputs.isEmpty());
            outputs.forEach(context::drop);
        }
    }

    private static final class ShredderAbility extends ConfigHarvestAbility {
        private ShredderAbility() {
            super("tool.ability.shredder", 4, ToolConfig::shredderAbilityEnabled);
        }

        @Override
        public void onHarvestBlock(int level, ToolHarvestContext context) {
            ItemProcessingRecipe recipe = ItemProcessingRecipeRuntime.find(
                    context.level(), ItemProcessingRecipe.Machine.SHREDDER, blockItemStack(context));
            if (recipe == null) {
                context.harvestBlock(false);
                return;
            }

            List<ItemStack> outputs = recipe.rollOutputStacks(context.player().getRandom());
            if (outputs.stream().anyMatch(stack -> stack.is(ModItems.SCRAP.get()))) {
                context.harvestBlock(false);
                return;
            }
            context.harvestBlock(true);
            outputs.forEach(context::drop);
        }
    }

    private static final class CentrifugeAbility extends ConfigHarvestAbility {
        private CentrifugeAbility() {
            super("tool.ability.centrifuge", 5, ToolConfig::centrifugeAbilityEnabled);
        }

        @Override
        public void onHarvestBlock(int level, ToolHarvestContext context) {
            ItemProcessingRecipe recipe = ItemProcessingRecipeRuntime.find(
                    context.level(), ItemProcessingRecipe.Machine.CENTRIFUGE, blockItemStack(context));
            if (recipe == null) {
                context.harvestBlock(false);
                return;
            }

            List<ItemStack> outputs = recipe.rollOutputStacks(context.player().getRandom());
            context.harvestBlock(true);
            outputs.forEach(context::drop);
        }
    }

    private static final class CrystallizerAbility extends ConfigHarvestAbility {
        private CrystallizerAbility() {
            super("tool.ability.crystallizer", 6, ToolConfig::crystallizerAbilityEnabled);
        }

        @Override
        public void onHarvestBlock(int level, ToolHarvestContext context) {
            ItemProcessingRecipe recipe = ItemProcessingRecipeRuntime.find(
                    context.level(), ItemProcessingRecipe.Machine.CRYSTALLIZER,
                    blockItemStack(context), HbmFluids.PEROXIDE);
            if (recipe == null) {
                context.harvestBlock(false);
                return;
            }

            List<ItemStack> outputs = recipe.rollOutputStacks(context.player().getRandom());
            context.harvestBlock(true);
            outputs.forEach(context::drop);
        }
    }

    private static ItemStack blockItemStack(ToolHarvestContext context) {
        BlockState state = context.state();
        if (state.is(Blocks.REDSTONE_ORE)) {
            return new ItemStack(Blocks.REDSTONE_ORE);
        }
        if (state.getBlock().asItem() instanceof LegacyStateBlockItem item) {
            // Invert the existing placement carrier, rather than copying arbitrary pick/BE data.
            return item.stackForState(state);
        }
        return new ItemStack(state.getBlock().asItem());
    }

    private ToolHarvestAbilities() {
    }
}
