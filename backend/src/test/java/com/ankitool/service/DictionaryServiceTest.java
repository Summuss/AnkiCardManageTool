package com.ankitool.service;

import com.ankitool.client.MojiClient;
import com.ankitool.dto.DefinitionDto;
import com.ankitool.dto.DictionarySearchResultDto;
import com.ankitool.dto.WordDetailDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DictionaryServiceTest {

    @Mock
    private MojiClient mojiClient;

    private DictionaryService dictionaryService;

    @BeforeEach
    void setUp() {
        dictionaryService = new DictionaryService(mojiClient);
    }

    @Test
    void search_projectsOnlyWordResultsAndPreservesOrder() {
        MojiClient.MojiSearchResponse response = new MojiClient.MojiSearchResponse(
                new MojiClient.MojiWordList(List.of(
                        new MojiClient.MojiSearchItem("word-1", 102, "みおくる | 見送る", null),
                        new MojiClient.MojiSearchItem("grammar-1", 106, "grammar result", "ignored"),
                        new MojiClient.MojiSearchItem("word-2", 102, "みおく | 見置く", "[他动·五段] snippet")
                ))
        );
        when(mojiClient.search("みおく")).thenReturn(response);

        List<DictionarySearchResultDto> results = dictionaryService.search("みおく");

        assertThat(results).containsExactly(
                new DictionarySearchResultDto("word-1", "みおくる | 見送る", "", ""),
                new DictionarySearchResultDto("word-2", "みおく | 見置く", "[他动·五段] snippet", "他动·五段")
        );
    }

    @Test
    void search_extractsWordClassFromOnlyTheFirstLeadingBracketGroup() {
        MojiClient.MojiSearchResponse response = new MojiClient.MojiSearchResponse(
                new MojiClient.MojiWordList(List.of(
                        new MojiClient.MojiSearchItem("word-1", 102, "見送る", "[ 他动·五段 ] 送行"),
                        new MojiClient.MojiSearchItem("word-2", 102, "見置く", "[a][b] text"),
                        new MojiClient.MojiSearchItem("word-3", 102, "空", "[] empty"),
                        new MojiClient.MojiSearchItem("word-4", 102, "plain", "no bracket"),
                        new MojiClient.MojiSearchItem("word-5", 102, "broken", "[未閉合")
                ))
        );
        when(mojiClient.search("edge")).thenReturn(response);

        List<DictionarySearchResultDto> results = dictionaryService.search("edge");

        assertThat(results).extracting(DictionarySearchResultDto::wordClass)
                .containsExactly("他动·五段", "a", "", "", "");
    }

    @Test
    void detail_projectsJapaneseDefinitionsAndExamplesOnly() {
        MojiClient.MojiDetailResponse response = new MojiClient.MojiDetailResponse(
                new MojiClient.MojiWord("見送る", "みおくる", null),
                List.of(
                        new MojiClient.MojiSubdetail("def-1", "def-1", "離れていくものを見つづける。", "ja", "word-1"),
                        new MojiClient.MojiSubdetail("def-zh", "def-zh", "送行", "zh-CN", "word-1"),
                        new MojiClient.MojiSubdetail("def-2", "def-2", "実行を先へ延ばす。", "ja", "word-1")
                ),
                List.of(
                        new MojiClient.MojiExample("def-1", "飛んでいく鳥を見送る。", "ja"),
                        new MojiClient.MojiExample("def-1", "目送飞走的鸟。", "zh-CN"),
                        new MojiClient.MojiExample("def-2", "出発を見送る。", "ja"),
                        new MojiClient.MojiExample("orphan", "孤立した例文。", "ja")
                )
        );
        when(mojiClient.detail("word-1")).thenReturn(response);

        WordDetailDto detail = dictionaryService.detail("word-1");

        assertThat(detail.wordId()).isEqualTo("word-1");
        assertThat(detail.spelling()).isEqualTo("見送る");
        assertThat(detail.reading()).isEqualTo("みおくる");
        assertThat(detail.pitchAccent()).isEqualTo("");
        assertThat(detail.definitions()).containsExactly(
                new DefinitionDto("def-1", "離れていくものを見つづける。", List.of("飛んでいく鳥を見送る。")),
                new DefinitionDto("def-2", "実行を先へ延ばす。", List.of("出発を見送る。"))
        );
    }

    @Test
    void detail_joinsJapaneseDefinitionExamplesByRelaIdWhenIdsDiffer() {
        MojiClient.MojiDetailResponse response = new MojiClient.MojiDetailResponse(
                new MojiClient.MojiWord("見送る", "みおくる", "⓪③"),
                List.of(
                        new MojiClient.MojiSubdetail("59627", "59627", "目送", "zh-CN", "word-1"),
                        new MojiClient.MojiSubdetail("wkR0mh8Kaf", "59627", "離れていくものを見つづける。", "ja", "word-1")
                ),
                List.of(
                        new MojiClient.MojiExample("59627", "飛んでいく鳥を見送る。", "ja"),
                        new MojiClient.MojiExample("59627", "目送飞去的小鸟。", "zh-CN")
                )
        );
        when(mojiClient.detail("word-1")).thenReturn(response);

        WordDetailDto detail = dictionaryService.detail("word-1");

        assertThat(detail.definitions()).containsExactly(
                new DefinitionDto("wkR0mh8Kaf", "離れていくものを見つづける。", List.of("飛んでいく鳥を見送る。"))
        );
    }
}
