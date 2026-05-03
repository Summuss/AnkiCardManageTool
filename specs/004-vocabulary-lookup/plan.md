# Implementation Plan: Vocabulary Lookup & Auto-Fill

**Branch**: `004-vocabulary-lookup` | **Date**: 2026-05-03 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `specs/004-vocabulary-lookup/spec.md`

## Summary

Add a "検索" button to the create-card screen that opens a modal-style dictionary search.
The modal hits the **Moji Dictionary API** in two phases:

1. **Search** — `GET https://api.mojidict.com/.../search/all?text=<q>&types=102&...` is
   called as the user types (debounced ~300 ms). The frontend renders the
   `word.list[].title` strings as clickable rows; `word.list[].targetId` is kept as the
   row's identifier.
2. **Detail** — clicking a row issues `GET https://.../word/detailInfo?wordId=<id>`. The
   response is projected into a view-model containing: spelling (`word.spell`), reading
   (`word.pron`), pitch accent (`word.accent`), and a list of `Definition { id, text,
   examples[] }` built by joining `subdetails[]` (where `lang == "ja"`) to `examples[]`
   (where `lang == "ja"`) on `examples.subdetailsId == subdetails._id`.

The user picks one definition; the modal closes and populates the existing
`VocabularyForm` fields (spelling, reading, pitchAccent, definition, examples). The
existing save / TTS pipeline is unchanged — auto-fill is purely a frontend convenience
that produces the same payload shape `VocabularyForm.handleSubmit` already builds.

To avoid CORS issues calling Moji directly from the browser AND to keep the Moji request
shape (the `types` repeated query parameter) hidden behind a stable contract, the
backend exposes two thin proxy endpoints:

```
GET /api/dictionary/search?text=<q>           → list of search results
GET /api/dictionary/words/{wordId}            → projected detail view-model
```

Both endpoints serve already-projected JSON (the Moji response is reduced server-side
to only the fields the form needs), so the frontend never sees Moji's full payload and
can be re-pointed at a different dictionary later without changing any UI code.

Per the spec clarifications: real-time search is debounced; race conditions are handled
by tracking a generation counter on each in-flight search; if the form already has any
non-empty field, an in-modal confirm dialog runs before the auto-fill (US3).

## Technical Context

**Language/Version**: Java 17 (backend), JavaScript/ES2022 (frontend) — unchanged
**Primary Dependencies**: Spring Boot 3.x, Spring Web (RestClient / WebClient for the
outbound Moji calls), Spring Data MongoDB, React 18. **No new runtime dependencies are
introduced** — Spring's built-in HTTP client and Jackson handle the Moji proxy; React's
built-in `useState` / `useEffect` handle the modal.
**Storage**: None added. The Moji response is not persisted; the auto-fill result lives
only in component state until the user clicks Save (which then runs the existing
create-card path).
**Testing**: JUnit 5 + Mockito for the new `DictionaryController` and `MojiClient`
(mock the upstream HTTP via `MockRestServiceServer` or a simple `@MockBean`). No
frontend tests (project norm).
**Target Platform**: Linux/macOS localhost — single user. The Moji endpoints are public
and require no auth header for the example queries.
**Project Type**: Web application — `backend/` (Spring Boot) + `frontend/` (React SPA).
**Performance Goals**: Live search results visible within **1 s** of typing pause (P95,
SC-002). Total search → pick-detail → form-filled flow under **15 s** for an everyday
word (SC-001). Debounce window 300 ms (well under the 250–400 ms range from FR-005).
**Constraints**:
- The browser **MUST NOT** call `api.mojidict.com` directly — CORS would block it and
  the dependency would become a deploy-time concern of the static frontend host. All
  Moji traffic goes through the Spring backend, which is already same-origin (localhost).
- The Moji response shape MUST NOT leak into React components. The backend projects
  Moji's `subdetails`/`examples` arrays into the cleaner `Definition { id, text,
  examples[] }` shape so the frontend never has to do the `lang == "ja"` filter or the
  `subdetailsId` join.
- Auto-fill is a frontend-only operation — it does not call the backend's create-card
  endpoint until the user clicks Save. This keeps the search modal cheap to retry.
**Scale/Scope**: Single user; one search at a time; one in-flight detail fetch at a
time. The Moji API has no published rate limits for the public search endpoint, but
debounce + request-coalescing keep traffic low (≤ 4 req/s in the worst case).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Status |
|-----------|------|--------|
| I. Java Lambda & Stream First | The Moji projection in the backend MUST be a Stream pipeline: filter `subdetails` to `lang == "ja"`, group `examples` by `subdetailsId` via `Collectors.groupingBy`, then `map` each ja-subdetail to a `Definition` view-model. No imperative loops. The outbound HTTP call uses Spring's `RestClient` (which returns deserialised objects directly) so no `for`-loop over the JSON tree. | ✅ PASS — design uses `Stream.filter` + `Collectors.groupingBy` + `Stream.map`. |
| II. React Simplicity & Full Comments | The new `WordSearchModal.jsx` is a single functional component using only `useState` and `useEffect` — no custom hooks, no context, no portals beyond a basic fixed-position overlay. The debounce is a plain `setTimeout` cleanup inside `useEffect` (no `useDebounce` library). Every JSX block carries a comment for React newcomers; the modal's three view modes (search, detail, confirm) are flat top-level conditionals, not nested ternaries or component composition. | ✅ PASS — single-file component, plain hooks, comments mandatory. |

No violations to justify.

## Project Structure

### Documentation (this feature)

```text
specs/004-vocabulary-lookup/
├── plan.md              # This file
├── research.md          # Phase 0 output (Moji projection rules, debounce/race strategy, CORS path)
├── data-model.md        # Phase 1 output (DictionarySearchResult, WordDetail, Definition view-models)
├── quickstart.md        # Phase 1 output (manual end-to-end verification steps)
├── contracts/
│   └── api.md           # NEW endpoints: /api/dictionary/search, /api/dictionary/words/{id}
├── checklists/
│   └── requirements.md  # From /speckit-specify
└── tasks.md             # Phase 2 output (created by /speckit-tasks — NOT here)
```

### Source Code (repository root)

Diff from feature 003 layout — additions and modifications only:

```text
backend/
├── src/main/java/com/ankitool/
│   ├── client/
│   │   └── MojiClient.java                       # NEW — outbound HTTP wrapper around api.mojidict.com
│   ├── dto/
│   │   ├── DictionarySearchResultDto.java        # NEW — { wordId, title, excerpt }
│   │   ├── WordDetailDto.java                    # NEW — { spelling, reading, pitchAccent, definitions[] }
│   │   └── DefinitionDto.java                    # NEW — { id, text, examples[] }
│   ├── service/
│   │   └── DictionaryService.java                # NEW — projection (Moji JSON → DTOs), Stream-first
│   ├── controller/
│   │   └── DictionaryController.java             # NEW — GET /api/dictionary/search, /api/dictionary/words/{id}
│   └── config/
│       └── RestClientConfig.java                 # NEW (or extended) — registers a RestClient bean for MojiClient
└── src/test/java/com/ankitool/
    ├── service/DictionaryServiceTest.java        # NEW — projection rules (lang filter, subdetailsId join, missing fields)
    └── controller/DictionaryControllerTest.java  # NEW — 200 happy paths, 502 upstream failure, 400 empty query

frontend/
├── src/
│   ├── components/
│   │   ├── VocabularyForm.jsx                    # add "検索" button + handler that opens the modal and applies the result
│   │   └── WordSearchModal.jsx                   # NEW — single component covering search, detail view, and overwrite-confirm
│   └── services/
│       └── api.js                                # add searchDictionary(text) and getWordDetail(wordId) helpers
```

**Structure Decision**: Same web application layout as features 002 / 003. The new
backend code is a thin client + projection service + controller — no model changes, no
new persistence. The new frontend code is one component plus two API helpers. The
search button lives inside `VocabularyForm.jsx` (the existing component already owns
all five target fields), keeping the wiring trivial: the modal's "apply" callback just
calls the existing setters.

## Complexity Tracking

> No constitution violations requiring justification.
