package com.ankitool.ankiconnect;

import com.ankitool.controller.AnkiConnectController;
import com.ankitool.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AnkiConnectControllerTest {

    @Mock
    private AnkiConnectSettingsService settingsService;

    @Mock
    private AnkiConnectReconciler reconciler;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AnkiConnectController(settingsService, reconciler))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getSettings_returnsCurrentSettingsOrDefaults() throws Exception {
        when(settingsService.current()).thenReturn(AnkiConnectSettings.defaults());

        mockMvc.perform(get("/api/anki-connect/settings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("http://127.0.0.1:8765"))
                .andExpect(jsonPath("$.deckName").value("AnkiTool"))
                .andExpect(jsonPath("$.modelName").value("AnkiToolCard"));
    }

    @Test
    void postSettings_savesRequest() throws Exception {
        AnkiConnectSettings saved = AnkiConnectSettings.defaults();
        saved.setDeckName("CustomDeck");
        saved.setUpdatedAt(Instant.parse("2026-05-04T12:00:00Z"));
        when(settingsService.save(any())).thenReturn(saved);

        mockMvc.perform(post("/api/anki-connect/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"url":"http://127.0.0.1:8765","deckName":"CustomDeck","modelName":"AnkiToolCard"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deckName").value("CustomDeck"))
                .andExpect(jsonPath("$.updatedAt").exists());
    }

    @Test
    void syncNow_unreachableReturns503WithStatusBody() throws Exception {
        when(reconciler.syncNow()).thenReturn(new AnkiConnectStatus(
                false, null, 5, 1, 0, Instant.parse("2026-05-04T12:00:00Z"), "Connection refused"));

        mockMvc.perform(post("/api/anki-connect/sync-now"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.reachable").value(false))
                .andExpect(jsonPath("$.pendingCardCount").value(5))
                .andExpect(jsonPath("$.pendingDeletionCount").value(1))
                .andExpect(jsonPath("$.error").value("Connection refused"));
    }

    @Test
    void syncNow_returnsAccountSyncFailureFieldsWithOkLocalStatus() throws Exception {
        when(reconciler.syncNow()).thenReturn(new AnkiConnectStatus(
                true,
                6,
                0,
                0,
                0,
                Instant.parse("2026-05-04T12:00:00Z"),
                null,
                AnkiAccountSyncState.FAILED,
                null,
                "Anki account sync failed"));

        mockMvc.perform(post("/api/anki-connect/sync-now"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reachable").value(true))
                .andExpect(jsonPath("$.accountSyncState").value("FAILED"))
                .andExpect(jsonPath("$.accountSyncError").value("Anki account sync failed"));
    }

    @Test
    void status_returnsCachedStatusWithoutForcingSyncNow() throws Exception {
        when(reconciler.currentStatus()).thenReturn(new AnkiConnectStatus(
                true,
                6,
                0,
                0,
                0,
                Instant.parse("2026-05-04T12:00:00Z"),
                null,
                AnkiAccountSyncState.SYNCED,
                Instant.parse("2026-05-04T12:00:02Z"),
                null));

        mockMvc.perform(get("/api/anki-connect/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reachable").value(true))
                .andExpect(jsonPath("$.version").value(6))
                .andExpect(jsonPath("$.accountSyncState").value("SYNCED"))
                .andExpect(jsonPath("$.lastAccountSyncedAt").exists());
    }
}
