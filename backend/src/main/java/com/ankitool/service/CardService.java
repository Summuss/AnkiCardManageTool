package com.ankitool.service;

import com.ankitool.exception.CardNotFoundException;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.repository.CardRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class CardService {

    private final CardRepository repository;

    public CardService(CardRepository repository) {
        this.repository = repository;
    }

    // Return all cards, or filter by type when typeFilter is present.
    // Optional.map replaces an if/else, keeping the Stream-first style.
    public List<Card> list(Optional<CardType> typeFilter) {
        return typeFilter
                .map(repository::findAllByType)
                .orElseGet(repository::findAll);
    }

    // Fetch a single card; throw a domain exception if it does not exist.
    public Card get(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new CardNotFoundException(id));
    }

    // Persist a new card, stamping both timestamp fields before saving.
    // Field-level validation (spelling/@NotBlank, definition/@NotBlank for VocabularyCard)
    // is enforced by Bean Validation via @Valid in CardController before this method is called.
    public Card create(Card card) {
        Instant now = Instant.now();
        card.setCreatedAt(now);
        card.setUpdatedAt(now);
        return repository.save(card);
    }

    // Replace the mutable fields of an existing card.
    // id and createdAt are copied from the stored record so they cannot drift.
    public Card update(String id, Card incoming) {
        Card existing = get(id);
        incoming.setId(existing.getId());
        incoming.setType(existing.getType());
        incoming.setCreatedAt(existing.getCreatedAt());
        incoming.setUpdatedAt(Instant.now());
        return repository.save(incoming);
    }

    // Verify the card exists (throws CardNotFoundException if not), then remove it.
    public void delete(String id) {
        get(id);
        repository.deleteById(id);
    }
}
