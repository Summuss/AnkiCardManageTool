# API Contract: Per-Aspect Audio Controls

**Base URL**: `http://localhost:8080`
**Protocol**: HTTP/1.1, JSON for `/api`, HTML for `/render`
**Date**: 2026-05-03
**Supersedes**: [feature 002 contract](../../002-vocabulary-card-enhancements/contracts/api.md)
for the listed endpoints. Endpoints not mentioned here are unchanged.

---

## VocabularyCard JSON shape (delta)

Three new fields are added; one old field disappears from the response.

```json
{
  "id": "...",
  "type": "VOCABULARY",
  "spelling": "...",
  "reading": "...",
  "pitchAccent": "...",
  "definition": "...",
  "examples": ["...", "..."],
  "tags": ["..."],
  "spellingAudioSkip":   false,
  "definitionAudioSkip": false,
  "exampleAudioSkips":   [false, true],
  "audioStatus": {
    "spelling":   "present",
    "reading":    "not-applicable",
    "definition": "present",
    "examples":   ["present", "not-applicable"]
  },
  "hasMissingAudio": false,
  "createdAt": "...",
  "updatedAt": "..."
}
```

### Field changes

| Field | Direction | Notes |
|---|---|---|
| `spellingAudioSkip` | NEW (req + resp) | Default `false`. When `true`, no TTS for spelling. |
| `definitionAudioSkip` | NEW (req + resp) | Default `false`. When `true`, no TTS for definition. |
| `exampleAudioSkips` | NEW (req + resp) | `Boolean[]`, parallel to `examples`. Server pads with `false` if shorter than `examples`, truncates if longer. |
| `audioStatus.reading` | CHANGED | Always `"not-applicable"`. Reading no longer has its own audio. |
| `audioStatus.spelling` / `definition` / `examples[i]` | CHANGED | Now `"not-applicable"` whenever the matching skip flag is `true`. |
| `readingAudio` (in stored document) | REMOVED | Was never serialised in the JSON response (only audio bytes were inlined into the render endpoint). Now also dropped from the document on save. |

### Request body acceptance

POST/PUT requests MAY omit the new skip fields entirely (treated as `false` /
empty list). Requests MAY also send `exampleAudioSkips` shorter or longer than
`examples` — the server defensively aligns the two by padding with `false` or
truncating, so the client form does not have to be perfectly synchronised.

---

## Card endpoints

### Create / Update — extended with skip flags

```
POST /api/cards
PUT  /api/cards/{id}
```

Request body now accepts the three new fields. Server-side behaviour:

- A skip flag set `true` on save:
  - skips the TTS call for that aspect during create / update / regenerate.
  - sets the corresponding stored audio to `null` (deletes any prior audio).
- A skip flag toggled from `true` → `false` and the source text non-empty:
  - queues a TTS call on this save (or the next regenerate-audio call).
- The `reading` field never has an associated audio operation, regardless of the
  skip-flag values (reading has no skip flag).

**Responses** unchanged: `201 Created` / `200 OK` with the full card object. The
response always includes the three new fields and the new `audioStatus` shape.

### Regenerate Audio — respects skip flags

```
POST /api/cards/{id}/regenerate-audio
```

Behaviour change: aspects whose skip flag is `true` are excluded from the regeneration
attempt — they are not queued to TTS, and the server does NOT clear their existing
`null` audio (it was already `null`). All other aspects (skip = `false`) follow the
existing rule: regenerate iff source text non-empty AND audio currently `null`.

**Response**: full updated card object, unchanged shape (with the new fields).

---

## Audio fetch endpoint (NEW)

```
GET /api/cards/{id}/audio/{aspect}
```

Stream the raw audio bytes for a single aspect of one card. Used by the editor's
inline play button (US2).

**Path parameters**:
- `id` — card ID.
- `aspect` — one of:
  - `spelling`
  - `definition`
  - `example/{index}` — zero-based index into the `examples` list (e.g. `example/0`).

**Responses**:

- `200 OK`
  - `Content-Type`: the stored AudioClip's `contentType` (typically `audio/mpeg`).
  - Body: raw audio bytes.
- `404 Not Found`
  - The card exists but the requested aspect has no audio (skip ON, prior TTS failure,
    `not-applicable`, or `aspect` parsed but out of range for examples).
  - Body: `{"error":"audio_not_found","message":"..."}`.
- `400 Bad Request`
  - Malformed `aspect` path (e.g. `example/abc`, `nonsense`).
  - Body: `{"error":"validation_failed","message":"..."}`.
- `404 Not Found` (card-level)
  - The card itself does not exist.
  - Body: existing `card_not_found` shape.

The endpoint is read-only and idempotent. CORS settings inherited from the existing
`CorsConfig` apply (`*` and `null` origins allowed — same as the JSON endpoints, so the
React dev server and Anki webview can both fetch it).

---

## Render endpoints (delta)

### `GET /render/{id}/front`

Behaviour change: when the random-aspect picker chooses `reading`, the audio
candidate is sourced from `vc.spellingAudio` (was `vc.readingAudio`). When the chosen
audio is `null` for any reason — skip flag, prior TTS failure, or reading-with-null-
spelling — the template renders the prompt text and omits the `<audio>` element
entirely (silent prompt). The picker is NOT re-rolled to find an audio-bearing
aspect (per spec Q1 clarification).

The HTML structure is unchanged. The JSON-side projection of the renderer is
unaffected (render endpoints serve HTML only).

### `GET /render/{id}/back`, `GET /render/{id}`

Unchanged. The back side has always shown all aspect text without playing audio and
will continue to do so.

---

## Error response shape

Existing error response envelope is unchanged across endpoints:

```json
{ "error": "<machine-token>", "message": "<human-readable string>" }
```

New `<machine-token>` introduced by this feature: `audio_not_found` (used by the new
audio fetch endpoint when an aspect has no clip).
