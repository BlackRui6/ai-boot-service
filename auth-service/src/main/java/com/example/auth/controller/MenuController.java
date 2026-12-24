package com.example.auth.controller;

import com.example.auth.entity.SysMenu;
import com.example.auth.entity.SysRoleMenu;
import com.example.auth.mapper.SysMenuMapper;
import com.example.auth.mapper.SysRoleMenuMapper;
import com.example.auth.util.JwtUtil;
import com.example.common.BusinessException;
import com.example.common.Result;
import io.jsonwebtoken.Claims;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜单表管理（sys_menu 的界面化 CRUD）——仅超级管理员可用
 *   GET    /auth/menu/list      全部菜单（平铺列表）
 *   POST   /auth/menu           新增菜单
 *   PUT    /auth/menu/{id}      编辑菜单
 *   DELETE /auth/menu/{id}      删除菜单（同时清理 sys_role_menu 关联）
 */
@RestController
@RequestMapping("/auth")
public class MenuController {

    private final SysMenuMapper sysMenuMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final JwtUtil jwtUtil;

    public MenuController(SysMenuMapper sysMenuMapper, SysRoleMenuMapper sysRoleMenuMapper, JwtUtil jwtUtil) {
        this.sysMenuMapper = sysMenuMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
        this.jwtUtil = jwtUtil;
    }

    /** 全部菜单（平铺列表，供菜单管理页） */
    @GetMapping("/menu/list")
    public Result<List<SysMenu>> list(@RequestHeader(value = "Authorization", required = false) String auth) {
        requireSuperAdmin(auth);
        return Result.success(sysMenuMapper.selectList(null));
    }

    /** 新增菜单 */
    @PostMapping("/menu")
    public Result<SysMenu> add(@RequestHeader(value = "Authorization", required = false) String auth,
                               @RequestBody SysMenu body) {
        requireSuperAdmin(auth);
        validate(body);
        body.setId(null);
        sysMenuMapper.insert(body);
        return Result.success(body);
    }

    /** 编辑菜单 */
    @PutMapping("/menu/{id}")
    public Result<SysMenu> update(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @PathVariable Long id,
                                  @RequestBody SysMenu body) {
        requireSuperAdmin(auth);
        SysMenu exist = sysMenuMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException("菜单不存在");
        }
        validate(body);
        body.setId(id);
        sysMenuMapper.updateById(body);
        return Result.success(sysMenuMapper.selectById(id));
    }

    /** 删除菜单（同时清理角色-菜单关联） */
    @DeleteMapping("/menu/{id}")
    public Result<Void> delete(@RequestHeader(value = "Authorization", required = false) String auth,
                               @PathVariable Long id) {
        requireSuperAdmin(auth);
        SysMenu exist = sysMenuMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException("菜单不存在");
        }
        // 特殊菜单不允许删除（防止误删系统管理入口）
        if (exist.getSpecial() != null && exist.getSpecial() == 1) {
            throw new BusinessException("特殊菜单不允许删除");
        }
        sysMenuMapper.deleteById(id);
        sysRoleMenuMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysRoleMenu>()
                .eq(SysRoleMenu::getMenuId, id));
        return Result.success(null);
    }

    private void validate(SysMenu body) {
        if (body.getName() == null || body.getName().trim().isEmpty()) {
            throw new BusinessException("菜单名称必填");
        }
        if (body.getType() == null || (!"D".equals(body.getType()) && !"M".equals(body.getType()) && !"B".equals(body.getType()))) {
            throw new BusinessException("类型只能是 D目录 / M菜单 / B按钮");
        }
        if ("M".equals(body.getType()) && (body.getPath() == null || body.getPath().trim().isEmpty())) {
            throw new BusinessException("菜单(M)必须填写路由路径");
        }
        if ("M".equals(body.getType()) && (body.getComponent() == null || body.getComponent().trim().isEmpty())) {
            throw new BusinessException("菜单(M)必须填写前端组件名");
        }
        if (body.getParentId() == null) {
            body.setParentId(0L);
        }
        if (body.getSort() == null) {
            body.setSort(0);
        }
        if (body.getStatus() == null) {
            body.setStatus(1);
        }
        if (body.getSpecial() == null) {
            body.setSpecial(0);
        }
    }

    private void requireSuperAdmin(String auth) {
        if (auth == null || !auth.startsWith("Bearer ")) {
            throw new BusinessException("未登录");
        }
        try {
            Claims claims = jwtUtil.parse(auth.substring(7));
            String role = claims.get("role", String.class);
            if (!"super_admin".equals(role)) {
                throw new BusinessException("无权限：该操作仅超级管理员可执行");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("token 无效或已过期");
        }
    }
}
