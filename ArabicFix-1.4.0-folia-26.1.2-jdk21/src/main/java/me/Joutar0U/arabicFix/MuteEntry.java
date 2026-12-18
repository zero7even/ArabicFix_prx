package me.Joutar0U.arabicFix;

import java.util.UUID;

public final class MuteEntry {
    private final UUID playerUuid;
    private final String playerName;
    private final String mutedBy;
    private final String reason;
    private final long createdAtMillis;
    private final long expiresAtMillis;

    public MuteEntry(UUID playerUuid, String playerName, String mutedBy, String reason, long createdAtMillis, long expiresAtMillis) {
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.mutedBy = mutedBy == null || mutedBy.isBlank() ? "Console" : mutedBy;
        this.reason = reason == null || reason.isBlank() ? "No reason" : reason;
        this.createdAtMillis = createdAtMillis;
        this.expiresAtMillis = expiresAtMillis;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getMutedBy() {
        return mutedBy;
    }

    public String getReason() {
        return reason;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public long getExpiresAtMillis() {
        return expiresAtMillis;
    }

    public boolean isPermanent() {
        return expiresAtMillis <= 0L;
    }

    public boolean isExpired() {
        return !isPermanent() && System.currentTimeMillis() >= expiresAtMillis;
    }
}
