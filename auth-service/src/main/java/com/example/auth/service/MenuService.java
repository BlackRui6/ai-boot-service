package com.example.auth.service;

import com.example.auth.entity.SysMenu;

import java.util.List;

public interface MenuService {

    /** 按角色构建菜单树（仅正常状态、非按钮类型） */
    List<SysMenu> getMenuTree(String role);

    /** 按角色获取权限标识列表（按钮/接口级） */
    List<String> getPermissions(String role);
}
