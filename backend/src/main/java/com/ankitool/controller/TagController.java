package com.ankitool.controller;

import com.ankitool.service.TagService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    // Returns every distinct tag name across all cards, sorted alphabetically.
    // The frontend TagInput.jsx calls this on mount to populate autocomplete suggestions.
    @GetMapping
    public List<String> listAll() {
        return tagService.listAll();
    }
}
