package com.ankitool.ankiconnect;

public class AnkiConnectException extends RuntimeException {

    public enum Kind {
        UNREACHABLE,
        FAILED,
        VALIDATION
    }

    private final Kind kind;

    private AnkiConnectException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }

    public static AnkiConnectException unreachable(String message, Throwable cause) {
        return new AnkiConnectException(Kind.UNREACHABLE, message, cause);
    }

    public static AnkiConnectException failed(String message) {
        return new AnkiConnectException(Kind.FAILED, message, null);
    }

    public static AnkiConnectException validation(String message) {
        return new AnkiConnectException(Kind.VALIDATION, message, null);
    }

    public Kind getKind() {
        return kind;
    }

    public boolean isUnreachable() {
        return kind == Kind.UNREACHABLE;
    }

    public boolean isValidation() {
        return kind == Kind.VALIDATION;
    }
}
