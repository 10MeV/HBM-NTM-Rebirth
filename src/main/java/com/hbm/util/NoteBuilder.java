package com.hbm.util;

/**
 * Legacy 1.7.10 package bridge for note beat construction.
 */
@Deprecated(forRemoval = false)
public class NoteBuilder {
    private final StringBuilder beat = new StringBuilder();

    public static NoteBuilder start() {
        return new NoteBuilder();
    }

    public NoteBuilder add(Instrument instrument, Note note, Octave octave) {
        com.hbm.ntm.util.LegacyNoteCodec.append(beat, instrument, note, octave);
        return this;
    }

    public String end() {
        return beat.toString();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Tuple.Triplet<Instrument, Note, Octave>[] translate(String beat) {
        return com.hbm.ntm.util.LegacyNoteCodec.translate(beat, Tuple.Triplet[]::new, components -> {
            Instrument instrument = Instrument.values()[Integer.parseInt(components[0])];
            Note note = Note.values()[Integer.parseInt(components[1])];
            Octave octave = Octave.values()[Integer.parseInt(components[2])];
            return new Tuple.Triplet(instrument, note, octave);
        });
    }

    public enum Instrument {
        PIANO,
        BASSDRUM,
        SNARE,
        CLICKS,
        BASSGUITAR
    }

    public enum Note {
        F_SHARP,
        G,
        G_SHARP,
        A,
        A_SHARP,
        B,
        C,
        C_SHARP,
        D,
        D_SHARP,
        E,
        F
    }

    public enum Octave {
        LOW,
        MID,
        HIGH
    }
}
