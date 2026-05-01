# Implementation Plan: Anki Card Management Tool

**Branch**: `master` | **Date**: 2026-05-01 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `specs/001-anki-card-manager/spec.md`

## Summary

Build a full-stack Anki card management system for Japanese learning. The backend (Spring Boot +
MongoDB) serves two roles: a REST API consumed by the React frontend for CRUD management of cards,
and an HTML rendering endpoint consumed by Anki for displaying card content. Cards are typed
(Vocabulary or General) with distinct field schemas and rendering templates. Backend service layer
is covered by unit tests using JUnit 5 + Mockito.

## Technical Context

**Language/Version**: Java 17 (backend), JavaScript/ES2022 (frontend)
**Primary Dependencies**: Spring Boot 3.x, Spring Data MongoDB, Thymeleaf (backend); React 18 (frontend)
**Storage**: MongoDB 7 running in a Docker container (`docker-compose.yml` at repo root)
**Testing**: JUnit 5 + Mockito (backend unit tests via `spring-boot-starter-test`); no frontend tests
**Target Platform**: Linux/macOS localhost — single-user personal tool
**Project Type**: Web application — `backend/` (Spring Boot) + `frontend/` (React SPA)
**Performance Goals**: Personal-scale; response time under 500ms for all operations is sufficient
**Constraints**: Anki's webview must be able to reach the backend rendering endpoint (localhost);
CORS must allow requests from the React dev server (localhost:3000)
**Scale/Scope**: Single user; tens to low hundreds of cards

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Status |
|-----------|------|--------|
| I. Java Lambda & Stream First | All collection transformations in service/controller layer MUST use Stream pipelines; no for-loops over collections | ✅ PASS — enforced in service layer design; Stream pipelines also used in test assertions |
| II. React Simplicity & Full Comments | No HOCs, no render props, no multi-level custom hooks; every component/function/JSX block MUST have a comment | ✅ PASS — component design kept to simple useState/useEffect; all components documented |

No violations to justify.

## Project Structure

### Documentation (this feature)

```text
specs/001-anki-card-manager/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/
│   └── api.md           # REST API contract
└── tasks.md             # Phase 2 output (created by /speckit-tasks)
```

### Source Code (repository root)

```text
backend/
├── src/
│   ├── main/
│   │   ├── java/com/ankitool/
│   │   │   ├── AnkitoolApplication.java
│   │   │   ├── config/
│   │   │   │   └── CorsConfig.java
│   │   │   ├── model/
│   │   │   │   ├── Card.java              # abstract base document
│   │   │   │   ├── CardType.java          # enum: VOCABULARY, GENERAL
│   │   │   │   ├── VocabularyCard.java
│   │   │   │   └── GeneralCard.java
│   │   │   ├── repository/
│   │   │   │   └── CardRepository.java
│   │   │   ├── service/
│   │   │   │   └── CardService.java       # Stream-first business logic
│   │   │   ├── exception/
│   │   │   │   ├── CardNotFoundException.java
│   │   │   │   └── GlobalExceptionHandler.java
│   │   │   └── controller/
│   │   │       ├── CardController.java    # REST CRUD /api/cards
│   │   │       └── RenderController.java  # Anki HTML /render/{id}
│   │   └── resources/
│   │       ├── application.yml
│   │       └── templates/
│   │           ├── vocabulary.html        # Thymeleaf template
│   │           └── general.html           # Thymeleaf template
│   └── test/
│       └── java/com/ankitool/
│           └── service/
│               └── CardServiceTest.java   # Unit tests for CardService
├── pom.xml
└── Dockerfile           # optional, for future containerisation

frontend/
├── src/
│   ├── App.jsx                    # root component + routing
│   ├── services/
│   │   └── api.js                 # all fetch calls to backend
│   ├── pages/
│   │   ├── CardListPage.jsx       # shows list + filter
│   │   └── CardFormPage.jsx       # create / edit form
│   └── components/
│       ├── CardList.jsx
│       ├── CardListItem.jsx
│       ├── VocabularyForm.jsx
│       └── GeneralForm.jsx
├── package.json
└── public/

docker-compose.yml                 # MongoDB only (dev)
```

**Structure Decision**: Web application layout (`backend/` + `frontend/`). MongoDB runs as a
Docker service; both backend and frontend run locally during development. Unit tests live in
`backend/src/test/` and run without a live MongoDB instance (all repository calls are mocked).

## Complexity Tracking

> No constitution violations requiring justification.
