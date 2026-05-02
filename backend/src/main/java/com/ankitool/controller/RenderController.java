package com.ankitool.controller;

import com.ankitool.exception.CardNotFoundException;
import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.service.CardService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

@Controller
@RequestMapping("/render")
public class RenderController {

    private final CardService cardService;

    // Map from card type to the Thymeleaf template name to render.
    // A Map lookup cleanly replaces an if/else chain and is easy to extend.
    private static final Map<CardType, String> TEMPLATE_MAP = Map.of(
        CardType.VOCABULARY, "vocabulary",
        CardType.GENERAL,    "general"
    );

    public RenderController(CardService cardService) {
        this.cardService = cardService;
    }

    // GET /render/{id} — look up the card and render its type-specific HTML template.
    // Anki passes the card id in the URL; the rendered HTML is shown inside Anki's webview.
    @GetMapping(value = "/{id}", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String render(@PathVariable String id, Model model) {
        Card card = cardService.get(id);
        model.addAttribute("card", card);
        // Select the template by type; switch expression is the most readable dispatch here.
        return switch (card.getType()) {
            case VOCABULARY -> "vocabulary";
            case GENERAL    -> "general";
        };
    }

    // T035: Return 404 with a plain HTML body when the requested card does not exist.
    // Content-Type is forced to text/html so Anki can render the error message.
    @ExceptionHandler(CardNotFoundException.class)
    public ResponseEntity<String> handleNotFound(CardNotFoundException ex) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_HTML)
                .body("<p>Card not found.</p>");
    }
}
