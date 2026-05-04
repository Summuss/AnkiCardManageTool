// TagInput.jsx — chip combobox for selecting / creating tags.
//
// Visuals match the redesigned spec:
//   • Green pill chips with ✕ remove button inside the input frame.
//   • Suggestions dropdown attaches to the bottom of the input (no gap).
//   • ↑/↓ navigates suggestions, Enter / `,` commits, Escape closes,
//     Backspace on empty input pops the last chip.

import { useState, useEffect, useMemo, useRef } from 'react'
import { listTags } from '../services/api'
import Icon from './Icon'

function TagInput({ tags = [], onChange }) {

  const [inputValue, setInputValue] = useState('')
  const [allTags, setAllTags]       = useState([])
  const [isOpen, setIsOpen]         = useState(false)
  const [highlight, setHighlight]   = useState(-1)

  const wrapRef  = useRef(null)
  const inputRef = useRef(null)

  useEffect(() => {
    listTags().then(setAllTags).catch(() => {})
  }, [])

  // Click outside closes the dropdown.
  useEffect(() => {
    function handleOutsideClick(e) {
      if (wrapRef.current && !wrapRef.current.contains(e.target)) {
        setIsOpen(false)
      }
    }
    document.addEventListener('mousedown', handleOutsideClick)
    return () => document.removeEventListener('mousedown', handleOutsideClick)
  }, [])

  const lc = inputValue.trim().toLowerCase()

  const suggestions = useMemo(
    () => allTags.filter(t => !tags.includes(t) && (lc === '' || t.toLowerCase().includes(lc))),
    [allTags, tags, lc],
  )

  const showCreate =
    lc !== '' &&
    !allTags.map(t => t.toLowerCase()).includes(lc) &&
    !tags.map(t => t.toLowerCase()).includes(lc)

  function addTag(raw) {
    const normalised = raw.trim().toLowerCase()
    if (!normalised || tags.includes(normalised)) {
      setInputValue('')
      setHighlight(-1)
      return
    }
    onChange([...tags, normalised])
    setInputValue('')
    setHighlight(-1)
    inputRef.current?.focus()
  }

  function removeTag(index) {
    onChange(tags.filter((_, i) => i !== index))
  }

  function handleKeyDown(e) {
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      setIsOpen(true)
      const max = suggestions.length + (showCreate ? 1 : 0) - 1
      setHighlight(h => Math.min(h + 1, max))
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setHighlight(h => Math.max(h - 1, -1))
    } else if (e.key === 'Enter' || e.key === ',') {
      e.preventDefault()
      if (highlight >= 0 && highlight < suggestions.length) {
        addTag(suggestions[highlight])
      } else if (highlight === suggestions.length && showCreate) {
        addTag(inputValue)
      } else if (inputValue.trim()) {
        addTag(inputValue)
      }
    } else if (e.key === 'Backspace' && inputValue === '' && tags.length > 0) {
      onChange(tags.slice(0, -1))
    } else if (e.key === 'Escape') {
      e.preventDefault()
      e.stopPropagation()
      setIsOpen(false)
    }
  }

  return (
    <div
      className={isOpen && (suggestions.length > 0 || showCreate) ? 'tag-input tag-input--open' : 'tag-input'}
      ref={wrapRef}
    >
      <div
        className="tag-input__box"
        onClick={() => {
          setIsOpen(true)
          inputRef.current?.focus()
        }}
      >
        {tags.map((tag, i) => (
          <span key={tag} className="tag-input__chip">
            {tag}
            <button
              type="button"
              className="tag-input__chip-remove"
              onClick={e => { e.stopPropagation(); removeTag(i) }}
              aria-label={`Remove tag ${tag}`}
            >
              ×
            </button>
          </span>
        ))}
        <input
          ref={inputRef}
          className="tag-input__input"
          value={inputValue}
          onChange={e => {
            setInputValue(e.target.value)
            setIsOpen(true)
            setHighlight(-1)
          }}
          onFocus={() => setIsOpen(true)}
          onKeyDown={handleKeyDown}
          placeholder={tags.length === 0 ? 'Add tags...' : ''}
        />
      </div>

      {/* Suggestions dropdown — shown only while focused with matches/creatable. */}
      {isOpen && (suggestions.length > 0 || showCreate) && (
        <ul className="tag-input__dropdown" role="listbox">
          {suggestions.map((tag, i) => (
            <li
              key={tag}
              role="option"
              aria-selected={i === highlight}
              className={
                i === highlight
                  ? 'tag-input__option tag-input__option--active'
                  : 'tag-input__option'
              }
              onMouseEnter={() => setHighlight(i)}
              onMouseDown={e => { e.preventDefault(); addTag(tag) }}
            >
              <Icon
                name="tag"
                size={12}
                color={i === highlight ? 'var(--color-primary)' : 'var(--color-text-tertiary)'}
              />
              {tag}
              {lc && tag.toLowerCase().startsWith(lc) && (
                <span style={{ marginLeft: 'auto', fontSize: 11, color: 'var(--color-text-tertiary)' }}>↵</span>
              )}
            </li>
          ))}
          {showCreate && (
            <li
              role="option"
              aria-selected={highlight === suggestions.length}
              className={
                highlight === suggestions.length
                  ? 'tag-input__option tag-input__option--create tag-input__option--active'
                  : 'tag-input__option tag-input__option--create'
              }
              onMouseEnter={() => setHighlight(suggestions.length)}
              onMouseDown={e => { e.preventDefault(); addTag(inputValue) }}
            >
              <Icon name="plus" size={13} color="var(--color-primary)" />
              <span>
                Add <strong>&ldquo;{inputValue.trim()}&rdquo;</strong>
              </span>
            </li>
          )}
        </ul>
      )}
    </div>
  )
}

export default TagInput
