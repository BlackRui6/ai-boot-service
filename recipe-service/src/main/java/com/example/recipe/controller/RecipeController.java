package com.example.recipe.controller;

import com.example.common.BusinessException;
import com.example.common.Result;
import com.example.recipe.entity.Recipe;
import com.example.recipe.service.HowToCookService;
import com.example.recipe.service.MealDbService;
import com.example.recipe.service.RecipeService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 菜谱接口
 *   列表查询     GET    /recipe/list?category=&keyword=
 *   详情         GET    /recipe/{id}
 *   新增         POST   /recipe               （管理员）
 *   编辑         PUT    /recipe/{id}         （管理员）
 *   删除         DELETE /recipe/{id}         （管理员）
 *   收藏         POST   /recipe/{id}/favorite
 *   取消收藏     DELETE /recipe/{id}/favorite
 *   我的收藏     GET    /recipe/favorites
 */
@RestController
@RequestMapping("/recipe")
public class RecipeController {

    private final RecipeService recipeService;
    private final MealDbService mealDbService;
    private final HowToCookService howToCookService;

    public RecipeController(RecipeService recipeService, MealDbService mealDbService,
                            HowToCookService howToCookService) {
        this.recipeService = recipeService;
        this.mealDbService = mealDbService;
        this.howToCookService = howToCookService;
    }

    /**
     * 中文开源菜谱查询（HowToCook 程序员做饭指南，纯中文无需密钥）：
     *   GET /recipe/open/cn/search?keyword=蛋汤
     *   GET /recipe/open/cn/search?category=汤羹
     */
    @GetMapping("/open/cn/search")
    public Result<java.util.List<java.util.Map<String, Object>>> openCnSearch(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        if (category != null && !category.trim().isEmpty()) {
            return Result.success(howToCookService.byCategory(category));
        }
        return Result.success(howToCookService.search(keyword));
    }

    /** 中文开源菜谱详情：GET /recipe/open/cn/{id} */
    @GetMapping("/open/cn/{id}")
    public Result<java.util.Map<String, Object>> openCnDetail(@PathVariable String id) {
        return Result.success(howToCookService.detail(id));
    }

    /** 开源菜谱接口查询：GET /recipe/open/search?keyword=chicken 或 ?category=Seafood（TheMealDB 英文） */
    @GetMapping("/open/search")
    public Result<java.util.List<java.util.Map<String, Object>>> openSearch(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category) {
        if (category != null && !category.trim().isEmpty()) {
            return Result.success(mealDbService.byCategory(category));
        }
        return Result.success(mealDbService.search(keyword));
    }

    /** 开源菜谱接口详情：GET /recipe/open/{id} */
    @GetMapping("/open/{id}")
    public Result<java.util.Map<String, Object>> openDetail(@PathVariable String id) {
        return Result.success(mealDbService.detail(id));
    }

    @GetMapping("/list")
    public Result<List<Recipe>> list(@RequestParam(required = false) String category,
                                     @RequestParam(required = false) String keyword,
                                     @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return Result.success(recipeService.listRecipes(category, keyword, parseUserId(userId)));
    }

    @GetMapping("/favorites")
    public Result<List<Recipe>> favorites(@RequestHeader(value = "X-User-Id", required = false) String userId) {
        return Result.success(recipeService.listFavorites(parseUserId(userId)));
    }

    @GetMapping("/{id}")
    public Result<Recipe> get(@PathVariable Long id,
                              @RequestHeader(value = "X-User-Id", required = false) String userId) {
        return Result.success(recipeService.getDetail(id, parseUserId(userId)));
    }

    @PostMapping
    public Result<Recipe> create(@RequestBody Recipe recipe) {
        if (recipe.getTitle() == null || recipe.getTitle().trim().isEmpty()) {
            throw new BusinessException("菜名不能为空");
        }
        recipe.setId(null);
        recipe.setTitle(recipe.getTitle().trim());
        recipeService.save(recipe);
        return Result.success(recipe);
    }

    @PutMapping("/{id}")
    public Result<Recipe> update(@PathVariable Long id, @RequestBody Recipe recipe) {
        if (recipeService.getById(id) == null) {
            throw new BusinessException("菜谱不存在");
        }
        recipe.setId(id);
        recipeService.updateById(recipe);
        return Result.success(recipe);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        recipeService.deleteRecipe(id);
        return Result.success();
    }

    @PostMapping("/{id}/favorite")
    public Result<Void> favorite(@PathVariable Long id,
                                 @RequestHeader(value = "X-User-Id", required = false) String userId) {
        recipeService.favorite(id, parseUserId(userId));
        return Result.success();
    }

    @DeleteMapping("/{id}/favorite")
    public Result<Void> unfavorite(@PathVariable Long id,
                                   @RequestHeader(value = "X-User-Id", required = false) String userId) {
        recipeService.unfavorite(id, parseUserId(userId));
        return Result.success();
    }

    private Long parseUserId(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(userId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
