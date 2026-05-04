package com.ankitool.controller;

import com.ankitool.dto.VocabularyCardResponse;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.VocabularyCard;
import com.ankitool.service.CardService;
import com.ankitool.service.SearchService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cardService;
    private final SearchService searchService;

    public CardController(CardService cardService, SearchService searchService) {
        this.cardService = cardService;
        this.searchService = searchService;
    }

    // Returns all cards, optionally filtered by type then by a case-insensitive substring search.
    // type and search compose as logical AND: type filter runs first, search narrows further.
    // A blank or absent search param is a no-op (returns everything that passes the type filter).
    @GetMapping
    public List<Object> list(@RequestParam(required = false) CardType type,
                             @RequestParam(required = false) String search) {
        List<Card> cards = cardService.list(Optional.ofNullable(type));
        return searchService.filter(cards, search).stream()
                .map(this::toResponse)
                .toList();
    }

    // Returns the card; for VocabularyCard the DTO adds audioStatus + hasMissingAudio.
    @GetMapping("/{id}")
    public Object get(@PathVariable String id) {
        Card card = cardService.get(id);
        return toResponse(card);
    }

    // Creates a card; for VocabularyCard the response includes the audioStatus computed after TTS.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Object create(@Valid @RequestBody Card card) {
        Card saved = cardService.create(card);
        return toResponse(saved);
    }

    // Updates a card; for VocabularyCard the response includes the updated audioStatus.
    @PutMapping("/{id}")
    public Object update(@PathVariable String id, @Valid @RequestBody Card card) {
        Card saved = cardService.update(id, card);
        return toResponse(saved);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        cardService.delete(id);
    }

    /**
     * POST /api/cards/{id}/regenerate-audio
     *
     * Forces TTS re-generation for every aspect whose source text is non-empty AND whose
     * audio slot is currently null. Use case: TTS was unreachable at last save; user retries now.
     *
     * Returns 404 if the card does not exist; 400 if the card is not a VOCABULARY card.
     */
    @PostMapping("/{id}/regenerate-audio")
    public ResponseEntity<Object> regenerateAudio(@PathVariable String id) {
        Card card = cardService.get(id);

        if (!(card instanceof VocabularyCard vc)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "not_vocabulary",
                                 "message", "Audio regeneration is only supported for VOCABULARY cards"));
        }

        // Build the aspect-text map for every slot that is currently missing.
        // We only call TTS for aspects that are non-empty AND null (missing).
        // Aspects that already have audio are left untouched.
        cardService.generateAllAudioForMissing(vc);

        Card saved = cardService.saveOnly(vc);
        return ResponseEntity.ok(VocabularyCardResponse.from((VocabularyCard) saved));
    }

    private Object toResponse(Card card) {
        return card instanceof VocabularyCard vc ? VocabularyCardResponse.from(vc) : card;
    }
}
