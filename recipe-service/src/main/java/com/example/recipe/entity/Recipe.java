package com.example.recipe.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("recipe")
public class Recipe {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 菜名 */
    private String title;

    /** 分类（家常菜/川菜/汤羹/甜品/早餐等） */
    private String category;

    /** 难度（简单/中等/困难） */
    private String difficulty;

    /** 耗时（分钟） */
    private Integer cookTime;

    /** 简介 */
    private String description;

    /** 食材（每行一项） */
    private String ingredients;

    /** 做法步骤（每行一步） */
    private String steps;

    /** 封面图 URL */
    private String imageUrl;

    /** 教程视频 URL */
    private String videoUrl;

    /** 作者 */
    private String author;

    /** 是否已收藏（非表字段，查询时填充） */
    @TableField(exist = false)
    private Boolean favorite;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
