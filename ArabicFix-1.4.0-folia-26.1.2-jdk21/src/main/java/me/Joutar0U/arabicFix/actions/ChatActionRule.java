package me.Joutar0U.arabicFix.actions;

import me.Joutar0U.arabicFix.autoreply.MatchMode;
import me.Joutar0U.arabicFix.text.MessageNormalizer;

import java.util.List;

public final class ChatActionRule {
    private final String id;
    private final int priority;
    private final MatchMode matchMode;
    private final List<String> triggers;
    private final List<String> excludes;
    private final ChatActionType actionType;
    private final List<String> commands;
    private final List<String> responses;
    private final ReplyTarget replyTarget;
    private final boolean cancelChatMessage;
    private final String permission;
    private final long playerCooldownMillis;
    private final long delayTicks;

    public ChatActionRule(
            String id,
            int priority,
            MatchMode matchMode,
            List<String> triggers,
            List<String> excludes,
            ChatActionType actionType,
            List<String> commands,
            List<String> responses,
            ReplyTarget replyTarget,
            boolean cancelChatMessage,
            String permission,
            long playerCooldownMillis,
            long delayTicks
    ) {
        this.id = id;
        this.priority = priority;
        this.matchMode = matchMode;
        this.triggers = triggers;
        this.excludes = excludes;
        this.actionType = actionType;
        this.commands = commands;
        this.responses = responses;
        this.replyTarget = replyTarget;
        this.cancelChatMessage = cancelChatMessage;
        this.permission = permission == null ? "" : permission.trim();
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
            case ANY_PHRASE -> triggers.stream()
                    .anyMatch(trigger -> !trigger.isEmpty() && normalizedMessage.contains(trigger));
            case ALL_WORDS -> triggers.stream()
                    .allMatch(trigger -> MessageNormalizer.containsWord(normalizedMessage, trigger));
            case WORD -> triggers.stream()
                    .anyMatch(trigger -> MessageNormalizer.containsWord(normalizedMessage, trigger));
        };
    }

    public String id() {
        return id;
    }

    public int priority() {
        return priority;
    }

    public ChatActionType actionType() {
        return actionType;
    }

    public List<String> commands() {
        return commands;
    }

    public List<String> responses() {
        return responses;
    }

    public ReplyTarget replyTarget() {
        return replyTarget;
    }

    public boolean cancelChatMessage() {
        return cancelChatMessage;
    }

    public String permission() {
        return permission;
    }

    public long playerCooldownMillis() {
        return playerCooldownMillis;
    }

    public long delayTicks() {
        return delayTicks;
    }
}
