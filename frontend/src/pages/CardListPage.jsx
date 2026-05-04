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

import { useState, useEffect, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import { listCards } from '../services/api'
import CardList from '../components/CardList'
import SearchBox from '../components/SearchBox'
import SyncNowButton from '../components/SyncNowButton'

function CardListPage() {

  // cards — the array of card objects currently displayed in the list
  const [cards, setCards] = useState([])

  // filter — the currently selected card type string ("" = all, "VOCABULARY", "GENERAL")
  const [filter, setFilter] = useState('')

  // searchTerm — the debounced search string from SearchBox; empty string means no filter.
  const [searchTerm, setSearchTerm] = useState('')

  // useNavigate returns a function we call to change the current URL
  const navigate = useNavigate()

  // handleSearch is memoised with useCallback so SearchBox's useEffect doesn't
  // re-run on every CardListPage render due to a fresh function reference.
  const handleSearch = useCallback(value => {
    setSearchTerm(value)
  }, [])

  const loadCards = useCallback(() => {
    listCards(filter || undefined, searchTerm || undefined).then(setCards)
  }, [filter, searchTerm])

  // Fetch (or re-fetch) the card list whenever the type filter or search term changes.
  // Both parameters are passed to the backend; the backend applies type filter first,
  // then substring search, so results are the logical AND of both filters.
  useEffect(() => {
    loadCards()
  }, [loadCards])

  // Navigate to the edit form for the card the user clicked
  function handleSelectCard(card) {
    navigate(`/cards/${card.id}/edit`)
  }

  return (
    <main className="app-page">
      <header className="page-header">
        <h1 className="page-title">Anki Card Manager</h1>
        <div className="page-header__actions">
          <SyncNowButton onSynced={loadCards} />
          <button type="button" className="secondary-button" onClick={() => navigate('/settings')}>Settings</button>
        </div>
      </header>

      {/* Controls row: search box + type filter + new-card button */}
      <div className="list-toolbar">

        {/* SearchBox is debounced — it calls handleSearch 200 ms after the user stops typing */}
        <SearchBox onChange={handleSearch} />

        {/* Type filter — changing this triggers useEffect to re-fetch */}
        <label className="field-label">
          <span className="field-label__text">Type</span>
          <select className="field-control" value={filter} onChange={e => setFilter(e.target.value)}>
            <option value="">All</option>
            <option value="VOCABULARY">Vocabulary</option>
            <option value="GENERAL">General</option>
          </select>
        </label>

        {/* Navigate to the create-new-card route */}
        <button className="primary-button" onClick={() => navigate('/cards/new')}>New Card</button>
      </div>

      {/* Empty-state message — shown when the search/filter combination returns nothing (FR-022). */}
      {cards.length === 0 ? (
        <p className="empty-state">
          No cards match your search.
        </p>
      ) : (
        <CardList cards={cards} onSelect={handleSelectCard} />
      )}
    </main>
  )
}

export default CardListPage
