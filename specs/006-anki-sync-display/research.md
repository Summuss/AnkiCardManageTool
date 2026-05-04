# Research: Anki Sync & Word Class Display

## Decision 1: Trigger Anki account sync through AnkiConnect `sync`

**Decision**: Add an outbound AnkiConnect `sync` action and invoke it only after
local Anki note create, update, delete, or manual pending-work reconciliation has
succeeded.

**Rationale**: The existing tool already treats AnkiConnect as the integration
boundary. `sync` is the AnkiConnect action intended to ask the running Anki app
to sync with the user's Anki account, so the backend can reuse the same client
path and status handling rather than introducing a browser-side integration.

**Alternatives considered**:

- Ask users to press sync in Anki manually: rejected because the feature's goal
  is automatic account sync after tool-driven changes.
- Call account sync before note mutation: rejected because there may be no new
  card data to push yet, and a sync failure would obscure whether the local note
  operation actually succeeded.

## Decision 2: Treat account-sync failure separately from local card success

**Decision**: Preserve successful local card operations when Anki account sync
fails, and expose a clear account-sync failure state through existing status
surfaces.

**Rationale**: A created, updated, or deleted note can be successfully reflected
in local Anki even if AnkiWeb is unavailable or the user is signed out. Rolling
back local work would be surprising and could lose valid card changes.

**Alternatives considered**:

- Mark the card's local sync state as pending again: rejected because the local
  Anki note mutation has already succeeded.
- Roll back the saved card change: rejected because account sync is downstream
  of the local card workflow and may fail for external reasons.

## Decision 3: Source dictionary detail word class from the selected result

**Decision**: Keep `wordClass` tied to the selected search result and pass it
into the detail view state; no new dictionary detail endpoint field is required
unless the backend already returns one naturally.

**Rationale**: The requirement states that the word class originates from the
selected dictionary search result. The frontend already has that result at the
moment the user opens detail, so reusing it avoids inference from definition
text and avoids unnecessary API contract expansion.

**Alternatives considered**:

- Parse part-of-speech from definition text: rejected as brittle and locale
  dependent.
- Add a backend detail DTO field as the primary source: unnecessary for this
  feature unless later dictionary providers produce detail-only word classes.

## Decision 4: Render Anki back word class only when nonblank

**Decision**: Add a small word-class row or badge to `vocabulary-back.html` and
guard it with a nonblank Thymeleaf condition.

**Rationale**: Older cards may not have `wordClass`, and blank labels or
`undefined` text would degrade review quality. Conditional rendering keeps old
cards clean.

**Alternatives considered**:

- Always show a placeholder such as "No word class": rejected because the spec
  asks to omit missing word class gracefully.

## Decision 5: Implement three-play front audio in the template script

**Decision**: Update `vocabulary-front.html` so the audio element tracks
completed automatic plays and restarts the same audio from the beginning until
three total automatic plays have completed.

**Rationale**: The behavior belongs to the rendered Anki card front and should
work wherever Anki displays that HTML. Keeping it inside the template avoids
backend requests or frontend app involvement during Anki review.

**Alternatives considered**:

- Use three audio elements: rejected because it risks overlap and larger output.
- Use an infinite loop attribute and stop it later: rejected because exact
  three-play behavior is clearer with explicit counting.

## Decision 6: Cover outbound envelopes, render output, and visible status

**Decision**: Add backend tests for the `sync` JSON-RPC envelope and service or
reconciler account-sync status behavior; add render tests for word-class back
output and the three-play script. Use frontend build/manual verification for the
React detail display and sync status copy.

**Rationale**: The highest-risk paths are backend AnkiConnect calls and rendered
Anki card HTML. Existing project tests already cover those surfaces well.

**Alternatives considered**:

- Only manual verification: rejected because regression risk is concentrated in
  the outbound AnkiConnect contract and render templates.
