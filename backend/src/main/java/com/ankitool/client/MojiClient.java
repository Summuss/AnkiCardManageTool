package com.ankitool.client;

import com.ankitool.config.RestClientConfig;
import com.ankitool.exception.DictionaryUpstreamException;
import com.ankitool.exception.DictionaryWordNotFoundException;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;

@Component
public class MojiClient {

    private final RestClient restClient;
    private final RestClientConfig.MojiProperties properties;

    public MojiClient(RestClient mojiRestClient, RestClientConfig.MojiProperties properties) {
        this.restClient = mojiRestClient;
        this.properties = properties;
    }

    public MojiSearchResponse search(String text) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(properties.searchPath())
                            .queryParam("text", text)
                            .queryParam("types", 102, 106, 103, 671)
                            .queryParam("highlight", true)
                            .build())
                    .header("x-moji-token", properties.token())
                    .retrieve()
                    .body(MojiSearchResponse.class);
        } catch (RestClientResponseException ex) {
            throw new DictionaryUpstreamException("Moji dictionary search failed.", ex);
        } catch (ResourceAccessException ex) {
            throw new DictionaryUpstreamException("Moji dictionary search timed out or was unreachable.", ex);
        } catch (RestClientException ex) {
            throw new DictionaryUpstreamException("Moji dictionary search failed.", ex);
        }
    }

    public MojiDetailResponse detail(String wordId) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(properties.detailPath())
                            .queryParam("wordId", wordId)
                            .build())
                    .header("x-moji-token", properties.token())
                    .retrieve()
                    .body(MojiDetailResponse.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                throw new DictionaryWordNotFoundException(wordId);
            }
            throw new DictionaryUpstreamException("Moji dictionary detail lookup failed.", ex);
        } catch (ResourceAccessException ex) {
            throw new DictionaryUpstreamException("Moji dictionary detail lookup timed out or was unreachable.", ex);
        } catch (RestClientException ex) {
            throw new DictionaryUpstreamException("Moji dictionary detail lookup failed.", ex);
        }
    }

    public record MojiSearchResponse(MojiWordList word) {
    }

    public record MojiWordList(List<MojiSearchItem> list) {
    }

    public record MojiSearchItem(
            String targetId,
            Integer targetType,
            String title,
            String excerpt
    ) {
    }

    public record MojiDetailResponse(
            MojiWord word,
            List<MojiSubdetail> subdetails,
            List<MojiExample> examples
    ) {
    }

    public record MojiWord(
            String spell,
            String pron,
            String accent
    ) {
    }

    public record MojiSubdetail(
            @JsonProperty("_id") String id,
            String relaId,
            String title,
            String lang,
            String wordId
    ) {
    }

    public record MojiExample(
            String subdetailsId,
            String title,
            String lang
    ) {
    }
}
