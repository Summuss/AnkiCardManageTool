package com.ankitool.exception;

import com.ankitool.ankiconnect.AnkiConnectException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(CardNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleNotFound(CardNotFoundException ex) {
        return Map.of("error", "card_not_found", "message", ex.getMessage());
    }

    // Thrown by AudioFetchController when the requested aspect has no stored audio
    // (skip flag ON, prior TTS failure, empty source text, or out-of-range example index).
    @ExceptionHandler(AudioNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleAudioNotFound(AudioNotFoundException ex) {
        return Map.of("error", "audio_not_found", "message", ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleValidation(MethodArgumentNotValidException ex) {
        // Use defaultMessage only (matches the contract shape in api.md — no field prefix)
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return Map.of("error", "validation_failed", "message", message);
    }

    // IllegalArgumentException is thrown by TagService.normalize() when a blank tag
    // reaches the service layer (defensive guard for callers that skip upstream filtering).
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleIllegalArgument(IllegalArgumentException ex) {
        return Map.of("error", "validation_failed", "message", ex.getMessage());
    }

    @ExceptionHandler(DictionaryWordNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleDictionaryWordNotFound(DictionaryWordNotFoundException ex) {
        return Map.of("error", "dictionary_word_not_found", "message", ex.getMessage());
    }

    @ExceptionHandler(DictionaryUpstreamException.class)
    public ResponseEntity<Map<String, Object>> handleDictionaryUpstream(DictionaryUpstreamException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "dictionary_upstream_error");
        body.put("message", ex.getMessage());
        body.put("status", HttpStatus.BAD_GATEWAY.value());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(body);
    }

    @ExceptionHandler(AnkiConnectException.class)
    public ResponseEntity<Map<String, Object>> handleAnkiConnect(AnkiConnectException ex) {
        HttpStatus status = ex.isValidation()
                ? HttpStatus.BAD_REQUEST
                : ex.isUnreachable() ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.isValidation() ? "validation_failed" : "anki_connect_error");
        body.put("message", ex.getMessage());
        body.put("status", status.value());
        return ResponseEntity.status(status).body(body);
    }
}
