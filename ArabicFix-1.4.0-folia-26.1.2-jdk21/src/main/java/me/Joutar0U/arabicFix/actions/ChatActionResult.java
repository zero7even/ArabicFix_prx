package me.Joutar0U.arabicFix.actions;

public record ChatActionResult(boolean matched, boolean cancelChatMessage) {
    public static final ChatActionResult NOT_MATCHED = new ChatActionResult(false, false);
}
