# Phase 0 Research: Per-Aspect Audio Controls

**Feature**: 003-audio-field-controls
**Date**: 2026-05-03

The Technical Context contained no `NEEDS CLARIFICATION` markers (the two material
ambiguities were resolved interactively in `/speckit-clarify` and recorded in spec.md
§ Clarifications). This phase records the design decisions for the load-bearing pieces.

---

## Decision 1: Where to store the skip flags

**Decision**: Add three new fields to `VocabularyCard` directly:

```java
private boolean spellingAudioSkip;        // default false
private boolean definitionAudioSkip;      // default false
private List<Boolean> exampleAudioSkips;  // default empty; parallel to examples
```

**Rationale**:

- Skip state is a property of the card, not of the user (per spec assumption "Persistence
  is per-card, not per-user"). Co-locating with the card document avoids a join.
- `boolean` (primitive) defaults to `false`, matching the spec default (`unchecked`).
  Existing MongoDB documents lacking the field decode to `false` automatically.
- `exampleAudioSkips` is a `List<Boolean>` parallel to `examples` so the existing
  `IntStream.range(0, examples.size())` patterns in `CardService` extend naturally.

**Alternatives considered**:

- **Boolean object on each example via a wrapping `Example` value type**: cleaner
  conceptually, but would require a model migration of every existing `examples`
  document and breaks the Stream-friendly parallel-list shape used today. Rejected.
- **A single `Map<String, Boolean> audioSkips` keyed by aspect name**: more flexible but
  forces every aspect to be looked up by string, hurting type safety and making
  example-positional handling awkward. Rejected.
- **Separate collection (`audio_settings`) with a foreign key to the card**: adds an
  extra round-trip per card load and a join concern; out of proportion for two booleans
  and a small list. Rejected.

---

## Decision 2: How to remove `readingAudio` (US3 / FR-012, FR-015)

**Decision**: Delete the field, getter, and setter from `VocabularyCard.java`. Spring
Data MongoDB's `MongoRepository.save()` performs a replace-style write, so any document
re-saved after this change will be written without the `readingAudio` key (lazy
migration, per spec assumption). Documents never re-saved keep the field, which is
read-tolerantly ignored by Spring Data because the field no longer exists in the model.

**Rationale**:

- Matches the spec's explicit "lazy migration" assumption. No background job, no
  startup scan, no risk of orphaning bytes for users mid-edit.
- Reading the database does not trip on the orphaned key — Spring Data ignores
  unmapped fields by default.
- The Anki front render handles the reading-prompt case by sourcing audio from
  `vc.getSpellingAudio()` directly (Decision 5), so user-visible behavior is identical
  whether or not legacy `readingAudio` is still in storage.

**Alternatives considered**:

- **Keep the field and `null` it on every save** — explicit but pollutes the model with
  a deprecated property. Rejected.
- **Run a one-time `ApplicationRunner` migration that strips `readingAudio` from every
  vocabulary document on startup** — definitive but does work the user did not request,
  and the app already serves cards correctly without it. Rejected.

---

## Decision 3: Skip-flag semantics inside `CardService`

**Decision**: Treat the skip flag as the highest-priority signal in all three audio
flows:

| Flow | Skip ON behaviour | Skip OFF behaviour |
|------|-------------------|--------------------|
| `create` (`generateAllAudio`) | Aspect omitted from TTS map; final audio = `null`. | Existing: aspect added if source text non-empty. |
| `update` (`regenerateChangedAudio`) | Aspect omitted from regen map; final audio = `null` (deletes any prior audio on save — satisfies FR-005). | Existing: regen if text changed OR audio missing. |
| `regenerate-audio` (`generateAllAudioForMissing`) | Aspect skipped — never queued. | Existing: queued only if source non-empty AND audio null. |

**Rationale**: A single "did the user opt out?" check before the existing `needsRegen`
predicate keeps the change surface small. The OFF→ON deletion is a natural side effect
because the audio field is (re)assigned from the regen result map; when skip is ON we
skip the map entry and assign `null`.

**Alternatives considered**:

- **Tri-state enum (`ON | OFF | DELETE_PENDING`)** to model the OFF→ON transition
  explicitly. Overkill for a boolean — the transition can be inferred by comparing
  `incoming.skip` against `existing.skip`. Rejected.

---

## Decision 4: How the editor preview gets the audio bytes

**Decision**: Add `GET /api/cards/{id}/audio/{aspect}` returning raw audio bytes with the
stored `Content-Type`. Aspect path is one of:

- `spelling`
- `definition`
- `example/{index}` (zero-based; `example/0`, `example/1`, …)

The frontend `AudioPlayButton` is given the URL string (built via a tiny
`audioUrl(id, aspect)` helper in `api.js`) and uses an internal HTML5 `Audio` instance
to play it. The `<audio>` element's `src` is the URL; `.currentTime = 0; .play()` on
re-click satisfies the restart-on-re-click clarification.

**Rationale**:

- Keeps the JSON load endpoint free of base64-padded audio (audio for a 4-aspect card
  could double the JSON payload size).
- Browser caching + `Content-Type` are handled natively.
- A separate URL per aspect makes the React side trivially reusable.
- The endpoint returns 404 if the aspect has no audio (skip ON or null clip), letting
  the frontend hide the play button by checking `audioStatus` from the JSON response —
  no extra preflight call needed.

**Alternatives considered**:

- **Base64-embed audio in the card JSON load response** — simpler RPC but inflates
  payloads, and the UI rarely needs *all* audio at once (the user clicks one aspect at a
  time). Rejected.
- **Reuse the Anki render endpoint's data-URL technique** — couples the editor to
  template rendering and would force the editor to scrape HTML. Rejected.

---

## Decision 5: Anki front rendering for the `reading` prompt

**Decision**: In `RenderController.renderFront`, when the random picker selects the
`reading` candidate, the audio bound to the candidate is `vc.getSpellingAudio()`
(not `vc.getReadingAudio()`, which no longer exists). The existing fallback that omits
the `<audio>` element when audio is `null` covers the silent-prompt case
(per spec Q1 clarification).

**Rationale**:

- Lines up with spec FR-014: reading prompt uses spelling audio when present, silent
  otherwise.
- Localised change — only the `reading` candidate's tuple needs to point to a different
  AudioClip reference. Picker selection logic is unchanged.

**Alternatives considered**:

- **Compute a derived `readingAudio` field on the model that aliases `spellingAudio`** —
  hides the relationship and makes serialisation behaviour subtle. Rejected.

---

## Decision 6: Restart-on-re-click implementation in React

**Decision**: `AudioPlayButton` stores an `Audio` instance in a `useRef` (lazy-initialised
on first click to avoid creating a network connection until needed). Click handler:

```jsx
function handleClick() {
  if (!audioRef.current) audioRef.current = new Audio(props.url)
  audioRef.current.currentTime = 0  // rewind
  audioRef.current.play()           // play (or restart)
}
```

**Rationale**:

- `Audio.play()` returns a Promise; when called while a previous play is still
  running the browser merely restarts from `currentTime` — combined with the explicit
  `currentTime = 0` this is exactly the restart-on-re-click behaviour from the
  Q2 clarification.
- `useRef` (not `useState`) avoids re-renders on each click. Constitution II
  compliant — the only React hooks used are `useRef`.

**Alternatives considered**:

- **`<audio controls>` inline element** — gives users transport controls but is
  visually noisy and changes the tap target layout. Rejected.
- **Pause-then-restart** — adds an unnecessary microtask and extra promise rejection
  edge case for no user-visible benefit. Rejected.

---

## Decision 7: `audioStatus` calculation under skip flags

**Decision**: A skipped aspect's `audioStatus` is reported as `"not-applicable"` (same
status used today when the source text is empty). `hasMissingAudio` is the OR over
non-skipped, non-empty aspects only. `reading` is permanently `"not-applicable"`.

**Rationale**:

- Satisfies FR-006 (no missing-audio warning for skipped aspects).
- Reuses the existing `"not-applicable"` semantic — frontend/list-view code already
  ignores it. No new status enum needed.

**Alternatives considered**:

- **Add a new `"skipped"` status value** — more descriptive but forces every consumer to
  handle a fourth case for no behavioural difference. Rejected.

---

## Open items deferred to implementation

None. All material design questions are resolved by the seven decisions above.
