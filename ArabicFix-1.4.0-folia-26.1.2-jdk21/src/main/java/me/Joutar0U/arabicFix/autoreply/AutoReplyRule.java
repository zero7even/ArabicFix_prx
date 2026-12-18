package me.Joutar0U.arabicFix.autoreply;

import me.Joutar0U.arabicFix.text.MessageNormalizer;

import java.util.List;

public final class AutoReplyRule {
    private final String id;
    private final int priority;
    private final MatchMode matchMode;
    private final List<String> triggers;
    private final List<String> excludes;
    private final List<String> responses;
    private final int chancePercent;
    private final long globalCooldownMillis;
    private final long playerCooldownMillis;
    private final long delayTicks;

    public AutoReplyRule(
            String id,
            int priority,
            MatchMode matchMode,
            List<String> triggers,
            List<String> excludes,
            List<String> responses,
            int chancePercent,
            long globalCooldownMillis,
            long playerCooldownMillis,
            long delayTicks
    ) {
        this.id = id;
        this.priority = priority;
        this.matchMode = matchMode;
        this.triggers = triggers;
        this.excludes = excludes;
        this.responses = responses;
        this.chancePercent = chancePercent;
        this.globalCooldownMillis = globalCooldownMillis;
        this.playerCooldownMillis = playerCooldownMillis;
        this.delayTicks = delayTicks;
    }

    public boolean matches(String normalizedMessage) {
        for (String exclude : excludes) {
            if (!exclude.isEmpty() && normalizedMessage.contains(exclude)) {
                return false;
            }
        }

        return switch (matchMode) {
            case EXACT -> triggers.stream().anyMatch(normalizedMessage::equals);
            case ANY_PHRASE -> triggers.stream().anyMatch(trigger -> !trigger.isEmpty() && normalizedMessage.contains(trigger));
            case ALL_WORDS -> triggers.stream().allMatch(trigger -> MessageNormalizer.containsWord(normalizedMessage, trigger));
            case WORD -> triggers.stream().anyMatch(trigger -> MessageNormalizer.containsWord(normalizedMessage, trigger));
        };
    }

    public String id() {
        return id;
    }

    public int priority() {
        return priority;
    }

    public List<String> responses() {
        return responses;
    }

    public int chancePercent() {
        return chancePercent;
    }

    public long globalCooldownMillis() {
        return globalCooldownMillis;
    }

    public long playerCooldownMillis() {
        return playerCooldownMillis;
    }

    public long delayTicks() {
        return delayTicks;
    }
}
