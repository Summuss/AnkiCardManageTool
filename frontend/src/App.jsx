// App.jsx — root component that sets up client-side routing.
// React Router v6 is used with three routes:
//   /              → CardListPage (shows all cards with filter)
//   /cards/new     → CardFormPage in create mode
//   /cards/:id/edit → CardFormPage in edit mode
// Page components will be added in Phase 2 and 3.
import { BrowserRouter, Routes, Route } from 'react-router-dom'

function App() {
  return (
    <BrowserRouter>
      <Routes>
        {/* Routes will be wired to page components in T013 */}
      </Routes>
    </BrowserRouter>
  )
}

export default App
