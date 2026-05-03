package com.ankitool.dto;

import java.util.List;

public record WordDetailDto(
        String wordId,
        String spelling,
        String reading,
        String pitchAccent,
        List<DefinitionDto> definitions
) {
    public WordDetailDto {
        definitions = definitions == null ? List.of() : List.copyOf(definitions);
    }
}
