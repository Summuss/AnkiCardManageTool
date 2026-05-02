package com.ankitool.service;

import com.ankitool.model.GeneralCard;
import com.ankitool.model.VocabularyCard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.ankitool.model.Card;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SearchServiceTest {

    private SearchService searchService;

    @BeforeEach
    void setUp() {
        searchService = new SearchService();
    }

    // Helper — builds a minimal VocabularyCard for test scenarios.
    private VocabularyCard vocab(String spelling, String reading, String definition, List<String> examples, Set<String> tags) {
        VocabularyCard vc = new VocabularyCard();
        vc.setSpelling(spelling);
        vc.setReading(reading);
        vc.setDefinition(definition);
        vc.setExamples(examples);
        vc.setTags(tags);
        return vc;
    }

    // Helper — builds a minimal GeneralCard.
    private GeneralCard general(String content, Set<String> tags) {
        GeneralCard gc = new GeneralCard();
        gc.setContent(content);
        gc.setTags(tags);
        return gc;
    }

    // (a) Blank or whitespace-only query returns the full input list unchanged.
    @Test
    void filter_blankQuery_returnsAllCards() {
        var cards = List.of(
                vocab("食べる", "たべる", "to eat", List.of(), Set.of()),
                general("Some grammar note", Set.of())
        );
        assertThat(searchService.filter(cards, "")).hasSize(2);
        assertThat(searchService.filter(cards, "   ")).hasSize(2);
        assertThat(searchService.filter(cards, null)).hasSize(2);
    }

    // (b) VocabularyCard matches when keyword is a substring of spelling.
    @Test
    void filter_matchesVocabBySpelling() {
        var vc = vocab("食べる", "たべる", "to eat", List.of(), Set.of());
        assertThat(searchService.filter(List.of(vc), "食")).containsExactly(vc);
        assertThat(searchService.filter(List.of(vc), "xyz")).isEmpty();
    }

    // (b) VocabularyCard matches when keyword is a substring of reading.
    @Test
    void filter_matchesVocabByReading() {
        var vc = vocab("食べる", "たべる", "to eat", List.of(), Set.of());
        assertThat(searchService.filter(List.of(vc), "たべ")).containsExactly(vc);
    }

    // (b) VocabularyCard matches when keyword is a substring of definition.
    @Test
    void filter_matchesVocabByDefinition() {
        var vc = vocab("食べる", "たべる", "to eat", List.of(), Set.of());
        assertThat(searchService.filter(List.of(vc), "eat")).containsExactly(vc);
    }

    // (b) VocabularyCard matches when keyword is a substring of any tag.
    @Test
    void filter_matchesVocabByTag() {
        var vc = vocab("食べる", "たべる", "to eat", List.of(), Set.of("food", "verb"));
        assertThat(searchService.filter(List.of(vc), "foo")).containsExactly(vc);
        assertThat(searchService.filter(List.of(vc), "ver")).containsExactly(vc);
    }

    // (c) GeneralCard matches via content.
    @Test
    void filter_matchesGeneralByContent() {
        var gc = general("Grammar: te-form", Set.of());
        assertThat(searchService.filter(List.of(gc), "te-form")).containsExactly(gc);
        assertThat(searchService.filter(List.of(gc), "xyz")).isEmpty();
    }

    // (c) GeneralCard matches via tags.
    @Test
    void filter_matchesGeneralByTag() {
        var gc = general("Grammar: te-form", Set.of("grammar", "beginner"));
        assertThat(searchService.filter(List.of(gc), "gram")).containsExactly(gc);
    }

    // (d) pitchAccent is NOT searched.
    @Test
    void filter_doesNotSearchPitchAccent() {
        var vc = vocab("橋", "はし", "bridge", List.of(), Set.of());
        vc.setPitchAccent("1");
        // Searching for pitch accent value "1" should NOT match the card.
        assertThat(searchService.filter(List.of(vc), "1")).isEmpty();
    }

    // (e) Match is case-insensitive on both sides.
    @Test
    void filter_caseInsensitiveMatch() {
        var gc = general("Grammar tip: VERB", Set.of());
        assertThat(searchService.filter(List.of(gc), "verb")).containsExactly(gc);
        assertThat(searchService.filter(List.of(gc), "VERB")).containsExactly(gc);
        assertThat(searchService.filter(List.of(gc), "Verb")).containsExactly(gc);
    }

    // (f) Results combine with type-filter intersection: filter operates on a pre-typed list.
    // The caller (CardController) applies type filter first, then passes the result to filter().
    @Test
    void filter_worksOnTypePrefilteredSubset() {
        var vc = vocab("食べる", "たべる", "to eat", List.of(), Set.of());
        var gc = general("Grammar note about eating verbs", Set.of());

        // If caller pre-filtered to VOCABULARY only, general cards are not in the input.
        List<Card> vocabOnly = List.of(vc);
        assertThat(searchService.filter(vocabOnly, "eat")).containsExactly(vc);
        assertThat(searchService.filter(vocabOnly, "Grammar")).isEmpty();
    }
}
