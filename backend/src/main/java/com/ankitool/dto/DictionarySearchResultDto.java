package com.ankitool.dto;

public record DictionarySearchResultDto(
        String wordId,
        String title,
        String excerpt,
        String wordClass
) {
}
