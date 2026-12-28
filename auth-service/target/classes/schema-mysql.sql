-- =============================================================
-- 认证模块数据库：auth_db（一次性执行：建库 + 表 + 初始化数据）
-- =============================================================

CREATE DATABASE IF NOT EXISTS auth_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE auth_db;

-- -------------------------------------------------------------
-- 用户表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username      VARCHAR(64)  NOT NULL                COMMENT '登录账号',
    password      VARCHAR(128) NOT NULL                COMMENT '密码(BCrypt加密)',
    nickname      VARCHAR(64)  DEFAULT NULL            COMMENT '昵称',
    -- 预留：适配小程序/App多端登录
    openid        VARCHAR(64)  DEFAULT NULL            COMMENT '微信openid(预留)',
    phone         VARCHAR(20)  DEFAULT NULL            COMMENT '手机号(预留)',
    role          VARCHAR(16)  NOT NULL DEFAULT 'user' COMMENT '角色 admin/user',
    status        TINYINT(1)   NOT NULL DEFAULT 1       COMMENT '状态 1正常 0禁用',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- -------------------------------------------------------------
-- 菜单表：菜单由后端配置驱动，新增模块只改数据不改代码
--   type: D 目录 / M 菜单 / B 按钮
--   component: 前端路由组件名，前端用映射表解析为异步 import
--   perm: 按钮/接口级权限标识（P2 网关鉴权用）
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_menu (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    parent_id   BIGINT       NOT NULL DEFAULT 0        COMMENT '父菜单ID，0为顶级',
    name        VARCHAR(64)  NOT NULL                 COMMENT '菜单名称',
    path        VARCHAR(128) DEFAULT NULL             COMMENT '路由路径',
    component   VARCHAR(64)  DEFAULT NULL             COMMENT '前端组件名',
    icon        VARCHAR(64)  DEFAULT NULL             COMMENT '图标名',
    sort        INT          NOT NULL DEFAULT 0        COMMENT '排序',
    type        CHAR(1)      NOT NULL DEFAULT 'M'      COMMENT '类型 D目录/M菜单/B按钮',
    perm        VARCHAR(128) DEFAULT NULL             COMMENT '权限标识',
    status      TINYINT(1)   NOT NULL DEFAULT 1        COMMENT '状态 1正常 0停用',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    KEY idx_parent (parent_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='菜单表';

-- -------------------------------------------------------------
-- 角色-菜单关联表：user.role → 可见菜单
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS sys_role_menu (
    role_code   VARCHAR(16)  NOT NULL COMMENT '角色编码',
    menu_id     BIGINT       NOT NULL COMMENT '菜单ID',
    PRIMARY KEY (role_code, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色菜单关联表';

-- -------------------------------------------------------------
-- 初始化菜单（幂等：固定 id + INSERT IGNORE，重复执行不报错）
-- -------------------------------------------------------------
INSERT IGNORE INTO sys_menu (id, parent_id, name, path, component, icon, sort, type, perm, status) VALUES
-- 记账模块（目录）
(1,  0, '记账模块', NULL,         NULL,        'Money',   1, 'D', NULL, 1),
(11, 1, '账单明细', '/',          'Dashboard', NULL,      1, 'M', NULL, 1),
(12, 1, '收支分类', '/categories', 'Categories', NULL,      2, 'M', 'account:category:manage', 1),
(13, 1, '账本管理', '/books',      'Books',     NULL,      3, 'M', 'account:book:manage', 1),
(14, 1, '账单查询', '/bill-query', 'BillQuery', NULL,      4, 'M', 'account:bill:query', 1),
-- 天气模块（目录）
(2,  0, '天气模块', NULL,         NULL,        'Sunny',   2, 'D', NULL, 1),
(21, 2, '天气查询', '/weather',    'Weather',   NULL,      1, 'M', NULL, 1),
-- 图书模块（目录）
(3,  0, '图书模块', NULL,         NULL,        'Reading', 3, 'D', NULL, 1),
(31, 3, '图书浏览', '/browse',     'BooksBrowse', NULL,    1, 'M', NULL, 1);

-- 普通用户：记账模块 + 天气模块 + 图书模块（不含管理员专属菜单）
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) VALUES
('user', 1), ('user', 11), ('user', 14), ('user', 2), ('user', 21), ('user', 3), ('user', 31);

-- 管理员：全部菜单
INSERT IGNORE INTO sys_role_menu (role_code, menu_id) VALUES
('admin', 1), ('admin', 11), ('admin', 12), ('admin', 13), ('admin', 14),
('admin', 2), ('admin', 21), ('admin', 3), ('admin', 31);

-- 系统管理菜单（角色管理，仅管理员可见）
INSERT IGNORE INTO sys_menu (id, parent_id, name, path, component, icon, sort, type, perm, status) VALUES
(4, 0, '系统管理', '/roles', 'Roles', 'User', 4, 'M', 'auth:role:manage', 1);

INSERT IGNORE INTO sys_role_menu (role_code, menu_id) VALUES
('admin', 4);
