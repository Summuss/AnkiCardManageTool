// CardListItem.jsx — renders a single row in the card list.
//
// Props:
//   card    — the card object returned by the API
//   onClick — called when the user clicks the row (the parent navigates to the edit page)

import AudioWarningBadge from './AudioWarningBadge'

function CardListItem({ card, onClick }) {

  // Choose a background colour for the type badge so the user can tell card types apart
  // at a glance without reading the label text.
  const badgeStyle = {
    background: card.type === 'VOCABULARY' ? '#d0e8ff' : '#d4f5d4',
    padding: '2px 8px',
    borderRadius: '4px',
    fontSize: '0.75rem',
    marginRight: '0.75rem',
    fontWeight: 'bold',
    flexShrink: 0,
  }

  // The row itself is the clickable area — no separate edit button, keeping the UI simple.
  const rowStyle = {
    display: 'flex',
    alignItems: 'baseline',
    padding: '0.6rem 0.5rem',
    borderBottom: '1px solid #e0e0e0',
    cursor: 'pointer',
  }

  // The secondary info line shown beneath the main summary (vocabulary only).
  const secondaryStyle = {
    fontSize: '0.8rem',
    color: '#666',
    marginLeft: '0.4rem',
  }

  // Chip style for tag pills — compact rounded badges rendered inline.
  const chipStyle = {
    display: 'inline-block',
    background: '#e8e8e8',
    borderRadius: '10px',
    padding: '1px 7px',
    fontSize: '0.7rem',
    marginLeft: '0.35rem',
    color: '#444',
    flexShrink: 0,
  }

  return (
    <div style={rowStyle} onClick={onClick}>
      {/* Type badge — coloured pill identifying VOCABULARY or GENERAL */}
      <span style={badgeStyle}>{card.type}</span>

      {/* Main summary + optional disambiguation line.
          VOCABULARY: show the spelling (headword) plus the definition on the same row
                      so cards sharing the same spelling are immediately distinguishable
                      without opening them (FR-002).
                      Also show the missing-audio warning badge when hasMissingAudio is true.
          GENERAL:    show the first 80 characters of free-form content. */}
      <span style={{ flexGrow: 1 }}>
        {card.type === 'VOCABULARY' ? (
          <>
            {card.spelling}
            {/* definition is shown inline as the disambiguator (FR-002) */}
            {card.definition && (
              <span style={secondaryStyle}>— {card.definition}</span>
            )}
            {/* AudioWarningBadge is rendered whenever the API signals hasMissingAudio.
                Positioned inline next to the spelling/definition so it is easy to spot. */}
            {card.hasMissingAudio && <AudioWarningBadge />}
          </>
        ) : (
          <span>{(card.content ?? '').slice(0, 80)}</span>
        )}

        {/* Tag chips — render each tag as a small rounded pill after the main content.
            Only rendered when the card has at least one tag (array may be null on legacy cards). */}
        {Array.isArray(card.tags) && card.tags.map(tag => (
          <span key={tag} style={chipStyle}>{tag}</span>
        ))}
      </span>
    </div>
  )
}

export default CardListItem
