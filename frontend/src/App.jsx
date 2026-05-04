// App.jsx — root component that wires up client-side routing.
//
// Routes:
//   /                    → CardListPage
//   /cards/new           → CardFormPage (create mode)
//   /cards/:id/edit      → CardFormPage (edit mode)
//   /cards/:id/preview   → CardPreviewPage (front/back Anki render)
//   /settings            → SettingsPage

import { BrowserRouter, Routes, Route } from 'react-router-dom'
import CardListPage    from './pages/CardListPage'
import CardFormPage    from './pages/CardFormPage'
import CardPreviewPage from './pages/CardPreviewPage'
import SettingsPage    from './pages/SettingsPage'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="/"                    element={<CardListPage />} />
        <Route path="/cards/new"           element={<CardFormPage />} />
        <Route path="/cards/:id/edit"      element={<CardFormPage />} />
        <Route path="/cards/:id/preview"   element={<CardPreviewPage />} />
        <Route path="/settings"            element={<SettingsPage />} />
      </Routes>
    </BrowserRouter>
  )
}

export default App
