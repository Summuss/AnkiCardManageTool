// WordSearchModal.jsx — lookup modal for Moji dictionary search and auto-fill.
//
// This is intentionally one plain functional component. State is visible in this
// file: query/results/detail/view/status/error/pendingPick, plus refs for focus
// and stale-response guards.

import { useEffect, useRef, useState } from 'react'
import { getWordDetail, searchDictionary } from '../services/api'

function WordSearchModal({ onClose, onApply, formSnapshot }) {

  // query — the text currently typed in the search field.
  const [query, setQuery] = useState('')

  // results — the last successful search result list from /api/dictionary/search.
  const [results, setResults] = useState([])

  // detail — the projected detail view for the selected result.
  const [detail, setDetail] = useState(null)

  // selectedResult — remembers the row clicked so detail retry knows which wordId to fetch.
  const [selectedResult, setSelectedResult] = useState(null)

  // view — flat top-level mode switch: search list, detail, or overwrite confirm.
  const [view, setView] = useState('search')

  // status — idle/loading/ok/empty/error for the currently visible view.
  const [status, setStatus] = useState('idle')

  // errorMessage — inline error text shown only when status === 'error'.
  const [errorMessage, setErrorMessage] = useState('')

  // pendingPick — held while the confirm view asks permission to overwrite form data.
  const [pendingPick, setPendingPick] = useState(null)

  // inputRef focuses the modal search box as soon as the modal mounts.
  const inputRef = useRef(null)

  // requestIdRef tags in-flight search/detail calls so stale responses are discarded.
  const requestIdRef = useRef(0)

  // activeAbortRef cancels an older fetch when a newer search/detail request starts.
  const activeAbortRef = useRef(null)

  useEffect(() => {
    inputRef.current?.focus()
    return () => activeAbortRef.current?.abort()
  }, [])

  // Debounced live search: wait 300 ms after the last keystroke before calling
  // the backend proxy. Cleanup cancels both the timer and any in-flight fetch.
  useEffect(() => {
    if (view !== 'search') return undefined

    const trimmed = query.trim()
    if (trimmed === '') {
      requestIdRef.current += 1
      activeAbortRef.current?.abort()
      setResults([])
      setStatus('idle')
      setErrorMessage('')
      return undefined
    }

    setStatus('loading')
    setErrorMessage('')
    const requestId = requestIdRef.current + 1
    requestIdRef.current = requestId
    activeAbortRef.current?.abort()
    const timer = setTimeout(() => {
      runSearch(trimmed, requestId)
    }, 300)

    return () => clearTimeout(timer)
  }, [query, view])

  function runSearch(text, existingRequestId) {
    const requestId = existingRequestId ?? requestIdRef.current + 1
    requestIdRef.current = requestId
    activeAbortRef.current?.abort()
    const controller = new AbortController()
    activeAbortRef.current = controller

    searchDictionary(text, { signal: controller.signal })
      .then(data => {
        if (requestId !== requestIdRef.current) return
        setResults(data)
        setStatus(data.length > 0 ? 'ok' : 'empty')
        setErrorMessage('')
      })
      .catch(error => {
        if (error.name === 'AbortError' || requestId !== requestIdRef.current) return
        setResults([])
        setStatus('error')
        setErrorMessage(error.message || 'Dictionary search failed.')
      })
  }

  function fetchDetail(result) {
    const requestId = requestIdRef.current + 1
    requestIdRef.current = requestId
    activeAbortRef.current?.abort()
    const controller = new AbortController()
    activeAbortRef.current = controller

    setSelectedResult({
      ...result,
      wordClass: result.wordClass?.trim() ?? '',
    })
    setDetail(null)
    setView('detail')
    setStatus('loading')
    setErrorMessage('')

    getWordDetail(result.wordId, { signal: controller.signal })
      .then(data => {
        if (requestId !== requestIdRef.current) return
        setDetail(data)
        setStatus('ok')
      })
      .catch(error => {
        if (error.name === 'AbortError' || requestId !== requestIdRef.current) return
        setStatus('error')
        setErrorMessage(error.message || 'Dictionary detail lookup failed.')
      })
  }

  function buildPayload(definition) {
    return {
      spelling: detail?.spelling ?? '',
      reading: detail?.reading ?? '',
      pitchAccent: detail?.pitchAccent ?? '',
      wordClass: selectedResult?.wordClass ?? '',
      definition: definition.text,
      examples: definition.examples ?? [],
    }
  }

  function affectedFields(payload) {
    const snapshot = formSnapshot ?? {}
    return [
      snapshot.spelling?.trim() && payload.spelling ? 'Spelling' : '',
      snapshot.reading?.trim() && payload.reading ? 'Reading' : '',
      snapshot.pitchAccent?.trim() && payload.pitchAccent ? 'Pitch accent' : '',
      snapshot.wordClass?.trim() && payload.wordClass ? 'Word class' : '',
      snapshot.definition?.trim() && payload.definition ? 'Definition' : '',
      (snapshot.examples ?? []).some(example => example.trim() !== '') ? 'Examples' : '',
    ].filter(Boolean)
  }

  function applyPayload(payload) {
    onApply(payload)
    onClose()
  }

  function handleDefinitionPick(definition) {
    const payload = buildPayload(definition)
    const fields = affectedFields(payload)
    if (fields.length > 0) {
      setPendingPick({ payload, fields })
      setView('confirm')
      return
    }
    applyPayload(payload)
  }

  function handleClose() {
    activeAbortRef.current?.abort()
    requestIdRef.current += 1
    onClose()
  }

  return (
    // Modal overlay: clicking outside is intentionally not wired to close so an
    // accidental background click cannot discard a search in progress.
    <div className="word-search-modal__overlay" role="presentation">
      {/* Dialog shell with aria-modal so screen readers treat it as a focused task. */}
      <div className="word-search-modal" role="dialog" aria-modal="true" aria-label="Dictionary search">
        {/* Header controls are available in every mode. */}
        <div className="word-search-modal__header">
          <h2 className="word-search-modal__title">検索</h2>
          <button type="button" className="secondary-button" onClick={handleClose}>Close</button>
        </div>

        {/* Search view: input, debounced status, and result rows. */}
        {view === 'search' && (
          <div className="word-search-modal__body">
            {/* The input updates query state immediately; useEffect handles debounce. */}
            <input
              ref={inputRef}
              className="field-control word-search-modal__input"
              type="search"
              value={query}
              onChange={e => setQuery(e.target.value)}
              placeholder="Search Moji dictionary"
              aria-label="Search Moji dictionary"
            />

            {/* Loading text appears for the current debounced request only. */}
            {status === 'loading' && (
              <p className="word-search-modal__state">Searching…</p>
            )}

            {/* Empty query shows no noisy text; zero-result searches do. */}
            {status === 'empty' && (
              <p className="word-search-modal__state">No matches found.</p>
            )}

            {/* Error state clears stale results and offers an explicit retry. */}
            {status === 'error' && (
              <div className="word-search-modal__error">
                <p>{errorMessage}</p>
                <button type="button" onClick={() => runSearch(query.trim())}>Retry</button>
              </div>
            )}

            {/* Result rows are buttons so keyboard users can pick entries directly. */}
            {status === 'ok' && (
              <div className="word-search-modal__results">
                {results.map(result => (
                  <button
                    key={result.wordId}
                    type="button"
                    className="word-search-modal__result"
                    onClick={() => fetchDetail(result)}
                  >
                    <span className="word-search-modal__result-title">{result.title}</span>
                    {result.excerpt && (
                      <span className="word-search-modal__result-excerpt">{result.excerpt}</span>
                    )}
                  </button>
                ))}
              </div>
            )}
          </div>
        )}

        {/* Detail view: loading/error states plus grouped definitions and examples. */}
        {view === 'detail' && (
          <div className="word-search-modal__body">
            {/* Back keeps query/results intact without re-searching. */}
            <button type="button" className="link-button" onClick={() => setView('search')}>
              Back to results
            </button>

            {/* Detail loading state while a selected row fetches word data. */}
            {status === 'loading' && (
              <p className="word-search-modal__state">Loading details…</p>
            )}

            {/* Detail error state retries the selected row, not the whole search. */}
            {status === 'error' && (
              <div className="word-search-modal__error">
                <p>{errorMessage}</p>
                {selectedResult && (
                  <button type="button" onClick={() => fetchDetail(selectedResult)}>Retry</button>
                )}
              </div>
            )}

            {/* Detail content shows the source word and one selectable block per definition. */}
            {status === 'ok' && detail && (
              <div className="word-search-modal__detail">
                {/* Word summary: these fields map directly into the vocabulary form. */}
                <div className="word-search-modal__summary">
                  <strong>{detail.spelling}</strong>
                  {detail.reading && <span>{detail.reading}</span>}
                  {detail.pitchAccent && <span>{detail.pitchAccent}</span>}
                  {selectedResult?.wordClass && (
                    <span className="word-search-modal__word-class">
                      {selectedResult.wordClass}
                    </span>
                  )}
                </div>

                {/* Definitions stay grouped with their own examples so the pick is precise. */}
                <div className="word-search-modal__definitions">
                  {detail.definitions.length === 0 ? (
                    <p className="word-search-modal__state">No Japanese definitions found.</p>
                  ) : detail.definitions.map(definition => (
                    <button
                      key={definition.id}
                      type="button"
                      className="word-search-modal__definition"
                      onClick={() => handleDefinitionPick(definition)}
                    >
                      <span className="word-search-modal__definition-text">{definition.text}</span>
                      {definition.examples.length > 0 && (
                        <span className="word-search-modal__examples">
                          {definition.examples.map(example => (
                            <span key={example} className="word-search-modal__example">{example}</span>
                          ))}
                        </span>
                      )}
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>
        )}

        {/* Confirm view: shown only when auto-fill would replace non-empty form fields. */}
        {view === 'confirm' && pendingPick && (
          <div className="word-search-modal__body">
            {/* Warning text lists exactly which fields currently contain user data. */}
            <div className="word-search-modal__confirm">
              <p>Auto-fill will replace these fields:</p>
              <ul>
                {pendingPick.fields.map(field => <li key={field}>{field}</li>)}
              </ul>
            </div>

            {/* Confirm applies the held payload; cancel returns to the same detail view. */}
            <div className="word-search-modal__actions">
              <button type="button" className="primary-button" onClick={() => applyPayload(pendingPick.payload)}>
                Confirm
              </button>
              <button
                type="button"
                className="secondary-button"
                onClick={() => { setPendingPick(null); setView('detail') }}
              >
                Cancel
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

export default WordSearchModal
