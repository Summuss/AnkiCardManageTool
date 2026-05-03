package com.ankitool.controller;

import com.ankitool.dto.DictionarySearchResultDto;
import com.ankitool.dto.WordDetailDto;
import com.ankitool.service.DictionaryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dictionary")
public class DictionaryController {

    private final DictionaryService dictionaryService;

    public DictionaryController(DictionaryService dictionaryService) {
        this.dictionaryService = dictionaryService;
    }

    @GetMapping("/search")
    public List<DictionarySearchResultDto> search(@RequestParam(required = false) String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Query parameter 'text' is required and must be non-blank.");
        }
        return dictionaryService.search(text);
    }

    @GetMapping("/words/{wordId}")
    public WordDetailDto detail(@PathVariable String wordId) {
        if (wordId == null || wordId.isBlank()) {
            throw new IllegalArgumentException("Path parameter 'wordId' is required and must be non-blank.");
        }
        return dictionaryService.detail(wordId);
    }
}
