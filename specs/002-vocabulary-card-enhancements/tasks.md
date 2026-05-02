---

description: "Task list for feature 002 - Vocabulary Card Enhancements, Tagging, Search & UI Modernization"
---

# Tasks: Vocabulary Card Enhancements, Tagging, Search & UI Modernization

**Input**: Design documents from `/specs/002-vocabulary-card-enhancements/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, quickstart.md

**Tests**: Explicit test tasks are included for the new backend services that the plan
calls out by name (TTS, Tag, Search, Migration). No frontend tests (per project norm).

**Organization**: Tasks are grouped by user story so each story can be implemented and
verified in isolation as an MVP increment.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Task can run in parallel with other [P] tasks (different files, no shared deps)
- **[Story]**: User-story label (US1, US2, US3, US4, US5)
- File paths are absolute-from-repo-root for clarity

## Path Conventions

Web app layout (from plan.md):

- Backend Java: `backend/src/main/java/com/ankitool/...`
- Backend tests: `backend/src/test/java/com/ankitool/...`
- Backend resources: `backend/src/main/resources/...`
- Frontend: `frontend/src/...`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Bring in the new build dependencies and configuration scaffolding that every
later phase relies on. No business logic yet.

- [X] T001 Add `google-cloud-texttospeech` dependency to `backend/pom.xml` (latest stable
  GA version compatible with Spring Boot 3.x). Refresh Maven so the artefact resolves.
- [X] T002 Add `gcp.tts.*` configuration block to `backend/src/main/resources/application.yml`
  with keys `enabled` (default `true`), `languageCode` (`ja-JP`), `voiceName`
  (`ja-JP-Chirp3-HD-Aoede`), and `audioEncoding` (`MP3`) — matches quickstart.md §1.
- [X] T003 [P] Create empty `frontend/src/styles/tokens.css` placeholder file (content is
  filled in during US5) so other components can `@import` it without breaking the build.

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Schema and value-object foundations every user story builds on. Touches the
abstract `Card` base class and introduces the `AudioClip` value object so subsequent stories
can extend the data model without re-touching the base.

**⚠️ CRITICAL**: All user-story phases assume Phase 2 is complete.

- [X] T004 Add inherited `tags: Set<String>` field with `@org.springframework.data.mongodb.core.index.Indexed`
  annotation to `backend/src/main/java/com/ankitool/model/Card.java`, with getter, setter,
  default empty `HashSet`, and JSON serialisation. Initialise field-level Javadoc explaining
  the multi-key index supports both `distinct("tags")` aggregation and future tag-filtered
  queries. Used by US3 + US4.
- [X] T005 [P] Create new value object `backend/src/main/java/com/ankitool/model/AudioClip.java`
  annotated with `@TypeAlias("audio")`, holding `byte[] bytes`, `String contentType`, and
  `Instant generatedAt`, plus constructor + getters. Used by US2.
- [X] T006 [P] Update `backend/src/main/java/com/ankitool/model/GeneralCard.java` only if any
  existing field-level constructor or builder needs to surface the inherited `tags` field
  (no new fields on `GeneralCard` itself). Add Javadoc noting tags come from the parent.

**Checkpoint**: Foundation ready — story phases can begin.

---

## Phase 3: User Story 1 - One Definition per Vocabulary Card with Definition Shown in List (Priority: P1) 🎯 MVP

**Goal**: Each vocabulary card holds exactly one `definition`. Existing multi-definition
cards split automatically on first boot. The list page surfaces the definition so cards
sharing a spelling are distinguishable.

**Independent Test**: From the web UI, create three vocabulary cards for the same Japanese
word (e.g., 「掛ける」) with three different single-definition meanings; verify the list
shows three rows each with the spelling AND its distinct definition. Restart the backend
once against an old DB and verify the migration log reports the split.

### Tests for User Story 1

- [X] T007 [P] [US1] Create `backend/src/test/java/com/ankitool/migration/MultiDefinitionSplitRunnerTest.java`
  with at least three cases: (a) zero multi-definition cards → no-op; (b) a single source
  card with three definitions → three new cards inserted, one deleted, all preserve
  spelling/reading/pitchAccent/examples/tags; (c) idempotent — calling `run()` twice on the
  same fixture keeps the post-state stable.

### Implementation for User Story 1

- [X] T008 [US1] Replace `definitions: List<String>` with `definition: String` (required,
  `@NotBlank`) on `backend/src/main/java/com/ankitool/model/VocabularyCard.java`. Remove the
  list field, getter, setter; add the singular field and accessors. Keep Jackson
  `@TypeAlias("vocabulary")` and existing fields untouched.
- [X] T009 [US1] Update `backend/src/main/java/com/ankitool/service/CardService.java` so the
  validation path requires non-blank `spelling` AND `definition` for vocabulary cards;
  return the `400 validation_failed` response shape declared in `contracts/api.md`.
- [X] T010 [P] [US1] Create `backend/src/main/java/com/ankitool/migration/MultiDefinitionSplitRunner.java`
  implementing `ApplicationRunner`. Use a `MongoTemplate` raw query to select cards with the
  legacy `definitions: { $size: { $gt: 1 } }` shape, then a `Stream` pipeline (per
  Constitution Principle I) to flat-map each source card into N new `VocabularyCard`
  instances (one per definition) preserving all other fields, batch-insert them, and delete
  the originals. Log start + end counts at INFO.
- [X] T011 [US1] Update `frontend/src/components/VocabularyForm.jsx` so the form has a
  single `definition` text input (replacing whatever multi-definitions UI exists). Use
  `useState` for the single string, default `""`, with full inline comments explaining state
  flow for a React-newcomer reader (Constitution II).
- [X] T012 [US1] Update `frontend/src/components/CardListItem.jsx` to display the
  `definition` string for vocabulary rows alongside `spelling`. Style as a secondary line
  beneath the headword. Keep general-card rendering unchanged.
- [X] T013 [US1] Update `frontend/src/services/api.js` so the `createCard`/`updateCard`
  payload shape sends `definition: string` (not `definitions: [string]`). Inline comment
  noting the v2 contract.

**Checkpoint**: US1 is fully usable end-to-end and can be demoed independently.

---

## Phase 4: User Story 2 - Vocabulary Front/Back Rendering with Randomized Prompt + Audio (Priority: P2)

**Goal**: Vocabulary cards render two distinct sides — front shows ONE random aspect with
audio playback; back shows the full card. Audio is generated by Chirp 3 TTS at save time,
persisted as BSON binary, and served from storage on every render.

**Independent Test**: Configure an Anki note type whose front fetches `/render/{id}/front`
and back fetches `/render/{id}/back`; review one card 10 times — verify all four prompt
types (spelling, reading, definition, an example) appear at least once and audio plays
matching content. Disable the network, create a card, verify it saves with the missing-audio
warning visible; re-enable network, click "Regenerate audio", verify the warning clears.

### Tests for User Story 2

- [X] T014 [P] [US2] Create `backend/src/test/java/com/ankitool/tts/TtsServiceTest.java`
  with the Google `TextToSpeechClient` mocked: assert (a) successful synthesis returns an
  `AudioClip` with the configured contentType and non-null bytes; (b) a thrown
  `ApiException` returns `Optional.empty()` (failure does not propagate); (c) blank input
  returns `Optional.empty()` without invoking the client; (d) the request carries the
  configured language code, voice name, and audio encoding from `application.yml`.

### Implementation for User Story 2

- [X] T015 [US2] Add the four audio fields — `spellingAudio: AudioClip?`, `readingAudio:
  AudioClip?`, `definitionAudio: AudioClip?`, `exampleAudios: List<AudioClip?>` (parallel to
  `examples`) — to `backend/src/main/java/com/ankitool/model/VocabularyCard.java` with
  getters and setters. Default `exampleAudios` to an empty `ArrayList` to avoid `null` when
  no examples exist. Spring Data MongoDB serialises `null` slots as BSON null (intended).
- [X] T016 [P] [US2] Create `backend/src/main/java/com/ankitool/tts/TtsClientConfig.java`
  exposing a Spring `@Bean TextToSpeechClient` constructed via Application Default
  Credentials. Bind `gcp.tts.*` properties via `@ConfigurationProperties("gcp.tts")` on a
  nested `TtsProperties` record. If `gcp.tts.enabled = false`, do NOT create the client bean
  (use `@ConditionalOnProperty`); the service must tolerate the absent bean.
- [X] T017 [US2] Create `backend/src/main/java/com/ankitool/tts/TtsService.java` exposing
  `Optional<AudioClip> synthesize(String text)`. Implementation: reject blank text; build a
  `SynthesisInput`, `VoiceSelectionParams` (using the configured language code + voice
  name), and `AudioConfig` (using the configured audio encoding); invoke the client; wrap
  the bytes + `Instant.now()` into an `AudioClip`. Catch all exceptions and return
  `Optional.empty()` (failures must not block save). When `gcp.tts.enabled=false` or the
  client bean is missing, always return `Optional.empty()`.
- [X] T018 [US2] Add a parallel-synthesis helper `Map<String, Optional<AudioClip>>
  synthesizeAll(Map<String, String> aspects)` to `TtsService`. Implementation MUST use
  `aspects.entrySet().stream()` plus `CompletableFuture.supplyAsync(...)` and
  `CompletableFuture.allOf(...).join()`, not an imperative `for` loop (Constitution I).
- [X] T019 [US2] Extend `backend/src/main/java/com/ankitool/service/CardService.java` so
  that `create(VocabularyCard)` calls `TtsService.synthesizeAll` for every non-empty
  audio-bearing aspect, then assigns the returned `AudioClip` (or leaves `null` on failure)
  before persisting. Failures MUST NOT throw — the save proceeds with empty audio slots.
- [X] T020 [US2] Extend `CardService.update(VocabularyCard)` with selective regeneration:
  for each named aspect (spelling / reading / definition) compare the new text against the
  stored card's text using `Objects.equals`; queue regeneration only when the text differs
  OR the text is non-empty AND the existing audio slot is `null`. For `examples`, do an
  element-wise diff: any new or modified example queues regeneration; removed examples drop
  their `exampleAudios` slot. Use Stream pipelines.
- [X] T021 [US2] Add a derived response shape: when serialising a `VocabularyCard` to JSON,
  emit an `audioStatus` object (`"present"` / `"missing"` / `"not-applicable"` per aspect,
  plus a parallel-array `examples` status list) and a `hasMissingAudio` boolean per
  `contracts/api.md`. Implement either via a Jackson `@JsonComponent` serializer or a
  dedicated `VocabularyCardResponse` DTO returned from the controller. Choose the DTO route
  to keep the entity clean.
- [X] T022 [US2] Add `POST /api/cards/{id}/regenerate-audio` to
  `backend/src/main/java/com/ankitool/controller/CardController.java`. Implementation:
  load the card, call `TtsService` for every aspect whose source text is non-empty AND
  whose audio slot is `null`, persist the updated card, return the same DTO shape as
  PUT. Return `404` if the card does not exist; surface `400` if the card is not a
  vocabulary card.
- [X] T023 [P] [US2] Create `backend/src/main/resources/templates/vocabulary-back.html` —
  full-card layout (spelling, reading, pitch accent, definition, examples). This replaces
  the old `vocabulary.html` template. No audio elements (back is for verification only).
- [X] T024 [P] [US2] Create `backend/src/main/resources/templates/vocabulary-front.html` —
  single-aspect layout. Receives a model with `prompt: String` and `audioDataUrl: String?`
  (an inline `data:audio/mpeg;base64,...` URL). Render `<div class="anki-front__prompt">`
  for the text and an `<audio autoplay>` element only when `audioDataUrl` is non-null.
- [X] T025 [US2] Update `backend/src/main/java/com/ankitool/controller/RenderController.java`:
  add `GET /render/{id}/front` and `GET /render/{id}/back` mappings; for the front,
  randomly pick one aspect from the non-empty set {spelling, reading, definition,
  one-of(examples)} via a Stream pipeline + `ThreadLocalRandom`, then base64-encode the
  matching `AudioClip.bytes` (if present) into the `audioDataUrl` model attribute. For the
  back, render `vocabulary-back.html` with the full card. Make the bare `GET /render/{id}`
  return the back side for vocabulary (safe default) and continue to render
  `general.html` for general cards. Keep the `Origin: null` CORS allowance.
- [X] T026 [P] [US2] Create `frontend/src/components/AudioWarningBadge.jsx` — a plain
  functional component returning a small icon + tooltip ("Some audio is missing — open the
  card to regenerate"). Comment every JSX block per Constitution II.
- [X] T027 [US2] Update `frontend/src/components/CardListItem.jsx` to render
  `<AudioWarningBadge>` when the card's `hasMissingAudio` flag is true. Position the badge
  next to the spelling/definition row.
- [X] T028 [US2] Update `frontend/src/components/VocabularyForm.jsx` to (a) render a
  "Regenerate audio" button when the loaded card has `hasMissingAudio === true`; (b) on
  click, call the new `regenerateAudio(id)` API helper and refresh the card view with the
  response. Comment the conditional rendering and the async flow.
- [X] T029 [US2] Add `regenerateAudio(id)` to `frontend/src/services/api.js` POSTing to
  `/api/cards/{id}/regenerate-audio` and returning the parsed JSON.

**Checkpoint**: US1 + US2 are fully demoable independently of US3-US5.

---

## Phase 5: User Story 3 - Tagging Cards with Pick-or-Create Tag Input (Priority: P3)

**Goal**: Cards of any type can carry zero or more tags. The card form provides a chip
combobox: typing filters existing tag suggestions, and an "Add 'foo'" entry creates a new
tag inline. Removing a tag detaches it without affecting other cards. Tags with no
references stop appearing in suggestions.

**Independent Test**: Create a card with two tags (one new, one selected from suggestions);
save; open another card and verify the new tag appears in the suggestion list. Delete the
only card holding a given tag and verify the tag disappears from suggestions.

### Tests for User Story 3

- [X] T030 [P] [US3] Create `backend/src/test/java/com/ankitool/service/TagServiceTest.java`
  covering: (a) `listAll()` returns the union of distinct tag names across both card types,
  sorted alphabetically; (b) tags from deleted cards no longer appear (relies on
  `MongoTemplate.findDistinct` over the live collection); (c) `normalize("  Food  ")`
  returns `"food"`; (d) duplicate normalised tags collapse on save.

### Implementation for User Story 3

- [X] T031 [US3] Create `backend/src/main/java/com/ankitool/service/TagService.java` with
  two methods: `static String normalize(String raw)` (trim + lowercase, throws on null/blank)
  and `List<String> listAll()` (uses `MongoTemplate.findDistinct(new Query(), "tags",
  Card.class, String.class)`, sorts alphabetically). Implementation MUST use Stream
  pipelines (Constitution I).
- [X] T032 [US3] Update `backend/src/main/java/com/ankitool/service/CardService.java` so
  that on every create AND update the incoming `tags` collection is normalised via
  `tags.stream().map(TagService::normalize).filter(s -> !s.isBlank()).collect(toCollection(LinkedHashSet::new))`
  before being persisted.
- [X] T033 [P] [US3] Create `backend/src/main/java/com/ankitool/controller/TagController.java`
  exposing `GET /api/tags` returning `List<String>` from `TagService.listAll()`.
- [X] T034 [US3] Create `frontend/src/components/TagInput.jsx` — a hand-rolled chip
  combobox. Props: `tags: string[]`, `onChange(newTags: string[])`. Internal state via
  `useState`: `inputValue`, `isOpen`, `suggestions`. On mount, `useEffect` calls
  `listTags()` once. Rendering: display each selected tag as a removable chip with a "✕"
  control, an `<input>` for typing, and a dropdown of filtered suggestions. When the typed
  value matches no suggestion, append an "Add '<value>'" entry at the bottom that, on
  click, normalises and pushes the new tag into the list. No third-party combobox library
  (Constitution II) — write the keyboard handling (Enter, Backspace-to-remove-last) by hand
  with comments explaining each handler.
- [X] T035 [US3] Add `listTags()` helper to `frontend/src/services/api.js` GETing
  `/api/tags` and returning the parsed array.
- [X] T036 [P] [US3] Integrate `<TagInput>` into `frontend/src/components/VocabularyForm.jsx`,
  binding it to a new `tags` state and including `tags` in the POST/PUT payload. Add the
  field above the submit button.
- [X] T037 [P] [US3] Integrate `<TagInput>` into `frontend/src/components/GeneralForm.jsx`
  with the same binding pattern.
- [X] T038 [US3] Update `frontend/src/components/CardListItem.jsx` to render each card's
  tags as small inline chip pills next to the spelling/content. Style as compact rounded
  badges.

**Checkpoint**: US1 + US2 + US3 all work together; tags are persisted, normalised, and the
combobox creates/picks correctly.

---

## Phase 6: User Story 4 - Search Cards from the List Page (Priority: P4)

**Goal**: A single search box on the list page filters by case-insensitive substring across
spelling/reading/definition (vocabulary), content (general), AND tag names (both). The
type filter combines as logical AND.

**Independent Test**: Seed ≥ 15 mixed cards. From the list page, type a substring of one
vocab card's reading and verify only matching cards appear. Clear, type a substring of a
general card's content. Combine with the type filter and verify intersection. Type a tag
name substring and verify all tagged cards match.

### Tests for User Story 4

- [X] T039 [P] [US4] Create `backend/src/test/java/com/ankitool/service/SearchServiceTest.java`
  covering: (a) blank/whitespace-only query returns the full input list unchanged; (b)
  vocabulary card matches when the keyword is a substring of `spelling`, `reading`,
  `definition`, OR any of its `tags`; (c) general card matches via `content` OR `tags`;
  (d) `pitchAccent` is NOT searched; (e) match is case-insensitive on both sides; (f)
  results combine with type-filter intersection.

### Implementation for User Story 4

- [X] T040 [US4] Create `backend/src/main/java/com/ankitool/service/SearchService.java`
  exposing `List<Card> filter(List<Card> cards, String query)`. Implementation: lowercase
  the trimmed query; if blank, return the input list as-is; otherwise stream the input,
  filter by polymorphic predicate (`instanceof VocabularyCard` checks spelling, reading,
  definition, tags; `instanceof GeneralCard` checks content, tags), collect to a list. Use
  Stream pipelines exclusively (Constitution I).
- [X] T041 [US4] Extend `GET /api/cards` in
  `backend/src/main/java/com/ankitool/controller/CardController.java` to accept an optional
  `search` query parameter. After the existing type-filter step, pipe the result through
  `SearchService.filter` before returning. Treat `search=` (whitespace) as absent.
- [X] T042 [US4] Update `frontend/src/services/api.js` `listCards(type, search)` to append
  the `search` query parameter when non-empty.
- [X] T043 [US4] Create `frontend/src/components/SearchBox.jsx` — a debounced text input
  (`useState` for the raw input, `useEffect` with `setTimeout` of 200 ms to push debounced
  value upward via the `onChange` prop). Comment the cleanup function and the dependency
  array.
- [X] T044 [US4] Update `frontend/src/pages/CardListPage.jsx` to render `<SearchBox>`
  above the list, hold a `searchTerm` state, and pass it into the existing `listCards()`
  fetch. Keep the type-filter dropdown working in tandem.
- [X] T045 [US4] Add an empty-state message in
  `frontend/src/pages/CardListPage.jsx` rendered when the fetched list is empty, to satisfy
  FR-022 ("no cards match").

**Checkpoint**: US1 + US2 + US3 + US4 all work; search composes with type filter and
matches tags.

---

## Phase 7: User Story 5 - Modern, Mobile-Friendly UI (Priority: P5)

**Goal**: Replace today's default-browser look with a consistent design-token-driven style.
Every page works at 320–1920 px viewports, no horizontal scroll, and touch targets are
≥ 44 × 44 px on ≤ 480 px viewports.

**Independent Test**: Open the app at 1440 px and at 375 px (Chrome DevTools or a real
phone). Walk through list page, type filter, search box, create card, edit card, tag
input, delete confirmation. Confirm consistent typography and spacing, no horizontal
scroll, all controls reachable with one thumb on mobile.

### Implementation for User Story 5

- [X] T046 [US5] Populate `frontend/src/styles/tokens.css` with CSS custom properties for:
  typography scale (`--font-size-sm/base/lg/xl`, `--font-family-base`), spacing scale
  (`--space-1` … `--space-8` in a 4 px rhythm), colour palette (background, surface,
  primary, danger, text-primary, text-muted, border), border radius (`--radius-sm/md/lg`),
  shadows (`--shadow-sm/md`), and breakpoints documented as comments
  (`/* @media (min-width: 768px) */`). Comment the rationale for the 4 px rhythm.
- [X] T047 [US5] Update `frontend/src/index.css` to import `./styles/tokens.css`, define
  the base body styles using the tokens, normalise box-sizing, and add a mobile-first
  `@media (min-width: 768px)` block where layouts widen. Keep selectors low-specificity.
- [X] T048 [P] [US5] Restyle `frontend/src/pages/CardListPage.jsx` (and its colocated CSS
  if any) — list as a grid that becomes single-column under 768 px, list items as cards
  with `--shadow-sm` and `--radius-md`, search/filter row stacks vertically on mobile.
- [X] T049 [P] [US5] Restyle `frontend/src/pages/CardFormPage.jsx` and the form components
  (`VocabularyForm.jsx`, `GeneralForm.jsx`, `TagInput.jsx`) — labelled inputs with at
  least 44 px tap targets, full-width on mobile, max-width container on desktop, primary
  action button uses token colours.
- [X] T050 [P] [US5] Restyle `frontend/src/components/CardListItem.jsx` chip pills + audio
  warning badge so they scale legibly at mobile widths and remain tappable (the chip
  remove "✕" must be ≥ 44 × 44 px on ≤ 480 px viewports).
- [X] T051 [US5] Audit each page in DevTools at 320 px, 375 px, 768 px, 1440 px viewports;
  fix any horizontal-scroll occurrence and verify hover-only affordances have
  press/focus equivalents (FR-027). Document the audit results in a short comment block
  at the bottom of `frontend/src/index.css`.

**Checkpoint**: All five user stories functional and visually polished.

---

## Phase 8: Polish & Cross-Cutting Concerns

**Purpose**: Wire-through verification and small follow-ups that span stories.

- [X] T052 Extend `backend/src/test/java/com/ankitool/service/CardServiceTest.java` with
  the new behaviours: tag normalisation on create + update, selective audio regeneration
  on update, audio failure tolerance (verifies card still saves when `TtsService` returns
  empty Optionals).
- [ ] T053 [P] Update `backend/src/main/java/com/ankitool/exception/GlobalExceptionHandler.java`
  (or equivalent `@RestControllerAdvice`) to translate the new validation failures
  (missing `definition`, missing `spelling`) into the documented `400 validation_failed`
  JSON shape from `contracts/api.md`.
- [ ] T054 Run the end-to-end verification flow described in
  `specs/002-vocabulary-card-enhancements/quickstart.md` §4 (single-definition flow, tag
  autocomplete, search, front/back rendering in Anki, failure path, mobile). Capture any
  deviations as follow-up TODOs in the same file.
- [X] T055 [P] Remove the obsolete `backend/src/main/resources/templates/vocabulary.html`
  file (replaced by `vocabulary-front.html` + `vocabulary-back.html`) and confirm no
  remaining `@GetMapping` or template lookup references it.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: No dependencies — can start immediately.
- **Foundational (Phase 2)**: Requires Phase 1. BLOCKS all user stories.
- **User Stories (Phase 3+)**: All depend on Foundational (Phase 2) being complete.
  - US1 (P1) → MVP — recommended first.
  - US2 (P2), US3 (P3), US4 (P4) can proceed in any order after US1 lands.
  - US5 (P5) is recommended LAST so styling work is not redone over churn from US1-US4.
- **Polish (Phase 8)**: Depends on all targeted user stories being complete.

### User Story Dependencies

- **US1 (P1)**: Requires only Phase 2 — independently testable.
- **US2 (P2)**: Requires Phase 2 + US1's `definition: String` field for the front render
  to know which text to read. Can proceed after T008 + T010 land (does not need full US1
  frontend).
- **US3 (P3)**: Requires Phase 2 (for the inherited `tags` field) — independent of US1/US2.
- **US4 (P4)**: Requires Phase 2 + US3's `tags` field if you want the FR-018/019 tag-search
  behaviour (which we do). The search-by-content paths work without US3.
- **US5 (P5)**: Independent; restyles whatever components exist.

### Within Each User Story

- Tests (where included — US1, US2, US3, US4) MUST be written and FAIL before
  implementation tasks in the same story start.
- Models before services before controllers before frontend integration.
- Story complete before moving to the next priority.

### Parallel Opportunities

- **Phase 1**: T003 [P] runs alongside T001/T002.
- **Phase 2**: T005 [P] + T006 [P] in parallel after T004 lands.
- **Within US2**: T016 [P] (config) and T023/T024 [P] (templates) and T026 [P] (UI badge)
  proceed in parallel with the service work.
- **Within US3**: T030 [P] (tests), T033 [P] (controller), T036 [P] + T037 [P] (form
  integrations) parallelisable.
- **Within US4**: T039 [P] (tests) parallelisable.
- **Within US5**: T048 [P] + T049 [P] + T050 [P] (page restyles) parallelisable.
- **Polish**: T053 [P] and T055 [P] parallelisable with T054.
- **Across stories**: With multiple developers, US3 + US4 + US5 can proceed in parallel
  once Phase 2 lands (US3 unblocks the `tags` field used by US4's search path).

---

## Parallel Example: User Story 2

```bash
# After T015 (model fields) lands, launch these in parallel:
Task: "Create TtsClientConfig in backend/src/main/java/com/ankitool/tts/TtsClientConfig.java"
Task: "Create vocabulary-back.html in backend/src/main/resources/templates/"
Task: "Create vocabulary-front.html in backend/src/main/resources/templates/"
Task: "Create AudioWarningBadge.jsx in frontend/src/components/"
```

## Parallel Example: User Story 3

```bash
# After T031 (TagService) lands, launch these in parallel:
Task: "Create TagController in backend/src/main/java/com/ankitool/controller/TagController.java"
Task: "Integrate TagInput into VocabularyForm.jsx"
Task: "Integrate TagInput into GeneralForm.jsx"
```

---

## Implementation Strategy

### MVP First (User Story 1 only)

1. Phase 1: Setup
2. Phase 2: Foundational
3. Phase 3: User Story 1 (vocabulary single-definition + list display + migration)
4. **STOP and VALIDATE**: All 3 acceptance scenarios for US1 pass.
5. Demo / dogfood for a day. The biggest user-visible change is already shipped.

### Incremental Delivery

1. Setup + Foundational → foundation ready.
2. + US1 → ship MVP (single definition).
3. + US2 → ship front/back + audio (the headline study-experience win).
4. + US3 → ship tagging.
5. + US4 → ship search.
6. + US5 → ship modern UI polish.
7. Polish → tighten loose ends.

Each increment leaves the app fully functional.

### Parallel Team Strategy

With ≥ 2 developers after Phase 2:

- Dev A: US1 → US2 (vertical of vocabulary changes)
- Dev B: US3 → US4 (vertical of organisation/discovery)
- Dev C (or merged later): US5 (UI overhaul)

Stories integrate via the shared Phase 2 schema and the JSON contract in
`contracts/api.md`.

---

## Notes

- [P] tasks touch different files and have no in-progress dependencies.
- [Story] labels enable story-level traceability and selective implementation.
- Tests for backend services are required by the plan; frontend tests are out of scope
  per project norm.
- Commit after each task or logical group; the `after_implement` git hook is optional.
- Re-check Constitution gates after each phase: every Java collection transform must use
  Stream / `CompletableFuture`; every React component must be a plain function with
  per-block comments and no HOCs / render props / multi-level custom hooks.
- Stop at any checkpoint to validate a story independently before continuing.
