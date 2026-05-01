package com.ankitool.model;

import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.TypeAlias;

import java.util.List;

@TypeAlias("vocabulary")
public class VocabularyCard extends Card {

    @NotBlank
    private String spelling;

    private String reading;

    private String pitchAccent;

    private List<String> definitions;

    private List<String> examples;

    public String getSpelling() { return spelling; }
    public void setSpelling(String spelling) { this.spelling = spelling; }

    public String getReading() { return reading; }
    public void setReading(String reading) { this.reading = reading; }

    public String getPitchAccent() { return pitchAccent; }
    public void setPitchAccent(String pitchAccent) { this.pitchAccent = pitchAccent; }

    public List<String> getDefinitions() { return definitions; }
    public void setDefinitions(List<String> definitions) { this.definitions = definitions; }

    public List<String> getExamples() { return examples; }
    public void setExamples(List<String> examples) { this.examples = examples; }
}
