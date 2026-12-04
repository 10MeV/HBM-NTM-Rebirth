package com.hbm.ntm.sound;

import com.hbm.ntm.HbmNtm;
import net.minecraft.resources.ResourceLocation;

public enum LegacySirenTrack {
    NULL(" ", null, null, SoundType.SOUND, 0, 0),
    HATCH("text.hbm_ntm_rebirth.d564a2ed2f9d", "hbm_ntm_rebirth:alarm.hatch", "alarm.hatch", SoundType.LOOP, 3358839, 250),
    ATUOPILOT("text.hbm_ntm_rebirth.5dde4bf4c2d6", "hbm_ntm_rebirth:alarm.autopilot", "alarm.autopilot", SoundType.LOOP, 11908533, 50),
    AMS_SIREN("text.hbm_ntm_rebirth.cb01f62ab1a4", "hbm_ntm_rebirth:alarm.amsSiren", "alarm.ams_siren", SoundType.LOOP, 15055698, 50),
    BLAST_DOOR("text.hbm_ntm_rebirth.8e5cf9f9c5a3", "hbm_ntm_rebirth:alarm.blastDoorAlarm", "alarm.blast_door_alarm", SoundType.LOOP, 11665408, 50),
    APC_LOOP("text.hbm_ntm_rebirth.072a0cfbe3be", "hbm_ntm_rebirth:alarm.apcLoop", "alarm.apc_loop", SoundType.LOOP, 3565216, 50),
    KLAXON("text.hbm_ntm_rebirth.4946467bcbab", "hbm_ntm_rebirth:alarm.klaxon", "alarm.klaxon", SoundType.LOOP, 8421504, 50),
    KLAXON_A("text.hbm_ntm_rebirth.06c7421626c9", "hbm_ntm_rebirth:alarm.foKlaxonA", "alarm.fo_klaxon_a", SoundType.LOOP, 0x8c810b, 50),
    KLAXON_B("text.hbm_ntm_rebirth.ad471ec2c619", "hbm_ntm_rebirth:alarm.foKlaxonB", "alarm.fo_klaxon_b", SoundType.LOOP, 0x76818e, 50),
    SIREN("text.hbm_ntm_rebirth.d46196f630a3", "hbm_ntm_rebirth:alarm.regularSiren", "alarm.regular_siren", SoundType.LOOP, 6684672, 100),
    CLASSIC("text.hbm_ntm_rebirth.8003c94b5de6", "hbm_ntm_rebirth:alarm.classic", "alarm.classic", SoundType.LOOP, 0xc0cfe8, 100),
    BANK_ALARM("text.hbm_ntm_rebirth.e7c861a89308", "hbm_ntm_rebirth:alarm.bankAlarm", "alarm.bank_alarm", SoundType.LOOP, 3572962, 100),
    BEEP_SIREN("text.hbm_ntm_rebirth.b38d3e3e9ae8", "hbm_ntm_rebirth:alarm.beepSiren", "alarm.beep_siren", SoundType.LOOP, 13882323, 100),
    CONTAINER_ALARM("text.hbm_ntm_rebirth.b9de8d660754", "hbm_ntm_rebirth:alarm.containerAlarm", "alarm.container_alarm", SoundType.LOOP, 14727839, 100),
    SWEEP_SIREN("text.hbm_ntm_rebirth.c3c28cb3bad9", "hbm_ntm_rebirth:alarm.sweepSiren", "alarm.sweep_siren", SoundType.LOOP, 15592026, 500),
    STRIDER_SIREN("text.hbm_ntm_rebirth.086df35880fc", "hbm_ntm_rebirth:alarm.striderSiren", "alarm.strider_siren", SoundType.LOOP, 11250586, 500),
    AIR_RAID("text.hbm_ntm_rebirth.e976a7656585", "hbm_ntm_rebirth:alarm.airRaid", "alarm.air_raid", SoundType.LOOP, 0xDF3795, 500),
    NOSTROMO_SIREN("text.hbm_ntm_rebirth.60f5d1c740b7", "hbm_ntm_rebirth:alarm.nostromoSiren", "alarm.nostromo_siren", SoundType.LOOP, 0x5dd800, 100),
    EAS_ALARM("text.hbm_ntm_rebirth.9c1792500f2c", "hbm_ntm_rebirth:alarm.easAlarm", "alarm.eas_alarm", SoundType.LOOP, 0xb3a8c1, 50),
    APC_PASS("text.hbm_ntm_rebirth.f7f6db9cf1cb", "hbm_ntm_rebirth:alarm.apcPass", "alarm.apc_pass", SoundType.PASS, 3422163, 50),
    RAZORTRAIN("text.hbm_ntm_rebirth.14ed925816ae", "hbm_ntm_rebirth:alarm.razortrainHorn", "alarm.razortrain_horn", SoundType.SOUND, 7819501, 250);

    private static final LegacySirenTrack[] VALUES = values();

    private final String title;
    private final String legacySoundId;
    private final String eventPath;
    private final ResourceLocation eventLocation;
    private final SoundType type;
    private final int color;
    private final int volume;

    LegacySirenTrack(String title, String legacySoundId, String eventPath, SoundType type, int color, int volume) {
        this.title = title;
        this.legacySoundId = legacySoundId;
        this.eventPath = eventPath;
        this.eventLocation = eventPath == null ? null : new ResourceLocation(HbmNtm.MOD_ID, eventPath);
        this.type = type;
        this.color = color;
        this.volume = volume;
    }

    public int id() {
        return ordinal();
    }

    public String title() {
        return titleComponent().getString();
    }

    public net.minecraft.network.chat.Component titleComponent() {
        return title.isBlank() ? net.minecraft.network.chat.Component.literal(title)
                : net.minecraft.network.chat.Component.translatable(title);
    }

    public String legacySoundId() {
        return legacySoundId;
    }

    public String eventPath() {
        return eventPath;
    }

    public ResourceLocation eventLocation() {
        return eventLocation;
    }

    public SoundType type() {
        return type;
    }

    public int color() {
        return color;
    }

    public int volume() {
        return volume;
    }

    public boolean hasSound() {
        return eventLocation != null;
    }

    public static LegacySirenTrack byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : NULL;
    }

    public enum SoundType {
        LOOP,
        PASS,
        SOUND
    }
}
