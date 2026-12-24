package com.example.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@TableName("sys_menu")
public class SysMenu {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long parentId;

    private String name;

    private String path;

    private String component;

    private String icon;

    private Integer sort;

    /** 类型：D 目录 / M 菜单 / B 按钮 */
    private String type;

    /** 权限标识（P2 网关接口鉴权用） */
    private String perm;

    /** 是否特殊菜单：1 仅超级管理员可配置（如系统管理/角色配置入口） */
    private Integer special;

    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 子菜单（构建菜单树用，不入库） */
    @TableField(exist = false)
    private List<SysMenu> children = new ArrayList<>();
}
