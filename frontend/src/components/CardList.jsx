// CardList.jsx — renders the full list of cards by mapping each through CardListItem.
//
// Props:
//   cards    — array of card objects from the API
//   onSelect — callback called with the clicked card so the parent can navigate to its edit page

import CardListItem from './CardListItem'

function CardList({ cards, onSelect }) {

  // Show an empty-state message instead of a blank space so the user knows why nothing appears.
  if (!cards.length) {
    return <p style={{ color: '#666' }}>No cards found. Click "New Card" to create one.</p>
  }

  return (
    // Wrap all rows in a container; the border-top gives the list a visual top edge.
    <div style={{ borderTop: '1px solid #e0e0e0', marginTop: '1rem' }}>
      {/* Map each card to a row component.
          key must be unique per item so React can track additions, removals, and reorders. */}
      {cards.map(card => (
        <CardListItem
          key={card.id}
          card={card}
          onClick={() => onSelect(card)}
        />
      ))}
    </div>
  )
}

export default CardList
