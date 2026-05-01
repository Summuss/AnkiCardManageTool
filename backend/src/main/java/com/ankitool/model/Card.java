package com.ankitool.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

// Jackson reads the "type" field from incoming JSON to decide which subclass to instantiate.
// EXISTING_PROPERTY means the "type" field stays in the JSON (visible = true).
// Subtype registrations are added incrementally: VocabularyCard in T015, GeneralCard in T027.
@Document(collection = "cards")
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "type",
    visible = true
)
@JsonSubTypes({
    @JsonSubTypes.Type(value = VocabularyCard.class, name = "VOCABULARY"),
    @JsonSubTypes.Type(value = GeneralCard.class, name = "GENERAL")
})
public abstract class Card {

    @Id
    private String id;

    @Indexed
    private CardType type;

    private Instant createdAt;

    private Instant updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public CardType getType() { return type; }
    public void setType(CardType type) { this.type = type; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
