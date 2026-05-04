// VocabularyForm.jsx — controlled form for creating or editing a vocabulary card.
//
// Save is owned by CardFormPage's sticky top bar via the HTML `form="<id>"`
// attribute, so this form no longer renders its own submit button. Sections
// are visually separated by a thin divider that matches the design system.

import { useState } from 'react'
import { regenerateAudio, audioUrl } from '../services/api'
import AudioPlayButton from './AudioPlayButton'
import TagInput from './TagInput'
import WordSearchModal from './WordSearchModal'
import Icon from './Icon'

function VocabularyForm({ formId, initialValue = {}, onSubmit }) {

  const [spelling, setSpelling]         = useState(initialValue.spelling ?? '')
  const [reading, setReading]           = useState(initialValue.reading ?? '')
  const [pitchAccent, setPitchAccent]   = useState(initialValue.pitchAccent ?? '')
  const [wordClass, setWordClass]       = useState(initialValue.wordClass ?? '')
  const [definition, setDefinition]     = useState(initialValue.definition ?? '')
  const [examples, setExamples]         = useState(initialValue.examples ?? [])

  // Parallel skip-flag array stays index-aligned with `examples` at all times.
  const [exampleAudioSkips, setExampleAudioSkips] = useState(() => {
    const incoming = initialValue.exampleAudioSkips ?? []
    const target   = initialValue.examples?.length ?? 0
    return Array.from({ length: target }, (_, i) => incoming[i] === true)
  })

  const [spellingAudioSkip, setSpellingAudioSkip]     = useState(initialValue.spellingAudioSkip === true)
  const [definitionAudioSkip, setDefinitionAudioSkip] = useState(initialValue.definitionAudioSkip === true)
  const [tags, setTags]                               = useState(initialValue.tags ?? [])
  const [hasMissingAudio, setHasMissingAudio]         = useState(initialValue.hasMissingAudio ?? false)
  const [regenStatus, setRegenStatus]                 = useState('')
  const [isSearchOpen, setIsSearchOpen]               = useState(false)

  function addExample() {
    setExamples(prev => [...prev, ''])
    setExampleAudioSkips(prev => [...prev, false])
  }
  function removeExample(i) {
    setExamples(prev => prev.filter((_, idx) => idx !== i))
    setExampleAudioSkips(prev => prev.filter((_, idx) => idx !== i))
  }
  function updateExample(i, value) {
    setExamples(prev => prev.map((s, idx) => (idx === i ? value : s)))
  }
  function toggleExampleSkip(i) {
    setExampleAudioSkips(prev => prev.map((b, idx) => (idx === i ? !b : b)))
  }

  function handleSubmit(e) {
    e.preventDefault()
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
      definition,
      examples: cleanedExamples,
      tags,
      spellingAudioSkip,
      definitionAudioSkip,
      exampleAudioSkips: cleanedSkips,
    })
  }

  async function handleRegenerateAudio() {
    if (!initialValue.id) return
    setRegenStatus('Regenerating…')
    try {
      const updated = await regenerateAudio(initialValue.id)
      setHasMissingAudio(updated.hasMissingAudio ?? false)
      setRegenStatus(updated.hasMissingAudio ? 'Some audio still missing' : 'Done ✓')
    } catch {
      setRegenStatus('Failed — try again')
    }
  }

  function applyAutoFill(payload) {
    if (payload.spelling)    setSpelling(payload.spelling)
    if (payload.reading)     setReading(payload.reading)
    if (payload.pitchAccent) setPitchAccent(payload.pitchAccent)
    setWordClass(payload.wordClass ?? '')
    setDefinition(payload.definition ?? '')
    const nextExamples = payload.examples ?? []
    setExamples(nextExamples)
    setExampleAudioSkips(Array.from({ length: nextExamples.length }, () => false))
  }

  return (
    <form id={formId} className="form-stack" onSubmit={handleSubmit}>

      {/* Lookup is create-mode only — auto-fill should not be the default path
          for editing existing cards. */}
      {!initialValue.id && (
        <div className="lookup-action-row">
          <button
            type="button"
            className="lookup-button"
            onClick={() => setIsSearchOpen(true)}
          >
            <Icon name="bookOpen" size={14} />
            辞書検索
          </button>
        </div>
      )}

      {/* Spelling */}
      <div className="form-section">
        <label className="field-label">
          <span className="field-label__text">Spelling (required)</span>
          <div className="field-control-row">
            <input
              className="field-control"
              value={spelling}
              onChange={e => setSpelling(e.target.value)}
              placeholder="e.g. 見送る"
              required
            />
            {initialValue.id && initialValue.audioStatus?.spelling === 'present' && (
              <AudioPlayButton
                url={audioUrl(initialValue.id, 'spelling')}
                label="play spelling audio"
              />
            )}
          </div>
        </label>
        <label className="skip-audio-toggle">
          <input
            type="checkbox"
            checked={spellingAudioSkip}
            onChange={e => setSpellingAudioSkip(e.target.checked)}
          />
          <span>skip audio for spelling</span>
        </label>
      </div>

      {/* Reading */}
      <div className="form-section">
        <label className="field-label">
          <span className="field-label__text">Reading</span>
          <input
            className="field-control"
            value={reading}
            onChange={e => setReading(e.target.value)}
            placeholder="e.g. みおくる"
          />
        </label>
      </div>

      {/* Pitch accent */}
      <div className="form-section">
        <label className="field-label">
          <span className="field-label__text">Pitch Accent</span>
          <input
            className="field-control"
            value={pitchAccent}
            onChange={e => setPitchAccent(e.target.value)}
            placeholder="e.g. ⓪①②"
          />
        </label>
      </div>

      {/* Word class */}
      <div className="form-section">
        <label className="field-label">
          <span className="field-label__text">词类</span>
          <input
            className="field-control"
            value={wordClass}
            onChange={e => setWordClass(e.target.value)}
            placeholder="e.g. 他動·五段"
          />
        </label>
      </div>

      {/* Definition */}
      <div className="form-section">
        <label className="field-label">
          <span className="field-label__text">Definition (required)</span>
          <div className="field-control-row">
            <input
              className="field-control"
              value={definition}
              onChange={e => setDefinition(e.target.value)}
              placeholder="Enter definition..."
              required
            />
            {initialValue.id && initialValue.audioStatus?.definition === 'present' && (
              <AudioPlayButton
                url={audioUrl(initialValue.id, 'definition')}
                label="play definition audio"
              />
            )}
          </div>
        </label>
        <label className="skip-audio-toggle">
          <input
            type="checkbox"
            checked={definitionAudioSkip}
            onChange={e => setDefinitionAudioSkip(e.target.checked)}
          />
          <span>skip audio for definition</span>
        </label>
      </div>

      {/* Examples */}
      <div className="form-section">
        <fieldset className="examples-fieldset">
          <legend>Examples</legend>
          {examples.map((text, i) => (
            <div key={i} className="example-row">
              <input
                className="field-control"
                value={text}
                onChange={e => updateExample(i, e.target.value)}
                placeholder="例文を入力..."
              />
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
                <span>skip</span>
              </label>
              <button
                type="button"
                className="link-button link-button--inline"
                onClick={() => removeExample(i)}
                aria-label={`remove example ${i + 1}`}
              >
                <Icon name="x" size={14} />
              </button>
            </div>
          ))}
          <button type="button" className="link-button" onClick={addExample}>
            <Icon name="plus" size={14} />
            Add example
          </button>
        </fieldset>
      </div>

      {/* Regenerate audio appears only for cards with missing audio (edit mode). */}
      {hasMissingAudio && initialValue.id && (
        <div className="regen-row">
          <button
            type="button"
            className="warning-button"
            onClick={handleRegenerateAudio}
          >
            <Icon name="warning" size={14} />
            Regenerate audio
          </button>
          {regenStatus && <span className="regen-status">{regenStatus}</span>}
        </div>
      )}

      {/* Tags — last section drops the bottom border. */}
      <div className="form-section form-section--last">
        <label className="field-label">
          <span className="field-label__text">Tags</span>
          <TagInput tags={tags} onChange={setTags} />
        </label>
        <p className="tag-input__hint">
          Press Enter or comma to add · Backspace to remove last
        </p>
      </div>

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
