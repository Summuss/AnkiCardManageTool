// GeneralForm.jsx — form for creating or editing a general card.
//
// A general card has a single field: content (free-form text).
//
// Props:
//   initialValue — object pre-populated with the card's current data (or {} for create)
//   onSubmit     — called with the assembled form data when the user clicks Save

import { useState } from 'react'
import TagInput from './TagInput'

function GeneralForm({ initialValue = {}, onSubmit }) {

  // content holds the text the user types in the textarea
  const [content, setContent] = useState(initialValue.content ?? '')

  // tags — array of normalised tag strings attached to this card.
  // Pre-populated from initialValue.tags when editing an existing card.
  const [tags, setTags] = useState(initialValue.tags ?? [])

  // handleSubmit gathers the field values and passes them to the parent page.
  // The type field tells the backend which subclass to instantiate.
  function handleSubmit(e) {
    e.preventDefault()
    onSubmit({ type: 'GENERAL', content, tags })
  }

  return (
    <form className="form-stack" onSubmit={handleSubmit}>

      {/* Content field — required; the only field on a general card */}
      <label className="field-label">
        <span className="field-label__text">Content *</span>
        {/* textarea lets the user write multi-line notes */}
        <textarea
          className="field-control"
          value={content}
          onChange={e => setContent(e.target.value)}
          required
          rows={6}
        />
      </label>

      {/* Tags — chip combobox for attaching zero or more tags to this card.
          TagInput fetches existing suggestions on mount and lets the user create new tags. */}
      <label className="field-label">
        <span className="field-label__text">Tags</span>
        <TagInput tags={tags} onChange={setTags} />
      </label>

      {/* Save button submits the form */}
      <button className="primary-button" type="submit">Save</button>
    </form>
  )
}

export default GeneralForm
