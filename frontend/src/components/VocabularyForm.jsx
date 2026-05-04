// VocabularyForm.jsx — controlled form for creating or editing a vocabulary card.
//
// Props:
//   initialValue  — object pre-populating the fields; defaults to {} for create mode.
//                   Shape: { spelling, reading, pitchAccent, wordClass, definition, examples[], tags[],
//                            hasMissingAudio, id,
//                            spellingAudioSkip, definitionAudioSkip, exampleAudioSkips[] }
//                   Note: v2 API uses singular "definition" (string), not "definitions" (array).
//   onSubmit      — callback called with the assembled card data object when the form is saved.
//                   The parent page (CardFormPage) is responsible for the actual API call.
//
// Feature 003 (US1) adds three "skip audio" checkboxes:
//   - one next to spelling
//   - one next to definition
//   - one next to EACH example
// When checked, the backend never calls TTS for that aspect and clears any prior audio
// on save. The reading field has no skip checkbox because reading reuses spelling's audio
// in the next phase (US3) — for now, reading audio still works as-is.

import { useState } from 'react'
import { regenerateAudio, audioUrl } from '../services/api'
import AudioPlayButton from './AudioPlayButton'
import TagInput from './TagInput'
import WordSearchModal from './WordSearchModal'

function VocabularyForm({ initialValue = {}, onSubmit }) {

  // spelling — the word in kanji/kana (required by the backend, FR-001).
  const [spelling, setSpelling] = useState(initialValue.spelling ?? '')

  // reading — hiragana/katakana pronunciation (optional).
  const [reading, setReading] = useState(initialValue.reading ?? '')

  // pitchAccent — pitch pattern notation, e.g. "0" or "2" (optional).
  const [pitchAccent, setPitchAccent] = useState(initialValue.pitchAccent ?? '')

  // wordClass — optional part-of-speech label filled from Moji's bracketed excerpt token.
  const [wordClass, setWordClass] = useState(initialValue.wordClass ?? '')

  // definition — a single meaning string (required, per FR-001).
  // Each card holds exactly one definition; multiple meanings for the same word
  // are stored as separate VocabularyCard instances to sharpen spaced-repetition recall.
  const [definition, setDefinition] = useState(initialValue.definition ?? '')

  // examples — array of sentence strings, one entry per row in the form below.
  // Replaces the previous single textarea so each example can carry its own skip flag.
  const [examples, setExamples] = useState(initialValue.examples ?? [])

  // exampleAudioSkips — parallel boolean array. exampleAudioSkips[i] controls whether
  // TTS is run for examples[i]. Padded with `false` (audio enabled) so the array length
  // always matches examples.length even when initialValue carries a shorter list.
  const [exampleAudioSkips, setExampleAudioSkips] = useState(() => {
    const incoming = initialValue.exampleAudioSkips ?? []
    const target  = initialValue.examples?.length ?? 0
    // Pad the shorter list with `false`; truncate if longer.
    return Array.from({ length: target }, (_, i) => incoming[i] === true)
  })

  // Per-aspect skip flags for spelling and definition. Default OFF (audio enabled).
  const [spellingAudioSkip, setSpellingAudioSkip] = useState(initialValue.spellingAudioSkip === true)
  const [definitionAudioSkip, setDefinitionAudioSkip] = useState(initialValue.definitionAudioSkip === true)

  // tags — array of normalised tag strings attached to this card.
  // The backend normalises (lowercase+trim) on save; the form sends them as-is.
  const [tags, setTags] = useState(initialValue.tags ?? [])

  // hasMissingAudio — tracks the current missing-audio state so the "Regenerate audio"
  // button can appear immediately after the card loads or after a regeneration attempt.
  const [hasMissingAudio, setHasMissingAudio] = useState(
    initialValue.hasMissingAudio ?? false
  )

  // regenStatus — feedback text shown next to the regenerate button ("Regenerating…" / "Done").
  const [regenStatus, setRegenStatus] = useState('')

  // isSearchOpen — controls the Moji dictionary lookup modal in create mode.
  const [isSearchOpen, setIsSearchOpen] = useState(false)

  // --- Helpers for the parallel examples + skip arrays.
  // The form is responsible for keeping examples.length === exampleAudioSkips.length
  // at all times so the backend can rely on positional alignment (FR-007a).

  // Append a new empty example with skip = false.
  function addExample() {
    setExamples(prev => [...prev, ''])
    setExampleAudioSkips(prev => [...prev, false])
  }

  // Remove the example (and its skip flag) at index i. Both arrays stay aligned.
  function removeExample(i) {
    setExamples(prev => prev.filter((_, idx) => idx !== i))
    setExampleAudioSkips(prev => prev.filter((_, idx) => idx !== i))
  }

  // Update a single example's text by index without touching its skip flag.
  function updateExample(i, value) {
    setExamples(prev => prev.map((s, idx) => (idx === i ? value : s)))
  }

  // Toggle the skip flag for a single example by index.
  function toggleExampleSkip(i) {
    setExampleAudioSkips(prev => prev.map((b, idx) => (idx === i ? !b : b)))
  }

  // handleSubmit prevents the native browser form submission (which would reload the page),
  // assembles a plain object from state, and passes it up to the parent via onSubmit.
  function handleSubmit(e) {
    e.preventDefault()
    // Drop any examples whose text is blank — and drop the matching skip flag at the same index
    // so the two arrays stay aligned when the backend validates them.
    const cleanedExamples = []
    const cleanedSkips    = []
    examples.forEach((s, i) => {
      if (s.trim() !== '') {
        cleanedExamples.push(s)
        cleanedSkips.push(exampleAudioSkips[i] === true)
      }
    })
    onSubmit({
      type: 'VOCABULARY',
      spelling,
      reading,
      pitchAccent,
      wordClass,
      // v2 API contract: singular "definition" string, not the former "definitions" array.
      definition,
      examples: cleanedExamples,
      tags,
      // Feature 003: skip-audio flags. Reading has none — it shares spelling audio (US3).
      spellingAudioSkip,
      definitionAudioSkip,
      exampleAudioSkips: cleanedSkips,
    })
  }

  // handleRegenerateAudio calls POST /api/cards/{id}/regenerate-audio and updates
  // hasMissingAudio so the button hides once all audio has been generated.
  // Only available when editing an existing card (initialValue.id must be present).
  async function handleRegenerateAudio() {
    if (!initialValue.id) return
    setRegenStatus('Regenerating…')
    try {
      const updated = await regenerateAudio(initialValue.id)
      // Reflect the new audio status from the response without a full page reload.
      setHasMissingAudio(updated.hasMissingAudio ?? false)
      setRegenStatus(updated.hasMissingAudio ? 'Some audio still missing' : 'Done ✓')
    } catch {
      setRegenStatus('Failed — try again')
    }
  }

  // applyAutoFill receives the selected Moji definition payload and writes it
  // into the same controlled fields a user can edit by hand. Empty optional
  // reading / pitch accent values are ignored so existing text is not erased
  // just because Moji omitted that field.
  function applyAutoFill(payload) {
    if (payload.spelling) setSpelling(payload.spelling)
    if (payload.reading) setReading(payload.reading)
    if (payload.pitchAccent) setPitchAccent(payload.pitchAccent)
    setWordClass(payload.wordClass ?? '')
    setDefinition(payload.definition ?? '')
    const nextExamples = payload.examples ?? []
    setExamples(nextExamples)
    setExampleAudioSkips(Array.from({ length: nextExamples.length }, () => false))
  }

  return (
    // Each input is "controlled": its value always reflects state, and every
    // keystroke calls the matching setter so React stays in sync with what the user types.
    <form className="form-stack" onSubmit={handleSubmit}>

      {/* Dictionary lookup is create-mode only. Edit mode keeps existing cards stable;
          users can still manually edit any field after auto-fill. */}
      {!initialValue.id && (
        <div className="lookup-action-row">
          <button type="button" className="secondary-button" onClick={() => setIsSearchOpen(true)}>
            検索
          </button>
        </div>
      )}

      {/* spelling is required — the backend returns 400 if blank.
          The skip-audio checkbox sits below the input so the form is keyboard-friendly.
          The ▶ play button (US2) appears inline next to the input only when the loaded
          card already has stored spelling audio (audioStatus.spelling === "present"). */}
      <label className="field-label">
        <span className="field-label__text">Spelling (required)</span>
        <div className="field-control-row">
          <input
            className="field-control"
            value={spelling}
            onChange={e => setSpelling(e.target.value)}
            required
          />
          {initialValue.id && initialValue.audioStatus?.spelling === 'present' && (
            <AudioPlayButton
              url={audioUrl(initialValue.id, 'spelling')}
              label="play spelling audio"
            />
          )}
        </div>
        <label className="skip-audio-toggle">
          <input
            type="checkbox"
            checked={spellingAudioSkip}
            onChange={e => setSpellingAudioSkip(e.target.checked)}
          />
          <span>skip audio for spelling</span>
        </label>
      </label>

      {/* reading — hiragana or katakana pronunciation. No skip checkbox; reading
          shares spelling audio (US3 — feature 003). */}
      <label className="field-label">
        <span className="field-label__text">Reading</span>
        <input
          className="field-control"
          value={reading}
          onChange={e => setReading(e.target.value)}
        />
      </label>

      {/* pitchAccent — optional pitch-accent pattern number */}
      <label className="field-label">
        <span className="field-label__text">Pitch Accent</span>
        <input
          className="field-control"
          value={pitchAccent}
          onChange={e => setPitchAccent(e.target.value)}
        />
      </label>

      {/* wordClass — optional and editable; lookup auto-fill only provides a starting value. */}
      <label className="field-label">
        <span className="field-label__text">词类</span>
        <input
          className="field-control"
          value={wordClass}
          onChange={e => setWordClass(e.target.value)}
        />
      </label>

      {/* definition — a single text input, not a textarea.
          One definition per card is the enforced data model (FR-001). */}
      <label className="field-label">
        <span className="field-label__text">Definition (required)</span>
        <div className="field-control-row">
          <input
            className="field-control"
            value={definition}
            onChange={e => setDefinition(e.target.value)}
            required
          />
          {initialValue.id && initialValue.audioStatus?.definition === 'present' && (
            <AudioPlayButton
              url={audioUrl(initialValue.id, 'definition')}
              label="play definition audio"
            />
          )}
        </div>
        <label className="skip-audio-toggle">
          <input
            type="checkbox"
            checked={definitionAudioSkip}
            onChange={e => setDefinitionAudioSkip(e.target.checked)}
          />
          <span>skip audio for definition</span>
        </label>
      </label>

      {/* examples — one row per example sentence. Each row has its own text input,
          its own skip-audio checkbox, and a remove button. The "Add example" button
          appends a fresh empty row.
          Replaces the old textarea so per-example skip flags are positional with
          the example list (FR-007a). */}
      <fieldset className="examples-fieldset">
        <legend className="field-label__text">Examples</legend>

        {examples.map((text, i) => (
          // The index is acceptable as a key here because rows are append-only on add
          // and we always remove an index together with its skip flag, so positional
          // identity is stable enough for this small list.
          <div key={i} className="example-row">
            <input
              className="field-control"
              value={text}
              onChange={e => updateExample(i, e.target.value)}
              placeholder={`example ${i + 1}`}
            />
            {/* Per-example play button (US2). Only render when the loaded card has stored
                audio for THIS example index. New examples added in the form session have
                no audio status yet, so no play button appears until the next save. */}
            {initialValue.id && initialValue.audioStatus?.examples?.[i] === 'present' && (
              <AudioPlayButton
                url={audioUrl(initialValue.id, `example/${i}`)}
                label={`play example ${i + 1} audio`}
              />
            )}
            <label className="skip-audio-toggle">
              <input
                type="checkbox"
                checked={exampleAudioSkips[i] === true}
                onChange={() => toggleExampleSkip(i)}
              />
              <span>skip audio</span>
            </label>
            <button
              type="button"
              className="link-button"
              onClick={() => removeExample(i)}
              aria-label={`remove example ${i + 1}`}
            >
              remove
            </button>
          </div>
        ))}

        <button type="button" className="link-button" onClick={addExample}>
          + Add example
        </button>
      </fieldset>

      {/* Tags — chip combobox for attaching zero or more tags to this card.
          TagInput fetches existing suggestions on mount and lets the user create new tags. */}
      <label className="field-label">
        <span className="field-label__text">Tags</span>
        <TagInput tags={tags} onChange={setTags} />
      </label>

      {/* Regenerate audio button — only shown when the loaded card has missing audio.
          Clicking calls the regenerate-audio API and updates hasMissingAudio from the response.
          The button is hidden in create mode (no id) because there is no card to regenerate for yet. */}
      {hasMissingAudio && initialValue.id && (
        <div className="regen-row">
          <button
            className="warning-button"
            type="button"
            onClick={handleRegenerateAudio}
          >
            ⚠ Regenerate audio
          </button>
          {/* Status feedback — shown while the request is in flight and after completion. */}
          {regenStatus && (
            <span className="regen-status">{regenStatus}</span>
          )}
        </div>
      )}

      <button className="primary-button" type="submit">Save</button>

      {/* WordSearchModal owns search/detail/confirm state and reports a plain
          payload back here when the user picks a definition. */}
      {isSearchOpen && (
        <WordSearchModal
          onClose={() => setIsSearchOpen(false)}
          onApply={applyAutoFill}
          formSnapshot={{ spelling, reading, pitchAccent, wordClass, definition, examples }}
        />
      )}
    </form>
  )
}

export default VocabularyForm
