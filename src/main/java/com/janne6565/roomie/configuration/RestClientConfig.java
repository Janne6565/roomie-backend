package com.janne6565.roomie.configuration;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(20);

    /** Token exchange and userinfo calls to Google and GitHub. */
    @Bean
    public RestClient oAuthRestClient() {
        return RestClient.builder().requestFactory(factory()).build();
    }

    /** IKEA search and 3D models. Models are a few MB, so the read timeout is generous. */
    @Bean
    public RestClient ikeaRestClient() {
        return RestClient.builder().requestFactory(factory()).build();
    }

    /** Poly Pizza's search API. */
    @Bean
    public RestClient polyPizzaRestClient() {
        return RestClient.builder().requestFactory(factory()).build();
    }

    private static JdkClientHttpRequestFactory factory() {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(READ_TIMEOUT);
        return factory;
    }
}
