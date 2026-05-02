package com.ankitool.tts;

import com.ankitool.model.AudioClip;
import com.google.api.gax.rpc.ApiException;
import com.google.cloud.texttospeech.v1.AudioConfig;
import com.google.cloud.texttospeech.v1.SynthesizeSpeechRequest;
import com.google.cloud.texttospeech.v1.SynthesizeSpeechResponse;
import com.google.cloud.texttospeech.v1.TextToSpeechClient;
import com.google.protobuf.ByteString;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TtsServiceTest {

    // TtsProperties built by hand — matches application.yml defaults from quickstart §1.
    private TtsClientConfig.TtsProperties props;

    @Mock
    private TextToSpeechClient client;

    // TtsService is constructed manually so we can inject both the client and props.
    private TtsService ttsService;

    @BeforeEach
    void setUp() {
        props = new TtsClientConfig.TtsProperties();
        props.setEnabled(true);
        props.setLanguageCode("ja-JP");
        props.setVoiceName("ja-JP-Chirp3-HD-Aoede");
        props.setAudioEncoding("MP3");
        ttsService = new TtsService(client, props);
    }

    // (a) Successful synthesis returns an AudioClip with correct contentType and non-null bytes.
    @Test
    void synthesize_success_returnsAudioClip() {
        byte[] fakeAudio = new byte[]{1, 2, 3};
        SynthesizeSpeechResponse response = SynthesizeSpeechResponse.newBuilder()
                .setAudioContent(ByteString.copyFrom(fakeAudio))
                .build();
        when(client.synthesizeSpeech(any(SynthesizeSpeechRequest.class))).thenReturn(response);

        Optional<AudioClip> result = ttsService.synthesize("食べる");

        assertThat(result).isPresent();
        assertThat(result.get().getBytes()).isEqualTo(fakeAudio);
        assertThat(result.get().getContentType()).isEqualTo("audio/mpeg");
        assertThat(result.get().getGeneratedAt()).isNotNull();
    }

    // (b) ApiException from the client is caught; method returns Optional.empty() (does not propagate).
    @Test
    void synthesize_apiException_returnsEmpty() {
        when(client.synthesizeSpeech(any(SynthesizeSpeechRequest.class)))
                .thenThrow(mock(ApiException.class));

        Optional<AudioClip> result = ttsService.synthesize("食べる");

        assertThat(result).isEmpty();
    }

    // (c) Blank or null input returns Optional.empty() WITHOUT invoking the client.
    @Test
    void synthesize_blankInput_returnsEmptyWithoutCallingClient() {
        assertThat(ttsService.synthesize("")).isEmpty();
        assertThat(ttsService.synthesize("   ")).isEmpty();
        assertThat(ttsService.synthesize(null)).isEmpty();
        // Client must never have been touched for any of these calls.
        verifyNoInteractions(client);
    }

    // (d) The outgoing request carries the configured language code, voice name, and audio encoding.
    @Test
    void synthesize_requestCarriesConfiguredParams() {
        byte[] fakeAudio = new byte[]{7, 8, 9};
        SynthesizeSpeechResponse response = SynthesizeSpeechResponse.newBuilder()
                .setAudioContent(ByteString.copyFrom(fakeAudio))
                .build();
        when(client.synthesizeSpeech(any(SynthesizeSpeechRequest.class))).thenReturn(response);

        ttsService.synthesize("たべる");

        ArgumentCaptor<SynthesizeSpeechRequest> captor =
                ArgumentCaptor.forClass(SynthesizeSpeechRequest.class);
        verify(client).synthesizeSpeech(captor.capture());

        SynthesizeSpeechRequest req = captor.getValue();
        assertThat(req.getVoice().getLanguageCode()).isEqualTo("ja-JP");
        assertThat(req.getVoice().getName()).isEqualTo("ja-JP-Chirp3-HD-Aoede");
        // AudioEncoding.MP3 maps to enum value 2 in the protobuf encoding.
        assertThat(req.getAudioConfig().getAudioEncoding().name()).isEqualTo("MP3");
    }
}
