// CardListItem.jsx — renders a single row in the card list.
//
// Props:
//   card    — the card object returned by the API
//   onClick — called when the user clicks the row (the parent navigates to the edit page)

function CardListItem({ card, onClick }) {

  // Choose a background colour for the badge based on card type so the user
  // can identify the type at a glance without reading the label.
  const badgeStyle = {
    background: card.type === 'VOCABULARY' ? '#d0e8ff' : '#d4f5d4',
    padding: '2px 8px',
    borderRadius: '4px',
    fontSize: '0.75rem',
    marginRight: '0.75rem',
    fontWeight: 'bold',
  }

  // The row itself is the clickable area — no separate button, keeping the UI simple.
  const rowStyle = {
    display: 'flex',
    alignItems: 'center',
    padding: '0.6rem 0.5rem',
    borderBottom: '1px solid #e0e0e0',
    cursor: 'pointer',
  }

  // The summary text differs by type:
  //   VOCABULARY → show the spelling (the word being studied)
  //   GENERAL    → show the first 80 characters of content (US2 handles full display)
  const summary = card.type === 'VOCABULARY'
    ? card.spelling
    : (card.content ?? '').slice(0, 80)

  return (
    <div style={rowStyle} onClick={onClick}>
      {/* Type badge */}
      <span style={badgeStyle}>{card.type}</span>
      {/* Content summary */}
      <span>{summary}</span>
    </div>
  )
}

export default CardListItem
