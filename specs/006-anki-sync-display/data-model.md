# Data Model: Anki Sync & Word Class Display

## VocabularyCard

Existing persisted vocabulary card entity.

| Field | Type | Notes |
|-------|------|-------|
| `wordClass` | nullable string | Reused for dictionary auto-fill and Anki back rendering. No schema migration required; older cards may have `null` or blank values. |

**Validation**: Treat null, blank, and missing values as "no word class" for
display. Preserve existing create/update validation rules.

## DictionaryLookupDetailView

Frontend view state for one selected dictionary search result.

| Field | Type | Notes |
|-------|------|-------|
| `selectedResultId` | string/provider id | Identifies the result whose detail is displayed. |
| `wordClass` | nullable string | Copied from the selected search result. Must be cleared when switching to a result without a word class. |
| `definitions` | list | Existing detailed definitions and examples. |

**State rules**:

- Opening a new result replaces the previous detail state, including
  `wordClass`.
- Applying a definition fills the form with the same `wordClass` shown in the
  detail view.

## AnkiBackContent

Rendered content model for `vocabulary-back.html`.

| Field | Type | Notes |
|-------|------|-------|
| `wordClass` | nullable string | Render only when nonblank. |
| `definition` | string | Existing answer content. |
| `examples` | list | Existing examples shown on the back. |

**State rules**:

- If `wordClass` is blank, omit the row/badge entirely.
- If a card is updated, subsequent renders use the current saved value.

## AnkiConnectStatus

Existing runtime status response exposed by backend status endpoints.

| Field | Type | Notes |
|-------|------|-------|
| `reachable` | boolean | Existing local AnkiConnect reachability. |
| `version` | integer/string | Existing local AnkiConnect version. |
| `pendingCardCount` | number | Existing local-to-Anki pending count. |
| `pendingDeletionCount` | number | Existing deletion pending count. |
| `failedCardCount` | number | Existing failed local-to-Anki count. |
| `accountSyncState` | string | New runtime state: `NOT_REQUESTED`, `SYNCED`, or `FAILED`. |
| `lastAccountSyncedAt` | instant/null | Set when the latest account sync succeeds. |
| `accountSyncError` | string/null | Latest account sync error, cleared on success. |

**State transitions**:

```text
NOT_REQUESTED --sync succeeds--> SYNCED
NOT_REQUESTED --sync fails-----> FAILED
SYNCED        --sync succeeds--> SYNCED
SYNCED        --sync fails-----> FAILED
FAILED        --sync succeeds--> SYNCED
FAILED        --sync fails-----> FAILED
```

Account sync state does not change card local sync state. A successful local
note mutation followed by `FAILED` account sync remains a completed local note
mutation plus a visible account-sync problem.

## FrontAudioPlaybackSession

Transient browser state inside the rendered Anki front template.

| Field | Type | Notes |
|-------|------|-------|
| `playCount` | number | Starts at 0 and increments after each completed automatic play. |
| `maxAutoPlays` | number | Constant value 3. |
| `audioElement` | HTMLAudioElement/null | Existing prompt audio element when audio is available. |

**State rules**:

- On load, if audio exists, start playback from the beginning.
- On `ended`, if `playCount < 3`, reset `currentTime` to 0 and play again.
- After the third completed play, stop automatic playback.
- Manual replay resets playback cleanly from the beginning and must not overlap
  with an automatic run.
