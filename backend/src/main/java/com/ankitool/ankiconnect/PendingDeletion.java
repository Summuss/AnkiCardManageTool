package com.ankitool.ankiconnect;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "pending_deletions")
public class PendingDeletion {

    @Id
    private String id;

    private Long ankiNoteId;

    private Instant queuedAt;

    private Instant lastAttemptAt;

    private String lastError;

    public PendingDeletion() {
    }

    public PendingDeletion(Long ankiNoteId, Instant queuedAt) {
        this.ankiNoteId = ankiNoteId;
        this.queuedAt = queuedAt;
    }

    public static PendingDeletion forNoteId(Long ankiNoteId) {
        return new PendingDeletion(ankiNoteId, Instant.now());
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public Long getAnkiNoteId() { return ankiNoteId; }
    public void setAnkiNoteId(Long ankiNoteId) { this.ankiNoteId = ankiNoteId; }

    public Instant getQueuedAt() { return queuedAt; }
    public void setQueuedAt(Instant queuedAt) { this.queuedAt = queuedAt; }

    public Instant getLastAttemptAt() { return lastAttemptAt; }
    public void setLastAttemptAt(Instant lastAttemptAt) { this.lastAttemptAt = lastAttemptAt; }

    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
}
