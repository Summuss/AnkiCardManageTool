package com.ankitool.tts;

import com.ankitool.model.AudioClip;
import com.google.cloud.texttospeech.v1.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Wraps the Google Cloud Text-to-Speech client to produce AudioClip values.
 *
 * Design rules:
 * - Failures NEVER propagate — every exception is caught and Optional.empty() returned.
 *   This ensures a TTS outage or misconfiguration does not block card saves.
 * - When the TTS client bean is absent (gcp.tts.enabled=false) the injected client
 *   reference is null; the service handles this by always returning Optional.empty().
 */
@Service
public class TtsService {

    private static final Logger log = LoggerFactory.getLogger(TtsService.class);

    // Nullable — only present when gcp.tts.enabled=true and ADC credentials are valid.
    private final TextToSpeechClient client;

    private final TtsClientConfig.TtsProperties props;

    // @Autowired(required=false) lets Spring inject null when the bean is absent (disabled TTS).
    @Autowired
    public TtsService(@Autowired(required = false) TextToSpeechClient client,
                      TtsClientConfig.TtsProperties props) {
        this.client = client;
        this.props = props;
    }

    /**
     * Synthesizes the given text using the configured Chirp 3 voice.
     *
     * @param text the text to synthesize; blank or null returns Optional.empty() immediately.
     * @return an AudioClip on success, or Optional.empty() on any failure or when TTS is disabled.
     */
    public Optional<AudioClip> synthesize(String text) {
        // Reject blank input without touching the client.
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        // If the client bean was not created (disabled TTS), skip silently.
        if (client == null || !props.isEnabled()) {
            return Optional.empty();
        }
        try {
            SynthesisInput input = SynthesisInput.newBuilder().setText(text).build();

            VoiceSelectionParams voice = VoiceSelectionParams.newBuilder()
                    .setLanguageCode(props.getLanguageCode())
                    .setName(props.getVoiceName())
                    .build();

            // Map the string encoding name (e.g. "MP3") to the protobuf enum value.
            AudioEncoding encoding = AudioEncoding.valueOf(props.getAudioEncoding());
            AudioConfig audioConfig = AudioConfig.newBuilder()
                    .setAudioEncoding(encoding)
                    .build();

            SynthesizeSpeechRequest request = SynthesizeSpeechRequest.newBuilder()
                    .setInput(input)
                    .setVoice(voice)
                    .setAudioConfig(audioConfig)
                    .build();

            SynthesizeSpeechResponse response = client.synthesizeSpeech(request);
            byte[] audioBytes = response.getAudioContent().toByteArray();

            // "audio/mpeg" corresponds to MP3; other encodings could be added if props change.
            String contentType = "MP3".equals(props.getAudioEncoding()) ? "audio/mpeg" : "audio/ogg";

            return Optional.of(new AudioClip(audioBytes, contentType, Instant.now()));

        } catch (Exception e) {
            // Swallow all TTS failures so the caller (CardService) can save the card without audio.
            log.warn("TTS synthesis failed for text '{}': {}", text, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Synthesizes multiple text aspects in parallel.
     *
     * Each entry in the input map is dispatched as an async task using CompletableFuture.
     * All tasks run concurrently; results are collected once every future completes.
     * Constitution Principle I: no imperative loops — Stream + CompletableFuture only.
     *
     * @param aspects map from aspect-name (e.g. "spelling") to the text to synthesize.
     * @return map from the same aspect-names to Optional<AudioClip> (empty on individual failures).
     */
    public Map<String, Optional<AudioClip>> synthesizeAll(Map<String, String> aspects) {
        // Launch one async task per aspect.
        Map<String, CompletableFuture<Optional<AudioClip>>> futures = aspects.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> CompletableFuture.supplyAsync(() -> synthesize(e.getValue()))
                ));

        // Wait for all futures to finish before returning (allOf blocks until every task is done).
        CompletableFuture.allOf(futures.values().toArray(new CompletableFuture[0])).join();

        // Collect the results, unwrapping each CompletableFuture (they are all done at this point).
        return futures.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> e.getValue().join()
                ));
    }
}
