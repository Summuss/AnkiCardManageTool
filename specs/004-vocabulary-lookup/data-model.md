# Phase 1 Data Model: Vocabulary Lookup & Auto-Fill

**Feature**: 004-vocabulary-lookup
**Date**: 2026-05-03

This feature **does not change** any persistent entity. The existing `VocabularyCard`,
`Card`, `GeneralCard`, `AudioClip`, and the `audioStatus` projection are all unchanged.
Auto-fill is purely a frontend convenience that ends with the same `POST /api/cards`
payload the form already produces.

What this document defines instead is the **transient view-model** that flows from the
Moji upstream → Spring backend → React frontend. These are DTOs and component state
only; nothing is persisted.

---

## Backend DTOs (Java)

### `DictionarySearchResultDto`

One row in the live results list returned by `GET /api/dictionary/search`.

| Field      | Type     | Required | Notes                                                        |
|------------|----------|----------|--------------------------------------------------------------|
| `wordId`   | `String` | yes      | Moji's `targetId`. Used as the path parameter for the detail call. |
| `title`    | `String` | yes      | Moji's `title` (display string, e.g. `"みおくる \| 見送る ⓪③"`). Rendered as-is in the row. |
| `excerpt`  | `String` | no       | Moji's `excerpt` (short definition snippet). Empty string if upstream omits it. |

Constructed only from upstream `word.list[]` items where `targetType == 102`. Other
target types (grammar / example / examQuestion) are filtered out at the service layer.

### `WordDetailDto`

The projected response of `GET /api/dictionary/words/{wordId}`.

| Field          | Type                | Required | Notes                                                |
|----------------|---------------------|----------|------------------------------------------------------|
| `wordId`       | `String`            | yes      | Echoes the path parameter for client-side correlation. |
| `spelling`     | `String`            | yes      | Moji's `word.spell`.                                 |
| `reading`      | `String`            | no       | Moji's `word.pron` (kana). Empty string if absent.   |
| `pitchAccent`  | `String`            | no       | Moji's `word.accent` (e.g. `"⓪③"`). Empty string if absent. |
| `definitions`  | `List<DefinitionDto>` | yes    | One entry per `subdetails[]` item where `lang == "ja"`. May be empty if upstream returns no Japanese subdetails. |

### `DefinitionDto`

One Japanese-language definition with its own example sentences.

| Field      | Type            | Required | Notes                                                                  |
|------------|-----------------|----------|------------------------------------------------------------------------|
| `id`       | `String`        | yes      | `subdetails._id` — used by the frontend as a React key and as the picker's selection id. |
| `text`     | `String`        | yes      | `subdetails.title` (the Japanese definition text).                     |
| `examples` | `List<String>`  | yes      | `examples[].title` for every Japanese example whose `subdetailsId` equals this `id`. May be empty. |

### Validation rules (server-side)

- `GET /api/dictionary/search?text=` (empty or whitespace-only) MUST return `400`
  `validation_failed`. The frontend shouldn't call it in that state, but the backend
  defends.
- `GET /api/dictionary/words/{wordId}` with a wordId that is empty/blank MUST return
  `400 validation_failed`. A wordId that Moji rejects (404 from upstream) MUST surface
  as `404 dictionary_word_not_found` from our endpoint.
- All upstream timeouts / 5xx / network failures map to `502
  dictionary_upstream_error` (matches the existing `GlobalExceptionHandler`
  envelope shape).

---

## Frontend state (React)

### `WordSearchModal` component state

The modal is a single component with these `useState` slots:

| State           | Type                                     | Default     | Notes                                                |
|-----------------|------------------------------------------|-------------|------------------------------------------------------|
| `query`         | `string`                                 | `""`        | The current input value.                             |
| `results`       | `DictionarySearchResultDto[]`            | `[]`        | Last successful search response.                     |
| `detail`        | `WordDetailDto \| null`                  | `null`      | When non-null, the modal is in the detail view.      |
| `view`          | `"search" \| "detail" \| "confirm"`      | `"search"`  | Top-level view mode switcher (flat conditional render). |
| `status`        | `"idle" \| "loading" \| "ok" \| "empty" \| "error"` | `"idle"` | Drives the empty / loading / error UI in the search view. |
| `errorMessage`  | `string`                                 | `""`        | Shown only when `status === "error"`.                |
| `pendingPick`   | `Definition \| null`                     | `null`      | The definition the user is about to apply, held while `view === "confirm"`. |

A `useRef` counter (`requestIdRef`) tags each in-flight fetch (Decision 6 in
research.md). It is intentionally not in `useState` because it must not trigger
re-renders.

### View-model passed to `VocabularyForm.applyAutoFill(payload)`

The payload the modal hands back to its parent form when a definition is confirmed:

```js
{
  spelling:    string,    // from WordDetail.spelling
  reading:     string,    // from WordDetail.reading; "" left as ""
  pitchAccent: string,    // from WordDetail.pitchAccent; "" left as ""
  definition:  string,    // from picked Definition.text
  examples:    string[],  // from picked Definition.examples (already a list of plain strings)
}
```

The parent's `applyAutoFill` simply forwards each field to its existing setter
(`setSpelling`, `setReading`, etc.) and replaces the `examples` array. No new state
slots; no new schema.

### Form-overwrite check

The "is the form non-empty" check runs at the moment the user clicks a definition row.
A field counts as non-empty if:

- `spelling.trim() !== ""`
- `reading.trim() !== ""`
- `pitchAccent.trim() !== ""`
- `definition.trim() !== ""`
- any `examples[i].trim() !== ""`

If at least one is true, the modal switches to `view: "confirm"` and shows the list of
non-empty fields. Otherwise it applies directly.

---

## Flow summary (end-to-end transient lifecycle)

```text
user types "みおく"
  ↓ debounce 300 ms
GET /api/dictionary/search?text=みおく       (Spring backend)
  ↓ MojiClient.search(text)
GET https://api.mojidict.com/...?text=みおく&types=102&...
  ↓ Moji response: { word: { list: [...] }, grammar: ..., example: ..., examQuestion: ... }
DictionaryService.projectSearch():
  word.list.filter(targetType == 102).map → DictionarySearchResultDto[]
  ↓ JSON
[ { wordId, title, excerpt }, ... ]                ← rendered in modal

user clicks "みおくる | 見送る"
  ↓
GET /api/dictionary/words/198949703               (Spring backend)
  ↓ MojiClient.detail(wordId)
GET https://api.mojidict.com/.../detailInfo?wordId=198949703
  ↓ Moji response: { word: {...}, subdetails: [...], examples: [...], ... }
DictionaryService.projectDetail():
  filter subdetails where lang=="ja"
  groupingBy examples where lang=="ja" by subdetailsId
  build WordDetailDto with ja definitions & their examples
  ↓ JSON
{ wordId, spelling, reading, pitchAccent, definitions: [ {id, text, examples}, ... ] }

user picks one definition
  ↓ (form-non-empty check; if non-empty, confirm dialog)
WordSearchModal.applyCallback({ spelling, reading, pitchAccent, definition, examples })
  ↓
VocabularyForm setters update existing state — modal closes

user clicks Save (existing save flow, unchanged)
  ↓
POST /api/cards { type:"VOCABULARY", spelling, reading, pitchAccent, definition, examples, ... }
```

No data is persisted as part of the lookup flow itself. The only persistence is the
final `POST /api/cards` which uses the unchanged feature-003 contract.
