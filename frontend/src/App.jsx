// App.jsx — root component that wires up client-side routing.
//
// Routing strategy: BrowserRouter gives every page its own URL path so the
// user can navigate with the browser Back/Forward buttons and share URLs.
// Three routes:
//   /               → CardListPage: lists all cards, supports type filter
//   /cards/new      → CardFormPage in create mode (no :id param)
//   /cards/:id/edit → CardFormPage in edit mode (card id comes from URL)
//
// Page implementations arrive in Phase 3 (US1). This file only needs updating
// in T025 to verify the mounts are correct once the pages are real.
import { BrowserRouter, Routes, Route } from 'react-router-dom'
import CardListPage from './pages/CardListPage'
import CardFormPage from './pages/CardFormPage'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* Card list with optional type filter */}
        <Route path="/" element={<CardListPage />} />
        {/* Create a new card */}
        <Route path="/cards/new" element={<CardFormPage />} />
        {/* Edit an existing card identified by its MongoDB id */}
        <Route path="/cards/:id/edit" element={<CardFormPage />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
