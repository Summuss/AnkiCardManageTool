package com.ankitool.ankiconnect;

import jakarta.validation.constraints.NotBlank;

public record AnkiConnectSettingsRequest(
        @NotBlank(message = "url is required") String url,
        @NotBlank(message = "deckName is required") String deckName,
        @NotBlank(message = "modelName is required") String modelName
) {
}
