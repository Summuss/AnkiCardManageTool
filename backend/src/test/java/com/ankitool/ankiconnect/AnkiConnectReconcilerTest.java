package com.ankitool.ankiconnect;

import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.SyncState;
import com.ankitool.repository.CardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnkiConnectReconcilerTest {

    @Mock
    private CardRepository cardRepository;

    @Mock
    private PendingDeletionRepository pendingDeletionRepository;

    @Mock
    private AnkiConnectClient client;

    @Mock
    private AnkiConnectService ankiConnectService;

    @Mock
    private AnkiConnectSettingsService settingsService;

    @Mock
    private AnkiAccountSyncTracker accountSyncTracker;

    private AnkiConnectSettings settings;
    private AnkiConnectReconciler reconciler;

    @BeforeEach
    void setUp() {
        settings = AnkiConnectSettings.defaults();
        when(settingsService.current()).thenReturn(settings);
        reconciler = new AnkiConnectReconciler(
                cardRepository, pendingDeletionRepository, client, ankiConnectService, settingsService, accountSyncTracker);
    }

    @Test
    void syncNow_drainsPendingFailedCardsAndPendingDeletionsWhenReachable() {
        GeneralCard pending = card("pending", SyncState.PENDING);
        GeneralCard failed = card("failed", SyncState.FAILED);
        PendingDeletion deletion = new PendingDeletion(99L, Instant.parse("2026-05-04T12:00:00Z"));

        when(client.version(settings)).thenReturn(6);
        when(cardRepository.findBySyncStateIn(List.of(SyncState.PENDING, SyncState.FAILED)))
                .thenReturn(List.of(pending, failed));
        when(ankiConnectService.syncUpsert(any(Card.class), any())).thenAnswer(invocation -> {
            Card card = invocation.getArgument(0);
            card.setSyncState(SyncState.SYNCED);
            return card;
        });
        when(pendingDeletionRepository.findAllByOrderByQueuedAtAsc()).thenReturn(List.of(deletion));

        AnkiConnectStatus status = reconciler.syncNow();

        assertThat(status.reachable()).isTrue();
        assertThat(status.version()).isEqualTo(6);
        verify(cardRepository).save(pending);
        verify(cardRepository).save(failed);
        verify(ankiConnectService).deleteNote(99L, settings);
        verify(pendingDeletionRepository).delete(deletion);
        verify(accountSyncTracker).requestSync(settings);
    }

    @Test
    void syncNow_doesNotDrainWhenVersionPingFails() {
        when(client.version(settings)).thenThrow(AnkiConnectException.unreachable("Connection refused", null));
        when(cardRepository.countBySyncState(SyncState.PENDING)).thenReturn(2L);

        AnkiConnectStatus status = reconciler.syncNow();

        assertThat(status.reachable()).isFalse();
        assertThat(status.pendingCardCount()).isEqualTo(2);
        assertThat(status.error()).contains("Connection refused");
        verify(cardRepository, never()).findBySyncStateIn(any());
        verify(pendingDeletionRepository, never()).findAllByOrderByQueuedAtAsc();
        verify(accountSyncTracker, never()).requestSync(any());
    }

    @Test
    void syncNow_doesNotRequestAccountSyncWhenLocalWorkRemainsFailed() {
        when(client.version(settings)).thenReturn(6);
        when(cardRepository.findBySyncStateIn(List.of(SyncState.PENDING, SyncState.FAILED))).thenReturn(List.of());
        when(pendingDeletionRepository.findAllByOrderByQueuedAtAsc()).thenReturn(List.of());
        when(cardRepository.countBySyncState(any(SyncState.class)))
                .thenAnswer(invocation -> invocation.getArgument(0) == SyncState.FAILED ? 1L : 0L);

        AnkiConnectStatus status = reconciler.syncNow();

        assertThat(status.reachable()).isTrue();
        assertThat(status.failedCardCount()).isEqualTo(1);
        verify(accountSyncTracker, never()).requestSync(any());
    }

    private GeneralCard card(String id, SyncState state) {
        GeneralCard card = new GeneralCard();
        card.setId(id);
        card.setType(CardType.GENERAL);
        card.setContent(id);
        card.setSyncState(state);
        return card;
    }
}
