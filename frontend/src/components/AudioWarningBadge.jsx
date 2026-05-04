// AudioWarningBadge.jsx — small icon badge shown when a card's audio is incomplete.

import Icon from './Icon'

function AudioWarningBadge() {
  return (
    <span
      className="audio-warning-badge"
      aria-label="Some audio is missing"
      tabIndex="0"
    >
      <Icon name="warning" size={14} />
      <span className="audio-warning-badge__tooltip">
        Some audio is missing — open the card to regenerate
      </span>
    </span>
  )
}

export default AudioWarningBadge
