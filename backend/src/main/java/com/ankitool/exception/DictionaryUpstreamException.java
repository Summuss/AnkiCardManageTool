package com.ankitool.exception;

public class DictionaryUpstreamException extends RuntimeException {

    public DictionaryUpstreamException(String message) {
        super(message);
    }

    public DictionaryUpstreamException(String message, Throwable cause) {
        super(message, cause);
    }
}
