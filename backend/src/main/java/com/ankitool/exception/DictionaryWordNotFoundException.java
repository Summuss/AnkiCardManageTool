package com.ankitool.exception;

public class DictionaryWordNotFoundException extends RuntimeException {

    public DictionaryWordNotFoundException(String wordId) {
        super("Dictionary word not found: " + wordId);
    }
}
