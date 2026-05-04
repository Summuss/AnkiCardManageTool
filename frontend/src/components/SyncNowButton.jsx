// SyncNowButton.jsx — small Anki Connect status badge plus manual sync command.
//
// The backend owns all Anki Connect traffic; this component only asks the backend
// for cached status and triggers the server-side reconciliation endpoint.

import { useEffect, useState } from 'react'
import { getAnkiConnectStatus, syncAnkiNow } from '../services/api'

function SyncNowButton({ onSynced }) {

  // status mirrors /api/anki-connect/status so the button can show pending work.
  const [status, setStatus] = useState(null)

  // isSyncing disables the button while POST /sync-now is in flight.
  const [isSyncing, setIsSyncing] = useState(false)

  // message gives brief feedback after a manual sync attempt.
  const [message, setMessage] = useState('')

  useEffect(() => {
    getAnkiConnectStatus()
      .then(setStatus)
      .catch(() => setMessage('Status unavailable'))
  }, [])

  const pendingCount = (status?.pendingCardCount ?? 0)
    + (status?.pendingDeletionCount ?? 0)
    + (status?.failedCardCount ?? 0)

  async function handleSyncNow() {
    setIsSyncing(true)
    setMessage('')
    try {
      const nextStatus = await syncAnkiNow()
      setStatus(nextStatus)
      const nextPending = (nextStatus.pendingCardCount ?? 0)
        + (nextStatus.pendingDeletionCount ?? 0)
        + (nextStatus.failedCardCount ?? 0)
      setMessage(nextStatus.reachable
        ? (nextPending === 0 ? 'Up to date' : `${nextPending} pending`)
        : 'Anki unreachable')
      onSynced?.()
    } catch (error) {
      setMessage(error.message || 'Sync failed')
    } finally {
      setIsSyncing(false)
    }
  }

  return (
    <div className="sync-now">
      {/* One command button: pending count is a compact badge inside the same control. */}
      <button
        type="button"
        className="sync-now__button"
        onClick={handleSyncNow}
        disabled={isSyncing}
        title={status?.error || undefined}
      >
        <span>{isSyncing ? 'Syncing…' : 'Sync now'}</span>
        {pendingCount > 0 && <span className="sync-now__count">{pendingCount}</span>}
      </button>

      {/* Short status text stays outside the button so long errors cannot resize it. */}
      {message && <span className="sync-now__message">{message}</span>}
    </div>
  )
}

export default SyncNowButton
