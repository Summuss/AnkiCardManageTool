// AnkiCardFront.jsx — front face of the Anki card preview.
//
// Two modes controlled by the `mode` prop:
//   'definition' — shows the definition text; the user guesses the word.
//   'word'       — shows the spelling; the user guesses the meaning.
//
// The whole card surface is clickable to flip (via `onFlip`).

import { useRef } from 'react'
import { audioUrl } from '../services/api'
import Icon from './Icon'

function AnkiCardFront({ card, mode = 'definition', onFlip }) {
  const audioRef = useRef(null)

  function playSpelling(e) {
    e.stopPropagation()
    if (!card.id) return
    if (!audioRef.current) {
      audioRef.current = new Audio(audioUrl(card.id, 'spelling'))
    }
    audioRef.current.currentTime = 0
    audioRef.current.play().catch(() => {})
  }

  const labelText = mode === 'definition' ? '釈義 · Meaning' : '単語 · Word'

  return (
    <div
      className="card-shell"
      style={{ padding: '56px 48px', minHeight: 440, display: 'flex', flexDirection: 'column', cursor: onFlip ? 'pointer' : 'default' }}
      onClick={onFlip}
    >
      {/* Radial gradient decoration — top-right corner */}
      <div style={{
        position: 'absolute', top: 0, right: 0,
        width: 180, height: 180,
        background: 'radial-gradient(circle at top right, var(--accent-soft) 0%, transparent 70%)',
        pointerEvents: 'none',
      }} />

      {/* Label bar with decorative lines */}
      <div className="card-front-label">
        <div className="card-front-label__line" />
        <span className="card-front-label__text">{labelText}</span>
        <div className="card-front-label__line" />
      </div>

      {/* Centre prompt */}
      <div style={{
        flex: 1,
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'center',
        alignItems: 'center',
        textAlign: 'center',
        padding: '32px 0',
        position: 'relative',
        zIndex: 1,
      }}>
        {mode === 'definition' ? (
          <p style={{
            fontSize: 30,
            lineHeight: 1.55,
            fontWeight: 500,
            color: 'var(--color-text-primary)',
            fontFamily: 'var(--font-serif)',
            maxWidth: 480,
          }}>
            {card.definition || '—'}
          </p>
        ) : (
          <p style={{
            fontSize: 64,
            fontWeight: 700,
            lineHeight: 1.15,
            fontFamily: "'Noto Sans JP', sans-serif",
            color: 'var(--color-text-primary)',
            letterSpacing: '0.02em',
          }}>
            {card.spelling || '—'}
          </p>
        )}
      </div>

      {/* Audio play button at bottom */}
      <div
        style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', position: 'relative', zIndex: 1 }}
        onClick={e => e.stopPropagation()}
      >
        <AudioPill size="md" onClick={playSpelling} label="再生" />
      </div>
    </div>
  )
}

// ─── Pill-style audio button with ripple ────────────────────────────────────
function AudioPill({ size = 'md', label, onClick }) {
  const sizeClass = size === 'sm' ? 'audio-pill audio-pill--sm' : 'audio-pill audio-pill--md'
  const iconSize  = size === 'sm' ? 11 : 14

  return (
    <button type="button" className={sizeClass} onClick={onClick}>
      <span className="audio-pill__icon" style={{ display: 'inline-flex' }}>
        <Icon name="play" size={iconSize} color="currentColor" />
      </span>
      {label && <span>{label}</span>}
    </button>
  )
}

export { AudioPill }
export default AnkiCardFront
