package com.example.recipe.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.recipe.entity.Recipe;

import java.util.List;

public interface RecipeService extends IService<Recipe> {

    /** 列表查询：category / keyword 可选，userId 用于填充收藏状态 */
    List<Recipe> listRecipes(String category, String keyword, Long userId);

    /** 详情：填充收藏状态 */
    Recipe getDetail(Long id, Long userId);

    /** 收藏 */
    void favorite(Long recipeId, Long userId);

    /** 取消收藏 */
    void unfavorite(Long recipeId, Long userId);

    /** 我的收藏 */
    List<Recipe> listFavorites(Long userId);

    /** 删除菜谱（同时清理收藏记录） */
    void deleteRecipe(Long id);
}
