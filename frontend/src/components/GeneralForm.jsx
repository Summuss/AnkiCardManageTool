// GeneralForm.jsx — form for creating or editing a general (free-form) card.
//
// Save lives in the parent page's sticky top bar; this form just exposes its
// id via the `formId` prop so the external Save button can submit it.

import { useState } from 'react'
import TagInput from './TagInput'

function GeneralForm({ formId, initialValue = {}, onSubmit }) {

  const [content, setContent] = useState(initialValue.content ?? '')
  const [tags, setTags]       = useState(initialValue.tags ?? [])

  function handleSubmit(e) {
    e.preventDefault()
    onSubmit({ type: 'GENERAL', content, tags })
  }

  return (
    <form id={formId} className="form-stack" onSubmit={handleSubmit}>

      {/* Content — required free-form text. */}
      <div className="form-section">
        <label className="field-label">
          <span className="field-label__text">Content (required)</span>
          <textarea
            className="field-control"
            value={content}
            onChange={e => setContent(e.target.value)}
            required
            rows={6}
            placeholder="Enter content..."
          />
        </label>
      </div>

      {/* Tags */}
      <div className="form-section form-section--last">
        <label className="field-label">
          <span className="field-label__text">Tags</span>
          <TagInput tags={tags} onChange={setTags} />
        </label>
        <p className="tag-input__hint">
          Press Enter or comma to add · Backspace to remove last
        </p>
      </div>
    </form>
  )
}

export default GeneralForm
