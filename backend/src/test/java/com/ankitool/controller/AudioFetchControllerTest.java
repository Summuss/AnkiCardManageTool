package com.ankitool.controller;

import com.ankitool.exception.CardNotFoundException;
import com.ankitool.exception.GlobalExceptionHandler;
import com.ankitool.model.AudioClip;
import com.ankitool.model.GeneralCard;
import com.ankitool.model.VocabularyCard;
import com.ankitool.service.CardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Unit tests for AudioFetchController via MockMvc + standalone-built MVC stack.
 * Standalone setup avoids loading the full Spring context (no MongoDB needed).
 */
@ExtendWith(MockitoExtension.class)
class AudioFetchControllerTest {

    @Mock
    private CardService cardService;

    @InjectMocks
    private AudioFetchController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // Standalone setup: register the controller plus the global exception advice so
        // CardNotFoundException / IllegalArgumentException / AudioNotFoundException
        // get translated to the documented JSON error envelopes.
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void getSpellingAudio_returnsBytesWithStoredContentType() throws Exception {
        VocabularyCard vc = vocabularyWithAudios(audio(new byte[]{1, 2, 3}, "audio/mpeg"), null, null);
        when(cardService.get("card-1")).thenReturn(vc);

        mockMvc.perform(get("/api/cards/card-1/audio/spelling"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("audio/mpeg")))
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
    }

    @Test
    void getDefinitionAudio_404WhenAudioNull() throws Exception {
        VocabularyCard vc = vocabularyWithAudios(audio(new byte[]{1}, "audio/mpeg"), null, null);
        when(cardService.get("card-2")).thenReturn(vc);

        mockMvc.perform(get("/api/cards/card-2/audio/definition"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("audio_not_found"));
    }

    @Test
    void getExampleAudio_validIndex_returnsBytes() throws Exception {
        VocabularyCard vc = vocabularyWithAudios(null, null, null);
        vc.setExampleAudios(new ArrayList<>(List.of(
                audio(new byte[]{10, 11}, "audio/mpeg"),
                audio(new byte[]{20, 21}, "audio/mpeg"))));
        when(cardService.get("card-3")).thenReturn(vc);

        mockMvc.perform(get("/api/cards/card-3/audio/example/1"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(new byte[]{20, 21}));
    }

    @Test
    void getExampleAudio_indexOutOfRange_returns404() throws Exception {
        VocabularyCard vc = vocabularyWithAudios(null, null, null);
        vc.setExampleAudios(new ArrayList<>(List.of(audio(new byte[]{1}, "audio/mpeg"))));
        when(cardService.get("card-4")).thenReturn(vc);

        mockMvc.perform(get("/api/cards/card-4/audio/example/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("audio_not_found"));
    }

    @Test
    void getExampleAudio_negativeIndex_returns400() throws Exception {
        // Controller validates the index BEFORE touching CardService — no stub needed.
        mockMvc.perform(get("/api/cards/card-5/audio/example/-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation_failed"));
    }

    @Test
    void getExampleAudio_nonNumericIndex_returns400() throws Exception {
        // Controller fails the parseInt before touching CardService — no stub needed.
        mockMvc.perform(get("/api/cards/card-6/audio/example/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation_failed"));
    }

    @Test
    void getAudio_unknownCard_returns404CardNotFound() throws Exception {
        when(cardService.get("missing")).thenThrow(new CardNotFoundException("missing"));

        mockMvc.perform(get("/api/cards/missing/audio/spelling"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("card_not_found"));
    }

    @Test
    void getAudio_nonVocabularyCard_returns404AudioNotFound() throws Exception {
        // GeneralCard has no audio aspects — controller should reject it cleanly.
        GeneralCard gc = new GeneralCard();
        gc.setId("gen-1");
        gc.setContent("note");
        when(cardService.get("gen-1")).thenReturn(gc);

        mockMvc.perform(get("/api/cards/gen-1/audio/spelling"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("audio_not_found"));
    }

    private VocabularyCard vocabularyWithAudios(AudioClip spelling, AudioClip reading, AudioClip definition) {
        // Reading is accepted as a parameter for call-site clarity but not stored separately —
        // post-US3, reading shares spelling's audio. The parameter is intentionally ignored.
        VocabularyCard vc = new VocabularyCard();
        vc.setSpelling("食べる");
        vc.setReading("たべる");
        vc.setDefinition("to eat");
        vc.setSpellingAudio(spelling);
        vc.setDefinitionAudio(definition);
        return vc;
    }

    private AudioClip audio(byte[] bytes, String contentType) {
        return new AudioClip(bytes, contentType, Instant.now());
    }
}
