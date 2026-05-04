package com.ankitool.controller;

import com.ankitool.model.AudioClip;
import com.ankitool.model.CardType;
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
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests for RenderController.renderFront focused on the US3 contract:
 *   - When the random picker selects "reading", the audio that autoplays is sourced
 *     from spellingAudio (FR-014).
 *   - When the chosen aspect's audio is null, the prompt renders silently (no <audio>
 *     element) — picker is NOT re-rolled (Q1 clarification).
 *
 * The reading-only fixtures below force the picker to a deterministic outcome by
 * leaving every other aspect blank, so the random selection has only one candidate.
 */
@ExtendWith(MockitoExtension.class)
class RenderControllerTest {

    @Mock
    private CardService cardService;

    @InjectMocks
    private RenderController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        // Standalone setup with a real Thymeleaf engine pointed at the production templates.
        // ClassLoaderTemplateResolver is used instead of SpringResourceTemplateResolver because
        // the latter requires an ApplicationContext that doesn't exist in standalone MockMvc.
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("/templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        ThymeleafViewResolver viewResolver = new ThymeleafViewResolver();
        viewResolver.setTemplateEngine(engine);
        viewResolver.setCharacterEncoding("UTF-8");

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setViewResolvers(viewResolver)
                .build();
    }

    @Test
    void front_readingPrompt_usesSpellingAudio() throws Exception {
        // Reading is the ONLY non-empty audio-bearing candidate (spelling/definition empty,
        // examples empty). The picker therefore must pick reading, and the audio attached
        // to that candidate must be the spelling clip.
        VocabularyCard vc = readingOnlyCard("たべる");
        vc.setSpellingAudio(new AudioClip(new byte[]{0x77, 0x78, 0x79}, "audio/mpeg", Instant.now()));
        when(cardService.get("card-r1")).thenReturn(vc);

        mockMvc.perform(get("/render/card-r1/front"))
                .andExpect(status().isOk())
                // Prompt text is the reading.
                .andExpect(content().string(containsString("たべる")))
                .andExpect(content().string(containsString("发音")))
                // <audio> element is rendered (autoplay via inline data URL).
                .andExpect(content().string(containsString("<audio")))
                .andExpect(content().string(containsString("id=\"ankiAudio\"")))
                .andExpect(content().string(containsString("再次播放")))
                // The base64 of {0x77, 0x78, 0x79} is "d3h5".
                .andExpect(content().string(containsString("d3h5")));
    }

    @Test
    void front_readingPrompt_silentWhenSpellingAudioNull() throws Exception {
        // Same setup but no spelling audio — Q1 clarification says: render the prompt text
        // with NO <audio> element, do not re-roll the picker.
        VocabularyCard vc = readingOnlyCard("たべる");
        vc.setSpellingAudio(null);
        when(cardService.get("card-r2")).thenReturn(vc);

        mockMvc.perform(get("/render/card-r2/front"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("たべる")))
                .andExpect(content().string(containsString("发音")))
                // No <audio> tag should be in the rendered HTML.
                .andExpect(content().string(not(containsString("<audio"))))
                .andExpect(content().string(not(containsString("再次播放"))));
    }

    @Test
    void front_audioPrompt_includesThreePlayScript() throws Exception {
        VocabularyCard vc = readingOnlyCard("たべる");
        vc.setSpellingAudio(new AudioClip(new byte[]{0x77, 0x78, 0x79}, "audio/mpeg", Instant.now()));
        when(cardService.get("card-r3")).thenReturn(vc);

        mockMvc.perform(get("/render/card-r3/front"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-max-auto-plays=\"3\"")))
                .andExpect(content().string(containsString("const maxAutoPlays = 3")))
                .andExpect(content().string(containsString("playCount < maxAutoPlays")))
                .andExpect(content().string(containsString("replayAnkiAudio")));
    }

    @Test
    void front_audioPrompt_omitsThreePlayScriptWhenAudioMissing() throws Exception {
        VocabularyCard vc = readingOnlyCard("たべる");
        vc.setSpellingAudio(null);
        when(cardService.get("card-r4")).thenReturn(vc);

        mockMvc.perform(get("/render/card-r4/front"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-max-auto-plays"))))
                .andExpect(content().string(not(containsString("playCount < maxAutoPlays"))));
    }

    @Test
    void back_showsWordClassWhenPresent() throws Exception {
        VocabularyCard vc = backCard("見送る", "verb");
        when(cardService.get("card-back-word-class")).thenReturn(vc);

        mockMvc.perform(get("/render/card-back-word-class/back"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("verb")))
                .andExpect(content().string(not(containsString("Word class"))));
    }

    @Test
    void back_omitsWordClassWhenBlank() throws Exception {
        VocabularyCard vc = backCard("見送る", "");
        when(cardService.get("card-back-no-word-class")).thenReturn(vc);

        mockMvc.perform(get("/render/card-back-no-word-class/back"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Word class"))))
                .andExpect(content().string(not(containsString("undefined"))));
    }

    @Test
    void front_spellingPrompt_showsAspectLabel() throws Exception {
        VocabularyCard vc = new VocabularyCard();
        vc.setId("card-spelling");
        vc.setSpelling("見送る");
        vc.setReading("");
        vc.setDefinition("");
        vc.setExamples(new ArrayList<>());
        vc.setExampleAudios(new ArrayList<>());
        when(cardService.get("card-spelling")).thenReturn(vc);

        mockMvc.perform(get("/render/card-spelling/front"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("見送る")))
                .andExpect(content().string(containsString("拼写")));
    }

    @Test
    void front_definitionPrompt_showsAspectLabel() throws Exception {
        VocabularyCard vc = new VocabularyCard();
        vc.setId("card-definition");
        vc.setSpelling("");
        vc.setReading("");
        vc.setDefinition("送行");
        vc.setExamples(new ArrayList<>());
        vc.setExampleAudios(new ArrayList<>());
        when(cardService.get("card-definition")).thenReturn(vc);

        mockMvc.perform(get("/render/card-definition/front"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("送行")))
                .andExpect(content().string(containsString("释义")));
    }

    @Test
    void front_examplePrompt_showsAspectLabel() throws Exception {
        VocabularyCard vc = new VocabularyCard();
        vc.setId("card-example");
        vc.setSpelling("");
        vc.setReading("");
        vc.setDefinition("");
        vc.setExamples(List.of("飛んでいく鳥を見送る。"));
        vc.setExampleAudios(new ArrayList<>());
        when(cardService.get("card-example")).thenReturn(vc);

        mockMvc.perform(get("/render/card-example/front"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("飛んでいく鳥を見送る。")))
                .andExpect(content().string(containsString("例句")));
    }

    /**
     * Helper: a vocabulary card whose only audio-bearing aspect is reading
     * (spelling left empty so the renderer never picks it; definition empty too;
     * no examples). Spelling text MUST be set elsewhere if you want the spelling
     * clip to be available — for these tests we set spelling text + audio just so
     * `vc.getSpellingAudio()` returns the bytes when the renderer queries it.
     *
     * Note: spelling text being non-empty would normally make spelling a candidate
     * too. To keep reading deterministic, we leave spelling text blank; the audio
     * field is read directly by the reading candidate, independent of spelling text
     * being a candidate itself.
     */
    private VocabularyCard readingOnlyCard(String reading) {
        VocabularyCard vc = new VocabularyCard();
        vc.setId("card-r");
        vc.setSpelling("");          // empty → spelling is NOT a candidate prompt
        vc.setReading(reading);      // non-empty → reading IS the only candidate prompt
        vc.setDefinition("");        // empty → not a candidate
        vc.setExamples(new ArrayList<>());
        vc.setExampleAudios(new ArrayList<>());
        return vc;
    }

    private VocabularyCard backCard(String spelling, String wordClass) {
        VocabularyCard vc = new VocabularyCard();
        vc.setId("card-back");
        vc.setType(CardType.VOCABULARY);
        vc.setSpelling(spelling);
        vc.setReading("みおくる");
        vc.setPitchAccent("0");
        vc.setDefinition("送行");
        vc.setWordClass(wordClass);
        vc.setExamples(List.of("友人を駅まで見送る。"));
        vc.setExampleAudios(new ArrayList<>());
        return vc;
    }
}
