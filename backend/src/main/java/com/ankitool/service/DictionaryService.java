package com.ankitool.service;

import com.ankitool.client.MojiClient;
import com.ankitool.dto.DefinitionDto;
import com.ankitool.dto.DictionarySearchResultDto;
import com.ankitool.dto.WordDetailDto;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DictionaryService {

    private static final int WORD_TARGET_TYPE = 102;

    private final MojiClient mojiClient;

    public DictionaryService(MojiClient mojiClient) {
        this.mojiClient = mojiClient;
    }

    public List<DictionarySearchResultDto> search(String text) {
        MojiClient.MojiSearchResponse response = mojiClient.search(text);
        List<MojiClient.MojiSearchItem> items = response != null
                && response.word() != null
                && response.word().list() != null
                ? response.word().list()
                : List.of();

        return items.stream()
                .filter(item -> item != null && item.targetType() != null && item.targetType() == WORD_TARGET_TYPE)
                .map(item -> new DictionarySearchResultDto(
                        defaultString(item.targetId()),
                        defaultString(item.title()),
                        defaultString(item.excerpt()),
                        extractWordClass(item.excerpt())
                ))
                .toList();
    }

    public WordDetailDto detail(String wordId) {
        MojiClient.MojiDetailResponse response = mojiClient.detail(wordId);
        MojiClient.MojiWord word = response != null ? response.word() : null;
        List<MojiClient.MojiSubdetail> subdetails = response != null && response.subdetails() != null
                ? response.subdetails()
                : List.of();
        List<MojiClient.MojiExample> examples = response != null && response.examples() != null
                ? response.examples()
                : List.of();

        Map<String, List<String>> examplesByDefinition = examples.stream()
                .filter(example -> example != null && "ja".equals(example.lang()))
                .collect(Collectors.groupingBy(
                        example -> defaultString(example.subdetailsId()),
                        Collectors.mapping(example -> defaultString(example.title()), Collectors.toList())
                ));

        List<DefinitionDto> definitions = subdetails.stream()
                .filter(subdetail -> subdetail != null && "ja".equals(subdetail.lang()))
                .map(subdetail -> new DefinitionDto(
                        defaultString(subdetail.id()),
                        defaultString(subdetail.title()),
                        examplesByDefinition.getOrDefault(exampleJoinKey(subdetail), List.of())
                ))
                .toList();

        return new WordDetailDto(
                wordId,
                word == null ? "" : defaultString(word.spell()),
                word == null ? "" : defaultString(word.pron()),
                word == null ? "" : defaultString(word.accent()),
                definitions
        );
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private String extractWordClass(String excerpt) {
        if (excerpt == null || !excerpt.startsWith("[")) {
            return "";
        }
        int end = excerpt.indexOf(']');
        if (end <= 1) {
            return "";
        }
        return excerpt.substring(1, end).trim();
    }

    private String exampleJoinKey(MojiClient.MojiSubdetail subdetail) {
        return subdetail.relaId() == null || subdetail.relaId().isBlank()
                ? defaultString(subdetail.id())
                : subdetail.relaId();
    }
}
