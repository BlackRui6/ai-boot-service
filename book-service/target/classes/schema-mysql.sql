-- =============================================================
-- 图书应用 MySQL 建表脚本
-- ⚠️ book_db 这个库必须先手工建（只需要执行一次）：
--    CREATE DATABASE IF NOT EXISTS book_db
--      DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
-- =============================================================

USE book_db;

-- 图书表
CREATE TABLE IF NOT EXISTS book (
    id          BIGINT         NOT NULL AUTO_INCREMENT COMMENT '主键',
    title       VARCHAR(128)   NOT NULL                COMMENT '书名',
    author      VARCHAR(64)    DEFAULT NULL            COMMENT '作者',
    category    VARCHAR(32)    DEFAULT NULL            COMMENT '分类',
    price       DECIMAL(10,2)  DEFAULT NULL            COMMENT '价格',
    description VARCHAR(512)   DEFAULT NULL            COMMENT '简介',
    created_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='图书表';
