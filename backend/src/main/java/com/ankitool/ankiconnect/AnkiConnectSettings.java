package com.ankitool.ankiconnect;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "anki_connect_settings")
public class AnkiConnectSettings {

    public static final String DEFAULT_ID = "default";
    public static final String DEFAULT_URL = "http://127.0.0.1:8765";
    public static final String DEFAULT_DECK_NAME = "AnkiTool";
    public static final String DEFAULT_MODEL_NAME = "AnkiToolCard";

    @Id
    private String id = DEFAULT_ID;

    private String url = DEFAULT_URL;

    private String deckName = DEFAULT_DECK_NAME;

    private String modelName = DEFAULT_MODEL_NAME;

    private Instant updatedAt;

    public static AnkiConnectSettings defaults() {
        AnkiConnectSettings settings = new AnkiConnectSettings();
        settings.setId(DEFAULT_ID);
        settings.setUrl(DEFAULT_URL);
        settings.setDeckName(DEFAULT_DECK_NAME);
        settings.setModelName(DEFAULT_MODEL_NAME);
        settings.setUpdatedAt(null);
        return settings;
    }

    @JsonIgnore
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getDeckName() { return deckName; }
    public void setDeckName(String deckName) { this.deckName = deckName; }

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
