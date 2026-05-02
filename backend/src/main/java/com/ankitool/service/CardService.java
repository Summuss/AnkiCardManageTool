package com.ankitool.service;

import com.ankitool.exception.CardNotFoundException;
import com.ankitool.model.AudioClip;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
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

    // TtsService is optional-style: injected but gracefully handles absent client internally.
    @Autowired
    public CardService(CardRepository repository, TtsService ttsService) {
        this.repository = repository;
        this.ttsService = ttsService;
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
            generateAllAudio(vc);
        }
        return repository.save(card);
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
        incoming.setUpdatedAt(Instant.now());
        normalizeTags(incoming);
        if (incoming instanceof VocabularyCard incomingVc && existing instanceof VocabularyCard existingVc) {
            regenerateChangedAudio(incomingVc, existingVc);
        }
        return repository.save(incoming);
    }

    // Verify the card exists (throws CardNotFoundException if not), then remove it.
    public void delete(String id) {
        get(id);
        repository.deleteById(id);
    }

    // --- Audio helpers ---

    /**
     * Synthesize audio for every non-empty aspect of a brand-new VocabularyCard.
     * All aspects are dispatched in parallel via TtsService.synthesizeAll.
     * Operates on the card in place; never throws even if TTS fails entirely.
     */
    void generateAllAudio(VocabularyCard vc) {
        // Build the aspect-text map for the three named fields.
        Map<String, String> aspects = new HashMap<>();
        if (isNonEmpty(vc.getSpelling()))    aspects.put("spelling",    vc.getSpelling());
        if (isNonEmpty(vc.getReading()))     aspects.put("reading",     vc.getReading());
        if (isNonEmpty(vc.getDefinition()))  aspects.put("definition",  vc.getDefinition());

        // Add example aspects as indexed keys so we can fan-out and fan-in correctly.
        List<String> examples = vc.getExamples();
        IntStream.range(0, examples.size())
                .filter(i -> isNonEmpty(examples.get(i)))
                .forEach(i -> aspects.put("example_" + i, examples.get(i)));

        if (aspects.isEmpty()) return;

        Map<String, Optional<AudioClip>> results = ttsService.synthesizeAll(aspects);

        // Assign the named fields.
        vc.setSpellingAudio(results.getOrDefault("spelling",    Optional.empty()).orElse(null));
        vc.setReadingAudio( results.getOrDefault("reading",     Optional.empty()).orElse(null));
        vc.setDefinitionAudio(results.getOrDefault("definition", Optional.empty()).orElse(null));

        // Rebuild the exampleAudios list in index order.
        List<AudioClip> exampleAudios = IntStream.range(0, examples.size())
                .mapToObj(i -> results.getOrDefault("example_" + i, Optional.empty()).orElse(null))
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
        Map<String, String> toRegen = new HashMap<>();

        if (needsRegen(incoming.getSpelling(), existing.getSpelling(), existing.getSpellingAudio()))
            toRegen.put("spelling", incoming.getSpelling());
        if (needsRegen(incoming.getReading(), existing.getReading(), existing.getReadingAudio()))
            toRegen.put("reading", incoming.getReading());
        if (needsRegen(incoming.getDefinition(), existing.getDefinition(), existing.getDefinitionAudio()))
            toRegen.put("definition", incoming.getDefinition());

        List<String> newExamples = incoming.getExamples();
        List<String> oldExamples = existing.getExamples();
        List<AudioClip> oldAudios = existing.getExampleAudios();

        IntStream.range(0, newExamples.size()).forEach(i -> {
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

        // Resolve spelling audio.
        incoming.setSpellingAudio(
                resolveAudio("spelling", results, existing.getSpellingAudio(),
                        incoming.getSpelling(), existing.getSpelling()));
        // Resolve reading audio.
        incoming.setReadingAudio(
                resolveAudio("reading", results, existing.getReadingAudio(),
                        incoming.getReading(), existing.getReading()));
        // Resolve definition audio.
        incoming.setDefinitionAudio(
                resolveAudio("definition", results, existing.getDefinitionAudio(),
                        incoming.getDefinition(), existing.getDefinition()));

        // Rebuild exampleAudios: carry existing audio for unchanged entries, use result for changed.
        List<AudioClip> newAudios = IntStream.range(0, newExamples.size())
                .mapToObj(i -> {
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
        // Build aspects map — only missing slots.
        Map<String, String> aspects = new HashMap<>();
        if (isNonEmpty(vc.getSpelling()) && vc.getSpellingAudio() == null)
            aspects.put("spelling", vc.getSpelling());
        if (isNonEmpty(vc.getReading()) && vc.getReadingAudio() == null)
            aspects.put("reading", vc.getReading());
        if (isNonEmpty(vc.getDefinition()) && vc.getDefinitionAudio() == null)
            aspects.put("definition", vc.getDefinition());

        List<String> examples = vc.getExamples();
        List<AudioClip> existingAudios = vc.getExampleAudios();
        IntStream.range(0, examples.size())
                .filter(i -> isNonEmpty(examples.get(i)) &&
                             (i >= existingAudios.size() || existingAudios.get(i) == null))
                .forEach(i -> aspects.put("example_" + i, examples.get(i)));

        if (aspects.isEmpty()) return;

        Map<String, Optional<AudioClip>> results = ttsService.synthesizeAll(aspects);

        // Apply results for named fields (only overwrite if regenerated).
        if (results.containsKey("spelling"))
            vc.setSpellingAudio(results.get("spelling").orElse(null));
        if (results.containsKey("reading"))
            vc.setReadingAudio(results.get("reading").orElse(null));
        if (results.containsKey("definition"))
            vc.setDefinitionAudio(results.get("definition").orElse(null));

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
        return repository.save(vc);
    }

    private boolean isNonEmpty(String s) {
        return s != null && !s.isBlank();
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
}
