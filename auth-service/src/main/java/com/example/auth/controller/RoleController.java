package com.example.auth.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.auth.entity.SysMenu;
import com.example.auth.entity.SysRoleMenu;
import com.example.auth.entity.User;
import com.example.auth.mapper.SysMenuMapper;
import com.example.auth.mapper.SysRoleMenuMapper;
import com.example.auth.mapper.UserMapper;
import com.example.auth.util.JwtUtil;
import com.example.common.BusinessException;
import com.example.common.Result;
import io.jsonwebtoken.Claims;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 角色 / 菜单权限管理接口（仅管理员可访问）
 *   GET  /auth/users                  用户列表（含角色）
 *   PUT  /auth/users/{id}/role        修改用户角色
 *   GET  /auth/menus/all              全部菜单（树形，供勾选）
 *   GET  /auth/roles/{role}/menus     某角色已配置的菜单 id 列表
 *   PUT  /auth/roles/{role}/menus     保存某角色的菜单配置（先删后插）
 */
@RestController
@RequestMapping("/auth")
public class RoleController {

    private final UserMapper userMapper;
    private final SysMenuMapper sysMenuMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final JwtUtil jwtUtil;

    public RoleController(UserMapper userMapper, SysMenuMapper sysMenuMapper,
                          SysRoleMenuMapper sysRoleMenuMapper, JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.sysMenuMapper = sysMenuMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
        this.jwtUtil = jwtUtil;
    }

    @GetMapping("/users")
    public Result<List<User>> listUsers(@RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        List<User> users = userMapper.selectList(null);
        users.forEach(u -> u.setPassword(null));
        return Result.success(users);
    }

    @PutMapping("/users/{id}/role")
    public Result<Void> updateRole(@RequestHeader(value = "Authorization", required = false) String auth,
                                   @PathVariable Long id,
                                   @RequestBody java.util.Map<String, String> body) {
        requireAdmin(auth);
        String role = body.get("role");
        if (role == null || (!"admin".equals(role) && !"user".equals(role) && !"super_admin".equals(role))) {
            throw new BusinessException("角色只能是 user、admin 或 super_admin");
        }
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        // 只有超级管理员才能设置/取消超级管理员
        boolean callerIsSuper = isSuperAdmin(auth);
        if ("super_admin".equals(role) && !callerIsSuper) {
            throw new BusinessException("无权限：只有超级管理员才能设置超级管理员");
        }
        if ("super_admin".equals(user.getRole()) && !callerIsSuper) {
            throw new BusinessException("无权限：只有超级管理员才能修改超级管理员的角色");
        }
        user.setRole(role);
        userMapper.updateById(user);
        return Result.success(null);
    }

    /** 全部菜单（树形，供前端勾选角色菜单） */
    @GetMapping("/menus/all")
    public Result<List<SysMenu>> allMenus(@RequestHeader(value = "Authorization", required = false) String auth) {
        requireAdmin(auth);
        List<SysMenu> menus = sysMenuMapper.selectList(null);
        List<SysMenu> visible = menus.stream()
                .filter(m -> m.getStatus() != null && m.getStatus() == 1)
                .filter(m -> !"B".equals(m.getType()))
                .collect(Collectors.toList());
        Map<Long, SysMenu> byId = new LinkedHashMap<>();
        for (SysMenu m : visible) {
            m.setChildren(new ArrayList<>());
            byId.put(m.getId(), m);
        }
        List<SysMenu> roots = new ArrayList<>();
        for (SysMenu m : visible) {
            Long pid = m.getParentId() == null ? 0L : m.getParentId();
            if (pid == 0L || !byId.containsKey(pid)) {
                roots.add(m);
            } else {
                byId.get(pid).getChildren().add(m);
            }
        }
        roots.sort((a, b) -> Integer.compare(nvl(a.getSort()), nvl(b.getSort())));
        for (SysMenu root : roots) {
            root.getChildren().sort((a, b) -> Integer.compare(nvl(a.getSort()), nvl(b.getSort())));
        }
        return Result.success(roots);
    }

    /** 某角色已配置的菜单 id 列表 */
    @GetMapping("/roles/{role}/menus")
    public Result<List<Long>> roleMenus(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @PathVariable String role) {
        requireAdmin(auth);
        List<SysRoleMenu> links = sysRoleMenuMapper.selectList(
                new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleCode, role));
        List<Long> ids = links.stream().map(SysRoleMenu::getMenuId).distinct().collect(Collectors.toList());
        return Result.success(ids);
    }

    /** 保存某角色的菜单配置（先删后插，幂等）——仅超级管理员可操作 */
    @PutMapping("/roles/{role}/menus")
    public Result<Void> saveRoleMenus(@RequestHeader(value = "Authorization", required = false) String auth,
                                      @PathVariable String role,
                                      @RequestBody List<Long> menuIds) {
        requireSuperAdmin(auth);
        if (!"admin".equals(role) && !"user".equals(role) && !"super_admin".equals(role)) {
            throw new BusinessException("角色只能是 user、admin 或 super_admin");
        }
        // 先删旧配置
        sysRoleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleCode, role));
        // 再插新配置
        List<Long> finalIds = new ArrayList<>();
        if (menuIds != null) {
            finalIds.addAll(menuIds.stream().distinct().collect(Collectors.toList()));
        }
        // 防自我锁死：super_admin 角色必须保留「系统管理」菜单（id=4），否则重新登录后将无法进入角色配置页
        if ("super_admin".equals(role)) {
            boolean hasRoleMenu = false;
            for (Long menuId : finalIds) {
                if (menuId != null && menuId == 4L) {
                    hasRoleMenu = true;
                    break;
                }
            }
            if (!hasRoleMenu) {
                finalIds.add(4L);
            }
        }
        for (Long menuId : finalIds) {
            SysRoleMenu link = new SysRoleMenu();
            link.setRoleCode(role);
            link.setMenuId(menuId);
            sysRoleMenuMapper.insert(link);
        }
        return Result.success(null);
    }

    /** 校验当前请求者必须是管理员（admin 或 super_admin） */
    private void requireAdmin(String auth) {
        String role = parseRole(auth);
        if (!"admin".equals(role) && !"super_admin".equals(role)) {
            throw new BusinessException("无权限：该操作仅管理员可执行");
        }
    }

    /** 校验当前请求者必须是超级管理员 */
    private void requireSuperAdmin(String auth) {
        String role = parseRole(auth);
        if (!"super_admin".equals(role)) {
            throw new BusinessException("无权限：该操作仅超级管理员可执行");
        }
    }

    /** 当前请求者是否为超级管理员 */
    private boolean isSuperAdmin(String auth) {
        return "super_admin".equals(parseRole(auth));
    }

    /** 解析 token 中的角色 */
    private String parseRole(String auth) {
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new BusinessException("未登录");
        }
        try {
            Claims claims = jwtUtil.parse(auth.substring(7));
            return claims.get("role", String.class);
        } catch (Exception e) {
            throw new BusinessException("token 无效或已过期");
        }
    }

    private int nvl(Integer v) {
        return v == null ? 0 : v;
    }
}
