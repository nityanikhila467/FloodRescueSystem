package com.floodrescue.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class AppConfig {

    /**
     * Shared RestTemplate bean for communicating with the Python ML microservice via JSON.
     * Configured with connect and read timeouts to prevent blocking if the ML service is slow or offline.
     */
    @Bean
    public RestTemplate restTemplate(
            @Value("${ml.service.connect-timeout-ms:2000}") int connectTimeout,
            @Value("${ml.service.read-timeout-ms:2000}") int readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return new RestTemplate(factory);
    }
}
