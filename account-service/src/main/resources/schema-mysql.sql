-- =============================================================
-- 记账应用 MySQL 建表脚本
-- ⚠️ account_db 这个库必须先手工建（只需要执行一次）：
--    CREATE DATABASE IF NOT EXISTS account_db
--      DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
-- =============================================================

USE account_db;

-- 1. 账本表
CREATE TABLE IF NOT EXISTS bill_book (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(64)  NOT NULL                COMMENT '账本名称',
    description VARCHAR(255) DEFAULT NULL             COMMENT '描述',
    is_default  TINYINT(1)   NOT NULL DEFAULT 0       COMMENT '是否默认账本 0否 1是',
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账本表';

-- 2. 收支分类表
CREATE TABLE IF NOT EXISTS category (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    name       VARCHAR(64) NOT NULL                COMMENT '分类名称',
    type       VARCHAR(16) NOT NULL                COMMENT '类型 INCOME/EXPENSE',
    icon       VARCHAR(32) DEFAULT NULL             COMMENT '图标 emoji',
    created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='收支分类表';

-- 3. 账单明细表
CREATE TABLE IF NOT EXISTS bill (
    id            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    bill_book_id  BIGINT        NOT NULL                 COMMENT '所属账本',
    category_id   BIGINT        DEFAULT NULL             COMMENT '分类',
    type          VARCHAR(16)   NOT NULL                 COMMENT '类型 INCOME/EXPENSE',
    amount        DECIMAL(12,2) NOT NULL                 COMMENT '金额',
    bill_date     DATE          NOT NULL                 COMMENT '记账日期',
    note          VARCHAR(255)  DEFAULT NULL             COMMENT '备注',
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    INDEX idx_bill_book_id (bill_book_id),
    INDEX idx_bill_date (bill_date),
    INDEX idx_bill_type (type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='账单明细表';
