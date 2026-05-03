package com.ankitool.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
@EnableConfigurationProperties(RestClientConfig.MojiProperties.class)
public class RestClientConfig {

    @Bean
    public RestClient mojiRestClient(MojiProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.connectTimeoutMillis()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.readTimeoutMillis()));

        return RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @ConfigurationProperties("dictionary.moji")
    public record MojiProperties(
            String baseUrl,
            String searchPath,
            String detailPath,
            String token,
            long connectTimeoutMillis,
            long readTimeoutMillis
    ) {
        public MojiProperties {
            token = token == null ? "" : token;
        }
    }
}
