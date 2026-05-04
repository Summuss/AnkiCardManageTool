# Tasks: Anki Sync & Word Class Display

**Input**: Design documents from `/specs/006-anki-sync-display/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, quickstart.md
**Tests**: Included because `research.md` explicitly requires backend AnkiConnect and render-template coverage.

**Organization**: Tasks are grouped by user story so each story can be implemented and tested independently.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel because it touches different files and has no dependency on incomplete tasks.
- **[Story]**: User story label, used only inside user story phases.
- Every task includes a concrete repository path.

## Phase 1: Setup

**Purpose**: Confirm the existing implementation surface before coding.

- [X] T001 Review the current feature plan and API contract in specs/006-anki-sync-display/plan.md and specs/006-anki-sync-display/contracts/api.md
- [X] T002 [P] Inspect existing backend AnkiConnect integration files in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectClient.java
- [X] T003 [P] Inspect existing frontend dictionary and sync components in frontend/src/components/WordSearchModal.jsx and frontend/src/components/SyncNowButton.jsx

---

## Phase 2: Foundational

**Purpose**: Shared prerequisites that block every user story.

No shared blocking prerequisites are required. The existing Spring Boot, React, MongoDB, and Thymeleaf structure already matches the feature plan.

**Checkpoint**: User story implementation can begin.

---

## Phase 3: User Story 1 - Keep AnkiWeb updated after card changes (Priority: P1) MVP

**Goal**: After create, update, delete, and manual sync workflows succeed locally in Anki, request Anki account sync and surface account-sync failure separately from local card success.

**Independent Test**: With Anki signed in and online, create, update, delete, and manually sync; confirm each successful local Anki change requests account sync. Then force account sync failure and confirm local work remains complete while the UI shows account sync needs attention.

### Tests for User Story 1

- [X] T004 [P] [US1] Add AnkiConnect `sync` envelope success and error tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectClientTest.java
- [X] T005 [P] [US1] Add latest account-sync success/failure tracking tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiAccountSyncTrackerTest.java
- [X] T006 [P] [US1] Add service tests for account sync after public create/update/delete helpers in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectServiceTest.java
- [X] T007 [P] [US1] Extend manual sync reconciler tests for one account sync after successful drain and no false success after local failure in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectReconcilerTest.java
- [X] T008 [P] [US1] Extend status and sync-now response tests for accountSyncState/accountSyncError fields in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectControllerTest.java

### Implementation for User Story 1

- [X] T009 [US1] Add account sync state enum with NOT_REQUESTED, SYNCED, and FAILED values in backend/src/main/java/com/ankitool/ankiconnect/AnkiAccountSyncState.java
- [X] T010 [US1] Add `sync(AnkiConnectSettings settings)` to send action `sync` with no params in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectClient.java
- [X] T011 [US1] Add account sync tracker that calls `AnkiConnectClient.sync`, stores latest state/error/time, and never mutates card sync state in backend/src/main/java/com/ankitool/ankiconnect/AnkiAccountSyncTracker.java
- [X] T012 [US1] Expand AnkiConnectStatus with accountSyncState, lastAccountSyncedAt, and accountSyncError in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectStatus.java
- [X] T013 [US1] Update public no-settings `syncUpsert(Card)` and `deleteNote(Long)` to request account sync only after successful local Anki mutation in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectService.java
- [X] T014 [US1] Update `syncNow()` status building to include tracker fields and request account sync once after successful drain in backend/src/main/java/com/ankitool/ankiconnect/AnkiConnectReconciler.java
- [X] T015 [US1] Update manual sync messaging to distinguish local pending work from account sync failure in frontend/src/components/SyncNowButton.jsx
- [X] T016 [US1] Add sync status styles for up-to-date and account-attention messages in frontend/src/index.css

**Checkpoint**: User Story 1 is independently functional and testable.

---

## Phase 4: User Story 2 - See word class in dictionary detail before choosing a definition (Priority: P2)

**Goal**: Show the selected dictionary result's word class in the detail view and fill that same word class into the card form when applying a definition.

**Independent Test**: Search for a result with a word class, open detail, confirm the word class is visible, choose a definition, and confirm the form receives the same word class. Open a result without word class and confirm no stale value remains.

### Implementation for User Story 2

- [X] T017 [US2] Render selectedResult.wordClass in the detail summary and clear stale word class when switching results in frontend/src/components/WordSearchModal.jsx
- [X] T018 [US2] Add dictionary detail word-class styling that fits the existing modal layout in frontend/src/index.css

**Checkpoint**: User Story 2 is independently functional and testable.

---

## Phase 5: User Story 3 - Review word class on the Anki card back (Priority: P2)

**Goal**: Render saved word class on the Anki card back when present and omit it cleanly when blank.

**Independent Test**: Render the back of a card with wordClass and confirm it is visible. Render a card without wordClass and confirm no empty label, undefined text, or stale value appears.

### Tests for User Story 3

- [X] T019 [US3] Add render tests for wordClass shown and omitted on the back template in backend/src/test/java/com/ankitool/controller/RenderControllerTest.java

### Implementation for User Story 3

- [X] T020 [US3] Add conditional wordClass row or badge to the vocabulary back template in backend/src/main/resources/templates/vocabulary-back.html

**Checkpoint**: User Story 3 is independently functional and testable.

---

## Phase 6: User Story 4 - Hear Anki front audio three times on load (Priority: P3)

**Goal**: Front-side prompt audio automatically plays exactly three sequential times on load, with manual replay still clean and no errors when audio is absent.

**Independent Test**: Open a front render with playable prompt audio and confirm it plays three times without overlap. Open a front render without audio and confirm no visible playback error or retry loop.

### Tests for User Story 4

- [X] T021 [US4] Add render assertions for three-play audio script and no-audio omission behavior in backend/src/test/java/com/ankitool/controller/RenderControllerTest.java

### Implementation for User Story 4

- [X] T022 [US4] Replace one-shot autoplay/replay inline behavior with a guarded three-play script in backend/src/main/resources/templates/vocabulary-front.html

**Checkpoint**: User Story 4 is independently functional and testable.

---

## Phase 7: Polish & Cross-Cutting Concerns

**Purpose**: Final verification across backend, frontend, and documented manual flows.

- [X] T023 Run the backend test suite with Maven using backend/pom.xml
- [X] T024 Run the frontend production build using frontend/package.json
- [ ] T025 Execute the manual verification scenarios from specs/006-anki-sync-display/quickstart.md

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies.
- **Foundational (Phase 2)**: No tasks; considered complete after Setup.
- **US1 (Phase 3)**: Starts after Setup. This is the MVP and should be delivered first.
- **US2 (Phase 4)**: Starts after Setup. Independent of US1 except final CSS conflict resolution in frontend/src/index.css.
- **US3 (Phase 5)**: Starts after Setup. Independent of US1 and US2.
- **US4 (Phase 6)**: Starts after Setup. Independent of US1 and US2, but shares RenderControllerTest with US3.
- **Polish (Phase 7)**: Runs after the selected user stories are complete.

### User Story Dependencies

- **US1 (P1)**: No dependency on other user stories.
- **US2 (P2)**: No dependency on US1; uses existing dictionary result `wordClass`.
- **US3 (P2)**: No dependency on US1 or US2; uses saved card `wordClass`.
- **US4 (P3)**: No dependency on US1, US2, or US3; changes front template audio behavior only.

### Within Each User Story

- Write listed tests first and confirm they fail before implementation.
- Implement model/status changes before service/reconciler/controller updates.
- Update UI after backend response shape exists.
- Validate each story independently at its checkpoint.

## Parallel Opportunities

- T002 and T003 can run in parallel during Setup.
- T004, T005, T006, T007, and T008 can run in parallel because they touch separate test files.
- US2 component work can proceed while US1 backend work is in progress, but coordinate T016 and T018 because both edit frontend/src/index.css.
- US3 and US4 template implementation can proceed separately, but coordinate T019 and T021 because both edit backend/src/test/java/com/ankitool/controller/RenderControllerTest.java.

## Parallel Example: User Story 1

```bash
Task: "Add AnkiConnect sync envelope tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectClientTest.java"
Task: "Add account-sync tracker tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiAccountSyncTrackerTest.java"
Task: "Add service sync trigger tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectServiceTest.java"
Task: "Extend reconciler tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectReconcilerTest.java"
Task: "Extend controller status tests in backend/src/test/java/com/ankitool/ankiconnect/AnkiConnectControllerTest.java"
```

## Parallel Example: User Story 2

```bash
Task: "Render selectedResult.wordClass in frontend/src/components/WordSearchModal.jsx"
Task: "Prepare matching modal styles in frontend/src/index.css after class names are agreed"
```

## Parallel Example: User Story 3 and User Story 4

```bash
Task: "Update backend/src/main/resources/templates/vocabulary-back.html for wordClass"
Task: "Update backend/src/main/resources/templates/vocabulary-front.html for three-play audio"
```

## Implementation Strategy

### MVP First

1. Complete Phase 1.
2. Treat Phase 2 as complete.
3. Complete Phase 3 for US1.
4. Stop and validate the create, update, delete, and sync-now AnkiWeb sync workflow.

### Incremental Delivery

1. Deliver US1 account sync status behavior.
2. Deliver US2 dictionary detail word-class display.
3. Deliver US3 Anki back word-class rendering.
4. Deliver US4 front audio three-play behavior.
5. Run Phase 7 verification.

### Notes

- Preserve completed local card work when account sync fails.
- Do not add a new database collection for account sync status.
- Keep React component changes simple and commented when adding non-trivial JSX blocks.
- Follow the constitution preference for Java streams/lambdas over new verbose loops.
