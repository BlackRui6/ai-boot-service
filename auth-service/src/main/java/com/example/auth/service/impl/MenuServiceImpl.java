package com.example.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.auth.entity.SysMenu;
import com.example.auth.entity.SysRoleMenu;
import com.example.auth.mapper.SysMenuMapper;
import com.example.auth.mapper.SysRoleMenuMapper;
import com.example.auth.service.MenuService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MenuServiceImpl implements MenuService {

    private final SysMenuMapper sysMenuMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;

    public MenuServiceImpl(SysMenuMapper sysMenuMapper, SysRoleMenuMapper sysRoleMenuMapper) {
        this.sysMenuMapper = sysMenuMapper;
        this.sysRoleMenuMapper = sysRoleMenuMapper;
    }

    @Override
    public List<SysMenu> getMenuTree(String role) {
        List<SysMenu> menus = getRoleMenus(role);
        // 只保留目录(D)和菜单(M)，按钮(B)不进侧边栏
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
        return roots;
    }

    @Override
    public List<String> getPermissions(String role) {
        return getRoleMenus(role).stream()
                .filter(m -> m.getStatus() != null && m.getStatus() == 1)
                .map(SysMenu::getPerm)
                .filter(p -> p != null && !p.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    private List<SysMenu> getRoleMenus(String role) {
        if (role == null || role.isEmpty()) {
            return Collections.emptyList();
        }
        List<SysRoleMenu> links = sysRoleMenuMapper.selectList(
                new LambdaQueryWrapper<SysRoleMenu>().eq(SysRoleMenu::getRoleCode, role));
        if (links.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> menuIds = links.stream().map(SysRoleMenu::getMenuId).distinct().collect(Collectors.toList());
        return sysMenuMapper.selectList(
                new LambdaQueryWrapper<SysMenu>().in(SysMenu::getId, menuIds));
    }

    private int nvl(Integer v) {
        return v == null ? 0 : v;
    }
}
