// SettingsPage.jsx — in-app Anki Connect settings editor.
//
// Wrapped in the same sticky-top-bar pattern as CardFormPage so all secondary
// pages share a single visual frame.

import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getAnkiConnectSettings, saveAnkiConnectSettings } from '../services/api'
import Icon from '../components/Icon'

const FIELDS = [
  { key: 'url',       label: 'Anki Connect URL', placeholder: 'http://localhost:8765' },
  { key: 'deckName',  label: 'Deck name',         placeholder: 'Default' },
  { key: 'modelName', label: 'Note type',         placeholder: 'Basic' },
]

function SettingsPage() {

  const [values, setValues] = useState({ url: '', deckName: '', modelName: '' })
  const [status, setStatus] = useState('Loading…')

  const navigate = useNavigate()

  useEffect(() => {
    getAnkiConnectSettings()
      .then(settings => {
        setValues({
          url:       settings.url       ?? '',
          deckName:  settings.deckName  ?? '',
          modelName: settings.modelName ?? '',
        })
        setStatus('')
      })
      .catch(error => setStatus(error.message || 'Failed to load settings'))
  }, [])

  function setField(key, val) {
    setValues(prev => ({ ...prev, [key]: val }))
  }

  async function handleSubmit(e) {
    e.preventDefault()
    setStatus('Saving…')
    try {
      const saved = await saveAnkiConnectSettings(values)
      setValues({
        url:       saved.url       ?? '',
        deckName:  saved.deckName  ?? '',
        modelName: saved.modelName ?? '',
      })
      setStatus('Saved')
    } catch (error) {
      setStatus(error.message || 'Save failed')
    }
  }

  return (
    <>
      <div className="form-topbar">
        <div className="form-topbar__inner">
          <button
            type="button"
            className="form-topbar__back"
            onClick={() => navigate('/')}
          >
            <Icon name="arrowLeft" size={15} />
            Back
          </button>
          <h1 className="form-topbar__title">Settings</h1>
        </div>
      </div>

      <main className="app-page app-page--form">
        <form onSubmit={handleSubmit}>
          {/* All three settings live in a single rounded surface card so they
              feel related rather than as three loose form rows. */}
          <div className="settings-card">
            {FIELDS.map(f => (
              <div key={f.key} className="settings-row">
                <label className="field-label">
                  <span className="field-label__text">{f.label}</span>
                  <input
                    className="field-control"
                    value={values[f.key]}
                    onChange={e => setField(f.key, e.target.value)}
                    placeholder={f.placeholder}
                    required
                  />
                </label>
              </div>
            ))}
          </div>

          <div className="settings-actions">
            <button type="submit" className="primary-button">
              {status === 'Saved' ? (
                <>
                  <Icon name="check" size={14} color="white" />
                  Saved
                </>
              ) : (
                'Save settings'
              )}
            </button>
            <button
              type="button"
              className="secondary-button"
              onClick={() => navigate('/')}
            >
              Cancel
            </button>
            {status && status !== 'Saved' && (
              <span className="settings-status">{status}</span>
            )}
          </div>
        </form>
      </main>
    </>
  )
}

export default SettingsPage
