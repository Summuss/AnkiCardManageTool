package com.ankitool.controller;

import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.service.CardService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/cards")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping
    public List<Card> list(@RequestParam(required = false) CardType type) {
        return cardService.list(Optional.ofNullable(type));
    }

    @GetMapping("/{id}")
    public Card get(@PathVariable String id) {
        return cardService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Card create(@Valid @RequestBody Card card) {
        return cardService.create(card);
    }

    @PutMapping("/{id}")
    public Card update(@PathVariable String id, @Valid @RequestBody Card card) {
        return cardService.update(id, card);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        cardService.delete(id);
    }
}
