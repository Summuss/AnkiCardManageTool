package com.ankitool.controller;

import com.ankitool.exception.CardNotFoundException;
import com.ankitool.model.Aspect;
import com.ankitool.model.AudioClip;
import com.ankitool.model.Card;
import com.ankitool.model.VocabularyCard;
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

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

@Controller
@RequestMapping("/render")
public class RenderController {

    private final CardService cardService;
    private static final Map<Aspect, String> ASPECT_LABELS = Map.of(
            Aspect.SPELLING, "拼写",
            Aspect.READING, "发音",
            Aspect.DEFINITION, "释义",
            Aspect.EXAMPLE, "例句"
    );

    public RenderController(CardService cardService) {
        this.cardService = cardService;
    }

    /**
     * GET /render/{id}
     *
     * Safe default: vocabulary cards render their back side (full info), general cards
     * render their single-side template. Backwards-compatible with Anki note types that
     * previously used this URL for both front and back.
     */
    @GetMapping(value = "/{id}", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String render(@PathVariable String id, Model model) {
        Card card = cardService.get(id);
        model.addAttribute("card", card);
        return switch (card.getType()) {
            case VOCABULARY -> "vocabulary-back";
            case GENERAL    -> "general";
        };
    }

    /**
     * GET /render/{id}/back
     *
     * Renders the full vocabulary card (spelling, reading, pitch, definition, examples).
     * No audio — the back is for verification, not listening (FR-010).
     */
    @GetMapping(value = "/{id}/back", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String renderBack(@PathVariable String id, Model model) {
        Card card = cardService.get(id);
        model.addAttribute("card", card);
        return switch (card.getType()) {
            case VOCABULARY -> "vocabulary-back";
            case GENERAL    -> "general";
        };
    }

    /**
     * GET /render/{id}/front
     *
     * Randomly selects one non-empty aspect from {spelling, reading, definition, one example}
     * and renders it as the study prompt. If the chosen aspect has a stored AudioClip its bytes
     * are base64-encoded and passed as an inline data URL for autoplay (FR-006 – FR-009).
     *
     * Selection uses Stream + ThreadLocalRandom (Constitution I — no imperative loop).
     */
    @GetMapping(value = "/{id}/front", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public String renderFront(@PathVariable String id, Model model) {
        Card card = cardService.get(id);

        // General cards do not have a front/back distinction; fall back to their single template.
        if (!(card instanceof VocabularyCard vc)) {
            model.addAttribute("card", card);
            return "general";
        }

        // Build the list of prompt candidates for every non-empty aspect.
        // Each candidate carries its aspect so the template can label the prompt.
        List<FrontCandidate> candidates = new ArrayList<>();
        if (isNonEmpty(vc.getSpelling()))
            candidates.add(new FrontCandidate(vc.getSpelling(), vc.getSpellingAudio(), Aspect.SPELLING));
        // Reading shares spelling's audio (US3 / FR-014). When the picker lands on the
        // reading prompt we play the spelling clip; if spellingAudio is null, the template
        // omits the <audio> element entirely (silent prompt — per spec Q1 clarification).
        if (isNonEmpty(vc.getReading()))
            candidates.add(new FrontCandidate(vc.getReading(), vc.getSpellingAudio(), Aspect.READING));
        if (isNonEmpty(vc.getDefinition()))
            candidates.add(new FrontCandidate(vc.getDefinition(), vc.getDefinitionAudio(), Aspect.DEFINITION));

        // Add one randomly-selected example (if any non-empty examples exist).
        List<String> examples = vc.getExamples();
        List<AudioClip> exAudios = vc.getExampleAudios();
        List<Integer> exampleIndices = IntStream.range(0, examples.size())
                .filter(i -> isNonEmpty(examples.get(i)))
                .boxed()
                .toList();
        if (!exampleIndices.isEmpty()) {
            int pick = exampleIndices.get(ThreadLocalRandom.current().nextInt(exampleIndices.size()));
            AudioClip clip = pick < exAudios.size() ? exAudios.get(pick) : null;
            candidates.add(new FrontCandidate(examples.get(pick), clip, Aspect.EXAMPLE));
        }

        // Choose one candidate at random.
        FrontCandidate chosen = candidates.isEmpty()
                ? new FrontCandidate(vc.getSpelling(), null, Aspect.SPELLING)
                : candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));

        String prompt = chosen.prompt();
        AudioClip clip = chosen.audio();

        model.addAttribute("prompt", prompt);
        model.addAttribute("aspectLabel", ASPECT_LABELS.get(chosen.aspect()));

        // Build an inline data URL only when audio bytes exist for the chosen aspect.
        // The template omits the <audio> element entirely when audioDataUrl is null (FR-008c).
        if (clip != null && clip.getBytes() != null) {
            String b64 = Base64.getEncoder().encodeToString(clip.getBytes());
            String contentType = clip.getContentType() != null ? clip.getContentType() : "audio/mpeg";
            model.addAttribute("audioDataUrl", "data:" + contentType + ";base64," + b64);
        } else {
            model.addAttribute("audioDataUrl", null);
        }

        return "vocabulary-front";
    }

    // Null-safe non-empty check used when filtering candidates.
    private boolean isNonEmpty(String s) {
        return s != null && !s.isBlank();
    }

    private record FrontCandidate(String prompt, AudioClip audio, Aspect aspect) {
    }

    // Return 404 with a plain HTML body when the requested card does not exist.
    // Content-Type is forced to text/html so Anki can render the error message.
    @ExceptionHandler(CardNotFoundException.class)
    public ResponseEntity<String> handleNotFound(CardNotFoundException ex) {
        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.TEXT_HTML)
                .body("<p>Card not found.</p>");
    }
}
