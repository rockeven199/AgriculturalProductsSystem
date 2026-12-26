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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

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
     * 流式调用大模型：思考过程与回答内容分别通过回调输出。
     *
     * @param systemPrompt 系统提示
     * @param userPrompt   本轮用户问题
     * @param history      历史多轮对话(role 为 user/assistant)
     * @param model        指定模型名
     * @param onThinking   思考片段回调
     * @param onContent    回答片段回调
     */
    public void chatStream(String systemPrompt, String userPrompt, List<Map<String, String>> history,
                           String model, Consumer<String> onThinking, Consumer<String> onContent) throws Exception {
        String baseUrl = ollamaProperties.getBaseUrl();
        int timeoutSec = ollamaProperties.getTimeoutSeconds();

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        if (history != null && !history.isEmpty()) {
            messages.addAll(history);
        }
        messages.add(Map.of("role", "user", "content", userPrompt));

        String payload = objectMapper.writeValueAsString(Map.of(
                "model", model,
                "messages", messages,
                "stream", true
        ));

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/chat"))
                .timeout(Duration.ofSeconds(timeoutSec))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();

        HttpResponse<Stream<String>> response = client.send(request, HttpResponse.BodyHandlers.ofLines());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Ollama 返回状态码 " + response.statusCode());
        }

        try (Stream<String> lines = response.body()) {
            Iterator<String> it = lines.iterator();
            while (it.hasNext()) {
                String line = it.next();
                if (line == null || line.isBlank()) {
                    continue;
                }
                JsonNode node = objectMapper.readTree(line);
                if (node.has("error")) {
                    throw new IllegalStateException(node.get("error").asText());
                }
                JsonNode message = node.path("message");
                String thinking = message.path("thinking").asText("");
                if (!thinking.isEmpty()) {
                    onThinking.accept(thinking);
                }
                String content = message.path("content").asText("");
                if (!content.isEmpty()) {
                    onContent.accept(content);
                }
            }
        }
        log.info("Ollama 流式生成完成(model={})", model);
    }

    /**
     * 列出 Ollama 已安装的模型；服务不可用时返回空列表。
     */
    public List<String> listModels() {
        try {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(2000);
            factory.setReadTimeout(3000);
            RestClient rc = RestClient.builder()
                    .baseUrl(ollamaProperties.getBaseUrl())
                    .requestFactory(factory)
                    .build();
            String body = rc.get().uri("/api/tags").retrieve().body(String.class);
            JsonNode root = objectMapper.readTree(body);
            List<String> names = new ArrayList<>();
            root.path("models").forEach(n -> names.add(n.path("name").asText()));
            return names;
        } catch (Exception e) {
            log.warn("获取 Ollama 模型列表失败: {}", e.getMessage());
            return List.of();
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
