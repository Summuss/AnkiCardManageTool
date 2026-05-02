# Quickstart: Vocabulary Card Enhancements

**Date**: 2026-05-02
**Audience**: developer running this feature locally for the first time

This quickstart covers the additional setup needed for feature 002. The base setup (Java 17,
Node 20, Docker for MongoDB) is the same as feature 001 — see
[../001-anki-card-manager/quickstart.md](../001-anki-card-manager/quickstart.md) for that.

---

## 1. Google Cloud setup for Chirp 3 TTS

Audio generation calls Google Cloud Text-to-Speech. You need:

1. A Google Cloud project with the **Cloud Text-to-Speech API** enabled.
2. Application Default Credentials (ADC) reachable by the backend process. Two options:
   - **Personal use (simplest)**:
     ```bash
     gcloud auth application-default login
     ```
     This creates `~/.config/gcloud/application_default_credentials.json` which the SDK
     auto-discovers.
   - **Service account**: download a service-account JSON key, then point the env var:
     ```bash
     export GOOGLE_APPLICATION_CREDENTIALS=/absolute/path/to/key.json
     ```
3. Confirm the Chirp 3 voice you want (default in this project: `ja-JP-Chirp3-HD-Aoede`).

Add to `backend/src/main/resources/application.yml`:

```yaml
gcp:
  tts:
    enabled: true
    languageCode: ja-JP
    voiceName: ja-JP-Chirp3-HD-Aoede
    audioEncoding: MP3
```

If `gcp.tts.enabled: false`, the backend skips all TTS calls — every audio slot stays
`null` and the UI surfaces missing-audio warnings on every card. Useful for offline
development or tests.

---

## 2. Run the migration on first boot

The first time you start the backend with feature 002 code against an existing database,
`MultiDefinitionSplitRunner` will detect any vocabulary cards holding multiple definitions
and split them into one card per definition. Watch the logs:

```text
INFO ...MultiDefinitionSplitRunner : Found 4 multi-definition cards; splitting...
INFO ...MultiDefinitionSplitRunner : Done. Created 11 new cards, deleted 4 originals.
```

The migration is idempotent — restarting the app once the split is done is a no-op. Newly
created cards have empty audio slots. Open each in the web UI and press **Regenerate audio**
to populate them, or just edit and re-save.

---

## 3. Anki note-type configuration

Update your Anki note type to use the new front/back endpoints:

- **Front template**:
  ```html
  {{Front}}
  <iframe src="http://localhost:8080/render/{{CardID}}/front" style="width:100%;border:0;"></iframe>
  ```
- **Back template**:
  ```html
  {{FrontSide}}
  <hr>
  <iframe src="http://localhost:8080/render/{{CardID}}/back" style="width:100%;border:0;"></iframe>
  ```

(Substitute the field names you actually use for the card-id field in your Anki note type.)

If you previously pointed front and back at `/render/{{CardID}}`, the back template
continues to work but every "front" view will show the full card — you lose the random
prompt benefit. Switch to the new endpoints to enable front/back behaviour.

---

## 4. Verifying the feature end-to-end

After backend + frontend are running and you've signed in to Google Cloud:

1. **Vocabulary single-definition flow**:
   - Open `http://localhost:3000`. Click **New Card**, choose **Vocabulary**.
   - Fill in `spelling = 食べる`, `reading = たべる`, `definition = to eat`, one example,
     and add tags `jlpt-n5` and `verbs` via the chip combobox (the new tag chips appear
     inside the input).
   - Save. Within a few seconds the card appears in the list with both spelling AND the
     definition visible. No warning badge means all four audio aspects generated.

2. **Tag autocomplete**:
   - Click **New Card** again. Focus the tag input — the dropdown should suggest
     `jlpt-n5` and `verbs`. Type `gra` and confirm an "Add 'gra'" entry appears at the
     bottom of the dropdown if no matching tag exists.

3. **Search**:
   - In the list page, type `たべ` in the search box — the eat card matches via reading.
   - Clear, type `n5` — every card carrying the `jlpt-n5` tag matches via tag.
   - Combine the type filter `Vocabulary` + search `eat` — only vocabulary cards whose
     definition contains `eat` remain.

4. **Front/back rendering in Anki**:
   - In Anki desktop, study the deck. The front shows ONE of {spelling, reading,
     definition, an example} chosen at random; press to play audio for the chosen aspect.
     Reveal the back — the full card appears.
   - Step back, click **Again** so Anki re-renders the same card. Verify the chosen aspect
     may be different on this view.

5. **Failure path**:
   - Set `gcp.tts.enabled: false` (or unplug the network), create a new card. The card
     saves; the list row shows the missing-audio warning badge. Click into the card; press
     **Regenerate audio** after re-enabling network. The warning clears once all aspects
     succeed.

6. **Mobile**:
   - Open `http://localhost:3000` from a phone on the same LAN (or DevTools at 375 px).
     Verify all pages have no horizontal scroll, all buttons feel tappable, and the tag
     combobox dropdown is usable with one thumb.

---

## 5. Troubleshooting

| Symptom | Likely cause | Fix |
|---------|--------------|-----|
| Backend won't start, `Could not load credentials` | ADC not configured | Run `gcloud auth application-default login` or set `GOOGLE_APPLICATION_CREDENTIALS`. |
| Every card has missing-audio warnings | `gcp.tts.enabled: false` | Set to `true` in `application.yml` or set the env override. |
| Anki shows a blank front | Anki webview blocked by CORS | Confirm `RenderController` allows `Origin: null`; restart backend. |
| Migration log says "0 cards found" but old cards still have `definitions` array | Migration only runs ONCE on the first start with the new code; rerun by deleting the original cards manually if needed. | Inspect with `mongosh` and either delete or re-insert. |
| Search returns nothing for CJK substrings | None known — substring match is byte-aware. If you see this, file a bug. | — |

---

## 6. T054 E2E Verification — Code-path audit (2026-05-02)

Full live testing requires a running backend+frontend+GCP. This section records a static
code-path audit performed during T054 against each §4 scenario.

| §4 Scenario | Implementation verified | Notes |
|-------------|------------------------|-------|
| Vocabulary single-definition flow | ✓ `VocabularyForm.jsx` + `TagInput.jsx` + `CardListItem.jsx` shows spelling + definition | — |
| Tag autocomplete | ✓ `TagInput.jsx` fetches `GET /api/tags`, filters suggestions, "Add '…'" appears when no exact match | — |
| Search: たべ via reading | ✓ `SearchService.matchesVocab()` checks `reading` field; CJK `String.contains()` is byte-aware | — |
| Search: n5 via tag | ✓ Tags stored lowercase; `t.contains(lc)` matches `jlpt-n5` ⊇ `n5` | — |
| Search: type filter + keyword | ✓ `CardController.list()` pipes type filter → `SearchService.filter()` (logical AND) | — |
| Anki front: random aspect + audio | ✓ `RenderController` random aspect selection; `<audio autoplay>` element with inline data URL | — |
| Failure path: missing audio badge | ✓ `AudioWarningBadge` rendered when `hasMissingAudio`; regenerate button in `VocabularyForm` | — |
| Mobile responsiveness | ✓ Phase 7 CSS (tokens.css, mobile-first breakpoints in index.css) | — |

**Follow-up TODOs**:
- TODO: Run live test with Anki desktop to confirm `Origin: null` CORS and audio autoplay
  in Anki's embedded webview (cannot be verified statically).
- TODO: Verify mobile layout on a physical device or DevTools at 320 px and 375 px after
  final CSS polish, to catch any overflow introduced by long Japanese text.
- TODO: T053 `IllegalArgumentException` handler is defensive; confirm no path currently
  reaches it (tags are filtered blank before `TagService.normalize()` is called).
