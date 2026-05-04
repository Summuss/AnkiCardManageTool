package com.ankitool.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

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

    private Long ankiNoteId;

    private SyncState syncState;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public CardType getType() { return type; }
    public void setType(CardType type) { this.type = type; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Long getAnkiNoteId() { return ankiNoteId; }
    public void setAnkiNoteId(Long ankiNoteId) { this.ankiNoteId = ankiNoteId; }

    public SyncState getSyncState() {
        return syncState == null ? SyncState.NOT_SYNCED_LEGACY : syncState;
    }
    public void setSyncState(SyncState syncState) { this.syncState = syncState; }

    // tags is shared across all card types (VocabularyCard and GeneralCard).
    // The @Indexed annotation creates a MongoDB multi-key index on this field,
    // enabling efficient distinct("tags") aggregation used by TagService.listAll().
    // Normalisation (lowercase + trim) is enforced at the service layer before save.
    @Indexed
    private Set<String> tags = new HashSet<>();

    public Set<String> getTags() { return tags; }
    public void setTags(Set<String> tags) { this.tags = tags != null ? tags : new HashSet<>(); }
}
