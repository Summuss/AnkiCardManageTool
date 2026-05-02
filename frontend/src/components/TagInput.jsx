// TagInput.jsx — chip/pill combobox for picking or creating tags.
//
// Props:
//   tags     — string[] — the currently selected tags (controlled from parent)
//   onChange — function(newTags: string[]) — called whenever the tag list changes
//
// Behaviour:
//   • On mount, fetches all existing tags from /api/tags to populate suggestions.
//   • Typing in the text input filters suggestions by substring (case-insensitive).
//   • Selecting a suggestion or pressing Enter adds the tag and clears the input.
//   • When the typed value matches nothing in suggestions, an "Add '<value>'" entry
//     appears at the bottom so the user can create a new tag inline.
//   • Each selected tag is displayed as a removable chip with a "✕" button.
//   • Pressing Backspace when the input is empty removes the last selected tag.

import { useState, useEffect, useRef } from 'react'
import { listTags } from '../services/api'

function TagInput({ tags = [], onChange }) {

  // inputValue — what the user has typed in the text field so far
  const [inputValue, setInputValue] = useState('')

  // allTags — the full list of existing tag names fetched from the server
  const [allTags, setAllTags] = useState([])

  // isOpen — whether the suggestion dropdown is currently visible
  const [isOpen, setIsOpen] = useState(false)

  // dropdownRef is used to detect clicks outside the component to close the dropdown
  const dropdownRef = useRef(null)

  // Fetch all existing tags once on mount so the combobox can show suggestions.
  useEffect(() => {
    listTags().then(setAllTags).catch(() => {})
  }, [])

  // Close the dropdown when the user clicks outside this component.
  useEffect(() => {
    function handleOutsideClick(e) {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target)) {
        setIsOpen(false)
      }
    }
    document.addEventListener('mousedown', handleOutsideClick)
    // Cleanup: remove the listener when this component unmounts.
    return () => document.removeEventListener('mousedown', handleOutsideClick)
  }, [])

  // Build the filtered suggestion list from allTags.
  // Exclude tags the user has already selected so they don't appear as duplicate options.
  const lc = inputValue.trim().toLowerCase()
  const suggestions = allTags.filter(
    t => !tags.includes(t) && (lc === '' || t.toLowerCase().includes(lc))
  )

  // Whether to show the "Add '<value>'" create option.
  // Only shown when the user has typed something that doesn't exactly match an existing tag.
  const showCreate = lc !== '' && !allTags.map(t => t.toLowerCase()).includes(lc) && !tags.map(t => t.toLowerCase()).includes(lc)

  // addTag normalises the raw string, checks it isn't already in the list, then calls onChange.
  function addTag(raw) {
    const normalised = raw.trim().toLowerCase()
    if (!normalised || tags.includes(normalised)) {
      setInputValue('')
      setIsOpen(false)
      return
    }
    onChange([...tags, normalised])
    setInputValue('')
    setIsOpen(false)
  }

  // removeTag drops the tag at the given index from the selected list.
  function removeTag(index) {
    onChange(tags.filter((_, i) => i !== index))
  }

  // handleKeyDown manages keyboard interactions on the text input.
  function handleKeyDown(e) {
    if (e.key === 'Enter') {
      // Enter adds the typed value as a new tag (even if it's not in suggestions).
      e.preventDefault()
      if (inputValue.trim()) addTag(inputValue)
    } else if (e.key === 'Backspace' && inputValue === '') {
      // Backspace on empty input removes the last selected tag.
      if (tags.length > 0) onChange(tags.slice(0, -1))
    } else if (e.key === 'Escape') {
      setIsOpen(false)
    }
  }

  return (
    <div ref={dropdownRef} style={{ position: 'relative' }}>

      {/* Chips + input field in a flex wrap container */}
      <div
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          gap: '0.3rem',
          padding: '0.4rem',
          border: '1px solid #ccc',
          borderRadius: '4px',
          minHeight: '38px',
          alignItems: 'center',
          background: '#fff',
          cursor: 'text',
        }}
        onClick={() => { setIsOpen(true) }}
      >

        {/* Render one chip per selected tag */}
        {tags.map((tag, i) => (
          <span
            key={tag}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '0.25rem',
              background: '#d0e8ff',
              borderRadius: '12px',
              padding: '2px 8px',
              fontSize: '0.8rem',
              fontWeight: 'bold',
            }}
          >
            {tag}
            {/* Remove button — clicking calls removeTag for this index */}
            <button
              type="button"
              onClick={e => { e.stopPropagation(); removeTag(i) }}
              aria-label={`Remove tag ${tag}`}
              style={{
                background: 'none',
                border: 'none',
                cursor: 'pointer',
                padding: '0 2px',
                lineHeight: 1,
                fontSize: '0.8rem',
                color: '#555',
              }}
            >
              ✕
            </button>
          </span>
        ))}

        {/* Text input for typing a new tag or filtering suggestions */}
        <input
          value={inputValue}
          onChange={e => {
            setInputValue(e.target.value)
            setIsOpen(true)
          }}
          onFocus={() => setIsOpen(true)}
          onKeyDown={handleKeyDown}
          placeholder={tags.length === 0 ? 'Add tags…' : ''}
          style={{
            border: 'none',
            outline: 'none',
            flexGrow: 1,
            minWidth: '80px',
            fontSize: '0.9rem',
          }}
        />
      </div>

      {/* Dropdown suggestion list — only rendered when isOpen and there is something to show */}
      {isOpen && (suggestions.length > 0 || showCreate) && (
        <ul
          style={{
            position: 'absolute',
            top: '100%',
            left: 0,
            right: 0,
            background: '#fff',
            border: '1px solid #ccc',
            borderRadius: '4px',
            margin: '2px 0 0',
            padding: 0,
            listStyle: 'none',
            zIndex: 10,
            maxHeight: '180px',
            overflowY: 'auto',
          }}
        >
          {/* Existing tag suggestions filtered by what the user has typed */}
          {suggestions.map(tag => (
            <li
              key={tag}
              onMouseDown={e => { e.preventDefault(); addTag(tag) }}
              style={{ padding: '6px 10px', cursor: 'pointer' }}
              onMouseEnter={e => e.currentTarget.style.background = '#f0f0f0'}
              onMouseLeave={e => e.currentTarget.style.background = ''}
            >
              {tag}
            </li>
          ))}

          {/* "Add '<value>'" entry appears when the typed value has no exact match */}
          {showCreate && (
            <li
              onMouseDown={e => { e.preventDefault(); addTag(inputValue) }}
              style={{
                padding: '6px 10px',
                cursor: 'pointer',
                fontStyle: 'italic',
                color: '#555',
              }}
              onMouseEnter={e => e.currentTarget.style.background = '#f0f0f0'}
              onMouseLeave={e => e.currentTarget.style.background = ''}
            >
              Add &ldquo;{inputValue.trim()}&rdquo;
            </li>
          )}
        </ul>
      )}
    </div>
  )
}

export default TagInput
