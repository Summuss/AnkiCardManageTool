package com.ankitool.service;

import com.ankitool.model.AudioClip;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.VocabularyCard;
import com.ankitool.repository.CardRepository;
import com.ankitool.tts.TtsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository repository;

    @Mock
    private TtsService ttsService;

    private CardService cardService;

    @BeforeEach
    void setUp() {
        cardService = new CardService(repository, ttsService);
        when(repository.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void create_normalizesAndDeduplicatesTagsBeforeSaving() {
        GeneralCard card = new GeneralCard();
        card.setType(CardType.GENERAL);
        card.setContent("Grammar note");
        card.setTags(new LinkedHashSet<>(List.of("  Food  ", "food", "VERB", "  verb  ")));

        Card saved = cardService.create(card);

        assertThat(saved.getTags()).containsExactly("food", "verb");
        verify(repository).save(card);
        verifyNoInteractions(ttsService);
    }

    @Test
    void update_normalizesAndDeduplicatesTagsBeforeSaving() {
        GeneralCard existing = new GeneralCard();
        existing.setId("card-1");
        existing.setType(CardType.GENERAL);
        existing.setContent("Old content");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));

        GeneralCard incoming = new GeneralCard();
        incoming.setType(CardType.GENERAL);
        incoming.setContent("New content");
        incoming.setTags(new LinkedHashSet<>(List.of("  JLPT-N5", "jlpt-n5", "Grammar")));

        when(repository.findById("card-1")).thenReturn(Optional.of(existing));

        Card saved = cardService.update("card-1", incoming);

        assertThat(saved.getId()).isEqualTo("card-1");
        assertThat(saved.getCreatedAt()).isEqualTo(existing.getCreatedAt());
        assertThat(saved.getTags()).containsExactly("jlpt-n5", "grammar");
        verify(repository).save(incoming);
        verifyNoInteractions(ttsService);
    }

    @Test
    void update_selectivelyRegeneratesChangedOrMissingVocabularyAudio() {
        AudioClip spellingAudio = audio(1);
        AudioClip readingAudio = audio(2);
        AudioClip firstExampleAudio = audio(3);
        AudioClip regeneratedReading = audio(4);
        AudioClip regeneratedDefinition = audio(5);
        AudioClip regeneratedSecondExample = audio(6);

        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat", List.of("old example", "same example"));
        existing.setId("vocab-1");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setSpellingAudio(spellingAudio);
        existing.setReadingAudio(readingAudio);
        existing.setDefinitionAudio(null);
        existing.setExampleAudios(new ArrayList<>(List.of(firstExampleAudio)));
        existing.getExampleAudios().add(null);

        VocabularyCard incoming = vocabulary("食べる", "たべます", "to eat", List.of("old example", "new example"));

        when(repository.findById("vocab-1")).thenReturn(Optional.of(existing));
        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "reading", Optional.of(regeneratedReading),
                "definition", Optional.of(regeneratedDefinition),
                "example_1", Optional.of(regeneratedSecondExample)
        ));

        VocabularyCard saved = (VocabularyCard) cardService.update("vocab-1", incoming);

        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "reading", "たべます",
                "definition", "to eat",
                "example_1", "new example"
        ));
        assertThat(saved.getSpellingAudio()).isSameAs(spellingAudio);
        assertThat(saved.getReadingAudio()).isSameAs(regeneratedReading);
        assertThat(saved.getDefinitionAudio()).isSameAs(regeneratedDefinition);
        assertThat(saved.getExampleAudios()).containsExactly(firstExampleAudio, regeneratedSecondExample);
    }

    @Test
    void create_savesVocabularyCardWhenAudioGenerationReturnsEmptyOptionals() {
        VocabularyCard incoming = vocabulary("猫", "ねこ", "cat", List.of("猫が寝ている。"));
        incoming.setTags(Set.of(" Animals "));

        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "spelling", Optional.empty(),
                "reading", Optional.empty(),
                "definition", Optional.empty(),
                "example_0", Optional.empty()
        ));

        assertThatCode(() -> cardService.create(incoming)).doesNotThrowAnyException();

        ArgumentCaptor<VocabularyCard> captor = ArgumentCaptor.forClass(VocabularyCard.class);
        verify(repository).save(captor.capture());
        VocabularyCard saved = captor.getValue();
        assertThat(saved.getTags()).containsExactly("animals");
        assertThat(saved.getSpellingAudio()).isNull();
        assertThat(saved.getReadingAudio()).isNull();
        assertThat(saved.getDefinitionAudio()).isNull();
        assertThat(saved.getExampleAudios()).containsExactly((AudioClip) null);
    }

    private VocabularyCard vocabulary(String spelling, String reading, String definition, List<String> examples) {
        VocabularyCard card = new VocabularyCard();
        card.setType(CardType.VOCABULARY);
        card.setSpelling(spelling);
        card.setReading(reading);
        card.setDefinition(definition);
        card.setExamples(examples);
        return card;
    }

    private AudioClip audio(int value) {
        return new AudioClip(new byte[]{(byte) value}, "audio/mpeg", Instant.now());
    }
}
