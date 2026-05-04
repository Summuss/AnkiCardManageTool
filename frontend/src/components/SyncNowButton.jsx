// SyncNowButton.jsx — compact pill button with sync icon, label, count badge.
//
// Behaviour is unchanged from the original: poll status on mount, run sync on
// click, surface a brief feedback line. Only the visuals were lifted to match
// the new design system (icon, badge, hide label on small screens).

import { useEffect, useState } from 'react'
import { getAnkiConnectStatus, syncAnkiNow } from '../services/api'
import Icon from './Icon'

function SyncNowButton({ onSynced }) {

  const [status, setStatus]           = useState(null)
  const [isSyncing, setIsSyncing]     = useState(false)
  const [message, setMessage]         = useState('')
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
      <button
        type="button"
        className="sync-now__button"
        onClick={handleSyncNow}
        disabled={isSyncing}
        title={status?.error || status?.accountSyncError || undefined}
      >
        <span className={isSyncing ? 'sync-now__icon sync-now__icon--spinning' : 'sync-now__icon'}>
          <Icon name="sync" size={14} />
        </span>
        <span className="sync-now__label">
          {isSyncing ? 'Syncing…' : 'Sync'}
        </span>
        {pendingCount > 0 && (
          <span className="sync-now__count">{pendingCount}</span>
        )}
      </button>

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
