// CardListPage.jsx — the main page that lists cards with a type filter.
//
// Data flow step by step:
//   1. The page renders with filter="" (all cards) and an empty cards array.
//   2. useEffect fires immediately after the first render and calls api.listCards().
//   3. The API response is stored in `cards` state, triggering a re-render that shows the list.
//   4. When the user changes the type filter dropdown, `filter` state updates.
//   5. Because `filter` is in useEffect's dependency array, the effect re-fires automatically,
//      fetching only the cards of the selected type.
//   6. Clicking a card row calls handleSelectCard which navigates to /cards/:id/edit.
//   7. Clicking "New Card" navigates to /cards/new.

import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import { listCards } from '../services/api'
import CardList from '../components/CardList'

function CardListPage() {

  // cards — the array of card objects currently displayed in the list
  const [cards, setCards] = useState([])

  // filter — the currently selected card type string ("" = all, "VOCABULARY", etc.)
  // US2 (T030) will add a "GENERAL" option to the dropdown.
  const [filter, setFilter] = useState('')

  // useNavigate returns a function we call to change the current URL
  const navigate = useNavigate()

  // Fetch (or re-fetch) the card list whenever the filter selection changes.
  // Passing undefined to listCards means "no filter" (return everything).
  useEffect(() => {
    listCards(filter || undefined).then(setCards)
  }, [filter])

  // Navigate to the edit form for the card the user clicked
  function handleSelectCard(card) {
    navigate(`/cards/${card.id}/edit`)
  }

  return (
    <div>
      <h1>Anki Card Manager</h1>

      {/* Controls row: filter dropdown + new-card button side by side */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>

        {/* Type filter — changing this triggers useEffect to re-fetch */}
        <label>
          Type:{' '}
          <select value={filter} onChange={e => setFilter(e.target.value)}>
            <option value="">All</option>
            <option value="VOCABULARY">Vocabulary</option>
            {/* General option added in T030 (US2) */}
          </select>
        </label>

        {/* Navigate to the create-new-card route */}
        <button onClick={() => navigate('/cards/new')}>New Card</button>
      </div>

      {/* The list component handles rendering rows and showing an empty-state message */}
      <CardList cards={cards} onSelect={handleSelectCard} />
    </div>
  )
}

export default CardListPage
