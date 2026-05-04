package com.ankitool.ankiconnect;

import java.time.Instant;

public record AnkiConnectStatus(
        boolean reachable,
        Integer version,
        long pendingCardCount,
        long pendingDeletionCount,
        long failedCardCount,
        Instant lastCheckedAt,
        String error,
        AnkiAccountSyncState accountSyncState,
        Instant lastAccountSyncedAt,
        String accountSyncError
) {
    public AnkiConnectStatus(boolean reachable,
                             Integer version,
                             long pendingCardCount,
                             long pendingDeletionCount,
                             long failedCardCount,
                             Instant lastCheckedAt,
                             String error) {
        this(reachable,
                version,
                pendingCardCount,
                pendingDeletionCount,
                failedCardCount,
                lastCheckedAt,
                error,
                AnkiAccountSyncState.NOT_REQUESTED,
                null,
                null);
    }
}
