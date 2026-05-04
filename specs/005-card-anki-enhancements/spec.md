# Feature Specification: Card & Anki Enhancements

**Feature Branch**: `005-card-anki-enhancements`
**Created**: 2026-05-04
**Status**: Draft
**Input**: User description: "
- 单词卡片增加字段：词类。从检索结果填充时填充内容为`word.excerpt`中以`[**]`开头，括弧里的内容
- 在anki中，单词卡片正面表示当前提示的内容是拼写，发音，释义，例句中的哪一个。
- 创建或删除卡片时，调用anki connect api来创建或移除anki卡片。
- anki卡片在表示正面时，会重复播放三次音频。增加再次播放按钮。
- 体验改善：tag select无法在不选择tag的情况下关闭，请优化这个问题。
"

## Clarifications

### Session 2026-05-04

- Q: On first launch with Anki Connect sync enabled, should existing cards be
  backfilled into Anki?
  → A: **Forward-only** — only new creates/edits/deletes sync. Pre-existing cards
  stay local-only until next edited (FR-007a).
- Q: Where should the Anki Connect settings (URL, deck, note type) live?
  → A: **In-app settings screen only** — exposed via a settings UI; no config-file
  editing required for routine setup (FR-007).
- Q: How should pending sync operations be reconciled when Anki Connect becomes
  reachable again?
  → A: **Both** — automatic on reachability change AND a user-visible "sync now"
  control with pending-count indicator (FR-006).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Sync card create/delete to Anki via Anki Connect (Priority: P1) 🎯 MVP

As a learner, when I create a card in this tool I want a corresponding Anki note to
appear in my Anki collection automatically; and when I delete a card here, I want the
corresponding Anki note to be removed. Today I have to set up Anki templates by hand
and remember which IDs to enter — sync via the Anki Connect API removes that step and
keeps the two sides in lock-step.

**Why this priority**: This story is what turns the tool from "a content authoring
surface that Anki happens to render from" into a card manager that owns the Anki
lifecycle. The other stories in this feature are smaller polish items; this is the
biggest behavioural change and unblocks the rest of the workflow.

**Independent Test**: With Anki running and Anki Connect available locally, create a
new vocabulary card in the tool. Confirm a new note appears in the configured Anki
deck/note-type with the correct card ID. Delete that card in the tool. Confirm the
corresponding Anki note disappears.

**Acceptance Scenarios**:

1. **Given** Anki is running locally with Anki Connect reachable, **When** the user
   creates a new card in the tool, **Then** the tool issues an Anki Connect "addNote"
   request and a corresponding note appears in the configured Anki deck on the
   configured note type, identifiable by the tool's card ID.
2. **Given** an existing card in the tool that has a corresponding Anki note,
   **When** the user deletes that card in the tool, **Then** the tool issues an Anki
   Connect "deleteNotes" (or equivalent) request for the linked note and the note no
   longer exists in Anki.
3. **Given** a card was previously created with Anki Connect unreachable, **When**
   Anki Connect becomes reachable again, **Then** the tool reconciles the previously
   unsynced create automatically AND the user can also click an explicit "sync now"
   affordance to trigger reconciliation immediately, without having to recreate the
   card.
4. **Given** Anki Connect is unreachable when the user clicks Save or Delete,
   **When** the request fails, **Then** the tool's own card store still completes the
   operation and the user sees a clearly visible "not yet synced to Anki" indicator on
   that card so the desync is never silent.
5. **Given** a card already has a synced Anki note, **When** the user edits the card
   in the tool, **Then** the linked Anki note is updated in place (not duplicated).

---

### User Story 2 - Word class field with auto-fill from dictionary lookup (Priority: P2)

As a learner, when I look up a word and pick a definition, I want a "word class"
(part-of-speech) field on the vocabulary card to be populated automatically from the
dictionary entry, so I don't have to retype information that's already in the search
result. The dictionary's `excerpt` text starts with a bracketed tag like
`[他动·五段]` — that bracketed content is the word class.

**Why this priority**: Adds a useful new piece of card data and removes a manual step,
but the card is fully usable without it. Lower priority than US1 because cards still
work without word class; higher priority than the cosmetic items below because it
introduces persistent new data.

**Independent Test**: Open the create-card screen, click search, type a Japanese word
(e.g. 見送る), pick an entry whose `excerpt` starts with `[他动·五段] …`. Pick a
definition. Confirm the card form's "word class" field is populated with `他动·五段`
(the bracketed content only — no surrounding `[ ]`, no trailing definition snippet).
Save and reopen the card; confirm the word class persists.

**Acceptance Scenarios**:

1. **Given** the vocabulary card form, **When** the user opens it, **Then** a "word
   class" field is visible alongside the existing fields (spelling, reading, pitch
   accent, definition, examples).
2. **Given** the user is in the lookup modal viewing a result whose `excerpt` is
   `"[他动·五段] 送行；观望；推迟；放弃"`, **When** the user picks any definition for
   that entry, **Then** the auto-fill populates word class with `他动·五段` (text
   inside the leading brackets, brackets stripped).
3. **Given** a result whose `excerpt` does not start with a bracketed token (or whose
   `excerpt` is empty), **When** the user picks a definition, **Then** word class is
   left blank in the auto-fill (no garbage characters from the rest of the snippet).
4. **Given** a card was saved with a word class, **When** the user reopens the card
   for editing, **Then** the word class field shows the saved value and can be edited
   manually like any other field.
5. **Given** a card created before this feature exists, **When** the user opens it,
   **Then** the word class field appears empty (not "undefined") and saving without
   filling it succeeds.

---

### User Story 3 - Anki front shows which aspect is being prompted (Priority: P2)

As a learner studying in Anki, when the card front shows me a random aspect prompt
(spelling, reading, definition, or one of the examples), I want a small label that
tells me which aspect this is, so I know what kind of recall the card is asking for —
am I looking at the spelling and trying to recall the reading? Reading the definition
and trying to recall the spelling? Today the prompt text appears on its own and I have
to guess from the shape of the text.

**Why this priority**: Improves study clarity but the existing front is functional
without it.

**Independent Test**: Open an Anki card front for a vocabulary card multiple times
(or trigger the front render directly) so the random picker lands on each of
spelling, reading, definition, and example in turn. Confirm that, in each case, a
visible label identifies the aspect of the prompt (e.g. "拼写", "发音", "释义",
"例句") above or beside the prompt content.

**Acceptance Scenarios**:

1. **Given** the Anki front for a vocabulary card whose random aspect lands on
   "spelling", **When** the front renders, **Then** a label such as "拼写" is
   displayed alongside the prompt text.
2. **Given** the random aspect lands on "reading", **When** the front renders, **Then**
   a label such as "发音" is displayed alongside the prompt text.
3. **Given** the random aspect lands on "definition", **When** the front renders,
   **Then** a label such as "释义" is displayed alongside the prompt text.
4. **Given** the random aspect lands on a specific example, **When** the front
   renders, **Then** a label such as "例句" is displayed alongside the prompt text.
5. **Given** the aspect indicator label is shown, **When** the user studies multiple
   cards, **Then** the label is visually consistent across cards and aspects (same
   placement, same style).

---

### User Story 4 - Manual replay button on Anki front (Priority: P3)

As a learner, when the Anki front auto-plays its audio I sometimes want to hear it
again without flipping the card or moving on, so I want a visible "play again" button
on the front that replays the same audio I just heard. Today the audio plays through
its three-times auto-loop and there is no way to repeat it manually.

**Why this priority**: Quality-of-life improvement on top of the existing audio
playback. Low priority because the auto-play already plays three times.

**Independent Test**: Open the Anki front for a card with audio. Wait for the
three-times auto-play to finish. Click the visible replay button. Confirm the audio
plays again from the beginning. Click it during auto-play; confirm the audio rewinds
to 0:00 and plays from the start (consistent with the existing inline-play behaviour
for editor playback in feature 003).

**Acceptance Scenarios**:

1. **Given** an Anki front for a card whose chosen aspect has playable audio,
   **When** the front renders, **Then** a replay control is visible and reachable.
2. **Given** the auto-play has completed its three repetitions, **When** the user
   clicks the replay control, **Then** the same audio plays again from the start.
3. **Given** audio is currently playing (auto-play or replay), **When** the user
   clicks the replay control, **Then** playback rewinds to 0:00 and plays from the
   start (no overlapping playback, no pause-then-resume).
4. **Given** the chosen aspect has no playable audio (TTS skipped or failed —
   covered by feature 003), **When** the front renders, **Then** the replay control
   is not displayed (consistent with FR-010 from feature 003).

---

### User Story 5 - Tag select can be closed without picking a tag (Priority: P3)

As a user filtering or tagging cards, if I open the tag selector but decide not to
pick anything, I want a clear way to dismiss it — clicking outside, pressing Escape,
or using a visible close affordance. Today the tag selector feels "stuck open" until
I commit to a selection.

**Why this priority**: Pure UX fix. Existing functionality works; this just removes a
friction point.

**Independent Test**: Open the tag selector dropdown without selecting anything.
Confirm at least one of these dismissal paths works and is discoverable:
(a) clicking outside the selector closes the dropdown without changing the selection;
(b) pressing the Escape key closes the dropdown without changing the selection;
(c) a visible close affordance (e.g. an "✕" or "Done" button) closes the dropdown.

**Acceptance Scenarios**:

1. **Given** the tag selector dropdown is open, **When** the user clicks anywhere
   outside the selector, **Then** the dropdown closes and the previously selected
   tags are unchanged.
2. **Given** the tag selector dropdown is open, **When** the user presses Escape,
   **Then** the dropdown closes and the previously selected tags are unchanged.
3. **Given** the tag selector dropdown is open and no tag has been picked yet,
   **When** the user dismisses it via any supported path, **Then** no spurious tag is
   added (the form's tag list does not gain an empty or accidental tag).
4. **Given** the page (or modal) hosting the tag selector also responds to Escape,
   **When** the user presses Escape with the tag dropdown open, **Then** Escape
   closes the dropdown only — the host page/modal does not also close on the same
   keypress.

---

### Edge Cases

- **Anki Connect not running** when the user creates or deletes a card — the tool's
  own state still updates, the failure is shown clearly on the affected card, and the
  next successful Anki Connect contact reconciles the pending operation.
- **Anki Connect available but the configured deck or note type does not exist** —
  surface a configuration error to the user; do not silently create new decks or
  invent note-type schemas.
- **User changes the configured deck or note type after some cards have already
  synced** — existing synced notes stay where they are; new cards go to the new
  configured destination. (No mass relocation in this feature.)
- **`word.excerpt` starts with `[ ]` but contains nothing inside the brackets** — word
  class is filled as empty string (treated identically to "no leading bracket").
- **`word.excerpt` contains multiple bracketed groups** (e.g. `[a][b] text`) — only
  the FIRST leading bracketed group is used as word class; the rest is ignored.
- **`word.excerpt` is missing entirely** — word class is left blank.
- **Aspect indicator label vs. very long prompt text** — the label and prompt must
  remain visually separable on small screens; the label MUST NOT be truncated to the
  point of being unreadable.
- **Replay button while audio aspect was set to "skip" via feature 003** — the front
  has no audio at all; the replay button is not rendered (consistent with FR-010 of
  feature 003).
- **Tag selector dismissed by Escape while host modal also listens to Escape** — the
  dropdown captures Escape first; Escape does not close the host modal in the same
  keypress.
- **Existing cards (created before this feature)** — NOT batch-exported on launch
  (FR-007a). They show the "not synced" indicator and only enter Anki when the
  user next edits them; if such a card is deleted before ever being edited, no
  Anki Connect delete call is made (nothing to delete).
- **"Sync now" clicked while no operations are pending** — the affordance is a
  no-op and the user sees a brief confirmation (e.g. "Up to date"). It MUST NOT
  surface as an error.
- **Settings screen: deck or note type renamed in Anki after a card is synced** —
  out of scope for this feature; user is responsible for keeping the configured
  names aligned with Anki's actual decks/note types. Sync calls fail visibly per
  FR-005 if the names no longer resolve.

## Requirements *(mandatory)*

### Functional Requirements

#### Anki Connect sync (US1)

- **FR-001**: When a card is created in the tool, the system MUST send an Anki
  Connect request to create a corresponding Anki note in the configured deck and
  note type, carrying enough information to identify the note as belonging to this
  tool's card (e.g. the tool's card ID stored as a field on the Anki note).
- **FR-002**: When a card is deleted in the tool, the system MUST send an Anki
  Connect request to delete the corresponding Anki note. If no Anki note is linked
  (e.g. the create never synced), the delete in the tool succeeds without an Anki
  Connect call.
- **FR-003**: When a card is edited in the tool, the system MUST update the linked
  Anki note in place rather than creating a new one — at most one Anki note per
  tool card.
- **FR-004**: The system MUST persist a mapping between each tool card and its
  Anki note ID (or "not yet synced" state) so that future edits/deletes know which
  Anki note to act on.
- **FR-005**: If the Anki Connect endpoint is unreachable (Anki not running, port
  blocked, plugin not installed), the tool's own create/edit/delete MUST still
  complete locally; the user MUST see a visible "not synced to Anki" indicator on
  affected cards. The tool MUST NOT silently lose the user's work.
- **FR-006**: The tool MUST reconcile pending unsynced operations with Anki Connect
  via two complementary paths: (a) automatically, when Anki Connect becomes reachable
  again after a previous failure (e.g. on the next reachability check or when any
  Anki Connect call succeeds), AND (b) on demand, via a user-visible "sync now"
  affordance that shows the current pending-operations count and triggers an
  immediate replay attempt.
- **FR-007**: The Anki deck name, note type, and Anki Connect endpoint URL/port used
  for sync MUST be user-configurable via an in-app settings screen. The screen MUST
  expose at least: Anki Connect URL (defaulted to `http://127.0.0.1:8765`), target
  deck name, and target note type name. Changes saved in the settings screen MUST
  take effect for subsequent sync operations without restarting the tool. The tool
  MUST NOT hardcode a single deck name and MUST NOT require config-file edits for
  routine setup.
- **FR-007a**: Existing cards in the tool's database (created before this feature
  ships) MUST NOT be batch-exported to Anki on first launch. Only creates, edits,
  and deletes that occur after this feature ships flow to Anki. Pre-existing cards
  remain local-only until they are next edited or deleted by the user, at which
  point the edit/delete path syncs them as a side effect (creating the Anki note on
  first edit, deleting nothing on delete-of-unsynced). Pre-existing cards MUST show
  the same "not synced to Anki" indicator (FR-005) so the user can tell at a glance
  which cards have not yet been carried over.

#### Word class field (US2)

- **FR-008**: The vocabulary card data model MUST include a `wordClass` field
  (string, may be empty). It MUST appear in the card edit form alongside the
  existing vocabulary fields.
- **FR-009**: When the user picks a definition in the dictionary lookup modal
  (feature 004) for a result whose `excerpt` starts with a bracketed token of the
  form `[X] …`, the auto-fill MUST populate `wordClass` with the substring `X`
  (the content inside the first leading `[ ]` pair, brackets stripped, no surrounding
  whitespace).
- **FR-010**: If `excerpt` does not start with `[…]`, or `[…]` is empty, or
  `excerpt` is missing entirely, the auto-fill MUST set `wordClass` to empty
  (it MUST NOT fall back to grabbing the rest of `excerpt`).
- **FR-011**: `wordClass` MUST be editable by the user in the card form like any
  other field — auto-fill is a starting point, not a lock.
- **FR-012**: `wordClass` MUST persist with the card and survive list/detail/edit
  cycles.
- **FR-013**: Cards that exist before this feature ships MUST continue to load and
  save successfully with `wordClass` empty; the field is not required.

#### Anki front: aspect indicator (US3)

- **FR-014**: The Anki front renderer MUST include a label indicating the aspect of
  the chosen prompt: spelling, reading, definition, or example. The label content
  MUST be human-readable and consistent across the tool (one canonical label set,
  e.g. "拼写 / 发音 / 释义 / 例句").
- **FR-015**: The aspect indicator MUST be visible on every Anki front render — it
  MUST NOT be hidden behind a hover or tap.
- **FR-016**: The aspect indicator's placement and styling MUST be consistent across
  the four aspect types (spelling/reading/definition/example).

#### Anki front: replay control (US4)

- **FR-017**: The Anki front MUST display a replay control for the chosen aspect's
  audio whenever that audio is playable (consistent with FR-010 of feature 003 — no
  control if no audio).
- **FR-018**: Clicking the replay control MUST play the chosen aspect's audio from
  0:00, regardless of whether audio is currently playing, paused, or has finished.
- **FR-019**: Replay MUST NOT stack overlapping playback; consecutive clicks always
  rewind first, then play (consistent with FR-009 of feature 003 for inline editor
  playback).
- **FR-020**: The existing three-times auto-play behaviour on Anki front MUST be
  preserved unchanged; the replay control is additive.

#### Tag selector close UX (US5)

- **FR-021**: The tag selector MUST be dismissable WITHOUT requiring the user to
  pick a tag. At minimum, both of:
  - clicking anywhere outside the selector, AND
  - pressing the Escape key,
  MUST close the dropdown and leave the existing selection unchanged.
- **FR-022**: Dismissing the tag selector via any supported close path MUST NOT add
  any tag to the selection (no accidental empty or partial-input tag).
- **FR-023**: When a host modal/page also listens to Escape, the tag selector's
  Escape handler MUST take precedence on the first Escape press (so a single
  Escape closes only the dropdown, not the host).

### Key Entities *(include if feature involves data)*

- **Vocabulary Card (modified)**: Now carries a `wordClass` field (string,
  optional/empty by default).
- **Anki Note Link**: A persistent association between a tool card and an Anki note
  ID. Holds at minimum: the tool's card ID, the Anki note ID once known, and a sync
  state ("not synced", "synced", "failed last attempt"). Used by FR-002, FR-003,
  FR-004 to know which Anki note to update or delete.
- **Anki Connect Settings**: User-configurable values that drive sync — Anki Connect
  URL/port (defaulted to the standard local endpoint), target deck name, and note
  type name. Edited via an in-app settings screen (FR-007); changes take effect
  for subsequent sync operations without a restart.
- **Pending Sync Queue**: The set of card-level operations (create/edit/delete) that
  failed to reach Anki Connect on first attempt and are awaiting reconciliation.
  Drained automatically when reachability returns AND on demand when the user
  clicks "sync now" (FR-006). Surfaced to the user as a visible pending count.
- **Aspect Label** (Anki front): A short human-readable string identifying which
  aspect a given prompt represents. One of: spelling, reading, definition, example.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: For 100% of card creates done while Anki Connect is reachable, a
  matching Anki note exists in the configured deck within 5 seconds of save.
- **SC-002**: For 100% of card deletes done while Anki Connect is reachable, the
  matching Anki note is removed within 5 seconds of delete.
- **SC-003**: When Anki Connect is unreachable, 0% of cards are silently lost — the
  tool's own card store always reflects the user's intent, and 100% of affected
  cards visibly show a "not synced" indicator.
- **SC-004**: For dictionary results whose `excerpt` starts with a bracketed token,
  the auto-filled `wordClass` matches the bracketed substring (without brackets) in
  100% of cases — no off-by-one truncation, no leading/trailing whitespace.
- **SC-005**: On the Anki front, a learner can identify the aspect of the prompt
  (spelling/reading/definition/example) in under 1 second by glancing at the label,
  measured by user testing or self-report.
- **SC-006**: The replay control on the Anki front replays the correct audio from
  0:00 in 100% of clicks (no stale audio from a previous card, no overlap).
- **SC-007**: The tag selector dropdown can be dismissed without picking a tag in
  under 1 second via either click-outside or Escape, in 100% of cases.

## Assumptions

- **Anki Connect is the integration mechanism**: The tool talks to a locally running
  Anki instance via the Anki Connect plugin's HTTP API (default
  `http://127.0.0.1:8765`). Network/auth specifics follow the plugin's documented
  behaviour; this feature does not introduce a new server-to-server protocol.
- **Anki front rendering is server-rendered** (per feature 001): the aspect label
  (US3) and replay button (US4) are produced by the same renderer that produces
  today's Anki front HTML; Anki's templates fetch and display the rendered fragment
  unchanged.
- **One tool card maps to exactly one Anki note**: per the existing data model, one
  vocabulary card holds one definition; that maps cleanly to one Anki note. Cards
  with multiple example aspects do not produce multiple notes.
- **Existing tool card schema** already accommodates an extra string field; adding
  `wordClass` is an additive change, not a migration with semantic risk.
- **The dictionary used for the lookup auto-fill** is the same Moji Dictionary API
  selected in feature 004 (FR-017 of that spec). The "leading bracket" pattern in
  `excerpt` is a property of that dictionary's data shape (confirmed by sample
  excerpts `[他动·五段] …`, `[动·文言四段] …`).
- **Audio behaviour from feature 003 is the source of truth** for whether an aspect
  has playable audio at render time. The replay control (US4) defers to that
  state — no new "force-replay-even-if-skipped" behaviour.
- **The user has Anki installed** and is responsible for installing the Anki
  Connect plugin themselves; the tool detects its presence at runtime but does not
  install it.
- **Tag selector exists on at least one screen today** (the card form, possibly the
  card list filter). The fix in US5 applies to every place the tag selector is
  rendered, not just one of them.
- **Conflict resolution between this tool and Anki is one-directional**: this tool
  is the authoritative source for card content. If the user edits the Anki note
  directly inside Anki, this tool's next sync MAY overwrite those edits. Documented
  one-way sync; bi-directional sync is out of scope for this feature.

## Dependencies

- **Feature 001** (Anki Card Manager): the create/edit/delete flow that US1 hooks
  into, and the front-render endpoint that US3/US4 extend.
- **Feature 003** (Per-Aspect Audio Controls): defines whether audio exists for an
  aspect; the replay control (US4) honours those skip flags.
- **Feature 004** (Vocabulary Lookup & Auto-Fill): provides the `excerpt` string
  that US2's word-class auto-fill parses.
- **Anki Connect plugin** running on the user's machine — installed and reachable on
  its default port (or whatever is configured per Q2).
- **No changes** are required to the audio TTS pipeline or to the dictionary
  upstream; both are reused as-is.
