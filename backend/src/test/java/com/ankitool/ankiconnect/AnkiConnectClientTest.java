package com.ankitool.ankiconnect;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AnkiConnectClientTest {

    private MockRestServiceServer server;
    private AnkiConnectClient client;
    private AnkiConnectSettings settings;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AnkiConnectClient(builder.build(), new ObjectMapper());
        settings = AnkiConnectSettings.defaults();
    }

    @Test
    void version_usesJsonRpcEnvelope() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.action").value("version"))
                .andExpect(jsonPath("$.version").value(6))
                .andExpect(jsonPath("$.params").doesNotExist())
                .andRespond(withSuccess("{\"result\":6,\"error\":null}", MediaType.APPLICATION_JSON));

        int version = client.version(settings);

        assertThat(version).isEqualTo(6);
        server.verify();
    }

    @Test
    void addNote_sendsConfiguredNoteShapeAndReturnsNoteId() {
        Map<String, String> fields = Map.of(
                "Spelling", "見送る",
                "Reading", "みおくる",
                "CardId", "card-1"
        );

        server.expect(requestTo("http://127.0.0.1:8765"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.action").value("addNote"))
                .andExpect(jsonPath("$.params.note.deckName").value("AnkiTool"))
                .andExpect(jsonPath("$.params.note.modelName").value("AnkiToolCard"))
                .andExpect(jsonPath("$.params.note.fields.Spelling").value("見送る"))
                .andExpect(jsonPath("$.params.note.fields.CardId").value("card-1"))
                .andExpect(jsonPath("$.params.note.tags[0]").value("jlpt-n5"))
                .andExpect(jsonPath("$.params.note.options.allowDuplicate").value(true))
                .andRespond(withSuccess("{\"result\":1715856000123,\"error\":null}", MediaType.APPLICATION_JSON));

        Long noteId = client.addNote(settings, fields, List.of("jlpt-n5"));

        assertThat(noteId).isEqualTo(1715856000123L);
        server.verify();
    }

    @Test
    void updateNoteFields_sendsNoteIdAndFields() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.action").value("updateNoteFields"))
                .andExpect(jsonPath("$.params.note.id").value(42))
                .andExpect(jsonPath("$.params.note.fields.Definition").value("updated"))
                .andRespond(withSuccess("{\"result\":null,\"error\":null}", MediaType.APPLICATION_JSON));

        client.updateNoteFields(settings, 42L, Map.of("Definition", "updated"));

        server.verify();
    }

    @Test
    void deleteNotes_sendsSingleNoteArray() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.action").value("deleteNotes"))
                .andExpect(jsonPath("$.params.notes[0]").value(99))
                .andRespond(withSuccess("{\"result\":null,\"error\":null}", MediaType.APPLICATION_JSON));

        client.deleteNotes(settings, List.of(99L));

        server.verify();
    }

    @Test
    void sync_sendsJsonRpcEnvelopeWithoutParams() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.action").value("sync"))
                .andExpect(jsonPath("$.version").value(6))
                .andExpect(jsonPath("$.params").doesNotExist())
                .andRespond(withSuccess("{\"result\":null,\"error\":null}", MediaType.APPLICATION_JSON));

        client.sync(settings);

        server.verify();
    }

    @Test
    void sync_ankiErrorMapsToFailedException() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.action").value("sync"))
                .andRespond(withSuccess("{\"result\":null,\"error\":\"sync failed\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.sync(settings))
                .isInstanceOfSatisfying(AnkiConnectException.class, ex -> {
                    assertThat(ex.getKind()).isEqualTo(AnkiConnectException.Kind.FAILED);
                    assertThat(ex.getMessage()).contains("sync failed");
                });
    }

    @Test
    void ankiErrorMapsToFailedException() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andRespond(withSuccess("{\"result\":null,\"error\":\"deck was not found\"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.version(settings))
                .isInstanceOfSatisfying(AnkiConnectException.class, ex -> {
                    assertThat(ex.getKind()).isEqualTo(AnkiConnectException.Kind.FAILED);
                    assertThat(ex.getMessage()).contains("deck was not found");
                });
    }

    @Test
    void non2xxMapsToUnreachableException() {
        server.expect(requestTo("http://127.0.0.1:8765"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.version(settings))
                .isInstanceOfSatisfying(AnkiConnectException.class, ex ->
                        assertThat(ex.getKind()).isEqualTo(AnkiConnectException.Kind.UNREACHABLE));
    }
}
