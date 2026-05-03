# Quickstart: Per-Aspect Audio Controls

**Date**: 2026-05-03
**Audience**: developer running this feature locally for the first time

This quickstart covers what's new in feature 003 only. Base setup (Java 17, Node 20,
Docker for MongoDB, Google Cloud TTS credentials) is identical to feature 002 — see
[../002-vocabulary-card-enhancements/quickstart.md](../002-vocabulary-card-enhancements/quickstart.md).

---

## 1. What's new at a glance

- **Three new boolean fields** on every vocabulary card (`spellingAudioSkip`,
  `definitionAudioSkip`, `exampleAudioSkips[]`). They default to `false`; existing
  cards on disk get the defaults transparently.
- **One field disappears** from new MongoDB writes: `readingAudio`. Existing documents
  keep it dormant until the user re-saves the card.
- **One new endpoint**: `GET /api/cards/{id}/audio/{aspect}` returning raw audio bytes
  for the editor's inline play button.
- **One new React component**: `AudioPlayButton.jsx` — a small ▶ control that plays
  the audio at a given URL and rewinds-on-re-click.

---

## 2. Running the feature

No new environment variables. No new dependencies in `pom.xml` or `package.json`.

```bash
cd backend
./mvnw spring-boot:run
```

```bash
cd frontend
npm run dev
```

Open `http://localhost:3000` and edit any vocabulary card.

---

## 3. Verifying the feature end-to-end

1. **Per-aspect skip toggles (US1)**:
   - Open an existing vocabulary card with audio for spelling, definition, and 2–3
     examples (no warning badge in the list view).
   - In the edit form, check the "skip audio" box next to `definition`. Save.
   - Reload the card. Confirm: the box is still checked; no play button is rendered
     next to definition; the list view still shows no warning badge for this card
     (the skipped aspect is not "missing", it is "not-applicable").
   - Open another card that has working definition audio. Check the box next to its
     `definition`, save. Confirm the previously stored definition audio is gone (e.g.
     by inspecting the JSON via `GET /api/cards/{id}` — `audioStatus.definition` is
     now `"not-applicable"`).

2. **Skip toggles on individual examples**:
   - Pick a card with three examples, all with audio.
   - Check skip on the **second** example only, save. Confirm:
     - The second example's play button disappears.
     - Examples 1 and 3 still play correctly.
     - `audioStatus.examples` is `["present", "not-applicable", "present"]`.

3. **Re-enabling audio (skip ON → OFF)**:
   - On the card from step 1, uncheck the `definition` skip box, save.
   - Confirm: a play button appears next to definition shortly after save (TTS just
     ran). `audioStatus.definition = "present"`.

4. **Inline playback (US2)**:
   - On a card with all four aspects' audio present, confirm a ▶ button is rendered
     next to spelling, definition, and each example with audio.
   - Click each button — audio plays. Click the same button again while audio is
     mid-clip — audio rewinds and starts over (no pause, no overlapping streams).

5. **Reading shares spelling audio (US3)**:
   - Create a brand-new card with both `spelling` and `reading` filled. Save.
   - In MongoDB (or via `mongosh`), confirm the document has `spellingAudio` but no
     `readingAudio` field.
   - In Anki desktop, study the card several times. When the front prompt is the
     reading text, confirm audio still autoplays — and is the same voice as when the
     spelling prompt is shown.

6. **Silent prompt fallback**:
   - Take a card and check `spellingAudioSkip`. Save.
   - Study the card in Anki repeatedly. When the front prompt is the spelling
     (silent), the prompt text shows but no audio plays. When the front prompt is the
     reading (also silent, because reading uses spelling audio), the prompt text shows
     but no audio plays. When the front prompt is the definition or an example, audio
     plays normally (assuming those aspects' skip flags are `false`).

7. **Removing an example deletes its audio (FR-007a)**:
   - Pick a card with three examples.
   - Delete the **second** example row in the form. Save.
   - Reload the card and confirm:
     - The card now has two examples (was three).
     - `audioStatus.examples.length === 2` and the values match the remaining
       examples' audio state — no orphan from the deleted row.

---

## 4. Data inspection cheat sheet

Use `mongosh` against the `ankitool` database to verify the shape:

```javascript
// Confirm a freshly saved card carries the new fields
db.cards.findOne({ _class: "vocabulary" }, {
  spelling: 1,
  spellingAudioSkip: 1,
  definitionAudioSkip: 1,
  exampleAudioSkips: 1,
  readingAudio: 1   // expected: undefined for cards saved post-003
})
```

---

## 5. Troubleshooting

| Symptom | Likely cause | Fix |
|---------|--------------|-----|
| Play button missing for an aspect that has text and is not skipped | `audioStatus.<aspect>` is `"missing"` (TTS failed earlier) | Click "Regenerate audio" — the play button appears once TTS succeeds. |
| Play button shows but clicking it 404s | The card was edited and re-saved by older code that sent `null` audio bytes | Click "Regenerate audio" or re-save the card. |
| Anki front: reading prompt is always silent | Spelling audio is `null` for that card | Either un-skip spelling (if skipped) or click "Regenerate audio". |
| Old card still has `readingAudio` in MongoDB | Card hasn't been re-saved since this feature shipped (lazy migration) | Open and re-save the card; the field will be dropped on write. |
| `exampleAudioSkips` has 2 entries while `examples` has 3 | Server should pad with `false` automatically — if not, the form is sending an inconsistent body | Verify the form keeps the two arrays aligned on add/remove/reorder. |
