package com.ankitool.ankiconnect;

import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;

@Service
public class AnkiConnectSettingsService {

    private final AnkiConnectSettingsRepository repository;

    public AnkiConnectSettingsService(AnkiConnectSettingsRepository repository) {
        this.repository = repository;
    }

    public AnkiConnectSettings current() {
        return repository.findById(AnkiConnectSettings.DEFAULT_ID)
                .orElseGet(AnkiConnectSettings::defaults);
    }

    public AnkiConnectSettings save(AnkiConnectSettingsRequest request) {
        String url = validateUrl(request.url());
        String deckName = trimNonBlank(request.deckName(), "deckName is required");
        String modelName = trimNonBlank(request.modelName(), "modelName is required");

        AnkiConnectSettings settings = new AnkiConnectSettings();
        settings.setId(AnkiConnectSettings.DEFAULT_ID);
        settings.setUrl(url);
        settings.setDeckName(deckName);
        settings.setModelName(modelName);
        settings.setUpdatedAt(Instant.now());
        return repository.save(settings);
    }

    private String validateUrl(String raw) {
        String value = trimNonBlank(raw, "url is required");
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
                throw AnkiConnectException.validation("url must use http or https");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw AnkiConnectException.validation("url must include a host");
            }
            return value;
        } catch (URISyntaxException ex) {
            throw AnkiConnectException.validation("url must be a valid URI");
        }
    }

    private String trimNonBlank(String raw, String message) {
        if (raw == null || raw.isBlank()) {
            throw AnkiConnectException.validation(message);
        }
        return raw.trim();
    }
}
