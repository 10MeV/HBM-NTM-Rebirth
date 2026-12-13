package com.hbm.ntm.radiation;

import com.google.common.collect.MapMaker;
import com.hbm.ntm.config.RadiationConfig;
import com.hbm.ntm.config.ServerConfig;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.util.AchievementHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentMap;

public final class RadiationData {
    public static final UUID DIGAMMA_UUID = UUID.fromString("2a3d8aec-5ab9-4218-9b8b-ca812bdf378b");
    public static final int MAX_ASBESTOS = 60 * 60 * 20;
    public static final int MAX_BLACK_LUNG = 2 * 60 * 60 * 20;
    private static final int INFORM_ID_GAS_HAZARD = 12;
    private static final int INFORM_GAS_HAZARD_MILLIS = 3_000;
    private static final String TAG_ROOT = "HbmLivingProps";
    private static final String TAG_PREVIOUS_ROOT = "hbm_radiation";
    private static final String TAG_RADIATION = "hfr_radiation";
    private static final String TAG_DIGAMMA = "hfr_digamma";
    private static final String TAG_RAD_ENV = "hfr_rad_env";
    private static final String TAG_RAD_BUF = "hfr_rad_buf";
    private static final String TAG_ASBESTOS = "hfr_asbestos";
    private static final String TAG_BOMB_TIMER = "hfr_bomb";
    private static final String TAG_CONTAGION = "hfr_contagion";
    private static final String TAG_BLACK_LUNG = "hfr_blacklung";
    private static final String TAG_OIL = "hfr_oil";
    private static final String TAG_FIRE = "hfr_fire";
    private static final String TAG_PHOSPHORUS = "hfr_phosphorus";
    private static final String TAG_BALEFIRE = "hfr_balefire";
    private static final String TAG_BLACK_FIRE = "hfr_blackfire";
    private static final String TAG_CONTAMINATION = "hfr_contamination";
    private static final String TAG_LEGACY_CONTAMINATION_COUNT = "hfr_cont_count";
    private static final String TAG_CONTAMINATION_MAX_RAD = "maxRad";
    private static final String TAG_CONTAMINATION_MAX_TIME = "maxTime";
    private static final String TAG_CONTAMINATION_TIME = "time";
    private static final String TAG_CONTAMINATION_IGNORE_ARMOR = "ignoreArmor";
    // Forge serializes the entity's persistent data directly. These one-second samples
    // belong to the live instance only, including when the same UUID reconnects.
    private static final ConcurrentMap<LivingEntity, ExposureBuffer> EXPOSURE = new MapMaker().weakKeys().makeMap();

    private static final class ExposureBuffer {
        float current;
        float previous;
    }

    public static float getRadiation(LivingEntity entity) {
        if (RadiationUtil.isPlayerRadiationImmune(entity) || !RadiationConfig.contaminationEnabled()) {
            return 0.0F;
        }
        return finiteOrZero(getTag(entity).getFloat(TAG_RADIATION));
    }

    public static float getStoredRadiation(LivingEntity entity) {
        return finiteOrZero(getTag(entity).getFloat(TAG_RADIATION));
    }

    public static void setRadiation(LivingEntity entity, float radiation) {
        if (RadiationConfig.contaminationEnabled()) {
            getTag(entity).putFloat(TAG_RADIATION, finiteOrZero(radiation));
        }
    }

    public static void incrementRadiation(LivingEntity entity, float amount) {
        if (RadiationUtil.isPlayerRadiationImmune(entity)
                || !RadiationConfig.contaminationEnabled() || !Float.isFinite(amount)) {
            return;
        }
        setRadiation(entity, clampPlayerRadiation(getRadiation(entity) + amount));
    }

    public static float getDigamma(LivingEntity entity) {
        if (RadiationUtil.isPlayerRadiationImmune(entity)) {
            return 0.0F;
        }
        return finiteOrZero(getTag(entity).getFloat(TAG_DIGAMMA));
    }

    public static void setDigamma(LivingEntity entity, float digamma) {
        if (entity.level().isClientSide) {
            return;
        }
        float value = RadiationUtil.hasLegacyClassName(entity, "EntityDuck") ? 0.0F : finiteOrZero(digamma);
        getTag(entity).putFloat(TAG_DIGAMMA, value);
        applyDigammaModifier(entity);
        handleFatalDigamma(entity);
        awardDigammaAchievements(entity, value);
    }

    public static void incrementDigamma(LivingEntity entity, float amount) {
        if (RadiationUtil.isPlayerRadiationImmune(entity) || !Float.isFinite(amount)) {
            return;
        }
        setDigamma(entity, clampDigamma(getDigamma(entity) + amount));
    }

    public static void applyDigammaModifier(LivingEntity entity) {
        AttributeInstance maxHealth = entity.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) {
            return;
        }
        float digamma = getDigamma(entity);
        AttributeModifier previous = maxHealth.getModifier(DIGAMMA_UUID);
        if (digamma == 0.0F) {
            if (previous != null) {
                maxHealth.removeModifier(DIGAMMA_UUID);
            }
            return;
        }

        float healthModifier = (float) Math.pow(0.5D, digamma) - 1.0F;
        if (previous == null || previous.getAmount() != healthModifier
                || previous.getOperation() != AttributeModifier.Operation.MULTIPLY_TOTAL) {
            if (previous != null) {
                maxHealth.removeModifier(DIGAMMA_UUID);
            }
            maxHealth.addTransientModifier(new AttributeModifier(DIGAMMA_UUID, "digamma", healthModifier,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        if (entity.getHealth() > entity.getMaxHealth() && entity.getMaxHealth() > 0.0F) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    public static void handleFatalDigamma(LivingEntity entity) {
        if (RadiationUtil.isPlayerRadiationImmune(entity) || entity.level().isClientSide || !entity.isAlive()) {
            return;
        }
        float digamma = getDigamma(entity);
        if (entity.getMaxHealth() > 0.0F && digamma < 10.0F) {
            return;
        }
        entity.setAbsorptionAmount(0.0F);
        var source = ModDamageSources.digamma(entity.level());
        entity.hurt(source, 500.0F);
        boolean needsDeathCallback = entity.isAlive();
        entity.setHealth(0.0F);
        if (needsDeathCallback) {
            entity.die(source);
        }
        ParticleUtil.spawnSweat(entity, Blocks.SOUL_SAND, 0, 50, 50.0D);
    }

    private static void awardDigammaAchievements(LivingEntity entity, float digamma) {
        if (!(entity instanceof ServerPlayer player) || RadiationUtil.isPlayerRadiationImmune(player)) {
            return;
        }
        if (digamma > 0.0F) {
            AchievementHandler.award(player, AchievementHandler.DIGAMMA_SEE);
        }
        if (digamma >= 2.0F) {
            AchievementHandler.award(player, AchievementHandler.DIGAMMA_FEEL);
        }
        if (digamma >= 10.0F) {
            AchievementHandler.award(player, AchievementHandler.DIGAMMA_KNOW);
        }
    }

    public static float getRadEnv(LivingEntity entity) {
        ExposureBuffer buffer = EXPOSURE.get(entity);
        return buffer == null ? 0.0F : buffer.current;
    }

    public static void setRadEnv(LivingEntity entity, float radiation) {
        EXPOSURE.computeIfAbsent(entity, ignored -> new ExposureBuffer()).current = finiteOrZero(radiation);
    }

    public static float getRadBuf(LivingEntity entity) {
        ExposureBuffer buffer = EXPOSURE.get(entity);
        return buffer == null ? 0.0F : buffer.previous;
    }

    public static void setRadBuf(LivingEntity entity, float radiation) {
        EXPOSURE.computeIfAbsent(entity, ignored -> new ExposureBuffer()).previous = finiteOrZero(radiation);
    }

    public static void flushEnvironmentBuffer(LivingEntity entity) {
        ExposureBuffer buffer = EXPOSURE.get(entity);
        if (buffer != null) {
            buffer.previous = buffer.current;
            buffer.current = 0.0F;
        }
    }

    public static int getAsbestos(LivingEntity entity) {
        if (RadiationConfig.asbestosHazardDisabled()) {
            return 0;
        }
        return getTag(entity).getInt(TAG_ASBESTOS);
    }

    public static int getStoredAsbestos(LivingEntity entity) {
        return getTag(entity).getInt(TAG_ASBESTOS);
    }

    public static void setAsbestos(LivingEntity entity, int asbestos) {
        if (RadiationConfig.asbestosHazardDisabled()) {
            return;
        }
        int value = asbestos;
        if (value >= MAX_ASBESTOS) {
            getTag(entity).putInt(TAG_ASBESTOS, 0);
            entity.hurt(ModDamageSources.asbestos(entity.level()), 1000.0F);
        } else {
            getTag(entity).putInt(TAG_ASBESTOS, value);
        }
    }

    public static void incrementAsbestos(LivingEntity entity, int amount) {
        if (RadiationConfig.asbestosHazardDisabled()) {
            return;
        }
        setAsbestos(entity, getAsbestos(entity) + amount);
        informGasHazard(entity, "info.asbestos");
    }

    public static int getBombTimer(LivingEntity entity) {
        return getTag(entity).getInt(TAG_BOMB_TIMER);
    }

    public static void setBombTimer(LivingEntity entity, int bombTimer) {
        getTag(entity).putInt(TAG_BOMB_TIMER, bombTimer);
    }

    public static int getContagion(LivingEntity entity) {
        return getTag(entity).getInt(TAG_CONTAGION);
    }

    public static int getStoredContagion(LivingEntity entity) {
        return getTag(entity).getInt(TAG_CONTAGION);
    }

    public static void setContagion(LivingEntity entity, int contagion) {
        getTag(entity).putInt(TAG_CONTAGION, contagion);
    }

    public static int getBlackLung(LivingEntity entity) {
        if (RadiationConfig.coalHazardDisabled()) {
            return 0;
        }
        return getTag(entity).getInt(TAG_BLACK_LUNG);
    }

    public static int getStoredBlackLung(LivingEntity entity) {
        return getTag(entity).getInt(TAG_BLACK_LUNG);
    }

    public static void setBlackLung(LivingEntity entity, int blackLung) {
        if (RadiationConfig.coalHazardDisabled()) {
            return;
        }
        int value = blackLung;
        if (value >= MAX_BLACK_LUNG) {
            getTag(entity).putInt(TAG_BLACK_LUNG, 0);
            entity.hurt(ModDamageSources.blackLung(entity.level()), 1000.0F);
        } else {
            getTag(entity).putInt(TAG_BLACK_LUNG, value);
        }
    }

    public static void incrementBlackLung(LivingEntity entity, int amount) {
        if (RadiationConfig.coalHazardDisabled()) {
            return;
        }
        setBlackLung(entity, getBlackLung(entity) + amount);
        informGasHazard(entity, "info.coaldust");
    }

    public static int getOil(LivingEntity entity) {
        return getTag(entity).getInt(TAG_OIL);
    }

    public static void setOil(LivingEntity entity, int oil) {
        getTag(entity).putInt(TAG_OIL, oil);
    }

    public static int getFire(LivingEntity entity) {
        return getTag(entity).getInt(TAG_FIRE);
    }

    public static void setFire(LivingEntity entity, int fire) {
        getTag(entity).putInt(TAG_FIRE, fire);
    }

    public static int getPhosphorus(LivingEntity entity) {
        return getTag(entity).getInt(TAG_PHOSPHORUS);
    }

    public static void setPhosphorus(LivingEntity entity, int phosphorus) {
        getTag(entity).putInt(TAG_PHOSPHORUS, phosphorus);
    }

    public static int getBalefire(LivingEntity entity) {
        return getTag(entity).getInt(TAG_BALEFIRE);
    }

    public static void setBalefire(LivingEntity entity, int balefire) {
        getTag(entity).putInt(TAG_BALEFIRE, balefire);
    }

    public static int getBlackFire(LivingEntity entity) {
        return getTag(entity).getInt(TAG_BLACK_FIRE);
    }

    public static void setBlackFire(LivingEntity entity, int blackFire) {
        getTag(entity).putInt(TAG_BLACK_FIRE, blackFire);
    }

    public static ListTag getContamination(LivingEntity entity) {
        CompoundTag tag = getTag(entity);
        return legacyContaminationFromTag(tag);
    }

    public static void setContamination(LivingEntity entity, ListTag contamination) {
        CompoundTag tag = getTag(entity);
        writeLegacyContamination(tag, contamination);
    }

    public static void applySyncedData(LivingEntity entity, float radiation, float digamma, float radBuf,
            int asbestos, int blackLung, int bombTimer, int contagion, int oil, int fire, int phosphorus,
            int balefire, int blackFire, ListTag contamination) {
        CompoundTag tag = getTag(entity);
        tag.putFloat(TAG_RADIATION, finiteOrZero(radiation));
        tag.putFloat(TAG_DIGAMMA, finiteOrZero(digamma));
        setRadBuf(entity, radBuf);
        tag.putInt(TAG_ASBESTOS, asbestos);
        tag.putInt(TAG_BLACK_LUNG, blackLung);
        tag.putInt(TAG_BOMB_TIMER, bombTimer);
        tag.putInt(TAG_CONTAGION, contagion);
        tag.putInt(TAG_OIL, oil);
        tag.putInt(TAG_FIRE, fire);
        tag.putInt(TAG_PHOSPHORUS, phosphorus);
        tag.putInt(TAG_BALEFIRE, balefire);
        tag.putInt(TAG_BLACK_FIRE, blackFire);
        setContamination(entity, contamination == null ? new ListTag() : contamination);
        applyDigammaModifier(entity);
    }

    public static void applyLegacySyncedData(LivingEntity entity, float radiation, float digamma,
            int asbestos, int bombTimer, int contagion, int blackLung, int oil, ListTag contamination) {
        CompoundTag tag = getTag(entity);
        tag.putFloat(TAG_RADIATION, finiteOrZero(radiation));
        tag.putFloat(TAG_DIGAMMA, finiteOrZero(digamma));
        tag.putInt(TAG_ASBESTOS, asbestos);
        tag.putInt(TAG_BOMB_TIMER, bombTimer);
        tag.putInt(TAG_CONTAGION, contagion);
        tag.putInt(TAG_BLACK_LUNG, blackLung);
        tag.putInt(TAG_OIL, oil);
        setContamination(entity, contamination == null ? new ListTag() : contamination);
        applyDigammaModifier(entity);
    }

    public static void addContamination(LivingEntity entity, float maxRad, int maxTime, int time, boolean ignoreArmor) {
        int safeMaxTime = Math.max(1, maxTime);
        CompoundTag effect = new CompoundTag();
        effect.putFloat(TAG_CONTAMINATION_MAX_RAD, finiteOrZero(maxRad));
        effect.putInt(TAG_CONTAMINATION_MAX_TIME, safeMaxTime);
        effect.putInt(TAG_CONTAMINATION_TIME, time);
        effect.putBoolean(TAG_CONTAMINATION_IGNORE_ARMOR, ignoreArmor);
        ListTag effects = getContamination(entity);
        effects.add(effect);
        setContamination(entity, effects);
    }

    public static List<ContaminationEffect> getContaminationEffects(LivingEntity entity) {
        ListTag contamination = getContamination(entity);
        List<ContaminationEffect> effects = new ArrayList<>(contamination.size());
        for (int i = 0; i < contamination.size(); i++) {
            CompoundTag effect = contamination.getCompound(i);
            effects.add(new ContaminationEffect(
                    finiteOrZero(effect.getFloat(TAG_CONTAMINATION_MAX_RAD)),
                    Math.max(1, effect.getInt(TAG_CONTAMINATION_MAX_TIME)),
                    effect.getInt(TAG_CONTAMINATION_TIME),
                    effect.getBoolean(TAG_CONTAMINATION_IGNORE_ARMOR)));
        }
        return effects;
    }

    public static int getContaminationCount(LivingEntity entity) {
        return getContamination(entity).size();
    }

    public static boolean removeContamination(LivingEntity entity, int index) {
        ListTag contamination = getContamination(entity);
        if (index < 0 || index >= contamination.size()) {
            return false;
        }
        contamination.remove(index);
        setContamination(entity, contamination);
        return true;
    }

    public static int clearContamination(LivingEntity entity) {
        int count = getContaminationCount(entity);
        setContamination(entity, new ListTag());
        return count;
    }

    public static List<ContaminationEffect> tickContamination(LivingEntity entity) {
        ListTag contamination = getContamination(entity);
        if (contamination.isEmpty()) {
            return List.of();
        }

        List<ContaminationEffect> active = new ArrayList<>(contamination.size());
        ListTag next = new ListTag();
        for (int i = 0; i < contamination.size(); i++) {
            CompoundTag effect = contamination.getCompound(i);
            int time = effect.getInt(TAG_CONTAMINATION_TIME);

            int maxTime = Math.max(1, effect.getInt(TAG_CONTAMINATION_MAX_TIME));
            float maxRad = finiteOrZero(effect.getFloat(TAG_CONTAMINATION_MAX_RAD));
            boolean ignoreArmor = effect.getBoolean(TAG_CONTAMINATION_IGNORE_ARMOR);
            ContaminationEffect activeEffect = new ContaminationEffect(maxRad, maxTime, time, ignoreArmor);
            active.add(activeEffect);

            int nextTime = time - 1;
            if (nextTime > 0) {
                effect.putInt(TAG_CONTAMINATION_TIME, nextTime);
                effect.putInt(TAG_CONTAMINATION_MAX_TIME, maxTime);
                effect.putFloat(TAG_CONTAMINATION_MAX_RAD, maxRad);
                next.add(effect);
            }
        }
        setContamination(entity, next);
        return active;
    }

    public static void copyForRespawn(LivingEntity original, LivingEntity replacement) {
        EXPOSURE.remove(replacement);
        replacement.getPersistentData().remove(TAG_ROOT);
        replacement.getPersistentData().remove(TAG_PREVIOUS_ROOT);
    }

    public static CompoundTag writePersistentData(LivingEntity entity) {
        CompoundTag tag = getTag(entity).copy();
        normalizeLegacyContamination(tag);
        sanitizeFiniteFloats(tag);
        removeRuntimeBuffers(tag);
        applyLegacyMkuPersistenceGate(tag);
        return tag;
    }

    public static void readPersistentData(LivingEntity entity, CompoundTag data) {
        EXPOSURE.remove(entity);
        CompoundTag tag = data == null ? new CompoundTag() : data.copy();
        migrateTemporaryContaminationList(tag);
        removeRuntimeBuffers(tag);
        normalizeLegacyContamination(tag);
        sanitizeFiniteFloats(tag);
        applyLegacyMkuPersistenceGate(tag);
        entity.getPersistentData().put(TAG_ROOT, tag);
        entity.getPersistentData().remove(TAG_PREVIOUS_ROOT);
        applyDigammaModifier(entity);
    }

    public static void saveNBTData(LivingEntity entity, CompoundTag nbt) {
        if (nbt != null) {
            nbt.put(TAG_ROOT, writePersistentData(entity));
        }
    }

    public static void loadNBTData(LivingEntity entity, CompoundTag nbt) {
        if (nbt == null) {
            return;
        }
        if (nbt.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            readPersistentData(entity, nbt.getCompound(TAG_ROOT));
        } else if (nbt.contains(TAG_PREVIOUS_ROOT, Tag.TAG_COMPOUND)) {
            readPersistentData(entity, nbt.getCompound(TAG_PREVIOUS_ROOT));
        }
    }

    private static CompoundTag getTag(LivingEntity entity) {
        CompoundTag persistentData = entity.getPersistentData();
        if (!persistentData.contains(TAG_ROOT, Tag.TAG_COMPOUND)) {
            CompoundTag tag = persistentData.contains(TAG_PREVIOUS_ROOT, Tag.TAG_COMPOUND)
                    ? persistentData.getCompound(TAG_PREVIOUS_ROOT).copy()
                    : new CompoundTag();
            migrateTemporaryContaminationList(tag);
            removeRuntimeBuffers(tag);
            normalizeLegacyContamination(tag);
            persistentData.put(TAG_ROOT, tag);
            persistentData.remove(TAG_PREVIOUS_ROOT);
        } else {
            CompoundTag tag = persistentData.getCompound(TAG_ROOT);
            migrateTemporaryContaminationList(tag);
            // Native ForgeData loads bypass readPersistentData. Discard samples left by
            // earlier builds, but do not copy and rewrite the entire queue on every getter.
            if (tag.contains(TAG_RAD_ENV) || tag.contains(TAG_RAD_BUF)) {
                removeRuntimeBuffers(tag);
                normalizeLegacyContamination(tag);
                sanitizeFiniteFloats(tag);
            }
        }
        return persistentData.getCompound(TAG_ROOT);
    }

    private static void migrateTemporaryContaminationList(CompoundTag tag) {
        if (!tag.contains(TAG_CONTAMINATION, Tag.TAG_LIST)) {
            return;
        }
        if (tag.getInt(TAG_LEGACY_CONTAMINATION_COUNT) > 0) {
            tag.remove(TAG_CONTAMINATION);
            return;
        }

        ListTag contamination = tag.getList(TAG_CONTAMINATION, Tag.TAG_COMPOUND);
        writeLegacyContamination(tag, contamination);
        tag.remove(TAG_CONTAMINATION);
    }

    private static ListTag legacyContaminationFromTag(CompoundTag tag) {
        ListTag contamination = new ListTag();
        int count = tag.getInt(TAG_LEGACY_CONTAMINATION_COUNT);
        for (int i = 0; i < count; i++) {
            String key = "cont_" + i;
            if (tag.contains(key, Tag.TAG_COMPOUND)) {
                CompoundTag effect = tag.getCompound(key).copy();
                sanitizeFiniteFloat(effect, TAG_CONTAMINATION_MAX_RAD);
                contamination.add(effect);
            }
        }
        return contamination;
    }

    private static void writeLegacyContamination(CompoundTag tag, ListTag contamination) {
        clearLegacyContamination(tag);
        ListTag safeContamination = contamination == null ? new ListTag() : contamination;
        tag.putInt(TAG_LEGACY_CONTAMINATION_COUNT, safeContamination.size());
        for (int i = 0; i < safeContamination.size(); i++) {
            CompoundTag effect = safeContamination.getCompound(i).copy();
            sanitizeFiniteFloat(effect, TAG_CONTAMINATION_MAX_RAD);
            tag.put("cont_" + i, effect);
        }
    }

    private static void normalizeLegacyContamination(CompoundTag tag) {
        writeLegacyContamination(tag, legacyContaminationFromTag(tag));
    }

    private static void clearLegacyContamination(CompoundTag tag) {
        for (String key : new ArrayList<>(tag.getAllKeys())) {
            if (isLegacyContaminationKey(key)) {
                tag.remove(key);
            }
        }
        tag.putInt(TAG_LEGACY_CONTAMINATION_COUNT, 0);
        tag.remove(TAG_CONTAMINATION);
    }

    private static boolean isLegacyContaminationKey(String key) {
        if (key == null || !key.startsWith("cont_") || key.length() == 5) {
            return false;
        }
        for (int i = 5; i < key.length(); i++) {
            if (!Character.isDigit(key.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private static void removeRuntimeBuffers(CompoundTag tag) {
        tag.remove(TAG_RAD_ENV);
        tag.remove(TAG_RAD_BUF);
    }

    private static void applyLegacyMkuPersistenceGate(CompoundTag tag) {
        if (!ServerConfig.mkuEnabled()) {
            tag.remove(TAG_CONTAGION);
        }
    }

    private static void sanitizeFiniteFloats(CompoundTag tag) {
        sanitizeFiniteFloat(tag, TAG_RADIATION);
        sanitizeFiniteFloat(tag, TAG_DIGAMMA);
        sanitizeFiniteFloat(tag, TAG_RAD_ENV);
        sanitizeFiniteFloat(tag, TAG_RAD_BUF);
    }

    private static void sanitizeFiniteFloat(CompoundTag tag, String key) {
        if (tag.contains(key) && !Float.isFinite(tag.getFloat(key))) {
            tag.putFloat(key, 0.0F);
        }
    }

    private static float clampPlayerRadiation(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Mth.clamp(value, 0.0F, RadiationConstants.MAX_PLAYER_RADIATION);
    }

    private static float clampDigamma(float value) {
        if (!Float.isFinite(value)) {
            return 0.0F;
        }
        return Mth.clamp(value, 0.0F, 10.0F);
    }

    private static float finiteOrZero(float value) {
        return Float.isFinite(value) ? value : 0.0F;
    }

    private static void informGasHazard(LivingEntity entity, String translationKey) {
        if (entity instanceof ServerPlayer player) {
            ModMessages.informPlayer(player, Component.translatable(translationKey).withStyle(ChatFormatting.RED),
                    INFORM_ID_GAS_HAZARD, INFORM_GAS_HAZARD_MILLIS);
        }
    }

    public record ContaminationEffect(float maxRad, int maxTime, int time, boolean ignoreArmor) {
        public ContaminationEffect {
            maxRad = finiteOrZero(maxRad);
            maxTime = Math.max(1, maxTime);
        }

        public float currentRadiation() {
            return maxRad * ((float) time / (float) maxTime);
        }
    }

    private RadiationData() {
    }
}
