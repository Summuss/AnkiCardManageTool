package com.ankitool.model;

import jakarta.validation.constraints.NotBlank;
import org.springframework.data.annotation.TypeAlias;

@TypeAlias("general")
public class GeneralCard extends Card {

    @NotBlank
    private String content;

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
