# Data Model: Anki Card Management Tool

**Date**: 2026-05-01
**Storage**: MongoDB 7, single database `ankitool`, single collection `cards`

---

## Entities

### Card (abstract base)

Stored in the `cards` collection. All card types share these fields.

| Field        | Type     | Required | Notes |
|--------------|----------|----------|-------|
| `id`         | String   | yes (auto) | MongoDB ObjectId, assigned on insert |
| `type`       | Enum     | yes      | `VOCABULARY` or `GENERAL` |
| `createdAt`  | DateTime | yes (auto) | Set on insert, never updated |
| `updatedAt`  | DateTime | yes (auto) | Updated on every save |

Spring Data MongoDB writes a `_class` discriminator field automatically. Do not expose `_class`
in API responses — use the `type` enum instead.

---

### VocabularyCard (extends Card)

| Field         | Type          | Required | Notes |
|---------------|---------------|----------|-------|
| `spelling`    | String        | **yes**  | The word in kanji/kana (表記) |
| `reading`     | String        | no       | Hiragana/katakana reading (読み方) |
| `pitchAccent` | String        | no       | Pitch accent pattern (音調) |
| `definitions` | List<String>  | no       | Ordered list of meanings |
| `examples`    | List<String>  | no       | Ordered list of example sentences |

Validation: `spelling` MUST NOT be blank on create or update.

---

### GeneralCard (extends Card)

| Field     | Type   | Required | Notes |
|-----------|--------|----------|-------|
| `content` | String | **yes**  | Free-form text (grammar note, phrase, tip, etc.) |

Validation: `content` MUST NOT be blank on create or update.

---

## MongoDB Collection Layout

Collection name: `cards`
Indexes:
- Default `_id` index (ObjectId)
- Index on `type` field — supports `GET /api/cards?type=` filtering efficiently

Document examples:

```json
// VocabularyCard
{
  "_id": "6634a1b2c3d4e5f6a7b8c9d0",
  "_class": "vocabulary",
  "type": "VOCABULARY",
  "spelling": "食べる",
  "reading": "たべる",
  "pitchAccent": "2",
  "definitions": ["to eat"],
  "examples": ["毎日ご飯を食べる。"],
  "createdAt": "2026-05-01T10:00:00Z",
  "updatedAt": "2026-05-01T10:00:00Z"
}

// GeneralCard
{
  "_id": "6634a1b2c3d4e5f6a7b8c9d1",
  "_class": "general",
  "type": "GENERAL",
  "content": "〜ている expresses an ongoing action or a state resulting from a completed action.",
  "createdAt": "2026-05-01T10:00:00Z",
  "updatedAt": "2026-05-01T10:00:00Z"
}
```

---

## State Transitions

Cards have no lifecycle states — they exist (present in DB) or they don't (deleted).
Type cannot be changed after creation; changing card type requires delete + re-create.

---

## Java Class Hierarchy

```
Card (abstract, @Document("cards"))
├── VocabularyCard (@TypeAlias("vocabulary"))
└── GeneralCard    (@TypeAlias("general"))

CardType (enum)
  VOCABULARY, GENERAL
```

The `CardRepository` interface extends `MongoRepository<Card, String>` and adds:
- `findAllByType(CardType type)` → used with `.stream()` in the service layer per Principle I.
