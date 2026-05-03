# Phase 0 Research: Vocabulary Lookup & Auto-Fill

**Feature**: 004-vocabulary-lookup
**Date**: 2026-05-03

The Technical Context contained no `NEEDS CLARIFICATION` markers — the only material
ambiguity (data source) was resolved by the user in the `/speckit-plan` invocation and
recorded in `spec.md` § Clarifications. This document captures the design decisions for
the load-bearing pieces.

---

## Decision 1: Backend proxy vs. direct browser-to-Moji calls

**Decision**: Route every Moji API call through a **Spring backend proxy** at
`/api/dictionary/...`. The browser never speaks to `api.mojidict.com` directly.

**Rationale**:

- **CORS**: `api.mojidict.com` does not advertise an `Access-Control-Allow-Origin`
  header for arbitrary origins. A browser fetch from `http://localhost:5173` (Vite dev)
  or any deploy origin would be blocked. Proxying through the same-origin Spring
  backend sidesteps the issue entirely.
- **Response shape isolation**: Moji's response is verbose and uses string-keyed joins
  (`subdetailsId` ↔ `_id`). Doing the projection server-side gives the frontend a small,
  stable contract (`Definition { id, text, examples[] }`) that we can keep even if we
  swap dictionaries later.
- **Error mapping**: Upstream 4xx/5xx becomes a uniform `502 dictionary_upstream_error`
  envelope on our side, matching the existing `GlobalExceptionHandler` pattern from
  feature 002 / 003. The frontend doesn't need to know Moji's error shape.

**Alternatives considered**:

- **Direct browser-to-Moji**: rejected because of CORS (the practical blocker) and
  because every UI component would have to know Moji's nested response shape.
- **A serverless function (Cloudflare/Vercel) as the proxy**: rejected — the project
  is single-user-on-localhost, the Spring backend is already running, and adding a
  third deploy target violates "simpler always wins" (constitution § Development Norms).

---

## Decision 2: HTTP client choice on the backend

**Decision**: Use Spring 6's **`RestClient`** (the synchronous, fluent API introduced
in Spring Framework 6.1, included in Spring Boot 3.2+). One bean configured in
`RestClientConfig` with the Moji base URL and a 5-second connect / 5-second read
timeout.

**Rationale**:

- The project is already on Spring Boot 3.x; `RestClient` is the modern recommended
  client and ships out of the box.
- Synchronous fits the controller's request/response style — there is no benefit to
  reactive `WebClient` for a single in-flight call per request.
- Minimal configuration, no extra dependency.

**Alternatives considered**:

- **`RestTemplate`**: works but is in maintenance mode; `RestClient` is the explicit
  successor with the same synchronous semantics.
- **`WebClient` (reactive)**: pulls in `spring-webflux` and forces the controller to
  expose `Mono<...>`-style returns or block manually. Overkill.
- **Raw `java.net.http.HttpClient`**: would require hand-rolled JSON deserialisation
  (Jackson is already wired up via Spring); rejected.

---

## Decision 3: Projecting Moji's `subdetails` + `examples` into `Definition[]`

**Decision**: In `DictionaryService.projectDetail(MojiResponse)`, apply this Stream
pipeline:

```java
// 1. Keep only Japanese-language subdetails (per spec FR-017 / Clarifications).
List<MojiSubdetail> jaDetails = response.subdetails.stream()
    .filter(sd -> "ja".equals(sd.lang))
    .toList();

// 2. Group Japanese examples by their parent subdetailsId.
Map<String, List<String>> exByDetail = response.examples.stream()
    .filter(ex -> "ja".equals(ex.lang))
    .collect(Collectors.groupingBy(
        ex -> ex.subdetailsId,
        Collectors.mapping(ex -> ex.title, Collectors.toList())));

// 3. Build one Definition per ja-subdetail; examples come from the grouped map.
List<DefinitionDto> definitions = jaDetails.stream()
    .map(sd -> new DefinitionDto(
        sd.id,
        sd.title,
        exByDetail.getOrDefault(sd.id, List.of())))
    .toList();
```

**Rationale**:

- Stream-first per Constitution Principle I.
- The two filters (`lang == "ja"` on both sides) are exactly the rules from spec
  Clarifications § detail API. No translations leak through.
- `Collectors.groupingBy` makes the join O(n+m) and self-documenting — anyone reading
  the code sees the relationship (`subdetailsId → examples`) without tracing nested
  loops.
- Missing `subdetailsId` (orphan example) and missing examples (definition with none)
  both fall out gracefully: `getOrDefault(..., List.of())`.

**Alternatives considered**:

- **Imperative double loop**: violates Constitution Principle I and reads worse.
- **Building the join in the frontend**: forces the UI to know Moji's wire format and
  re-do the work on every render; rejected (Decision 1's separation-of-concerns).

---

## Decision 4: `subdetails._id` vs. `subdetails.relaId` as the join key

**Decision**: Use **`subdetails._id`** as the canonical Definition id. The example
`subdetailsId` joins to `subdetails._id`. `relaId` is preserved on the input parsing
side but not surfaced in the DTO.

**Rationale**:

- The example payload from the user shows `subdetails[0]._id == "59627"` and
  `examples[0].subdetailsId == "59627"`. They're the same string for the
  primary-language record. (`relaId` happens to be the same here too, but `_id` is the
  field the spec called out.)
- Keeping the DTO field name simply `id` (instead of `subdetailsId`) makes the
  frontend code self-explanatory: `definition.id`, `definition.text`, `definition.examples`.

---

## Decision 5: Frontend debounce strategy

**Decision**: Inside `WordSearchModal`, a single `useEffect([query])` hook starts a
**300 ms `setTimeout`** before firing the search. The `useEffect` cleanup cancels the
timeout if the user types again before it fires, so only the final keystroke triggers
the request.

**Rationale**:

- 300 ms is in the middle of the 250–400 ms range from spec FR-005.
- Plain `setTimeout` + `clearTimeout` is one of the simplest patterns React supports
  (Constitution Principle II — no `useDebounce` library, no custom hook). The whole
  thing fits in 6 lines and the comment explaining it is explicit.
- The same `useEffect` cleanup also handles the "user closed the modal mid-typing"
  case — the cancelled timeout never fires.

**Alternatives considered**:

- **A `useDebounce` custom hook**: rejected — adds an abstraction the React newcomer
  developer would have to reverse-engineer.
- **`lodash.debounce`**: rejected — pulls in a library for one function; counter to
  Constitution Principle II.

---

## Decision 6: Race-condition handling for in-flight searches

**Decision**: A monotonic **request id** (a `useRef` counter, incremented before each
fetch) tags every in-flight search and detail call. When a response comes back, the
component compares the response's tag to the current id; if they differ, the response
is discarded.

**Rationale**:

- Network responses can arrive out of order. Without this, a slow response for "み"
  could overwrite a fresh response for "みおく".
- A `useRef` counter is the standard React pattern for "give me a stable mutable value
  that doesn't trigger re-renders". One short comment explains the why.
- The spec (FR-015 / US2 acceptance scenario 5) explicitly calls out this race.

**Alternatives considered**:

- **`AbortController`**: also valid but the abort doesn't always fire promptly across
  browsers, and we still need the id check anyway. We add `AbortController` as a
  cleanup courtesy (so the network really does get cancelled), but the id check is the
  source of truth.
- **Locking the input while a request is in flight**: rejected — defeats the
  "real-time" feel from spec FR-004.

---

## Decision 7: Form-overwrite confirmation (US3 / FR-016)

**Decision**: The "any field non-empty" check runs **inside `WordSearchModal`** at the
moment the user clicks a definition row. If any of (`spelling`, `reading`, `pitchAccent`,
`definition`, any non-empty `examples[i]`) is non-empty in the parent form, the modal
switches to a third view mode (`confirm`) showing the list of fields that will be
replaced + Confirm / Cancel buttons. Confirm calls the apply callback; Cancel returns
to the detail view. If everything is empty, the apply callback is invoked directly
(no detour).

**Rationale**:

- Per FR-016, the warning must list which fields are affected — building the list at
  click time uses the freshest form state passed in via props.
- Keeping the confirm view inside the same modal avoids a second native `confirm()`
  popup (which would interrupt the React lifecycle and is harder to style).

**Alternatives considered**:

- **Always overwrite (no confirm)**: rejected — directly violates FR-016 / SC-005.
- **Browser `window.confirm()`**: rejected — its blocking modality is jarring and
  cannot list the affected fields nicely.

---

## Decision 8: Where the search button lives in the form

**Decision**: A small "検索" button is added inside `VocabularyForm.jsx`, rendered
right next to the Spelling input (above it or as a top-of-form action row — final
placement is cosmetic). Visible only when the form is in **create mode**
(`!initialValue.id`) for VOCABULARY type. Edit mode does not show the button — once
the card exists, the dictionary lookup is no longer the relevant entry path.

**Rationale**:

- Search → fill is a "I'm starting fresh" workflow. Reopening it in edit mode would
  open the door to clobbering an existing card's audio/skip flags, which is not what
  this feature exists to do.
- The form already owns all five target fields and their setters; the button + modal
  callback wire trivially into the existing component. No new prop drilling.

**Alternatives considered**:

- **Separate page route for "Search and create"**: rejected — duplicates the form,
  adds a route, doesn't improve the user flow.
- **Show the button in edit mode too**: rejected for the reason above; could be
  revisited as a separate feature if a user actually requests it.

---

## Decision 9: Empty-state and error handling inside the modal

**Decision**:

- Empty input (`query.trim() === ""`) → no fetch, no list, no message. The modal shows
  only the input.
- Search returned 0 results → small "no matches" line below the input.
- Search/detail fetch threw (network, timeout, upstream non-2xx) → a small inline
  error block with the message and a "Retry" button that re-fires the same request.
  Stale results from before the error are cleared (per FR-015's "no silent corruption"
  rule).

**Rationale**: Maps 1-to-1 onto FR-007 / FR-014 / FR-015. Single-flag state in the
component (`status: 'idle' | 'loading' | 'ok' | 'empty' | 'error'`) keeps the render
flat — Constitution Principle II.

---

## Out-of-scope for this feature (recorded so they aren't reopened)

- No caching of Moji responses (LRU, etc.). Single-user, real-time use; cache cost
  exceeds benefit.
- No analytics on what was searched / picked. Local app, no telemetry.
- No "create card directly from search results" shortcut that bypasses the form. The
  user must always see the form before saving — fits the existing edit-and-review
  habit.
- No English / Chinese keyword lookup. The Moji `types=102` filter is for word entries;
  cross-language search is a separate concern.
- No bulk-import (search-and-create N cards from one query). Out of scope; would be a
  future feature.
