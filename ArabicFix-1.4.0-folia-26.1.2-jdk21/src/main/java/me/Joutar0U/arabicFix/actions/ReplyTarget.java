package me.Joutar0U.arabicFix.actions;

import java.util.Locale;

public enum ReplyTarget {
    PLAYER,
    ALL;

    public static ReplyTarget parse(String value) {
        if (value == null || value.isBlank()) {
            return PLAYER;
        }
        try {
            return ReplyTarget.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return PLAYER;
        }
    }
}
