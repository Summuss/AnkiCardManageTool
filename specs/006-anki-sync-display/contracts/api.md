# Contracts: Anki Sync & Word Class Display

## Backend API Changes

### `GET /api/anki-connect/status`

Returns existing AnkiConnect reachability and pending-work status, with account
sync fields added.

```json
{
  "reachable": true,
  "version": 6,
  "pendingCardCount": 0,
  "pendingDeletionCount": 0,
  "failedCardCount": 0,
  "lastCheckedAt": "2026-05-04T12:00:00Z",
  "error": null,
  "accountSyncState": "SYNCED",
  "lastAccountSyncedAt": "2026-05-04T12:00:02Z",
  "accountSyncError": null
}
```

**Rules**:

- `accountSyncState` is `NOT_REQUESTED`, `SYNCED`, or `FAILED`.
- `accountSyncError` is non-null only when the latest account sync attempt
  failed.
- Existing local pending/failed counts keep their current meanings.

### `POST /api/anki-connect/sync-now`

Runs existing pending local-to-Anki reconciliation, then requests Anki account
sync when local reconciliation does not fail.

Successful local reconciliation and account sync:

```json
{
  "reachable": true,
  "version": 6,
  "pendingCardCount": 0,
  "pendingDeletionCount": 0,
  "failedCardCount": 0,
  "accountSyncState": "SYNCED",
  "accountSyncError": null
}
```

Successful local reconciliation but failed account sync:

```json
{
  "reachable": true,
  "version": 6,
  "pendingCardCount": 0,
  "pendingDeletionCount": 0,
  "failedCardCount": 0,
  "accountSyncState": "FAILED",
  "accountSyncError": "Anki account sync failed"
}
```

**Rules**:

- If local-to-Anki work fails, do not report account sync as complete for that
  workflow.
- Repeated clicks return the latest attempt's status.
- Account sync failure does not requeue already-successful local note mutations.

### Card Create, Update, Delete Side Effect

Existing card create/update/delete HTTP response shapes remain unchanged unless
the implementation already returns Anki status. After each workflow successfully
creates, updates, or deletes the matching local Anki note, backend requests
Anki account sync.

**Rules**:

- If the card operation or local Anki note mutation fails, account sync is not
  reported as complete for that workflow.
- If account sync fails after the local note mutation succeeds, the card
  operation remains complete and the latest account-sync failure is visible via
  Anki status.

## Outbound AnkiConnect Contract

### `sync`

Request:

```json
{
  "action": "sync",
  "version": 6
}
```

Success response:

```json
{
  "result": null,
  "error": null
}
```

Failure response:

```json
{
  "result": null,
  "error": "sync failed"
}
```

**Rules**:

- Send the request as a JSON POST body through the existing backend
  AnkiConnect client.
- Treat any non-null `error`, transport failure, or malformed response as
  account-sync failure.

## Render Contracts

### `GET /render/{cardId}/back`

The rendered vocabulary card back includes the saved word class only when it is
nonblank.

Expected visible behavior:

- Card with `wordClass = "noun"` shows a readable word-class element near the
  answer details.
- Card with blank or missing `wordClass` shows no word-class label, placeholder,
  `undefined`, or stale value.

### `GET /render/{cardId}/front`

The rendered vocabulary card front with playable prompt audio automatically
plays that audio exactly three times.

Expected behavior:

- First play starts on load when browser/Anki autoplay allows it.
- Second and third plays start after the previous playback ends.
- No two automatic plays overlap.
- After the third completed play, automatic replay stops.
- Missing audio does not produce visible playback errors or retry loops.
- Existing manual replay control remains usable and restarts playback cleanly.

## Frontend UI Contract

### Dictionary Detail

No new HTTP endpoint is required. `WordSearchModal.jsx` must keep the selected
search result's `wordClass` in detail view state and display it before
definition selection.

**Rules**:

- Switching result detail replaces the displayed word class.
- Missing word class displays nothing and clears any previous detail value.
- Applying a definition fills the vocabulary form with the same word class.

### Sync Status Button

`SyncNowButton.jsx` should distinguish local-to-Anki status from account-sync
status after manual sync:

- Up to date: no pending/failed local work and `accountSyncState = SYNCED`.
- Needs account attention: no pending/failed local work but
  `accountSyncState = FAILED`.
- Pending/failed local work: existing pending/failed local status remains
  prominent.
