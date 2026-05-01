---

description: "Task list for Anki Card Management Tool implementation"
---

# Tasks: Anki Card Management Tool

**Input**: Design documents from `specs/001-anki-card-manager/`
**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/api.md, quickstart.md

**Tests**: The spec did not request tests. Test tasks are NOT included. Add them later via a
`/speckit-tasks` re-run if desired.

**Organization**: Tasks are grouped by user story so each story can be implemented and validated
independently.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies on incomplete tasks)
- **[Story]**: Maps task to a user story (US1 = Vocabulary Cards, US2 = General Cards, US3 = Anki Rendering)
- File paths are absolute from repo root

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Create the top-level project skeleton (backend, frontend, MongoDB container).

- [x] T001 Create top-level layout: `backend/`, `frontend/`, `docker-compose.yml` at repo root
- [x] T002 Write `docker-compose.yml` at repo root with a single MongoDB 7 service exposing port 27017 and using a named volume for data persistence
- [x] T003 [P] Initialize backend Maven project at `backend/pom.xml` with Spring Boot 3.x parent and dependencies: `spring-boot-starter-web`, `spring-boot-starter-data-mongodb`, `spring-boot-starter-thymeleaf`, `spring-boot-starter-validation`, JDK 17 source/target
- [x] T004 [P] Create Spring Boot main class at `backend/src/main/java/com/ankitool/AnkitoolApplication.java` with `@SpringBootApplication`
- [x] T005 [P] Create `backend/src/main/resources/application.yml` with `spring.data.mongodb.uri=mongodb://localhost:27017/ankitool` and `server.port=8080`
- [x] T006 [P] Initialize frontend React project at `frontend/` using Vite (`npm create vite@latest frontend -- --template react`); install `react-router-dom`
- [x] T007 [P] Set Vite dev server port to 3000 in `frontend/vite.config.js`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: Shared models, repository, CORS, and frontend API/router scaffolding required by all user stories.

**⚠️ CRITICAL**: No user story work can begin until this phase is complete.

- [x] T008 Create `CardType` enum at `backend/src/main/java/com/ankitool/model/CardType.java` with values `VOCABULARY`, `GENERAL`
- [x] T009 Create abstract `Card` base class at `backend/src/main/java/com/ankitool/model/Card.java` annotated `@Document(collection = "cards")` with fields `id` (`@Id String`), `type` (`CardType`, indexed via `@Indexed`), `createdAt` (`Instant`), `updatedAt` (`Instant`); use Jackson `@JsonTypeInfo(use = NAME, include = EXISTING_PROPERTY, property = "type", visible = true)` and `@JsonSubTypes` placeholders (subtypes added in US1/US2 tasks)
- [x] T010 Create `CardRepository` interface at `backend/src/main/java/com/ankitool/repository/CardRepository.java` extending `MongoRepository<Card, String>` with `List<Card> findAllByType(CardType type)`
- [x] T011 Create global CORS config at `backend/src/main/java/com/ankitool/config/CorsConfig.java` implementing `WebMvcConfigurer.addCorsMappings`: `/api/**` → allow `http://localhost:3000`; `/render/**` → allow `http://localhost:3000` and `null` (Anki webview)
- [x] T012 [P] Create frontend API service module at `frontend/src/services/api.js` exporting helper functions `listCards(type?)`, `getCard(id)`, `createCard(payload)`, `updateCard(id, payload)`, `deleteCard(id)` — each wraps `fetch('http://localhost:8080/api/cards…')` and returns parsed JSON; include a top-of-file comment explaining the module's purpose for a React newcomer
- [x] T013 [P] Set up React Router in `frontend/src/App.jsx` with three routes: `/` → `CardListPage`, `/cards/new` → `CardFormPage`, `/cards/:id/edit` → `CardFormPage`; add header comment explaining routing strategy
- [x] T014 [P] Replace default Vite landing styles in `frontend/src/index.css` with minimal base styles (font, body padding) — no design system

**Checkpoint**: Foundation ready. User stories may now proceed.

---

## Phase 3: User Story 1 - Manage Vocabulary Cards (Priority: P1) 🎯 MVP

**Goal**: Full CRUD for vocabulary cards via the web UI, end-to-end (frontend ↔ API ↔ MongoDB).

**Independent Test**: Run `docker compose up -d`, start backend (`mvn spring-boot:run`) and
frontend (`npm run dev`). In the browser at `http://localhost:3000`, create a vocabulary card
with all fields, verify it appears in the list, edit one field, verify the change persists,
filter the list to vocabulary only, and delete the card.

### Backend — US1

- [x] T015 [US1] Create `VocabularyCard` class at `backend/src/main/java/com/ankitool/model/VocabularyCard.java` extending `Card`, annotated `@TypeAlias("vocabulary")`, with fields `spelling` (`@NotBlank String`), `reading` (`String`), `pitchAccent` (`String`), `definitions` (`List<String>`), `examples` (`List<String>`); add `@JsonSubTypes.Type(value = VocabularyCard.class, name = "VOCABULARY")` reference to the parent `Card` class
- [x] T016 [US1] Create `CardService` at `backend/src/main/java/com/ankitool/service/CardService.java` with methods `list(Optional<CardType> typeFilter)`, `get(String id)`, `create(Card card)`, `update(String id, Card incoming)`, `delete(String id)`. ALL collection transformations MUST use Stream pipelines (e.g., `.stream().filter(...).toList()`); set `createdAt`/`updatedAt` via `Instant.now()`; throw `CardNotFoundException` on missing IDs
- [x] T017 [US1] Create `CardNotFoundException` at `backend/src/main/java/com/ankitool/exception/CardNotFoundException.java` extending `RuntimeException`
- [x] T018 [US1] Create `CardController` at `backend/src/main/java/com/ankitool/controller/CardController.java` with `@RestController @RequestMapping("/api/cards")` and endpoints: `GET ""` (list, optional `?type=` query), `GET "/{id}"`, `POST ""` (`@Valid @RequestBody Card`), `PUT "/{id}"`, `DELETE "/{id}"` (returns 204); use Stream pipelines for any list mapping
- [x] T019 [US1] Create `GlobalExceptionHandler` at `backend/src/main/java/com/ankitool/exception/GlobalExceptionHandler.java` annotated `@RestControllerAdvice`: handle `CardNotFoundException` → 404 `{error: "card_not_found", message: ...}`; handle `MethodArgumentNotValidException` → 400 `{error: "validation_failed", message: ...}` (use `Stream` over field errors)

### Frontend — US1

- [x] T020 [P] [US1] Create `VocabularyForm` component at `frontend/src/components/VocabularyForm.jsx` — a controlled form with inputs for spelling (required), reading, pitchAccent, definitions (textarea, one per line), examples (textarea, one per line); accepts `initialValue` and `onSubmit` props. Add comments above each useState and the JSX explaining purpose for a React newcomer
- [x] T021 [P] [US1] Create `CardListItem` component at `frontend/src/components/CardListItem.jsx` — renders one card summary (type badge + spelling for vocabulary, content snippet for general); accepts `card` and `onClick` props; full comments throughout
- [x] T022 [P] [US1] Create `CardList` component at `frontend/src/components/CardList.jsx` — receives `cards` array prop, maps each through `CardListItem`; full comments
- [x] T023 [US1] Create `CardListPage` at `frontend/src/pages/CardListPage.jsx` — uses `useState` for cards + selected type filter, `useEffect` to call `api.listCards(filter)` on filter change, renders type filter dropdown + `<CardList>` + "New Card" button (navigates to `/cards/new`); detail click navigates to `/cards/:id/edit`; add header comment explaining the data flow step by step
- [x] T024 [US1] Create `CardFormPage` at `frontend/src/pages/CardFormPage.jsx` — uses `useParams` to detect edit mode (id present) vs create mode; on edit, fetches the card via `api.getCard(id)`; renders `<VocabularyForm>` for now (US2 will add type switching); on submit calls `api.createCard` or `api.updateCard` then navigates back to `/`; full comments throughout including a note that type selection will be added in US2
- [x] T025 [US1] Verify routing in `frontend/src/App.jsx` correctly mounts `CardListPage` and `CardFormPage`; update header comment if needed

**Checkpoint**: US1 must be fully working — vocabulary cards can be created, listed, filtered (only "Vocabulary" option for now), edited, and deleted via the web UI. The MVP is shippable here.

---

## Phase 4: User Story 2 - Manage General Cards (Priority: P2)

**Goal**: Add the second card type (`GeneralCard` with one `content` field) using the same UI infrastructure built in US1.

**Independent Test**: In the running web app, click "New Card", choose "General" as the card
type, fill in the content field, save, then verify the card appears in the list when
filtering by General. Edit the content, verify persistence. Delete it.

### Backend — US2

- [x] T026 [US2] Create `GeneralCard` class at `backend/src/main/java/com/ankitool/model/GeneralCard.java` extending `Card`, annotated `@TypeAlias("general")`, with field `content` (`@NotBlank String`)
- [x] T027 [US2] Add `@JsonSubTypes.Type(value = GeneralCard.class, name = "GENERAL")` to the parent `Card` class so Jackson can deserialize incoming POST/PUT bodies based on the `type` field

### Frontend — US2

- [x] T028 [P] [US2] Create `GeneralForm` component at `frontend/src/components/GeneralForm.jsx` — single textarea for the `content` field (required); accepts `initialValue` and `onSubmit` props; full comments
- [x] T029 [US2] Update `CardFormPage` at `frontend/src/pages/CardFormPage.jsx` to add a card type selector (only visible in create mode; disabled / hidden in edit mode since type is immutable) and dispatch to `<VocabularyForm>` or `<GeneralForm>` based on the selected/loaded type; update the header comment to explain the type-dispatch logic
- [x] T030 [US2] Update the type filter dropdown in `frontend/src/pages/CardListPage.jsx` to include "All", "Vocabulary", "General" options
- [x] T031 [US2] Update `CardListItem` at `frontend/src/components/CardListItem.jsx` to render a content snippet (first ~80 chars) for general cards in addition to the spelling for vocabulary cards

**Checkpoint**: US1 + US2 both work — vocabulary and general cards both fully manageable via the web UI.

---

## Phase 5: User Story 3 - Anki Card Rendering (Priority: P3)

**Goal**: Backend exposes `GET /render/{id}` returning HTML that Anki can fetch and display via its card template.

**Independent Test**: Pick any card ID from the web UI's detail view, then `curl http://localhost:8080/render/<id>`. The response must be a valid HTML fragment with `Content-Type: text/html` containing all of that card's field values, formatted differently per card type. A nonexistent ID returns 404 with `<p>Card not found.</p>`.

### Backend — US3

- [ ] T032 [P] [US3] Create Thymeleaf template at `backend/src/main/resources/templates/vocabulary.html` — HTML fragment showing spelling (large), reading + pitch accent (subline), definitions (ordered list), examples (ordered list); use `th:text` and `th:each` (Stream-friendly); inline CSS only
- [ ] T033 [P] [US3] Create Thymeleaf template at `backend/src/main/resources/templates/general.html` — HTML fragment rendering the `content` field, preserving line breaks (`white-space: pre-wrap` in inline CSS)
- [ ] T034 [US3] Create `RenderController` at `backend/src/main/java/com/ankitool/controller/RenderController.java` annotated `@Controller @RequestMapping("/render")` with method `GET "/{id}"` returning `String` (Thymeleaf view name): look up the card via `CardService.get(id)`, choose template name based on `card.getType()` (`"vocabulary"` or `"general"`) — express the dispatch via a `Map<CardType, String>` lookup or `switch` expression — populate the model with the card object, return the view name; produce `text/html; charset=UTF-8`
- [ ] T035 [US3] Add a `@ExceptionHandler(CardNotFoundException.class)` method on `RenderController` returning a 404 with body `<p>Card not found.</p>` and `Content-Type: text/html`
- [ ] T036 [US3] Verify CORS config from T011 covers `/render/**` for `null` origin; if not, extend `CorsConfig` accordingly

**Checkpoint**: All three user stories complete. The full system works: web app for management, server for Anki rendering.

---

## Phase 6: Polish & Cross-Cutting Concerns

- [ ] T037 [P] Create `README.md` at repo root summarising the project and pointing to `specs/001-anki-card-manager/quickstart.md`
- [ ] T038 [P] Add `.gitignore` entries for `backend/target/`, `frontend/node_modules/`, `frontend/dist/`, `*.iml`, `.idea/`, `.vscode/`
- [ ] T039 Run end-to-end verification per `specs/001-anki-card-manager/quickstart.md`: bring up MongoDB, backend, frontend; create one vocabulary card and one general card via the UI; configure an Anki note type per the quickstart; verify both cards render correctly in Anki desktop

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: no dependencies
- **Phase 2 (Foundational)**: depends on Phase 1 — BLOCKS all user stories
- **Phase 3 (US1)**: depends on Phase 2
- **Phase 4 (US2)**: depends on Phase 2 + Phase 3 backend infrastructure (`CardController`, `CardService`, exception handler) and frontend `CardFormPage`/`CardListPage`/`CardListItem` (extended in US2)
- **Phase 5 (US3)**: depends on Phase 2 (specifically `Card` model + `CardService.get`); independent of US1/US2 frontend; in practice run after US1 so a real card exists to render
- **Phase 6 (Polish)**: depends on whichever stories are in scope

### Within Each Story

- Backend tasks before frontend tasks that consume them
- Models before services; services before controllers
- Forms (`VocabularyForm`, `GeneralForm`) before pages that compose them

### Parallel Opportunities

- All `[P]` tasks within a phase touch different files and can run concurrently
- US1 frontend (`VocabularyForm`, `CardListItem`, `CardList`) and US1 backend can be developed in parallel by separate developers since they only meet at `api.js` (already in Phase 2)
- US3 backend can be developed in parallel with US2 frontend

---

## Parallel Execution Examples

### Phase 1 (Setup) parallel batch

```text
T003 - Initialize backend pom.xml
T004 - Create AnkitoolApplication.java
T005 - Create application.yml
T006 - Initialize frontend with Vite
T007 - Configure Vite port
```

### US1 frontend parallel batch (after Phase 2 done)

```text
T020 - Create VocabularyForm.jsx
T021 - Create CardListItem.jsx
T022 - Create CardList.jsx
```

### US3 templates parallel batch

```text
T032 - vocabulary.html template
T033 - general.html template
```

---

## Implementation Strategy

### MVP First (US1 only — Vocabulary CRUD)

1. Complete Phase 1 (Setup)
2. Complete Phase 2 (Foundational)
3. Complete Phase 3 (US1)
4. **STOP and VALIDATE** end-to-end: create/list/edit/delete vocabulary cards in the browser
5. Optional: ship/use this MVP for a few days to confirm the workflow before adding more types

### Incremental Delivery

1. MVP per above (US1)
2. Add US2 (General cards) → web UI now supports both types
3. Add US3 (Anki rendering) → cards are now studyable in Anki itself
4. Polish (Phase 6)

### Constitution Compliance Reminders

- **Java**: Every collection operation in `CardService`, `CardController`, `GlobalExceptionHandler`, and `RenderController` MUST use a Stream pipeline. No `for` loops over collections without justification.
- **React**: Every `.jsx` file MUST start with a comment block explaining what the component does. Every `useState`/`useEffect`/handler must have an explanatory inline comment. No HOCs, no render props, no nested Context providers.

---

## Notes

- File paths are project-relative for clarity in this list; all are under `/home/summus/Code/ankitool/`
- Polymorphic Jackson deserialization is configured incrementally: parent `Card` declares the `@JsonSubTypes` annotation in T009 with placeholders, then concrete subtypes are registered in T015 (US1) and T027 (US2)
- Anki template setup (per `quickstart.md`) is a manual user action, not a task — done once per card type after T039 verification
