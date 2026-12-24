package com.example.controller;

import com.example.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 健康检查 / 中间件连通性测试
 */
@Slf4j
@RestController
@RequestMapping("/health")
public class HealthCheckController {

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    /**
     * 总览：同时检查 DB 和 Redis
     */
    @GetMapping
    public Result<Map<String, Object>> all() {
        Map<String, Object> result = new HashMap<>();
        result.put("db", checkDb());
        result.put("redis", checkRedis());
        return Result.success(result);
    }

    /**
     * 只测 DB
     * GET /api/health/db
     */
    @GetMapping("/db")
    public Result<Map<String, Object>> db() {
        return Result.success(checkDb());
    }

    /**
     * 简单业务验证：账本数量
     * GET /api/health/db/count
     */
    @GetMapping("/db/count")
    public Result<Map<String, Object>> dbCount() {
        Map<String, Object> r = checkDb();
        if (!Boolean.TRUE.equals(r.get("ok"))) {
            return Result.success(r);
        }
        try {
            Integer n = jdbcTemplate.queryForObject("SELECT COUNT(1) FROM bill_book", Integer.class);
            r.put("billBookCount", n);
            r.put("message", "DB OK，bill_book 行数: " + n);
        } catch (Exception e) {
            r.put("ok", false);
            r.put("message", "查询 bill_book 失败（表可能还没建）: " + e.getMessage());
        }
        return Result.success(r);
    }

    /**
     * 只测 Redis
     * GET /api/health/redis
     */
    @GetMapping("/redis")
    public Result<Map<String, Object>> redis() {
        return Result.success(checkRedis());
    }

    // ========================== 内部工具 ==========================

    private Map<String, Object> checkDb() {
        Map<String, Object> r = new HashMap<>();
        try {
            if (jdbcTemplate == null) {
                r.put("ok", false);
                r.put("message", "JdbcTemplate 未注入（数据源没配好？profile 没切到 mysql？）");
                return r;
            }
            Integer ok = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            r.put("ok", true);
            r.put("message", "MySQL OK");
            r.put("ping", ok);
        } catch (Exception e) {
            log.warn("DB check failed", e);
            r.put("ok", false);
            r.put("message", e.getMessage());
        }
        return r;
    }

    private Map<String, Object> checkRedis() {
        Map<String, Object> r = new HashMap<>();
        r.put("ok", false);
        try {
            // 只要 Spring Boot 的 Redis starter 在 classpath 上，这个类就存在
            Class.forName("org.springframework.data.redis.core.StringRedisTemplate");
            // 但我们没 exclude 时才会有 RedisTemplate Bean；当前 yml exclude 了所以直接返回不可用
            r.put("message", "Redis starter 在 classpath，但被 autoconfigure.exclude 排除了（这是故意的，本地没装 Redis）");
        } catch (ClassNotFoundException e) {
            r.put("message", "Redis starter 不在 classpath");
        }
        return r;
    }
}
