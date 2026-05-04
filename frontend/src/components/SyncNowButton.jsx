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

  // messageTone maps the latest feedback to small, stable visual states.
  const [messageTone, setMessageTone] = useState('neutral')

  useEffect(() => {
    getAnkiConnectStatus()
      .then(setStatus)
      .catch(() => {
        setMessage('Status unavailable')
        setMessageTone('warning')
      })
  }, [])

  const pendingCount = pendingWorkCount(status)

  async function handleSyncNow() {
    setIsSyncing(true)
    setMessage('')
    setMessageTone('neutral')
    try {
      const nextStatus = await syncAnkiNow()
      setStatus(nextStatus)
      setMessage(statusMessage(nextStatus))
      setMessageTone(statusTone(nextStatus))
      onSynced?.()
    } catch (error) {
      setMessage(error.message || 'Sync failed')
      setMessageTone('warning')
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
        title={status?.error || status?.accountSyncError || undefined}
      >
        <span>{isSyncing ? 'Syncing…' : 'Sync now'}</span>
        {pendingCount > 0 && <span className="sync-now__count">{pendingCount}</span>}
      </button>

      {/* Short status text stays outside the button so long errors cannot resize it. */}
      {message && (
        <span className={`sync-now__message sync-now__message--${messageTone}`}>
          {message}
        </span>
      )}
    </div>
  )
}

function pendingWorkCount(status) {
  return (status?.pendingCardCount ?? 0)
    + (status?.pendingDeletionCount ?? 0)
    + (status?.failedCardCount ?? 0)
}

function statusMessage(status) {
  if (!status?.reachable) return 'Anki unreachable'

  const pendingCount = pendingWorkCount(status)
  if (pendingCount > 0) return `${pendingCount} pending`

  if (status.accountSyncState === 'FAILED') {
    return status.accountSyncError || 'AnkiWeb sync failed'
  }

  return status.accountSyncState === 'SYNCED' ? 'Up to date' : 'Local sync complete'
}

function statusTone(status) {
  if (!status?.reachable) return 'warning'
  if (pendingWorkCount(status) > 0) return 'warning'
  return status.accountSyncState === 'FAILED' ? 'attention' : 'ok'
}

export default SyncNowButton
