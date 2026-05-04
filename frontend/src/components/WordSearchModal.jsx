// WordSearchModal.jsx — Moji dictionary lookup modal with auto-fill.
//
// View modes (mirrored in `view` state):
//   • search  — input + result list
//   • detail  — header strip + selectable definition rows
//   • confirm — overwrite warning when auto-fill would replace user-typed data
//
// Visuals follow the redesigned dictionary modal: blurred overlay, centred
// dialog, header with bookOpen icon + 辞書検索 title, search field with leading
// icon, scrollable body. The component still owns its search/detail/abort logic.

import { useEffect, useRef, useState } from 'react'
import { getWordDetail, searchDictionary } from '../services/api'
import Icon from './Icon'

function WordSearchModal({ onClose, onApply, formSnapshot }) {

  const [query, setQuery]                   = useState('')
  const [results, setResults]               = useState([])
  const [detail, setDetail]                 = useState(null)
  const [selectedResult, setSelectedResult] = useState(null)
  const [view, setView]                     = useState('search')
  const [status, setStatus]                 = useState('idle')
  const [errorMessage, setErrorMessage]     = useState('')
  const [pendingPick, setPendingPick]       = useState(null)

  const inputRef        = useRef(null)
  const requestIdRef    = useRef(0)
  const activeAbortRef  = useRef(null)

  useEffect(() => {
    inputRef.current?.focus()
    return () => activeAbortRef.current?.abort()
  }, [])

  // Debounced live search. The cleanup cancels both the timer and any in-flight
  // fetch so a fresh keystroke supersedes the previous request cleanly.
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
      spelling:    detail?.spelling ?? '',
      reading:     detail?.reading ?? '',
      pitchAccent: detail?.pitchAccent ?? '',
      wordClass:   selectedResult?.wordClass ?? '',
      definition:  definition.text,
      examples:    definition.examples ?? [],
    }
  }

  function affectedFields(payload) {
    const snapshot = formSnapshot ?? {}
    return [
      snapshot.spelling?.trim()    && payload.spelling    ? 'Spelling'     : '',
      snapshot.reading?.trim()     && payload.reading     ? 'Reading'      : '',
      snapshot.pitchAccent?.trim() && payload.pitchAccent ? 'Pitch accent' : '',
      snapshot.wordClass?.trim()   && payload.wordClass   ? 'Word class'   : '',
      snapshot.definition?.trim()  && payload.definition  ? 'Definition'   : '',
      (snapshot.examples ?? []).some(ex => ex.trim() !== '') ? 'Examples'  : '',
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

  function handleOverlayClick(e) {
    if (e.target === e.currentTarget) handleClose()
  }

  return (
    <div className="modal-overlay" role="presentation" onClick={handleOverlayClick}>
      <div className="modal" role="dialog" aria-modal="true" aria-label="Dictionary search">

        {/* Header — visible across all view modes. */}
        <div className="modal__header">
          <Icon name="bookOpen" size={18} color="var(--color-primary)" />
          <h2 className="modal__title">辞書検索</h2>
          <button
            type="button"
            className="modal__close"
            onClick={handleClose}
            aria-label="Close"
          >
            <Icon name="x" size={18} />
          </button>
        </div>

        {/* Search field — only relevant in the list view. Detail view replaces it
            with a Back link inside the body. */}
        {view === 'search' && (
          <div className="modal__search">
            <div className="modal__search-wrap">
              <span className="modal__search-icon">
                <Icon name="search" size={15} />
              </span>
              <input
                ref={inputRef}
                className="modal__search-input"
                type="search"
                value={query}
                onChange={e => setQuery(e.target.value)}
                placeholder="Search Moji dictionary..."
                aria-label="Search Moji dictionary"
              />
            </div>
          </div>
        )}

        <div className="modal__body">

          {/* Search results */}
          {view === 'search' && (
            <>
              {status === 'idle' && (
                <p className="modal__state">単語を入力して検索してください</p>
              )}
              {status === 'loading' && (
                <p className="modal__state">Searching…</p>
              )}
              {status === 'empty' && (
                <p className="modal__state">結果が見つかりませんでした</p>
              )}
              {status === 'error' && (
                <div className="modal__error">
                  <p>{errorMessage}</p>
                  <button
                    type="button"
                    className="secondary-button"
                    onClick={() => runSearch(query.trim())}
                  >
                    Retry
                  </button>
                </div>
              )}
              {status === 'ok' && results.map(result => (
                <button
                  key={result.wordId}
                  type="button"
                  className="dict-result"
                  onClick={() => fetchDetail(result)}
                >
                  <span className="dict-result__head">
                    <span className="dict-result__spelling">{result.title}</span>
                  </span>
                  {result.excerpt && (
                    <span className="dict-result__excerpt">{result.excerpt}</span>
                  )}
                </button>
              ))}
            </>
          )}

          {/* Detail view */}
          {view === 'detail' && (
            <div className="dict-detail">
              <button
                type="button"
                className="modal__back"
                onClick={() => setView('search')}
              >
                <Icon name="arrowLeft" size={14} />
                検索結果に戻る
              </button>

              {status === 'loading' && (
                <p className="modal__state">Loading details…</p>
              )}

              {status === 'error' && (
                <div className="modal__error">
                  <p>{errorMessage}</p>
                  {selectedResult && (
                    <button
                      type="button"
                      className="secondary-button"
                      onClick={() => fetchDetail(selectedResult)}
                    >
                      Retry
                    </button>
                  )}
                </div>
              )}

              {status === 'ok' && detail && (
                <>
                  <div className="dict-detail__head">
                    <strong>{detail.spelling}</strong>
                    {detail.reading && (
                      <span className="dict-detail__head-reading">{detail.reading}</span>
                    )}
                    {detail.pitchAccent && (
                      <span className="dict-detail__head-pitch">{detail.pitchAccent}</span>
                    )}
                    {selectedResult?.wordClass && (
                      <span className="tag-chip">{selectedResult.wordClass}</span>
                    )}
                  </div>

                  {detail.definitions.length === 0 ? (
                    <p className="modal__state">No Japanese definitions found.</p>
                  ) : detail.definitions.map(def => (
                    <button
                      key={def.id}
                      type="button"
                      className="dict-definition"
                      onClick={() => handleDefinitionPick(def)}
                    >
                      <span className="dict-definition__text">{def.text}</span>
                      {def.examples.map(example => (
                        <span key={example} className="dict-definition__example">
                          • {example}
                        </span>
                      ))}
                    </button>
                  ))}
                </>
              )}
            </div>
          )}

          {/* Overwrite confirm */}
          {view === 'confirm' && pendingPick && (
            <>
              <div className="dict-confirm">
                <p>Auto-fill will replace these fields:</p>
                <ul>
                  {pendingPick.fields.map(field => <li key={field}>{field}</li>)}
                </ul>
              </div>
              <div className="dict-confirm__actions">
                <button
                  type="button"
                  className="secondary-button"
                  onClick={() => { setPendingPick(null); setView('detail') }}
                >
                  Cancel
                </button>
                <button
                  type="button"
                  className="primary-button"
                  onClick={() => applyPayload(pendingPick.payload)}
                >
                  Confirm
                </button>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  )
}

export default WordSearchModal
