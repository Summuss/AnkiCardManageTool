package com.ankitool.service;

import com.ankitool.model.Card;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    private TagService tagService;

    @BeforeEach
    void setUp() {
        tagService = new TagService(mongoTemplate);
    }

    // (a) listAll() returns the union of distinct tag names, sorted alphabetically.
    @Test
    void listAll_returnsSortedDistinctTags() {
        when(mongoTemplate.findDistinct(any(), eq("tags"), eq(Card.class), eq(String.class)))
                .thenReturn(List.of("verb", "adjective", "noun", "food"));

        List<String> result = tagService.listAll();

        assertThat(result).containsExactly("adjective", "food", "noun", "verb");
    }

    // (b) Tags from deleted cards no longer appear because findDistinct queries the live collection.
    // This is a contract test: we simulate the DB returning fewer tags after deletion.
    @Test
    void listAll_returnsOnlyLiveTags() {
        // Simulate: after "food" card was deleted, MongoTemplate no longer returns it.
        when(mongoTemplate.findDistinct(any(), eq("tags"), eq(Card.class), eq(String.class)))
                .thenReturn(List.of("verb"));

        List<String> result = tagService.listAll();

        assertThat(result).containsExactly("verb");
        assertThat(result).doesNotContain("food");
    }

    // (c) normalize("  Food  ") returns "food" (trim + lowercase).
    @Test
    void normalize_trimsAndLowercases() {
        assertThat(TagService.normalize("  Food  ")).isEqualTo("food");
        assertThat(TagService.normalize("VERB")).isEqualTo("verb");
        assertThat(TagService.normalize("already")).isEqualTo("already");
    }

    // (c) normalize throws on null or blank input.
    @Test
    void normalize_throwsOnBlank() {
        assertThatThrownBy(() -> TagService.normalize("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TagService.normalize("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TagService.normalize(null)).isInstanceOf(IllegalArgumentException.class);
    }

    // (d) Duplicate normalised tags collapse on save — this is enforced in CardService,
    // which calls normalize and then collects into a LinkedHashSet (dedup by definition).
    // Here we verify that normalize is consistent (same output for semantically equal inputs).
    @Test
    void normalize_isIdempotent() {
        String first  = TagService.normalize("  Food  ");
        String second = TagService.normalize("food");
        assertThat(first).isEqualTo(second);
    }
}
