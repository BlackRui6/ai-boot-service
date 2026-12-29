package com.example.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * 全局 JWT 校验过滤器
 *
 * 所有经过网关的请求先过这里：
 *   - 白名单路径（登录/注册/文档）直接放行
 *   - 其他路径必须带合法 token，否则 401
 *   - 校验通过后，把 userId 塞进请求头，转发给下游业务服务
 *
 * 这样业务服务（account/book/weather）不用各自写校验，无状态解耦。
 */
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    @Value("${jwt.secret:cloud-app-secret-key-please-change-in-production-12345678}")
    private String secret;

    /** 白名单：这些路径不需要 token */
    private static final String[] WHITE_LIST = {
        "/api/auth/login",
        "/api/auth/register",
        "/api/auth/",           // auth-service 下所有接口都放行
        "/api/recipe/recipe/files/"  // 菜谱上传的图片/视频静态资源，<img>/<video> 直接访问
    };

    /**
     * 管理员专属写操作路径（POST/PUT/DELETE 需要 role=admin）
     * 查询接口不受限，普通用户照常浏览
     */
    private static final String[] ADMIN_WRITE_PREFIXES = {
        "/api/account/bill-books",
        "/api/account/categories",
        "/api/book",
        // BootAI 管理类写操作（新增资源 / 保存节点 / 切换安全策略）仅管理员可执行
        "/api/bootai/bootai/resources",
        "/api/bootai/bootai/flow",
        "/api/bootai/bootai/admin",
        // 菜谱管理（新增/编辑/删除菜谱）仅管理员可执行
        "/api/recipe/recipe"
    };

    /**
     * 虽在管理员写前缀下，但普通用户也可执行的写操作后缀（收藏/取消收藏）
     */
    private static final String USER_WRITE_SUFFIX = "/favorite";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 白名单放行
        for (String white : WHITE_LIST) {
            if (path.startsWith(white)) {
                return chain.filter(exchange);
            }
        }

        // 取 Authorization: Bearer xxx
        String auth = request.getHeaders().getFirst("Authorization");
        if (!StringUtils.hasText(auth) || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange, "缺少 token");
        }
        String token = auth.substring(7);

        try {
            SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            Claims claims = Jwts.parserBuilder().setSigningKey(key).build()
                    .parseClaimsJws(token).getBody();
            String userId = claims.getSubject();
            String role = claims.get("role", String.class);
            if (role == null || role.isEmpty()) {
                role = "user";
            }

            // 接口级权限：管理类写操作只允许管理员（admin / super_admin）
            String method = request.getMethodValue();
            boolean isWrite = "POST".equals(method) || "PUT".equals(method) || "DELETE".equals(method);
            if (isWrite && isAdminWritePath(path) && !isAdminRole(role)) {
                return forbidden(exchange, "无权限：该操作仅管理员可执行");
            }

            // 把 userId / role 透传给下游服务
            ServerHttpRequest mutated = request.mutate()
                    .header("X-User-Id", userId)
                    .header("X-User-Role", role)
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception e) {
            return unauthorized(exchange, "token 无效或已过期");
        }
    }

    private boolean isAdminWritePath(String path) {
        // 收藏/取消收藏：普通用户也可执行，不受管理员限制
        if (path.endsWith(USER_WRITE_SUFFIX)) {
            return false;
        }
        for (String prefix : ADMIN_WRITE_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** 管理员角色：admin 或 super_admin */
    private boolean isAdminRole(String role) {
        return "admin".equals(role) || "super_admin".equals(role);
    }

    private Mono<Void> forbidden(ServerWebExchange exchange, String msg) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().add("Content-Type", "application/json;charset=utf-8");
        String body = "{\"code\":403,\"message\":\"" + msg + "\"}";
        return response.writeWith(Mono.just(
                response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8))));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String msg) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json;charset=utf-8");
        String body = "{\"code\":401,\"message\":\"" + msg + "\"}";
        return response.writeWith(Mono.just(
                response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8))));
    }

    @Override
    public int getOrder() {
        return -100;   // 越早执行越好
    }
}
