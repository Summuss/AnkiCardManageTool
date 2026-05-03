---

description: "Task list for feature 004 - Vocabulary Lookup & Auto-Fill"
---

# Tasks: Vocabulary Lookup & Auto-Fill

**Input**: Design documents from `/specs/004-vocabulary-lookup/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, quickstart.md

**Tests**: Backend test tasks are included because plan.md explicitly calls for JUnit +
Mockito coverage for `DictionaryController`, `MojiClient`, and projection rules. No
frontend tests are included, matching the project norm recorded in plan.md.

**Organization**: Tasks are grouped by user story so each story can be implemented and
verified in isolation as an MVP increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Task can run in parallel with other [P] tasks (different files, no shared deps)
- **[Story]**: User-story label (US1, US2, US3)
- File paths are absolute-from-repo-root for clarity

## Path Conventions

- Backend Java: `backend/src/main/java/com/ankitool/...`
- Backend tests: `backend/src/test/java/com/ankitool/...`
- Backend resources: `backend/src/main/resources/...`
- Frontend: `frontend/src/...`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Add dictionary client configuration without changing persistence or the
existing card/TTS save flow.

- [X] T001 Add `dictionary.moji.*` configuration defaults to `backend/src/main/resources/application.yml` with keys `baseUrl`, `searchPath`, `detailPath`, `connectTimeoutMillis`, and `readTimeoutMillis`.
- [X] T002 [P] Create `backend/src/main/java/com/ankitool/config/RestClientConfig.java` exposing a Moji-targeted `RestClient` bean configured from `dictionary.moji.baseUrl` and 5-second connect/read timeouts.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Shared DTOs and error plumbing required before any story can expose or consume
dictionary lookup data.

**CRITICAL**: No user-story work should begin until these DTOs and exception envelopes exist.

- [X] T003 [P] Create immutable `backend/src/main/java/com/ankitool/dto/DefinitionDto.java` with fields `id`, `text`, and `examples`.
- [X] T004 [P] Create immutable `backend/src/main/java/com/ankitool/dto/DictionarySearchResultDto.java` with fields `wordId`, `title`, and `excerpt`.
- [X] T005 [P] Create immutable `backend/src/main/java/com/ankitool/dto/WordDetailDto.java` with fields `wordId`, `spelling`, `reading`, `pitchAccent`, and `definitions`.
- [X] T006 [P] Create dictionary domain exceptions in `backend/src/main/java/com/ankitool/exception/DictionaryUpstreamException.java` and `backend/src/main/java/com/ankitool/exception/DictionaryWordNotFoundException.java`.
- [X] T007 Update `backend/src/main/java/com/ankitool/exception/GlobalExceptionHandler.java` to return `dictionary_upstream_error` with HTTP 502, `dictionary_word_not_found` with HTTP 404, and `validation_failed` with HTTP 400 for dictionary validation failures.

**Checkpoint**: DTO and error foundations are ready; user stories can consume the same
backend response contract.

---

## Phase 3: User Story 1 - Search a word and auto-fill the card form (Priority: P1) 🎯 MVP

**Goal**: From the vocabulary create form, open a search modal, query Moji, choose a word,
choose one Japanese definition, and populate spelling, reading, pitch accent, definition,
and that definition's examples into the existing form.

**Independent Test**: Open the create-card screen, choose Vocabulary, click "検索", type
`みおく`, select a result, view grouped Japanese definitions/examples, pick one definition,
and verify the form is populated and can be saved using the normal create-card path.

### Tests for User Story 1

- [X] T008 [P] [US1] Create `backend/src/test/java/com/ankitool/service/DictionaryServiceTest.java` covering Moji search projection: read only `word.list[]`, keep only `targetType == 102`, map `targetId` to `wordId`, preserve result order, and default missing `excerpt` to `""`.
- [X] T009 [P] [US1] Extend `backend/src/test/java/com/ankitool/service/DictionaryServiceTest.java` covering Moji detail projection: keep only `subdetails.lang == "ja"`, keep only `examples.lang == "ja"`, join examples by `examples.subdetailsId == subdetails._id`, and default missing reading/pitchAccent to `""`.
- [X] T010 [P] [US1] Create `backend/src/test/java/com/ankitool/client/MojiClientTest.java` using `MockRestServiceServer` to assert the search request uses `/app/mojidict/api/v1/search/all`, repeated `types=102&types=106&types=103&types=671`, `highlight=true`, and encoded `text`.
- [X] T011 [P] [US1] Create `backend/src/test/java/com/ankitool/controller/DictionaryControllerTest.java` covering `GET /api/dictionary/search?text=みおく` and `GET /api/dictionary/words/{wordId}` happy-path JSON responses with mocked service data.

### Implementation for User Story 1

- [X] T012 [P] [US1] Create `backend/src/main/java/com/ankitool/client/MojiClient.java` with `search(String text)` and `detail(String wordId)` methods using `RestClient` to call Moji's search/detail endpoints and deserialize only the raw fields needed for projection.
- [X] T013 [US1] Create `backend/src/main/java/com/ankitool/service/DictionaryService.java` with Stream-first projection from Moji search/detail raw responses into `DictionarySearchResultDto` and `WordDetailDto`, including `Collectors.groupingBy` for example grouping.
- [X] T014 [US1] Create `backend/src/main/java/com/ankitool/controller/DictionaryController.java` exposing `GET /api/dictionary/search?text=<q>` and `GET /api/dictionary/words/{wordId}` with non-blank validation before delegating to `DictionaryService`.
- [X] T015 [P] [US1] Add `DICTIONARY_URL`, `searchDictionary(text)`, and `getWordDetail(wordId)` helpers to `frontend/src/services/api.js`, returning parsed JSON and throwing on non-2xx responses with the backend error message when available.
- [X] T016 [P] [US1] Create `frontend/src/components/WordSearchModal.jsx` as a single plain functional component with `useState` and `useEffect`, initial search view, focused input, live results list, row click detail fetch, detail view, definition pick callback, and JSX block comments.
- [X] T017 [US1] Update `frontend/src/components/VocabularyForm.jsx` to render a "検索" button only in create mode (`!initialValue.id`), open `WordSearchModal`, and implement `applyAutoFill(payload)` by calling existing setters for spelling, reading, pitchAccent, definition, examples, and exampleAudioSkips.
- [X] T018 [US1] Update `frontend/src/index.css` with accessible modal overlay, dialog, search input, result row, detail definition, example grouping, and primary/secondary modal action styles that fit the Phase 7 token system.

**Checkpoint**: US1 is fully usable end-to-end and can be demoed independently.

---

## Phase 4: User Story 2 - Robust search UX under real-world conditions (Priority: P2)

**Goal**: Make the modal reliable for empty input, no matches, slow network, upstream
failure, fast typing, stale responses, retry, and back navigation.

**Independent Test**: Open the search modal and verify: empty input makes no API call;
rapid typing produces only the final debounced request; zero results show a no-matches
message; upstream failure shows retry; stale responses never overwrite newer state; back
from detail preserves the previous query/results.

### Tests for User Story 2

- [X] T019 [P] [US2] Extend `backend/src/test/java/com/ankitool/controller/DictionaryControllerTest.java` covering `400 validation_failed` for blank `text`, `502 dictionary_upstream_error` for search/detail upstream failures, and `404 dictionary_word_not_found` for missing details.
- [X] T020 [P] [US2] Extend `backend/src/test/java/com/ankitool/client/MojiClientTest.java` covering timeout/non-2xx mapping to `DictionaryUpstreamException` and Moji 404 detail mapping to `DictionaryWordNotFoundException`.

### Implementation for User Story 2

- [X] T021 [US2] Update `backend/src/main/java/com/ankitool/client/MojiClient.java` so network failures, timeouts, and non-2xx upstream responses map to `DictionaryUpstreamException`, while Moji detail 404 maps to `DictionaryWordNotFoundException`.
- [X] T022 [US2] Update `backend/src/main/java/com/ankitool/controller/DictionaryController.java` to reject blank search text and blank/invalid word ids with the documented `validation_failed` message from `specs/004-vocabulary-lookup/contracts/api.md`.
- [X] T023 [US2] Update `frontend/src/components/WordSearchModal.jsx` so empty or whitespace-only input resets to `idle`, renders no list/message, and performs no `searchDictionary()` call.
- [X] T024 [US2] Update `frontend/src/components/WordSearchModal.jsx` to debounce search with a 300 ms `setTimeout` cleanup, cancel/ignore in-flight searches with `AbortController` plus a `useRef` request counter, and render loading state while the current request is active.
- [X] T025 [US2] Update `frontend/src/components/WordSearchModal.jsx` to render `empty` state for zero results, `error` state with retry for search failures, and clear stale results when a new failed search completes.
- [X] T026 [US2] Update `frontend/src/components/WordSearchModal.jsx` so result-row detail fetches use the same request-counter stale-response guard, detail errors show retry, and clicking "Back" returns to the previous query/results without re-searching.
- [X] T027 [US2] Update `frontend/src/index.css` with modal loading, empty, error, retry, disabled-row, and back-navigation states with both hover and focus-visible affordances.

**Checkpoint**: US1 + US2 work together; the modal remains predictable under common failure
and race conditions.

---

## Phase 5: User Story 3 - Protect existing form data from accidental overwrite (Priority: P3)

**Goal**: Warn before auto-fill overwrites any already-entered create-form content, list the
affected fields, and allow confirm or cancel.

**Independent Test**: Type into one or more vocabulary form fields, search and choose a
definition, confirm that an overwrite warning lists affected fields, cancel leaves the form
unchanged, and confirm applies the auto-fill. Repeat with an empty form and verify no warning.

### Implementation for User Story 3

- [X] T028 [US3] Update `frontend/src/components/VocabularyForm.jsx` to pass a fresh form snapshot (`spelling`, `reading`, `pitchAccent`, `definition`, `examples`) into `WordSearchModal` every render.
- [X] T029 [US3] Update `frontend/src/components/WordSearchModal.jsx` to compute non-empty affected fields at definition-pick time, switch to a flat `confirm` view when any are present, and apply directly when the form is empty.
- [X] T030 [US3] Update `frontend/src/components/WordSearchModal.jsx` so confirm applies the pending definition and closes the modal, while cancel clears `pendingPick` and returns to the same detail view without changing parent form state.
- [X] T031 [US3] Update `frontend/src/index.css` with overwrite-confirm field list, confirm/cancel actions, and mobile-safe spacing for the confirmation view.

**Checkpoint**: All user stories are independently functional; auto-fill no longer silently
overwrites user-entered form data.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Final verification, documentation, and small consistency checks spanning the
feature.

- [X] T032 [P] Update `specs/004-vocabulary-lookup/quickstart.md` with any deviations discovered during implementation, including actual result ids or queries that work reliably with Moji.
- [X] T033 [P] Audit `frontend/src/components/WordSearchModal.jsx` comments and structure for Constitution Principle II: one functional component, only `useState`/`useEffect`/`useRef`, flat render branches, and comments on every JSX block.
- [X] T034 [P] Audit `backend/src/main/java/com/ankitool/service/DictionaryService.java` for Constitution Principle I: all collection filtering, grouping, mapping, and joining use Stream pipelines and `Collectors`, with no imperative loops over Moji arrays.
- [X] T035 Run backend verification with `cd backend && mvn test` and fix failures in `backend/src/main/java/com/ankitool/...` or `backend/src/test/java/com/ankitool/...`.
- [X] T036 Run frontend verification with `cd frontend && npm run build` and fix failures in `frontend/src/...`.
- [ ] T037 Run the manual flow in `specs/004-vocabulary-lookup/quickstart.md` against a live backend/frontend/Moji connection and record follow-up TODOs in `specs/004-vocabulary-lookup/quickstart.md`.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately.
- **Foundational (Phase 2)**: Requires Phase 1. Blocks all user stories because response
  DTOs and error mapping are shared.
- **US1 (Phase 3)**: Requires Foundation. Delivers the MVP happy path.
- **US2 (Phase 4)**: Requires US1's modal and backend endpoints; hardens the same flow.
- **US3 (Phase 5)**: Requires US1's apply callback and modal detail view; adds overwrite
  confirmation before applying the same payload.
- **Polish (Phase 6)**: Depends on all targeted user stories being complete.

### User Story Dependencies

- **US1 (P1)**: MVP; can start after Foundation.
- **US2 (P2)**: Builds on US1's `WordSearchModal` and `/api/dictionary/...` endpoints.
- **US3 (P3)**: Builds on US1's auto-fill callback and US2's stable detail/error view.

### Within Each User Story

- Backend tests before backend implementation.
- DTOs before services; services before controllers.
- API helpers before modal integration.
- Modal implementation before `VocabularyForm` integration.
- Story complete before moving to the next priority.

### Parallel Opportunities

- T002 can run alongside T001.
- T003, T004, T005, and T006 can run in parallel after Phase 1.
- T008, T009, T010, and T011 can run in parallel before US1 backend implementation.
- T015, T016, and T018 touch separate frontend files and can proceed in parallel after API shape is agreed.
- T019 and T020 can run in parallel for US2 backend edge-case coverage.
- T032, T033, and T034 can run in parallel during polish.

---

## Parallel Example: User Story 1

```bash
# Backend tests can be authored together first:
Task: "Create DictionaryServiceTest projection coverage in backend/src/test/java/com/ankitool/service/DictionaryServiceTest.java"
Task: "Create MojiClientTest HTTP request coverage in backend/src/test/java/com/ankitool/client/MojiClientTest.java"
Task: "Create DictionaryControllerTest happy-path endpoint coverage in backend/src/test/java/com/ankitool/controller/DictionaryControllerTest.java"

# Frontend files can be split after the endpoint contract is stable:
Task: "Add dictionary API helpers in frontend/src/services/api.js"
Task: "Create WordSearchModal.jsx in frontend/src/components/WordSearchModal.jsx"
Task: "Add modal styles in frontend/src/index.css"
```

## Parallel Example: User Story 2

```bash
Task: "Extend DictionaryControllerTest edge-case coverage in backend/src/test/java/com/ankitool/controller/DictionaryControllerTest.java"
Task: "Extend MojiClientTest upstream failure coverage in backend/src/test/java/com/ankitool/client/MojiClientTest.java"
Task: "Add modal empty/loading/error UI states in frontend/src/components/WordSearchModal.jsx"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1: Setup.
2. Complete Phase 2: Foundation.
3. Complete Phase 3: US1 happy path.
4. Stop and validate the independent US1 scenario: search, detail, pick definition, form populated, save succeeds.

### Incremental Delivery

1. Setup + Foundation → stable backend DTO/error contract.
2. US1 → deliver search-to-fill MVP.
3. US2 → add robust empty/error/race/retry behavior.
4. US3 → add overwrite protection.
5. Polish → run automated and manual verification.

### Parallel Team Strategy

With multiple developers:

- Developer A: T008/T009/T013 (`DictionaryService` projection and tests).
- Developer B: T010/T012 (`MojiClient` HTTP wrapper and tests).
- Developer C: T015/T016/T018 (`api.js`, modal component, modal styles).
- Integrator: T014/T017 then story-level verification.

---

## Notes

- [P] tasks touch different files or isolated test cases and can run concurrently.
- Story labels map directly to the spec's US1, US2, and US3 priorities.
- The feature adds no persistent entities and must not add Moji-derived fields to saved cards.
- The browser must call only `/api/dictionary/...`, never `https://api.mojidict.com` directly.
- Stop at each checkpoint to validate that the current story remains independently demoable.
