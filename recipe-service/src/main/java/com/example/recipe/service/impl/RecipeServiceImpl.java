package com.example.recipe.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.common.BusinessException;
import com.example.recipe.entity.Recipe;
import com.example.recipe.entity.RecipeFavorite;
import com.example.recipe.mapper.RecipeFavoriteMapper;
import com.example.recipe.mapper.RecipeMapper;
import com.example.recipe.service.RecipeService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class RecipeServiceImpl extends ServiceImpl<RecipeMapper, Recipe> implements RecipeService {

    private final RecipeFavoriteMapper favoriteMapper;

    public RecipeServiceImpl(RecipeFavoriteMapper favoriteMapper) {
        this.favoriteMapper = favoriteMapper;
    }

    @Override
    public List<Recipe> listRecipes(String category, String keyword, Long userId) {
        LambdaQueryWrapper<Recipe> qw = new LambdaQueryWrapper<>();
        if (category != null && !category.trim().isEmpty()) {
            qw.eq(Recipe::getCategory, category.trim());
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            qw.and(w -> w.like(Recipe::getTitle, k)
                    .or().like(Recipe::getDescription, k)
                    .or().like(Recipe::getIngredients, k));
        }
        qw.orderByDesc(Recipe::getId);
        List<Recipe> list = list(qw);
        fillFavorite(list, userId);
        return list;
    }

    @Override
    public Recipe getDetail(Long id, Long userId) {
        Recipe recipe = getById(id);
        if (recipe == null) {
            throw new BusinessException("菜谱不存在");
        }
        fillFavorite(Collections.singletonList(recipe), userId);
        return recipe;
    }

    @Override
    public void favorite(Long recipeId, Long userId) {
        if (recipeId == null || userId == null) {
            throw new BusinessException("参数错误");
        }
        if (getById(recipeId) == null) {
            throw new BusinessException("菜谱不存在");
        }
        RecipeFavorite exist = favoriteMapper.selectOne(new LambdaQueryWrapper<RecipeFavorite>()
                .eq(RecipeFavorite::getRecipeId, recipeId)
                .eq(RecipeFavorite::getUserId, userId));
        if (exist != null) {
            return;
        }
        RecipeFavorite fav = new RecipeFavorite();
        fav.setRecipeId(recipeId);
        fav.setUserId(userId);
        favoriteMapper.insert(fav);
    }

    @Override
    public void unfavorite(Long recipeId, Long userId) {
        if (recipeId == null || userId == null) {
            throw new BusinessException("参数错误");
        }
        favoriteMapper.delete(new LambdaQueryWrapper<RecipeFavorite>()
                .eq(RecipeFavorite::getRecipeId, recipeId)
                .eq(RecipeFavorite::getUserId, userId));
    }

    @Override
    public List<Recipe> listFavorites(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<RecipeFavorite> favs = favoriteMapper.selectList(new LambdaQueryWrapper<RecipeFavorite>()
                .eq(RecipeFavorite::getUserId, userId)
                .orderByDesc(RecipeFavorite::getId));
        if (favs.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> ids = new ArrayList<>();
        for (RecipeFavorite f : favs) {
            ids.add(f.getRecipeId());
        }
        List<Recipe> recipes = listByIds(ids);
        // 按收藏时间倒序
        List<Recipe> ordered = new ArrayList<>();
        for (Long id : ids) {
            for (Recipe r : recipes) {
                if (r.getId().equals(id)) {
                    ordered.add(r);
                    break;
                }
            }
        }
        fillFavorite(ordered, userId);
        return ordered;
    }

    @Override
    public void deleteRecipe(Long id) {
        removeById(id);
        favoriteMapper.delete(new LambdaQueryWrapper<RecipeFavorite>()
                .eq(RecipeFavorite::getRecipeId, id));
    }

    /** 批量填充当前用户的收藏状态 */
    private void fillFavorite(List<Recipe> list, Long userId) {
        if (list == null || list.isEmpty()) {
            return;
        }
        if (userId == null) {
            for (Recipe r : list) {
                r.setFavorite(false);
            }
            return;
        }
        List<Long> ids = new ArrayList<>();
        for (Recipe r : list) {
            ids.add(r.getId());
        }
        List<RecipeFavorite> favs = favoriteMapper.selectList(new LambdaQueryWrapper<RecipeFavorite>()
                .eq(RecipeFavorite::getUserId, userId)
                .in(RecipeFavorite::getRecipeId, ids));
        Set<Long> favIds = new HashSet<>();
        for (RecipeFavorite f : favs) {
            favIds.add(f.getRecipeId());
        }
        for (Recipe r : list) {
            r.setFavorite(favIds.contains(r.getId()));
        }
    }
}
