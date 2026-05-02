// AudioWarningBadge.jsx — small icon badge shown when a card's audio is incomplete.
//
// Props:
//   (none) — the badge is self-contained; the parent decides whether to render it.
//
// Usage: <AudioWarningBadge /> inside a CardListItem when card.hasMissingAudio is true.

function AudioWarningBadge() {
  return (
    // The wrapper is focusable so keyboard and touch users get the same tooltip
    // affordance as mouse users through the global :focus styles.
    <span
      className="audio-warning-badge"
      aria-label="Some audio is missing"
      tabIndex="0"
    >
      {/* Warning icon — visible at all times when the badge is rendered */}
      <span>⚠</span>

      {/* Tooltip text — visible on hover via the event handlers above */}
      <span className="audio-warning-badge__tooltip">
        Some audio is missing — open the card to regenerate
      </span>
    </span>
  )
}

export default AudioWarningBadge
