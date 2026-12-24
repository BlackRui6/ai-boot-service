package com.example.controller;

import com.example.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 配置中心演示接口
 *
 * 验证点：
 *   1. 启动时从 Nacos 配置中心拉取 account.welcome / account.version
 *   2. 带 @RefreshScope：在 Nacos 控制台改这两个值并发布后，
 *      不重启服务，再次访问本接口能拿到新值（热更新）
 */
@RestController
@RequestMapping("/config-demo")
@RefreshScope
public class ConfigDemoController {

    @Value("${account.welcome:本地默认值-Nacos未拉到}")
    private String welcome;

    @Value("${account.version:本地默认值-Nacos未拉到}")
    private String version;

    @GetMapping("/show")
    public Result<Map<String, Object>> show() {
        Map<String, Object> map = new HashMap<>();
        map.put("welcome", welcome);
        map.put("version", version);
        map.put("source", "如果上面不是'本地默认值'，说明已从 Nacos 配置中心拉取成功");
        return Result.success(map);
    }
}
