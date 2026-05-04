// CardListPage.jsx — main page that lists cards with a type filter and search.
//
// Visual structure (post-redesign):
//   - sticky AppHeader: brand + global card-search + sync + settings
//   - toolbar row:      pill filters (All / Vocabulary / General) + count + New Card
//   - card grid:        responsive auto-fill, falls back to empty-state copy
//
// Behaviour is unchanged from the original implementation — only the layout
// and visual treatment have been refreshed to match the design system.

import { useState, useEffect, useCallback } from 'react'
import { useNavigate } from 'react-router-dom'
import { listCards } from '../services/api'
import CardList from '../components/CardList'
import SyncNowButton from '../components/SyncNowButton'
import Icon from '../components/Icon'

const TYPE_FILTERS = [
  { value: '',           label: 'All' },
  { value: 'VOCABULARY', label: 'Vocabulary' },
  { value: 'GENERAL',    label: 'General' },
]

function CardListPage() {

  const [cards, setCards] = useState([])
  const [filter, setFilter] = useState('')
  const [searchTerm, setSearchTerm] = useState('')
  const [searchInput, setSearchInput] = useState('')

  const navigate = useNavigate()

  // Debounce the in-header search input so we only re-fetch after the user
  // pauses typing for ~200 ms.
  useEffect(() => {
    const t = setTimeout(() => setSearchTerm(searchInput), 200)
    return () => clearTimeout(t)
  }, [searchInput])

  const loadCards = useCallback(() => {
    listCards(filter || undefined, searchTerm || undefined).then(setCards)
  }, [filter, searchTerm])

  useEffect(() => {
    loadCards()
  }, [loadCards])

  function handleSelectCard(card) {
    navigate(`/cards/${card.id}/edit`)
  }

  return (
    <>
      {/* Sticky top header: brand, search, sync, settings. */}
      <header className="app-header">
        <div className="app-header__inner">
          <div className="app-header__brand">
            <span className="app-header__logo">
              <Icon name="bookOpen" size={15} color="white" />
            </span>
            <span className="app-header__title">Anki</span>
          </div>

          <div className="app-header__search">
            <span className="app-header__search-icon">
              <Icon name="search" size={15} />
            </span>
            <input
              className="app-header__search-input"
              type="search"
              value={searchInput}
              onChange={e => setSearchInput(e.target.value)}
              placeholder="Search cards..."
              aria-label="Search cards"
            />
          </div>

          <div className="app-header__actions">
            <SyncNowButton onSynced={loadCards} />
            <button
              type="button"
              className="icon-button"
              onClick={() => navigate('/settings')}
              aria-label="Settings"
            >
              <Icon name="settings" size={16} />
            </button>
          </div>
        </div>
      </header>

      {/* Toolbar: pill type filters, total count, New Card primary CTA. */}
      <div className="list-toolbar">
        <div className="list-toolbar__filters" role="tablist" aria-label="Filter by card type">
          {TYPE_FILTERS.map(t => (
            <button
              key={t.value}
              type="button"
              role="tab"
              aria-selected={filter === t.value}
              className={
                filter === t.value
                  ? 'pill-filter pill-filter--active'
                  : 'pill-filter'
              }
              onClick={() => setFilter(t.value)}
            >
              {t.label}
            </button>
          ))}
        </div>

        <span className="list-toolbar__count">{cards.length} cards</span>

        <div className="list-toolbar__spacer">
          <button
            type="button"
            className="primary-button"
            onClick={() => navigate('/cards/new')}
          >
            <Icon name="plus" size={15} color="white" />
            New Card
          </button>
        </div>
      </div>

      <main className="app-page app-page--list">
        {cards.length === 0 ? (
          <div className="empty-state">
            <div style={{ marginBottom: 12 }}>
              <Icon name="bookOpen" size={40} color="var(--color-border)" />
            </div>
            <p style={{ fontSize: 15, fontWeight: 500, color: 'var(--color-text-muted)', marginBottom: 6 }}>
              No cards found
            </p>
            <p style={{ fontSize: 13 }}>Try adjusting your search or filters</p>
          </div>
        ) : (
          <CardList cards={cards} onSelect={handleSelectCard} />
        )}
      </main>
    </>
  )
}

export default CardListPage
