package com.itxinfei.eldercare.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.itxinfei.eldercare.properties.AiConfigProperties;
import com.itxinfei.eldercare.service.AiTextClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * 大模型文本生成客户端实现（FR-3.26）。
 * <p>
 * 复用 itxinfei-eldercare.ai.* 配置（AiConfigProperties），provider=dashscope 且 api-key 非空时
 * 调用通义千问 OpenAI 兼容接口；否则 available()=false，由业务侧降级本地模板。
 * 流式走 JDK HttpClient 读取 SSE（data: {...}），逐片段回调。
 *
 * @author itxinfei-eldercare
 */
@Slf4j
@Service
public class AiTextClientImpl implements AiTextClient {

    private final ObjectMapper mapper = new ObjectMapper();

    @Resource
    private AiConfigProperties aiConfigProperties;

    @Override
    public boolean available() {
        return aiConfigProperties != null
                && "dashscope".equalsIgnoreCase(aiConfigProperties.getProvider())
                && aiConfigProperties.getApiKey() != null
                && !aiConfigProperties.getApiKey().trim().isEmpty();
    }

    @Override
    public String modelName() {
        return available() ? aiConfigProperties.getModel() : "mock-template";
    }

    @Override
    public String complete(String system, String user, int maxTokens) {
        if (!available()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        try {
            stream(system, user, maxTokens, sb::append, err -> log.warn("大模型调用失败, err={}", err));
        } catch (Exception e) {
            log.warn("大模型调用异常", e);
            return null;
        }
        String text = sb.toString().trim();
        return text.isEmpty() ? null : text;
    }

    @Override
    public void stream(String system, String user, int maxTokens, Consumer<String> onDelta, Consumer<String> onError) {
        if (!available()) {
            onError.accept("LLM_DISABLED");
            return;
        }
        JSONObject body = new JSONObject();
        body.set("model", aiConfigProperties.getModel());
        body.set("stream", Boolean.TRUE);
        body.set("temperature", aiConfigProperties.getTemperature());
        body.set("max_tokens", maxTokens);
        JSONArray messages = new JSONArray();
        messages.add(new JSONObject().set("role", "system").set("content", system));
        messages.add(new JSONObject().set("role", "user").set("content", user));
        body.set("messages", messages);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(aiConfigProperties.getBaseUrl() + "/chat/completions"))
                .header("Authorization", "Bearer " + aiConfigProperties.getApiKey())
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(90))
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        try {
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                onError.accept("HTTP_" + response.statusCode());
                return;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty() || !line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    JsonNode node = mapper.readTree(data);
                    JsonNode delta = node.path("choices").path(0).path("delta").path("content");
                    if (delta != null && !delta.isNull()) {
                        String piece = delta.asText();
                        if (!piece.isEmpty()) {
                            onDelta.accept(piece);
                        }
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            onError.accept("INTERRUPTED");
        } catch (Exception e) {
            log.warn("大模型流式调用异常", e);
            onError.accept("ERROR:" + e.getMessage());
        }
    }
}
