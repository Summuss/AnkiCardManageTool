package com.ankitool.client;

import com.ankitool.config.RestClientConfig;
import com.ankitool.exception.DictionaryUpstreamException;
import com.ankitool.exception.DictionaryWordNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class MojiClientTest {

    private MockRestServiceServer server;
    private MojiClient mojiClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.mojidict.com");
        server = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();
        RestClientConfig.MojiProperties properties = new RestClientConfig.MojiProperties(
                "https://api.mojidict.com",
                "/app/mojidict/api/v1/search/all",
                "/app/mojidict/api/v1/word/detailInfo",
                "test-token",
                5000,
                5000
        );
        mojiClient = new MojiClient(restClient, properties);
    }

    @Test
    void search_usesMojiSearchRequestShape() {
        server.expect(once(), requestTo("https://api.mojidict.com/app/mojidict/api/v1/search/all?text=%E3%81%BF%E3%81%8A%E3%81%8F&types=102&types=106&types=103&types=671&highlight=true"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-moji-token", "test-token"))
                .andRespond(withSuccess("""
                        {"word":{"list":[{"targetId":"198949703","targetType":102,"title":"みおくる | 見送る","excerpt":"snippet"}]}}
                        """, MediaType.APPLICATION_JSON));

        MojiClient.MojiSearchResponse response = mojiClient.search("みおく");

        assertThat(response.word().list()).hasSize(1);
        assertThat(response.word().list().get(0).targetId()).isEqualTo("198949703");
        server.verify();
    }

    @Test
    void detail_mapsNotFoundToDictionaryWordNotFound() {
        server.expect(requestTo("https://api.mojidict.com/app/mojidict/api/v1/word/detailInfo?wordId=missing"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("x-moji-token", "test-token"))
                .andRespond(withResourceNotFound());

        assertThatThrownBy(() -> mojiClient.detail("missing"))
                .isInstanceOf(DictionaryWordNotFoundException.class);
    }

    @Test
    void search_mapsUpstreamFailureToDictionaryUpstreamError() {
        server.expect(requestTo("https://api.mojidict.com/app/mojidict/api/v1/search/all?text=fail&types=102&types=106&types=103&types=671&highlight=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());

        assertThatThrownBy(() -> mojiClient.search("fail"))
                .isInstanceOf(DictionaryUpstreamException.class);
    }

    @Test
    void detail_mapsOtherNon2xxToDictionaryUpstreamError() {
        server.expect(requestTo("https://api.mojidict.com/app/mojidict/api/v1/word/detailInfo?wordId=rate-limited"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> mojiClient.detail("rate-limited"))
                .isInstanceOf(DictionaryUpstreamException.class);
    }
}
