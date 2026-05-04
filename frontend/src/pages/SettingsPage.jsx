// SettingsPage.jsx — in-app Anki Connect settings editor.
//
// Settings are stored by the backend in MongoDB. This page only edits URL, deck,
// and note type names; the sync services pick up saved values on subsequent calls.

import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { getAnkiConnectSettings, saveAnkiConnectSettings } from '../services/api'

function SettingsPage() {

  // Each input is controlled so the save payload is always visible in state.
  const [url, setUrl] = useState('')
  const [deckName, setDeckName] = useState('')
  const [modelName, setModelName] = useState('')

  // status is a compact save/load message near the form actions.
  const [status, setStatus] = useState('Loading…')

  const navigate = useNavigate()

  useEffect(() => {
    getAnkiConnectSettings()
      .then(settings => {
        setUrl(settings.url ?? '')
        setDeckName(settings.deckName ?? '')
        setModelName(settings.modelName ?? '')
        setStatus('')
      })
      .catch(error => setStatus(error.message || 'Failed to load settings'))
  }, [])

  async function handleSubmit(e) {
    e.preventDefault()
    setStatus('Saving…')
    try {
      const saved = await saveAnkiConnectSettings({ url, deckName, modelName })
      setUrl(saved.url ?? '')
      setDeckName(saved.deckName ?? '')
      setModelName(saved.modelName ?? '')
      setStatus('Saved')
    } catch (error) {
      setStatus(error.message || 'Save failed')
    }
  }

  return (
    <main className="app-page app-page--form">
      <header className="page-header">
        <h1 className="page-title">Settings</h1>
      </header>

      {/* Plain controlled form; validation errors are returned by the backend. */}
      <form className="form-stack settings-form" onSubmit={handleSubmit}>
        <label className="field-label">
          <span className="field-label__text">Anki Connect URL</span>
          <input className="field-control" value={url} onChange={e => setUrl(e.target.value)} required />
        </label>

        <label className="field-label">
          <span className="field-label__text">Deck name</span>
          <input className="field-control" value={deckName} onChange={e => setDeckName(e.target.value)} required />
        </label>

        <label className="field-label">
          <span className="field-label__text">Note type</span>
          <input className="field-control" value={modelName} onChange={e => setModelName(e.target.value)} required />
        </label>

        <div className="form-actions">
          <button className="primary-button" type="submit">Save</button>
          <button type="button" onClick={() => navigate('/')}>Back</button>
          {status && <span className="settings-status">{status}</span>}
        </div>
      </form>
    </main>
  )
}

export default SettingsPage
