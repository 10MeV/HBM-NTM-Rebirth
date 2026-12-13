package com.hbm.ntm.block;

import java.util.Locale;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;

public final class TrinketVariant {
    public static final String TAG_VARIANT = "Variant";

    private static final String[] BOBBLEHEAD = {
            "NONE",
            "STRENGTH",
            "PERCEPTION",
            "ENDURANCE",
            "CHARISMA",
            "INTELLIGENCE",
            "AGILITY",
            "LUCK",
            "BOB",
            "FRIZZLE",
            "PU238",
            "VT",
            "DOC",
            "BLUEHAT",
            "PHEO",
            "ADAM29",
            "UFFR",
            "VAER",
            "NOS",
            "DRILLGON",
            "CIRNO",
            "MICROWAVE",
            "PEEP",
            "MELLOW",
            "ABEL"
    };

    private static final String[] SNOWGLOBE = {
            "NONE",
            "RIVETCITY",
            "TENPENNYTOWER",
            "LUCKY38",
            "SIERRAMADRE",
            "PRYDWEN"
    };

    private static final String[] PLUSHIE = {
            "NONE",
            "YOMI",
            "NUMBERNINE",
            "HUNDUN",
            "DERG",
            "TETO",
            "FATO"
    };

    public static int variantCount(Kind kind) {
        return names(kind).length;
    }

    public static int firstCreativeVariant(Kind kind) {
        return Math.min(1, variantCount(kind) - 1);
    }

    public static int clamp(Kind kind, int variant) {
        return Math.max(0, Math.min(variant, variantCount(kind) - 1));
    }

    public static String name(Kind kind, int variant) {
        return names(kind)[clamp(kind, variant)];
    }

    public static String texture(Kind kind, int variant) {
        String name = name(kind, variant);
        if (kind == Kind.BOBBLEHEAD) {
            return switch (name) {
                case "STRENGTH", "PERCEPTION", "ENDURANCE", "CHARISMA", "INTELLIGENCE", "AGILITY", "LUCK" -> "vaultboy";
                case "BOB" -> "hbm";
                case "PU238" -> "pellet";
                case "DOC" -> "doctor17ph";
                case "BLUEHAT" -> "thebluehat";
                case "DRILLGON" -> "drillgon200";
                case "MELLOW" -> "mellowrpg8";
                default -> name.toLowerCase(Locale.ROOT);
            };
        }
        if (kind == Kind.SNOWGLOBE) {
            return "snowglobe_features";
        }
        return switch (name) {
            case "HUNDUN" -> "hundun";
            case "DERG" -> "derg";
            default -> "yomi";
        };
    }

    public static String displayKey(Kind kind, int variant) {
        return "tooltip.hbm_ntm_rebirth." + switch (kind) {
            case BOBBLEHEAD -> "bobblehead";
            case SNOWGLOBE -> "snowglobe";
            case PLUSHIE -> "plushie";
        } + "." + name(kind, variant).toLowerCase(Locale.ROOT);
    }

    public static String snowglobeLabel(int variant) {
        return switch (name(Kind.SNOWGLOBE, variant)) {
            case "RIVETCITY" -> "Rivet City";
            case "TENPENNYTOWER" -> "Tenpenny Tower";
            case "LUCKY38" -> "Lucky 38";
            case "SIERRAMADRE" -> "Sierra Madre";
            case "PRYDWEN" -> "The Prydwen";
            default -> "NONE";
        };
    }

    public static String modelSuffix(Kind kind, int variant) {
        return name(kind, variant).toLowerCase(Locale.ROOT);
    }

    /** Text shown by the old client-only bobblehead/snowglobe panels. */
    public static List<Component> infoLines(Kind kind, int variant) {
        int safeVariant = clamp(kind, variant);
        List<Component> lines = new ArrayList<>();
        if (kind == Kind.BOBBLEHEAD) {
            lines.add(Component.translatable("text.hbm_ntm_rebirth.dfbb7c2bfa1d"));
            lines.add(Component.literal(bobbleTitle(safeVariant)));
            String contribution = bobbleContribution(safeVariant);
            if (contribution != null) {
                lines.add(Component.translatable("text.hbm_ntm_rebirth.63f1f3de6d8e"));
                addSplit(lines, contribution);
            }
            String inscription = bobbleInscription(safeVariant);
            if (inscription != null) {
                lines.add(Component.translatable("text.hbm_ntm_rebirth.32a050bc0fbc"));
                addSplit(lines, inscription);
            }
            return lines;
        }
        lines.add(Component.translatable("text.hbm_ntm_rebirth.fefd82189084"));
        lines.add(Component.translatable(displayKey(Kind.SNOWGLOBE, safeVariant)));
        String inscription = snowglobeInscription(safeVariant);
        if (inscription != null) {
            lines.add(Component.translatable("text.hbm_ntm_rebirth.32a050bc0fbc"));
            addSplit(lines, inscription);
        }
        return lines;
    }

    private static void addSplit(List<Component> lines, String value) {
        for (String part : value.split("\\$")) {
            lines.add(Component.literal(part));
        }
    }

    private static String bobbleTitle(int variant) {
        return switch (name(Kind.BOBBLEHEAD, variant)) {
            case "BOB" -> "Robert \"The Bobcat\" Katzinsky";
            case "FRIZZLE" -> "Frooz";
            case "PU238" -> "Pu-238";
            case "VT" -> "VT-6/24";
            case "DOC" -> "The Doctor";
            case "BLUEHAT" -> "The Blue Hat";
            case "PHEO" -> "Pheo";
            case "ADAM29" -> "Adam29";
            case "UFFR" -> "UFFR";
            case "VAER" -> "vaer";
            case "NOS" -> "Dr Nostalgia";
            case "DRILLGON" -> "Drillgon200";
            case "CIRNO" -> "Cirno";
            case "MICROWAVE" -> "Microwave";
            case "PEEP" -> "Peep";
            case "MELLOW" -> animatedMellowTitle();
            case "ABEL" -> "Abel1502";
            default -> name(Kind.BOBBLEHEAD, variant);
        };
    }

    /** Exact 1.7.10 GUIScreenBobble MELLOW title interpolation. */
    private static String animatedMellowTitle() {
        char[] source = "MELLOWARPEGGIATION".toCharArray();
        char[] target = "GEORGEWILLIAMPATON".toCharArray();
        boolean[] paired = new boolean[target.length];
        double t = Math.sin(System.currentTimeMillis() / 1500.0D) * 0.75D + 0.5D;
        List<LetterTarget> letters = new ArrayList<>();
        for (int sourceIndex = 0; sourceIndex < source.length; sourceIndex++) {
            for (int targetIndex = 0; targetIndex < target.length; targetIndex++) {
                if (source[sourceIndex] == target[targetIndex] && !paired[targetIndex]) {
                    letters.add(new LetterTarget(lerp(sourceIndex, targetIndex, t), source[sourceIndex]));
                    paired[targetIndex] = true;
                    break;
                }
            }
        }
        letters.sort(Comparator.comparingDouble(LetterTarget::position));
        StringBuilder title = new StringBuilder(letters.size());
        for (LetterTarget letter : letters) {
            title.append(letter.letter());
        }
        return title.toString();
    }

    private static double lerp(double from, double to, double progress) {
        progress = Math.max(0.0D, Math.min(progress, 1.0D));
        return from * (1.0D - progress) + to * progress;
    }

    private record LetterTarget(double position, char letter) {
    }

    private static String bobbleContribution(int variant) {
        return switch (name(Kind.BOBBLEHEAD, variant)) {
            case "BOB" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.05d700074e4e").getString();
            case "FRIZZLE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.cbbc7c7e9ecd").getString();
            case "PU238" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.0a1d25b24ee5").getString();
            case "VT" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.130b752ef8aa").getString();
            case "DOC" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.81d2fbdef99e").getString();
            case "BLUEHAT" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.b5779457b399").getString();
            case "PHEO" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.97138761e776").getString();
            case "ADAM29" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.81b0603ad62f").getString();
            case "VAER" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.48e84e5dd0d3").getString();
            case "NOS" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.6fd56013bacf").getString();
            case "DRILLGON" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.08b446bc8d09").getString();
            case "CIRNO" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.5e7b0d62f950").getString();
            case "MICROWAVE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.9dc7b106e74d").getString();
            case "PEEP" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.f572c1f35570").getString();
            case "MELLOW" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.ec97a8161bd4").getString();
            default -> null;
        };
    }

    private static String bobbleInscription(int variant) {
        return switch (name(Kind.BOBBLEHEAD, variant)) {
            case "STRENGTH" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.7d66643006ff").getString();
            case "PERCEPTION" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e2d2a90fe08e").getString();
            case "ENDURANCE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.803919daa775").getString();
            case "CHARISMA" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e5080618e71d").getString();
            case "INTELLIGENCE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e72088d29f17").getString();
            case "AGILITY" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.65466529afc2").getString();
            case "LUCK" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.7d6f44ae23bb").getString();
            case "BOB" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.f52506571604").getString() + System.getProperty("user.name");
            case "FRIZZLE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.9e3f1fe56cb2").getString();
            case "VT" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.2378d4c50a69").getString();
            case "DOC" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.9baa59600381").getString();
            case "BLUEHAT" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.f6f4bd7c4dce").getString();
            case "PHEO" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.199c29923b39").getString();
            case "ADAM29" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.ab9833dff65e").getString();
            case "UFFR" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.2044a66152e9").getString();
            case "VAER" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.3861094a8288").getString();
            case "NOS" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.85cf755a92a0").getString();
            case "CIRNO" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.55ec3ee6641a").getString();
            case "MICROWAVE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.6cb2444e188c").getString();
            case "PEEP" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.31987950fb8c").getString();
            case "MELLOW" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.597c715e896d").getString();
            case "ABEL" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.dea0ef787214").getString();
            default -> null;
        };
    }

    private static String snowglobeInscription(int variant) {
        return switch (name(Kind.SNOWGLOBE, variant)) {
            case "RIVETCITY" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.b1312eacb1d7").getString();
            case "TENPENNYTOWER" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.62478acfeef7").getString();
            case "LUCKY38" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.e6640736486f").getString();
            case "SIERRAMADRE" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.6628e03de029").getString();
            case "PRYDWEN" -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.fe67929984c1").getString();
            default -> null;
        };
    }

    private static String[] names(Kind kind) {
        return switch (kind) {
            case BOBBLEHEAD -> BOBBLEHEAD;
            case SNOWGLOBE -> SNOWGLOBE;
            case PLUSHIE -> PLUSHIE;
        };
    }

    public enum Kind {
        BOBBLEHEAD,
        SNOWGLOBE,
        PLUSHIE
    }

    private TrinketVariant() {
    }
}
