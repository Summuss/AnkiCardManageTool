# Data Model: Vocabulary Card Enhancements

**Date**: 2026-05-02
**Storage**: MongoDB 7, single database `ankitool`, single collection `cards` (unchanged)

This document describes the data-model deltas relative to feature 001
([specs/001-anki-card-manager/data-model.md](../001-anki-card-manager/data-model.md)).
Anything not mentioned here is unchanged.

---

## Entities

### Card (abstract base) — extended

Same as feature 001 plus:

| Field   | Type         | Required | Notes |
|---------|--------------|----------|-------|
| `tags`  | `Set<String>` | no (default empty set) | Normalised tag names; lower-cased + trimmed. |

The `tags` field lives on the abstract base so both `VocabularyCard` and `GeneralCard`
inherit it.

Validation:
- Each tag MUST be normalised: trim leading/trailing whitespace, lowercase.
- Empty strings are rejected at the service layer.
- Insertion is into a `Set` so duplicates within a single card are impossible.

---

### VocabularyCard (extends Card) — schema change

| Field            | Type           | Required | Notes |
|------------------|----------------|----------|-------|
| `spelling`       | String         | **yes**  | Unchanged. |
| `reading`        | String         | no       | Unchanged. |
| `pitchAccent`    | String         | no       | Unchanged. |
| `definition`     | String         | **yes**  | **CHANGED** — was `definitions: List<String>`, now a single required string. |
| `examples`       | `List<String>` | no       | Unchanged. |
| `spellingAudio`  | `AudioClip?`   | no       | NEW — generated from `spelling` if non-empty. `null` if not yet generated or generation failed. |
| `readingAudio`   | `AudioClip?`   | no       | NEW — generated from `reading` if non-empty. |
| `definitionAudio`| `AudioClip?`   | no       | NEW — generated from `definition`. |
| `exampleAudios`  | `List<AudioClip?>` | no   | NEW — parallel list to `examples`; index `i` is the audio for `examples[i]`. Element may be `null` for failed generation. |

Validation: `spelling` AND `definition` MUST NOT be blank on create or update.

---

### GeneralCard (extends Card) — schema unchanged from feature 001 fields, gains `tags`

| Field     | Type   | Required | Notes |
|-----------|--------|----------|-------|
| `content` | String | **yes**  | Unchanged. |
| `tags`    | inherited from `Card` |    |  |

No audio fields — general cards keep the existing single-side rendering and have no
front/back distinction (FR-010).

---

### AudioClip (value object, NOT a separate document)

Stored as an embedded BSON document inside the parent vocabulary card.

| Field         | Type    | Required | Notes |
|---------------|---------|----------|-------|
| `bytes`       | `byte[]` | yes     | The raw audio bytes (MP3 by default). |
| `contentType` | String  | yes      | MIME type, e.g., `audio/mpeg`. |
| `generatedAt` | DateTime | yes     | Set when the bytes were produced by TTS. Used by selective-regeneration heuristics. |

---

### Tag (conceptual, NOT a separate document)

Tags do not live in their own collection. The set of "all known tags" is derived at request
time from the `cards` collection using a MongoDB `distinct("tags")` query (or aggregation in
Spring Data via `MongoTemplate.findDistinct(...)`). This model:
- Removes the need for tag CRUD endpoints.
- Guarantees that orphan tags (zero references) automatically disappear from suggestion
  lists (FR-014).
- Keeps card writes atomic (no second collection to keep in sync).

---

## MongoDB Collection Layout

Collection name: `cards` (unchanged).

Indexes:
- Default `_id` index — unchanged.
- Index on `type` — unchanged.
- **NEW**: Index on `tags` (multi-key) — speeds up the `distinct("tags")` query and any
  future tag-filtered queries. Spring Data MongoDB defines this via `@Indexed` on the
  inherited `Card.tags` field.

Document examples:

```json
// VocabularyCard with audio
{
  "_id": "6634a1b2c3d4e5f6a7b8c9d0",
  "_class": "vocabulary",
  "type": "VOCABULARY",
  "spelling": "食べる",
  "reading": "たべる",
  "pitchAccent": "2",
  "definition": "to eat",
  "examples": ["毎日ご飯を食べる。"],
  "tags": ["jlpt-n5", "verbs"],
  "spellingAudio":   { "bytes": "<binary>", "contentType": "audio/mpeg", "generatedAt": "2026-05-02T10:00:00Z" },
  "readingAudio":    { "bytes": "<binary>", "contentType": "audio/mpeg", "generatedAt": "2026-05-02T10:00:00Z" },
  "definitionAudio": { "bytes": "<binary>", "contentType": "audio/mpeg", "generatedAt": "2026-05-02T10:00:00Z" },
  "exampleAudios":   [ { "bytes": "<binary>", "contentType": "audio/mpeg", "generatedAt": "2026-05-02T10:00:00Z" } ],
  "createdAt": "2026-05-02T10:00:00Z",
  "updatedAt": "2026-05-02T10:00:00Z"
}

// VocabularyCard with one missing audio (TTS failed for "reading")
{
  "_id": "6634a1b2c3d4e5f6a7b8c9d2",
  "_class": "vocabulary",
  "type": "VOCABULARY",
  "spelling": "猫",
  "reading": "ねこ",
  "definition": "cat",
  "examples": [],
  "tags": ["animals"],
  "spellingAudio":   { ... },
  "readingAudio":    null,
  "definitionAudio": { ... },
  "exampleAudios":   [],
  "createdAt": "...",
  "updatedAt": "..."
}

// GeneralCard with tags
{
  "_id": "6634a1b2c3d4e5f6a7b8c9d1",
  "_class": "general",
  "type": "GENERAL",
  "content": "〜ている expresses ...",
  "tags": ["grammar", "intermediate"],
  "createdAt": "...",
  "updatedAt": "..."
}
```

---

## Migration: existing multi-definition vocabulary cards

A `MultiDefinitionSplitRunner` (`ApplicationRunner`) runs once on app startup. Algorithm:

```text
For each VocabularyCard `c` whose stored `definitions` array has length > 1:
  For each definition `d` in c.definitions:
    Insert a new VocabularyCard with:
      spelling, reading, pitchAccent, examples, tags, createdAt, updatedAt copied from c
      definition = d
      audio fields = null  (user can press "Regenerate audio" on the card form)
  Delete c.
```

Notes:
- Implemented with Stream pipelines per Constitution Principle I.
- Idempotent — on subsequent boots there are no multi-def cards, so the runner is a no-op.
- The `definitions: List<String>` field is removed from the Java model; if any document in
  the DB still has this field after migration, MongoDB silently ignores unknown BSON fields
  on read.

---

## State Transitions

Cards still have no lifecycle states. Audio fields have an implicit two-state lifecycle:
`absent (null)` ↔ `present`. Transition `absent → present` is triggered by either a
text-field save (when audio generation succeeds) or a manual "Regenerate audio" call.

Tags have no transitions — they exist as long as at least one card holds them.

---

## Java Class Hierarchy (delta)

```
Card (abstract, @Document("cards"))
├── tags : Set<String>             // NEW
├── VocabularyCard (@TypeAlias("vocabulary"))
│   ├── spelling, reading, pitchAccent          (unchanged)
│   ├── definition : String                      // changed from List<String> definitions
│   ├── examples : List<String>                  (unchanged)
│   ├── spellingAudio    : AudioClip?            // NEW
│   ├── readingAudio     : AudioClip?            // NEW
│   ├── definitionAudio  : AudioClip?            // NEW
│   └── exampleAudios    : List<AudioClip?>      // NEW (parallel to examples)
└── GeneralCard (@TypeAlias("general"))
    └── content : String                         (unchanged)

AudioClip (@TypeAlias("audio"))           // NEW value object
├── bytes        : byte[]
├── contentType  : String
└── generatedAt  : Instant
```

Repository additions:
- `CardRepository.findAllByTagsContaining(String tag)` — used for future tag-filtered
  queries (not exposed in v2 API but reserved).
- `MongoTemplate.findDistinct(new Query(), "tags", Card.class, String.class)` — used by
  `TagService.listAll()` to derive the suggestion list.
