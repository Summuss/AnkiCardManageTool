# API Contract: Vocabulary Lookup & Auto-Fill

**Base URL**: `http://localhost:8080`
**Protocol**: HTTP/1.1, JSON
**Date**: 2026-05-03
**Supersedes**: nothing — these are net-new endpoints. The card / audio / render
endpoints from features 001 / 002 / 003 are unchanged.

---

## New endpoints

### `GET /api/dictionary/search`

Search the dictionary for matching word entries.

**Query parameters**:

| Name   | Type   | Required | Notes                                                                       |
|--------|--------|----------|-----------------------------------------------------------------------------|
| `text` | string | yes      | The user's search query. Sent to Moji as `text=<value>`. Empty / whitespace-only is rejected with `400`. |

**Success**: `200 OK`

```json
[
  {
    "wordId": "198949703",
    "title":  "みおくる | 見送る ⓪③",
    "excerpt": "[他动·五段] 送行；观望；推迟；放弃"
  },
  {
    "wordId": "220120w150542",
    "title":  "みおく | 見置く",
    "excerpt": "[动·文言四段] 放置不管；搁置不理。"
  }
]
```

The list reflects the order Moji returned, with non-word target types filtered out.
The list MAY be empty (`[]`) — that means "Moji returned no word matches", not an
error. The frontend renders an "no matches" message in this case (FR-014).

**Errors**:

| Status | Error code                | When                                                  |
|--------|---------------------------|-------------------------------------------------------|
| `400`  | `validation_failed`       | `text` missing, empty, or whitespace-only.            |
| `502`  | `dictionary_upstream_error` | Moji returned non-2xx, timed out, or was unreachable. |

Error envelope follows the existing `GlobalExceptionHandler` shape:

```json
{
  "error":   "validation_failed",
  "message": "Query parameter 'text' is required and must be non-blank.",
  "status":  400
}
```

---

### `GET /api/dictionary/words/{wordId}`

Fetch the full detail for one search result.

**Path parameter**:

| Name     | Type   | Required | Notes                                                  |
|----------|--------|----------|--------------------------------------------------------|
| `wordId` | string | yes      | Opaque identifier returned in `DictionarySearchResult.wordId`. Forwarded verbatim to Moji as `wordId=<value>`. |

**Success**: `200 OK`

```json
{
  "wordId":      "198949703",
  "spelling":    "見送る",
  "reading":     "みおくる",
  "pitchAccent": "⓪③",
  "definitions": [
    {
      "id":   "59627",
      "text": "離れていくものを見つづける。",
      "examples": [
        "飛んでいく鳥を見送る。"
      ]
    }
  ]
}
```

Field shape rules (mirror the Moji projection rules from spec § Clarifications):

- `spelling`, `reading`, `pitchAccent` come from `word.spell` / `word.pron` /
  `word.accent`. `reading` and `pitchAccent` MAY be empty strings if Moji omits them.
- `definitions[]` includes one entry per `subdetails[]` item where `lang == "ja"`.
- `definitions[].id` is `subdetails._id`.
- `definitions[].text` is `subdetails.title`.
- `definitions[].examples[]` includes every `examples[]` item where
  `lang == "ja"` and `examples.subdetailsId == definitions[].id`. Other-language
  examples (translations) are excluded.

**Errors**:

| Status | Error code                  | When                                                  |
|--------|-----------------------------|-------------------------------------------------------|
| `400`  | `validation_failed`         | `wordId` empty / whitespace.                          |
| `404`  | `dictionary_word_not_found` | Moji's detail endpoint returned 404 / no entry.       |
| `502`  | `dictionary_upstream_error` | Moji returned non-2xx (other than 404), timed out, or was unreachable. |

---

## Upstream contract reference (Moji — for backend implementer)

Recorded here so the backend implementation has the exact shapes pinned in one place.
The frontend never sees these — the projections in `DictionaryService` are the only
consumers.

### Moji search

```
GET https://api.mojidict.com/app/mojidict/api/v1/search/all
    ?text={text}
    &types=102&types=106&types=103&types=671
    &highlight=true
```

Backend uses **only** `response.word.list[]` items where `targetType == 102`. From each
such item it carries forward `targetId` → `wordId`, `title`, `excerpt`. All other
top-level keys (`grammar`, `example`, `examQuestion`) are discarded.

### Moji detail

```
GET https://api.mojidict.com/app/mojidict/api/v1/word/detailInfo?wordId={wordId}
```

Backend uses these fields only:

- `word.spell` → `spelling`
- `word.pron` → `reading`
- `word.accent` → `pitchAccent`
- `subdetails[]` filtered to `lang == "ja"` → `definitions[]` (`_id` → `id`,
  `title` → `text`)
- `examples[]` filtered to `lang == "ja"` → grouped under matching `subdetails._id` →
  `definitions[].examples[]` (`title` → string)

All other fields (`romaji`, `tags`, `notationTitle`, `subdetailsIds`, `exampleIds`,
`details`, `notes`, `qalist`, `users`, etc.) are discarded.

---

## Frontend → backend usage

The new helpers added to `frontend/src/services/api.js`:

```js
// Live dictionary search. Called inside WordSearchModal's debounced effect.
// Returns the parsed JSON array (DictionarySearchResultDto[]).
async function searchDictionary(text) { ... }

// Fetch the projected detail for one search result.
// Returns the parsed JSON object (WordDetailDto).
async function getWordDetail(wordId) { ... }
```

Both helpers use the same `fetch()` style as the existing `listCards` / `getCard` /
`createCard` calls in `api.js`. No request body, plain GET.

---

## Backwards compatibility

These are net-new endpoints under a brand-new path prefix (`/api/dictionary/...`). No
existing endpoint is renamed or removed. No existing JSON response shape changes.
Clients on older versions of the frontend that don't know about these endpoints simply
won't call them — the dictionary search button is added in the same release.
