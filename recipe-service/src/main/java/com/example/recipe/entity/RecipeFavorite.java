package com.example.recipe.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("recipe_favorite")
public class RecipeFavorite {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 菜谱 ID */
    private Long recipeId;

    /** 用户 ID */
    private Long userId;

    private LocalDateTime createdAt;
}
