# Tasks: Card & Anki Enhancements

**Input**: Design documents from `/home/summus/Code/ankitool/specs/005-card-anki-enhancements/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, quickstart.md
**Tests**: Automated backend tests are included because the specification defines mandatory independent tests and the plan calls out JUnit/Mockito coverage; frontend remains manual per project norm.
**Organization**: Tasks are grouped by user story so each story can be implemented and verified independently after the shared setup/foundation.

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Enable existing project infrastructure needed by the Anki Connect reconciler.

- [X] T001 Enable Spring scheduled polling in backend/src/main/java/com/ankitool/AnkitoolApplication.java

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Add shared persistence and response primitives required before Anki sync story work can safely start.

**CRITICAL**: Complete this phase before implementing US1 so sync state, settings, and deletion-queue data have stable names.

- [X] T002 Create SyncState enum with SYNCED, PENDING, FAILED, NOT_SYNCED_LEGACY in backend/src/main/java/com/ankitool/model/SyncState.java
- [X] T003 Add ankiNoteId and syncState fields with NOT_SYNCED_LEGACY read fallback in backend/src/main/java/com/ankitool/model/Card.java
- [X] T004 Add pending/failed sync query and count methods in backend/src/main/java/com/ankitool/repository/CardRepository.java
- [X] T005 [P] Create PendingDeletion document model in backend/src/main/java/com/ankitool/ankiconnect/PendingDeletion.java
- [X] T006 Create PendingDeletionRepository with oldest-first query in backend/src/main/java/com/ankitool/ankiconnect/PendingDeletionRepository.java
- [X] T007 [P] Create AnkiConnectSettings singleton document with defaults and validation helpers in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectSettings.java
- [X] T008 Create AnkiConnectSettingsRepository in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectSettingsRepository.java
- [X] T009 Expose syncState and ankiNoteId in vocabulary responses in backend/src/main/java/com/ankitool/dto/VocabularyCardResponse.java

**Checkpoint**: Shared sync metadata is represented in MongoDB entities, repositories, and card responses.

---

## Phase 3: User Story 1 - Sync card create/delete to Anki via Anki Connect (Priority: P1) MVP

**Goal**: Local card create/update/delete remains authoritative while Anki Connect mirrors notes when reachable and clearly tracks pending or failed sync.

**Independent Test**: With Anki and Anki Connect running, create a vocabulary card and confirm one Anki note appears with CardId; edit it and confirm the same note updates; delete it and confirm the note disappears. With Anki stopped, confirm local saves/deletes still complete and pending state later reconciles automatically or via Sync now.

### Tests for User Story 1

- [X] T010 [P] [US1] Add JSON-RPC envelope, success, and error-mapping tests for version/addNote/updateNoteFields/deleteNotes in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectClientTest.java
- [X] T011 [P] [US1] Add settings, status, and sync-now endpoint tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectControllerTest.java
- [X] T012 [P] [US1] Add pending card, failed card, and pending deletion drain tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectReconcilerTest.java
- [X] T013 [US1] Extend create/update/delete sync side-effect tests in backend/src/test/java/com/ankitool/service/CardServiceTest.java

### Implementation for User Story 1

- [X] T014 [P] [US1] Create AnkiConnectException for JSON-RPC, validation, and reachability failures in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectException.java
- [X] T015 [P] [US1] Create AnkiConnectStatus response model with reachability, version, counts, timestamp, and error in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectStatus.java
- [X] T016 [P] [US1] Create AnkiConnectSettingsRequest DTO for settings validation in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectSettingsRequest.java
- [X] T017 [US1] Implement settings load/save/default resolution in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectSettingsService.java
- [X] T018 [US1] Implement low-level RestClient JSON-RPC calls for version, addNote, updateNoteFields, and deleteNotes in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectClient.java
- [X] T019 [US1] Implement note-field mapping and upsert/delete orchestration in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectService.java
- [X] T020 [US1] Implement scheduled polling, sync-now drain, cached status, card retry, and pending deletion retry in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectReconciler.java
- [X] T021 [US1] Implement GET/POST settings, GET status, and POST sync-now endpoints in backend/src/main/java/com/ankitool/controller/AnkiConnectController.java
- [X] T022 [US1] Map validation and Anki Connect exceptions to contract error responses in backend/src/main/java/com/ankitool/exception/GlobalExceptionHandler.java
- [X] T023 [US1] Integrate create/update/delete/saveOnly with syncState, ankiNoteId, AnkiConnectService, and PendingDeletionRepository in backend/src/main/java/com/ankitool/service/CardService.java
- [X] T024 [US1] Return vocabulary DTOs and sync fields from list/get/create/update responses in backend/src/main/java/com/ankitool/controller/CardController.java
- [X] T025 [US1] Add Anki Connect settings, status, and sync-now API helpers in frontend/src/services/api.js
- [X] T026 [P] [US1] Create SyncNowButton with pending count, reachable state, and manual drain action in frontend/src/components/SyncNowButton.jsx
- [X] T027 [P] [US1] Create SettingsPage form for URL, deckName, and modelName in frontend/src/pages/SettingsPage.jsx
- [X] T028 [US1] Render SyncNowButton and refresh card list after sync-now in frontend/src/pages/CardListPage.jsx
- [X] T029 [US1] Add /settings route to the React router in frontend/src/App.jsx
- [X] T030 [US1] Show not-synced and failed sync badges with tooltips in frontend/src/components/CardListItem.jsx
- [X] T031 [US1] Style sync badges, settings form, and sync-now control in frontend/src/index.css

**Checkpoint**: US1 is complete when Anki Connect calls are made through the backend only, local writes survive Anki outages, pending/failed state is visible, and both scheduled and manual reconciliation work.

---

## Phase 4: User Story 2 - Word class field with auto-fill from dictionary lookup (Priority: P2)

**Goal**: Vocabulary cards carry an editable wordClass value, and dictionary search auto-fill extracts the first leading bracket token from Moji excerpts.

**Independent Test**: Search for a result like `[他动·五段] 送行...`, select any definition, confirm the form field becomes `他动·五段`, save, reopen, and confirm it persists. Select a result without a leading bracket and confirm the field is blank.

### Tests for User Story 2

- [X] T032 [P] [US2] Add wordClass extraction edge-case tests in backend/src/test/java/com/ankitool/service/DictionaryServiceTest.java
- [X] T033 [US2] Add vocabulary wordClass request/response persistence tests in backend/src/test/java/com/ankitool/controller/CardControllerTest.java

### Implementation for User Story 2

- [X] T034 [US2] Add optional wordClass field with null-safe getter/setter in backend/src/main/java/com/ankitool/model/VocabularyCard.java
- [X] T035 [US2] Include wordClass in vocabulary response DTOs in backend/src/main/java/com/ankitool/dto/VocabularyCardResponse.java
- [X] T036 [US2] Add wordClass to dictionary search result contract in backend/src/main/java/com/ankitool/dto/DictionarySearchResultDto.java
- [X] T037 [US2] Extract leading bracketed word class from Moji excerpts during search projection in backend/src/main/java/com/ankitool/service/DictionaryService.java
- [X] T038 [US2] Preserve selected search result wordClass and include it in auto-fill payloads in frontend/src/components/WordSearchModal.jsx
- [X] T039 [US2] Add wordClass state, input, submit payload, edit preload, and auto-fill handling in frontend/src/components/VocabularyForm.jsx
- [X] T040 [US2] Style the wordClass form row consistently with vocabulary fields in frontend/src/index.css

**Checkpoint**: US2 is complete when wordClass survives create/edit/list/detail cycles and lookup auto-fill never grabs non-bracket snippet text.

---

## Phase 5: User Story 3 - Anki front shows which aspect is being prompted (Priority: P2)

**Goal**: Every vocabulary front render includes a visible Chinese label identifying whether the prompt is spelling, reading, definition, or example.

**Independent Test**: Render `/render/{cardId}/front` with fixtures that force each aspect and confirm the label is `拼写`, `发音`, `释义`, or `例句` beside the matching prompt.

### Tests for User Story 3

- [X] T041 [US3] Add forced-aspect label assertions for spelling, reading, definition, and example fronts in backend/src/test/java/com/ankitool/controller/RenderControllerTest.java

### Implementation for User Story 3

- [X] T042 [P] [US3] Create Aspect enum for SPELLING, READING, DEFINITION, and EXAMPLE in backend/src/main/java/com/ankitool/model/Aspect.java
- [X] T043 [US3] Tag front-render candidates with Aspect and pass aspectLabel to Thymeleaf in backend/src/main/java/com/ankitool/controller/RenderController.java
- [X] T044 [US3] Render the aspect label with consistent inline Anki-webview styling in backend/src/main/resources/templates/vocabulary-front.html

**Checkpoint**: US3 is complete when the chosen prompt and visible aspect label always match.

---

## Phase 6: User Story 4 - Manual replay button on Anki front (Priority: P3)

**Goal**: When the chosen front aspect has audio, the Anki front exposes a visible replay button that rewinds and plays the same audio from 0:00 without removing current autoplay behavior.

**Independent Test**: Open a front with audio, wait for autoplay, click replay after completion and during playback, and confirm the same audio restarts from 0:00. Open a no-audio front and confirm no replay control appears.

### Tests for User Story 4

- [X] T045 [US4] Add replay button present/absent assertions for audio and no-audio fronts in backend/src/test/java/com/ankitool/controller/RenderControllerTest.java

### Implementation for User Story 4

- [X] T046 [US4] Add stable audio id and replay button markup that rewinds and plays the chosen audio in backend/src/main/resources/templates/vocabulary-front.html
- [X] T047 [US4] Preserve existing autoplay behavior while conditioning replay visibility on audioDataUrl in backend/src/main/resources/templates/vocabulary-front.html

**Checkpoint**: US4 is complete when replay is additive, hidden for no-audio aspects, and never stacks overlapping playback.

---

## Phase 7: User Story 5 - Tag select can be closed without picking a tag (Priority: P3)

**Goal**: The tag selector closes through click-outside, Escape, and a visible close affordance without adding or changing tags.

**Independent Test**: Open the tag selector, press Escape, click outside, and use the visible close affordance; confirm the dropdown closes, selected tags are unchanged, and host modal/page Escape handlers do not fire on the same keypress.

### Implementation for User Story 5

- [X] T048 [US5] Stop Escape propagation and add a visible close option inside the dropdown in frontend/src/components/TagInput.jsx
- [X] T049 [US5] Style the tag selector close option and hover/focus states in frontend/src/index.css

**Checkpoint**: US5 is complete when dismissal never commits an empty/partial tag and a single Escape only closes the dropdown.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Validate the full feature after desired stories are complete.

- [X] T050 [P] Reconcile implementation details against API contract examples in specs/005-card-anki-enhancements/contracts/api.md
- [X] T051 [P] Run backend automated tests with Maven using backend/pom.xml
- [X] T052 [P] Run frontend production build using frontend/package.json
- [ ] T053 Execute manual Anki, lookup, front-render, replay, settings, and tag-selector scenarios in specs/005-card-anki-enhancements/quickstart.md
- [X] T054 Review completed task coverage and mark implemented items in specs/005-card-anki-enhancements/tasks.md

---

## Dependencies & Execution Order

### Phase Dependencies

- Setup (Phase 1): no dependencies.
- Foundational (Phase 2): depends on Setup and blocks US1.
- User Story 1 (Phase 3): depends on Foundational.
- User Story 2 (Phase 4): can start after Foundational; integrates with existing feature 004 lookup.
- User Story 3 (Phase 5): can start after Foundational; independent of US1/US2.
- User Story 4 (Phase 6): depends on US3's candidate/template work only if both are implemented in the same pass; otherwise it can be applied directly to the existing template.
- User Story 5 (Phase 7): can start immediately after Setup; no backend dependency.
- Polish (Phase 8): depends on all selected stories.

### User Story Dependencies

- US1 (P1): MVP and largest behavioral change; no dependency on other stories after Foundational.
- US2 (P2): independent of US1; depends on feature 004 dictionary lookup code already in the repo.
- US3 (P2): independent of US1/US2; depends on existing render front endpoint.
- US4 (P3): related to US3 because both edit vocabulary-front.html, but functionally independent.
- US5 (P3): independent frontend UX fix.

### Within Each User Story

- Write backend tests before implementation tasks in that story.
- Create models/enums/repositories before services.
- Implement low-level clients before orchestration services.
- Implement services before controllers and frontend API calls.
- Complete a checkpoint and run focused verification before moving to the next priority.

## Parallel Opportunities

- T005 and T007 can run in parallel after T002 because they create unrelated model files.
- T010, T011, and T012 can run in parallel because they create distinct backend test files.
- T014, T015, and T016 can run in parallel because they create independent support classes.
- T026 and T027 can run in parallel because they create distinct frontend components/pages.
- T032 can run in parallel with T033 once US2 backend contracts are understood.
- US2, US3, and US5 can be implemented in parallel by different developers after Phase 2, with attention to shared frontend/src/index.css edits.
- T050, T051, and T052 can run in parallel during polish.

## Parallel Example: User Story 1

```text
Task: "Add JSON-RPC envelope, success, and error-mapping tests for version/addNote/updateNoteFields/deleteNotes in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectClientTest.java"
Task: "Add settings, status, and sync-now endpoint tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectControllerTest.java"
Task: "Add pending card, failed card, and pending deletion drain tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectReconcilerTest.java"
```

## Parallel Example: User Story 2

```text
Task: "Add wordClass extraction edge-case tests in backend/src/test/java/com/ankitool/service/DictionaryServiceTest.java"
Task: "Add vocabulary wordClass request/response persistence tests in backend/src/test/java/com/ankitool/controller/CardControllerTest.java"
```

## Parallel Example: User Story 5

```text
Task: "Stop Escape propagation and add a visible close option inside the dropdown in frontend/src/components/TagInput.jsx"
Task: "Style the tag selector close option and hover/focus states in frontend/src/index.css"
```

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Complete Phase 1 and Phase 2.
2. Complete Phase 3 tests, backend integration, frontend settings, badge, and sync-now UI.
3. Stop and validate create/edit/delete online, offline create, offline delete, automatic reconciliation, and manual sync-now.

### Incremental Delivery

1. Deliver US1 so Anki lifecycle sync is usable.
2. Deliver US2 so vocabulary cards gain wordClass persistence and lookup auto-fill.
3. Deliver US3 so Anki front prompts are self-describing.
4. Deliver US4 so learners can replay front audio manually.
5. Deliver US5 so tag selector dismissal friction is gone.

### Manual Verification Targets

- Backend: `cd backend && mvn test`
- Frontend: `cd frontend && npm run build`
- Browser/Anki: follow `specs/005-card-anki-enhancements/quickstart.md`
