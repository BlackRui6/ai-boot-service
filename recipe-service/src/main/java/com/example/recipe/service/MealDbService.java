package com.example.recipe.service;

import com.example.common.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 免费开源菜谱接口：TheMealDB（https://www.themealdb.com/api/json/v1/1）
 *   - 免费、无需 API Key
 *   - search.php?s=关键字      按菜名搜索
 *   - filter.php?c=分类        按分类查询
 *   - lookup.php?i=idMeal      按 ID 查详情
 * 返回结果转换为前端菜谱结构（title/category/difficulty/cookTime/description/ingredients/steps/imageUrl/videoUrl）
 */
@Service
public class MealDbService {

    private static final String BASE = "https://www.themealdb.com/api/json/v1/1";
    private static final int TIMEOUT = 10000;

    private final ObjectMapper mapper = new ObjectMapper();

    /** 中文关键词 → TheMealDB 英文关键词映射（TheMealDB 只收录英文菜名，直接传中文搜不到） */
    private static final Map<String, String> ZH_TO_EN = new LinkedHashMap<>();
    static {
        ZH_TO_EN.put("蛋汤", "egg drop soup");
        ZH_TO_EN.put("鸡蛋汤", "egg drop soup");
        ZH_TO_EN.put("番茄蛋汤", "egg drop soup");
        ZH_TO_EN.put("蛋", "egg");
        ZH_TO_EN.put("鸡蛋", "egg");
        ZH_TO_EN.put("面", "noodles");
        ZH_TO_EN.put("面条", "noodles");
        ZH_TO_EN.put("回勺面", "noodles");
        ZH_TO_EN.put("拉面", "ramen");
        ZH_TO_EN.put("鸡肉", "chicken");
        ZH_TO_EN.put("鸡", "chicken");
        ZH_TO_EN.put("牛肉", "beef");
        ZH_TO_EN.put("猪肉", "pork");
        ZH_TO_EN.put("鱼", "fish");
        ZH_TO_EN.put("虾", "shrimp");
        ZH_TO_EN.put("米饭", "rice");
        ZH_TO_EN.put("炒饭", "fried rice");
        ZH_TO_EN.put("汤", "soup");
        ZH_TO_EN.put("蛋糕", "cake");
        ZH_TO_EN.put("甜点", "dessert");
        ZH_TO_EN.put("沙拉", "salad");
        ZH_TO_EN.put("披萨", "pizza");
        ZH_TO_EN.put("意面", "pasta");
        ZH_TO_EN.put("三明治", "sandwich");
    }

    /** 按菜名关键字搜索（支持中文：先映射为英文关键词，再查 TheMealDB） */
    public List<Map<String, Object>> search(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new BusinessException("请输入搜索关键词");
        }
        String kw = keyword.trim();
        String en = ZH_TO_EN.get(kw);
        if (en == null) {
            en = kw;
        }
        String json = get(BASE + "/search.php?s=" + encode(en));
        return parseMeals(json);
    }

    /** 按分类查询（TheMealDB 分类如 Seafood、Dessert、Beef 等） */
    public List<Map<String, Object>> byCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new BusinessException("请输入分类");
        }
        String json = get(BASE + "/filter.php?c=" + encode(category.trim()));
        return parseMeals(json);
    }

    /** 按 TheMealDB ID 查详情 */
    public Map<String, Object> detail(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new BusinessException("菜谱 ID 不能为空");
        }
        String json = get(BASE + "/lookup.php?i=" + encode(id.trim()));
        List<Map<String, Object>> list = parseMeals(json);
        return list.isEmpty() ? null : list.get(0);
    }

    private String get(String urlStr) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(TIMEOUT);
            conn.setReadTimeout(TIMEOUT);
            conn.setRequestProperty("Accept", "application/json");
            int code = conn.getResponseCode();
            if (code != 200) {
                throw new BusinessException("开源菜谱接口请求失败，HTTP " + code);
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            return sb.toString();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("调用开源菜谱接口失败：" + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    private List<Map<String, Object>> parseMeals(String json) {
        List<Map<String, Object>> result = new ArrayList<>();
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode meals = root.get("meals");
            if (meals == null || meals.isNull()) {
                return result;
            }
            for (JsonNode m : meals) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", text(m, "idMeal"));
                item.put("title", text(m, "strMeal"));
                item.put("category", text(m, "strCategory"));
                item.put("difficulty", "中等");
                item.put("cookTime", 30);
                item.put("description", buildDescription(m));
                item.put("ingredients", buildIngredients(m));
                item.put("steps", buildSteps(m));
                item.put("imageUrl", text(m, "strMealThumb"));
                item.put("videoUrl", text(m, "strYoutube"));
                item.put("author", text(m, "strArea"));
                result.add(item);
            }
        } catch (Exception e) {
            throw new BusinessException("解析开源菜谱数据失败：" + e.getMessage());
        }
        return result;
    }

    private String buildDescription(JsonNode m) {
        String area = text(m, "strArea");
        String category = text(m, "strCategory");
        String tags = text(m, "strTags");
        StringBuilder sb = new StringBuilder();
        if (area != null && !area.isEmpty()) sb.append(area).append("风味 ");
        if (category != null && !category.isEmpty()) sb.append(category).append("菜");
        if (tags != null && !tags.isEmpty()) sb.append(" · ").append(tags);
        return sb.toString().trim();
    }

    private String buildIngredients(JsonNode m) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 20; i++) {
            String name = text(m, "strIngredient" + i);
            String measure = text(m, "strMeasure" + i);
            if (name == null || name.trim().isEmpty()) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append(name.trim());
            if (measure != null && !measure.trim().isEmpty()) sb.append(" ").append(measure.trim());
        }
        return sb.toString();
    }

    private String buildSteps(JsonNode m) {
        String instructions = text(m, "strInstructions");
        if (instructions == null || instructions.trim().isEmpty()) return "";
        String[] parts = instructions.trim().split("\\r?\\n+");
        StringBuilder sb = new StringBuilder();
        int idx = 1;
        for (String p : parts) {
            String line = p.trim();
            if (line.isEmpty()) continue;
            if (sb.length() > 0) sb.append("\n");
            sb.append(idx++).append(". ").append(line);
        }
        return sb.toString();
    }

    private String text(JsonNode m, String field) {
        JsonNode n = m.get(field);
        return n == null || n.isNull() ? "" : n.asText("");
    }
}
