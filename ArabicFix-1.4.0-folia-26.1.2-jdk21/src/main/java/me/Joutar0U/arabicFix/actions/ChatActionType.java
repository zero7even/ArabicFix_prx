package me.Joutar0U.arabicFix.actions;

import java.util.Locale;

public enum ChatActionType {
    COMMAND,
    REPLY,
    REPLY_AND_COMMAND;

    public static ChatActionType parse(String value) {
        if (value == null || value.isBlank()) {
            return COMMAND;
        }
        try {
            return ChatActionType.valueOf(value.trim()
                    .toUpperCase(Locale.ROOT)
                    .replace('-', '_')
                    .replace(' ', '_'));
        } catch (IllegalArgumentException ignored) {
            return COMMAND;
        }
    }

    public boolean runsCommand() {
        return this == COMMAND || this == REPLY_AND_COMMAND;
    }

    public boolean sendsReply() {
        return this == REPLY || this == REPLY_AND_COMMAND;
    }
}
