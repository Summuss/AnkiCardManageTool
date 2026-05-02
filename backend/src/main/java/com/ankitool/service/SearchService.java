package com.ankitool.service;

import com.ankitool.model.Card;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.VocabularyCard;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SearchService {

    // Filter a list of cards by a case-insensitive substring match.
    // If the query is null, blank, or whitespace-only the full input list is returned unchanged.
    // Vocabulary cards are matched against: spelling, reading, definition, and any tag.
    // General cards are matched against: content and any tag.
    // pitchAccent is intentionally excluded from search (per FR-020).
    // Operates on a pre-filtered list so it composes cleanly with the type filter in CardController.
    public List<Card> filter(List<Card> cards, String query) {
        if (query == null || query.isBlank()) {
            return cards;
        }
        // Lowercase once so every contains() check is O(n) with no repeated lowercasing.
        String lc = query.strip().toLowerCase();

        return cards.stream()
                .filter(card -> matches(card, lc))
                .toList();
    }

    // Dispatch to type-specific predicate so the match logic stays readable.
    private boolean matches(Card card, String lc) {
        if (card instanceof VocabularyCard vc) {
            return matchesVocab(vc, lc);
        }
        if (card instanceof GeneralCard gc) {
            return matchesGeneral(gc, lc);
        }
        return false;
    }

    private boolean matchesVocab(VocabularyCard vc, String lc) {
        // Check the three searchable named fields.
        if (containsIgnoreCase(vc.getSpelling(), lc)) return true;
        if (containsIgnoreCase(vc.getReading(), lc)) return true;
        if (containsIgnoreCase(vc.getDefinition(), lc)) return true;
        // Check tags (normalised to lowercase by TagService at save time, so no second lowercasing needed).
        return vc.getTags() != null && vc.getTags().stream().anyMatch(t -> t != null && t.contains(lc));
    }

    private boolean matchesGeneral(GeneralCard gc, String lc) {
        if (containsIgnoreCase(gc.getContent(), lc)) return true;
        return gc.getTags() != null && gc.getTags().stream().anyMatch(t -> t != null && t.contains(lc));
    }

    private boolean containsIgnoreCase(String field, String lc) {
        return field != null && field.toLowerCase().contains(lc);
    }
}
