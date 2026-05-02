# Research: Vocabulary Card Enhancements

**Date**: 2026-05-02
**Feature**: 002-vocabulary-card-enhancements

This document records the technical investigations done before designing the implementation.
Each section follows: Decision / Rationale / Alternatives considered.

---

## R1. Chirp 3 TTS API integration from Java

**Decision**: Use the official `com.google.cloud:google-cloud-texttospeech` Java SDK (latest
3.x). Speak Japanese with the Chirp 3 HD voice family (e.g.,
`ja-JP-Chirp3-HD-Aoede` or another HD Chirp voice exposed by Cloud Text-to-Speech). Output
format: MP3 (`AudioEncoding.MP3`). Authenticate via Google Application Default Credentials
(ADC) discovered from the environment (`GOOGLE_APPLICATION_CREDENTIALS` env var pointing at
a service-account JSON, or `gcloud auth application-default login` for personal use).

**Rationale**:
- The Cloud Text-to-Speech API exposes the Chirp 3 HD voices and is the documented Java
  entry point. Vertex AI direct integration adds extra Vertex-specific scaffolding the
  project does not need.
- The SDK manages auth, retries, and gRPC plumbing. We only need to call
  `synthesizeSpeech(input, voice, audioConfig)` and read the returned `ByteString`.
- ADC keeps secret material out of `application.yml`. The path to the credential file is
  the only thing we configure.
- MP3 is small (≈10–60 KB for one short utterance), playable by every browser via
  `<audio>`, and small enough to inline in MongoDB documents.

**Alternatives considered**:
- **REST + manual OAuth**: rejected — more code for no gain; SDK handles streams/retries.
- **Vertex AI Predict API**: rejected — extra concepts (model resource paths, project
  numbers) for the same end product.
- **OGG/Opus output**: rejected — MP3 has the broadest browser/Anki webview support.
- **Server-side Web Speech API**: not applicable in Java.

**Operational notes**:
- TTS calls are network I/O and can be 200 ms – 2 s each. To keep card save under the 5 s
  goal even when generating 4 audio aspects, fire all required TTS calls in parallel via a
  shared `Executor`-bound `CompletableFuture`. Stream the per-field `CompletableFuture`s and
  `CompletableFuture.allOf(...).join()` to collect.

---

## R2. Storing audio bytes in MongoDB

**Decision**: Store each audio clip inline in the card document as a BSON `Binary` field
(`byte[]` mapped by Spring Data MongoDB). Each vocabulary card therefore carries up to
`3 + N_examples` binary blobs. Fields are nullable; `null` means "no audio available" (either
because the source field is empty or because TTS generation failed).

**Rationale**:
- A single MP3 utterance is ≈ 10–60 KB. Even a vocabulary card with 5 examples and all four
  aspects populated is ≤ ~500 KB. MongoDB's per-document hard limit is 16 MB — three orders
  of magnitude headroom.
- Inline storage keeps the whole card atomic: one read returns everything needed to render
  the front. No GridFS bookkeeping, no second collection, no consistency window.
- Reads become slightly bigger, but the only consumer is the render endpoint, which needs
  the audio anyway. The list/search endpoints serialise to JSON and we will exclude binary
  fields from those responses (Jackson `@JsonIgnore` on the audio fields, or projection at
  query time).

**Alternatives considered**:
- **GridFS**: rejected — GridFS is optimised for files > 16 MB or where streaming is needed;
  here it adds two collections (`fs.files`, `fs.chunks`), an extra indirection per render,
  and complicates the migration. Not worth the complexity for sub-MB blobs.
- **Filesystem storage**: rejected — introduces a new state location to back up, complicates
  Docker volume layout, and breaks the "all card state is in MongoDB" invariant.
- **Separate `audios` collection** keyed by card-id: rejected — cards and their audio always
  travel together; splitting them would require joins for every render with no benefit.

**Schema choice**: A small value object `AudioClip { byte[] bytes; String contentType; Instant generatedAt; }` so consumers can serve the right `Content-Type` and we have an audit trail.

---

## R3. Migration strategy for multi-definition vocabulary cards

**Decision**: Run a one-shot `ApplicationRunner` (`MultiDefinitionSplitRunner`) on Spring
Boot startup. The runner streams over the existing `cards` collection, finds every
`VocabularyCard` whose stored `definitions` array has length > 1, and for each such card
creates one new `VocabularyCard` per definition (preserving spelling/reading/pitchAccent/
examples/tags) then deletes the original. Idempotent: re-running finds no multi-def cards
and exits as a no-op.

**Rationale**:
- Auto-on-startup is simpler operationally than a CLI flag for a single-user tool. The user
  just deploys and the data is right.
- Streaming + Stream pipelines aligns with Constitution Principle I.
- Splitting before deletion (with the original kept until all splits succeed for that card)
  avoids data loss on partial failure.
- Generated audio is NOT created by the migration. After the split each new card has empty
  audio slots; the user can press "Regenerate audio" on the card form to populate them. This
  is intentional: bulk-generating audio for hundreds of new cards at startup would burn API
  cost and slow boot.

**Alternatives considered**:
- **Manual CLI/admin endpoint**: rejected — adds an extra step the user must remember; for
  a personal tool this is unnecessary friction.
- **In-place transformation** (one card with single definition kept, others discarded):
  rejected — silently drops the user's existing data.
- **Spring Data Migrations / mongock**: rejected — external dependency overkill for one
  one-shot transformation in a personal tool.

---

## R4. Tag chip/pill combobox without a UI library

**Decision**: Build `TagInput.jsx` as a plain functional component using only `useState` and
`useEffect`. Visible structure: a horizontal flex container of `<span>` chips (each with a
remove ✕ button) followed by an `<input>` text field; below the input, a `<ul>` dropdown is
shown when the input has focus. Dropdown items are filtered (case-insensitive substring of
the typed text, excluding tags already selected). When the typed text matches no existing
tag, a final "Add 'foo'" item appears.

Keyboard handling: `↑`/`↓` move highlight, `Enter` accepts, `Backspace` on empty input
removes the last chip, `Escape` closes the dropdown.

Styling lives in `tokens.css` plus a small block in `index.css` keyed by class names like
`.tag-chip`, `.tag-input__dropdown`. No external CSS-in-JS or component library.

**Rationale**:
- Constitution Principle II prohibits HOCs/render-props and asks for React-newcomer-friendly
  code. A library like `react-select` would hide the state machine behind props and
  generics; rolling it ourselves makes every interaction visible to a reader of the file.
- The behaviour required is small (≈ 150 lines including comments) and the user's needs are
  fixed (no async tag loading, no remote search, no grouping).

**Alternatives considered**:
- **`react-select` / `Combobox` from Headless UI**: rejected — adds a dependency, hides the
  state model, and needs styling overrides anyway.
- **`<datalist>` with a plain `<input>`**: rejected — gives autocomplete but no
  multi-select, no chip rendering, no "create new" UX.

---

## R5. Substring search across cards (server-side filtering)

**Decision**: Add a `?search=<q>` query parameter to `GET /api/cards`. Implement filtering
in a new `SearchService.filter(List<Card> cards, String query)` that, for each card, checks
whether the lowercased query is a substring of any of:
- VocabularyCard: `spelling`, `reading`, `definition`, any `tag`
- GeneralCard: `content`, any `tag`

The service returns a Stream<Card> filtered via Stream pipelines; the controller composes
this with the existing type filter. No MongoDB-side text index is added — at the expected
scale (hundreds of cards) in-memory filtering after the type query is fast enough and avoids
adding migration scripts for a Mongo text index.

**Rationale**:
- Personal tool, ≤ low-hundreds of cards. A full collection scan after type filtering is
  sub-millisecond.
- Constitutional alignment: the service layer reads as a single Stream pipeline.
- Keeping search in code means the same logic powers both vocab and general cards without
  per-collection index DDL.

**Alternatives considered**:
- **MongoDB `$text` index + `$search`**: rejected at this scale — adds index management,
  doesn't naturally support substring (only stem-based), and CJK tokenisation would need
  separate language config.
- **Client-side filtering** (frontend filters the full list): rejected — the list is
  already paginated by intent, and pushing search to the server lets us reuse the endpoint
  for future Anki-side filtering if needed.

**Debounce**: The frontend `SearchBox` debounces user input by 200 ms via `setTimeout` in
`useEffect` to avoid hammering the API on every keystroke.

---

## R6. Front-side random aspect selection

**Decision**: Random aspect selection happens server-side inside `RenderController` (or a
helper `FrontRenderer` class). Build a `List<Aspect>` of every aspect that has non-empty
text on the card; pick one with `ThreadLocalRandom.current().nextInt(list.size())`. For an
example aspect, then pick one example index the same way. The chosen aspect drives template
selection / model attributes for `vocabulary-front.html`.

**Rationale**:
- Doing this server-side makes the request-response self-contained: Anki gets a complete
  HTML+audio fragment and does not need to call back. Each render call is independent and
  random per FR-009.
- Server-side selection lets the template be a single Thymeleaf file with a `th:switch`
  block over the aspect type, with each branch including the matching audio data URL.

**Alternatives considered**:
- **Client-side (in the Anki webview JS)**: rejected — Anki front templates may not run JS
  reliably across desktop vs mobile clients, and we'd need to pre-deliver all 4+ audios.
  Less efficient.
- **Persist last-shown aspect** to enforce cycling: rejected — FR-009 says independent each
  time; randomness is the spec.

---

## R7. Modern, mobile-friendly UI without a framework

**Decision**: Adopt a single `frontend/src/styles/tokens.css` exposing CSS custom properties
(design tokens) for color, spacing, typography scale, border-radius, shadow elevation, and
breakpoint helpers. `index.css` resets and applies base styles using these tokens. Each
component imports nothing extra; styling is via class names that map to rules in `index.css`
(or component-local `<style>` blocks where layout is component-specific).

Mobile: mobile-first CSS, with `@media (min-width: 768px)` upgrades for desktop layouts.
Touch targets enforced via `min-height: 2.75rem` (44 px at default 16 px root font) on
buttons / list rows / chips. Sticky search bar on the list page; bottom-sheet pattern is NOT
needed at this scope.

**Rationale**:
- Tailwind/MUI/Chakra all bring a paradigm (utility classes, theme providers, sx props)
  that someone unfamiliar with React must learn separately. Plain CSS is the lowest-floor
  option and the constitution explicitly prefers approachability.
- The styling needs are modest (≈ 5 page layouts, ~10 components). One CSS file with named
  tokens provides a consistent, scannable design system.

**Alternatives considered**:
- **Tailwind CSS**: would be faster to author once familiar but pushes utility-class noise
  into JSX and needs a build-time plugin. Rejected.
- **CSS-in-JS (styled-components, emotion)**: rejected — extra dependency + hidden runtime.
- **MUI / Chakra / Mantine**: rejected — heavy, opinionated, often pull in HOCs internally
  even if our wrapping code stays "simple."

---

## R8. Selective regeneration: detecting changed fields

**Decision**: `CardService.update(id, incoming)` loads the existing `VocabularyCard`,
compares each audio-bearing string field (`spelling`, `reading`, `definition`) against the
incoming value with `Objects.equals`, and the `examples` list element-wise. A field is
"changed" if the new text differs from the stored text OR is non-null while the stored audio
slot is null and the field is non-empty (covers fix-on-retry: if a previous save left audio
empty due to TTS failure, edit-without-text-change still triggers a regen).

Only fields flagged as "changed" are queued for TTS regeneration. Unchanged fields keep
their existing `AudioClip`.

**Rationale**:
- Minimises Chirp 3 API spend (the user pays per character).
- Edge case "field unchanged but audio missing" is naturally retried, which dovetails with
  the manual "Regenerate audio" UX.
- The diff logic is purely functional; expressed as a Stream of field-name + change-flag
  pairs.

**Alternatives considered**:
- **Diff outside the service** (in the controller or a separate "Diff" class): rejected —
  the service already loads the existing card, so it has the data to hand. Splitting adds
  files for no benefit.
- **Hash-based diff** (e.g., SHA-256 stored alongside audio): rejected — string equality
  is sufficient at this scale; hashing is overkill.

---

## R9. Manual "Regenerate audio" endpoint

**Decision**: Expose `POST /api/cards/{id}/regenerate-audio` returning the updated card.
Backend logic: load the card; for every audio-bearing field whose source text is non-empty
AND whose audio slot is null OR whose `generatedAt` is older than the field's last text
change (best-effort heuristic), call TTS again; persist; return the card. Uses the same
parallel-Stream-of-CompletableFutures plumbing as the save path.

**Rationale**:
- Single user-visible affordance for "fix missing audio" without forcing a redundant text
  edit.
- Idempotent — pressing it twice when nothing is missing is a no-op.

**Alternatives considered**:
- **Auto-retry on schedule (background job)**: rejected — adds Spring `@Scheduled` and
  complicates the deterministic "save = generate now" mental model. The user can press the
  button when they reconnect.

---

## Summary of NEEDS CLARIFICATION

None remaining. All items previously raised were resolved either by the spec's
clarification session (audio source, eager generation, failure handling, tag UX, selective
regen, tag-in-search) or by this research file (concrete tech choices for SDK, voice,
storage, migration, search, UI, etc.).
