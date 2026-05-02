package com.ankitool.model;

import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.TypeAlias;

/**
 * Card for free-form study notes (grammar explanations, mnemonics, etc.).
 * Tags are inherited from {@link Card} and shared across all card types —
 * a single unified tag namespace matches Anki's own tag model.
 * No audio or front/back distinction; general cards keep single-side rendering.
 */
@TypeAlias("general")
public class GeneralCard extends Card {

    @NotBlank
    private String content;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
