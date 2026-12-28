package com.example.bootai.client;

import com.example.bootai.config.LlmProperties;
import com.example.common.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 大模型客户端：调用 OpenAI 兼容的 /chat/completions 流式接口
 * 使用 JDK 自带 HttpURLConnection，逐行读取 SSE，把每个 token 回调给调用方
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);

    private final LlmProperties props;
    private final ObjectMapper objectMapper;

    public LlmClient(LlmProperties props, ObjectMapper objectMapper) {
        this.props = props;
        this.objectMapper = objectMapper;
    }

    /**
     * 流式对话
     *
     * @param messages    上下文消息列表（role/content）
     * @param model       模型名，为空用配置默认值
     * @param temperature 温度
     * @param maxTokens   最大输出 token
     * @param onToken     每收到一个 token 回调
     * @return 完整回答文本
     */
    public String streamChat(List<Map<String, Object>> messages, String model,
                             double temperature, int maxTokens,
                             java.util.function.Consumer<String> onToken) {
        String urlStr = trimEnd(props.getBaseUrl()) + "/chat/completions";
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(props.getTimeoutSeconds() * 1000);
            conn.setReadTimeout(props.getTimeoutSeconds() * 1000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "text/event-stream");
            if (props.getApiKey() != null && !props.getApiKey().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + props.getApiKey());
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", (model == null || model.isEmpty()) ? props.getModel() : model);
            body.put("messages", messages);
            body.put("stream", true);
            body.put("temperature", temperature);
            body.put("max_tokens", maxTokens);

            byte[] payload = objectMapper.writeValueAsBytes(body);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
                os.flush();
            }

            int code = conn.getResponseCode();
            if (code != 200) {
                String err = readAll(conn.getErrorStream());
                throw new BusinessException("模型服务返回错误(" + code + "): " + err);
            }

            StringBuilder full = new StringBuilder();
            try (InputStream is = conn.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.isEmpty()) {
                        continue;
                    }
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    JsonNode node = objectMapper.readTree(data);
                    JsonNode choices = node.get("choices");
                    if (choices == null || choices.size() == 0) {
                        continue;
                    }
                    JsonNode delta = choices.get(0).get("delta");
                    if (delta == null || delta.get("content") == null) {
                        continue;
                    }
                    String token = delta.get("content").asText();
                    if (token.isEmpty()) {
                        continue;
                    }
                    full.append(token);
                    if (onToken != null) {
                        onToken.accept(token);
                    }
                }
            }
            return full.toString();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用大模型失败: {}", e.getMessage());
            throw new BusinessException("调用大模型失败: " + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** 同步非流式调用（备选） */
    public String chat(List<Map<String, Object>> messages, String model, double temperature, int maxTokens) {
        return streamChat(messages, model, temperature, maxTokens, null);
    }

    /**
     * 带工具（function calling）的非流式调用
     * 返回：{ content, finishReason, toolCalls: [ { id, name, arguments } ] }
     */
    public Map<String, Object> chatWithTools(List<Map<String, Object>> messages, String model,
                                             double temperature, int maxTokens,
                                             List<Map<String, Object>> tools) {
        String urlStr = trimEnd(props.getBaseUrl()) + "/chat/completions";
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(props.getTimeoutSeconds() * 1000);
            conn.setReadTimeout(props.getTimeoutSeconds() * 1000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (props.getApiKey() != null && !props.getApiKey().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + props.getApiKey());
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", (model == null || model.isEmpty()) ? props.getModel() : model);
            body.put("messages", messages);
            body.put("stream", false);
            body.put("temperature", temperature);
            body.put("max_tokens", maxTokens);
            if (tools != null && !tools.isEmpty()) {
                body.put("tools", tools);
                body.put("tool_choice", "auto");
            }

            byte[] payload = objectMapper.writeValueAsBytes(body);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload);
                os.flush();
            }

            int code = conn.getResponseCode();
            if (code != 200) {
                String err = readAll(conn.getErrorStream());
                throw new BusinessException("模型服务返回错误(" + code + "): " + err);
            }

            JsonNode node;
            try (InputStream is = conn.getInputStream()) {
                node = objectMapper.readTree(is);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            List<Map<String, String>> toolCalls = new ArrayList<>();
            String content = "";
            String finishReason = "";
            JsonNode choices = node.get("choices");
            if (choices != null && choices.size() > 0) {
                JsonNode first = choices.get(0);
                JsonNode msg = first.get("message");
                if (msg != null && msg.get("content") != null) {
                    content = msg.get("content").asText();
                }
                if (first.get("finish_reason") != null) {
                    finishReason = first.get("finish_reason").asText();
                }
                JsonNode tc = msg == null ? null : msg.get("tool_calls");
                if (tc != null) {
                    for (JsonNode t : tc) {
                        Map<String, String> call = new LinkedHashMap<>();
                        call.put("id", t.get("id") == null ? "" : t.get("id").asText());
                        JsonNode fn = t.get("function");
                        call.put("name", fn == null || fn.get("name") == null ? "" : fn.get("name").asText());
                        call.put("arguments", fn == null || fn.get("arguments") == null ? "{}" : fn.get("arguments").asText());
                        toolCalls.add(call);
                    }
                }
            }
            result.put("content", content);
            result.put("finishReason", finishReason);
            result.put("toolCalls", toolCalls);
            return result;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.error("调用大模型失败: {}", e.getMessage());
            throw new BusinessException("调用大模型失败: " + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** 列出可用模型（调试用） */
    public List<String> listModels() {
        List<String> models = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(trimEnd(props.getBaseUrl()) + "/models");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(props.getTimeoutSeconds() * 1000);
            conn.setReadTimeout(props.getTimeoutSeconds() * 1000);
            if (props.getApiKey() != null && !props.getApiKey().isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + props.getApiKey());
            }
            try (InputStream is = conn.getInputStream()) {
                JsonNode node = objectMapper.readTree(is);
                JsonNode data = node.get("data");
                if (data != null) {
                    for (JsonNode n : data) {
                        models.add(n.get("id").asText());
                    }
                }
            }
        } catch (Exception e) {
            log.warn("获取模型列表失败: {}", e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return models;
    }

    private static String trimEnd(String s) {
        if (s == null) {
            return "";
        }
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static String readAll(InputStream is) {
        if (is == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                sb.append(line);
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }
}
