# Feature Specification: Anki Card Management Tool

**Feature Branch**: `001-anki-card-manager`
**Created**: 2026-05-01
**Status**: Draft
**Input**: User description: Japanese learning flashcard management with Anki integration

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Manage Vocabulary Cards (Priority: P1)

As a Japanese learner, I can create, view, edit, and delete vocabulary cards through a web interface,
so that I can build and maintain my personal word list without touching Anki's internal storage.

**Why this priority**: Vocabulary cards are the most frequent type of card a language learner creates.
This story delivers the core CRUD workflow and unblocks all downstream usage.

**Independent Test**: Open the web app, create a vocabulary card with all fields, verify it appears in
the card list, edit one field, verify the change persists, then delete the card and verify it disappears.

**Acceptance Scenarios**:

1. **Given** the web app is open, **When** I fill in a vocabulary card's word spelling, reading,
   pitch accent, at least one definition, and at least one example sentence and save, **Then** the card
   is created and appears in the card list with all fields visible.

2. **Given** an existing vocabulary card, **When** I edit any field and save, **Then** the updated
   value is immediately reflected in the card list and detail view.

3. **Given** an existing vocabulary card, **When** I delete it, **Then** it no longer appears in
   the card list and cannot be retrieved.

4. **Given** I try to save a vocabulary card with the word spelling field empty, **When** I submit,
   **Then** the system rejects the save and highlights the missing required field.

---

### User Story 2 - Manage General Cards (Priority: P2)

As a Japanese learner, I can create, view, edit, and delete general cards through the same web interface,
so that I can capture any free-form note (grammar, phrases, tips, etc.) that doesn't fit the structured
vocabulary format.

**Why this priority**: Not all knowledge fits neatly into vocabulary-style fields. A flexible single-field
card type covers grammar patterns, usage notes, and other free-form content without forcing an artificial structure.

**Independent Test**: Create a general card with a content field containing a grammar explanation. Verify
it appears in the list filtered to general cards, edit the content, and verify the change persists.

**Acceptance Scenarios**:

1. **Given** the web app is open, **When** I select "General Card" as the card type, fill in the content
   field, and save, **Then** the card is created and appears under the general card filter with the
   content visible.

2. **Given** the card list, **When** I filter by card type (e.g., "Vocabulary" or "General"),
   **Then** only cards of that type are displayed.

---

### User Story 3 - Anki Card Rendering (Priority: P3)

As Anki (acting on behalf of the learner), I request a card's display content from the server using
only the card's ID, and receive fully rendered, display-ready content that I can show directly.

**Why this priority**: This story delivers the actual study experience. Without it, cards exist in
the web app but cannot be studied in Anki.

**Independent Test**: Given a card ID, call the rendering endpoint and verify that the response
contains all the card's fields presented in a readable, structured format appropriate for study.

**Acceptance Scenarios**:

1. **Given** an existing card ID, **When** the rendering endpoint is called with that ID, **Then** it
   returns display-ready content containing all the card's fields, formatted according to the card's type.

2. **Given** a card ID that does not exist, **When** the rendering endpoint is called, **Then** it
   returns a clear "not found" response.

3. **Given** a vocabulary card and a general card, **When** each is rendered via the endpoint,
   **Then** their layouts are visually distinct, reflecting the different field structures of each type.

---

### Edge Cases

- What happens when a card is deleted but Anki still holds its ID and requests rendering?
  (System should return a "not found" response gracefully.)
- What happens when a vocabulary card's example sentence list is empty?
  (Example sentences are optional; the rendered output should handle the absence cleanly.)
- What happens when a card has an unusually long definition or example sentence?
  (Content should still render without truncation or layout breakage.)

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST support at least two card types: Vocabulary Card and General Card,
  each with a distinct, predefined set of fields.
- **FR-002**: Vocabulary Card MUST have the following fields: word spelling (表記), reading /
  pronunciation (読み方), pitch accent (音調), definitions (list of meanings), example sentences
  (list). Word spelling is required; all other fields are optional.
- **FR-003**: General Card MUST have exactly one field: content (free-form text). Content is required.
- **FR-004**: System MUST provide a web interface supporting Create, Read, Update, and Delete
  operations for cards of any supported type.
- **FR-005**: System MUST display all cards in a list view with the ability to filter by card type.
- **FR-006**: System MUST expose an endpoint that accepts a card ID and returns display-ready
  content for that card, formatted according to its type.
- **FR-007**: System MUST validate required fields at creation and update time and reject
  submissions that leave required fields empty.
- **FR-008**: System MUST assign each card a unique, stable identifier that persists across
  edits and can be used by Anki to request the card's rendered content.

### Key Entities

- **Card**: Shared base — unique ID, card type, creation timestamp, last-modified timestamp.
- **VocabularyCard**: A Card — word spelling, reading, pitch accent, definitions (ordered list),
  example sentences (ordered list).
- **GeneralCard**: A Card — content (free-form text).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A learner can add a fully populated vocabulary card (all fields) in under 2 minutes.
- **SC-002**: Anki displays card content by fetching from the server with zero per-card template
  configuration inside Anki — one Anki template covers all cards of the same type.
- **SC-003**: A learner can locate any specific card within 30 seconds using the card type filter
  or list browsing.
- **SC-004**: Card content returned by the rendering endpoint is identical in meaning and completeness
  to the data saved via the web interface (no data loss or corruption across the pipeline).

## Assumptions

- AI-assisted content generation is out of scope. Users fill in card fields manually.
- The system is single-user (the Japanese learner themselves); no authentication or role-based
  access control is required for v1.
- Card IDs referenced by Anki are the same IDs assigned by the server at creation time.
  The learner is responsible for entering those IDs into their Anki deck templates once per card type.
- Multi-language support (beyond Japanese content) is not a requirement; the interface language
  may be any single language chosen during development.
- Mobile web support is desirable but not required for v1; desktop browser support is sufficient.
