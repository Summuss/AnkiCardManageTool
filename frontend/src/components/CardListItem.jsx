// CardListItem.jsx — single card row in the list.
//
// Layout (matches the redesigned spec):
//   - header row of pill badges: type (Vocabulary/General) + sync state
//   - main row: spelling + reading (vocabulary) OR truncated content (general)
//     with the audio-warning badge inline when applicable
//   - definition (vocabulary only) clamped to 2 lines below the main row
//   - tag chips at the bottom when the card has any tags

import AudioWarningBadge from './AudioWarningBadge'

function CardListItem({ card, onClick }) {
  const isVocab = card.type === 'VOCABULARY'
  const typeClass = isVocab ? 'type-badge--vocabulary' : 'type-badge--general'
  const typeLabel = isVocab ? 'Vocabulary' : 'General'
  const syncBadge = syncBadgeFor(card.syncState)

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
      {/* Status pills: type + (optionally) sync state. */}
      <div className="card-list-item__header">
        <span className={`type-badge ${typeClass}`}>{typeLabel}</span>
        {syncBadge && (
          <span
            className={`sync-badge sync-badge--${syncBadge.kind}`}
            title={syncBadge.title}
          >
            {syncBadge.label}
          </span>
        )}
      </div>

      {/* Main line: spelling + reading for vocab, content for general. */}
      <div className="card-list-item__main">
        {isVocab ? (
          <>
            {card.spelling && (
              <span className="card-list-item__title">{card.spelling}</span>
            )}
            {card.reading && (
              <span className="card-list-item__reading">{card.reading}</span>
            )}
            {card.hasMissingAudio && <AudioWarningBadge />}
          </>
        ) : (
          <span className="card-list-item__title">
            {(card.content ?? '').slice(0, 80)}
          </span>
        )}
      </div>

      {/* Vocab cards show their single definition, clamped to two lines. */}
      {isVocab && card.definition && (
        <p className="card-list-item__definition">{card.definition}</p>
      )}

      {/* Tag chips */}
      {Array.isArray(card.tags) && card.tags.length > 0 && (
        <div className="card-list-item__tags">
          {card.tags.map(tag => (
            <span key={tag} className="tag-chip">{tag}</span>
          ))}
        </div>
      )}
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
