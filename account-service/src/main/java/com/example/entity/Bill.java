package com.example.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 账单明细
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("bill")
public class Bill {

    public enum Type {
        INCOME,  // 收入
        EXPENSE  // 支出
    }

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属账本 */
    private Long billBookId;

    /** 分类 */
    private Long categoryId;

    /** 图标（可选，覆盖分类默认图标；为空时显示分类图标） */
    private String icon;

    /** 类型 */
    @TableField("type")
    private Type type;

    /** 金额 */
    private BigDecimal amount;

    /** 记账日期 */
    private LocalDate billDate;

    /** 备注 */
    private String note;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
