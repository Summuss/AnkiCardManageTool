package com.ankitool.controller;

import com.ankitool.exception.AudioNotFoundException;
import com.ankitool.model.AudioClip;
import com.ankitool.model.Card;
import com.ankitool.model.VocabularyCard;
import com.ankitool.service.CardService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * GET /api/cards/{id}/audio/{aspect} — stream the raw audio bytes for one aspect of
 * a vocabulary card so the editor's inline play button can use them with a stable URL.
 *
 * Aspect path tokens:
 *   - "spelling"
 *   - "definition"
 *   - "example/{index}" (zero-based)
 *
 * Outcomes:
 *   - 200 OK + audio bytes (Content-Type taken from the stored AudioClip).
 *   - 404 audio_not_found if the card exists but the aspect has no clip.
 *   - 400 validation_failed if the aspect path is malformed.
 *   - 404 card_not_found if the card itself does not exist (handled by CardService).
 *
 * Reading audio is intentionally not exposed here — reading shares the spelling clip
 * (US3) and the editor never plays "reading" directly.
 */
@RestController
@RequestMapping("/api/cards/{id}/audio")
public class AudioFetchController {

    // Default Content-Type when the stored clip didn't record one (TTS service writes MP3).
    private static final String DEFAULT_AUDIO_CONTENT_TYPE = "audio/mpeg";

    private final CardService cardService;

    public AudioFetchController(CardService cardService) {
        this.cardService = cardService;
    }

    // GET /api/cards/{id}/audio/spelling
    @GetMapping("/spelling")
    public ResponseEntity<byte[]> getSpellingAudio(@PathVariable String id) {
        return respond(loadVocabulary(id).getSpellingAudio(), "spelling");
    }

    // GET /api/cards/{id}/audio/definition
    @GetMapping("/definition")
    public ResponseEntity<byte[]> getDefinitionAudio(@PathVariable String id) {
        return respond(loadVocabulary(id).getDefinitionAudio(), "definition");
    }

    // GET /api/cards/{id}/audio/example/{index}
    @GetMapping("/example/{index}")
    public ResponseEntity<byte[]> getExampleAudio(@PathVariable String id,
                                                  @PathVariable String index) {
        int parsed;
        try {
            parsed = Integer.parseInt(index);
        } catch (NumberFormatException ex) {
            // Non-numeric index → 400 validation_failed via GlobalExceptionHandler.
            throw new IllegalArgumentException("example index must be a non-negative integer, got: " + index);
        }
        if (parsed < 0) {
            throw new IllegalArgumentException("example index must be non-negative, got: " + parsed);
        }

        VocabularyCard vc = loadVocabulary(id);
        AudioClip clip = parsed < vc.getExampleAudios().size() ? vc.getExampleAudios().get(parsed) : null;
        return respond(clip, "example/" + parsed);
    }

    // Resolve and narrow to a VocabularyCard; non-vocabulary cards have no audio aspects.
    private VocabularyCard loadVocabulary(String id) {
        Card card = cardService.get(id);
        if (!(card instanceof VocabularyCard vc)) {
            throw new AudioNotFoundException("audio is only available for VOCABULARY cards");
        }
        return vc;
    }

    // Build the 200 response with the stored Content-Type, or throw if no clip exists.
    private ResponseEntity<byte[]> respond(AudioClip clip, String aspectLabel) {
        return Optional.ofNullable(clip)
                .map(AudioClip::getBytes)
                .map(bytes -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(
                                clip.getContentType() != null ? clip.getContentType() : DEFAULT_AUDIO_CONTENT_TYPE))
                        .body(bytes))
                .orElseThrow(() -> new AudioNotFoundException("no audio for aspect: " + aspectLabel));
    }
}
