package com.ankitool.model;

import org.springframework.data.annotation.TypeAlias;

import java.time.Instant;

// AudioClip is an embedded value object, NOT a separate MongoDB document.
// Stored as an inline BSON sub-document inside the parent VocabularyCard.
// Keeping audio bytes inline (rather than GridFS) is safe because a few seconds
// of MP3 audio is ≈ 10–60 KB, well below MongoDB's 16 MB document limit.
@TypeAlias("audio")
public class AudioClip {

    // Raw audio bytes (MP3 by default, matching gcp.tts.audioEncoding config).
    private byte[] bytes;

    // MIME type, e.g. "audio/mpeg". Sent as the Content-Type when streaming to HTML.
    private String contentType;

    // Timestamp set when TTS produced these bytes. Used by selective-regeneration
    // logic in CardService to decide whether audio is still current.
    private Instant generatedAt;

    public AudioClip() {}

    public AudioClip(byte[] bytes, String contentType, Instant generatedAt) {
        this.bytes = bytes;
        this.contentType = contentType;
        this.generatedAt = generatedAt;
    }

    public byte[] getBytes() { return bytes; }
    public void setBytes(byte[] bytes) { this.bytes = bytes; }

    public String getContentType() { return contentType; }
    public void setContentType(String contentType) { this.contentType = contentType; }

    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}
