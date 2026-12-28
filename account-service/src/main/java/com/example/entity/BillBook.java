package com.example.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 账本
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@TableName("bill_book")
public class BillBook {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 账本名称 */
    private String name;

    /** 账本图标 */
    private String icon;

    /** 描述 */
    private String description;

    /** 是否默认账本 */
    private Boolean isDefault;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
