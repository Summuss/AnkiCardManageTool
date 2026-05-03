// AudioPlayButton.jsx — small ▶ button that plays one aspect's audio clip.
//
// Used by VocabularyForm next to spelling, definition, and each example whenever
// the loaded card's audioStatus reports that aspect as "present".
//
// Props:
//   url   — string, the GET URL that returns the audio bytes (built via api.js#audioUrl).
//           A new <Audio> instance is created on the FIRST click rather than at mount,
//           so the network request is deferred until the user actually wants to listen.
//   label — string, used as the button's aria-label for screen readers
//           (e.g. "play spelling audio", "play example 1 audio").
//
// Click semantics (per spec Q2 clarification):
//   - First click: lazily create the Audio element and call play().
//   - Re-click while playing: rewind to 0:00 and play again — never pause/resume,
//     never overlap two streams.
//
// Constitution II compliance: plain functional component, only useRef. No custom hooks,
// no abstractions, every non-trivial JSX block carries a comment.

import { useRef } from 'react'

function AudioPlayButton({ url, label }) {

  // audioRef holds the HTML5 Audio instance once we've lazily created it.
  // useRef (not useState) avoids a re-render on every click — we only need the
  // value to persist across renders, never to drive a render.
  const audioRef = useRef(null)

  // handleClick runs on every button click. The contract is:
  // (1) create the Audio object on first click only (no network call until then),
  // (2) seek to the start so re-clicks restart cleanly,
  // (3) call play() — modern browsers handle the "start while already playing" case
  //     gracefully when combined with currentTime = 0.
  function handleClick() {
    if (!audioRef.current) {
      audioRef.current = new Audio(url)
    }
    audioRef.current.currentTime = 0
    // play() returns a promise; we don't await it because the button doesn't need
    // to know when playback finished. We swallow the rejection that some browsers
    // emit when play() is interrupted by a quick second click.
    const playback = audioRef.current.play()
    if (playback && typeof playback.catch === 'function') {
      playback.catch(() => { /* interrupted by another play() — no-op */ })
    }
  }

  return (
    // Native <button> handles Enter / Space activation automatically (FR-011).
    // The ▶ glyph keeps the visual footprint tiny so the control fits inline next
    // to a text input without disturbing the row layout.
    <button
      type="button"
      className="audio-play-button"
      aria-label={label}
      onClick={handleClick}
    >
      ▶
    </button>
  )
}

export default AudioPlayButton
