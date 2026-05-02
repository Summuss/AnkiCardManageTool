package com.ankitool.migration;

import com.ankitool.model.CardType;
import com.ankitool.model.VocabularyCard;
import com.ankitool.repository.CardRepository;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

// One-time startup migration: splits any VocabularyCard document that still holds
// a legacy "definitions" array (length ≥ 2) into one new card per definition entry.
//
// Algorithm (Constitution Principle I — Stream pipelines, no imperative loops):
//   1. Query MongoDB for documents where "definitions.1" exists (array has ≥ 2 elements).
//   2. flatMap each raw document → list of new VocabularyCards (one per definition).
//   3. Batch-insert the new cards with saveAll; batch-delete the originals with deleteAllById.
//
// Idempotent: once split, no multi-definition documents remain, so subsequent boots are no-ops.
@Component
public class MultiDefinitionSplitRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MultiDefinitionSplitRunner.class);

    private final MongoTemplate mongoTemplate;
    private final CardRepository cardRepository;

    public MultiDefinitionSplitRunner(MongoTemplate mongoTemplate, CardRepository cardRepository) {
        this.mongoTemplate = mongoTemplate;
        this.cardRepository = cardRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        // "definitions.1" existing means the array has at least index 1, i.e., length ≥ 2.
        // We read raw BSON Documents because the Java model no longer has the "definitions"
        // field — Spring Data would silently ignore unknown BSON fields on model read.
        Query query = Query.query(Criteria.where("definitions.1").exists(true));
        List<Document> rawDocs = mongoTemplate.find(query, Document.class, "cards");

        if (rawDocs.isEmpty()) {
            return; // idempotent no-op on subsequent boots
        }

        log.info("Found {} multi-definition cards; splitting...", rawDocs.size());

        // Stream pipeline: flatMap each source document into N new VocabularyCards.
        List<VocabularyCard> newCards = rawDocs.stream()
                .flatMap(doc -> buildSplitCards(doc).stream())
                .collect(Collectors.toList());

        // Collect source IDs as hex strings for deletion after insert.
        List<String> sourceIds = rawDocs.stream()
                .map(doc -> doc.getObjectId("_id").toHexString())
                .collect(Collectors.toList());

        cardRepository.saveAll(newCards);
        cardRepository.deleteAllById(sourceIds);

        log.info("Done. Created {} new cards, deleted {} originals.", newCards.size(), sourceIds.size());
    }

    // Builds a list of new VocabularyCards from one legacy raw BSON document —
    // one card per entry in the "definitions" array, preserving all other fields.
    private List<VocabularyCard> buildSplitCards(Document doc) {
        List<String> definitions = doc.getList("definitions", String.class);
        if (definitions == null || definitions.isEmpty()) {
            return List.of();
        }

        Instant createdAt = doc.getDate("createdAt") != null
                ? doc.getDate("createdAt").toInstant()
                : Instant.now();

        List<String> examples = doc.getList("examples", String.class);
        List<String> tagsList = doc.getList("tags", String.class);

        // Stream the definitions list — one card per definition (Constitution I).
        return definitions.stream()
                .map(def -> {
                    VocabularyCard card = new VocabularyCard();
                    card.setType(CardType.VOCABULARY);
                    card.setSpelling(doc.getString("spelling"));
                    card.setReading(doc.getString("reading"));
                    card.setPitchAccent(doc.getString("pitchAccent"));
                    card.setDefinition(def);
                    card.setExamples(examples != null ? new ArrayList<>(examples) : new ArrayList<>());
                    card.setTags(tagsList != null ? new HashSet<>(tagsList) : new HashSet<>());
                    card.setCreatedAt(createdAt);
                    card.setUpdatedAt(Instant.now());
                    return card;
                })
                .collect(Collectors.toList());
    }
}
