package com.ankitool.ankiconnect;

import com.ankitool.model.Card;
import com.ankitool.model.SyncState;
import com.ankitool.repository.CardRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class AnkiConnectReconciler {

    private final CardRepository cardRepository;
    private final PendingDeletionRepository pendingDeletionRepository;
    private final AnkiConnectClient client;
    private final AnkiConnectService ankiConnectService;
    private final AnkiConnectSettingsService settingsService;

    private volatile AnkiConnectStatus latestStatus;

    public AnkiConnectReconciler(CardRepository cardRepository,
                                 PendingDeletionRepository pendingDeletionRepository,
                                 AnkiConnectClient client,
                                 AnkiConnectService ankiConnectService,
                                 AnkiConnectSettingsService settingsService) {
        this.cardRepository = cardRepository;
        this.pendingDeletionRepository = pendingDeletionRepository;
        this.client = client;
        this.ankiConnectService = ankiConnectService;
        this.settingsService = settingsService;
    }

    @Scheduled(fixedDelay = 30_000)
    public void poll() {
        drain();
    }

    public AnkiConnectStatus currentStatus() {
        AnkiConnectStatus status = latestStatus;
        if (status == null) {
            return status(false, null, "Not checked yet", null);
        }
        return status(status.reachable(), status.version(), status.error(), status.lastCheckedAt());
    }

    public AnkiConnectStatus syncNow() {
        return drain();
    }

    private AnkiConnectStatus drain() {
        AnkiConnectSettings settings = settingsService.current();
        try {
            int version = client.version(settings);
            cardRepository.findBySyncStateIn(List.of(SyncState.PENDING, SyncState.FAILED)).stream()
                    .map(card -> ankiConnectService.syncUpsert(card, settings))
                    .forEach(cardRepository::save);
            pendingDeletionRepository.findAllByOrderByQueuedAtAsc().forEach(deletion -> drainDeletion(deletion, settings));
            latestStatus = status(true, version, null, Instant.now());
        } catch (AnkiConnectException ex) {
            latestStatus = status(false, null, ex.getMessage(), Instant.now());
        }
        return latestStatus;
    }

    private void drainDeletion(PendingDeletion deletion, AnkiConnectSettings settings) {
        try {
            ankiConnectService.deleteNote(deletion.getAnkiNoteId(), settings);
            pendingDeletionRepository.delete(deletion);
        } catch (AnkiConnectException ex) {
            deletion.setLastAttemptAt(Instant.now());
            deletion.setLastError(truncate(ex.getMessage()));
            pendingDeletionRepository.save(deletion);
        }
    }

    private AnkiConnectStatus status(boolean reachable, Integer version, String error, Instant checkedAt) {
        return new AnkiConnectStatus(
                reachable,
                version,
                cardRepository.countBySyncState(SyncState.PENDING),
                pendingDeletionRepository.count(),
                cardRepository.countBySyncState(SyncState.FAILED),
                checkedAt,
                error
        );
    }

    private String truncate(String message) {
        if (message == null) return null;
        return message.length() <= 500 ? message : message.substring(0, 500);
    }
}
