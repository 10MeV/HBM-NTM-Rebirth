package com.hbm.ntm.fluid.trait;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public final class SimpleFluidTraits {
    public static final Gaseous GASEOUS = new Gaseous();
    public static final GaseousAtRoomTemperature GASEOUS_AT_ROOM_TEMPERATURE = new GaseousAtRoomTemperature();
    public static final Liquid LIQUID = new Liquid();
    public static final Viscous VISCOUS = new Viscous();
    public static final Plasma PLASMA = new Plasma();
    public static final Antimatter ANTIMATTER = new Antimatter();
    public static final LeadContainer LEAD_CONTAINER = new LeadContainer();
    public static final Delicious DELICIOUS = new Delicious();
    public static final NoId NO_ID = new NoId();
    public static final NoContainer NO_CONTAINER = new NoContainer();
    public static final Unsiphonable UNSIPHONABLE = new Unsiphonable();

    public static class Gaseous extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.0135854cd4f5").withStyle(ChatFormatting.BLUE));
        }
    }

    public static class GaseousAtRoomTemperature extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.3a9e3b4aeeca").withStyle(ChatFormatting.BLUE));
        }
    }

    public static class Liquid extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.46b18cd497dd").withStyle(ChatFormatting.BLUE));
        }
    }

    public static class Viscous extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.9d0d6a227637").withStyle(ChatFormatting.BLUE));
        }
    }

    public static class Plasma extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.99d24e01bfa0").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    public static class Antimatter extends FluidTrait {
        @Override
        public void addInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.cf95edb7d2f2").withStyle(ChatFormatting.DARK_RED));
        }
    }

    public static class LeadContainer extends FluidTrait {
        @Override
        public void addInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.b65919fddf34").withStyle(ChatFormatting.DARK_RED));
        }
    }

    public static class Delicious extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.b7d353488d90").withStyle(ChatFormatting.DARK_GREEN));
        }
    }

    public static class NoId extends FluidTrait {
    }

    public static class NoContainer extends FluidTrait {
    }

    public static class Unsiphonable extends FluidTrait {
        @Override
        public void addHiddenInfo(List<Component> info) {
            info.add(Component.translatable("text.hbm_ntm_rebirth.f9ce2e781035").withStyle(ChatFormatting.BLUE));
        }
    }

    private SimpleFluidTraits() {
    }
}
