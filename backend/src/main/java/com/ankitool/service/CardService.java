package com.ankitool.service;

import com.ankitool.ankiconnect.AnkiConnectException;
import com.ankitool.ankiconnect.AnkiConnectService;
import com.ankitool.ankiconnect.PendingDeletion;
import com.ankitool.ankiconnect.PendingDeletionRepository;
import com.ankitool.exception.CardNotFoundException;
import com.ankitool.model.AudioClip;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.SyncState;
import com.ankitool.model.VocabularyCard;
import com.ankitool.repository.CardRepository;
import com.ankitool.tts.TtsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class CardService {

    private final CardRepository repository;
    private final TtsService ttsService;
    private final AnkiConnectService ankiConnectService;
    private final PendingDeletionRepository pendingDeletionRepository;

    // TtsService is optional-style: injected but gracefully handles absent client internally.
    @Autowired
    public CardService(CardRepository repository,
                       TtsService ttsService,
                       AnkiConnectService ankiConnectService,
                       PendingDeletionRepository pendingDeletionRepository) {
        this.repository = repository;
        this.ttsService = ttsService;
        this.ankiConnectService = ankiConnectService;
        this.pendingDeletionRepository = pendingDeletionRepository;
    }

    public CardService(CardRepository repository, TtsService ttsService) {
        this(repository, ttsService, null, null);
    }

    // Return all cards, or filter by type when typeFilter is present.
    // Optional.map replaces an if/else, keeping the Stream-first style.
    public List<Card> list(Optional<CardType> typeFilter) {
        return typeFilter
                .map(repository::findAllByType)
                .orElseGet(repository::findAll);
    }

    // Fetch a single card; throw a domain exception if it does not exist.
    public Card get(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new CardNotFoundException(id));
    }

    // Persist a new card, stamping both timestamp fields before saving.
    // Tags are normalised (trim + lowercase) before save so duplicates collapse.
    // For VocabularyCard: synthesize audio for every non-empty aspect in parallel before saving.
    // TTS failures are silently swallowed — the card is saved with null audio slots.
    public Card create(Card card) {
        Instant now = Instant.now();
        card.setCreatedAt(now);
        card.setUpdatedAt(now);
        normalizeTags(card);
        if (card instanceof VocabularyCard vc) {
            normalizeExampleSkips(vc);
            normalizeVocabularyText(vc);
            generateAllAudio(vc);
        }
        card.setSyncState(SyncState.PENDING);
        Card saved = repository.save(card);
        return syncAfterLocalSave(saved);
    }

    // Replace the mutable fields of an existing card.
    // id and createdAt are copied from the stored record so they cannot drift.
    // Tags are normalised (trim + lowercase) before save so duplicates collapse.
    // For VocabularyCard: selectively regenerate only aspects whose text changed or whose
    // audio slot is still null (retry-on-save behaviour, per contracts/api.md).
    public Card update(String id, Card incoming) {
        Card existing = get(id);
        incoming.setId(existing.getId());
        incoming.setType(existing.getType());
        incoming.setCreatedAt(existing.getCreatedAt());
        incoming.setAnkiNoteId(existing.getAnkiNoteId());
        incoming.setSyncState(SyncState.PENDING);
        incoming.setUpdatedAt(Instant.now());
        normalizeTags(incoming);
        if (incoming instanceof VocabularyCard incomingVc && existing instanceof VocabularyCard existingVc) {
            normalizeExampleSkips(incomingVc);
            normalizeVocabularyText(incomingVc);
            regenerateChangedAudio(incomingVc, existingVc);
        }
        Card saved = repository.save(incoming);
        return syncAfterLocalSave(saved);
    }

    // Verify the card exists (throws CardNotFoundException if not), then remove it.
    public void delete(String id) {
        Card existing = get(id);
        repository.deleteById(id);
        if (existing.getAnkiNoteId() != null && ankiConnectService != null && pendingDeletionRepository != null) {
            try {
                ankiConnectService.deleteNote(existing.getAnkiNoteId());
            } catch (AnkiConnectException ex) {
                pendingDeletionRepository.save(PendingDeletion.forNoteId(existing.getAnkiNoteId()));
            }
        }
    }

    private Card syncAfterLocalSave(Card saved) {
        if (ankiConnectService == null) {
            return saved;
        }
        Card synced = ankiConnectService.syncUpsert(saved);
        return repository.save(synced);
    }

    // --- Audio helpers ---

    /**
     * Synthesize audio for every non-empty aspect of a brand-new VocabularyCard.
     * All aspects are dispatched in parallel via TtsService.synthesizeAll.
     * Operates on the card in place; never throws even if TTS fails entirely.
     */
    void generateAllAudio(VocabularyCard vc) {
        // Build the aspect-text map for the audio-bearing named fields (US3: reading removed —
        // it shares spelling's audio at render time, so no separate TTS call is made).
        // Skip flag gates each entry: when ON, we never call TTS for that aspect (FR-004).
        Map<String, String> aspects = new HashMap<>();
        if (isNonEmpty(vc.getSpelling())   && !vc.isSpellingAudioSkip())   aspects.put("spelling",   vc.getSpelling());
        if (isNonEmpty(vc.getDefinition()) && !vc.isDefinitionAudioSkip()) aspects.put("definition", vc.getDefinition());

        // Add example aspects as indexed keys so we can fan-out and fan-in correctly.
        // Per-example skip flag gates each entry the same way.
        List<String> examples = vc.getExamples();
        List<Boolean> exSkips = vc.getExampleAudioSkips();
        IntStream.range(0, examples.size())
                .filter(i -> isNonEmpty(examples.get(i)) && !skipForExample(exSkips, i))
                .forEach(i -> aspects.put("example_" + i, examples.get(i)));

        // Even with empty aspects we still need to ensure named-field assignments
        // honour the skip flags (e.g. existing in-memory audio cleared if skip toggled ON).
        Map<String, Optional<AudioClip>> results = aspects.isEmpty()
                ? Map.of()
                : ttsService.synthesizeAll(aspects);

        // Assign the named fields. Skipped aspects always end up null regardless of result map.
        vc.setSpellingAudio(  vc.isSpellingAudioSkip()   ? null : results.getOrDefault("spelling",   Optional.empty()).orElse(null));
        vc.setDefinitionAudio(vc.isDefinitionAudioSkip() ? null : results.getOrDefault("definition", Optional.empty()).orElse(null));

        // Rebuild the exampleAudios list in index order — skipped indices stay null.
        List<AudioClip> exampleAudios = IntStream.range(0, examples.size())
                .mapToObj(i -> skipForExample(exSkips, i)
                        ? null
                        : results.getOrDefault("example_" + i, Optional.empty()).orElse(null))
                .collect(Collectors.toCollection(ArrayList::new));
        vc.setExampleAudios(exampleAudios);
    }

    /**
     * Selectively regenerate audio for changed or missing aspects when updating a VocabularyCard.
     *
     * Rules (per contracts/api.md):
     * - If the aspect text changed: queue regeneration.
     * - If the aspect text is unchanged but non-empty and audio is null: queue regeneration (retry).
     * - If the aspect text is unchanged and audio is present: carry the existing AudioClip forward.
     * - For examples: element-wise compare; removed examples drop their audio slot; new/changed
     *   examples queue regeneration.
     */
    void regenerateChangedAudio(VocabularyCard incoming, VocabularyCard existing) {
        // Build aspects that need regeneration.
        // Skip flag wins: a skipped aspect is never queued AND its audio is forced to null
        // (this satisfies FR-005 — toggling OFF→ON deletes any previously stored audio).
        Map<String, String> toRegen = new HashMap<>();

        if (!incoming.isSpellingAudioSkip()
                && needsRegen(incoming.getSpelling(), existing.getSpelling(), existing.getSpellingAudio()))
            toRegen.put("spelling", incoming.getSpelling());
        if (!incoming.isDefinitionAudioSkip()
                && needsRegen(incoming.getDefinition(), existing.getDefinition(), existing.getDefinitionAudio()))
            toRegen.put("definition", incoming.getDefinition());
        // Reading deliberately omitted (US3 — reading shares spelling's audio at render time).

        List<String> newExamples = incoming.getExamples();
        List<String> oldExamples = existing.getExamples();
        List<AudioClip> oldAudios = existing.getExampleAudios();
        List<Boolean>   newSkips  = incoming.getExampleAudioSkips();

        IntStream.range(0, newExamples.size()).forEach(i -> {
            if (skipForExample(newSkips, i)) return; // skipped → no TTS call
            String newText = newExamples.get(i);
            String oldText = i < oldExamples.size() ? oldExamples.get(i) : null;
            AudioClip oldAudio = i < oldAudios.size() ? oldAudios.get(i) : null;
            if (needsRegen(newText, oldText, oldAudio)) {
                toRegen.put("example_" + i, newText);
            }
        });

        // Dispatch parallel synthesis only for aspects that need it.
        Map<String, Optional<AudioClip>> results = toRegen.isEmpty()
                ? Map.of()
                : ttsService.synthesizeAll(toRegen);

        // Resolve spelling audio. Skip ON → final audio is null (deletes any prior clip on save).
        incoming.setSpellingAudio(
                incoming.isSpellingAudioSkip()
                        ? null
                        : resolveAudio("spelling", results, existing.getSpellingAudio(),
                                incoming.getSpelling(), existing.getSpelling()));
        // Reading no longer has its own audio (US3) — nothing to resolve here.
        // Resolve definition audio.
        incoming.setDefinitionAudio(
                incoming.isDefinitionAudioSkip()
                        ? null
                        : resolveAudio("definition", results, existing.getDefinitionAudio(),
                                incoming.getDefinition(), existing.getDefinition()));

        // Rebuild exampleAudios: skipped → null; otherwise carry existing or use new result.
        List<AudioClip> newAudios = IntStream.range(0, newExamples.size())
                .mapToObj(i -> {
                    if (skipForExample(newSkips, i)) return null;
                    String key = "example_" + i;
                    if (results.containsKey(key)) {
                        // This example was queued for regen — use the result (may be null on failure).
                        return results.get(key).orElse(null);
                    }
                    // Example text is unchanged and audio was present — carry it forward.
                    return i < oldAudios.size() ? oldAudios.get(i) : null;
                })
                .collect(Collectors.toCollection(ArrayList::new));
        incoming.setExampleAudios(newAudios);
    }

    // Returns true if TTS should be called for this aspect.
    private boolean needsRegen(String newText, String oldText, AudioClip existingAudio) {
        if (!isNonEmpty(newText)) return false; // source is blank → no audio needed
        if (!Objects.equals(newText, oldText)) return true; // text changed
        return existingAudio == null; // text same but audio is missing → retry
    }

    // Picks the audio value for a named aspect after regen results are in.
    private AudioClip resolveAudio(String key,
                                   Map<String, Optional<AudioClip>> results,
                                   AudioClip existingAudio,
                                   String newText, String oldText) {
        if (results.containsKey(key)) {
            // Was regenerated (or attempted) — use result (may be null on failure).
            return results.get(key).orElse(null);
        }
        if (Objects.equals(newText, oldText)) {
            // Unchanged — carry the existing audio forward.
            return existingAudio;
        }
        // Text changed to blank → no audio.
        return null;
    }

    /**
     * Synthesize audio only for aspects that are currently missing (null audio + non-empty text).
     * Aspects that already have audio are left untouched.
     * Used by the /regenerate-audio endpoint.
     */
    public void generateAllAudioForMissing(VocabularyCard vc) {
        // Build aspects map — only missing slots, and only those that are NOT skipped (FR-004).
        Map<String, String> aspects = new HashMap<>();
        if (isNonEmpty(vc.getSpelling()) && vc.getSpellingAudio() == null && !vc.isSpellingAudioSkip())
            aspects.put("spelling", vc.getSpelling());
        if (isNonEmpty(vc.getDefinition()) && vc.getDefinitionAudio() == null && !vc.isDefinitionAudioSkip())
            aspects.put("definition", vc.getDefinition());
        // Reading deliberately omitted (US3 — reading shares spelling's audio at render time).

        List<String> examples = vc.getExamples();
        List<AudioClip> existingAudios = vc.getExampleAudios();
        List<Boolean>   exSkips        = vc.getExampleAudioSkips();
        IntStream.range(0, examples.size())
                .filter(i -> isNonEmpty(examples.get(i))
                             && (i >= existingAudios.size() || existingAudios.get(i) == null)
                             && !skipForExample(exSkips, i))
                .forEach(i -> aspects.put("example_" + i, examples.get(i)));

        if (aspects.isEmpty()) return;

        Map<String, Optional<AudioClip>> results = ttsService.synthesizeAll(aspects);

        // Apply results for named fields (only overwrite if regenerated).
        if (results.containsKey("spelling"))
            vc.setSpellingAudio(results.get("spelling").orElse(null));
        if (results.containsKey("definition"))
            vc.setDefinitionAudio(results.get("definition").orElse(null));
        // Reading not present in the aspects map (US3) so never appears in results.

        // Rebuild exampleAudios merging existing + newly generated.
        List<AudioClip> merged = IntStream.range(0, examples.size())
                .mapToObj(i -> {
                    String key = "example_" + i;
                    if (results.containsKey(key)) {
                        return results.get(key).orElse(null);
                    }
                    return i < existingAudios.size() ? existingAudios.get(i) : null;
                })
                .collect(Collectors.toCollection(ArrayList::new));
        vc.setExampleAudios(merged);
    }

    // Saves a card and updates updatedAt without going through the full create/update flow.
    // Used by the regenerate-audio endpoint after audio has been updated in place.
    public Card saveOnly(VocabularyCard vc) {
        vc.setUpdatedAt(Instant.now());
        Card saved = repository.save(vc);
        return syncAfterLocalSave(saved);
    }

    private boolean isNonEmpty(String s) {
        return s != null && !s.isBlank();
    }

    // Pads or truncates exampleAudioSkips so it matches examples.size() exactly.
    // Missing tail entries default to false (audio enabled). Called by create() and update()
    // before any audio work so downstream code can index into both lists safely.
    private void normalizeExampleSkips(VocabularyCard vc) {
        int target = vc.getExamples().size();
        List<Boolean> current = vc.getExampleAudioSkips();
        // Build a fresh list from the existing entries (truncated) plus padding to `target`.
        List<Boolean> aligned = IntStream.range(0, target)
                .mapToObj(i -> i < current.size() && current.get(i) != null ? current.get(i) : Boolean.FALSE)
                .collect(Collectors.toCollection(ArrayList::new));
        vc.setExampleAudioSkips(aligned);
    }

    // Returns true iff the per-example skip flag at index i is set (defensively false otherwise).
    private boolean skipForExample(List<Boolean> exSkips, int i) {
        return exSkips != null && i < exSkips.size() && Boolean.TRUE.equals(exSkips.get(i));
    }

    // Normalize all tags on a card in-place: trim, lowercase, and deduplicate.
    // Blank strings are dropped. Preserves insertion order via LinkedHashSet.
    private void normalizeTags(Card card) {
        if (card.getTags() == null) return;
        card.setTags(
                card.getTags().stream()
                        .filter(t -> t != null && !t.isBlank())
                        .map(TagService::normalize)
                        .collect(Collectors.toCollection(LinkedHashSet::new))
        );
    }

    private void normalizeVocabularyText(VocabularyCard vc) {
        vc.setWordClass(trimToEmpty(vc.getWordClass()));
    }

    private String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
