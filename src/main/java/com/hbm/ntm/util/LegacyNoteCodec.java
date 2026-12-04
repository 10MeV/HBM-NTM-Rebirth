package com.hbm.ntm.util;

import java.util.function.IntFunction;

/** Shared wire spelling/parser while each compatibility API keeps its own enum and tuple types. */
public final class LegacyNoteCodec {
    private LegacyNoteCodec() {
    }

    public static void append(StringBuilder beat, Enum<?> instrument, Enum<?> note, Enum<?> octave) {
        if (!beat.isEmpty()) {
            beat.append('-');
        }
        beat.append(instrument.ordinal()).append(':').append(note.ordinal()).append(':').append(octave.ordinal());
    }

    public static <T> T[] translate(String beat, IntFunction<T[]> array, NoteFactory<T> factory) {
        if (beat == null || beat.isEmpty()) {
            return array.apply(0);
        }
        String[] hits = beat.split("-");
        T[] notes = array.apply(hits.length);
        try {
            for (int i = 0; i < hits.length; i++) {
                String[] components = hits[i].split(":");
                notes[i] = factory.create(components);
            }
            return notes;
        } catch (Exception ignored) {
            return array.apply(0);
        }
    }

    @FunctionalInterface
    public interface NoteFactory<T> {
        T create(String[] components);
    }
}
