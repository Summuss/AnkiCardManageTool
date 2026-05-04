package com.ankitool.ankiconnect;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AnkiConnectClient {

    private static final int API_VERSION = 6;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public AnkiConnectClient(RestClient.Builder builder, ObjectMapper objectMapper) {
        this(builder.build(), objectMapper);
    }

    AnkiConnectClient(RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public int version(AnkiConnectSettings settings) {
        return call(settings, "version", null, Integer.class);
    }

    public Long addNote(AnkiConnectSettings settings, Map<String, String> fields, List<String> tags) {
        Map<String, Object> note = Map.of(
                "deckName", settings.getDeckName(),
                "modelName", settings.getModelName(),
                "fields", fields,
                "tags", tags,
                "options", Map.of("allowDuplicate", true)
        );
        return call(settings, "addNote", Map.of("note", note), Long.class);
    }

    public void updateNoteFields(AnkiConnectSettings settings, Long noteId, Map<String, String> fields) {
        Map<String, Object> note = Map.of(
                "id", noteId,
                "fields", fields
        );
        call(settings, "updateNoteFields", Map.of("note", note), Void.class);
    }

    public void deleteNotes(AnkiConnectSettings settings, List<Long> noteIds) {
        call(settings, "deleteNotes", Map.of("notes", noteIds), Void.class);
    }

    public void sync(AnkiConnectSettings settings) {
        call(settings, "sync", null, Void.class);
    }

    private <T> T call(AnkiConnectSettings settings, String action, Object params, Class<T> resultType) {
        JsonNode response = post(settings, new AnkiRpcRequest(action, API_VERSION, params));
        JsonNode error = response.get("error");
        if (error != null && !error.isNull()) {
            throw AnkiConnectException.failed(error.asText());
        }
        JsonNode result = response.get("result");
        if (result == null) {
            throw AnkiConnectException.failed("Anki Connect returned no result for " + action);
        }
        if (resultType == Void.class) {
            return null;
        }
        if (result.isNull()) {
            throw AnkiConnectException.failed("Anki Connect returned no result for " + action);
        }
        return objectMapper.convertValue(result, resultType);
    }

    private JsonNode post(AnkiConnectSettings settings, AnkiRpcRequest request) {
        try {
            String json = objectMapper.writeValueAsString(request.toJsonMap());
            JsonNode body = restClient.post()
                    .uri(settings.getUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(json)
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null) {
                throw AnkiConnectException.failed("Anki Connect returned an empty response");
            }
            return body;
        } catch (AnkiConnectException ex) {
            throw ex;
        } catch (JsonProcessingException ex) {
            throw AnkiConnectException.failed("Could not encode Anki Connect request");
        } catch (RestClientResponseException | ResourceAccessException ex) {
            throw AnkiConnectException.unreachable("Anki Connect at " + settings.getUrl() + " is unreachable", ex);
        } catch (RestClientException ex) {
            throw AnkiConnectException.unreachable("Anki Connect request failed", ex);
        }
    }

    private record AnkiRpcRequest(String action, int version, Object params) {
        private Map<String, Object> toJsonMap() {
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("action", action);
            values.put("version", version);
            if (params != null) {
                values.put("params", params);
            }
            return values;
        }
    }
}
