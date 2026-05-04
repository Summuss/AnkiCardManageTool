// CardList.jsx — renders the card grid by mapping each item through CardListItem.
//
// Empty state is owned by the page (CardListPage) so the list itself stays
// focused on rendering rows.

import CardListItem from './CardListItem'

function CardList({ cards, onSelect }) {
  return (
    <div className="card-list">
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
