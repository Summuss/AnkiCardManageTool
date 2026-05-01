package com.ankitool.exception;

public class CardNotFoundException extends RuntimeException {

    public CardNotFoundException(String id) {
        super("Card not found: " + id);
    }
}
