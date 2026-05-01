// CardFormPage.jsx — create a new card or edit an existing one.
//
// Mode detection:
//   The URL /cards/new has no :id → create mode.
//   The URL /cards/:id/edit has an id   → edit mode.
//   useParams() reads :id from the URL so we never need to pass mode as a prop.
//
// Data flow:
//   Create mode: VocabularyForm starts empty; submit calls api.createCard, then navigates to /.
//   Edit mode:   useEffect fetches the card; VocabularyForm is pre-filled; submit calls
//                api.updateCard, then navigates to /.
//
// Note: type selection will be added in T029 (US2). For now this page always
// renders VocabularyForm. In edit mode the type is already fixed on the card.

import { useState, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { getCard, createCard, updateCard, deleteCard } from '../services/api'
import VocabularyForm from '../components/VocabularyForm'

function CardFormPage() {

  // id comes from the URL parameter :id; it is undefined on the /cards/new route
  const { id } = useParams()

  // useNavigate gives us a function to go back to the list page after an action
  const navigate = useNavigate()

  // card holds the fetched card data in edit mode, or null in create mode.
  // VocabularyForm receives this as initialValue once it's loaded.
  const [card, setCard] = useState(null)

  // In edit mode, fetch the existing card so we can pre-fill the form fields.
  // The effect depends on `id` — if the user navigates from one edit URL to another
  // (rare but possible), the effect re-runs and loads the new card.
  useEffect(() => {
    if (id) {
      getCard(id).then(setCard)
    }
  }, [id])

  // handleSubmit is passed to VocabularyForm as the onSubmit prop.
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
  // VocabularyForm receives the correct initialValue (not an empty object).
  if (id && !card) {
    return <p>Loading card…</p>
  }

  return (
    <div>
      {/* Title reflects current mode */}
      <h1>{id ? 'Edit Card' : 'New Card'}</h1>

      {/* VocabularyForm handles all field input and calls handleSubmit on save.
          T029 (US2) will add a card-type selector here for create mode. */}
      <VocabularyForm
        initialValue={card ?? {}}
        onSubmit={handleSubmit}
      />

      {/* Action buttons below the form */}
      <div style={{ marginTop: '1rem', display: 'flex', gap: '0.75rem' }}>

        {/* Cancel goes back to the list without saving */}
        <button onClick={() => navigate('/')}>Cancel</button>

        {/* Delete is only shown in edit mode — type is immutable so we delete+recreate
            if the user needs to change a card's type (per the data model spec). */}
        {id && (
          <button onClick={handleDelete} style={{ color: 'red' }}>
            Delete Card
          </button>
        )}
      </div>
    </div>
  )
}

export default CardFormPage
