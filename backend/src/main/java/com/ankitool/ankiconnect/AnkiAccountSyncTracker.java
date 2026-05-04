package com.ankitool.ankiconnect;

import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class AnkiAccountSyncTracker {

    private final AnkiConnectClient client;

    private volatile AnkiAccountSyncState accountSyncState = AnkiAccountSyncState.NOT_REQUESTED;
    private volatile Instant lastAccountSyncedAt;
    private volatile String accountSyncError;

    public AnkiAccountSyncTracker(AnkiConnectClient client) {
        this.client = client;
    }

    public void requestSync(AnkiConnectSettings settings) {
        try {
            client.sync(settings);
            accountSyncState = AnkiAccountSyncState.SYNCED;
            lastAccountSyncedAt = Instant.now();
            accountSyncError = null;
        } catch (AnkiConnectException ex) {
            accountSyncState = AnkiAccountSyncState.FAILED;
            accountSyncError = truncate(ex.getMessage());
        }
    }

    public AnkiAccountSyncState accountSyncState() {
        return accountSyncState;
    }

    public Instant lastAccountSyncedAt() {
        return lastAccountSyncedAt;
    }

    public String accountSyncError() {
        return accountSyncError;
    }

    private String truncate(String message) {
        if (message == null) return null;
        return message.length() <= 500 ? message : message.substring(0, 500);
    }
}
