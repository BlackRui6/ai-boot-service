package com.example.bootai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * 大模型接入配置（Nacos 的 bootai-service-dev.yaml 中 bootai.llm.*）
 * 加 @RefreshScope：Nacos 配置变更后热更新，不用重启服务
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "bootai.llm")
public class LlmProperties {

    /** OpenAI 兼容接口地址，如 http://192.168.123.18:8000/v1 */
    private String baseUrl = "http://192.168.123.18:8000/v1";

    /** API Key */
    private String apiKey = "";

    /** 默认模型名 */
    private String model = "DeepSeek-V4.1-Flash";

    /** 请求超时（秒） */
    private int timeoutSeconds = 60;

    /** 默认温度 */
    private double defaultTemperature = 0.3;

    /** 最大输出 token 数 */
    private int maxTokens = 1024;
}
