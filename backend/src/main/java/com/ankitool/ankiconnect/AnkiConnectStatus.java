package com.ankitool.ankiconnect;

import java.time.Instant;

public record AnkiConnectStatus(
        boolean reachable,
        Integer version,
        long pendingCardCount,
        long pendingDeletionCount,
        long failedCardCount,
        Instant lastCheckedAt,
        String error
) {
}
