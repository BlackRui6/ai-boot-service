-- =============================================================
-- 菜谱应用 MySQL 建表脚本
-- 注意：recipe_db 数据库需先手工创建（CREATE DATABASE recipe_db）
-- =============================================================

USE recipe_db;

-- 菜谱表
CREATE TABLE IF NOT EXISTS recipe (
    id          BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    title       VARCHAR(128)   NOT NULL                COMMENT '菜名',
    category    VARCHAR(32)    DEFAULT NULL            COMMENT '分类',
    difficulty  VARCHAR(16)    DEFAULT '简单'          COMMENT '难度',
    cook_time   INT            DEFAULT NULL            COMMENT '耗时（分钟）',
    description VARCHAR(512)   DEFAULT NULL            COMMENT '简介',
    ingredients VARCHAR(1024)  DEFAULT NULL            COMMENT '食材（每行一项）',
    steps       TEXT           DEFAULT NULL            COMMENT '做法步骤（每行一步）',
    image_url   VARCHAR(512)   DEFAULT NULL            COMMENT '封面图 URL',
    video_url   VARCHAR(512)   DEFAULT NULL            COMMENT '教程视频 URL',
    author      VARCHAR(64)    DEFAULT NULL            COMMENT '作者',
    created_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='菜谱表';

-- 收藏表
CREATE TABLE IF NOT EXISTS recipe_favorite (
    id          BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    recipe_id   BIGINT         NOT NULL                COMMENT '菜谱 ID',
    user_id     BIGINT         NOT NULL                COMMENT '用户 ID',
    created_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_recipe_user (recipe_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='菜谱收藏表';
