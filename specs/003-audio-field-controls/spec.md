# Feature Specification: Per-Aspect Audio Controls

**Feature Branch**: `003-audio-field-controls`
**Created**: 2026-05-03
**Status**: Draft
**Input**: User description: "
- 单词的reading不需要单独获取音频，共用spelling的发音音频。
- 针对卡片编辑画面的spelling，definition，examples，增加一个checkbox，来控制相应字段是否需要音频。example存在多个时，每个example有各自checkbox。当该字段的checkbox被选中时，创建和重新获取音频时不再获取该字段的音频。当选中并保存时，删除相应字段已存在的音频。默认是非选择状态。
- 针对卡片编辑画面的spelling，definition，examples，如果存在音频，增加一个播放按钮，点击时播放相应的音频。 example存在多个时，每个example有各自播放按钮。
"

## Clarifications

### Session 2026-05-03

- Q: When the Anki front's random picker lands on an aspect with no playable audio (skip ON, TTS failed, or reading where spelling audio is null), should the picker exclude that aspect or render the text silently? → A: Include it in the random pool and render the text with no `<audio>` element (extends today's TTS-failure handling — same silent-prompt path applies uniformly to all audio-null aspects).
- Q: When the user clicks the inline play control while its audio is already playing, what should happen? → A: Restart from the beginning (audio rewinds and plays again from 0:00); never pause/resume, never stack overlapping playback.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Skip audio for individual aspects (Priority: P1)

As a learner editing a vocabulary card, I want to mark individual aspects (spelling,
definition, or specific examples) as "no audio needed" so that the system never spends
TTS quota on aspects where the synthesized voice is unhelpful — for example, a proper
noun the engine mispronounces, an English definition that doesn't need narration, or
an example sentence I will not study aurally. When I check the box and save, any
previously generated audio for that aspect should also be removed so the storage and
the missing-audio warning both stay in sync with my intent.

**Why this priority**: This is the core user-controllable change. Without it, learners
cannot opt out of bad TTS results on a per-field basis and either waste quota or live
with incorrect audio. It is the only requirement that introduces persistent new state
on the card.

**Independent Test**: Open an existing vocabulary card, check the "skip audio" box next
to `definition`, save, and confirm: (a) the definition audio is deleted from storage,
(b) the missing-audio warning indicator no longer flags that aspect, (c) running
"regenerate audio" does not call TTS for that aspect.

**Acceptance Scenarios**:

1. **Given** a new card form, **When** the user opens it for the first time,
   **Then** every per-aspect "skip audio" checkbox is unchecked by default.
2. **Given** a card with audio already generated for `spelling`, **When** the user
   checks "skip audio" next to `spelling` and saves, **Then** the spelling audio is
   removed from the card and no missing-audio warning is raised for spelling.
3. **Given** a card with three examples, **When** the user checks "skip audio" only on
   the second example and saves, **Then** examples 1 and 3 retain their audio and
   regeneration logic, while example 2 has no audio and is excluded from regeneration.
4. **Given** a card whose `definition` checkbox is checked (skip audio), **When** the
   user clicks "Regenerate audio", **Then** TTS is not called for definition and the
   final state of the card still has no definition audio.
5. **Given** a card with `definition` skip-audio currently checked, **When** the user
   unchecks it and saves, **Then** the next save (or regenerate) generates audio for
   that aspect from the current definition text.
6. **Given** a card with three examples each carrying their own audio, **When** the
   user deletes the second example row and saves, **Then** the deleted example's
   audio AND its skip flag are removed, while examples 1 and 3 (and their audio)
   remain untouched.

---

### User Story 2 - Preview stored audio inline in the editor (Priority: P2)

As a learner editing a card, I want to play back the audio for any aspect directly from
the edit form so that I can verify the synthesized voice is acceptable before
committing the card to my Anki deck. Each aspect that has stored audio shows a play
control beside its input; for cards with multiple examples, every example with its own
audio shows its own play control.

**Why this priority**: Improves trust in the saved card and shortens the
edit-listen-fix loop. Important UX, but the card still works without it (audio plays in
Anki itself), so it is below the opt-out feature.

**Independent Test**: Open a card whose spelling, definition and at least one example
already have audio. Confirm a play control is rendered next to each. Click each control
and confirm the corresponding audio plays. Confirm no play control is rendered next to
an aspect whose audio is null/missing.

**Acceptance Scenarios**:

1. **Given** a card whose spelling audio is present, **When** the user opens the edit
   form, **Then** a play control appears next to the spelling field.
2. **Given** a card whose definition audio is null, **When** the user opens the edit
   form, **Then** no play control is rendered next to the definition field.
3. **Given** a card with two examples where only example 1 has audio, **When** the user
   opens the edit form, **Then** example 1 shows a play control and example 2 does
   not.
4. **Given** a play control is visible, **When** the user clicks it, **Then** the
   stored audio for that specific aspect plays once and stops.

---

### User Story 3 - Reading shares spelling audio (Priority: P3)

As a learner, I want the reading aspect to reuse the spelling's audio rather than
storing a separate clip — the reading is the pronunciation of the spelling, so a
separate TTS call produces near-identical audio and wastes quota and storage. When the
Anki front shows the reading as the random prompt, it should still play sound, sourced
from the spelling audio.

**Why this priority**: Reduces TTS cost and storage. Smaller user-visible impact than
US1/US2, and depends on existing audio infrastructure.

**Independent Test**: Create a new card with both spelling and reading filled. Verify:
(a) only one audio clip (spelling) is stored, no separate `readingAudio`, (b) opening
the Anki front when the random aspect is "reading" still autoplays audio, sourced from
the spelling clip.

**Acceptance Scenarios**:

1. **Given** a new vocabulary card with spelling and reading filled, **When** the card
   is saved, **Then** only one audio aspect (spelling) is stored — no separate reading
   audio exists.
2. **Given** a saved card whose Anki front renders the "reading" prompt, **When** the
   front loads, **Then** an audio element autoplays and the sound is the spelling's
   audio.
3. **Given** an existing card from a previous version that has both `readingAudio` and
   `spellingAudio` stored, **When** the card is saved (re-saved by the user), **Then**
   the `readingAudio` is removed and only the spelling audio is retained.

---

### Edge Cases

- **Aspect skipped but field is empty**: If `definition` is empty and the user checks
  "skip audio", behavior must still be safe (no TTS attempt, no warning, save
  succeeds).
- **Skip flag with empty source field**: Toggling skip on/off while the source text is
  blank does not trigger TTS (no text to synthesize).
- **Skip flag flipped from ON to OFF, then save with unchanged text**: The aspect now
  has no audio because it was previously deleted; saving must queue a new TTS call.
- **Adding a new example while editing**: A newly added example row defaults to
  skip = OFF (audio enabled).
- **Removing an example mid-edit**: When the user deletes an example row, the example
  text, its skip flag, AND its previously generated audio MUST all be removed together
  on save — no orphan audio clip, no orphan flag.
- **Reordering examples**: Skip flags must remain attached to the example they came
  from, not the index.
- **All aspects skipped**: A card may have every aspect's skip flag checked. The card
  saves successfully, no audio is generated, and no missing-audio warning appears.
- **Anki front lands on a silent aspect**: When the random picker chooses an aspect
  that has no playable audio (skip ON, prior TTS failure, or reading whose linked
  spelling audio is null), the prompt text MUST still render and the `<audio>` element
  MUST be omitted entirely (silent prompt) — the picker is NOT re-rolled to find an
  audio-bearing aspect.
- **Play control while audio is loading or playing**: If clicked again, the audio
  rewinds to the start and plays again — must not pause, must not stack overlapping
  playback.
- **Play control when stored audio bytes are corrupt**: Failure is shown gracefully
  (no app crash); the user can retry by re-saving the card.
- **Reading filled but spelling empty**: Spelling is required; this case is rejected
  by existing validation. The skip-audio toggles are irrelevant in that error state.
- **Migrating a card with existing reading audio (US3)**: The reading audio reference
  is dropped on the next save. Cards never resaved keep the legacy data dormant — this
  is acceptable because the reading aspect on the Anki front falls back to spelling
  audio regardless of what is stored.

## Requirements *(mandatory)*

### Functional Requirements

#### Per-aspect skip-audio toggle (US1)

- **FR-001**: System MUST provide a per-aspect "skip audio" toggle on the card edit
  form for each of: `spelling`, `definition`, and EACH example individually.
- **FR-002**: Each toggle MUST default to OFF (audio is generated) for new cards and
  for newly added example rows.
- **FR-003**: Each toggle's value MUST be persisted with the card so that re-opening
  the card shows the same selection.
- **FR-004**: When a toggle is ON, the system MUST NOT call TTS for that aspect during
  initial card creation, during regular saves that change the source text, or during
  the explicit "regenerate audio" action.
- **FR-005**: When a toggle changes from OFF → ON and the card is saved, the system
  MUST delete any previously stored audio for that aspect.
- **FR-006**: When a toggle is ON, the missing-audio warning indicator MUST NOT count
  that aspect as missing (it is intentionally absent, not a TTS failure).
- **FR-007**: When a toggle changes from ON → OFF and the card is saved, the system
  MUST treat the aspect as freshly needing audio and call TTS for it on that save (or
  on the next regenerate).
- **FR-007a**: When an example row is removed from the card and the card is saved, the
  system MUST delete that example's previously stored audio AND its skip flag, so that
  no orphan audio clip or flag remains attached to the card.

#### Inline playback control (US2)

- **FR-008**: For every aspect (`spelling`, `definition`, each example) that has
  stored audio AND whose skip toggle is OFF, the edit form MUST display a play
  control next to the field.
- **FR-009**: When the user activates a play control, the system MUST play the
  audio bytes stored for that exact aspect, not any other aspect's audio. If the same
  control is activated again while its audio is mid-playback, playback MUST rewind to
  the start and play from 0:00 (never pause/resume, never overlap).
- **FR-010**: When an aspect has no stored audio (because TTS failed, was skipped, or
  has not yet been generated), the play control MUST NOT be displayed for that aspect.
- **FR-011**: Play controls MUST be reachable via keyboard (focusable, activatable
  with Enter or Space) and labelled for assistive tech ("play spelling audio", "play
  example 1 audio", etc.).

#### Reading shares spelling audio (US3)

- **FR-012**: The system MUST NOT generate or store a separate audio clip for the
  `reading` aspect.
- **FR-013**: The card edit form MUST NOT show a skip-audio toggle for `reading`,
  because reading has no independent audio to skip.
- **FR-014**: When the Anki front renders and the randomly-chosen prompt aspect is
  the `reading` text AND the spelling audio is present, the audio that autoplays MUST
  be sourced from the spelling audio of the same card. If the spelling audio is null,
  the reading prompt renders silently (no `<audio>` element) and the picker is NOT
  re-rolled.
- **FR-015**: When a card with legacy `readingAudio` is saved through this feature,
  the system MUST drop the legacy reading audio reference so that storage converges
  on the new model over time.

### Key Entities *(include if feature involves data)*

- **Vocabulary Card (modified)**: Each card now carries per-aspect skip-audio flags
  for spelling, definition, and a parallel list of skip flags for examples. The
  separate reading audio reference is removed from the card's representation.
- **Skip-Audio Flag**: A boolean attached to a specific aspect of a card. ON means
  "do not generate or store audio for this aspect"; OFF (default) means "generate
  audio when source text is non-empty".
- **Audio Clip (existing)**: Unchanged in shape; only the aspects that store one
  change. Reading no longer has its own clip.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A learner can mark a single aspect as skip-audio and save in under 10
  seconds, measured from opening the edit form.
- **SC-002**: After saving a card with one aspect's skip flag toggled from OFF to ON,
  100% of subsequent regenerate-audio calls on that card make zero TTS requests for
  the skipped aspect.
- **SC-003**: For any card whose skipped aspects collectively cover all aspects with
  source text, the missing-audio warning indicator does not appear on the list view.
- **SC-004**: 100% of newly created cards (post-feature) store no separate reading
  audio clip, regardless of whether reading text was filled.
- **SC-005**: When the Anki front prompt is "reading", audio autoplays in 100% of
  cards that have a non-null spelling audio clip.
- **SC-006**: Inline playback control plays the correct stored audio in under 500 ms
  of activation, on a typical learner device.
- **SC-007**: After widespread re-saving of legacy cards, the proportion of cards
  carrying a non-null `readingAudio` field trends to 0 over time.

## Assumptions

- **Defaults match the user's initial intent**: Audio is on by default for every
  aspect; users opt out only when needed. This is the safer default for new learners.
- **Persistence is per-card, not per-user**: Skip flags are part of the card data, not
  a user-level preference, because the choice is usually word-specific (e.g. a brand
  name vs. a normal verb).
- **Lazy migration of legacy reading audio**: Cards are migrated only when re-saved.
  Cards that are never re-saved keep their legacy `readingAudio` data dormant; the
  Anki front renderer falls back to spelling audio anyway, so the user-visible
  behavior is identical.
- **Skip-flag changes are idempotent**: Toggling skip ON when no audio exists is a
  no-op (no error). Toggling skip OFF when source text is blank is also a no-op
  (nothing to synthesize).
- **Existing missing-audio warning logic is the only place that needs to learn about
  skip flags**: All other places that consume audio (Anki render, regenerate
  endpoint) follow naturally from the audio being null.
- **Example skip flags are positional with the example list**: When an example is
  added/removed/reordered in the edit form, its skip flag travels with it. The form
  is responsible for keeping the two arrays aligned before submitting.
- **The play control uses the audio bytes the system already stores**: No new audio
  retrieval mechanism is introduced; whatever format the system currently stores audio
  in is what the play control uses.
- **Browser audio playback is sufficient**: Standard in-browser HTML5 audio playback
  is acceptable; no custom waveform UI is required for this feature.
