package com.ankitool.dto;

import com.ankitool.model.AudioClip;
import com.ankitool.model.VocabularyCard;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * JSON response shape for VocabularyCard — mirrors all entity fields but replaces raw
 * AudioClip bytes with a derived audioStatus object. Raw audio bytes are never serialised
 * on the REST API (they are only delivered via the /render endpoints as inline data URLs).
 *
 * audioStatus semantics (per contracts/api.md):
 *   "present"        — audio bytes exist for this aspect.
 *   "missing"        — source text is non-empty but audio slot is null (TTS failed / not yet run).
 *   "not-applicable" — source text is empty so no audio is expected.
 *
 * hasMissingAudio — true iff at least one aspect has status "missing".
 */
public class VocabularyCardResponse {

    // --- Card identity and metadata ---
    private String id;
    private String type = "VOCABULARY";
    private Set<String> tags;
    private Instant createdAt;
    private Instant updatedAt;

    // --- Vocabulary-specific fields ---
    private String spelling;
    private String reading;
    private String pitchAccent;
    private String definition;
    private List<String> examples;

    // --- Derived audio status ---
    private AudioStatus audioStatus;
    private boolean hasMissingAudio;

    // Private constructor — use the static factory method.
    private VocabularyCardResponse() {}

    /**
     * Build a response DTO from a VocabularyCard entity.
     * The audio bytes on the entity are inspected to compute audioStatus; they are not copied.
     */
    public static VocabularyCardResponse from(VocabularyCard vc) {
        VocabularyCardResponse r = new VocabularyCardResponse();
        r.id = vc.getId();
        r.tags = vc.getTags();
        r.createdAt = vc.getCreatedAt();
        r.updatedAt = vc.getUpdatedAt();
        r.spelling = vc.getSpelling();
        r.reading = vc.getReading();
        r.pitchAccent = vc.getPitchAccent();
        r.definition = vc.getDefinition();
        r.examples = vc.getExamples();

        // Compute per-aspect status strings.
        String spellingStatus = aspectStatus(vc.getSpelling(), vc.getSpellingAudio());
        String readingStatus  = aspectStatus(vc.getReading(),  vc.getReadingAudio());
        String defStatus      = aspectStatus(vc.getDefinition(), vc.getDefinitionAudio());

        List<AudioClip> exampleAudios = vc.getExampleAudios();
        List<String> examplesStatus = IntStream.range(0, vc.getExamples().size())
                .mapToObj(i -> {
                    String exText  = vc.getExamples().get(i);
                    AudioClip clip = i < exampleAudios.size() ? exampleAudios.get(i) : null;
                    return aspectStatus(exText, clip);
                })
                .collect(Collectors.toList());

        r.audioStatus = new AudioStatus(spellingStatus, readingStatus, defStatus, examplesStatus);

        // hasMissingAudio is true if any aspect (named or example) is "missing".
        r.hasMissingAudio = "missing".equals(spellingStatus)
                || "missing".equals(readingStatus)
                || "missing".equals(defStatus)
                || examplesStatus.stream().anyMatch("missing"::equals);

        return r;
    }

    // Compute the status string for one aspect given its source text and stored AudioClip.
    private static String aspectStatus(String text, AudioClip clip) {
        if (text == null || text.isBlank()) return "not-applicable";
        return clip != null ? "present" : "missing";
    }

    // --- Getters (required for Jackson serialisation) ---

    public String getId() { return id; }
    public String getType() { return type; }
    public Set<String> getTags() { return tags; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public String getSpelling() { return spelling; }
    public String getReading() { return reading; }
    public String getPitchAccent() { return pitchAccent; }
    public String getDefinition() { return definition; }
    public List<String> getExamples() { return examples; }
    public AudioStatus getAudioStatus() { return audioStatus; }
    public boolean isHasMissingAudio() { return hasMissingAudio; }

    /**
     * Nested DTO carrying per-aspect audio status strings.
     * Matches the audioStatus object shape in contracts/api.md.
     */
    public static class AudioStatus {
        private String spelling;
        private String reading;
        private String definition;
        private List<String> examples;

        public AudioStatus(String spelling, String reading, String definition, List<String> examples) {
            this.spelling = spelling;
            this.reading = reading;
            this.definition = definition;
            this.examples = examples;
        }

        public String getSpelling() { return spelling; }
        public String getReading() { return reading; }
        public String getDefinition() { return definition; }
        public List<String> getExamples() { return examples; }
    }
}
