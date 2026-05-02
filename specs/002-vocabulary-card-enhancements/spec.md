# Feature Specification: Vocabulary Card Enhancements, Tagging, Search & UI Modernization

**Feature Branch**: `002-vocabulary-card-enhancements`
**Created**: 2026-05-02
**Status**: Draft
**Input**: User description (translated from Japanese-learning context):
- Simplify vocabulary cards so that each card carries exactly one definition; if a word has
  multiple meanings, the user creates a separate card for each. The card list view must show
  the definition so cards for the same word are distinguishable.
- Vocabulary cards have a front and a back, each rendered differently. The back keeps the
  current behaviour (shows all fields). The front randomly shows one of: spelling, reading,
  definition, or examples (when there are several examples, one is picked at random) and
  plays audio for whichever value is shown.
- Cards may have one or more tags. The tag input lets the user pick from existing tags via a
  selector or type a new tag name to create one on the spot.
- Add a search box to the list page (fuzzy / partial-match):
  - Vocabulary cards match when the keyword appears in spelling or reading.
  - General cards match when the keyword appears in content.
- The frontend UI today looks too primitive — make it look modern.
- Make the frontend display well on mobile screens.

## Clarifications

### Session 2026-05-02

- Q: How is audio for the front-side prompt produced and served? → A: Generated via the Chirp 3 TTS API, persisted in the database as binary audio data; subsequent renders read the audio from the database (the TTS API is not called per render).
- Q: When is audio generated for a card? → A: Eagerly at card save time — when a card is created or its text is edited, the system generates audio for every non-empty aspect (spelling, reading, definition, and each example) before the save completes. Render is a pure database lookup.
- Q: How is Chirp 3 TTS API failure handled at card-save time? → A: The card is saved without blocking; aspects whose audio call failed are stored with no audio. The card list surfaces a visible warning on any card with missing audio so the user knows, and the card form provides a manual "Regenerate audio" action they can trigger to retry.
- Q: What UX pattern does the tag input follow? → A: A chip/pill combobox. Selected tags appear as removable chips inside the input; typing filters a dropdown of existing tag names; when the typed text matches no existing tag, an "Add 'foo'" entry appears at the bottom of the dropdown to create the new tag inline.
- Q: How is audio regeneration scoped when a card is edited? → A: Selectively. At save the system diffs each audio-bearing field against the stored value and regenerates audio only for fields whose text actually changed (plus newly added examples). Unchanged fields keep their existing audio.
- Q: Does the list-page search match tag names too? → A: Yes. A card matches the search keyword if the keyword is a substring of any of its tag names, in addition to its existing per-type fields (spelling/reading/definition for vocabulary; content for general).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - One Definition per Vocabulary Card with Definition Shown in List (Priority: P1)

The user studies Japanese vocabulary where many words have multiple meanings. Today a single
card can hold a list of definitions, which makes spaced-repetition review unfocused (the user
reveals the back and has to recall five meanings at once). The user wants each meaning to be
its own atomic card so that recall is sharper. Because several cards now share the same
spelling, the list page must surface the definition as the disambiguator.

**Why this priority**: This is a foundational data-model change that the rest of the work
builds on (front/back rendering, search, tagging, list display) and it directly improves the
user's daily study workflow. Without it, multi-meaning words remain hard to drill.

**Independent Test**: In the web UI, create three vocabulary cards for the same Japanese word
(e.g., 「掛ける」) with three different single-definition meanings. Confirm the list page
shows three rows for that word and that each row clearly displays its definition so the user
can tell them apart at a glance. Edit one definition, confirm the list updates.

**Acceptance Scenarios**:

1. **Given** the user is on the create-card form, **When** they fill in a vocabulary card,
   **Then** the form accepts exactly one definition (no add-another-definition affordance).
2. **Given** several vocabulary cards exist with the same spelling but different definitions,
   **When** the user views the card list, **Then** each row shows both the spelling and its
   definition so the user can distinguish the cards without opening them.
3. **Given** the user opens an existing card from before this change had multiple
   definitions, **When** the migration completes, **Then** the user sees one card per former
   definition, each preserving the original spelling/reading/examples.

---

### User Story 2 - Vocabulary Front/Back Rendering with Randomized Prompt + Audio (Priority: P2)

When studying inside Anki, the user wants the front of a vocabulary card to randomly pick one
of {spelling, reading, definition, examples} as the prompt and play audio for whatever was
chosen, so the user practises recall in multiple directions (recognising the kanji, hearing
the word, recalling from a meaning, etc.) from a single card. The back continues to show
everything so the user can verify their answer.

**Why this priority**: This is the core study-experience improvement that makes the tool
materially better than vanilla Anki cards. It directly affects retention quality.

**Independent Test**: Configure an Anki note type whose front fetches the front render and
back fetches the back render for a card id. Open the card 10 times in Anki. Verify that across
the 10 views all four prompt types appear at least once (when each field has content), the
audio plays content matching the displayed prompt, and the back consistently shows the full
card.

**Acceptance Scenarios**:

1. **Given** a vocabulary card with all fields populated, **When** Anki requests the front
   side, **Then** the system shows exactly one of {spelling, reading, definition, a single
   example} as the prompt and plays audio that matches that prompt's text.
2. **Given** the same vocabulary card, **When** Anki requests the back side, **Then** the
   system renders all fields (spelling, reading, pitch accent, definition, examples) just as
   it did for general cards before.
3. **Given** a vocabulary card where some fields are empty (e.g., no examples), **When** Anki
   requests the front side, **Then** the random prompt is chosen only from the non-empty
   fields so the user is never shown a blank card.
4. **Given** a vocabulary card with multiple examples, **When** the front renders an example
   prompt, **Then** one example is selected at random rather than all examples shown.
5. **Given** the user reviews the same card again later, **When** the front is rendered
   again, **Then** the prompt aspect may differ from the previous review (selection is
   independent each time).

---

### User Story 3 - Tagging Cards with Pick-or-Create Tag Input (Priority: P3)

The user wants to organise cards by topic (e.g., JLPT-N3, business-keigo, food-vocab) and
attach the same tag to multiple cards. When tagging, the user expects an input that suggests
already-used tags to avoid typos and duplicates, but also lets them invent a new tag inline
without a separate "create tag" workflow.

**Why this priority**: Important for organisation and forms a building block for future
features (filtered review decks, bulk operations) but not blocking the core study or
authoring loop.

**Independent Test**: Create a card and add two tags — one by typing a brand-new name, one
by selecting an existing tag from the suggestions. Save. Open another card, confirm the new
tag now appears in the suggestion list. Remove a tag, save, and confirm it no longer appears
on that card.

**Acceptance Scenarios**:

1. **Given** the user is editing a card's tags, **When** they focus the tag input, **Then**
   they see existing tag names suggested for selection.
2. **Given** the user types a tag name that does not yet exist, **When** they confirm the
   entry, **Then** the new tag is created and attached to the card without leaving the form.
3. **Given** a card already has tags, **When** the user removes one in the form and saves,
   **Then** the tag is detached from the card but continues to exist if other cards still
   reference it.
4. **Given** a tag that is no longer attached to any card, **When** the user opens the tag
   selector on another card, **Then** the orphaned tag is no longer suggested (tags exist
   only as long as at least one card uses them).

---

### User Story 4 - Search Cards from the List Page (Priority: P4)

As the card collection grows, the user needs to quickly find a specific card. They want a
single search box on the list page that performs a partial / fuzzy match: typing "掛" should
return every vocabulary card whose spelling or reading contains 「掛」, and typing "meeting"
should return general cards whose content contains "meeting". The current type filter
continues to work alongside search.

**Why this priority**: Quality-of-life improvement that scales with the collection but is
not blocking until the user has many cards.

**Independent Test**: Seed the system with at least 15 mixed cards. From the list page, type
a substring that appears in one vocabulary card's reading and verify only that card (and
others matching) is shown. Clear, type a substring from a general card's content, confirm
the same. Combine the type filter ("Vocabulary") with a keyword and verify intersection.

**Acceptance Scenarios**:

1. **Given** several cards exist, **When** the user enters a keyword in the search box,
   **Then** the visible list updates to only cards whose searchable text contains the
   keyword (case-insensitive, partial match).
2. **Given** the user searches with a keyword that matches a substring inside a vocabulary
   card's spelling or reading, **Then** that card appears in the result.
3. **Given** the user searches with a keyword that matches a substring inside a general
   card's content, **Then** that card appears in the result.
4. **Given** the user clears the search box, **Then** the full filtered list returns
   immediately (no page reload).
5. **Given** the user combines the type filter and the search box, **Then** results match
   both conditions (intersection).
6. **Given** several cards share a tag, **When** the user searches for a substring of that
   tag's name, **Then** all cards carrying that tag appear in the result regardless of
   their type-specific text fields.

---

### User Story 5 - Modern, Mobile-Friendly UI (Priority: P5)

The current frontend is built with default unstyled HTML inputs and inline styles, which
looks dated and does not fit phone screens. The user wants the entire web app to feel modern
(consistent typography, spacing, colour palette, button styles, form fields, list layout)
and to be usable on a phone (touch-friendly tap targets, no horizontal scroll, forms remain
readable on a 375 px-wide screen).

**Why this priority**: Polish that improves daily use but does not change what the system
can do. Best done after the functional changes settle so styling work is not redone.

**Independent Test**: Open the app in a desktop browser at 1440 px wide and again at 375 px
wide (or on a real phone). Walk through: list page, type filter, search box, create card,
edit card, tag input, delete confirmation. On both widths the interface must remain readable,
buttons must remain tappable (>= 44x44 px on mobile), and there must be no horizontal scroll
at 375 px.

**Acceptance Scenarios**:

1. **Given** the user opens any page on a desktop browser, **When** they view it, **Then**
   it follows a consistent visual style (typography, spacing, palette) rather than default
   browser styles.
2. **Given** the user opens any page on a phone (~375 px wide), **When** they navigate the
   app, **Then** all controls are reachable, no element overflows horizontally, and tap
   targets meet a minimum 44×44 px size.
3. **Given** the user fills in a form on mobile, **When** they tap an input, **Then** the
   on-screen keyboard does not obscure the active field.
4. **Given** the user uses the search and tag selector on mobile, **When** they interact
   with these controls, **Then** they remain usable with one thumb (no hover-only
   affordances).

---

### Edge Cases

- **Empty front-side prompt**: A vocabulary card with only `spelling` filled in still renders
  a valid front (it picks the only available aspect — spelling).
- **Audio for examples**: The audio for an example prompt reads the full example sentence,
  not the headword.
- **Chirp 3 TTS unavailable at save**: The card is saved with the affected audio slots
  empty; the list page shows a warning marker on the card; the user can press "Regenerate
  audio" on the edit form to retry once the API is reachable again.
- **Tag collisions on create**: If the user types a tag name that already exists (case-
  insensitive match), the existing tag is reused rather than a duplicate created.
- **Search across CJK**: Search must work for CJK substrings (no whitespace tokenisation
  assumed); a query of 「掛」matches 「掛ける」.
- **Search empty result**: An empty result set shows a clear "no cards match" message rather
  than a blank list.
- **Migration of existing multi-definition cards**: Vocabulary cards already in the database
  with several definitions are split into one card per definition, preserving spelling,
  reading, pitch accent and examples on each resulting card.
- **Mobile rotation**: UI continues to behave correctly when the device rotates between
  portrait and landscape.
- **Removing the last card with a tag**: When the only card holding a tag is deleted, the
  tag stops appearing in the suggestion list automatically.

## Requirements *(mandatory)*

### Functional Requirements

#### Vocabulary card model

- **FR-001**: Each vocabulary card MUST hold exactly one `definition` value (a single string,
  not a list).
- **FR-002**: The card list page MUST display the definition for each vocabulary card row,
  alongside the spelling, so cards sharing the same spelling are visually distinguishable.
- **FR-003**: Existing vocabulary cards in the database that hold multiple definitions MUST
  be migrated by splitting each into one new card per definition, preserving spelling,
  reading, pitch accent and examples on each resulting card. Tags, once introduced, are
  copied to every resulting card.

#### Front/back rendering with audio

- **FR-004**: A vocabulary card MUST be renderable as two sides — front and back — each with
  its own visual layout.
- **FR-005**: The back side MUST display all card fields (spelling, reading, pitch accent,
  definition, examples) — equivalent to the existing single-side render.
- **FR-006**: The front side MUST randomly select exactly one prompt aspect from the set
  {spelling, reading, definition, single example} where the chosen aspect has non-empty
  content for that card.
- **FR-007**: When the front renders an example, the system MUST randomly choose one of the
  card's examples (not show all).
- **FR-008**: The front side MUST play audio reading the text of the chosen prompt (e.g.,
  pronounce the spelling, the example sentence, etc.) when displayed. Audio MUST be
  generated by calling the Chirp 3 TTS API, stored persistently in the database, and served
  from storage on every subsequent render — the TTS API is not called per render.
- **FR-008a**: Audio MUST be generated eagerly at card-save time. On card creation, the
  system MUST generate audio for every non-empty audio-bearing aspect (spelling, reading,
  definition, and each example) before the save completes. On edit, the system MUST
  selectively regenerate audio only for fields whose text changed since the last save (and
  for newly added examples); fields whose text was not modified MUST retain their existing
  audio. The Anki render path MUST never call the TTS API.
- **FR-008b**: If the Chirp 3 TTS API call fails for one or more aspects during a save, the
  save MUST still succeed. Aspects whose audio failed are persisted with the audio slot
  empty. The card list page MUST display a visible warning indicator on any card row that
  has at least one expected-but-missing audio clip. The card edit form MUST provide an
  explicit "Regenerate audio" action that retries TTS generation for the missing aspects
  on demand.
- **FR-008c**: When the front side renders an aspect whose audio is missing, the prompt
  MUST still be shown visually; audio playback is simply skipped (graceful degradation).
- **FR-009**: The random selection on the front MUST be independent each time the front is
  rendered (not memoised per card), so successive reviews of the same card may show
  different aspects.
- **FR-010**: General (non-vocabulary) cards MUST continue to render with their existing
  single-side layout (no front/back distinction added).

#### Tagging

- **FR-011**: A card of any type MUST be able to carry zero or more tags.
- **FR-012**: The card form MUST present a tag input implemented as a chip/pill combobox.
  Selected tags MUST appear as removable chips inside the input. Typing into the input MUST
  filter a dropdown of existing tag names (case-insensitive). When the typed text exactly
  matches no existing tag, the dropdown MUST present an "Add '<typed text>'" entry at the
  bottom; selecting it MUST create the new tag and attach it to the card inline (without
  navigating away from the form). Each chip MUST expose a remove control (e.g., a small
  ✕ inside the chip) that detaches the tag from the card on click/tap.
- **FR-013**: Tag names MUST be normalised so that case differences and surrounding
  whitespace do not produce duplicate tags ("Food", "food", " food " all map to one tag).
- **FR-014**: The list of suggested tags MUST be derived from tags currently attached to at
  least one card; tags with zero attached cards MUST NOT appear in suggestions.
- **FR-015**: Removing a tag from a card MUST detach the tag from that card without
  affecting other cards that still reference it.

#### Search

- **FR-016**: The card list page MUST provide a search input that filters the list by a
  user-entered keyword.
- **FR-017**: Search MUST be case-insensitive partial / substring matching (no full-text
  tokeniser required for v1).
- **FR-018**: For vocabulary cards, search MUST match a card if the keyword is a substring
  of either the spelling, reading, definition, or any of the card's tag names.
- **FR-019**: For general cards, search MUST match a card if the keyword is a substring of
  the content or any of the card's tag names.
- **FR-020**: Search results MUST update interactively as the user types (no explicit submit
  required) and clear immediately when the user clears the input.
- **FR-021**: Search MUST combine with the existing type filter as a logical AND
  (intersection): only cards matching both the type and the keyword appear.
- **FR-022**: When no cards match, the list MUST display an empty-state message clearly
  indicating no results were found, rather than a blank area.

#### UI modernisation & mobile

- **FR-023**: The web UI MUST adopt a consistent visual style across pages (shared
  typography scale, spacing, colour palette, button and form styles) replacing today's
  default-browser look.
- **FR-024**: All pages MUST be responsive: at viewport widths from 320 px up to 1920 px,
  no horizontal scrolling occurs and all primary controls remain visible and usable.
- **FR-025**: On viewports ≤ 480 px, interactive controls (buttons, list rows, tag chips,
  delete actions) MUST present touch targets of at least 44 × 44 CSS pixels.
- **FR-026**: Form inputs on mobile MUST remain visible (not hidden by the on-screen
  keyboard) when focused.
- **FR-027**: All interactive affordances MUST be operable without hover (no critical
  feature is hover-only), to support touch devices.

### Key Entities *(include if feature involves data)*

- **VocabularyCard (modified)**: Card type for a single Japanese-language item-and-meaning
  pair. Fields: spelling (required), reading (optional), pitch accent (optional), one
  definition (required, single string), examples (optional, multiple), tags (optional,
  multiple).
- **GeneralCard (unchanged in fields, gains tags)**: Card type for free-form study notes.
  Fields: content (required), tags (optional, multiple).
- **Tag**: A short text label attached to one or more cards. Identified by its normalised
  name; created implicitly when first used and removed implicitly when no card references
  it.
- **CardSide (conceptual)**: For vocabulary cards only, a logical view (front or back)
  derived from the card's stored fields at render time. Not a separately stored entity.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A user creating a new vocabulary card with a single meaning can complete the
  form in under 60 seconds (down from the previous multi-definition workflow).
- **SC-002**: When a user has 5 or more vocabulary cards sharing the same spelling, they can
  identify the card they want from the list page within 5 seconds because the definition is
  visible in each row.
- **SC-003**: Across 20 consecutive Anki reviews of vocabulary cards with all four front
  aspects available, all four prompt types (spelling, reading, definition, example) appear
  at least once.
- **SC-004**: A user can tag a new card with two tags (one existing, one new) in under 15
  seconds without leaving the card form.
- **SC-005**: With 100 cards in the database, typing a 2-character keyword in the search
  box returns the filtered list within 1 second and updates as the user keeps typing.
- **SC-006**: 100% of pages in the app render without horizontal scroll at a 375 px viewport
  width.
- **SC-007**: A first-time user opening the app on a phone rates the interface as "modern"
  or "professional-looking" in informal usability feedback (qualitative).
- **SC-008**: Existing vocabulary cards with multiple definitions are migrated to one card
  per definition with zero data loss for spelling, reading, pitch accent or examples.

## Assumptions

- **Single-user / local deployment**: This tool is used by one person on their own machine,
  so per-user authentication and authorisation remain out of scope.
- **Audio playback**: Audio for the chosen front-side prompt is generated by calling the
  Chirp 3 TTS API and persisted in the database. Once stored, every subsequent render fetches
  the audio from the database without re-invoking the TTS API. (The Chirp 3 API key /
  endpoint configuration is an implementation/operational detail to be addressed in the
  plan.)
- **Search scope**: For vocabulary cards, search includes spelling, reading, definition,
  and the card's tag names. For general cards, search includes content and the card's tag
  names. Pitch accent is not searched.
- **Tag scope**: Tags are shared across all card types (vocabulary and general). A single
  unified tag namespace is simpler to use and matches Anki's own tag model.
- **Migration strategy**: Multi-definition vocabulary cards in the existing database are
  migrated automatically the first time the new code starts; the migration is one-way and
  no UI affordance is provided to merge cards back together.
- **Scope of front/back**: Only vocabulary cards gain a front/back distinction. General
  cards keep their existing single-side rendering since they are free-form notes where the
  full content is the answer.
- **Pitch accent presentation**: When the front renders the reading aspect, pitch accent is
  presented alongside reading (it is part of how the reading is realised), not treated as a
  separately random aspect.
- **Modern UI scope**: "Modern" means a consistent design system using a small set of design
  tokens (typography, spacing, colour, radius, shadow) and modern form/button styling — not
  a brand-new product redesign or animations.
- **Mobile means responsive web**: A native mobile app is out of scope; mobile support is
  delivered via responsive design within the existing browser-based frontend.
