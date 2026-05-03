# Phase 1 Data Model: Per-Aspect Audio Controls

**Feature**: 003-audio-field-controls
**Date**: 2026-05-03

This document captures the delta against the feature 002 model. Only `VocabularyCard` is
affected. `Card`, `GeneralCard`, `AudioClip`, and the API-side `audioStatus` projection
are referenced where they intersect.

---

## VocabularyCard

### Added fields

| Field                   | Type             | Default     | Notes                                                                  |
|-------------------------|------------------|-------------|------------------------------------------------------------------------|
| `spellingAudioSkip`     | `boolean`        | `false`     | When `true`, no TTS for spelling; spellingAudio is set to `null` on save. |
| `definitionAudioSkip`   | `boolean`        | `false`     | When `true`, no TTS for definition; definitionAudio is set to `null` on save. |
| `exampleAudioSkips`     | `List<Boolean>`  | `[]`        | Parallel to `examples`. Index `i` controls audio for `examples[i]`. Padded with `false` if shorter than `examples` on read. |

### Removed fields

| Field          | Was               | Reason for removal                                                |
|----------------|-------------------|-------------------------------------------------------------------|
| `readingAudio` | `AudioClip`       | Reading shares spelling audio (FR-012). Lazy migration: existing documents drop the field on next save (Decision 2 in research.md). |

### Unchanged fields (recap)

`id`, `type`, `tags`, `createdAt`, `updatedAt`, `spelling`, `reading`, `pitchAccent`,
`definition`, `examples`, `spellingAudio`, `definitionAudio`, `exampleAudios`.

### Validation rules

- `spelling` remains `@NotBlank` (carried over from feature 002).
- `definition` remains `@NotBlank` (carried over).
- `exampleAudioSkips.size()` MUST equal `examples.size()` after the `CardService`
  normalisation step; the form is responsible for keeping them aligned, the service
  pads or truncates with `false` defensively.
- The three skip fields have no constraints beyond their type — `boolean` cannot be
  null in Java, and `List<Boolean>` defaults to an empty list (never null).

### State transitions (skip-flag lifecycle)

For each named aspect (`spelling`, `definition`, `examples[i]`):

```
   +------------------+   user checks the box, save
   | skip = false     | -----------------------------> +-----------------+
   | audio = clip|null|                                | skip = true     |
   |                  | <----------------------------- | audio = null    |
   +------------------+   user unchecks, save           +-----------------+
            |                                                   |
            | text changes OR                                   | text changes
            | regenerate-audio called                           | OR regenerate
            | (and source text is non-empty)                    | called
            v                                                   v
   audio queued for TTS                              no TTS call (skipped)
   final audio = result|null                         final audio = null
```

Transition rules implemented in `CardService`:

- `incoming.skip = true` → final audio = `null` (deletes any prior audio on save).
- `incoming.skip = false`, `incoming.audio = null`, source text non-empty → queue TTS.
- `incoming.skip = false`, `incoming.audio` carried, source text unchanged → carry
  existing audio forward (existing behaviour).

### Example removal lifecycle (FR-007a)

When the form removes an example index `i`:

1. Form submits a `card` with `examples` shorter by one element AND
   `exampleAudioSkips` shorter by one element (form responsibility).
2. `CardService.regenerateChangedAudio` rebuilds `exampleAudios` from the new shorter
   `examples` list — the dropped index naturally disappears from `exampleAudios`.
3. The dropped index of `exampleAudioSkips` is also implicitly gone (form sent the
   shorter list).
4. Result: no orphan audio, no orphan skip flag.

---

## API projection: `audioStatus`

The API contract's derived `audioStatus` object (defined in
`specs/002-vocabulary-card-enhancements/contracts/api.md`) keeps the same shape, but
its calculation rules change:

| Aspect | Previous status calculation | New status calculation |
|--------|-----------------------------|------------------------|
| `spelling` | `present` if non-null, `missing` if non-empty source + null clip, else `not-applicable`. | Same, but additionally `not-applicable` when `spellingAudioSkip = true`. |
| `reading` | Same enum as spelling, with `readingAudio`. | Always `not-applicable` — no separate audio storage exists for reading. |
| `definition` | Same as spelling, against `definitionAudio`. | Same, but additionally `not-applicable` when `definitionAudioSkip = true`. |
| `examples[i]` | `present`/`missing`/`not-applicable` per index. | Same, but additionally `not-applicable` when `exampleAudioSkips[i] = true`. |

`hasMissingAudio` semantics are unchanged by definition (it is the boolean OR over
"missing" entries). Skipped aspects never produce "missing" entries, so they are
silently excluded from the warning indicator (FR-006).

---

## Schema migration plan

No schema migration script is needed. The Spring Data MongoDB save behaviour gives us
both directions of compatibility:

| Scenario | Behaviour |
|----------|-----------|
| Reading an existing pre-feature-003 document | Unmapped `readingAudio` is silently ignored. New skip fields default to their zero values. |
| Saving an existing pre-feature-003 document via this feature | Replace-style write drops the `readingAudio` key from the document and writes the new skip fields with their current values. |
| Reading a feature-003-saved document by older code (rollback) | New skip fields are unmapped and ignored — older code falls back to its previous "always generate audio" behaviour, which is safe. |

No data is destroyed automatically. A user-driven save is the only trigger for storage
convergence (per the spec's lazy-migration assumption).
