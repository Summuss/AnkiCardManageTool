// SearchBox.jsx — debounced text input for filtering the card list.
//
// Props:
//   onChange — function(debouncedValue: string) — called after the user stops typing
//              for 200 ms with the current input value.
//
// Implementation notes:
//   • Raw input state is kept locally so the input field stays responsive.
//   • A useEffect with a 200 ms setTimeout debounces the upstream notification.
//   • The cleanup function returned from useEffect cancels the pending timeout
//     whenever the input changes, so only the final keystroke in a burst triggers onChange.

import { useState, useEffect } from 'react'

function SearchBox({ onChange }) {

  // rawValue — tracks every keystroke immediately for a smooth typing experience
  const [rawValue, setRawValue] = useState('')

  // After the user stops typing for 200 ms, push the current value upstream.
  useEffect(() => {
    // Schedule the debounced notification.
    const timer = setTimeout(() => {
      onChange(rawValue)
    }, 200)

    // Cleanup: cancel the scheduled call if rawValue changes before the timeout fires.
    // This ensures onChange is only called once per "burst" of keystrokes.
    return () => clearTimeout(timer)

    // Re-run whenever rawValue or onChange changes.
  }, [rawValue, onChange])

  return (
    <input
      type="search"
      value={rawValue}
      onChange={e => setRawValue(e.target.value)}
      placeholder="Search cards…"
      aria-label="Search cards"
      style={{
        padding: '0.4rem 0.6rem',
        border: '1px solid #ccc',
        borderRadius: '4px',
        fontSize: '0.9rem',
        width: '220px',
      }}
    />
  )
}

export default SearchBox
