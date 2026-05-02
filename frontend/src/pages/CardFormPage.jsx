// CardFormPage.jsx — create a new card or edit an existing one.
//
// Mode detection:
//   The URL /cards/new has no :id → create mode.
//   The URL /cards/:id/edit has an id   → edit mode.
//   useParams() reads :id from the URL so we never need to pass mode as a prop.
//
// Data flow:
//   Create mode: user picks a type; the matching form starts empty; submit calls api.createCard.
//   Edit mode:   useEffect fetches the card; the type is read from the card and the matching
//                form is pre-filled; submit calls api.updateCard.
//   In both cases, after save the user is sent back to /.
//
// Type-dispatch logic (added in T029, US2):
//   A `cardType` state variable tracks which form to show.
//   In create mode: a dropdown lets the user choose the type before filling the form.
//   In edit mode:   the type is fixed by the loaded card; the dropdown is hidden because
//                   changing a card's type would require delete + recreate (per data model spec).
//   The `selectedForm` variable maps the current type to the correct form component.

import { useState, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { getCard, createCard, updateCard, deleteCard } from '../services/api'
import VocabularyForm from '../components/VocabularyForm'
import GeneralForm from '../components/GeneralForm'

function CardFormPage() {

  // id comes from the URL parameter :id; it is undefined on the /cards/new route
  const { id } = useParams()

  // useNavigate gives us a function to go back to the list page after an action
  const navigate = useNavigate()

  // card holds the fetched card data in edit mode, or null in create mode
  const [card, setCard] = useState(null)

  // cardType tracks the selected type so we know which form component to render.
  // In create mode the user can change this; in edit mode it comes from the loaded card.
  const [cardType, setCardType] = useState('VOCABULARY')

  // In edit mode, fetch the existing card so we can pre-fill the form fields.
  // We also sync cardType to the loaded card's type so the correct form renders.
  useEffect(() => {
    if (id) {
      getCard(id).then(data => {
        setCard(data)
        // Lock the form to the card's existing type
        setCardType(data.type)
      })
    }
  }, [id])

  // handleSubmit is passed to whichever form is rendered as the onSubmit prop.
  // The form calls it with the assembled data object; we decide create vs update here.
  async function handleSubmit(formData) {
    if (id) {
      // Edit mode: send updated fields to the backend
      await updateCard(id, formData)
    } else {
      // Create mode: send new card data to the backend
      await createCard(formData)
    }
    // In both cases, go back to the card list after saving
    navigate('/')
  }

  // handleDelete is only accessible in edit mode (the button is hidden in create mode).
  // Asks for confirmation before permanently removing the card.
  async function handleDelete() {
    if (window.confirm('Delete this card? This cannot be undone.')) {
      await deleteCard(id)
      navigate('/')
    }
  }

  // In edit mode we wait for the card to load before showing the form so that
  // the form receives the correct initialValue (not an empty object).
  if (id && !card) {
    return <p className="loading-state">Loading card…</p>
  }

  // Map the current card type to the matching form component and pass initialValue.
  // In create mode initialValue is {} (empty form). In edit mode it is the loaded card.
  const initialValue = card ?? {}
  let formComponent
  if (cardType === 'GENERAL') {
    formComponent = <GeneralForm initialValue={initialValue} onSubmit={handleSubmit} />
  } else {
    formComponent = <VocabularyForm initialValue={initialValue} onSubmit={handleSubmit} />
  }

  return (
    <main className="app-page app-page--form">
      {/* Title reflects current mode */}
      <header className="page-header">
        <h1 className="page-title">{id ? 'Edit Card' : 'New Card'}</h1>
      </header>

      {/* Type selector — only shown in create mode.
          In edit mode the type is immutable; the user must delete and recreate
          the card if a type change is needed (per data model spec). */}
      {!id && (
        <div className="form-stack form-type-selector">
          <label className="field-label">
            <span className="field-label__text">Card type</span>
            <select className="field-control" value={cardType} onChange={e => setCardType(e.target.value)}>
              <option value="VOCABULARY">Vocabulary</option>
              <option value="GENERAL">General</option>
            </select>
          </label>
        </div>
      )}

      {/* Render the form matching the selected or loaded type */}
      {formComponent}

      {/* Action buttons below the form */}
      <div className="form-actions">

        {/* Cancel goes back to the list without saving */}
        <button onClick={() => navigate('/')}>Cancel</button>

        {/* Delete is only shown in edit mode — type is immutable so we delete+recreate
            if the user needs to change a card's type (per the data model spec). */}
        {id && (
          <button className="danger-button" onClick={handleDelete}>
            Delete Card
          </button>
        )}
      </div>
    </main>
  )
}

export default CardFormPage
