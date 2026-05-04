package com.ankitool.ankiconnect;

import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.SyncState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnkiConnectServiceTest {

    @Mock
    private AnkiConnectClient client;

    @Mock
    private AnkiConnectSettingsService settingsService;

    @Mock
    private AnkiAccountSyncTracker accountSyncTracker;

    private AnkiConnectSettings settings;
    private AnkiConnectService service;

    @BeforeEach
    void setUp() {
        settings = AnkiConnectSettings.defaults();
        when(settingsService.current()).thenReturn(settings);
        service = new AnkiConnectService(client, settingsService, accountSyncTracker);
    }

    @Test
    void syncUpsert_newNoteRequestsAccountSyncAfterSuccessfulAdd() {
        GeneralCard card = card(null);
        when(client.addNote(eq(settings), any(Map.class), any(List.class))).thenReturn(42L);

        Card synced = service.syncUpsert(card);

        assertThat(synced.getAnkiNoteId()).isEqualTo(42L);
        assertThat(synced.getSyncState()).isEqualTo(SyncState.SYNCED);
        verify(accountSyncTracker).requestSync(settings);
    }

    @Test
    void syncUpsert_existingNoteRequestsAccountSyncAfterSuccessfulUpdate() {
        GeneralCard card = card(42L);

        Card synced = service.syncUpsert(card);

        assertThat(synced.getSyncState()).isEqualTo(SyncState.SYNCED);
        verify(client).updateNoteFields(eq(settings), eq(42L), any(Map.class));
        verify(accountSyncTracker).requestSync(settings);
    }

    @Test
    void syncUpsert_doesNotRequestAccountSyncWhenLocalMutationFails() {
        GeneralCard card = card(null);
        when(client.addNote(eq(settings), any(Map.class), any(List.class)))
                .thenThrow(AnkiConnectException.unreachable("Connection refused", null));

        Card synced = service.syncUpsert(card);

        assertThat(synced.getSyncState()).isEqualTo(SyncState.PENDING);
        verify(accountSyncTracker, never()).requestSync(any());
    }

    @Test
    void deleteNote_requestsAccountSyncAfterSuccessfulDelete() {
        service.deleteNote(42L);

        verify(client).deleteNotes(settings, List.of(42L));
        verify(accountSyncTracker).requestSync(settings);
    }

    @Test
    void deleteNote_doesNotRequestAccountSyncWhenLocalDeleteFails() {
        doThrow(AnkiConnectException.failed("missing note"))
                .when(client).deleteNotes(settings, List.of(42L));

        try {
            service.deleteNote(42L);
        } catch (AnkiConnectException ignored) {
            // Expected: local delete failures still propagate to the caller.
        }

        verify(accountSyncTracker, never()).requestSync(any());
    }

    private GeneralCard card(Long noteId) {
        GeneralCard card = new GeneralCard();
        card.setId("card-1");
        card.setType(CardType.GENERAL);
        card.setContent("Grammar note");
        card.setAnkiNoteId(noteId);
        return card;
    }
}
