# Quickstart: Anki Sync & Word Class Display

## Prerequisites

1. Start MongoDB, backend, and frontend using the repository's normal local
   commands.
2. Start Anki with AnkiConnect enabled.
3. Sign in to AnkiWeb in Anki for positive account-sync verification.

## Verify Dictionary Detail Word Class

1. Open the vocabulary card form.
2. Search for a word whose dictionary result includes a word class.
3. Open that result's detail view.
4. Confirm the word class is visible near the selected word or definitions.
5. Select a definition.
6. Confirm the card form's word-class field is filled with the same value.
7. Open a result without word class and confirm no stale word class remains.

## Verify Anki Back Word Class

1. Create or update a vocabulary card with a word class.
2. Save the card and let local Anki note synchronization complete.
3. Open the card back render or review the card in Anki.
4. Confirm the word class is visible with the answer information.
5. Repeat with a card whose word class is blank and confirm no empty label or
   placeholder appears.

## Verify Account Sync After Card Changes

1. With Anki online and signed in, create a card.
2. Confirm the local note appears in Anki.
3. Confirm the tool requests account sync and the latest status reports
   `SYNCED`.
4. Update the card and repeat the status check.
5. Delete the card and repeat the status check.
6. Disconnect Anki from account sync, sign out, or block network access.
7. Perform a card change that still succeeds locally in Anki.
8. Confirm the card operation remains complete while the tool shows account
   sync failure or needs-attention status.

## Verify Manual Sync Button

1. Make or queue a card change.
2. Click the sync button in the tool.
3. Confirm pending local-to-Anki work drains first.
4. Confirm Anki account sync is requested before the button reports fully up to
   date.
5. Click the sync button again with no pending local work and confirm the latest
   account-sync status remains clear.

## Verify Front Audio Plays Three Times

1. Create or open a vocabulary card whose front prompt has playable audio.
2. Open the front render in Anki or the render preview.
3. Confirm the audio starts on load and plays exactly three sequential times.
4. Confirm no two plays overlap.
5. Press the manual replay control and confirm playback restarts cleanly.
6. Open a card with no front audio and confirm the front loads without visible
   playback errors.
