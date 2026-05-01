// GeneralForm.jsx — form for creating or editing a general card.
//
// A general card has a single field: content (free-form text).
//
// Props:
//   initialValue — object pre-populated with the card's current data (or {} for create)
//   onSubmit     — called with the assembled form data when the user clicks Save

import { useState } from 'react'

function GeneralForm({ initialValue, onSubmit }) {

  // content holds the text the user types in the textarea
  const [content, setContent] = useState(initialValue.content ?? '')

  // handleSubmit gathers the field values and passes them to the parent page.
  // The type field tells the backend which subclass to instantiate.
  function handleSubmit(e) {
    e.preventDefault()
    onSubmit({ type: 'GENERAL', content })
  }

  return (
    <form onSubmit={handleSubmit}>

      {/* Content field — required; the only field on a general card */}
      <div style={{ marginBottom: '1rem' }}>
        <label>
          Content *
          <br />
          {/* textarea lets the user write multi-line notes */}
          <textarea
            value={content}
            onChange={e => setContent(e.target.value)}
            required
            rows={6}
            style={{ width: '100%', marginTop: '0.25rem' }}
          />
        </label>
      </div>

      {/* Save button submits the form */}
      <button type="submit">Save</button>
    </form>
  )
}

export default GeneralForm
