package me.Joutar0U.arabicFix.moderation;

import java.util.List;

public record ModerationResult(
        boolean violation,
        String groupId,
        String language,
        String matchedRule,
        boolean blockMessage,
        long muteDurationMillis,
        String reason,
        boolean publicResponseEnabled,
        long publicResponseDelayTicks,
        List<String> publicResponses,
        List<String> privateMessages
) {
    public ModerationResult {
        groupId = groupId == null ? "" : groupId;
        language = language == null ? "ar" : language;
        matchedRule = matchedRule == null ? "" : matchedRule;
        reason = reason == null ? "" : reason;
        publicResponses = publicResponses == null ? List.of() : List.copyOf(publicResponses);
        privateMessages = privateMessages == null ? List.of() : List.copyOf(privateMessages);
    }

    public static ModerationResult allowed() {
        return new ModerationResult(
                false,
                "",
                "ar",
                "",
                true,
                0L,
                "",
                false,
                1L,
                List.of(),
                List.of()
        );
    }

    public static ModerationResult violation(
            String groupId,
            String language,
            String matchedRule,
            boolean blockMessage,
            long muteDurationMillis,
            String reason,
            boolean publicResponseEnabled,
            long publicResponseDelayTicks,
            List<String> publicResponses,
            List<String> privateMessages
    ) {
        return new ModerationResult(
                true,
                groupId,
                language,
                matchedRule,
                blockMessage,
                muteDurationMillis,
                reason,
                publicResponseEnabled,
                publicResponseDelayTicks,
                publicResponses,
                privateMessages
        );
    }
}
