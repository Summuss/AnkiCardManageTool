package com.ankitool.service;

import com.ankitool.ankiconnect.AnkiConnectException;
import com.ankitool.ankiconnect.AnkiConnectService;
import com.ankitool.ankiconnect.PendingDeletion;
import com.ankitool.ankiconnect.PendingDeletionRepository;
import com.ankitool.model.AudioClip;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.SyncState;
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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {

    @Mock
    private CardRepository repository;

    @Mock
    private TtsService ttsService;

    @Mock
    private AnkiConnectService ankiConnectService;

    @Mock
    private PendingDeletionRepository pendingDeletionRepository;

    private CardService cardService;

    @BeforeEach
    void setUp() {
        cardService = new CardService(repository, ttsService);
        // lenient: not every test exercises a save (some only call audio helpers).
        lenient().when(repository.save(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));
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
    void create_marksPendingThenPersistsPostSyncState() {
        CardService syncingService = new CardService(repository, ttsService, ankiConnectService, pendingDeletionRepository);
        GeneralCard card = new GeneralCard();
        card.setType(CardType.GENERAL);
        card.setContent("Grammar note");

        when(ankiConnectService.syncUpsert(card)).thenAnswer(invocation -> {
            Card saved = invocation.getArgument(0);
            saved.setAnkiNoteId(42L);
            saved.setSyncState(SyncState.SYNCED);
            return saved;
        });

        Card saved = syncingService.create(card);

        assertThat(saved.getAnkiNoteId()).isEqualTo(42L);
        assertThat(saved.getSyncState()).isEqualTo(SyncState.SYNCED);
        verify(ankiConnectService).syncUpsert(card);
        verify(repository, times(2)).save(card);
    }

    @Test
    void update_copiesExistingAnkiNoteIdAndSyncsSavedCard() {
        CardService syncingService = new CardService(repository, ttsService, ankiConnectService, pendingDeletionRepository);
        GeneralCard existing = new GeneralCard();
        existing.setId("card-1");
        existing.setType(CardType.GENERAL);
        existing.setContent("Old");
        existing.setAnkiNoteId(99L);
        existing.setSyncState(SyncState.SYNCED);
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));

        GeneralCard incoming = new GeneralCard();
        incoming.setType(CardType.GENERAL);
        incoming.setContent("New");

        when(repository.findById("card-1")).thenReturn(Optional.of(existing));
        when(ankiConnectService.syncUpsert(incoming)).thenAnswer(invocation -> {
            Card saved = invocation.getArgument(0);
            saved.setSyncState(SyncState.SYNCED);
            return saved;
        });

        Card saved = syncingService.update("card-1", incoming);

        assertThat(saved.getAnkiNoteId()).isEqualTo(99L);
        assertThat(saved.getSyncState()).isEqualTo(SyncState.SYNCED);
        verify(ankiConnectService).syncUpsert(incoming);
        verify(repository, times(2)).save(incoming);
    }

    @Test
    void delete_queuesPendingDeletionWhenAnkiDeleteFails() {
        CardService syncingService = new CardService(repository, ttsService, ankiConnectService, pendingDeletionRepository);
        GeneralCard existing = new GeneralCard();
        existing.setId("card-1");
        existing.setType(CardType.GENERAL);
        existing.setContent("Old");
        existing.setAnkiNoteId(77L);
        when(repository.findById("card-1")).thenReturn(Optional.of(existing));
        doThrow(AnkiConnectException.unreachable("Connection refused", null))
                .when(ankiConnectService).deleteNote(77L);

        syncingService.delete("card-1");

        ArgumentCaptor<PendingDeletion> deletion = ArgumentCaptor.forClass(PendingDeletion.class);
        verify(repository).deleteById("card-1");
        verify(pendingDeletionRepository).save(deletion.capture());
        assertThat(deletion.getValue().getAnkiNoteId()).isEqualTo(77L);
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
        // Note: reading audio was removed in feature 003 / US3 — no longer regenerated.
        AudioClip spellingAudio = audio(1);
        AudioClip firstExampleAudio = audio(3);
        AudioClip regeneratedDefinition = audio(5);
        AudioClip regeneratedSecondExample = audio(6);

        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat", List.of("old example", "same example"));
        existing.setId("vocab-1");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setSpellingAudio(spellingAudio);
        existing.setDefinitionAudio(null);
        existing.setExampleAudios(new ArrayList<>(List.of(firstExampleAudio)));
        existing.getExampleAudios().add(null);

        VocabularyCard incoming = vocabulary("食べる", "たべます", "to eat", List.of("old example", "new example"));

        when(repository.findById("vocab-1")).thenReturn(Optional.of(existing));
        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "definition", Optional.of(regeneratedDefinition),
                "example_1", Optional.of(regeneratedSecondExample)
        ));

        VocabularyCard saved = (VocabularyCard) cardService.update("vocab-1", incoming);

        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "definition", "to eat",
                "example_1", "new example"
        ));
        assertThat(saved.getSpellingAudio()).isSameAs(spellingAudio);
        assertThat(saved.getDefinitionAudio()).isSameAs(regeneratedDefinition);
        assertThat(saved.getExampleAudios()).containsExactly(firstExampleAudio, regeneratedSecondExample);
    }

    @Test
    void create_savesVocabularyCardWhenAudioGenerationReturnsEmptyOptionals() {
        VocabularyCard incoming = vocabulary("猫", "ねこ", "cat", List.of("猫が寝ている。"));
        incoming.setTags(Set.of(" Animals "));

        // No "reading" key — US3 no longer queues reading for TTS.
        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "spelling", Optional.empty(),
                "definition", Optional.empty(),
                "example_0", Optional.empty()
        ));

        assertThatCode(() -> cardService.create(incoming)).doesNotThrowAnyException();

        ArgumentCaptor<VocabularyCard> captor = ArgumentCaptor.forClass(VocabularyCard.class);
        verify(repository).save(captor.capture());
        VocabularyCard saved = captor.getValue();
        assertThat(saved.getTags()).containsExactly("animals");
        assertThat(saved.getSpellingAudio()).isNull();
        assertThat(saved.getDefinitionAudio()).isNull();
        assertThat(saved.getExampleAudios()).containsExactly((AudioClip) null);
    }

    // ----- Feature 003: per-aspect skip-audio flags (US1) -----

    @Test
    void create_skipsTtsForAspectsWithSkipTrue() {
        VocabularyCard incoming = vocabulary("食べる", "たべる", "to eat", List.of("猫が食べる。"));
        // User checked "skip audio" only on definition.
        incoming.setDefinitionAudioSkip(true);

        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "spelling", Optional.of(audio(1)),
                "example_0", Optional.of(audio(3))
        ));

        VocabularyCard saved = (VocabularyCard) cardService.create(incoming);

        // The TTS service must NEVER receive a "definition" key for skipped aspects.
        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).doesNotContainKey("definition");
        // US3: reading is never sent to TTS (reading shares spelling's audio at render time).
        assertThat(aspects.getValue()).doesNotContainKey("reading");
        assertThat(aspects.getValue()).containsKeys("spelling", "example_0");

        // And the definitionAudio slot must be null even though we returned data for other aspects.
        assertThat(saved.getDefinitionAudio()).isNull();
        assertThat(saved.getSpellingAudio()).isNotNull();
    }

    @Test
    void update_offToOnDeletesPreviousAudio() {
        // Existing card with stored spelling audio; user toggles spelling skip ON and saves.
        AudioClip existingSpelling = audio(1);
        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat", List.of());
        existing.setId("vocab-skip-1");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setSpellingAudio(existingSpelling);
        // Pre-populate definition audio so it isn't queued for TTS during this test.
        // (Reading audio no longer exists post-US3 — no separate clip to populate.)
        existing.setDefinitionAudio(audio(99));

        VocabularyCard incoming = vocabulary("食べる", "たべる", "to eat", List.of());
        incoming.setSpellingAudioSkip(true);

        when(repository.findById("vocab-skip-1")).thenReturn(Optional.of(existing));

        VocabularyCard saved = (VocabularyCard) cardService.update("vocab-skip-1", incoming);

        // Skipped aspect → audio must be null AND TTS must not have been called for spelling.
        assertThat(saved.getSpellingAudio()).isNull();
        verifyNoInteractions(ttsService);
    }

    @Test
    void update_onToOffQueuesRegen() {
        // Existing card had definitionAudioSkip=true and definitionAudio=null.
        // User unchecks skip and saves — TTS should now run for definition.
        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat", List.of());
        existing.setId("vocab-skip-2");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setDefinitionAudioSkip(true);
        existing.setDefinitionAudio(null);

        VocabularyCard incoming = vocabulary("食べる", "たべる", "to eat", List.of());
        incoming.setDefinitionAudioSkip(false);

        AudioClip newDefinition = audio(7);
        when(repository.findById("vocab-skip-2")).thenReturn(Optional.of(existing));
        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "definition", Optional.of(newDefinition)
        ));

        VocabularyCard saved = (VocabularyCard) cardService.update("vocab-skip-2", incoming);

        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).containsEntry("definition", "to eat");
        assertThat(saved.getDefinitionAudio()).isSameAs(newDefinition);
    }

    @Test
    void regenerate_skipsAspectsWithSkipTrue() {
        // Card with spelling skip ON; spelling and definition both have null audio.
        // generateAllAudioForMissing should regen definition only.
        VocabularyCard vc = vocabulary("食べる", "たべる", "to eat", List.of());
        vc.setSpellingAudioSkip(true);
        vc.setSpellingAudio(null);
        vc.setDefinitionAudio(null);

        AudioClip defClip = audio(8);
        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "definition", Optional.of(defClip)
        ));

        cardService.generateAllAudioForMissing(vc);

        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).doesNotContainKey("spelling");
        assertThat(aspects.getValue()).containsKey("definition");
        assertThat(vc.getSpellingAudio()).isNull();
        assertThat(vc.getDefinitionAudio()).isSameAs(defClip);
    }

    @Test
    void update_perExampleSkipFlagDeletesOnlyThatExample() {
        // Three examples, all with audio. User checks skip on the second example only.
        AudioClip ex0 = audio(10);
        AudioClip ex1 = audio(11);
        AudioClip ex2 = audio(12);

        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat",
                List.of("ex zero", "ex one", "ex two"));
        existing.setId("vocab-ex-skip");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setExampleAudios(new ArrayList<>(List.of(ex0, ex1, ex2)));
        // Pre-populate named-aspect audios so this test focuses purely on the per-example skip behaviour.
        existing.setSpellingAudio(audio(95));
        existing.setDefinitionAudio(audio(97));

        VocabularyCard incoming = vocabulary("食べる", "たべる", "to eat",
                List.of("ex zero", "ex one", "ex two"));
        incoming.setExampleAudioSkips(new ArrayList<>(List.of(false, true, false)));

        when(repository.findById("vocab-ex-skip")).thenReturn(Optional.of(existing));

        VocabularyCard saved = (VocabularyCard) cardService.update("vocab-ex-skip", incoming);

        // Examples 0 and 2 keep their existing audio; example 1 is wiped.
        assertThat(saved.getExampleAudios()).containsExactly(ex0, null, ex2);
        // TTS should not have been called for the skipped example.
        verifyNoInteractions(ttsService);
    }

    @Test
    void update_defensivelyAlignsExampleAudioSkipsLength() {
        // Incoming exampleAudioSkips is shorter than examples — service must pad with false.
        AudioClip ex0 = audio(20);
        AudioClip ex1 = audio(21);
        AudioClip ex2 = audio(22);

        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat",
                List.of("ex zero", "ex one", "ex two"));
        existing.setId("vocab-pad-skip");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setExampleAudios(new ArrayList<>(List.of(ex0, ex1, ex2)));
        // Pre-populate named-aspect audios so this test focuses purely on the example-skip padding.
        existing.setSpellingAudio(audio(85));
        existing.setDefinitionAudio(audio(87));

        VocabularyCard incoming = vocabulary("食べる", "たべる", "to eat",
                List.of("ex zero", "ex one", "ex two"));
        // Only one entry — service should pad to [false, false, false].
        incoming.setExampleAudioSkips(new ArrayList<>(List.of(false)));

        when(repository.findById("vocab-pad-skip")).thenReturn(Optional.of(existing));

        VocabularyCard saved = (VocabularyCard) cardService.update("vocab-pad-skip", incoming);

        // No skips → all three audios carried forward unchanged.
        assertThat(saved.getExampleAudios()).containsExactly(ex0, ex1, ex2);
        assertThat(saved.getExampleAudioSkips()).containsExactly(false, false, false);
        verifyNoInteractions(ttsService);
    }

    // ----- Feature 003: reading shares spelling audio (US3 — FR-012, FR-015) -----

    @Test
    void create_doesNotGenerateReadingAudio() {
        VocabularyCard incoming = vocabulary("食べる", "たべる", "to eat", List.of());

        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "spelling", Optional.of(audio(1)),
                "definition", Optional.of(audio(2))
        ));

        cardService.create(incoming);

        // The TTS service must NEVER receive a "reading" key — reading shares spelling audio (US3).
        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).doesNotContainKey("reading");
        assertThat(aspects.getValue()).containsKeys("spelling", "definition");
    }

    @Test
    void update_doesNotGenerateReadingAudio() {
        // Existing card whose reading text is unchanged; spelling unchanged with audio present;
        // definition unchanged with audio present. Nothing should reach TTS.
        VocabularyCard existing = vocabulary("食べる", "たべる", "to eat", List.of());
        existing.setId("vocab-no-reading");
        existing.setCreatedAt(Instant.parse("2026-05-02T10:00:00Z"));
        existing.setSpellingAudio(audio(10));
        existing.setDefinitionAudio(audio(11));

        // Incoming changes the reading text — but reading no longer triggers TTS.
        VocabularyCard incoming = vocabulary("食べる", "たべます", "to eat", List.of());

        when(repository.findById("vocab-no-reading")).thenReturn(Optional.of(existing));

        cardService.update("vocab-no-reading", incoming);

        // No TTS call at all — spelling/definition both already have audio,
        // and the reading branch was removed entirely.
        verifyNoInteractions(ttsService);
    }

    @Test
    void regenerate_doesNotIncludeReading() {
        // Card with all named-aspect audios missing — spelling and definition should be queued,
        // reading must not be queued.
        VocabularyCard vc = vocabulary("食べる", "たべる", "to eat", List.of());
        vc.setSpellingAudio(null);
        vc.setDefinitionAudio(null);

        when(ttsService.synthesizeAll(any())).thenReturn(Map.of(
                "spelling", Optional.of(audio(20)),
                "definition", Optional.of(audio(21))
        ));

        cardService.generateAllAudioForMissing(vc);

        ArgumentCaptor<Map<String, String>> aspects = ArgumentCaptor.forClass(Map.class);
        verify(ttsService).synthesizeAll(aspects.capture());
        assertThat(aspects.getValue()).doesNotContainKey("reading");
        assertThat(aspects.getValue()).containsKeys("spelling", "definition");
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
