# Implementation Plan: Per-Aspect Audio Controls

**Branch**: `003-audio-field-controls` | **Date**: 2026-05-03 | **Spec**: [spec.md](spec.md)
**Input**: Feature specification from `specs/003-audio-field-controls/spec.md`

## Summary

Add per-aspect audio controls to the vocabulary card editor: (1) a "skip audio" checkbox
next to each audio-bearing aspect (`spelling`, `definition`, and each `example`) that opts
that aspect out of TTS generation and removes any previously stored audio on save; (2) an
inline play button next to each aspect that has stored audio so users can preview the
synthesized voice without leaving the form; (3) drop the standalone `readingAudio` field
entirely — the Anki front renderer plays the spelling clip whenever the random picker
selects the `reading` aspect.

Skip state is persisted on the vocabulary card document as three new boolean fields
(`spellingAudioSkip`, `definitionAudioSkip`, `exampleAudioSkips: List<Boolean>` parallel
to `examples`). `readingAudio` is removed from the Java model so Spring Data's
replace-style save lazily drops it from existing MongoDB documents on next user-driven
save (per the clarification on Q1, no proactive migration is run).

A new `GET /api/cards/{id}/audio/{aspect}` endpoint streams raw audio bytes so the
editor's play button can use a simple `<audio>` element with a stable URL — keeps the
JSON load endpoint free of base64 payloads.

Per Phase 0 clarifications: the Anki front's random-aspect picker is unchanged; when it
lands on an audio-null aspect (skip ON, prior TTS failure, or reading whose linked
spelling audio is null) the prompt text renders silently with no `<audio>` element. The
inline play control restarts playback from 0:00 on every re-click — never pause/resume,
never overlapping playback.

## Technical Context

**Language/Version**: Java 17 (backend), JavaScript/ES2022 (frontend) — unchanged
**Primary Dependencies**: Spring Boot 3.x, Spring Data MongoDB, `google-cloud-texttospeech`,
React 18 — all already on the classpath / `package.json` from features 001/002. No new
dependencies introduced.
**Storage**: MongoDB 7. Three new fields on the `vocabulary` discriminator document; one
field (`readingAudio`) ceases to be written. Existing documents that still carry
`readingAudio` are read tolerantly (Spring Data ignores unmapped fields) and the field is
dropped on next save (replace-style write).
**Testing**: JUnit 5 + Mockito. New tests in `CardServiceTest`, `RenderControllerTest`,
and a new `AudioFetchControllerTest`. No frontend tests (per existing project norm).
**Target Platform**: Linux/macOS localhost — single user; Anki desktop fetches render
endpoints over CORS-allowed origins (`*` and `null`).
**Project Type**: Web application — `backend/` (Spring Boot) + `frontend/` (React SPA)
**Performance Goals**: Audio preview playback in under 500 ms of click (SC-006); requires
no measurement work because audio is served from the same backend on localhost. No
material change to save latency: skipped aspects shorten the TTS fan-out, never lengthen
it.
**Constraints**: Must not break Anki webview rendering — the front template now has to
handle the case where reading is the chosen prompt and source spelling audio is null.
Must not require existing cards to be re-saved before the feature works (lazy migration).
**Scale/Scope**: Single user; tens to low hundreds of vocabulary cards. Editor only loads
one card at a time, so the new audio endpoint is called at most once per visible play
control (≤ 6 per card).

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Gate | Status |
|-----------|------|--------|
| I. Java Lambda & Stream First | Skip-flag handling in `CardService` (new generation/regeneration filters) and the audio-aspect dispatch in `AudioFetchController` MUST be expressed as Stream pipelines / `Optional` chains. The existing `IntStream.range` patterns for examples are reused; no new imperative loops. | ✅ PASS — design uses `Stream.filter` + `Map::put` lambdas plus `Optional.ofNullable(...).map(...).orElseGet(...)` for the audio-fetch endpoint. |
| II. React Simplicity & Full Comments | New `AudioPlayButton.jsx` is a plain functional component (`useState` + `useRef` only — no custom hooks). The skip checkboxes are added as plain `<input type="checkbox">` siblings to the existing form fields — no new abstraction. Every new file and every non-trivial JSX block carries a comment for React newcomers. | ✅ PASS — no HOCs, no render props, no multi-level hooks; plain CSS reused via existing `tokens.css`. |

No violations to justify.

## Project Structure

### Documentation (this feature)

```text
specs/003-audio-field-controls/
├── plan.md              # This file
├── research.md          # Phase 0 output
├── data-model.md        # Phase 1 output
├── quickstart.md        # Phase 1 output
├── contracts/
│   └── api.md           # Delta against feature 002 contract
├── checklists/
│   └── requirements.md  # From /speckit-specify
└── tasks.md             # Phase 2 output (created by /speckit-tasks)
```

### Source Code (repository root)

Diff from feature 002 layout — additions and modifications only:

```text
backend/
├── src/main/java/com/ankitool/
│   ├── model/
│   │   └── VocabularyCard.java                # add three skip fields; REMOVE readingAudio field + getter/setter
│   ├── service/
│   │   └── CardService.java                   # respect skip flags in generateAllAudio,
│   │                                          # regenerateChangedAudio, generateAllAudioForMissing;
│   │                                          # remove reading aspect from TTS map entirely
│   └── controller/
│       ├── RenderController.java              # renderFront: when reading is picked, use spellingAudio
│       └── AudioFetchController.java          # NEW — GET /api/cards/{id}/audio/{aspect}
└── src/test/java/com/ankitool/
    ├── service/CardServiceTest.java           # extend with skip-flag + reading-removal tests
    ├── controller/RenderControllerTest.java   # extend (or add) — reading→spelling fallback
    └── controller/AudioFetchControllerTest.java  # NEW

frontend/
├── src/
│   ├── components/
│   │   ├── VocabularyForm.jsx                 # add per-aspect skip checkboxes + play buttons; submit new fields
│   │   └── AudioPlayButton.jsx                # NEW — small ▶ button that plays an audio URL with restart-on-re-click
│   └── services/
│       └── api.js                             # add audioUrl(id, aspect) helper that returns the GET URL string
```

**Structure Decision**: Same web application layout as feature 002. New artifacts are
narrow: one new backend controller + one new React component. The `AudioPlayButton`
deliberately accepts a URL prop (not raw bytes) so the same component can be reused for
spelling, definition, and any example without per-aspect plumbing.

## Complexity Tracking

> No constitution violations requiring justification.
