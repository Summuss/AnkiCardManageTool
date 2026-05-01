// VocabularyForm.jsx — a controlled form for creating or editing a vocabulary card.
//
// Props:
//   initialValue  — object pre-populating the fields; defaults to empty for create mode.
//                   Shape: { spelling, reading, pitchAccent, definitions[], examples[] }
//   onSubmit      — callback called with the assembled card data object when the form is saved.
//                   The parent page is responsible for the actual API call.

import { useState } from 'react'

function VocabularyForm({ initialValue = {}, onSubmit }) {

  // spelling — the word written in kanji/kana (required by the backend)
  const [spelling, setSpelling] = useState(initialValue.spelling ?? '')

  // reading — hiragana/katakana pronunciation (optional)
  const [reading, setReading] = useState(initialValue.reading ?? '')

  // pitchAccent — pitch pattern notation such as "0" or "2" (optional)
  const [pitchAccent, setPitchAccent] = useState(initialValue.pitchAccent ?? '')

  // definitionsText — a single textarea string; one definition per line.
  // We join the array from the backend into a newline-separated string on load
  // and split it back into an array on submit.
  const [definitionsText, setDefinitionsText] = useState(
    (initialValue.definitions ?? []).join('\n')
  )

  // examplesText — same textarea pattern as definitions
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
      // split textarea by newline, discard blank lines
      definitions: definitionsText.split('\n').filter(s => s.trim() !== ''),
      examples: examplesText.split('\n').filter(s => s.trim() !== ''),
    })
  }

  return (
    // Each input is "controlled": its value always reflects state, and every
    // keystroke calls the matching setter so React stays in sync.
    <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem', maxWidth: '480px' }}>

      {/* spelling is required — the backend rejects blank values */}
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

      {/* pitchAccent — optional pitch pattern */}
      <label>
        Pitch Accent
        <input
          value={pitchAccent}
          onChange={e => setPitchAccent(e.target.value)}
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      {/* definitions textarea — user types one meaning per line */}
      <label>
        Definitions (one per line)
        <textarea
          value={definitionsText}
          onChange={e => setDefinitionsText(e.target.value)}
          rows={4}
          style={{ display: 'block', width: '100%' }}
        />
      </label>

      {/* examples textarea — user types one example sentence per line */}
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
