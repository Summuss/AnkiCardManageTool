# API Contracts: Card & Anki Enhancements

This document specifies the new and modified HTTP endpoints introduced by
this feature. All endpoints are served by the existing Spring Boot backend
on `http://localhost:8080`.

## New endpoints

### `GET /api/anki-connect/settings`

Returns the current Anki Connect settings, falling back to defaults if no
settings document has been saved yet.

**Request**: no body, no query params.

**Response 200**:
```json
{
  "url": "http://127.0.0.1:8765",
  "deckName": "AnkiTool",
  "modelName": "AnkiToolCard",
  "updatedAt": "2026-05-04T12:00:00Z"
}
```

`updatedAt` is `null` when defaults are returned (no document saved yet).

### `POST /api/anki-connect/settings`

Saves (or replaces) the singleton settings document.

**Request**:
```json
{
  "url": "http://127.0.0.1:8765",
  "deckName": "AnkiTool",
  "modelName": "AnkiToolCard"
}
```

**Validation**:
- `url`: required, must be a valid `http://` or `https://` URI
- `deckName`: required, non-blank
- `modelName`: required, non-blank

**Response 200** (same shape as GET).

**Response 400** on validation failure:
```json
{ "error": "validation_failed", "message": "..." }
```

### `GET /api/anki-connect/status`

Returns the current Anki Connect reachability state and pending-operations
count. Used by the frontend's "Sync now" button to render its badge and the
header indicator.

**Response 200**:
```json
{
  "reachable": true,
  "version": 6,
  "pendingCardCount": 2,
  "pendingDeletionCount": 1,
  "failedCardCount": 0,
  "lastCheckedAt": "2026-05-04T12:34:56Z"
}
```

When unreachable:
```json
{
  "reachable": false,
  "version": null,
  "pendingCardCount": 5,
  "pendingDeletionCount": 0,
  "failedCardCount": 0,
  "lastCheckedAt": "2026-05-04T12:34:56Z",
  "error": "Connection refused"
}
```

The endpoint MUST NOT trigger a fresh Anki Connect ping on every request —
it returns the latest poll result (cached, refreshed by the 30 s scheduled
poll). The "Sync now" endpoint below is the way to force a fresh round-trip.

### `POST /api/anki-connect/sync-now`

Triggers an immediate reconciliation pass: pings Anki Connect, drains
`PENDING` cards (addNote / updateNoteFields), drains `pending_deletions`
(deleteNotes), then returns the post-drain status.

**Request**: no body.

**Response 200**: same shape as `GET /api/anki-connect/status` after the
drain has run.

**Response 503** if Anki Connect was unreachable (drain did not run):
```json
{
  "reachable": false,
  "pendingCardCount": 5,
  "pendingDeletionCount": 0,
  "failedCardCount": 0,
  "error": "Anki Connect at <url> is unreachable"
}
```

## Modified endpoints

### `GET /api/cards/{id}`, `GET /api/cards`

The vocabulary-card response shape gains `wordClass`, `syncState`, and
`ankiNoteId`:

```json
{
  "id": "...",
  "type": "VOCABULARY",
  "spelling": "見送る",
  "reading": "みおくる",
  "pitchAccent": "0",
  "definition": "送行；目送",
  "examples": ["..."],
  "wordClass": "他动·五段",
  "tags": ["..."],
  "spellingAudioSkip": false,
  "definitionAudioSkip": false,
  "exampleAudioSkips": [false, false],
  "audioStatus": { "spelling": "READY", "definition": "READY", "examples": ["READY", "READY"] },
  "hasMissingAudio": false,

  "syncState": "SYNCED",
  "ankiNoteId": 1715856000123,
  "createdAt": "...",
  "updatedAt": "..."
}
```

`syncState` is one of `SYNCED`, `PENDING`, `FAILED`, `NOT_SYNCED_LEGACY`.
`ankiNoteId` is `null` for cards that never synced.

The `GeneralCard` response gains the same `syncState` and `ankiNoteId`
fields (no `wordClass` — that's vocabulary-only).

### `POST /api/cards`, `PUT /api/cards/{id}`

**Request**: vocabulary requests now accept a `wordClass` field. All other
existing fields unchanged.

```json
{
  "type": "VOCABULARY",
  "spelling": "...",
  "reading": "...",
  "pitchAccent": "...",
  "definition": "...",
  "examples": ["..."],
  "wordClass": "他动·五段",     // NEW — optional
  "tags": ["..."],
  "spellingAudioSkip": false,
  "definitionAudioSkip": false,
  "exampleAudioSkips": [false, false]
}
```

**Validation**: `wordClass` is optional. Trimmed at the service layer.

**Side effect**: after saving the card to MongoDB, the controller-level flow
calls `AnkiConnectService.upsertNote(card)`. On success, the saved card has
`syncState = SYNCED` and a populated `ankiNoteId`. On failure, the card has
`syncState = PENDING` (or `FAILED`, see `AnkiConnectService` error mapping)
but is still saved locally. Either way the response carries the post-attempt
sync state.

**Response 201** (create) or 200 (update): the same `VocabularyCardResponse`
as GET, including `syncState` and `ankiNoteId`.

### `DELETE /api/cards/{id}`

**Side effect**: after removing the card from MongoDB, the controller-level
flow calls `AnkiConnectService.deleteNote(ankiNoteId)` if the card had a
non-null `ankiNoteId`. On failure, the orphan note ID is queued in
`pending_deletions` for the reconciler to retry. On success, no further
state.

**Response 204**: unchanged shape.

### `GET /render/{id}/front`

The front-render template now emits an aspect label above the prompt:

```html
<div class="anki-front">
  <div class="anki-front__aspect">拼写</div>
  <div class="anki-front__prompt"><span>見送る</span></div>
  <audio id="ankiAudio" autoplay src="data:audio/mpeg;base64,..."></audio>
  <button type="button" class="anki-front__replay"
          onclick="var a=document.getElementById('ankiAudio');a.currentTime=0;a.play();">
    ▶ 再次播放
  </button>
</div>
```

`aspect-label` text is one of `拼写`, `发音`, `释义`, `例句`. The
`<button>` is omitted entirely when no audio exists for the chosen aspect
(consistent with the existing `<audio>` omission rule from feature 003).

The model attribute names exposed by the controller are:
- `prompt: String` — chosen aspect's text (existing)
- `audioDataUrl: String?` — base64 data URL for the chosen aspect's audio (existing)
- `aspectLabel: String` — NEW; label string from the table in research.md R5

### `GET /api/dictionary/search`

The result rows now include `wordClass`:

```json
[
  {
    "wordId": "...",
    "title": "見送る",
    "excerpt": "[他动·五段] 送行；观望；推迟；放弃",
    "wordClass": "他动·五段"
  },
  {
    "wordId": "...",
    "title": "見送る",
    "excerpt": "",
    "wordClass": ""
  }
]
```

Existing fields unchanged.

### `GET /api/dictionary/words/{wordId}`

No change. (Word class is on the search result, not the detail. The frontend
remembers the search-row's `wordClass` and applies it on auto-fill.)

## JSON-RPC schemas (outbound — Anki Connect)

These are not HTTP endpoints WE expose; they are calls WE make. Documented
here for testability.

**Common envelope** (all calls):
```json
{
  "action": "<action>",
  "version": 6,
  "params": { ... }
}
```

**Common response envelope**:
```json
{ "result": <action-specific>, "error": null }
```

`error` is a string when the call failed; in that case `result` is `null`.

### `version`
Params: none. Result: integer (e.g. `6`).

### `addNote`
Params:
```json
{
  "note": {
    "deckName": "AnkiTool",
    "modelName": "AnkiToolCard",
    "fields": {
      "Spelling": "見送る",
      "Reading": "みおくる",
      "PitchAccent": "0",
      "Definition": "送行；目送",
      "Examples": "彼を駅まで見送った。\n手を振って見送る。",
      "WordClass": "他动·五段",
      "CardId": "65f3..."
    },
    "tags": ["..."],
    "options": { "allowDuplicate": true }
  }
}
```
Result: `Long` (the new note ID).

### `updateNoteFields`
Params:
```json
{
  "note": {
    "id": 1715856000123,
    "fields": { "...same map..." }
  }
}
```
Result: `null` on success.

### `deleteNotes`
Params: `{ "notes": [1715856000123] }`. Result: `null` on success.

## Error mapping

| Anki Connect outcome | Tool's `syncState` after attempt |
|----------------------|----------------------------------|
| HTTP 200, `error: null`             | `SYNCED` |
| HTTP 200, `error: "deck not found"` (or any non-null error) | `FAILED` |
| HTTP non-200 / connection refused / timeout                | `PENDING` |
| HTTP 200, `error: null`, but result missing for `addNote`  | `FAILED` (logged; should not happen) |

The reconciler retries `PENDING` and `FAILED` indefinitely on its 30-second
poll. The user-visible distinction:

- **PENDING** = "we'll keep trying — Anki probably just isn't running"
- **FAILED**  = "something is misconfigured — check your settings"
