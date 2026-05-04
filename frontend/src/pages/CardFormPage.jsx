// CardFormPage.jsx — create or edit a card.
//
// The page owns the sticky top bar (Back / title / Delete / Save) and renders
// the matching form below. The Save button uses HTML's `form="card-form"`
// attribute to submit the form even though it lives in a separate sticky bar
// — this keeps both forms (Vocabulary, General) free of bespoke wiring.

import { useState, useEffect } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { getCard, createCard, updateCard, deleteCard } from '../services/api'
import VocabularyForm from '../components/VocabularyForm'
import GeneralForm from '../components/GeneralForm'
import Icon from '../components/Icon'

const FORM_ID = 'card-form'

function CardFormPage() {

  const { id } = useParams()
  const navigate = useNavigate()

  const [card, setCard] = useState(null)
  const [cardType, setCardType] = useState('VOCABULARY')
  const [showDeleteConfirm, setShowDeleteConfirm] = useState(false)

  useEffect(() => {
    if (id) {
      getCard(id).then(data => {
        setCard(data)
        setCardType(data.type)
      })
    }
  }, [id])

  async function handleSubmit(formData) {
    if (id) {
      await updateCard(id, formData)
    } else {
      await createCard(formData)
    }
    navigate('/')
  }

  async function confirmDelete() {
    await deleteCard(id)
    navigate('/')
  }

  if (id && !card) {
    return (
      <>
        <FormTopBar title="Edit Card" onBack={() => navigate('/')} />
        <main className="app-page app-page--form">
          <p className="loading-state">Loading card…</p>
        </main>
      </>
    )
  }

  const initialValue = card ?? {}
  const isEdit = !!id

  let formComponent
  if (cardType === 'GENERAL') {
    formComponent = (
      <GeneralForm
        formId={FORM_ID}
        initialValue={initialValue}
        onSubmit={handleSubmit}
      />
    )
  } else {
    formComponent = (
      <VocabularyForm
        formId={FORM_ID}
        initialValue={initialValue}
        onSubmit={handleSubmit}
      />
    )
  }

  return (
    <>
      {/* Sticky top bar: Back · Title · Delete (edit only) · Save */}
      <FormTopBar
        title={isEdit ? 'Edit Card' : 'New Card'}
        onBack={() => navigate('/')}
      >
        {isEdit && (
          <button
            type="button"
            className="icon-button"
            onClick={() => navigate(`/cards/${id}/preview`)}
            aria-label="Preview card"
            title="Preview"
          >
            <Icon name="eye" size={16} />
          </button>
        )}
        {isEdit && (
          <button
            type="button"
            className="danger-button"
            onClick={() => setShowDeleteConfirm(true)}
          >
            <Icon name="trash" size={14} />
            Delete
          </button>
        )}
        <button type="submit" form={FORM_ID} className="primary-button">
          <Icon name="check" size={14} color="white" />
          Save
        </button>
      </FormTopBar>

      <main className="app-page app-page--form">
        {/* Type selector — only in create mode (edit-mode type is immutable). */}
        {!isEdit && (
          <div className="form-stack form-type-selector">
            <label className="field-label">
              <span className="field-label__text">Card type</span>
              <select
                className="field-control"
                value={cardType}
                onChange={e => setCardType(e.target.value)}
              >
                <option value="VOCABULARY">Vocabulary</option>
                <option value="GENERAL">General</option>
              </select>
            </label>
          </div>
        )}

        {formComponent}
      </main>

      {/* Delete confirmation dialog — gated by danger-button click. */}
      {showDeleteConfirm && (
        <div className="modal-overlay modal-overlay--center" role="dialog" aria-modal="true">
          <div className="modal modal--small" role="document">
            <h2 style={{ fontSize: 17, fontWeight: 600, marginBottom: 8 }}>
              Delete this card?
            </h2>
            <p style={{ fontSize: 14, color: 'var(--color-text-muted)', lineHeight: 1.6, marginBottom: 24 }}>
              This action cannot be undone. The card will be permanently removed.
            </p>
            <div style={{ display: 'flex', gap: 10, justifyContent: 'flex-end' }}>
              <button
                type="button"
                className="secondary-button"
                onClick={() => setShowDeleteConfirm(false)}
              >
                Cancel
              </button>
              <button
                type="button"
                className="danger-button"
                onClick={confirmDelete}
              >
                <Icon name="trash" size={14} />
                Delete
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  )
}

function FormTopBar({ title, onBack, children }) {
  return (
    <div className="form-topbar">
      <div className="form-topbar__inner">
        <button type="button" className="form-topbar__back" onClick={onBack}>
          <Icon name="arrowLeft" size={15} />
          Back
        </button>
        <h1 className="form-topbar__title">{title}</h1>
        {children && <div className="form-topbar__actions">{children}</div>}
      </div>
    </div>
  )
}

export default CardFormPage
