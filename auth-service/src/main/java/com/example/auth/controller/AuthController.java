package com.example.auth.controller;

import com.example.auth.entity.SysMenu;
import com.example.auth.entity.User;
import com.example.auth.mapper.UserMapper;
import com.example.auth.service.MenuService;
import com.example.auth.util.JwtUtil;
import com.example.common.BusinessException;
import com.example.common.Result;
import io.jsonwebtoken.Claims;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 认证接口
 *   注册  POST /auth/register
 *   登录  POST /auth/login  → 返回 token
 *
 * 适配多端：前端 Web、小程序、App 都调这同一个登录口。
 * 后续加微信登录：新增 POST /auth/login/wechat 接收 code 即可，互不影响。
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final MenuService menuService;

    public AuthController(UserMapper userMapper, JwtUtil jwtUtil, MenuService menuService) {
        this.userMapper = userMapper;
        this.jwtUtil = jwtUtil;
        this.menuService = menuService;
    }

    @PostMapping("/register")
    public Result<User> register(@RequestBody User body) {
        if (body.getUsername() == null || body.getPassword() == null) {
            throw new BusinessException("用户名和密码必填");
        }
        // 简化演示：密码明文存。生产请用 BCryptPasswordEncoder 加密
        User exist = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, body.getUsername()));
        if (exist != null) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(body.getUsername());
        user.setPassword(body.getPassword());
        user.setNickname(body.getNickname());
        // 注册默认普通用户；管理员需在数据库里手动改 role
        user.setRole("user");
        user.setStatus(1);
        userMapper.insert(user);
        user.setPassword(null);
        return Result.success(user);
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody User body) {
        User user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<User>()
                        .eq(User::getUsername, body.getUsername()));
        if (user == null || !user.getPassword().equals(body.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() != 1) {
            throw new BusinessException("账号已禁用");
        }
        String role = user.getRole() == null ? "user" : user.getRole();
        String token = jwtUtil.generate(user.getId(), user.getUsername(), role);
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("userId", user.getId());
        data.put("username", user.getUsername());
        data.put("nickname", user.getNickname());
        data.put("role", role);
        return Result.success(data);
    }

    /** 当前登录用户可见菜单树（前端侧边栏 + 动态路由用） */
    @GetMapping("/menus")
    public Result<List<SysMenu>> menus(@RequestHeader(value = "Authorization", required = false) String auth) {
        String role = resolveRole(auth);
        return Result.success(menuService.getMenuTree(role));
    }

    /** 当前登录用户权限标识（按钮级显隐用） */
    @GetMapping("/permissions")
    public Result<List<String>> permissions(@RequestHeader(value = "Authorization", required = false) String auth) {
        String role = resolveRole(auth);
        return Result.success(menuService.getPermissions(role));
    }

    /** 从 Authorization 头解析 token 拿角色；解析失败抛异常 */
    private String resolveRole(String auth) {
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new BusinessException("未登录");
        }
        try {
            Claims claims = jwtUtil.parse(auth.substring(7));
            String role = claims.get("role", String.class);
            return (role == null || role.isEmpty()) ? "user" : role;
        } catch (Exception e) {
            throw new BusinessException("token 无效或已过期");
        }
    }
}
