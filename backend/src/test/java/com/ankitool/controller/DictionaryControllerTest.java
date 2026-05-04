package com.ankitool.controller;

import com.ankitool.dto.DefinitionDto;
import com.ankitool.dto.DictionarySearchResultDto;
import com.ankitool.dto.WordDetailDto;
import com.ankitool.exception.DictionaryUpstreamException;
import com.ankitool.exception.DictionaryWordNotFoundException;
import com.ankitool.service.DictionaryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DictionaryController.class)
class DictionaryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DictionaryService dictionaryService;

    @Test
    void search_returnsProjectedResults() throws Exception {
        when(dictionaryService.search("みおく")).thenReturn(List.of(
                new DictionarySearchResultDto("198949703", "みおくる | 見送る", "[他动·五段] snippet", "他动·五段")
        ));

        mockMvc.perform(get("/api/dictionary/search").param("text", "みおく"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].wordId").value("198949703"))
                .andExpect(jsonPath("$[0].title").value("みおくる | 見送る"))
                .andExpect(jsonPath("$[0].excerpt").value("[他动·五段] snippet"))
                .andExpect(jsonPath("$[0].wordClass").value("他动·五段"));
    }

    @Test
    void detail_returnsProjectedWord() throws Exception {
        when(dictionaryService.detail("198949703")).thenReturn(new WordDetailDto(
                "198949703",
                "見送る",
                "みおくる",
                "⓪③",
                List.of(new DefinitionDto("59627", "離れていくものを見つづける。", List.of("飛んでいく鳥を見送る。")))
        ));

        mockMvc.perform(get("/api/dictionary/words/198949703"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wordId").value("198949703"))
                .andExpect(jsonPath("$.spelling").value("見送る"))
                .andExpect(jsonPath("$.definitions[0].id").value("59627"))
                .andExpect(jsonPath("$.definitions[0].examples[0]").value("飛んでいく鳥を見送る。"));
    }

    @Test
    void search_rejectsBlankText() throws Exception {
        mockMvc.perform(get("/api/dictionary/search").param("text", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation_failed"));
    }

    @Test
    void search_mapsUpstreamFailure() throws Exception {
        when(dictionaryService.search("fail")).thenThrow(new DictionaryUpstreamException("Moji unavailable"));

        mockMvc.perform(get("/api/dictionary/search").param("text", "fail"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("dictionary_upstream_error"));
    }

    @Test
    void detail_mapsNotFound() throws Exception {
        when(dictionaryService.detail("missing")).thenThrow(new DictionaryWordNotFoundException("missing"));

        mockMvc.perform(get("/api/dictionary/words/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("dictionary_word_not_found"));
    }
}
