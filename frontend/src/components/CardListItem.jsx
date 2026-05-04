// CardListItem.jsx — renders a single row in the card list.
//
// Props:
//   card    — the card object returned by the API
//   onClick — called when the user clicks the row (the parent navigates to the edit page)

import AudioWarningBadge from './AudioWarningBadge'

function CardListItem({ card, onClick }) {
  const typeClass = card.type === 'VOCABULARY' ? 'type-badge--vocabulary' : 'type-badge--general'
  const syncBadge = syncBadgeFor(card.syncState)

  // Keyboard activation mirrors click activation so each card is reachable
  // without depending on pointer hover.
  function handleKeyDown(e) {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault()
      onClick()
    }
  }

  return (
    <article
      className="card-list-item"
      onClick={onClick}
      onKeyDown={handleKeyDown}
      role="button"
      tabIndex="0"
    >
      {/* Type badge — coloured pill identifying VOCABULARY or GENERAL */}
      <div className="card-list-item__header">
        <span className={`type-badge ${typeClass}`}>{card.type}</span>
        {syncBadge && (
          <span className={`sync-badge sync-badge--${syncBadge.kind}`} title={syncBadge.title}>
            {syncBadge.label}
          </span>
        )}
      </div>

      {/* Main summary + optional disambiguation line.
          VOCABULARY: show the spelling (headword) plus the definition on the same row
                      so cards sharing the same spelling are immediately distinguishable
                      without opening them (FR-002).
                      Also show the missing-audio warning badge when hasMissingAudio is true.
          GENERAL:    show the first 80 characters of free-form content. */}
      <div className="card-list-item__body">
        <div className="card-list-item__main">
        {card.type === 'VOCABULARY' ? (
          <>
            <span className="card-list-item__title">{card.spelling}</span>
            {/* definition is shown inline as the disambiguator (FR-002) */}
            {card.definition && (
              <span className="card-list-item__definition">{card.definition}</span>
            )}
            {/* AudioWarningBadge is rendered whenever the API signals hasMissingAudio.
                Positioned inline next to the spelling/definition so it is easy to spot. */}
            {card.hasMissingAudio && <AudioWarningBadge />}
          </>
        ) : (
          <span className="card-list-item__title">{(card.content ?? '').slice(0, 80)}</span>
        )}
        </div>

        {/* Tag chips — render each tag as a small rounded pill after the main content.
            Only rendered when the card has at least one tag (array may be null on legacy cards). */}
        {Array.isArray(card.tags) && card.tags.length > 0 && (
          <div className="tag-list">
            {card.tags.map(tag => (
              <span key={tag} className="tag-chip">{tag}</span>
            ))}
          </div>
        )}
      </div>
    </article>
  )
}

function syncBadgeFor(syncState) {
  if (!syncState || syncState === 'SYNCED') return null
  if (syncState === 'FAILED') {
    return { kind: 'failed', label: 'sync failed', title: 'Anki Connect rejected the last sync attempt' }
  }
  if (syncState === 'NOT_SYNCED_LEGACY') {
    return { kind: 'legacy', label: 'not synced', title: 'Legacy card: edit it to send it to Anki' }
  }
  return { kind: 'pending', label: 'not synced', title: 'Awaiting Anki Connect' }
}

export default CardListItem
