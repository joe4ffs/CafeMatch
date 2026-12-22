package com.cafematch.config;

import java.net.http.HttpClient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class PlacesClientConfig {

    /** RestClient for Google Places (New). The API key never leaves the backend. */
    @Bean
    RestClient placesRestClient(RestClient.Builder builder, PlacesProperties props) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(props.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(props.readTimeout());

        return builder
                .baseUrl(props.baseUrl())
                .defaultHeader("X-Goog-Api-Key", props.apiKey() == null ? "" : props.apiKey())
                .requestFactory(requestFactory)
                .build();
    }
}
