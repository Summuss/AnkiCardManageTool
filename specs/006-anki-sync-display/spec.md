# Feature Specification: Anki Sync & Word Class Display

**Feature Branch**: `006-anki-sync-display`  
**Created**: 2026-05-04  
**Status**: Draft  
**Input**: User description: "- 词典检索结果的详细信息画面追加词类显示
- anki的反面卡片追加词类显示
- 创建，更新，删除卡片以及点击同步按钮后调用anki connect的sync方法来同步到anki web上。
- 目前anki卡片正面加载后会相应音频播放一次，请修改成音频播放三次。"

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Keep AnkiWeb updated after card changes (Priority: P1)

As a learner who uses Anki across devices, I want card create, edit, delete, and manual sync workflows in this tool to also trigger Anki's account sync, so changes made locally are carried onward to AnkiWeb without an extra manual step in Anki.

**Why this priority**: This protects the user's cross-device study workflow. If Anki notes are updated locally but not pushed onward, the learner can see stale cards on other devices even though the tool appeared to finish successfully.

**Independent Test**: With Anki signed in and online, create a card, edit it, delete it, and click the tool's sync control. Confirm each successful Anki-side change is followed by Anki beginning or completing an account sync, and that failures are shown to the user instead of appearing silently successful.

**Acceptance Scenarios**:

1. **Given** Anki is reachable and signed in, **When** the user creates a card that successfully appears in Anki, **Then** the tool also requests Anki to sync those changes to the user's Anki account.
2. **Given** Anki is reachable and signed in, **When** the user updates a card that successfully updates the matching Anki note, **Then** the tool also requests Anki to sync the update to the user's Anki account.
3. **Given** Anki is reachable and signed in, **When** the user deletes a card that successfully removes the matching Anki note, **Then** the tool also requests Anki to sync the deletion to the user's Anki account.
4. **Given** the user clicks the tool's sync control and pending local-to-Anki work succeeds, **When** the sync workflow finishes, **Then** the tool requests Anki account sync before reporting the workflow as fully up to date.
5. **Given** Anki cannot sync to the user's account because Anki is offline, unsigned, or reports a sync problem, **When** a card workflow otherwise completes locally, **Then** the tool keeps the local result and shows that account sync still needs attention.

---

### User Story 2 - See word class in dictionary detail before choosing a definition (Priority: P2)

As a learner creating a vocabulary card from dictionary lookup, I want the lookup detail screen to show the selected entry's word class, so I can confirm the part-of-speech information before applying a definition to the form.

**Why this priority**: The word class is already available in search results and useful for choosing the right meaning. Showing it in the detail screen reduces uncertainty before the user commits auto-fill.

**Independent Test**: Search for a word whose result has a word-class tag, open the result's detail screen, and confirm the word class is visible before selecting any definition. Pick a definition and confirm the same word class is filled into the card form.

**Acceptance Scenarios**:

1. **Given** a dictionary search result has a word class, **When** the user opens that result's detail screen, **Then** the detail screen displays the word class near the word summary or definitions.
2. **Given** the detail screen displays a word class, **When** the user selects a definition, **Then** the card form receives that same word class value.
3. **Given** a dictionary search result has no word class, **When** the user opens the detail screen, **Then** the detail screen does not show a misleading placeholder or stale word class from a previous result.

---

### User Story 3 - Review word class on the Anki card back (Priority: P2)

As a learner reviewing in Anki, I want the back of a vocabulary card to show the card's word class when it exists, so I can confirm grammar/part-of-speech context while checking my answer.

**Why this priority**: This improves review quality for vocabulary cards. It is not as critical as data synchronization, but it uses saved card data to make Anki review more informative.

**Independent Test**: Create or edit a vocabulary card with a word class, open the Anki card back, and confirm the word class is visible with the rest of the answer information. Open a card without a word class and confirm the back remains clean.

**Acceptance Scenarios**:

1. **Given** a vocabulary card has a saved word class, **When** the Anki card back is displayed, **Then** the word class appears alongside the other answer details.
2. **Given** a vocabulary card has no saved word class, **When** the Anki card back is displayed, **Then** no empty label, "undefined" text, or stale value is shown.
3. **Given** the word class is manually edited in the tool, **When** the card back is displayed after saving, **Then** it reflects the current saved value.

---

### User Story 4 - Hear Anki front audio three times on load (Priority: P3)

As a learner studying in Anki, I want the front-side audio to automatically play three times when the card loads, so I can hear the prompt clearly without manually replaying it.

**Why this priority**: This is a study comfort improvement. The current single playback works, but repeated playback better matches listening practice needs.

**Independent Test**: Open a vocabulary card front whose chosen prompt has audio. Confirm the same audio automatically plays exactly three times after the front loads. Open a front with no audio and confirm no playback error or visible broken control appears.

**Acceptance Scenarios**:

1. **Given** the chosen front prompt has playable audio, **When** the card front loads, **Then** that audio plays three times automatically.
2. **Given** the first or second automatic playback ends, **When** fewer than three plays have completed, **Then** the same audio starts again from the beginning without overlapping itself.
3. **Given** the third automatic playback ends, **When** playback has completed three total runs, **Then** automatic playback stops.
4. **Given** the chosen front prompt has no playable audio, **When** the card front loads, **Then** no playback error is shown and no retry loop occurs.

---

### Edge Cases

- Dictionary detail is opened directly after switching quickly between search results: the word class must match the currently selected result only.
- A dictionary result has an empty or missing word class: detail and form auto-fill must remain blank for word class.
- A card created before word class existed has no word class: Anki back rendering must omit the word-class row gracefully.
- Anki-side note creation/update/delete succeeds, but Anki account sync fails: the local card workflow remains complete, while the user sees sync still needs attention.
- Anki is reachable but the user is not signed in to an Anki account: the tool should surface the account-sync failure without retrying endlessly in a way that blocks local work.
- The user clicks the sync control while no card changes are pending: account sync should be safe to request and should report an up-to-date result when Anki confirms it.
- The front-side audio source is unavailable, skipped, or failed to load: the three-play behavior must not create a broken loop or visible error.
- The user manually presses an existing replay control while automatic three-play is active: playback should restart cleanly rather than overlap.

## Requirements *(mandatory)*

### Functional Requirements

#### Word Class Visibility

- **FR-001**: The dictionary lookup detail screen MUST display the selected result's word class when a word class exists.
- **FR-002**: The dictionary lookup detail screen MUST keep word class tied to the selected search result, not infer it from unrelated result rows or previous selections.
- **FR-003**: When the user applies a definition from the detail screen, the card form MUST receive the same word class shown in the detail screen.
- **FR-004**: If no word class exists for the selected dictionary result, the detail screen and auto-filled card form MUST leave word class blank.
- **FR-005**: The Anki card back for vocabulary cards MUST display the saved word class when it exists.
- **FR-006**: The Anki card back MUST omit the word-class display entirely when the saved word class is blank or missing.
- **FR-007**: Updates to a card's word class MUST be reflected on subsequent Anki back displays after the card is saved.

#### Anki Account Synchronization

- **FR-008**: After a card create workflow successfully creates or updates its matching Anki note, the system MUST request Anki account synchronization.
- **FR-009**: After a card update workflow successfully updates its matching Anki note, the system MUST request Anki account synchronization.
- **FR-010**: After a card delete workflow successfully removes its matching Anki note, the system MUST request Anki account synchronization.
- **FR-011**: After the user clicks the tool's sync control and pending local-to-Anki work succeeds, the system MUST request Anki account synchronization before reporting the workflow as fully up to date.
- **FR-012**: If Anki account synchronization fails, the system MUST preserve the completed local card result and show a clear status that account sync did not complete.
- **FR-013**: If local-to-Anki work fails, the system MUST NOT falsely report Anki account sync as complete for that workflow.
- **FR-014**: Repeated sync-control clicks MUST NOT create confusing duplicate success or failure states; the latest visible status MUST represent the most recent sync attempt.

#### Front Audio Playback

- **FR-015**: When an Anki front prompt has playable audio, the audio MUST automatically play exactly three times after the front loads.
- **FR-016**: Each automatic replay MUST restart from the beginning of the same audio and MUST NOT overlap with another automatic playback.
- **FR-017**: Automatic playback MUST stop after three completed plays unless the user explicitly starts playback again.
- **FR-018**: When an Anki front prompt has no playable audio, the card front MUST load without playback errors or repeated failed attempts.
- **FR-019**: Any existing manual replay affordance MUST remain usable and MUST restart playback cleanly from the beginning.

### Key Entities *(include if feature involves data)*

- **Dictionary Lookup Detail**: The expanded view for one dictionary search result. It includes the selected word, definitions, examples, and now the selected result's word class.
- **Vocabulary Card**: A saved vocabulary item with spelling, reading, pitch accent, definition, examples, and optional word class.
- **Anki Card Back**: The answer-side review display for a vocabulary card. It must include word class only when the card has one.
- **Anki Account Sync Status**: The visible state of whether Anki account synchronization was requested and completed after card changes or manual sync.
- **Front Audio Playback Session**: The automatic playback lifecycle for one rendered card front, tracking whether the selected audio has played zero, one, two, or three times.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: In 100% of lookup detail views for results with a word class, users can see the word class before selecting a definition.
- **SC-002**: In 100% of auto-fill actions from a lookup detail view with a word class, the form receives the same word class shown on the detail screen.
- **SC-003**: In 100% of Anki back displays for cards with a word class, the word class is visible and readable without scrolling on a typical review screen.
- **SC-004**: In 100% of reachable create, update, delete, and manual sync workflows, the system either completes Anki account synchronization or shows a clear account-sync failure state within 10 seconds.
- **SC-005**: For 100% of Anki front displays with playable prompt audio, the audio automatically plays exactly three times and then stops.
- **SC-006**: For 100% of Anki front displays without playable prompt audio, the card loads without visible playback errors.
- **SC-007**: During user testing or manual verification, a learner can identify both the prompt aspect and the word class context on the appropriate Anki side in under 1 second.

## Assumptions

- The existing card-to-Anki note synchronization flow remains the source of truth for when a note create, update, or delete has succeeded locally in Anki.
- Anki account synchronization means asking the user's running Anki application to sync with the user's Anki account; the tool does not manage Anki account credentials.
- Local card create, update, and delete workflows should remain successful even when Anki account synchronization fails, as long as the local card operation itself is valid.
- The current saved word class field is optional; older cards may not have a value.
- Dictionary word class originates from the selected search result and should be carried into the detail view rather than recalculated from definition text.
- Automatic three-play behavior applies to front-side autoplay on load. Existing manual replay behavior remains a user-initiated playback control unless a later feature changes it.
