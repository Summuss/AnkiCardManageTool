package com.ankitool.migration;

import com.ankitool.model.VocabularyCard;
import com.ankitool.repository.CardRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MultiDefinitionSplitRunnerTest {

    @Mock
    MongoTemplate mongoTemplate;

    @Mock
    CardRepository cardRepository;

    @InjectMocks
    MultiDefinitionSplitRunner runner;

    // (a) When no multi-definition cards are found the runner returns immediately
    //     without calling save or delete on the repository.
    @Test
    void noMultiDefinitionCards_isNoOp() throws Exception {
        when(mongoTemplate.find(any(Query.class), eq(Document.class), eq("cards")))
                .thenReturn(List.of());

        runner.run(null);

        verifyNoInteractions(cardRepository);
    }

    // (b) A source card with three definitions produces three new VocabularyCards
    //     (one per definition) and the original document is deleted.
    @Test
    void sourceCardWithThreeDefinitions_createsThreeCardsAndDeletesOriginal() throws Exception {
        ObjectId sourceId = new ObjectId();
        Document sourceDoc = new Document()
                .append("_id", sourceId)
                .append("_class", "vocabulary")
                .append("spelling", "掛ける")
                .append("reading", "かける")
                .append("definitions", List.of("to hang", "to call (phone)", "to spend"))
                .append("examples", List.of("壁に絵を掛ける。"))
                .append("tags", List.of("jlpt-n3"))
                .append("createdAt", new Date());

        when(mongoTemplate.find(any(Query.class), eq(Document.class), eq("cards")))
                .thenReturn(List.of(sourceDoc));
        when(cardRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        runner.run(null);

        // Three new cards are saved in one batch
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VocabularyCard>> savedCaptor = ArgumentCaptor.forClass(List.class);
        verify(cardRepository).saveAll(savedCaptor.capture());

        List<VocabularyCard> saved = savedCaptor.getValue();
        assertThat(saved).hasSize(3);
        assertThat(saved)
                .extracting(vc -> vc.getDefinition())
                .containsExactlyInAnyOrder("to hang", "to call (phone)", "to spend");

        // All new cards preserve spelling, reading, and examples from the source
        assertThat(saved).allSatisfy(card -> {
            assertThat(card.getSpelling()).isEqualTo("掛ける");
            assertThat(card.getReading()).isEqualTo("かける");
            assertThat(card.getExamples()).containsExactly("壁に絵を掛ける。");
            assertThat(card.getTags()).containsExactly("jlpt-n3");
        });

        // The original document is deleted by its ID
        verify(cardRepository).deleteAllById(List.of(sourceId.toHexString()));
    }

    // (c) Idempotent — a second run after migration finds no multi-definition cards
    //     and makes no repository calls.
    @Test
    void idempotent_secondRunIsNoOp() throws Exception {
        ObjectId sourceId = new ObjectId();
        Document sourceDoc = new Document()
                .append("_id", sourceId)
                .append("spelling", "掛ける")
                .append("definitions", List.of("to hang", "to call (phone)"))
                .append("createdAt", new Date());

        when(mongoTemplate.find(any(Query.class), eq(Document.class), eq("cards")))
                .thenReturn(List.of(sourceDoc))  // first call: one multi-def card
                .thenReturn(List.of());           // second call: post-migration state
        when(cardRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        runner.run(null); // first run: splits
        runner.run(null); // second run: no-op

        // saveAll and deleteAllById are called exactly once (only on the first run)
        verify(cardRepository, times(1)).saveAll(anyList());
        verify(cardRepository, times(1)).deleteAllById(anyList());
    }
}
