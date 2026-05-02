// AudioWarningBadge.jsx — small icon badge shown when a card's audio is incomplete.
//
// Props:
//   (none) — the badge is self-contained; the parent decides whether to render it.
//
// Usage: <AudioWarningBadge /> inside a CardListItem when card.hasMissingAudio is true.

function AudioWarningBadge() {

  // Container style: inline-flex keeps the icon vertically centered with surrounding text.
  const containerStyle = {
    display: 'inline-flex',
    alignItems: 'center',
    marginLeft: '0.5rem',
    position: 'relative',
    cursor: 'help',
  }

  // The icon itself — a Unicode warning symbol styled in amber to signal "not an error".
  const iconStyle = {
    fontSize: '0.85rem',
    color: '#e6a817',
    lineHeight: 1,
  }

  // Tooltip that appears on hover via CSS :hover on the container.
  // Implemented with a <span> rather than title= so it can be styled consistently.
  const tooltipStyle = {
    display: 'none',              // hidden by default; shown via the :hover rule below
    position: 'absolute',
    bottom: '130%',
    left: '50%',
    transform: 'translateX(-50%)',
    background: '#333',
    color: '#fff',
    fontSize: '0.75rem',
    padding: '4px 8px',
    borderRadius: '4px',
    whiteSpace: 'nowrap',
    pointerEvents: 'none',
    zIndex: 10,
  }

  return (
    // Using onMouseEnter/Leave to toggle the tooltip because inline styles cannot
    // target :hover pseudo-class — this keeps us framework-free (Constitution II).
    <span
      style={containerStyle}
      onMouseEnter={e => {
        // Show the tooltip by updating the child span's display property directly.
        e.currentTarget.querySelector('.audio-tooltip').style.display = 'block'
      }}
      onMouseLeave={e => {
        e.currentTarget.querySelector('.audio-tooltip').style.display = 'none'
      }}
      aria-label="Some audio is missing"
    >
      {/* Warning icon — visible at all times when the badge is rendered */}
      <span style={iconStyle}>⚠</span>

      {/* Tooltip text — visible on hover via the event handlers above */}
      <span className="audio-tooltip" style={tooltipStyle}>
        Some audio is missing — open the card to regenerate
      </span>
    </span>
  )
}

export default AudioWarningBadge
