// VocabularyForm.jsx — controlled form for creating or editing a vocabulary card.
//
// Props:
//   initialValue  — object pre-populating the fields; defaults to {} for create mode.
//                   Shape: { spelling, reading, pitchAccent, definition, examples[] }
//                   Note: v2 API uses singular "definition" (string), not "definitions" (array).
//   onSubmit      — callback called with the assembled card data object when the form is saved.
//                   The parent page (CardFormPage) is responsible for the actual API call.

import { useState } from 'react'

function VocabularyForm({ initialValue = {}, onSubmit }) {

  // spelling — the word in kanji/kana (required by the backend, FR-001).
  const [spelling, setSpelling] = useState(initialValue.spelling ?? '')

  // reading — hiragana/katakana pronunciation (optional).
  const [reading, setReading] = useState(initialValue.reading ?? '')

  // pitchAccent — pitch pattern notation, e.g. "0" or "2" (optional).
  const [pitchAccent, setPitchAccent] = useState(initialValue.pitchAccent ?? '')

  // definition — a single meaning string (required, per FR-001).
  // Each card holds exactly one definition; multiple meanings for the same word
  // are stored as separate VocabularyCard instances to sharpen spaced-repetition recall.
  const [definition, setDefinition] = useState(initialValue.definition ?? '')

  // examplesText — one example sentence per line.
  // We join the backend array into a newline-separated string on load
  // and split it back into an array on submit.
  const [examplesText, setExamplesText] = useState(
    (initialValue.examples ?? []).join('\n')
  )

  // handleSubmit prevents the native browser form submission (which would reload the page),
  // assembles a plain object from state, and passes it up to the parent via onSubmit.
  function handleSubmit(e) {
    e.preventDefault()
    onSubmit({
      type: 'VOCABULARY',
      spelling,
      reading,
      pitchAccent,
      // v2 API contract: singular "definition" string, not the former "definitions" array.
      definition,
      // split textarea by newline, discard blank lines
      examples: examplesText.split('\n').filter(s => s.trim() !== ''),
    })
  }

  return (
    // Each input is "controlled": its value always reflects state, and every
    // keystroke calls the matching setter so React stays in sync with what the user types.
    <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem', maxWidth: '480px' }}>

      {/* spelling is required — the backend returns 400 if blank */}
      <label>
        Spelling (required)
        <input
          value={spelling}
          onChange={e => setSpelling(e.target.value)}
          required
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      {/* reading — hiragana or katakana pronunciation */}
      <label>
        Reading
        <input
          value={reading}
          onChange={e => setReading(e.target.value)}
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      {/* pitchAccent — optional pitch-accent pattern number */}
      <label>
        Pitch Accent
        <input
          value={pitchAccent}
          onChange={e => setPitchAccent(e.target.value)}
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      {/* definition — a single text input, not a textarea.
          One definition per card is the enforced data model (FR-001).
          Create separate cards for words with multiple meanings. */}
      <label>
        Definition (required)
        <input
          value={definition}
          onChange={e => setDefinition(e.target.value)}
          required
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      {/* examples — user types one example sentence per line */}
      <label>
        Examples (one per line)
        <textarea
          value={examplesText}
          onChange={e => setExamplesText(e.target.value)}
          rows={4}
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      <button type="submit">Save</button>
    </form>
  )
}

export default VocabularyForm
