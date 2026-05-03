package com.ankitool.dto;

import java.util.List;

public record DefinitionDto(
        String id,
        String text,
        List<String> examples
) {
    public DefinitionDto {
        examples = examples == null ? List.of() : List.copyOf(examples);
    }
}
