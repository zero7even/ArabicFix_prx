package me.Joutar0U.arabicFix.autoreply;

import java.util.Locale;

public enum MatchMode {
    EXACT,
    ANY_PHRASE,
    ALL_WORDS,
    WORD;

    public static MatchMode parse(String value) {
        if (value == null || value.isBlank()) {
            return ANY_PHRASE;
        }
        try {
            return value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_').equals("CONTAINS")
                    ? ANY_PHRASE
                    : MatchMode.valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_'));
        } catch (IllegalArgumentException ignored) {
            return ANY_PHRASE;
        }
    }
}
