package com.coldchain.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "coldchain.ollama")
public class OllamaProperties {
    private String baseUrl;
    private String model;
    private int timeoutSeconds;
}
