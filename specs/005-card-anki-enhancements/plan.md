# Implementation Plan: Card & Anki Enhancements

**Branch**: `005-card-anki-enhancements` | **Date**: 2026-05-04 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `specs/005-card-anki-enhancements/spec.md`

## Summary

Five additive changes, three on the backend (Java/Spring Boot) and two on the
frontend (React):

1. **Anki Connect sync** (US1, P1) — wire `CardService.create / update / delete`
   into a new `AnkiConnectService` that issues `addNote` / `updateNoteFields` /
   `deleteNotes` JSON-RPC calls to the local Anki Connect plugin
   (`http://127.0.0.1:8765` by default). Each tool card carries a new
   `ankiNoteId` (Long) and `syncState` enum (`SYNCED` / `PENDING` / `FAILED`)
   stored on the `Card` document. When Anki Connect is unreachable, the local
   save still completes; the card is flagged `PENDING` and surfaces a "not
   synced" indicator in the list. Reconciliation runs (a) automatically on a
   periodic reachability poll and (b) on demand via a new
   `POST /api/anki-connect/sync-now` endpoint backed by a "Sync now" button in
   the frontend. **Forward-only** per FR-007a — no batch backfill of cards
   created before this feature ships.
2. **Word class field** (US2, P2) — add `wordClass: String` to `VocabularyCard`
   and to the lookup search-result projection. The search projection now strips
   the leading bracketed token from `excerpt` and exposes it as a separate
   `wordClass` field so the frontend's auto-fill knows which value to put in
   the form's new "词类" input.
3. **Aspect indicator on Anki front** (US3, P2) — `RenderController.renderFront`
   already chooses an aspect at random; we tag each candidate with an `aspect`
   key (`SPELLING` / `READING` / `DEFINITION` / `EXAMPLE`) and pass a localized
   label string into the `vocabulary-front.html` template, which renders it
   above the prompt text.
4. **Replay button on Anki front** (US4, P3) — `vocabulary-front.html` gains a
   visible `<button>` that calls `audioEl.currentTime = 0; audioEl.play()`. The
   existing three-times autoplay loop stays intact (also a tiny inline script
   already on the front).
5. **Tag selector close UX** (US5, P3) — fix `TagInput.jsx` so Escape always
   closes the dropdown and `event.stopPropagation()` keeps the host
   modal/page's Escape handler from firing on the same keypress. Add a small
   visible "✕" close affordance inside the dropdown for discoverability.

Anki Connect settings (URL, deck name, note type name) live in a new MongoDB
singleton document edited via an in-app settings screen
(`POST /api/anki-connect/settings`). The settings UI is a minimal React form
mounted at `/settings` in the existing router.

Per Phase 0 clarifications, the field mapping from `VocabularyCard` to Anki
note fields is a documented convention (`Spelling`, `Reading`, `PitchAccent`,
`Definition`, `Examples`, `WordClass`, `CardId`) with `CardId` carrying the
tool's MongoDB `_id` as the unambiguous link. The user is responsible for
creating a matching note type in Anki — the tool does not create note types.

## Technical Context

**Language/Version**: Java 17 (backend), JavaScript/ES2022 (frontend) — unchanged.
**Primary Dependencies**: Spring Boot 3.x, Spring Data MongoDB, Spring Web
(`RestClient` for outbound JSON-RPC to Anki Connect), Thymeleaf (existing — for
the Anki front template), React 18, React Router 6 (already in `package.json`
for the settings route). **No new runtime dependencies are introduced.**
**Storage**: MongoDB 7. New fields on the `cards` collection
(`ankiNoteId: Long?`, `syncState: enum`); new `anki_connect_settings` singleton
collection (one document, `_id="default"`). Pending sync operations are
modeled implicitly by `Card.syncState != SYNCED` — no separate queue
collection.
**Testing**: JUnit 5 + Mockito; mock the Anki Connect HTTP via Spring's
`MockRestServiceServer` or a `@MockBean` on `AnkiConnectService`. New tests in
`CardServiceTest` (sync side-effect on create/update/delete),
`AnkiConnectServiceTest` (JSON-RPC envelope shape, error mapping, reachability
poll), `DictionaryServiceTest` (excerpt → wordClass extraction),
`RenderControllerTest` (aspect label + replay-button presence). No frontend
tests (project norm).
**Target Platform**: Linux/macOS localhost — single user. Anki desktop runs on
the same machine; Anki Connect listens on `127.0.0.1:8765` by default. Anki
front HTML is fetched by Anki's webview from `http://localhost:8080/render/...`,
same-origin to nothing visible to the user — already working today.
**Project Type**: Web application — `backend/` (Spring Boot) + `frontend/`
(React SPA).
**Performance Goals**:
- Anki Connect create/delete completes within 5 s of save (SC-001/SC-002),
  measured at the controller level. The Anki Connect plugin responds in
  ~50 ms locally; budget covers retries on cold-Anki cases.
- Reachability poll runs every 30 s; cheap (single `version` JSON-RPC call,
  ~50 ms); no impact on regular request latency.
- Word class extraction is a one-line `String.indexOf` + `substring`; trivial.
- Aspect label rendering adds one Thymeleaf variable; trivial.
**Constraints**:
- Anki Connect calls **MUST NOT** block the local save. The pattern is:
  1. Persist the card to MongoDB with `syncState = PENDING`.
  2. Best-effort fire the Anki Connect call.
  3. On success, update `ankiNoteId` and flip `syncState = SYNCED`.
  4. On failure, leave `syncState = PENDING` and let the reconciler retry.
  This guarantees FR-005 (no silent loss) and SC-003 (0% silent loss).
- The browser **MUST NOT** call Anki Connect directly. CORS would block it,
  and we'd lose the local sync-state guarantees. All Anki Connect traffic
  goes through the Spring backend.
- Settings live in MongoDB, not in `application.yml`. The defaults
  (`http://127.0.0.1:8765`, `"AnkiTool"` deck, `"AnkiToolCard"` note type)
  are hardcoded constants in `AnkiConnectSettings` and used only when no
  settings document exists.
- The aspect label uses Chinese strings (`拼写 / 发音 / 释义 / 例句`) to
  match the existing UI's mixed-locale style; the rest of the front is
  Japanese content + Chinese chrome already.
**Scale/Scope**: Single user; one Anki Connect call per card mutation; pending
queue size in steady state is 0 (Anki always reachable) and bounded by the
total card count when Anki is offline (~100s in practice). No multi-tenant
concerns.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Status |
|-----------|------|--------|
| I. Java Lambda & Stream First | The new `AnkiConnectService` builds JSON-RPC envelopes via record literals + `Map.of` and parses responses via Jackson — no manual `for`-loops. The reconciler walks `repository.findBySyncState(PENDING)` and processes via `Stream.forEach` (or `.parallelStream()` if needed). The word-class extractor is a single `String` operation, no loops. | ✅ PASS |
| II. React Simplicity & Full Comments | The new `SettingsPage.jsx` is a single functional component using only `useState` and `useEffect`. The "Sync now" button is a tiny `<button>` + `useState` for the count badge. The Anki front replay button is a hand-written `<button>` in `vocabulary-front.html` calling a 4-line inline script — not a React component at all. The fix to `TagInput.jsx` is a one-line `e.stopPropagation()` plus a visible `✕` button — no new abstractions. Every new JSX block carries a comment for React newcomers. | ✅ PASS |

No violations to justify.

## Project Structure

### Documentation (this feature)

```text
specs/005-card-anki-enhancements/
├── plan.md              # This file
├── research.md          # Phase 0 — Anki Connect JSON-RPC shape, settings storage,
│                          word-class extraction rule, aspect-label localization,
│                          tag-selector dismissal patterns
├── data-model.md        # Phase 1 — Card sync fields, AnkiConnectSettings document,
│                          VocabularyCard.wordClass, Aspect enum
├── quickstart.md        # Phase 1 — manual end-to-end verification steps
├── contracts/
│   └── api.md           # NEW endpoints: GET/POST /api/anki-connect/settings,
│                          POST /api/anki-connect/sync-now,
│                          GET /api/anki-connect/status; updated DictionarySearchResult
├── checklists/
│   └── requirements.md  # From /speckit-specify
└── tasks.md             # Phase 2 — created by /speckit-tasks (NOT here)
```

### Source Code (repository root)

Diff from feature 004 layout — additions and modifications only:

```text
backend/
├── src/main/java/com/ankitool/
│   ├── ankiconnect/                              # NEW package — keeps the integration self-contained
│   │   ├── AnkiConnectClient.java                # NEW — JSON-RPC wrapper (RestClient)
│   │   ├── AnkiConnectService.java               # NEW — high-level: addNote / updateNote / deleteNote / ping
│   │   ├── AnkiConnectReconciler.java            # NEW — @Scheduled poll for PENDING cards
│   │   └── AnkiConnectSettings.java              # NEW — settings document + repository
│   ├── controller/
│   │   ├── AnkiConnectController.java            # NEW — settings GET/POST, sync-now, status
│   │   ├── CardController.java                   # MODIFIED — surface syncState in responses
│   │   └── RenderController.java                 # MODIFIED — emit aspect label + replay-control flag
│   ├── dto/
│   │   ├── DictionarySearchResultDto.java        # MODIFIED — add wordClass field
│   │   └── VocabularyCardResponse.java           # MODIFIED — add syncState + ankiNoteId
│   ├── model/
│   │   ├── Card.java                             # MODIFIED — add ankiNoteId, syncState
│   │   ├── VocabularyCard.java                   # MODIFIED — add wordClass
│   │   └── SyncState.java                        # NEW — enum SYNCED, PENDING, FAILED
│   ├── service/
│   │   ├── CardService.java                      # MODIFIED — call AnkiConnectService on create/update/delete
│   │   └── DictionaryService.java                # MODIFIED — extract wordClass from excerpt
│   └── repository/
│       └── CardRepository.java                   # MODIFIED — add findBySyncState(SyncState)
├── src/main/resources/
│   ├── application.yml                           # MODIFIED — add anki.connect defaults
│   └── templates/
│       └── vocabulary-front.html                 # MODIFIED — aspect label + replay button
└── src/test/java/com/ankitool/
    ├── ankiconnect/
    │   ├── AnkiConnectServiceTest.java           # NEW
    │   ├── AnkiConnectReconcilerTest.java        # NEW
    │   └── AnkiConnectControllerTest.java        # NEW
    ├── service/
    │   ├── CardServiceTest.java                  # MODIFIED — sync side-effects
    │   └── DictionaryServiceTest.java            # MODIFIED — wordClass extraction
    └── controller/
        └── RenderControllerTest.java             # MODIFIED — aspect label + replay markup

frontend/
├── src/
│   ├── components/
│   │   ├── TagInput.jsx                          # MODIFIED — Escape stopPropagation + visible close button
│   │   ├── VocabularyForm.jsx                    # MODIFIED — wordClass input, auto-fill
│   │   ├── WordSearchModal.jsx                   # MODIFIED — pass wordClass to onApply payload
│   │   ├── CardListItem.jsx                      # MODIFIED — show "not synced" badge
│   │   └── SyncNowButton.jsx                     # NEW — pending-count + sync-now action
│   ├── pages/
│   │   ├── SettingsPage.jsx                      # NEW — Anki Connect settings form
│   │   └── CardListPage.jsx                      # MODIFIED — render SyncNowButton in header
│   ├── services/
│   │   └── api.js                                # MODIFIED — anki-connect/settings, sync-now, status
│   └── App.jsx                                   # MODIFIED — add /settings route
```

**Structure Decision**: Keep the existing two-project layout (Spring Boot
`backend/` + Vite-React `frontend/`). Anki Connect lives in its own
`com.ankitool.ankiconnect` package on the backend so the integration is one
import boundary away from `CardService` — easy to mock in tests and easy to
disable wholesale if needed (e.g. when running headless without Anki). On the
frontend, the settings page is a new top-level route; the "Sync now" button is
a small leaf component reused on the card list page.

## Complexity Tracking

> No Constitution violations to justify. This section is empty.
