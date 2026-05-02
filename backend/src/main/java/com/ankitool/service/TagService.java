package com.ankitool.service;

import com.ankitool.model.Card;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TagService {

    private final MongoTemplate mongoTemplate;

    public TagService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    // Trim and lowercase a raw tag string.
    // Throws IllegalArgumentException on null or blank input — callers must guard upstream.
    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Tag must not be blank");
        }
        return raw.strip().toLowerCase();
    }

    // Return every distinct tag that exists in the live cards collection, sorted alphabetically.
    // MongoTemplate.findDistinct issues a single aggregation against MongoDB — no in-memory dedup needed.
    public List<String> listAll() {
        return mongoTemplate
                .findDistinct(new Query(), "tags", Card.class, String.class)
                .stream()
                .sorted()
                .toList();
    }
}
