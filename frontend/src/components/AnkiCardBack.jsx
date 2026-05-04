// AnkiCardBack.jsx — back face of the Anki card preview.
//
// Shows the full card information:
//   • Large spelling + small audio button
//   • Reading pill + pitch accent badge + word class pill
//   • Definition (serif) with section label
//   • Examples (numbered, left accent border, per-item play)
//   • Tag chips at the bottom
//
// For GENERAL cards a simplified layout is used (just the content + tags).

import { useRef } from 'react'
import { audioUrl } from '../services/api'
import Icon from './Icon'
import { AudioPill } from './AnkiCardFront'

function AnkiCardBack({ card }) {
  const isVocab = card.type === 'VOCABULARY'

  if (!isVocab) {
    return <GeneralCardBack card={card} />
  }

  return <VocabularyCardBack card={card} />
}

// ─── Vocabulary back face ────────────────────────────────────────────────────
function VocabularyCardBack({ card }) {
  const spellingAudioRef = useRef(null)

  function playSpelling(e) {
    e.stopPropagation()
    if (!card.id) return
    if (!spellingAudioRef.current) {
      spellingAudioRef.current = new Audio(audioUrl(card.id, 'spelling'))
    }
    spellingAudioRef.current.currentTime = 0
    spellingAudioRef.current.play().catch(() => {})
  }

  return (
    <div
      className="card-shell"
      style={{ padding: '40px 44px 36px', minHeight: 440, display: 'flex', flexDirection: 'column' }}
    >
      {/* Left accent bar */}
      <div style={{
        position: 'absolute',
        left: 0, top: 40, bottom: 40,
        width: 4,
        background: 'var(--color-primary)',
        borderRadius: '0 4px 4px 0',
      }} />

      {/* Header: large spelling + audio */}
      <div style={{ marginBottom: 24, display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'flex-end', gap: 16, flexWrap: 'wrap' }}>
          <h1 style={{
            fontSize: 60,
            fontWeight: 700,
            lineHeight: 1,
            fontFamily: "'Noto Sans JP', sans-serif",
            color: 'var(--color-text-primary)',
            letterSpacing: '0.01em',
          }}>
            {card.spelling}
          </h1>
          <AudioPill size="sm" onClick={playSpelling} />
        </div>

        {/* Reading + pitch accent + word class */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexWrap: 'wrap' }}>
          {card.reading && (
            <span className="reading-pill">{card.reading}</span>
          )}
          {card.pitchAccent && (
            <span className="pitch-badge">［{card.pitchAccent}］</span>
          )}
          {card.wordClass && (
            <span className="word-class-pill">{card.wordClass}</span>
          )}
        </div>
      </div>

      {/* Definition */}
      {card.definition && (
        <div style={{ marginBottom: 24 }}>
          <SectionLabel>釈義 · Definition</SectionLabel>
          <p style={{
            fontSize: 18,
            lineHeight: 1.65,
            color: 'var(--color-text-primary)',
            fontFamily: 'var(--font-serif)',
            fontWeight: 400,
          }}>
            {card.definition}
          </p>
        </div>
      )}

      {/* Examples */}
      {card.examples && card.examples.length > 0 && (
        <div style={{ marginBottom: 20 }}>
          <SectionLabel>例文 · Examples</SectionLabel>
          <ul style={{ listStyle: 'none', display: 'flex', flexDirection: 'column', gap: 8 }}>
            {card.examples.map((ex, i) => (
              <ExampleItem key={i} index={i} text={ex} cardId={card.id} />
            ))}
          </ul>
        </div>
      )}

      {/* Tags */}
      {Array.isArray(card.tags) && card.tags.length > 0 && (
        <div style={{ marginTop: 'auto', paddingTop: 12, display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          {card.tags.map(t => (
            <span key={t} style={{
              display: 'inline-flex', alignItems: 'center',
              padding: '3px 10px',
              fontSize: 11, fontWeight: 600,
              letterSpacing: '0.04em', textTransform: 'uppercase',
              borderRadius: 999,
              background: 'var(--color-vocab-bg)',
              color: 'var(--color-vocab-text)',
            }}>
              #{t}
            </span>
          ))}
        </div>
      )}
    </div>
  )
}

// ─── General card back face ──────────────────────────────────────────────────
function GeneralCardBack({ card }) {
  return (
    <div
      className="card-shell"
      style={{ padding: '48px 44px', minHeight: 440, display: 'flex', flexDirection: 'column' }}
    >
      <div style={{
        position: 'absolute', top: 0, right: 0,
        width: 180, height: 180,
        background: 'radial-gradient(circle at top right, var(--accent-soft) 0%, transparent 70%)',
        pointerEvents: 'none',
      }} />

      <div style={{
        flex: 1, display: 'flex', flexDirection: 'column',
        justifyContent: 'center', position: 'relative', zIndex: 1,
      }}>
        <p style={{
          fontSize: 18, lineHeight: 1.75,
          color: 'var(--color-text-primary)',
          fontFamily: 'var(--font-serif)',
        }}>
          {card.content || '—'}
        </p>
      </div>

      {Array.isArray(card.tags) && card.tags.length > 0 && (
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap', paddingTop: 16 }}>
          {card.tags.map(t => (
            <span key={t} style={{
              padding: '3px 10px', fontSize: 11, fontWeight: 600,
              letterSpacing: '0.04em', textTransform: 'uppercase',
              borderRadius: 999,
              background: 'var(--color-general-bg)',
              color: 'var(--color-general-text)',
            }}>
              #{t}
            </span>
          ))}
        </div>
      )}
    </div>
  )
}

// ─── Example list item with per-item audio ───────────────────────────────────
function ExampleItem({ index, text, cardId }) {
  const audioRef = useRef(null)

  function playExample(e) {
    e.stopPropagation()
    if (!cardId) return
    if (!audioRef.current) {
      audioRef.current = new Audio(audioUrl(cardId, `example/${index}`))
    }
    audioRef.current.currentTime = 0
    audioRef.current.play().catch(() => {})
  }

  return (
    <li className="example-item">
      <span className="example-item__number">
        {String(index + 1).padStart(2, '0')}
      </span>
      <p className="example-item__text">{text}</p>
      <button
        type="button"
        className="example-item__play"
        onClick={playExample}
        aria-label={`play example ${index + 1}`}
      >
        <Icon name="play" size={11} color="currentColor" />
      </button>
    </li>
  )
}

// ─── Section header with horizontal rule ────────────────────────────────────
function SectionLabel({ children }) {
  return (
    <div className="card-section-label">
      <span className="card-section-label__text">{children}</span>
      <div className="card-section-label__rule" />
    </div>
  )
}

export default AnkiCardBack
