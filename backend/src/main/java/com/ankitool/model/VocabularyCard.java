package com.ankitool.model;

import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.TypeAlias;

import java.util.ArrayList;
import java.util.List;

/**
 * Card for a single Japanese vocabulary item with exactly one definition.
 * Multiple meanings for the same word are stored as separate VocabularyCard instances
 * so spaced-repetition recall targets one meaning at a time (FR-001).
 *
 * Audio fields (spellingAudio, readingAudio, definitionAudio, exampleAudios) are added
 * in Phase 4 (US2) once TtsService is in place.
 */
@TypeAlias("vocabulary")
public class VocabularyCard extends Card {

    // The word in kanji/kana — required by the backend (FR-001).
    @NotBlank(message = "spelling is required for VOCABULARY cards")
    private String spelling;

    // Hiragana or katakana pronunciation (optional).
    private String reading;

    // Pitch accent pattern, e.g. "0" or "2" (optional).
    private String pitchAccent;

    // A single meaning for this card — was previously List<String> definitions.
    // The MultiDefinitionSplitRunner migrates any legacy multi-definition documents
    // on startup so this field is never populated from the old array format.
    @NotBlank(message = "definition is required for VOCABULARY cards")
    private String definition;

    // Example sentences. Each element may have its own AudioClip once US2 is implemented.
    private List<String> examples = new ArrayList<>();

    public String getSpelling() { return spelling; }
    public void setSpelling(String spelling) { this.spelling = spelling; }

    public String getReading() { return reading; }
    public void setReading(String reading) { this.reading = reading; }

    public String getPitchAccent() { return pitchAccent; }
    public void setPitchAccent(String pitchAccent) { this.pitchAccent = pitchAccent; }

    public String getDefinition() { return definition; }
    public void setDefinition(String definition) { this.definition = definition; }

    public List<String> getExamples() { return examples; }
    public void setExamples(List<String> examples) { this.examples = examples != null ? examples : new ArrayList<>(); }
}
