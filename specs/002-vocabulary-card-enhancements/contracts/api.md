# API Contract: Vocabulary Card Enhancements

**Base URL**: `http://localhost:8080`
**Protocol**: HTTP/1.1, JSON for `/api`, HTML for `/render`
**Date**: 2026-05-02
**Supersedes**: [feature 001 contract](../../001-anki-card-manager/contracts/api.md) for the
listed endpoints. Endpoints not mentioned here are unchanged.

---

## Common Response Fields (delta)

Card objects in JSON responses now include the inherited `tags` array and (for vocabulary
only) a derived `audioStatus` object indicating which audio aspects are present. The raw
audio bytes are NEVER serialised on the JSON endpoints — they are streamed only by the
render endpoint via inline data URLs in the HTML.

```json
{
  "id":         "string",
  "type":       "VOCABULARY | GENERAL",
  "tags":       ["string", ...],
  "createdAt":  "ISO-8601 datetime",
  "updatedAt":  "ISO-8601 datetime"
}
```

For VocabularyCard responses:

```json
{
  "id": "...",
  "type": "VOCABULARY",
  "spelling": "...",
  "reading": "...",
  "pitchAccent": "...",
  "definition": "...",            // single string now
  "examples": ["...", "..."],
  "tags": ["jlpt-n5", "verbs"],
  "audioStatus": {
    "spelling":   "present",       // "present" | "missing" | "not-applicable"
    "reading":    "present",
    "definition": "present",
    "examples":   ["present", "missing"]    // parallel to examples
  },
  "hasMissingAudio": false,        // true if any expected audio is "missing"
  "createdAt": "...",
  "updatedAt": "..."
}
```

`audioStatus` semantics:
- `"not-applicable"`: the source field is empty, so no audio is expected.
- `"missing"`: the source field is non-empty but the audio slot is `null` (TTS failed or
  not yet generated).
- `"present"`: audio bytes exist for that aspect.

`hasMissingAudio` is the Boolean OR over `examples` and the three named aspects: `true` iff
at least one element has status `"missing"`. The frontend uses it to render the warning
badge on the list item.

---

## Card Endpoints (extended)

### List Cards — extended with `search`

```
GET /api/cards
GET /api/cards?type=VOCABULARY
GET /api/cards?search=keyword
GET /api/cards?type=VOCABULARY&search=keyword
```

**Query parameters**:
- `type` (optional): unchanged from feature 001.
- `search` (optional, NEW): substring (case-insensitive) match. Combined with `type` as a
  logical AND.

For each card type the search compares the lowercased keyword against:
- VocabularyCard: `spelling`, `reading`, `definition`, every `tag`
- GeneralCard: `content`, every `tag`

A blank `search=` (just whitespace) is treated as absent.

**Response `200 OK`**: array of card objects (shape above). Empty array if no match.

---

### Create Card — Vocabulary now uses `definition` (singular)

```
POST /api/cards
```

**Request body — Vocabulary Card**:
```json
{
  "type": "VOCABULARY",
  "spelling": "食べる",
  "reading": "たべる",
  "pitchAccent": "2",
  "definition": "to eat",
  "examples": ["毎日ご飯を食べる。"],
  "tags": ["jlpt-n5", "verbs"]
}
```

**Request body — General Card**:
```json
{
  "type": "GENERAL",
  "content": "〜ている expresses an ongoing action or resulting state.",
  "tags": ["grammar"]
}
```

**Server side-effects**:
- Tags are normalised (trim + lowercase) before save.
- For VocabularyCard, the server invokes `TtsService` for each non-empty audio-bearing
  field in parallel before responding. Audio is persisted on the card. Failures for
  individual aspects are silently swallowed (the corresponding audio slot stays `null`),
  and the response carries `audioStatus` reflecting the outcome.

**Response `201 Created`**: full card object (with `audioStatus`, `hasMissingAudio`).
**Response `400 Bad Request`**:
- `{"error":"validation_failed","message":"spelling is required for VOCABULARY cards"}`
- `{"error":"validation_failed","message":"definition is required for VOCABULARY cards"}`

---

### Update Card — selective audio regeneration

```
PUT /api/cards/{id}
```

Replaces all mutable fields. `type`, `id`, `createdAt` are ignored if present in the body.
Body shape matches the create request.

**Server side-effects**:
- Tags are re-normalised.
- Server compares each audio-bearing field to the stored value:
  - If the field text changed: queue a TTS regeneration call for that aspect.
  - If the field text is unchanged but the audio slot is `null` and the source text is
    non-empty: also queue a regeneration (covers fix-on-retry).
  - Unchanged fields with present audio: keep the existing `AudioClip`.
- For `examples`: element-wise compare; any new or modified example is queued; removed
  examples drop their audio.

**Response `200 OK`**: full updated card object (with `audioStatus`).
**Response `404 Not Found`**, **`400 Bad Request`**: as before.

---

### Regenerate Audio (NEW)

```
POST /api/cards/{id}/regenerate-audio
```

Forces re-generation of all audio aspects whose source text is non-empty AND whose audio
slot is currently `null`. Use case: TTS was unreachable at last save and the user wants to
retry now.

No request body.

**Response `200 OK`**: updated card object (same shape as PUT response). If TTS still fails
for some aspects, those slots remain `null` and surface in `audioStatus`.

**Response `404 Not Found`**: card does not exist.

---

## Tag Endpoint (NEW)

### List All Tag Names

```
GET /api/tags
```

Returns the distinct set of normalised tag names currently attached to at least one card.
Suitable for populating the chip-combobox autocomplete.

**Response `200 OK`**:
```json
["animals", "business", "grammar", "intermediate", "jlpt-n5", "verbs"]
```

(Sorted alphabetically; case is already normalised.)

---

## Render Endpoints (extended for vocabulary front/back)

### Vocabulary Card Front (NEW)

```
GET /render/{id}/front
```

Renders one randomly-chosen aspect of the vocabulary card with autoplay audio embedded as a
data URL.

**Response `200 OK`**:
- `Content-Type: text/html; charset=UTF-8`
- Body: HTML fragment, e.g.:

```html
<div class="anki-front">
  <div class="anki-front__prompt">食べる</div>
  <audio autoplay src="data:audio/mpeg;base64,SUQzAwAAAAA..."></audio>
</div>
```

Behaviour:
- The chosen aspect MUST come from {spelling, reading, definition, one example} where the
  source text is non-empty (FR-006).
- For an example aspect, exactly one example index is chosen at random (FR-007).
- If the chosen aspect has no audio (TTS failed previously), the `<audio>` element is
  omitted; the prompt is still shown (FR-008c).
- Random selection is independent per request (FR-009).

**Response `404 Not Found`**: same `<p>Card not found.</p>` body as before.

### Vocabulary Card Back (NEW)

```
GET /render/{id}/back
```

Renders the full vocabulary card: spelling + reading + pitch accent + definition + examples,
no audio playback (back side is for verification, not listening).

**Response `200 OK`**:
- `Content-Type: text/html; charset=UTF-8`
- Body: HTML fragment of the full card (equivalent to the previous single-side render).

### General Card Render (UNCHANGED)

```
GET /render/{id}
```

For general cards (`type=GENERAL`), still returns the single-side rendered HTML as in
feature 001. For vocabulary cards, calling the bare `/render/{id}` returns the BACK side as
the safe default (back is the superset).

---

## CORS Policy Summary (unchanged from feature 001)

| Endpoint                              | Allowed Origins                       |
|---------------------------------------|---------------------------------------|
| `GET/POST/PUT/DELETE /api/**`         | `http://localhost:3000`               |
| `GET /render/**` (incl. /front /back) | `http://localhost:3000`, `null`       |

---

## Backwards Compatibility

- Old VocabularyCard JSON shape with `definitions: [...]` array is rejected on POST/PUT
  (`400 validation_failed`). The frontend sends only the new `definition: "..."` form.
- Anki note types previously configured against `/render/{id}` for vocabulary cards continue
  to work (they get the back side). To benefit from front/back the user reconfigures the
  Anki template fronts to fetch `/render/{id}/front`.
- The single-side `vocabulary.html` Thymeleaf template is replaced by the
  `vocabulary-back.html` template (used by both `/render/{id}` and `/render/{id}/back` for
  vocabulary).
