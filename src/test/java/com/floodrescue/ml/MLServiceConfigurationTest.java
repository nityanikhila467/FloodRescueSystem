package com.floodrescue.ml;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MLServiceConfigurationTest {

    @Test
    @DisplayName("Verify application.properties defaults ml.service.url to port 5001")
    void testDefaultMLServiceUrlIsPort5001() throws IOException {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new ResourcePropertySource(new ClassPathResource("application.properties")));
        String mlUrl = env.getProperty("ml.service.url");
        assertEquals("http://localhost:5001/predict", mlUrl);
    }

    @Test
    @DisplayName("Verify environment variable ML_SERVICE_URL overrides default port 5001")
    void testEnvironmentVariableOverridesMLServiceUrl() throws IOException {
        StandardEnvironment env = new StandardEnvironment() {
            @Override
            protected void customizePropertySources(MutablePropertySources propertySources) {
                super.customizePropertySources(propertySources);
                Map<String, Object> map = new HashMap<>();
                map.put("ML_SERVICE_URL", "http://custom-ml-host:9000/predict");
                propertySources.addFirst(new MapPropertySource("customEnv", map));
            }
        };
        env.getPropertySources().addLast(new ResourcePropertySource(new ClassPathResource("application.properties")));
        String mlUrl = env.getProperty("ml.service.url");
        assertEquals("http://custom-ml-host:9000/predict", mlUrl);
    }
}

