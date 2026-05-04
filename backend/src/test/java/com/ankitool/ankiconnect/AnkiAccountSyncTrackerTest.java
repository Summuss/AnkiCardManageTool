package com.ankitool.ankiconnect;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AnkiAccountSyncTrackerTest {

    @Mock
    private AnkiConnectClient client;

    private AnkiConnectSettings settings;
    private AnkiAccountSyncTracker tracker;

    @BeforeEach
    void setUp() {
        settings = AnkiConnectSettings.defaults();
        tracker = new AnkiAccountSyncTracker(client);
    }

    @Test
    void requestSync_recordsSuccessAndClearsError() {
        tracker.requestSync(settings);

        assertThat(tracker.accountSyncState()).isEqualTo(AnkiAccountSyncState.SYNCED);
        assertThat(tracker.lastAccountSyncedAt()).isNotNull();
        assertThat(tracker.accountSyncError()).isNull();
        verify(client).sync(settings);
    }

    @Test
    void requestSync_recordsFailureWithoutThrowing() {
        doThrow(AnkiConnectException.failed("AnkiWeb is unavailable"))
                .when(client).sync(settings);

        tracker.requestSync(settings);

        assertThat(tracker.accountSyncState()).isEqualTo(AnkiAccountSyncState.FAILED);
        assertThat(tracker.lastAccountSyncedAt()).isNull();
        assertThat(tracker.accountSyncError()).contains("AnkiWeb is unavailable");
        verify(client).sync(settings);
    }
}
