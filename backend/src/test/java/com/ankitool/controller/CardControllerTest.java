package com.ankitool.controller;

import com.ankitool.model.Card;
import com.ankitool.model.CardType;
import com.ankitool.model.VocabularyCard;
import com.ankitool.service.CardService;
import com.ankitool.service.SearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CardControllerTest {

    @Mock
    private CardService cardService;

    @Mock
    private SearchService searchService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new CardController(cardService, searchService)).build();
    }

    @Test
    void createVocabulary_acceptsAndReturnsWordClass() throws Exception {
        when(cardService.create(any(Card.class))).thenAnswer(invocation -> invocation.getArgument(0));

        mockMvc.perform(post("/api/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type":"VOCABULARY",
                                  "spelling":"見送る",
                                  "reading":"みおくる",
                                  "definition":"送行",
                                  "wordClass":"他动·五段",
                                  "examples":[],
                                  "tags":[]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.wordClass").value("他动·五段"));

        ArgumentCaptor<Card> captor = ArgumentCaptor.forClass(Card.class);
        org.mockito.Mockito.verify(cardService).create(captor.capture());
        VocabularyCard saved = (VocabularyCard) captor.getValue();
        assertThat(saved.getType()).isEqualTo(CardType.VOCABULARY);
        assertThat(saved.getWordClass()).isEqualTo("他动·五段");
    }
}
