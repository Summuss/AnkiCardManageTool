---

description: "Task list for feature 003 — Per-Aspect Audio Controls"
---

# Tasks: Per-Aspect Audio Controls

**Input**: Design documents from `/specs/003-audio-field-controls/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, quickstart.md

**Tests**: Explicit JUnit test tasks are included for the new backend behaviour
(skip-flag handling, audio fetch endpoint, render-front reading fallback). No frontend
tests (per project norm).

**Organization**: Tasks are grouped by user story so each story can be implemented and
verified in isolation as an MVP increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Task can run in parallel with other [P] tasks (different files, no shared deps)
- **[Story]**: User-story label (US1, US2, US3)
- File paths are absolute-from-repo-root for clarity

## Path Conventions

Web app layout (from plan.md):

- Backend Java: `backend/src/main/java/com/ankitool/...`
- Backend tests: `backend/src/test/java/com/ankitool/...`
- Frontend: `frontend/src/...`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Sanity check that the existing project builds before changes start. No new
dependencies, no new build steps — Phase 1 exists only as a baseline checkpoint.

- [X] T001 Verify the baseline builds and tests pass before changes: run `mvn test` in
  `backend/` (expect 26 passing tests carried over from feature 002) and `npm run build`
  in `frontend/`. Capture the green baseline so any breakage during later tasks is
  attributable to this feature.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Add the three new boolean fields to the `VocabularyCard` model. This is
required by both US1 (skip toggle behaviour) and US2 (skip-aware response shape).
Reading-audio removal is intentionally NOT in this phase — it lives in US3 so the
three stories remain independently mergeable.

**⚠️ CRITICAL**: All user-story phases assume Phase 2 is complete.

- [X] T002 Add three new fields with getters/setters to
  `backend/src/main/java/com/ankitool/model/VocabularyCard.java`:
  - `private boolean spellingAudioSkip;` (default `false`)
  - `private boolean definitionAudioSkip;` (default `false`)
  - `private List<Boolean> exampleAudioSkips = new ArrayList<>();` (default empty)
  Set the setters to be null-tolerant for `exampleAudioSkips` (assign empty list when
  the incoming value is null), matching the pattern used by `setExamples` /
  `setExampleAudios`. Add per-field Javadoc explaining the default + parallel-list
  invariant with `examples`.

**Checkpoint**: Foundation ready — US1, US2, US3 can now proceed in parallel by
different developers.

---

## Phase 3: User Story 1 — Skip audio for individual aspects (Priority: P1) 🎯 MVP

**Goal**: Per-aspect "skip audio" checkboxes for `spelling`, `definition`, and each
`example`; opt-out aspects never call TTS, get any prior audio deleted on save, and stop
triggering the missing-audio warning. Default state is OFF (audio on).

**Independent Test**: Open an existing card, check "skip audio" next to `definition`,
save. Confirm via `GET /api/cards/{id}`: `definitionAudioSkip = true`,
`audioStatus.definition = "not-applicable"`, `hasMissingAudio = false`. Click
"Regenerate audio" — verify (via mocked TTS in tests) that no TTS call is made for
definition.

- [X] T003 [US1] Add JUnit tests covering the skip-flag flows to
  `backend/src/test/java/com/ankitool/service/CardServiceTest.java`. Required cases:
  - `create_skipsTtsForAspectsWithSkipTrue` — given a new card where
    `definitionAudioSkip = true`, verify `TtsService.synthesizeAll` receives no
    `definition` key and `definitionAudio` is `null` after save.
  - `update_offToOnDeletesPreviousAudio` — existing card with `spellingAudio` non-null;
    update payload sets `spellingAudioSkip = true`. After update, verify
    `spellingAudio = null` and TTS was not called for spelling.
  - `update_onToOffQueuesRegen` — existing card with `definitionAudioSkip = true` and
    `definitionAudio = null`; update payload sets the skip back to `false`. Verify TTS
    was called for definition and the new clip is stored.
  - `regenerate_skipsAspectsWithSkipTrue` — card with `spellingAudioSkip = true` and
    other aspects' audio missing. Calling `generateAllAudioForMissing` regenerates the
    other aspects but never queues spelling.
  - `update_perExampleSkipFlagDeletesOnlyThatExample` — card with three examples, all
    with audio. Update sets `exampleAudioSkips = [false, true, false]`. Verify
    `exampleAudios[0]` and `exampleAudios[2]` are unchanged, `exampleAudios[1]` is null.
  - `update_defensivelyAlignsExampleAudioSkipsLength` — incoming `exampleAudioSkips`
    has 1 entry while `examples` has 3; service pads with `false` so all three retain
    their audio behaviour.
- [X] T004 [US1] Update `generateAllAudio` in
  `backend/src/main/java/com/ankitool/service/CardService.java` to skip aspects whose
  skip flag is `true`. Concretely: gate each `aspects.put("spelling", ...)`,
  `aspects.put("definition", ...)`, and each `aspects.put("example_" + i, ...)` on
  `!vc.isSpellingAudioSkip()`, `!vc.isDefinitionAudioSkip()`, and
  `!skipForExample(vc, i)` respectively. Ensure the named-field assignments at the
  end (`vc.setSpellingAudio(...)`, etc.) honour the skip — set to `null` when skip is
  `true` instead of writing whatever the result map returned. (Reading is left alone
  here; US3 removes the reading branch entirely.)
- [X] T005 [US1] Update `regenerateChangedAudio` in the same
  `backend/src/main/java/com/ankitool/service/CardService.java` so that:
  - Skip = ON for an aspect → final audio is `null` (do not queue TTS, do not carry
    the existing audio forward) — satisfies FR-005 (delete on toggle OFF→ON).
  - Skip = OFF and source text non-empty → existing `needsRegen` predicate decides.
  Add a small private helper `private boolean isSkipped(boolean flag)` if it improves
  readability, but stay Stream-first (no new imperative loops).
- [X] T006 [US1] Update `generateAllAudioForMissing` in the same
  `backend/src/main/java/com/ankitool/service/CardService.java` to skip aspects whose
  skip flag is `true`. The existing `IntStream.range(...).filter(...)` pipeline for
  examples gains a second predicate (`&& !skipForExample(vc, i)`); the named fields
  add an analogous `&& !vc.isXAudioSkip()` term.
- [X] T007 [US1] Add a private helper `normalizeExampleSkips(VocabularyCard)` to
  `backend/src/main/java/com/ankitool/service/CardService.java`. It pads or truncates
  `exampleAudioSkips` to match `examples.size()`, filling missing tail entries with
  `false`. Call it from `create()` and `update()` immediately after `normalizeTags()`
  so all downstream code can assume the two lists are aligned.
- [X] T008 [P] [US1] Update
  `backend/src/main/java/com/ankitool/dto/VocabularyCardResponse.java` to:
  - Serialise the three new skip fields (`spellingAudioSkip`, `definitionAudioSkip`,
    `exampleAudioSkips`) on the response DTO so the frontend can re-populate the form.
  - Override the per-aspect `audioStatus` so a skipped aspect always reports
    `"not-applicable"` (regardless of whether bytes happen to still be present).
  - Recompute `hasMissingAudio` so it never sees `"missing"` for skipped aspects.
  Keep the change Stream-friendly: extend the existing `IntStream.range(...).mapToObj`
  pipeline for `examplesStatus` with a single ternary on the skip flag.
- [X] T009 [P] [US1] Update `frontend/src/components/VocabularyForm.jsx` to:
  - Add `spellingAudioSkip`, `definitionAudioSkip`, and `exampleAudioSkips` state
    (`useState`), seeded from `initialValue.*` with sensible defaults (`false` /
    empty array padded to `examples.length`).
  - Render a "skip audio" checkbox next to each of: spelling, definition, and EACH
    example. The checkbox changes the corresponding state slot; for the example list,
    map by index and use a stable key.
  - Include the three new fields in the `onSubmit({...})` payload so the backend
    receives them.
  - Keep the React simple per Constitution II: no custom hooks, no new abstractions.
    Add comments explaining the parallel-list invariant for example skips and that
    the form is responsible for keeping `exampleAudioSkips.length` ===
    `examples.length`.
  - Ensure adding/removing/reordering examples updates BOTH the `examples` array AND
    the `exampleAudioSkips` array consistently (this also satisfies FR-007a's
    frontend half — the deletion gets through to the backend cleanly).

**Checkpoint**: US1 is independently testable end-to-end via the steps in the
"Independent Test" line above. The MVP can ship after US1 if desired.

---

## Phase 4: User Story 2 — Inline playback control (Priority: P2)

**Goal**: A small ▶ play button next to every aspect that currently has stored audio
(spelling, definition, each example). Clicking plays the stored audio; re-clicking
restarts from 0:00.

**Independent Test**: On a card whose spelling/definition/example all have audio,
confirm three play buttons render. Click one — audio plays. Click it again mid-clip —
audio restarts from the start (no overlap, no pause). Skip a definition's audio (US1)
or use a card with prior TTS failure — the play button for that aspect is hidden.

- [X] T010 [US2] Add a new test class
  `backend/src/test/java/com/ankitool/controller/AudioFetchControllerTest.java` using
  `@WebMvcTest(AudioFetchController.class)` plus `@MockBean CardService`. Required
  cases:
  - `getSpellingAudio_returnsBytesWithStoredContentType` — card has
    `spellingAudio = AudioClip(bytes, "audio/mpeg")`; GET returns 200 with
    `Content-Type: audio/mpeg` and the same bytes.
  - `getDefinitionAudio_404WhenAudioNull` — card exists, `definitionAudio = null`;
    GET returns 404 with `error: audio_not_found`.
  - `getExampleAudio_validIndex_returnsBytes` — card with two example audios; GET
    `/example/1` returns the second example's bytes.
  - `getExampleAudio_indexOutOfRange_returns404` — GET `/example/9` returns 404
    `audio_not_found`.
  - `getAudio_invalidAspect_returns400` — GET `/api/cards/{id}/audio/nonsense`
    returns 400 `validation_failed`.
  - `getAudio_unknownCard_returns404` — `CardService.get` throws
    `CardNotFoundException`; GET returns 404 `card_not_found` (handled by
    GlobalExceptionHandler — verify the existing handler still applies).
- [X] T011 [US2] Create
  `backend/src/main/java/com/ankitool/controller/AudioFetchController.java`
  implementing `GET /api/cards/{id}/audio/{aspect}` per
  `specs/003-audio-field-controls/contracts/api.md`. Use a `switch` expression on the
  parsed aspect token to return an `Optional<AudioClip>`; respond `200 OK` with the
  clip's bytes + `Content-Type` (default `audio/mpeg` if `clip.contentType` is
  null) when present, throw a custom `AudioNotFoundException` (translates to 404
  `audio_not_found` via a new `@ExceptionHandler`) when absent, throw
  `IllegalArgumentException` for malformed aspect (translates to 400
  `validation_failed` via the existing handler). For the example aspect parse the
  numeric tail with `Integer.parseInt` inside a try-catch that maps `NumberFormatException`
  to `IllegalArgumentException`. Stream-friendly: use
  `Optional.ofNullable(...).map(...).orElseThrow(...)` rather than null checks.
- [X] T012 [US2] Add a matching `AudioNotFoundException` and an `@ExceptionHandler`
  in `backend/src/main/java/com/ankitool/exception/`:
  - New file `AudioNotFoundException.java` (extends `RuntimeException`).
  - Add a new handler method to
    `backend/src/main/java/com/ankitool/exception/GlobalExceptionHandler.java`
    returning `Map.of("error", "audio_not_found", "message", ex.getMessage())` with
    `@ResponseStatus(HttpStatus.NOT_FOUND)`.
- [X] T013 [P] [US2] Add a small helper
  `audioUrl(cardId, aspect)` to `frontend/src/services/api.js` that returns the
  fully-qualified URL string (no fetch — just URL construction, e.g.
  `${BASE_URL}/${cardId}/audio/${aspect}`). Aspect is a string like `"spelling"`,
  `"definition"`, or `"example/0"`. Document its purpose with a comment block.
- [X] T014 [P] [US2] Create a new React component
  `frontend/src/components/AudioPlayButton.jsx`. Requirements:
  - Props: `url: string` (audio URL), `label: string` (used as `aria-label`).
  - State: `useRef` holding an `Audio` instance, lazily created on first click.
  - Click handler: `audioRef.current.currentTime = 0; audioRef.current.play()` —
    satisfies the restart-on-re-click clarification (Q2 in spec).
  - Render a `<button type="button" aria-label={label}>▶</button>` with minimal
    styling using existing `tokens.css` variables.
  - Keyboard accessibility: native `<button>` already handles Enter/Space (FR-011).
  - Comment every non-trivial JSX block per Constitution II.
- [X] T015 [US2] Wire `AudioPlayButton` into
  `frontend/src/components/VocabularyForm.jsx`:
  - Import `AudioPlayButton` and `audioUrl`.
  - For each aspect (`spelling`, `definition`, each example) check the `audioStatus`
    on `initialValue` (loaded card response). When status is `"present"` AND the
    corresponding skip flag is `false`, render `<AudioPlayButton url={audioUrl(id, aspect)} label={...} />`
    inline next to the input/textarea. Hide the button when status is anything else.
  - Use a stable label per aspect ("play spelling audio", "play definition audio",
    "play example 1 audio", etc.).
  - This task touches the same file as T009 — sequence T015 AFTER T009.

**Checkpoint**: US2 is independently testable; the play buttons appear only for
aspects with stored audio and respect skip flags.

---

## Phase 5: User Story 3 — Reading shares spelling audio (Priority: P3)

**Goal**: Drop the standalone `readingAudio` storage. The Anki front renders the
`reading` text using the spelling clip when it has one, silently otherwise. Lazy
migration: existing documents with `readingAudio` lose the field on next save (Spring
Data replace-write).

**Independent Test**: Create a new card with both spelling and reading. Save. Confirm
in MongoDB that the document has `spellingAudio` but no `readingAudio` field. In Anki,
when the random picker selects the reading prompt, the autoplayed audio is the
spelling clip.

- [X] T016 [US3] Add JUnit tests to
  `backend/src/test/java/com/ankitool/service/CardServiceTest.java` for the
  reading-audio removal:
  - `create_doesNotGenerateReadingAudio` — new card with reading text. After
    `create`, verify `TtsService.synthesizeAll` was called WITHOUT a `"reading"` key
    in the input map.
  - `update_doesNotGenerateReadingAudio` — existing card whose reading text changes;
    verify the same.
  - `regenerate_doesNotIncludeReading` — card with all aspects' audio missing; verify
    `generateAllAudioForMissing` does not queue reading.
- [X] T017 [US3] Add (or extend) tests in
  `backend/src/test/java/com/ankitool/controller/RenderControllerTest.java` for the
  reading→spelling audio fallback. (If the file does not exist yet, create it with
  `@WebMvcTest(RenderController.class)` + `@MockBean CardService`.) Required cases:
  - `front_readingPrompt_usesSpellingAudio` — card with `spellingAudio` non-null and
    `reading` text present. Force the random picker (e.g. by repeating the request
    until the reading prompt is chosen, OR by using a seeded `ThreadLocalRandom` if
    a hook exists, OR by asserting that the inline data URL of the chosen prompt
    matches the spelling clip when it does land on reading). Pragmatic alternative:
    set up the card so reading is the only candidate (other aspects have empty text)
    so the picker is deterministic.
  - `front_readingPrompt_silentWhenSpellingAudioNull` — card with `spellingAudio =
    null`, only `reading` filled. The rendered HTML must contain the reading text
    and NO `<audio>` element.
- [X] T018 [P] [US3] Update
  `backend/src/main/java/com/ankitool/service/CardService.java`:
  - In `generateAllAudio`: remove the `aspects.put("reading", ...)` line entirely
    and the corresponding `vc.setReadingAudio(...)` assignment.
  - In `regenerateChangedAudio`: remove the `needsRegen(... reading ...)` branch and
    the `incoming.setReadingAudio(...)` call.
  - In `generateAllAudioForMissing`: remove the reading branch.
  This task can be done in parallel with T019 and T020 (different files); within
  CardService.java the three sub-edits are already on independent statements.
- [X] T019 [P] [US3] Update
  `backend/src/main/java/com/ankitool/controller/RenderController.java`:
  In `renderFront`, change the `reading` candidate's `Object[]` so its second slot
  is `vc.getSpellingAudio()` instead of `vc.getReadingAudio()`. The existing null
  fallback (no `<audio>` element when audio is null) covers the silent-prompt case.
- [X] T020 [P] [US3] Update
  `backend/src/main/java/com/ankitool/dto/VocabularyCardResponse.java`:
  Hardcode `readingStatus = "not-applicable"` (do not call `vc.getReadingAudio()`).
  Remove the corresponding `"missing".equals(readingStatus)` term from the
  `hasMissingAudio` OR chain since reading can never be missing under the new model.
- [X] T021 [US3] Remove the `readingAudio` field, getter (`getReadingAudio`), and
  setter (`setReadingAudio`) from
  `backend/src/main/java/com/ankitool/model/VocabularyCard.java`. This task MUST run
  AFTER T018, T019, and T020 since they are the last places that reference those
  methods. After removal, recompile (`mvn -q -DskipTests compile`) to confirm no
  stale references remain.

**Checkpoint**: US3 is independently testable end-to-end; existing cards with stored
`readingAudio` fields are tolerated on read (Spring Data ignores unmapped fields) and
lazily migrated on save.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: Final verification + small cleanups. None of these add functionality but
they protect against regressions and document drift.

- [X] T022 [P] Run `grep -rn "readingAudio\|getReadingAudio\|setReadingAudio"
  backend/src/main/java/` and confirm zero matches; remove any stragglers if found.
- [X] T023 [P] Run `mvn test` in `backend/` and confirm all suites pass (the new
  tests from T003, T010, T016, T017 plus all existing tests). Aim for >= 32 passing
  tests (26 baseline + ~6 new).
- [X] T024 [P] Run `npm run build` in `frontend/` and confirm a clean build with no
  new warnings.
- [X] T025 Run the end-to-end verification flow described in
  `specs/003-audio-field-controls/quickstart.md` §3 (skip toggles, per-example
  skips, OFF→ON re-enable, inline playback, reading→spelling audio, silent fallback,
  example-deletion cleanup). Capture any deviations as follow-up TODOs in the same
  file.

---

## Dependencies

- **Sequential within phases**: T001 → T002 → (US1, US2, US3 in any order) → Polish.
- **Within US1**: T003 (tests) before T004–T009 (implementation). T004→T005→T006→T007
  are all in `CardService.java`, so they cannot run in parallel even though they are
  in the same story. T008 (`VocabularyCardResponse`) and T009 (frontend) are in
  different files and can run in parallel with T004–T007 once T002 is done.
- **Within US2**: T010 (tests) before T011 (controller). T012 (exception classes) is
  needed by T011. T013 (api.js helper) and T014 (AudioPlayButton) are in different
  files and can run in parallel with each other AND with T010–T012. T015 (form wiring)
  depends on T013, T014 AND must come AFTER T009 (same file).
- **Within US3**: T016, T017 (tests) before implementations. T018, T019, T020 are in
  three different files and can run in parallel. T021 (model field removal) MUST come
  AFTER T018, T019, T020 (otherwise compilation breaks).
- **Across stories**: With multiple developers, US1 + US2 + US3 can be implemented in
  parallel after Phase 2 lands. Note the `VocabularyForm.jsx` file is touched by both
  T009 (US1) and T015 (US2) — coordinate the merge (T015 is after T009).

---

## Parallel execution examples

**US1 fast-path (single dev)**:

```
T002 → T003 → T004 → T005 → T006 → T007 → (T008 ‖ T009) → done
```

**US2 fast-path (single dev)**:

```
T010 → T012 → T011 → (T013 ‖ T014) → T015 → done
```

**US3 fast-path (single dev)**:

```
T016 → T017 → (T018 ‖ T019 ‖ T020) → T021 → done
```

**Two-developer parallel split** (after Phase 2):

- Dev A takes US1 (T003–T009) end to end.
- Dev B takes US2 (T010–T015), but pauses at T015 until Dev A merges T009.
- Either dev later picks up US3 (T016–T021).

---

## Implementation Strategy

**MVP scope**: Phase 1 + Phase 2 + US1. After US1 ships, the user can already opt out
of audio aspect-by-aspect — the highest-value piece. Per-card storage is wired,
backend respects flags end-to-end, and the form persists state. Reading-audio cleanup
(US3) and inline previews (US2) can land in subsequent merges without touching US1's
contract.

**Incremental delivery order** (if shipped piecemeal):

1. US1 (P1) — opt-out behaviour + new fields on the wire.
2. US2 (P2) — preview UX in the editor.
3. US3 (P3) — storage cleanup + Anki front fallback.

Each increment is a self-contained merge that does not invalidate prior increments.
