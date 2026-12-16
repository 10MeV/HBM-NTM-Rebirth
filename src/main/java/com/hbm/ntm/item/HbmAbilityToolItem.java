package com.hbm.ntm.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.hbm.interfaces.IItemHUD;
import com.hbm.interfaces.ItemHudRenderContext;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.item.DepthRockTool;
import com.hbm.ntm.ability.AvailableAbilities;
import com.hbm.ntm.ability.IBaseAbility;
import com.hbm.ntm.ability.ToolAreaAbilities;
import com.hbm.ntm.ability.ToolAbilityConfiguration;
import com.hbm.ntm.ability.ToolDigContext;
import com.hbm.ntm.ability.ToolHarvestAbilities;
import com.hbm.ntm.ability.ToolHarvestContext;
import com.hbm.ntm.ability.ToolPreset;
import com.hbm.ntm.ability.WeaponHitContext;
import com.hbm.ntm.menu.ToolAbilityMenu;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.network.HbmKeybindReceiver;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.sound.BlockBreakSoundBatch;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.enchantment.DigDurabilityEnchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.jetbrains.annotations.Nullable;

public class HbmAbilityToolItem extends DiggerItem implements DepthRockTool, HbmKeybindReceiver, IItemHUD {
    private static final int NOTICE_TOOL_ABILITY = 14;
    private static final int NOTICE_MILLIS = 2_000;
    private static final UUID MOVEMENT_SPEED_UUID = UUID.fromString("44a80d25-66e4-44ff-9f07-5da03ea6ce3e");
    private static final ThreadLocal<Boolean> HANDLING_ABILITY_BREAK = ThreadLocal.withInitial(() -> false);
    private static final ResourceLocation TOOL_ABILITY_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/tool/gui_tool_ability.png");

    protected final AvailableAbilities availableAbilities = new AvailableAbilities().addToolAbilities();
    private final Multimap<Attribute, AttributeModifier> defaultModifiers;
    private final Tier toolTier;
    private final List<TagKey<Block>> effectiveMineableTags;
    private final List<TagKey<Block>> legacyMaterialTags;
    private final float attackDamage;
    private final double movementModifier;
    private boolean shears;
    private boolean depthRockBreaker;

    public HbmAbilityToolItem(float attackDamageModifier, double movementModifier, Tier tier,
                              TagKey<Block> mineableBlocks, Properties properties) {
        this(attackDamageModifier, movementModifier, tier, List.of(mineableBlocks), properties);
    }

    protected HbmAbilityToolItem(float attackDamageModifier, double movementModifier, Tier tier,
                                 List<TagKey<Block>> mineableBlocks, Properties properties) {
        super(0.0F, 0.0F, tier, mineableBlocks.get(0), properties);
        this.toolTier = tier;
        this.effectiveMineableTags = List.copyOf(mineableBlocks);
        this.legacyMaterialTags = legacyMaterialTags(mineableBlocks);
        this.attackDamage = attackDamageModifier;
        this.movementModifier = movementModifier;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        builder.put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID,
                "Tool modifier", attackDamageModifier, AttributeModifier.Operation.ADDITION));
        if (movementModifier != 0.0D) {
            builder.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(MOVEMENT_SPEED_UUID,
                    "Tool movement modifier", movementModifier, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        this.defaultModifiers = builder.build();
    }

    public static HbmAbilityToolItem pickaxe(float attackDamageModifier, double movementModifier, Tier tier,
                                             Properties properties) {
        return new HbmAbilityToolItem(attackDamageModifier, movementModifier, tier,
                BlockTags.MINEABLE_WITH_PICKAXE, properties);
    }

    public static HbmAbilityToolItem axe(float attackDamageModifier, double movementModifier, Tier tier,
                                         Properties properties) {
        return new HbmAbilityToolItem(attackDamageModifier, movementModifier, tier,
                BlockTags.MINEABLE_WITH_AXE, properties);
    }

    public static HbmAbilityToolItem shovel(float attackDamageModifier, double movementModifier, Tier tier,
                                            Properties properties) {
        return new HbmAbilityToolItem(attackDamageModifier, movementModifier, tier,
                BlockTags.MINEABLE_WITH_SHOVEL, properties);
    }

    public static HbmAbilityToolItem miner(float attackDamageModifier, double movementModifier, Tier tier,
                                           Properties properties) {
        return new HbmAbilityToolItem(attackDamageModifier, movementModifier, tier,
                List.of(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.MINEABLE_WITH_SHOVEL), properties);
    }

    public HbmAbilityToolItem addAbility(IBaseAbility ability, int level) {
        availableAbilities.addAbility(ability, level);
        return this;
    }

    public HbmAbilityToolItem setShears() {
        this.shears = true;
        return this;
    }

    public HbmAbilityToolItem setDepthRockBreaker() {
        this.depthRockBreaker = true;
        return this;
    }

    public AvailableAbilities availableAbilities() {
        return availableAbilities;
    }

    public float legacyAttackDamage() {
        return attackDamage;
    }

    public double legacyMovementModifier() {
        return movementModifier;
    }

    public boolean canOperate(ItemStack stack) {
        return true;
    }

    public void hurtAbilityTool(ItemStack stack, Player player) {
        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(1, player, owner -> owner.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }
    }

    protected static int abilityDurabilityCost(ItemStack stack, LivingEntity user, int amount) {
        if (user.level().isClientSide || user instanceof Player player && player.getAbilities().instabuild
                || stack.hasTag() && stack.getTag().getBoolean("Unbreakable")) {
            return 0;
        }
        int unbreaking = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, stack);
        int cost = 0;
        for (int i = 0; i < amount; i++) {
            if (unbreaking <= 0 || !DigDurabilityEnchantment.shouldIgnoreDurabilityDrop(stack, unbreaking, user.getRandom())) {
                cost++;
            }
        }
        return cost;
    }

    public ToolAbilityConfiguration getConfiguration(ItemStack stack) {
        return ToolAbilityConfiguration.get(stack::getTag, availableAbilities);
    }

    @Override
    public void renderHUD(ItemHudRenderContext context, Player player, ItemStack stack) {
        ToolPreset preset = getConfiguration(stack).getActivePreset();
        int u;
        if (preset.areaAbility == ToolAreaAbilities.RECURSION) {
            u = 0;
        } else if (preset.areaAbility == ToolAreaAbilities.HAMMER) {
            u = 16;
        } else if (preset.areaAbility == ToolAreaAbilities.HAMMER_FLAT) {
            u = 32;
        } else if (preset.areaAbility == ToolAreaAbilities.EXPLOSION) {
            u = 48;
        } else {
            return;
        }
        int x = context.screenWidth() / 2 - 24 + context.toolAbilityHudOffsetX();
        int y = context.screenHeight() / 2 + 8 + context.toolAbilityHudOffsetY();
        context.blit(TOOL_ABILITY_TEXTURE, x, y, u, 138, 16, 16, 256, 256,
                ItemHudRenderContext.BlendMode.LEGACY_INVERTED);
    }

    public void setConfiguration(ItemStack stack, ToolAbilityConfiguration configuration) {
        configuration.writeToNBT(stack.getOrCreateTag());
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, Player player) {
        // Forge has finished dispatching the cancellable BreakEvent at this point,
        // as in the original ItemToolAbility entry point.
        return player.level() instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer
                && handleAbilityBlockBreak(level, serverPlayer, pos, level.getBlockState(pos));
    }

    public boolean handleAbilityBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getPlayer() instanceof ServerPlayer player)) {
            return false;
        }
        return handleAbilityBlockBreak(level, player, event.getPos(), event.getState());
    }

    private boolean handleAbilityBlockBreak(ServerLevel level, ServerPlayer player, BlockPos origin, BlockState state) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty() || stack.getItem() != this || !canOperate(stack) || !canHarvestBlock(stack, state)) {
            return false;
        }

        ToolAbilityConfiguration configuration = getConfiguration(stack);
        ToolPreset preset = configuration.getActivePreset();
        BlockEntity blockEntity = level.getBlockEntity(origin);
        ToolHarvestContext harvestContext = ToolHarvestContext.create(level, origin, player, stack, state, blockEntity, origin);

        try (BlockBreakSoundBatch ignored = BlockBreakSoundBatch.begin(level, origin,
                ToolAreaAbilities.breakSoundRange(preset.areaAbility, preset.areaAbilityLevel))) {
            runWithAbilityBreakGuard(() -> {
                preset.harvestAbility.preHarvestAll(preset.harvestAbilityLevel, harvestContext);
                try {
                    ToolDigContext digContext = new ToolDigContext(level, origin, player, stack,
                            this::breakExtraBlock, findHitResult(player));
                    boolean skipReferenceBlock = preset.areaAbility.onDig(preset.areaAbilityLevel, digContext);
                    if (!skipReferenceBlock) {
                        harvestBlock(level, origin, player, origin, stack, preset, false);
                    }
                } finally {
                    preset.harvestAbility.postHarvestAll(preset.harvestAbilityLevel, harvestContext);
                }
            });
        }

        return true;
    }

    protected void breakExtraBlock(Level level, BlockPos pos, Player player, BlockPos origin, ItemStack toolStack) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        ToolAbilityConfiguration configuration = getConfiguration(toolStack);
        harvestBlock(serverLevel, pos, serverPlayer, origin, toolStack, configuration.getActivePreset(), true);
    }

    protected boolean harvestBlock(ServerLevel level, BlockPos pos, ServerPlayer player, BlockPos origin,
                                   ItemStack toolStack, ToolPreset preset, boolean postBreakEvent) {
        if (toolStack.isEmpty() || player.getMainHandItem() != toolStack
                || toolStack.getItem() != this || !canOperate(toolStack) || level.isOutsideBuildHeight(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !canHarvestBlock(toolStack, state)
                || !hasLegacyHarvestTier(state)
                || com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, level, pos) < 0.0F && !canBreakDepthRock(toolStack, level, player, state, pos)) {
            return false;
        }

        BlockState reference = level.getBlockState(origin);
        float referenceStrength = reference.getDestroyProgress(player, level, origin);
        float strength = state.getDestroyProgress(player, level, pos);
        if (strength <= 0.0F || referenceStrength < 0.0F || referenceStrength / strength > 10.0F) {
            return false;
        }

        if (postBreakEvent) {
            int experience = runWithAbilityBreakGuard(() -> ForgeHooks.onBlockBreakEvent(
                    level, currentGameType(player), player, pos));
            if (experience == -1) {
                return false;
            }
        }

        BlockEntity blockEntity = level.getBlockEntity(pos);
        ToolHarvestContext context = ToolHarvestContext.create(level, pos, player, toolStack, state, blockEntity, origin);
        preset.harvestAbility.onHarvestBlock(preset.harvestAbilityLevel, context);
        return true;
    }

    protected boolean canHarvestBlock(ItemStack stack, BlockState state) {
        if (!canOperate(stack)) {
            return false;
        }
        if (getConfiguration(stack).getActivePreset().harvestAbility == ToolHarvestAbilities.SILK) {
            return true;
        }
        return stack.isCorrectToolForDrops(state) || getDestroySpeed(stack, state) > 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return canOperate(stack)
                && (getConfiguration(stack).getActivePreset().harvestAbility == ToolHarvestAbilities.SILK
                || isShearsCorrectToolForDrops(state)
                || super.isCorrectToolForDrops(stack, state)
                || isSecondaryEffectiveFor(state)
                && net.minecraftforge.common.TierSortingRegistry.isCorrectTierForDrops(toolTier, state));
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!canOperate(stack)) {
            return 1.0F;
        }
        return isEffectiveFor(state) ? toolTier.getSpeed() : super.getDestroySpeed(stack, state);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (shears) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            Block block = state.getBlock();
            if (block instanceof GrowingPlantHeadBlock growingPlantHeadBlock && !growingPlantHeadBlock.isMaxAge(state)) {
                Player player = context.getPlayer();
                ItemStack stack = context.getItemInHand();
                level.playSound(player, pos, SoundEvents.GROWING_PLANT_CROP, SoundSource.BLOCKS, 1.0F, 1.0F);
                BlockState grownState = growingPlantHeadBlock.getMaxAgeState(state);
                level.setBlockAndUpdate(pos, grownState);
                level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, grownState));
                if (player != null) {
                    hurtAbilityTool(stack, player);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        return super.useOn(context);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
        if (!attacker.level().isClientSide && attacker instanceof ServerPlayer player && canOperate(stack)) {
            WeaponHitContext context = new WeaponHitContext(attacker.level(), player, victim, stack);
            availableAbilities.getWeaponAbilities().forEach((ability, level) -> ability.onHit(level, context));
        }
        stack.hurtAndBreak(1, attacker, owner -> owner.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        return true;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        if (!canOperate(stack)) {
            return false;
        }
        return super.mineBlock(stack, level, state, pos, entity);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? defaultModifiers : super.getDefaultAttributeModifiers(slot);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return super.isFoil(stack) || !getConfiguration(stack).getActivePreset().isNone();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<net.minecraft.network.chat.Component> tooltip,
                                TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        availableAbilities.addInformation(tooltip);
        if (depthRockBreaker) {
            tooltip.add(net.minecraft.network.chat.Component.translatable("tooltip.hbm_ntm_rebirth.depth_rock_breaker")
                    .withStyle(net.minecraft.ChatFormatting.RED));
        }
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ToolAction toolAction) {
        return shears && ToolActions.DEFAULT_SHEARS_ACTIONS.contains(toolAction)
                || super.canPerformAction(stack, toolAction);
    }

    @Override
    public boolean canBreakRock(Level level, Player player, ItemStack tool, BlockState state, BlockPos pos) {
        return canOperate(tool) && depthRockBreaker;
    }

    @Override
    public boolean canHandleKeybind(ServerPlayer player, ItemStack stack, HbmKeybind keybind) {
        return keybind == HbmKeybind.ABILITY_CYCLE || keybind == HbmKeybind.ABILITY_ALT;
    }

    @Override
    public void handleKeybind(ServerPlayer player, ItemStack stack, HbmKeybind keybind, boolean pressed) {
        if (!pressed || !canOperate(stack)) {
            return;
        }
        if (keybind == HbmKeybind.ABILITY_ALT) {
            NetworkHooks.openScreen(player,
                    new SimpleMenuProvider((containerId, inventory, menuPlayer) ->
                            new ToolAbilityMenu(containerId, inventory, InteractionHand.MAIN_HAND),
                            Component.translatable("container.hbm_ntm_rebirth.tool_ability")),
                    buffer -> buffer.writeEnum(InteractionHand.MAIN_HAND));
            return;
        }
        if (keybind != HbmKeybind.ABILITY_CYCLE) {
            return;
        }
        if (isLookingAtInteractiveBlock(player)) {
            return;
        }

        ToolAbilityConfiguration configuration = getConfiguration(stack);
        if (configuration.presets().size() < 2) {
            return;
        }

        configuration.cycle(player.isShiftKeyDown());
        setConfiguration(stack, configuration);
        ModMessages.informPlayer(player, configuration.getActivePreset().getMessage(), NOTICE_TOOL_ABILITY, NOTICE_MILLIS);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                SoundSource.PLAYERS, 0.25F, configuration.getActivePreset().isNone() ? 0.75F : 1.25F);
    }

    public static boolean isHandlingAbilityBreak() {
        return HANDLING_ABILITY_BREAK.get();
    }

    public static void runWithAbilityBreakGuard(Runnable action) {
        boolean previous = HANDLING_ABILITY_BREAK.get();
        HANDLING_ABILITY_BREAK.set(true);
        try {
            action.run();
        } finally {
            HANDLING_ABILITY_BREAK.set(previous);
        }
    }

    public static <T> T runWithAbilityBreakGuard(java.util.function.Supplier<T> action) {
        boolean previous = HANDLING_ABILITY_BREAK.get();
        HANDLING_ABILITY_BREAK.set(true);
        try {
            return action.get();
        } finally {
            HANDLING_ABILITY_BREAK.set(previous);
        }
    }

    @Nullable
    private static BlockHitResult findHitResult(ServerPlayer player) {
        BlockHitResult hit = rayTraceFromPlayer(player, ClipContext.Block.COLLIDER);
        return hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }

    private static GameType currentGameType(ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer();
    }

    private static boolean isLookingAtInteractiveBlock(ServerPlayer player) {
        HitResult hitResult = rayTraceFromPlayer(player, ClipContext.Block.OUTLINE);
        if (!(hitResult instanceof BlockHitResult blockHitResult) || hitResult.getType() != HitResult.Type.BLOCK) {
            return false;
        }

        BlockState state = player.level().getBlockState(blockHitResult.getBlockPos());
        Block block = state.getBlock();
        try {
            // The default interaction is declared on BlockBehaviour; Forge resolves its SRG name
            // in both development and production, where reflection strings are not reobfuscated.
            Method vanilla = ObfuscationReflectionHelper.findMethod(BlockBehaviour.class, "m_6227_",
                    BlockState.class, Level.class, BlockPos.class,
                    Player.class, InteractionHand.class, BlockHitResult.class);
            Method actual = block.getClass().getMethod(vanilla.getName(), vanilla.getParameterTypes());
            return actual.getDeclaringClass() != vanilla.getDeclaringClass();
        } catch (ReflectiveOperationException | ObfuscationReflectionHelper.UnableToFindMethodException ignored) {
            return false;
        }
    }

    private static BlockHitResult rayTraceFromPlayer(ServerPlayer player, ClipContext.Block blockMode) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(Vec3.directionFromRotation(player.getXRot(), player.getYRot()).scale(player.getBlockReach()));
        return player.level().clip(new ClipContext(start, end, blockMode, ClipContext.Fluid.NONE, player));
    }

    private boolean isEffectiveFor(BlockState state) {
        return effectiveMineableTags.stream().anyMatch(state::is)
                || isLegacyMaterialEffectiveFor(state);
    }

    private static List<TagKey<Block>> legacyMaterialTags(List<TagKey<Block>> mineableTags) {
        List<String> materials;
        if (mineableTags.contains(BlockTags.MINEABLE_WITH_PICKAXE)
                && mineableTags.contains(BlockTags.MINEABLE_WITH_SHOVEL)) {
            materials = List.of("grass", "iron", "anvil", "glass", "rock", "clay", "sand", "ground", "snow", "craftedsnow");
        } else if (mineableTags.contains(BlockTags.MINEABLE_WITH_PICKAXE)) {
            materials = List.of("iron", "anvil", "rock", "glass");
        } else if (mineableTags.contains(BlockTags.MINEABLE_WITH_AXE)) {
            materials = List.of("wood", "plants", "vine");
        } else if (mineableTags.contains(BlockTags.MINEABLE_WITH_SHOVEL)) {
            materials = List.of("clay", "sand", "ground", "snow", "craftedsnow");
        } else {
            return List.of();
        }
        java.util.ArrayList<TagKey<Block>> result = new java.util.ArrayList<>();
        for (String material : materials) {
            result.add(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/vanilla/" + material)));
            // These six source-reviewed HBM material tags already exist; do not infer material from names.
            if (List.of("iron", "rock", "wood", "plants", "ground", "sand").contains(material)) {
                result.add(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/" + material)));
            }
        }
        return List.copyOf(result);
    }

    private boolean isLegacyMaterialEffectiveFor(BlockState state) {
        if (legacyMaterialTags.stream().anyMatch(state::is)) {
            return true;
        }
        boolean miner = effectiveMineableTags.contains(BlockTags.MINEABLE_WITH_PICKAXE)
                && effectiveMineableTags.contains(BlockTags.MINEABLE_WITH_SHOVEL);
        if (!miner && effectiveMineableTags.contains(BlockTags.MINEABLE_WITH_PICKAXE)) {
            return state.is(Blocks.ICE) || state.is(Blocks.RAIL) || state.is(Blocks.DETECTOR_RAIL)
                    || state.is(Blocks.POWERED_RAIL) || state.is(Blocks.ACTIVATOR_RAIL);
        }
        if (effectiveMineableTags.contains(BlockTags.MINEABLE_WITH_AXE)) {
            return state.is(Blocks.PUMPKIN) || state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN);
        }
        if (!miner && effectiveMineableTags.contains(BlockTags.MINEABLE_WITH_SHOVEL)) {
            return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM);
        }
        return false;
    }

    private boolean hasLegacyHarvestTier(BlockState state) {
        // Old Forge checks the declared tool class's tier before falling back to
        // ItemToolAbility.canHarvestBlock for an undeclared class (including SILK).
        return !state.requiresCorrectToolForDrops() || !isEffectiveFor(state)
                || net.minecraftforge.common.TierSortingRegistry.isCorrectTierForDrops(toolTier, state);
    }

    private boolean isSecondaryEffectiveFor(BlockState state) {
        return isLegacyMaterialEffectiveFor(state)
                || effectiveMineableTags.size() > 1 && effectiveMineableTags.stream().skip(1).anyMatch(state::is);
    }

    private boolean canBreakDepthRock(ItemStack stack, Level level, Player player, BlockState state, BlockPos pos) {
        return state.getBlock() instanceof com.hbm.ntm.block.LegacyDepthBlock
                && canBreakRock(level, player, stack, state, pos);
    }

    private boolean isShearsCorrectToolForDrops(BlockState state) {
        return shears && (state.is(Blocks.COBWEB)
                || state.is(Blocks.REDSTONE_WIRE)
                || state.is(Blocks.TRIPWIRE));
    }

}
