package com.ankitool.exception;

/**
 * Thrown by AudioFetchController when a card exists but the requested aspect has no
 * stored audio (skip flag ON, prior TTS failure, source text empty, or — for the
 * example aspect — index out of range). Translated to 404 audio_not_found by
 * GlobalExceptionHandler.
 */
public class AudioNotFoundException extends RuntimeException {

    public AudioNotFoundException(String message) {
        super(message);
    }
}
