// CardPreviewPage.jsx — previews how a card will render inside Anki by embedding
// the actual backend render endpoints (/render/{id}/front and /render/{id}/back)
// in iframes, so the preview is always pixel-accurate with the real card.
//
// Views:
//   Side-by-side — front and back iframes side by side
//   Single        — one iframe at a time; toggle between Front / Back
//
// The front endpoint randomly picks an aspect each load; a reload button lets
// the user cycle through aspect variants without leaving the page.

import { useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { renderUrl } from '../services/api'
import Icon from '../components/Icon'

function CardPreviewPage() {

  const { id } = useParams()
  const navigate = useNavigate()

  const [viewMode, setViewMode]   = useState('sideBySide') // 'sideBySide' | 'single'
  const [activeFace, setActiveFace] = useState('front')    // 'front' | 'back'
  const [frontKey, setFrontKey]   = useState(0)            // increment to reload front

  const frontSrc = `${renderUrl(id, 'front')}?_=${frontKey}`
  const backSrc  = renderUrl(id, 'back')

  return (
    <div className="card-preview-page">
      <PreviewTopBar
        onBack={() => navigate('/')}
        onEdit={() => navigate(`/cards/${id}/edit`)}
      />

      {/* Header row */}
      <div className="card-preview-header">
        <div>
          <p className="card-preview-eyebrow">Anki Card Render</p>
          <h1 className="card-preview-title">
            {viewMode === 'sideBySide'
              ? 'Front & Back Preview'
              : activeFace === 'front' ? 'Front · 問題' : 'Back · 答え'}
          </h1>
        </div>

        {/* Controls */}
        <div style={{ display: 'flex', gap: 8, alignItems: 'center', flexWrap: 'wrap' }}>
          {/* Side-by-side / Single toggle */}
          <div style={{ display: 'flex', border: '1.5px solid var(--color-border)', borderRadius: 999, overflow: 'hidden' }}>
            {[
              { key: 'sideBySide', label: 'Side-by-side' },
              { key: 'single',     label: 'Single' },
            ].map(v => (
              <button
                key={v.key}
                type="button"
                onClick={() => setViewMode(v.key)}
                style={{
                  padding: '6px 14px',
                  border: 'none',
                  background: viewMode === v.key ? 'var(--color-primary)' : 'transparent',
                  color: viewMode === v.key ? '#fff' : 'var(--color-text-muted)',
                  fontSize: 12,
                  fontWeight: 600,
                  fontFamily: 'inherit',
                  cursor: 'pointer',
                  transition: 'all var(--transition)',
                }}
              >
                {v.label}
              </button>
            ))}
          </div>

          {/* Reload front — re-picks a random aspect */}
          <button
            type="button"
            className="icon-button"
            onClick={() => setFrontKey(k => k + 1)}
            title="Reload front (re-picks aspect)"
          >
            <Icon name="refresh" size={14} />
          </button>
        </div>
      </div>

      {/* ── Side-by-side view ── */}
      {viewMode === 'sideBySide' && (
        <div className="card-preview-grid">
          <div>
            <FaceLabel dot>Front · 問題</FaceLabel>
            <iframe
              key={frontKey}
              src={frontSrc}
              className="render-frame"
              title="Front"
            />
          </div>
          <div>
            <FaceLabel>Back · 答え</FaceLabel>
            <iframe
              src={backSrc}
              className="render-frame"
              title="Back"
            />
          </div>
        </div>
      )}

      {/* ── Single view ── */}
      {viewMode === 'single' && (
        <div className="card-preview-single">
          <div style={{ display: 'flex', justifyContent: 'center', gap: 8, marginBottom: 14 }}>
            {[
              { key: 'front', label: 'Front · 問題' },
              { key: 'back',  label: 'Back · 答え'  },
            ].map(f => (
              <button
                key={f.key}
                type="button"
                onClick={() => setActiveFace(f.key)}
                style={{
                  padding: '7px 18px',
                  border: `1.5px solid ${activeFace === f.key ? 'var(--color-primary)' : 'var(--color-border)'}`,
                  borderRadius: 999,
                  background: activeFace === f.key ? 'var(--color-primary)' : 'transparent',
                  color: activeFace === f.key ? '#fff' : 'var(--color-text-muted)',
                  fontSize: 12,
                  fontWeight: 600,
                  fontFamily: 'inherit',
                  cursor: 'pointer',
                  transition: 'all var(--transition)',
                }}
              >
                {f.label}
              </button>
            ))}
          </div>

          <iframe
            key={activeFace === 'front' ? frontKey : 'back'}
            src={activeFace === 'front' ? frontSrc : backSrc}
            className="render-frame render-frame--tall"
            title={activeFace}
          />
        </div>
      )}
    </div>
  )
}

// ─── Sticky top bar ──────────────────────────────────────────────────────────
function PreviewTopBar({ onBack, onEdit }) {
  return (
    <div className="form-topbar">
      <div className="form-topbar__inner">
        <button type="button" className="form-topbar__back" onClick={onBack}>
          <Icon name="arrowLeft" size={15} />
          Back
        </button>
        <h1 className="form-topbar__title">Preview</h1>
        <div className="form-topbar__actions">
          <button type="button" className="secondary-button" onClick={onEdit}>
            Edit card
          </button>
        </div>
      </div>
    </div>
  )
}

// ─── Face label with coloured dot ────────────────────────────────────────────
function FaceLabel({ children, dot }) {
  return (
    <div className="card-preview-face-label">
      <span className="card-preview-face-label__dot" />
      <span className="card-preview-face-label__text">{children}</span>
    </div>
  )
}

export default CardPreviewPage
