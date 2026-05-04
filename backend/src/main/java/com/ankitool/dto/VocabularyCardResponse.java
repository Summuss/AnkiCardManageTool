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
    private Long ankiNoteId;
    private String syncState;

    // --- Vocabulary-specific fields ---
    private String spelling;
    private String reading;
    private String pitchAccent;
    private String wordClass;
    private String definition;
    private List<String> examples;

    // --- Skip-audio flags (feature 003 — US1).
    // The frontend uses these to re-populate the per-aspect skip checkboxes when re-opening
    // the form. A skipped aspect's audioStatus is forced to "not-applicable" below.
    private boolean spellingAudioSkip;
    private boolean definitionAudioSkip;
    private List<Boolean> exampleAudioSkips;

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
        r.ankiNoteId = vc.getAnkiNoteId();
        r.syncState = vc.getSyncState().name();
        r.spelling = vc.getSpelling();
        r.reading = vc.getReading();
        r.pitchAccent = vc.getPitchAccent();
        r.wordClass = vc.getWordClass();
        r.definition = vc.getDefinition();
        r.examples = vc.getExamples();

        // Carry skip flags through to the response so the form can re-populate.
        r.spellingAudioSkip = vc.isSpellingAudioSkip();
        r.definitionAudioSkip = vc.isDefinitionAudioSkip();
        r.exampleAudioSkips = vc.getExampleAudioSkips();

        // Compute per-aspect status strings. A skipped aspect ALWAYS reports
        // "not-applicable" (FR-006 — skipped aspects are excluded from the missing-audio warning).
        // Reading is always "not-applicable" (US3 — reading has no separate audio storage;
        // the Anki front renderer falls back to spelling audio when it picks reading).
        String spellingStatus = vc.isSpellingAudioSkip()
                ? "not-applicable"
                : aspectStatus(vc.getSpelling(), vc.getSpellingAudio());
        String readingStatus  = "not-applicable";
        String defStatus      = vc.isDefinitionAudioSkip()
                ? "not-applicable"
                : aspectStatus(vc.getDefinition(), vc.getDefinitionAudio());

        List<AudioClip> exampleAudios = vc.getExampleAudios();
        List<Boolean>   exSkips       = vc.getExampleAudioSkips();
        List<String> examplesStatus = IntStream.range(0, vc.getExamples().size())
                .mapToObj(i -> {
                    if (exSkips != null && i < exSkips.size() && Boolean.TRUE.equals(exSkips.get(i))) {
                        return "not-applicable";
                    }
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
    public Long getAnkiNoteId() { return ankiNoteId; }
    public String getSyncState() { return syncState; }
    public String getSpelling() { return spelling; }
    public String getReading() { return reading; }
    public String getPitchAccent() { return pitchAccent; }
    public String getWordClass() { return wordClass; }
    public String getDefinition() { return definition; }
    public List<String> getExamples() { return examples; }
    public boolean isSpellingAudioSkip() { return spellingAudioSkip; }
    public boolean isDefinitionAudioSkip() { return definitionAudioSkip; }
    public List<Boolean> getExampleAudioSkips() { return exampleAudioSkips; }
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
