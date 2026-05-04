# Quickstart: Card & Anki Enhancements

Manual end-to-end verification steps. Run these after `/speckit-implement`
finishes to confirm each user story works in a real environment.

## Prerequisites

1. **MongoDB**: running locally (`mongodb://localhost:27017/ankitool`).
2. **Backend**: `cd backend && mvn spring-boot:run`. Listens on `:8080`.
3. **Frontend**: `cd frontend && npm install && npm run dev`. Listens on `:5173`.
4. **Anki**: Anki desktop installed and running.
5. **Anki Connect plugin**: install via Anki → Tools → Add-ons → Get Add-ons,
   code `2055492159`. Restart Anki after installing.
6. **Anki note type**: create a note type called `AnkiToolCard` with fields:
   `Spelling`, `Reading`, `PitchAccent`, `Definition`, `Examples`,
   `WordClass`, `CardId`. Create a deck called `AnkiTool`. (These names match
   the in-app defaults; you can change them later via the settings screen.)
7. **Reachability check**: open `http://localhost:8080/api/anki-connect/status`.
   Expect `"reachable": true` once the 30 s poll has run at least once.

## Story 1 — Anki Connect sync (P1)

### Create

1. Open `http://localhost:5173`.
2. Click "+ Vocabulary".
3. Fill in: spelling `見送る`, reading `みおくる`, definition `送行`,
   one example.
4. Click Save.
5. **Expect**: card appears in the list with NO "not synced" badge. The
   response in the network tab includes `"syncState": "SYNCED"` and a
   numeric `ankiNoteId`.
6. Open Anki → AnkiTool deck → AnkiToolCard. **Expect**: a new note with
   the fields you typed and a `CardId` field carrying the tool's MongoDB
   `_id`.

### Edit

1. From the card list, click the card to open it.
2. Change the definition.
3. Click Save.
4. **Expect**: the same Anki note (same note ID) updated in place — no
   duplicate appears in Anki.

### Delete

1. From the card list, click Delete on the card.
2. **Expect**: card disappears from the list AND the matching note is gone
   from Anki.

### Offline → reconcile

1. Quit Anki entirely.
2. Create a new vocabulary card. **Expect**: the card saves locally and
   shows a "not synced" badge.
3. Hover the badge. **Expect**: tooltip says "Awaiting Anki Connect" or
   similar.
4. Restart Anki. Wait up to 30 s.
5. **Expect**: badge disappears (auto-reconciliation worked) and the note
   appears in Anki.
6. Alternatively, click the "Sync now" button in the card list header to
   trigger reconciliation immediately. **Expect**: pending count drops to 0
   in under 2 seconds.

### Offline-then-delete

1. Quit Anki.
2. Delete an already-synced card.
3. **Expect**: card removed from the list locally; no error.
4. Restart Anki and click "Sync now".
5. **Expect**: matching note is removed from Anki (drained from
   `pending_deletions`).

### Pre-existing card (legacy)

1. Confirm at least one card exists from before this feature shipped (or
   simulate by `mongosh ankitool` and inserting a card without
   `syncState`).
2. Open the card list.
3. **Expect**: that card shows a "not synced (legacy)" badge with a
   distinct tooltip. **Expect**: it is NOT pushed to Anki automatically.
4. Edit the card and save.
5. **Expect**: the card is now in Anki and the badge is gone.

## Story 2 — Word class auto-fill (P2)

1. Click "+ Vocabulary".
2. Click the search button. Type `見送る`.
3. The result rows show `excerpt` strings starting with `[他动·五段] …`.
4. Click a row, then pick a definition.
5. **Expect**: the form's "词类" / "Word class" field is populated with
   `他动·五段` (no brackets, no following definition snippet).
6. Save the card. Reopen it.
7. **Expect**: word class is preserved.

### Edge cases

- Pick a result whose `excerpt` does NOT start with `[…]`. **Expect**: word
  class field is left blank.
- Manually edit the word class field after auto-fill. **Expect**: the value
  saves as edited.

## Story 3 — Aspect indicator on Anki front (P2)

1. With at least one vocabulary card synced to Anki, open Anki and start
   reviewing the AnkiTool deck.
2. **Expect**: each card front shows a small label (`拼写`, `发音`,
   `释义`, or `例句`) above the prompt text.
3. Repeat several times to land on each aspect type. **Expect**: label
   matches the prompt content (e.g. label `释义` shown when the prompt is
   the definition string).
4. Alternative: hit `http://localhost:8080/render/<cardId>/front` directly
   in a browser. Refresh several times. **Expect**: label and prompt vary
   together; label always matches the prompt's aspect.

## Story 4 — Replay button on Anki front (P3)

1. Open `http://localhost:8080/render/<cardId>/front` for a card with audio.
2. **Expect**: audio autoplays. A "▶ 再次播放" button is visible.
3. Wait for autoplay to finish.
4. Click the replay button.
5. **Expect**: audio plays again from the start.
6. Click the button mid-playback.
7. **Expect**: audio rewinds to 0:00 and plays from the start (no overlap).

### No-audio case

1. Hit the front of a card whose chosen aspect has no audio (skip ON or TTS
   failed) — refresh until the picker lands on such an aspect.
2. **Expect**: no `<audio>` element AND no replay button rendered.

## Story 5 — Tag selector close UX (P3)

1. On the card form, click into the Tags field.
2. The dropdown opens.
3. Press Escape.
4. **Expect**: dropdown closes; no tag added; the host page/modal does NOT
   close.
5. Click into the Tags field again. Click anywhere outside the field.
6. **Expect**: dropdown closes; no tag added.
7. Click into the Tags field again. Click the visible "✕ Close" entry at
   the bottom of the dropdown.
8. **Expect**: dropdown closes; no tag added.

## Settings round-trip

1. Navigate to `/settings`.
2. Change deck name to `AnkiTool2`. Save.
3. Refresh the page.
4. **Expect**: the new deck name persists across reload.
5. Create a new card.
6. **Expect**: new note appears in `AnkiTool2`, not `AnkiTool` (assuming the
   new deck exists in Anki).

## Error path: Anki Connect misconfigured

1. Edit settings: set deck name to `DoesNotExist`.
2. Create a new card.
3. **Expect**: card saves locally with `syncState = FAILED`. Tooltip on the
   badge shows the Anki Connect error (`"deck was not found"`).
4. Fix settings back to a real deck name.
5. Click "Sync now".
6. **Expect**: card is now in Anki; badge gone.
