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
      e.preventDefault()
      e.stopPropagation()
      setIsOpen(false)
    }
  }

  return (
    <div className="tag-input" ref={dropdownRef}>

      {/* Chips + input field in a flex wrap container */}
      <div
        className="tag-input__box"
        onClick={() => { setIsOpen(true) }}
      >

        {/* Render one chip per selected tag */}
        {tags.map((tag, i) => (
          <span
            key={tag}
            className="tag-chip"
          >
            {tag}
            {/* Remove button — clicking calls removeTag for this index */}
            <button
              className="tag-input__remove"
              type="button"
              onClick={e => { e.stopPropagation(); removeTag(i) }}
              aria-label={`Remove tag ${tag}`}
            >
              ✕
            </button>
          </span>
        ))}

        {/* Text input for typing a new tag or filtering suggestions */}
        <input
          className="tag-input__input"
          value={inputValue}
          onChange={e => {
            setInputValue(e.target.value)
            setIsOpen(true)
          }}
          onFocus={() => setIsOpen(true)}
          onKeyDown={handleKeyDown}
          placeholder={tags.length === 0 ? 'Add tags…' : ''}
        />
      </div>

      {/* Dropdown suggestion list — includes a close affordance even when no suggestions match. */}
      {isOpen && (
        <ul
          className="tag-input__dropdown"
        >
          {/* Existing tag suggestions filtered by what the user has typed */}
          {suggestions.map(tag => (
            <li
              className="tag-input__option"
              key={tag}
              onMouseDown={e => { e.preventDefault(); addTag(tag) }}
            >
              {tag}
            </li>
          ))}

          {/* "Add '<value>'" entry appears when the typed value has no exact match */}
          {showCreate && (
            <li
              className="tag-input__option tag-input__option--create"
              onMouseDown={e => { e.preventDefault(); addTag(inputValue) }}
            >
              Add &ldquo;{inputValue.trim()}&rdquo;
            </li>
          )}

          {/* Visible close option so the dropdown is dismissable without choosing a tag. */}
          <li
            className="tag-input__option tag-input__option--close"
            onMouseDown={e => { e.preventDefault(); setIsOpen(false) }}
          >
            ✕ Close
          </li>
        </ul>
      )}
    </div>
  )
}

export default TagInput
