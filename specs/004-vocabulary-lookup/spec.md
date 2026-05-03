# Feature Specification: Vocabulary Lookup & Auto-Fill

**Feature Branch**: `004-vocabulary-lookup`
**Created**: 2026-05-03
**Status**: Draft
**Input**: User description: "
添加单词卡片时手动录入太麻烦，在创建卡片画面添加一个检索按钮，点击之后弹出一个检索框，
类似搜索引擎，输入文字后实时调用api获取相关结果并表示在检索框下面。点击搜索结果中的某一行后，
调用获取单词详细信息的api，并将响应内容中的单词详细信息(包含拼写，发音，音调，释义，例句)
表示在画面上。可以选择其中某个释义，选择后将单词的拼写，发音，音调，选中的释义，
选中释义所属的例句填充到单词编辑画面。
"

## Clarifications

### Session 2026-05-03

- Q: Which dictionary/API will back the lookup (FR-017)? → A: **Moji Dictionary API**
  (`https://api.mojidict.com`). Two endpoints are used:
  - **Search**: `GET /app/mojidict/api/v1/search/all?text=<q>&types=102&types=106&types=103&types=671&highlight=true`.
    Only `word.list[]` is consumed; each item has `targetId` (used for the detail call),
    `targetType` (102 = word), `title` (display string in the result row), and `excerpt`
    (short definition snippet). The other top-level nodes (`grammar`, `example`,
    `examQuestion`) are ignored.
  - **Detail**: `GET /app/mojidict/api/v1/word/detailInfo?wordId=<id>`. Used fields:
    - `word.spell` → spelling
    - `word.pron` → reading (kana)
    - `word.accent` → pitch accent (string like "⓪③")
    - `subdetails[]` → definitions; only items where `lang == "ja"` are kept. Each
      such item carries `_id` (a.k.a. `relaId`), the definition's `title` (definition
      text in Japanese), and `wordId`. Items with other `lang` values (e.g. "zh-CN")
      are translations and are ignored.
    - `examples[]` → example sentences. Each carries `subdetailsId` (joins to
      `subdetails._id` / `relaId` to identify which definition the example belongs to),
      `title` (example text), and `lang`. Only `lang == "ja"` examples are used;
      non-`ja` examples are translations and are ignored.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Search a word and auto-fill the card form (Priority: P1) 🎯 MVP

As a learner creating a Japanese vocabulary card, I want to search for the word in an
external dictionary directly from the create-card screen, pick the matching entry, then
pick one of its definitions, and have the form fields (spelling, reading, pitch accent,
definition, example sentences) populate automatically — so I don't have to copy each
field by hand from a separate dictionary tab.

**Why this priority**: The whole feature exists to remove manual data entry. Without
this end-to-end path, the feature delivers no value. Every other story is a refinement
on top of this flow.

**Independent Test**: From the create-card screen, click the "検索" (search) button,
type a Japanese word (e.g. "食べる"), select the correct entry from the live results,
view its full details (spelling, reading, pitch accent, all definitions with their
example sentences), pick one definition, and confirm that the modal closes and the form
is populated with: spelling, reading, pitch accent, the selected definition, and the
example sentences attached to that specific definition. Submitting the form must
succeed using only the auto-filled data (no manual edits required for a "happy path"
entry).

**Acceptance Scenarios**:

1. **Given** the create-card screen with empty form fields, **When** the user clicks
   the search button, **Then** a search modal opens with an input box focused and ready
   for typing.
2. **Given** the search modal is open, **When** the user types a query (e.g. "食べる")
   and waits briefly, **Then** the modal shows a list of matching dictionary entries
   below the input — without the user having to press Enter or click a "Search" button.
3. **Given** a list of search results is visible, **When** the user clicks one row,
   **Then** the modal switches to a detail view showing that entry's full data:
   spelling, reading, pitch accent, every definition, and the example sentences grouped
   under their parent definition.
4. **Given** the detail view is showing a single-definition word, **When** the user
   selects (clicks/confirms) the only definition, **Then** the modal closes and the
   form fields on the create-card screen are populated as follows:
   - spelling ← entry's spelling
   - reading ← entry's reading
   - pitch accent ← entry's pitch accent
   - definition ← the selected definition's text
   - examples ← the example sentences attached to the selected definition (and only
     those — examples from other definitions are not included)
5. **Given** the detail view is showing a word with multiple definitions, **When** the
   user picks one specific definition, **Then** the form is populated as in scenario 4:
   only the selected definition's text and only its own examples are carried over;
   examples that belong to other definitions are not added.
6. **Given** the form has been auto-filled from a search, **When** the user reviews the
   fields and clicks Save, **Then** the card is created with the populated content using
   the same code path as a manually entered card (no special handling required).

---

### User Story 2 - Robust search UX under real-world conditions (Priority: P2)

As a learner using the search modal, I want the search experience to behave well in
edge conditions — empty input, no matches, slow network, dictionary API failure, very
fast typing — so that I can still complete the task without confusion.

**Why this priority**: US1 covers the happy path. This story protects the user from
edge cases that, while not blocking, would make the feature feel unreliable. It is
incremental on top of US1; the modal still works without these refinements (it would
just feel rough).

**Independent Test**: From the search modal, exercise each edge case in turn and
confirm the documented behavior:
1. Open the modal and don't type anything → no results call is made and no list is
   shown (only the input).
2. Type rapidly (multiple characters within ~200 ms) → only one search call is made
   for the final query, not one call per keystroke.
3. Search for a string that returns zero results → an "no matches" message is shown
   below the input (not a blank space).
4. Trigger a dictionary API failure (network off, API 5xx, or timeout) → an inline
   error message is shown that explains what happened and offers a way to retry.

**Acceptance Scenarios**:

1. **Given** the search modal just opened with an empty input, **When** the user has
   not typed anything, **Then** no API call is made and no list is rendered.
2. **Given** the user is typing, **When** keystrokes arrive within a short debounce
   window, **Then** only the most recent query triggers a search request — earlier
   in-flight requests are either ignored or their responses are discarded.
3. **Given** a query that the dictionary returns zero results for, **When** the search
   completes, **Then** the modal shows a clear "no matches" message in place of the
   results list.
4. **Given** the dictionary API returns an error or times out, **When** the search
   completes, **Then** the modal shows an inline error message with a retry option;
   the previously rendered results list (if any) is not silently replaced with stale
   data.
5. **Given** a search request is in progress, **When** the user clicks a row in an
   earlier (now stale) results list, **Then** the new in-flight detail fetch supersedes
   any older one — the form is filled from the entry the user actually clicked, never
   from a race-condition winner.
6. **Given** the user has opened the detail view for one entry, **When** the user
   clicks "back" or the equivalent control, **Then** the modal returns to the previous
   results list with the user's query and result list still intact (no re-search).

---

### User Story 3 - Protect existing form data from accidental overwrite (Priority: P3)

As a learner who has already typed something into the create-card form (e.g. I started
manually but want to use the dictionary to fill the rest), I want the auto-fill to not
silently destroy what I have already entered without my awareness — so I never lose
work to a misclick.

**Why this priority**: This is a safety / quality-of-life refinement. Most users will
open the search before typing anything, so US1's "always overwrite" default is
acceptable for an MVP. This story handles the minority case but matters for trust.

**Independent Test**: Type any value into one or more form fields (spelling,
definition, or any example), then open the search modal, search, pick an entry, and
pick a definition. Confirm the system does not silently overwrite the previously typed
content without showing the user what is about to change and giving them a chance to
cancel or accept.

**Acceptance Scenarios**:

1. **Given** the create-card form has at least one non-empty field, **When** the user
   completes a definition pick in the search modal, **Then** the system warns the user
   that some fields will be overwritten before the auto-fill happens, listing which
   fields are affected.
2. **Given** the warning from scenario 1 is showing, **When** the user confirms,
   **Then** the auto-fill proceeds and the form fields are replaced as in US1.
3. **Given** the warning from scenario 1 is showing, **When** the user cancels,
   **Then** the modal returns to the detail view (or closes, depending on chosen
   pattern) and no form field on the create-card screen changes.
4. **Given** the create-card form is entirely empty, **When** the user completes a
   definition pick, **Then** no warning is shown — the form is filled directly (US1
   behavior).

---

### Edge Cases

- **Empty search input** — no API call is made; empty results area, not a noisy "0
  results" state, and not an error.
- **Very long search input** (e.g. >50 characters) — the input is still sent to the
  dictionary as-is; no client-side truncation. Most dictionaries will simply return no
  matches for a nonsense query.
- **API returns an entry with no definitions, or with definitions that have no
  examples** — the detail view still renders; missing fields appear as empty/blank
  rather than "undefined". The user can still pick a definition with zero examples;
  the resulting form has empty examples (acceptable).
- **API returns an entry with no reading or no pitch accent** — those fields are
  omitted from the auto-fill (form's existing values for those fields are left intact;
  see US3 for the "form not empty" path).
- **User closes the modal mid-search** — any in-flight request is cancelled or its
  result discarded; no fill happens.
- **Duplicate entries** in the results list — the system displays them as returned by
  the upstream dictionary (no client-side dedup); user is responsible for picking the
  correct one.
- **Selected definition's examples list has more than the form supports today** — all
  examples from the selected definition are added (the existing form already supports
  arbitrarily many examples via the dynamic examples list).
- **User picks a definition, the modal closes, the user clicks search again, picks a
  different word's definition** — the form is overwritten (subject to US3's warning if
  enabled and the form is now non-empty).

## Requirements *(mandatory)*

### Functional Requirements

#### Trigger and modal lifecycle

- **FR-001**: The create-card screen MUST display a search button (e.g. labeled "検索")
  next to the vocabulary form fields. The button MUST be visible only when the card
  type being created is VOCABULARY (not GENERAL).
- **FR-002**: Clicking the search button MUST open a modal containing the search input
  and (initially) no results list, no detail view, and no error.
- **FR-003**: The modal MUST be closable via an explicit close control (X / Cancel /
  Esc); closing the modal MUST NOT modify any field on the create-card form.

#### Search input → live results

- **FR-004**: While the search modal is open, typing in the search input MUST trigger
  a dictionary search request without requiring the user to press Enter or click any
  additional button (real-time/incremental search).
- **FR-005**: Search requests MUST be debounced so that fast typing does not produce
  one request per keystroke; the system SHOULD send at most one request per
  ~250–400 ms typing pause.
- **FR-006**: Search results MUST be rendered as a list directly under the search input
  inside the modal. Each row MUST show enough information for the user to disambiguate
  candidates (at minimum: spelling and a short snippet of one definition; reading too
  if available).
- **FR-007**: The empty-input state MUST show no list and make no API call.

#### Result selection → details

- **FR-008**: Clicking a row in the results list MUST trigger a "fetch details" call
  for that specific entry and switch the modal to a detail view.
- **FR-009**: The detail view MUST show the entry's spelling, reading, pitch accent,
  every definition, and the example sentences belonging to each definition. It MUST be
  visually clear which examples belong to which definition (the source-of-truth grouping
  needed for the per-definition fill in FR-011).
- **FR-010**: The detail view MUST provide a way to return to the results list without
  re-issuing the search query.

#### Definition pick → form fill

- **FR-011**: The detail view MUST allow the user to select exactly one definition from
  the entry. Selecting a definition MUST close the modal and populate the create-card
  form with:
  - **spelling** ← the entry's spelling
  - **reading** ← the entry's reading (omitted from the fill if not present)
  - **pitch accent** ← the entry's pitch accent (omitted from the fill if not present)
  - **definition** ← the selected definition's text
  - **examples** ← the example sentences attached to the selected definition (and only
    those — examples from other definitions MUST NOT be carried over)
- **FR-012**: After auto-fill, the user MUST be able to edit any populated field before
  saving — auto-fill is a starting point, not a lock.
- **FR-013**: Auto-fill MUST be a one-shot replacement: opening the search again and
  picking a different definition replaces the form contents (subject to FR-016).

#### Error and empty states

- **FR-014**: If a search request returns zero matches, the modal MUST show a
  user-readable "no matches" message (not an empty white space).
- **FR-015**: If a search or detail request fails (network error, timeout, upstream
  5xx), the modal MUST show an inline error message and offer a retry. The error MUST
  NOT silently corrupt the existing results list with stale data.

#### Form-data protection (US3)

- **FR-016**: If the create-card form has any non-empty field at the moment of
  definition selection, the system MUST warn the user that the auto-fill will overwrite
  those fields before applying the change. The warning MUST list which fields are
  affected and MUST allow the user to cancel.

#### Data source

- **FR-017**: The dictionary used for both search and detail lookups MUST be the
  **Moji Dictionary API** (`https://api.mojidict.com`). The system MUST consume only
  the fields listed in the Clarifications section: from search, `word.list[]` only
  (other top-level nodes ignored); from detail, `word.spell` / `word.pron` /
  `word.accent`, the `subdetails[]` items where `lang == "ja"` (used as definitions),
  and the `examples[]` items where `lang == "ja"` (joined to their parent definition
  via `examples.subdetailsId == subdetails._id`).
- **FR-017a**: The system MUST NOT request or store any user-account or auth tokens
  for the Moji API beyond what is already public (the example calls in Clarifications
  succeed without auth headers); if Moji adds rate limits or auth requirements later,
  the failure paths in FR-014/FR-015 cover the user-visible behavior.

### Key Entities *(include if feature involves data)*

- **Search Query**: The text the user typed in the search input. Sent to the upstream
  dictionary; no persistence.
- **Search Result Item**: One candidate entry in the live results list. Carries enough
  info to disambiguate (spelling, optional reading, short definition snippet) plus an
  identifier the system uses to fetch full details.
- **Word Detail**: The full payload returned by the dictionary's "details" endpoint for
  a chosen entry. Contains:
  - spelling (single canonical form)
  - reading (kana)
  - pitch accent
  - one or more **definitions**, each with:
    - the definition text
    - zero or more example sentences (each example belongs to exactly one definition)
- **Auto-Fill Selection**: The result of the user picking one specific definition from a
  Word Detail. Captures spelling, reading, pitch accent, the selected definition text,
  and the example sentences attached to that definition only. This is the payload the
  system uses to populate the create-card form.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A learner can go from "open create-card screen" to "form populated for a
  common Japanese verb (e.g. 食べる)" in **under 15 seconds**, including search modal
  open, type the query, pick the entry, pick the definition.
- **SC-002**: For a typical search query, the live results list appears in **under
  1 second** after the user stops typing (P95).
- **SC-003**: When the auto-fill happens, the form fields populated match the picked
  definition exactly: in side-by-side comparison of the dictionary entry and the
  populated form, the spelling/reading/pitch accent/definition/examples are identical
  in **100%** of completed picks (no off-by-one between definitions and examples).
- **SC-004**: The number of keystrokes a learner needs to type to create a card for a
  word that exists in the dictionary drops by **at least 70%** vs. typing every field
  by hand (measured on the same target word: query length vs. spelling+reading+
  definition+examples character count).
- **SC-005**: Auto-fill never silently destroys user-entered form content: in **100%**
  of cases where any form field is non-empty at definition-pick time, the user is
  prompted before any field is replaced.
- **SC-006**: When the dictionary API is unavailable, the user sees a clear failure
  message within **3 seconds**; the create-card form remains usable for manual entry
  (the modal failure does not block the rest of the screen).

## Assumptions

- The search and detail flows hit an external dictionary API (HTTP); there is no
  requirement to ship a bundled offline dictionary in this feature.
- The dictionary returns one entry per "headword + reading" combination, but each
  entry may carry multiple definitions and each definition may carry its own example
  sentences. This shape is what the per-definition picker depends on; if the chosen
  data source flattens definitions and examples into one global list per entry, the
  feature degrades to "all examples come along when you pick any definition" and
  loses one of US1's main benefits.
- The search input is plain text, primarily Japanese (kanji + kana). Searching by
  English meaning is not in scope for this feature; if the chosen dictionary supports
  it, it falls out for free, but the UX is designed around Japanese-input lookup.
- The create-card screen already supports the target fields (spelling, reading, pitch
  accent, single definition, dynamic example list); this feature only populates them
  and does not change the underlying card schema.
- Auto-fill for VOCABULARY card type only; GENERAL cards are out of scope (their
  schema does not have spelling/reading/pitch/definitions/examples).
- A "definition" in the dictionary maps 1-to-1 onto a `VocabularyCard` per the
  existing rule that one card holds exactly one definition (FR-001 from the original
  spec). The user picks one definition per search, creating one card per search; if
  they want a card for the second meaning of the same word, they search again or
  reopen the modal.
- The user is online while using this feature. Offline support is out of scope.

## Dependencies

- Requires a chosen dictionary API (FR-017) — both for search and for entry-detail
  lookup. The API must expose pitch accent for SC-003 to be achievable, OR pitch accent
  must be marked as "may be empty" in the auto-fill (already covered by FR-011's
  "omitted from the fill if not present").
- No changes are required to the existing audio/TTS pipeline — the auto-filled card
  goes through the existing save → TTS path unchanged.
