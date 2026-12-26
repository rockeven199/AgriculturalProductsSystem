package com.coldchain.ai;

import com.coldchain.config.OllamaProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 本地 Ollama 大模型客户端
 * 通过 REST API 调用 Ollama /api/chat, 失败时优雅降级。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OllamaClient {

    private final OllamaProperties ollamaProperties;
    private final ObjectMapper objectMapper;

    /**
     * 调用大模型生成回复。
     * @param systemPrompt 系统提示(角色与约束)
     * @param userPrompt 用户输入(数据)
     * @return 模型生成的文本; 调用失败时返回 null
     */
    public String chat(String systemPrompt, String userPrompt) {
        String baseUrl = ollamaProperties.getBaseUrl();
        String model = ollamaProperties.getModel();
        int timeoutSec = ollamaProperties.getTimeoutSeconds();
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout((int) java.time.Duration.ofSeconds(5).toMillis());
            factory.setReadTimeout((int) java.time.Duration.ofSeconds(timeoutSec).toMillis());

            RestClient restClient = RestClient.builder()
                    .baseUrl(baseUrl)
                    .requestFactory(factory)
                    .build();

            Map<String, Object> systemMsg = Map.of("role", "system", "content", systemPrompt);
            Map<String, Object> userMsg = Map.of("role", "user", "content", userPrompt);
            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", List.of(systemMsg, userMsg),
                    "stream", false
            );

            String response = restClient.post()
                    .uri("/api/chat")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(response);
            JsonNode content = root.path("message").path("content");
            if (content.isMissingNode()) {
                log.warn("Ollama 返回缺少 message.content: {}", response);
                return null;
            }
            String text = content.asText();
            log.info("Ollama 生成完成(model={}), 字数={}", model, text.length());
            return text;
        } catch (Exception e) {
            log.error("调用 Ollama 失败(baseUrl={}, model={}): {}", baseUrl, model, e.getMessage());
            return null;
        }
    }

    /**
     * 检查 Ollama 服务是否可用
     */
    public boolean isAvailable() {
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(2000);
            factory.setReadTimeout(2000);
            RestClient rc = RestClient.builder()
                    .baseUrl(ollamaProperties.getBaseUrl())
                    .requestFactory(factory)
                    .build();
            rc.get().uri("/api/tags").retrieve().toBodilessEntity();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

}
