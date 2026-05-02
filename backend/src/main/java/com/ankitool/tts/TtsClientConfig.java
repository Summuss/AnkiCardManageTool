package com.ankitool.tts;

import com.google.api.gax.core.FixedCredentialsProvider;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.texttospeech.v1.TextToSpeechClient;
import com.google.cloud.texttospeech.v1.TextToSpeechSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;

/**
 * Spring configuration for the Google Cloud TTS client.
 *
 * The client bean is only created when gcp.tts.enabled=true (default).
 * If ADC credentials are missing the factory method catches the exception, logs a warning,
 * and returns null — Spring treats a null @Bean as absent, so TtsService's
 * @Autowired(required=false) receives null and disables all TTS calls gracefully.
 * The app starts normally; every audio slot stays null until credentials are configured.
 */
@Configuration
@EnableConfigurationProperties(TtsClientConfig.TtsProperties.class)
public class TtsClientConfig {

    private static final Logger log = LoggerFactory.getLogger(TtsClientConfig.class);

    // The TextToSpeechClient bean is only attempted when TTS is enabled.
    // Credential resolution order (first match wins):
    //   1. gcp.tts.credentialsFile — explicit service-account JSON key file path in application.yml
    //   2. Application Default Credentials (ADC) — gcloud auth or GOOGLE_APPLICATION_CREDENTIALS
    // Any failure is caught so a missing or invalid credentials file does not crash startup.
    @Bean
    @ConditionalOnProperty(name = "gcp.tts.enabled", havingValue = "true", matchIfMissing = true)
    public TextToSpeechClient textToSpeechClient(TtsProperties props) {
        try {
            String credFile = props.getCredentialsFile();
            if (credFile != null && !credFile.isBlank()) {
                // Load credentials explicitly from the configured JSON key file.
                GoogleCredentials credentials = GoogleCredentials
                        .fromStream(new FileInputStream(credFile))
                        .createScoped("https://www.googleapis.com/auth/cloud-platform");
                TextToSpeechSettings settings = TextToSpeechSettings.newBuilder()
                        .setCredentialsProvider(FixedCredentialsProvider.create(credentials))
                        .build();
                log.info("GCP TTS client initialised using credentials file: {}", credFile);
                return TextToSpeechClient.create(settings);
            }
            // Fall back to Application Default Credentials.
            log.info("GCP TTS client initialised using Application Default Credentials.");
            return TextToSpeechClient.create();
        } catch (Exception e) {
            log.warn("GCP TTS client could not be initialised — audio generation disabled. " +
                     "Set gcp.tts.credentialsFile in application.yml or run " +
                     "'gcloud auth application-default login'. Cause: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Binds the gcp.tts.* keys from application.yml into a typed properties object.
     * Fields mirror the YAML structure documented in quickstart.md §1.
     */
    @ConfigurationProperties(prefix = "gcp.tts")
    public static class TtsProperties {

        // Whether to call the TTS API at all. Set false for offline development.
        private boolean enabled = true;

        // BCP-47 language code for voice selection (e.g. "ja-JP").
        private String languageCode = "ja-JP";

        // Chirp 3 voice name (e.g. "ja-JP-Chirp3-HD-Aoede").
        private String voiceName = "ja-JP-Chirp3-HD-Aoede";

        // Output audio encoding name as a string so we can map it to the protobuf enum at runtime.
        private String audioEncoding = "MP3";

        // Absolute path to a Google Cloud service-account JSON key file.
        // When set, this takes priority over Application Default Credentials.
        // Leave blank to use ADC (gcloud auth application-default login).
        private String credentialsFile;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }

        public String getLanguageCode() { return languageCode; }
        public void setLanguageCode(String languageCode) { this.languageCode = languageCode; }

        public String getVoiceName() { return voiceName; }
        public void setVoiceName(String voiceName) { this.voiceName = voiceName; }

        public String getAudioEncoding() { return audioEncoding; }
        public void setAudioEncoding(String audioEncoding) { this.audioEncoding = audioEncoding; }

        public String getCredentialsFile() { return credentialsFile; }
        public void setCredentialsFile(String credentialsFile) { this.credentialsFile = credentialsFile; }
    }
}
