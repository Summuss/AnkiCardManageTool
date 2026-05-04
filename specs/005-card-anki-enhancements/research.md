# Research: Card & Anki Enhancements

This document resolves the unknowns that drive the Phase 1 design.

## R1 — Anki Connect JSON-RPC: shape and which actions to use

**Decision**: Use the Anki Connect plugin (https://foosoft.net/projects/anki-connect/)
JSON-RPC v6 over HTTP POST to `http://127.0.0.1:8765`. Use exactly four
actions: `version` (reachability ping), `addNote`, `updateNoteFields`,
`deleteNotes`.

**Rationale**:
- `addNote` returns the new Anki note ID — that is the value we persist as
  `Card.ankiNoteId` and use thereafter to address the note.
- `updateNoteFields` mutates an existing note in place; this satisfies FR-003
  (one Anki note per tool card; edits update, never duplicate).
- `deleteNotes` takes an array of note IDs; we call it with a single-element
  array.
- `version` is the cheapest reachability check — returns the plugin's API
  version number with no side effects. Good fit for the periodic poll.

The JSON-RPC envelope is:

```json
{
  "action": "addNote",
  "version": 6,
  "params": { ...action-specific... }
}
```

**`addNote` params**:

```json
{
  "note": {
    "deckName": "<configured>",
    "modelName": "<configured note type>",
    "fields": {
      "Spelling": "...",
      "Reading": "...",
      "PitchAccent": "...",
      "Definition": "...",
      "Examples": "<line1>\n<line2>",
      "WordClass": "...",
      "CardId": "<tool's MongoDB _id>"
    },
    "tags": ["..."],
    "options": { "allowDuplicate": true }
  }
}
```

`allowDuplicate: true` matters — without it, Anki Connect refuses notes whose
first field collides with an existing note in the same deck. In our model the
first field is `Spelling`; two cards with the same word but different
definitions are intended (one definition per card per FR-001 of feature 001),
so we must allow duplicates and rely on `CardId` as the disambiguator.

**`updateNoteFields` params**: same `fields` map, addressed by `id` (the
`ankiNoteId`).

**`deleteNotes` params**: `{ "notes": [<ankiNoteId>] }`.

**Errors**: Anki Connect returns `{ "result": ..., "error": null|"<message>" }`.
We map non-null `error` to a `AnkiConnectException`. Network/timeouts are
caught at the `RestClient` layer and treated identically to "unreachable" —
the card stays in `PENDING` state.

**Alternatives considered**:
- *Anki's native HTTP sync protocol*: too heavy (full deck sync), tied to
  AnkiWeb account. Out of scope.
- *Writing the .anki2 SQLite file directly*: bypasses Anki's locking; risky
  if Anki is open. Anki Connect is the documented integration path.
- *Anki Connect "addNotes" (plural) for batching*: not needed — we issue one
  call per card mutation. Reconciliation could batch later if it becomes a
  bottleneck.

## R2 — Where to store the Anki Connect settings

**Decision**: A singleton MongoDB document in a new `anki_connect_settings`
collection with `_id = "default"`. Loaded lazily by `AnkiConnectSettingsRepo`
on first access; defaults are constants on `AnkiConnectSettings`. Edited via
`POST /api/anki-connect/settings`.

**Rationale**:
- Keeps user-editable runtime config in MongoDB (same place the cards live);
  no `application.yml` edits, no restarts, satisfies FR-007.
- A singleton document is the simplest representation — single-user app, no
  reason to model multiple "profiles".
- Defaults as Java constants (not in `application.yml`) so a fresh install
  with no settings document still works out of the box.

**Schema**:
```text
anki_connect_settings:
  _id           : "default"
  url           : "http://127.0.0.1:8765"
  deckName      : "AnkiTool"
  modelName     : "AnkiToolCard"
  updatedAt     : Instant
```

**Alternatives considered**:
- *application.yml only*: rejected per Q2 (in-app UI is required).
- *application.yml + UI override*: rejected (Q2 chose A — UI only). Removes
  one source of truth.
- *Per-card-type settings*: only one note type today, no need.

## R3 — Reconciliation strategy

**Decision**: Two complementary triggers, per Q3:

1. **Periodic background poll** every 30 s, implemented with Spring's
   `@Scheduled`. The poll runs `version` against Anki Connect; if reachable,
   it streams `repository.findBySyncState(PENDING)` and replays each card's
   pending operation (`addNote` if `ankiNoteId == null`, otherwise
   `updateNoteFields`; `deleteNotes` is a special case — when a card is
   deleted in the tool while in `PENDING` state, the local row is removed
   and we add the orphan `ankiNoteId` to a deletion queue we drain on the
   same poll).
2. **Explicit "Sync now"** via `POST /api/anki-connect/sync-now`, which
   triggers the same drain logic on demand. Returns the resulting pending
   count so the UI badge can update without waiting for the next poll.

**Pending-deletion edge case**: when the user deletes a card in the tool
while Anki is offline, we cannot leave the row around (the user's intent is
"this card is gone"). Instead we move the orphan `ankiNoteId` into a small
`pending_deletions` collection (`{ ankiNoteId, queuedAt }`) drained by the
same reconciler. The collection is truncated as deletions succeed.

**Rationale**:
- 30 s poll is rare enough to be invisible (one cheap ping every half-minute)
  and frequent enough that a user who closed Anki for a few minutes won't
  see stale "not synced" indicators forever.
- Explicit "Sync now" gives the impatient user a way to verify state
  immediately and is also the path the UI uses to show a fresh pending count
  after settings changes.
- Modelling pending deletions in their own collection keeps the `cards`
  collection's lifecycle simple: deleted-in-tool means deleted-in-Mongo,
  always.

**Alternatives considered**:
- *Auto-only*: rejected per Q3 — power users want immediate confirmation.
- *Manual only*: rejected per Q3 — too easy to forget.
- *Long-polling Anki Connect*: not a feature of the plugin; `version` ping
  is the standard reachability check.

## R4 — Word-class extraction from `excerpt`

**Decision**: A pure helper on `DictionaryService`:

```java
String extractWordClass(String excerpt) {
    if (excerpt == null || !excerpt.startsWith("[")) return "";
    int end = excerpt.indexOf(']');
    if (end <= 1) return "";  // empty brackets or no closing bracket
    return excerpt.substring(1, end).trim();
}
```

Applied at projection time in `DictionaryService.search`. The extracted
value travels to the frontend in a new `wordClass` field on
`DictionarySearchResultDto`, alongside the original `excerpt`. The frontend
uses `wordClass` directly when populating the form; `excerpt` keeps its
existing display role in the result row.

**Rationale**:
- Done server-side so the rule is unit-testable and the frontend stays free
  of the parsing logic. Future changes to the rule (different bracket style,
  different dictionary) won't ripple through React code.
- `String.startsWith` + `indexOf` is the simplest implementation; no regex
  needed for a fixed prefix grammar. Constitution Principle I (Stream-first)
  doesn't apply to a single-string operation, but the call site fits inside
  the existing `Stream.map` in `DictionaryService.search`.

**Edge cases covered by tests**:
- `"[他动·五段] …"` → `"他动·五段"`
- `"[动·文言四段] 放置不管；搁置不理。"` → `"动·文言四段"`
- `"[] 释义"` → `""` (empty brackets)
- `""`, `null` → `""`
- `"无方括号开头的释义"` → `""` (no leading bracket)
- `"[a][b] text"` → `"a"` (first leading bracket only — `indexOf(']')` finds
  the first close)
- `"[未闭合"` → `""` (no closing bracket)

**Alternatives considered**:
- *Regex `^\[([^\]]*)\]`*: equivalent semantics, more cryptic; the
  StringIndex-based version is friendlier to read.
- *Frontend extraction*: rejected — duplicates the rule and makes future
  swapping harder.

## R5 — Aspect indicator on the Anki front

**Decision**: Add an `aspect` enum value (`SPELLING`, `READING`, `DEFINITION`,
`EXAMPLE`) to each candidate built in `RenderController.renderFront`. The
chosen candidate's aspect is mapped through a small label table and passed
to the Thymeleaf template as `${aspectLabel}`:

| `Aspect` enum | `aspectLabel` (rendered) |
|---------------|--------------------------|
| `SPELLING`    | `拼写`                   |
| `READING`     | `发音`                   |
| `DEFINITION`  | `释义`                   |
| `EXAMPLE`     | `例句`                   |

Template change in `vocabulary-front.html`:

```html
<div class="anki-front__aspect" th:text="${aspectLabel}">…</div>
<div class="anki-front__prompt"><span th:text="${prompt}">…</span></div>
```

**Rationale**:
- Centralizing the label table on the backend means Anki templates require
  zero changes — same fetch URL, richer HTML inside.
- Chinese labels match the rest of the app's UI chrome.
- Keeping `aspect` server-side rather than letting the frontend infer it
  from the prompt text is robust to overlap (e.g. if the same string
  happened to be a valid spelling and a valid reading).

**Alternatives considered**:
- *Inferring aspect from the prompt content*: ambiguous. Rejected.
- *Localizing labels via `Accept-Language`*: out of scope; app is
  single-locale today.

## R6 — Replay button on the Anki front

**Decision**: Inline `<button>` with a tiny inline script. The existing
`<audio>` element gets an `id="ankiAudio"`; the button calls
`audioEl.currentTime = 0; audioEl.play()`. The existing three-times autoplay
loop is preserved unchanged (it is a separate inline script that listens to
`ended` and calls `play()` twice more on its own counter).

```html
<audio id="ankiAudio" th:if="${audioDataUrl != null}" autoplay
       th:src="${audioDataUrl}" style="display:none;"></audio>
<button th:if="${audioDataUrl != null}"
        type="button" class="anki-front__replay"
        onclick="var a=document.getElementById('ankiAudio');a.currentTime=0;a.play();">
  ▶ 再次播放
</button>
```

**Rationale**:
- Smallest possible change; lives entirely in the template. No new endpoint,
  no new state, no React component.
- Hiding the button when `audioDataUrl == null` is a one-liner Thymeleaf
  conditional and matches FR-017.
- Resetting `currentTime = 0` before `play()` matches FR-018 / FR-019 and is
  consistent with the inline-editor `AudioPlayButton.jsx` behaviour from
  feature 003.

**Alternatives considered**:
- *Custom React on the Anki front*: Anki's webview can run JS but loading
  React is overkill. Rejected.
- *Adding a click handler in the existing autoplay script*: works but
  couples two concerns; the inline `onclick` is clearer.

## R7 — Tag selector dismissal UX

**Decision**: Three-part fix in `TagInput.jsx`:

1. **Escape now also stops propagation** (`e.stopPropagation()` in the
   existing `Escape` branch of `handleKeyDown`) so a single Escape closes
   only the dropdown, not any host modal/page listening at a higher level.
2. **Visible "✕" close button** added inside the dropdown footer:

   ```jsx
   <li className="tag-input__option tag-input__option--close"
       onMouseDown={e => { e.preventDefault(); setIsOpen(false) }}>
     ✕ Close
   </li>
   ```

   This makes the existing-but-invisible dismissal behaviour discoverable.
3. **Click-outside handler unchanged** — already present and working in the
   current code (verified against `TagInput.jsx:39-48`).

**Rationale**:
- The bug is partly perceptual (users don't know Escape works) and partly
  real (Escape inside a modal can bubble up and close the modal). Fixing
  both with the smallest possible delta keeps the component simple.
- Constitution Principle II: no new abstractions. The fix is two single-line
  changes plus one new `<li>`.

**Alternatives considered**:
- *Replace TagInput with Headless UI's Combobox*: violates Principle II
  (introduces a new dependency and an opaque API). Rejected.
- *Auto-close on blur*: risky — a tag click also fires blur on the input,
  which would close the dropdown before the click handler runs. Rejected.

## R8 — Existing `vocabulary-front.html` autoplay-three-times mechanism

**Finding**: The current `vocabulary-front.html` (verified at the file) does
NOT carry the "play three times" loop in code — it relies on `<audio
autoplay>` and Anki's note-template repetition. To add a *visible* replay
button without breaking that, we add the button next to the `<audio>` element
unconditionally (when audio exists). The replay button's `play()` call works
whether the autoplay-three-times mechanism is implemented client-side here or
inside the Anki template wrapper.

**Decision**: No change to the autoplay logic in this feature. The replay
button is additive. If the three-times loop is currently implemented in the
Anki template wrapper outside this codebase, the user can keep that wrapper;
the replay button still works because it operates on the same `<audio>`
element by id.

## R9 — Backfill semantics for pre-existing cards

**Decision**: Strict forward-only per FR-007a:
- A new card created by the user after this feature ships → `syncState =
  PENDING` immediately, then flips to `SYNCED` once Anki Connect succeeds.
- An existing card (already in MongoDB before this feature) → stays
  `syncState = null` (interpreted as `NOT_SYNCED_LEGACY`) until the user
  edits or deletes it, at which point the edit/delete flow promotes it
  through the normal pending → synced lifecycle.
- The "not synced" badge in the card list shows for both `PENDING` and
  `NOT_SYNCED_LEGACY`. Tooltip text differs slightly so the user can tell
  them apart.

**Rationale**: Per Q1, no batch backfill at launch. Lazy migration on next
edit means the user controls the timing; a card never edited stays untouched
in MongoDB and never appears in Anki. Acceptable per the clarification.

**Schema implication**: `syncState` is nullable / has a fourth
`NOT_SYNCED_LEGACY` enum value. Choose the latter so the field is always
non-null in new code paths.

## R10 — Concurrency between save and Anki Connect

**Decision**: The Anki Connect call happens on the same thread as the
controller request, *after* the local repository save has committed. We do
NOT spawn a worker thread or use `@Async`.

**Rationale**:
- The local save must be observable by the UI before the response returns.
- A 50-ms Anki Connect call piggybacking on the same request is well within
  the 5 s SC-001/SC-002 budget and keeps the code synchronous and easy to
  reason about.
- If Anki Connect is slow (timeout), the user's save still returns within
  the request timeout; we simply mark it `PENDING` and the reconciler
  retries.
- Constitution Principle II values simplicity. `@Async` would add a thread
  pool and lifecycle to debug; not worth it for a 50-ms call.

**Alternatives considered**:
- *Async fire-and-forget*: complicates response shape (we couldn't return
  `syncState=SYNCED` in the create response if the call hadn't completed).
- *Two-phase commit / outbox*: massively over-engineered for one user.

## Summary of resolved unknowns

All Q1/Q2/Q3 spec clarifications already resolved upstream. Phase 0 adds
implementation-level decisions for: JSON-RPC actions (R1), settings storage
(R2), reconciliation triggers (R3), word-class extraction rule (R4), aspect
labels (R5), replay button (R6), tag selector fix (R7), autoplay-three-times
compatibility (R8), pre-existing card semantics (R9), and concurrency model
(R10). No NEEDS CLARIFICATION remain.
