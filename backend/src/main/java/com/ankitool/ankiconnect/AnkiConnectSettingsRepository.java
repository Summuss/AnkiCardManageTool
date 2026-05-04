package com.ankitool.ankiconnect;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface AnkiConnectSettingsRepository extends MongoRepository<AnkiConnectSettings, String> {
}
