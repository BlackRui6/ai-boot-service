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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 免费开源中文菜谱接口：HowToCook（程序员做饭指南，GitHub 开源 MIT）
 *   https://github.com/Anduin2017/HowToCook
 *   - 纯中文、无需 API Key、可自由使用
 *   - 菜谱为 Markdown 文件，按分类目录组织（dishes/分类/菜名.md 或 dishes/分类/菜名/菜名.md）
 * 实现：
 *   1) 通过 GitHub git trees API 一次性获取全部文件路径并缓存（1 小时）
 *   2) 按关键词过滤路径（文件名/目录名），抓取匹配的 md 内容解析为统一菜谱结构
 */
@Service
public class HowToCookService {

    private static final String TREE_URL =
            "https://api.github.com/repos/Anduin2017/HowToCook/git/trees/master?recursive=1";
    private static final String RAW_BASE =
            "https://raw.githubusercontent.com/Anduin2017/HowToCook/master/";
    private static final int TIMEOUT = 15000;
    /** 每次搜索最多抓取解析的菜谱数（控制响应时间） */
    private static final int MAX_FETCH = 12;
    /** 文件树缓存有效期（毫秒） */
    private static final long TREE_TTL = 3600_000L;

    private static final Map<String, String> CATEGORY_ZH = new LinkedHashMap<>();
    static {
        CATEGORY_ZH.put("aquatic", "水产");
        CATEGORY_ZH.put("breakfast", "早餐");
        CATEGORY_ZH.put("condiment", "调料");
        CATEGORY_ZH.put("dessert", "甜品");
        CATEGORY_ZH.put("drink", "饮品");
        CATEGORY_ZH.put("meat_dish", "荤菜");
        CATEGORY_ZH.put("soup", "汤羹");
        CATEGORY_ZH.put("staple", "主食");
        CATEGORY_ZH.put("vegetable_dish", "素菜");
    }

    private final ObjectMapper mapper = new ObjectMapper();

    /** 文件树缓存 */
    private volatile List<String> cachedPaths = null;
    private final AtomicLong cachedAt = new AtomicLong(0);

    /** 按关键词搜索中文菜谱 */
    public List<Map<String, Object>> search(String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            throw new BusinessException("请输入搜索关键词");
        }
        String kw = keyword.trim();
        List<String> paths = loadPaths();
        // 过滤出菜谱 md 路径（排除 template），文件名或路径包含关键词
        List<String> matched = new ArrayList<>();
        for (String p : paths) {
            if (!p.startsWith("dishes/") || !p.endsWith(".md")) continue;
            if (p.contains("/template/")) continue;
            // 路径中是否包含关键词（如 dishes/soup/小米粥.md → 小米粥）
            if (p.contains(kw)) {
                matched.add(p);
            }
        }
        // 若直接匹配较少，可再尝试按分类中文名匹配（如 搜"汤"命中 dishes/soup）
        if (matched.isEmpty()) {
            String catDir = null;
            for (Map.Entry<String, String> e : CATEGORY_ZH.entrySet()) {
                if (e.getValue().equals(kw) || e.getValue().contains(kw) || kw.contains(e.getValue())) {
                    catDir = e.getKey();
                    break;
                }
            }
            if (catDir != null) {
                for (String p : paths) {
                    if (p.startsWith("dishes/" + catDir + "/") && p.endsWith(".md")) {
                        matched.add(p);
                    }
                }
            }
        }
        return fetchAndParse(matched);
    }

    /** 按分类查询（分类可为中文名 如 汤羹/荤菜/主食，或目录英文名 如 soup） */
    public List<Map<String, Object>> byCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            throw new BusinessException("请输入分类");
        }
        String c = category.trim();
        String dir = null;
        for (Map.Entry<String, String> e : CATEGORY_ZH.entrySet()) {
            if (e.getKey().equals(c) || e.getValue().equals(c)) {
                dir = e.getKey();
                break;
            }
        }
        if (dir == null) {
            throw new BusinessException("不支持的分类：" + c + "，可选：水产、早餐、调料、甜品、饮品、荤菜、汤羹、主食、素菜");
        }
        List<String> paths = loadPaths();
        List<String> matched = new ArrayList<>();
        for (String p : paths) {
            if (p.startsWith("dishes/" + dir + "/") && p.endsWith(".md")) {
                matched.add(p);
            }
        }
        return fetchAndParse(matched);
    }

    /** 按路径或标题查详情（这里用编码后的路径作为 id） */
    public Map<String, Object> detail(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new BusinessException("菜谱 ID 不能为空");
        }
        String path = decodeId(id);
        Map<String, Object> item = fetchOne(path);
        if (item == null) {
            throw new BusinessException("菜谱不存在");
        }
        return item;
    }

    /** 生成菜谱 id（路径做 URL 安全的 Base64 编码，避免前端传中文路径） */
    public String encodeId(String path) {
        return java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(path.getBytes(StandardCharsets.UTF_8));
    }

    private String decodeId(String id) {
        try {
            return new String(java.util.Base64.getUrlDecoder().decode(id), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return id;
        }
    }

    /** 加载文件树（带缓存） */
    private List<String> loadPaths() {
        long now = System.currentTimeMillis();
        List<String> paths = cachedPaths;
        if (paths != null && now - cachedAt.get() < TREE_TTL) {
            return paths;
        }
        synchronized (this) {
            paths = cachedPaths;
            if (paths != null && now - cachedAt.get() < TREE_TTL) {
                return paths;
            }
            String json = get(TREE_URL);
            List<String> list = new ArrayList<>();
            try {
                JsonNode root = mapper.readTree(json);
                JsonNode tree = root.get("tree");
                if (tree != null) {
                    for (JsonNode n : tree) {
                        JsonNode pathNode = n.get("path");
                        if (pathNode != null) {
                            list.add(pathNode.asText());
                        }
                    }
                }
            } catch (Exception e) {
                throw new BusinessException("解析 HowToCook 文件树失败：" + e.getMessage());
            }
            cachedPaths = list;
            cachedAt.set(System.currentTimeMillis());
            return list;
        }
    }

    private List<Map<String, Object>> fetchAndParse(List<String> paths) {
        List<Map<String, Object>> result = new ArrayList<>();
        int limit = Math.min(paths.size(), MAX_FETCH);
        for (int i = 0; i < limit; i++) {
            Map<String, Object> item = fetchOne(paths.get(i));
            if (item != null) {
                result.add(item);
            }
        }
        return result;
    }

    private Map<String, Object> fetchOne(String path) {
        try {
            String md = get(RAW_BASE + encodePath(path));
            if (md == null || md.trim().isEmpty()) {
                return null;
            }
            return parseMd(path, md);
        } catch (Exception e) {
            return null;
        }
    }

    /** 解析 HowToCook 菜谱 Markdown */
    private Map<String, Object> parseMd(String path, String md) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", encodeId(path));
        item.put("title", extractTitle(path, md));
        item.put("category", extractCategory(path));
        item.put("difficulty", extractDifficulty(md));
        item.put("cookTime", 30);
        item.put("description", extractDescription(md));
        item.put("ingredients", extractIngredients(md));
        item.put("steps", extractSteps(md));
        item.put("imageUrl", extractImage(path, md));
        item.put("videoUrl", "");
        item.put("author", "HowToCook 开源菜谱");
        item.put("source", "HowToCook");
        return item;
    }

    private String extractTitle(String path, String md) {
        String[] lines = md.split("\\r?\\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("# ")) {
                String title = t.substring(2).trim();
                // 去掉"的做法"后缀
                title = title.replaceAll("的做法$", "").trim();
                if (!title.isEmpty()) return title;
            }
        }
        // 回退：文件名
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.endsWith(".md") ? name.substring(0, name.length() - 3) : name;
    }

    private String extractCategory(String path) {
        // dishes/<dir>/... → 目录名映射中文
        String[] parts = path.split("/");
        if (parts.length >= 2) {
            String dir = parts[1];
            String zh = CATEGORY_ZH.get(dir);
            if (zh != null) return zh;
            return dir;
        }
        return "其他";
    }

    private String extractDifficulty(String md) {
        int idx = md.indexOf("预估烹饪难度");
        if (idx >= 0) {
            String sub = md.substring(idx, Math.min(idx + 40, md.length()));
            int stars = 0;
            for (int i = 0; i < sub.length(); i++) {
                if (sub.charAt(i) == '★') stars++;
            }
            if (stars <= 1) return "简单";
            if (stars == 2) return "中等";
            return "困难";
        }
        return "中等";
    }

    private String extractDescription(String md) {
        String[] lines = md.split("\\r?\\n");
        StringBuilder sb = new StringBuilder();
        boolean afterTitle = false;
        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("# ")) {
                afterTitle = true;
                continue;
            }
            if (afterTitle) {
                if (t.startsWith("## ")) break;
                if (t.startsWith("预估") || t.startsWith("预估烹饪") || t.startsWith("预估卡路里")) continue;
                if (t.isEmpty()) continue;
                if (sb.length() > 0) sb.append(" ");
                sb.append(t);
                if (sb.length() > 200) break;
            }
        }
        return sb.toString().trim();
    }

    private String extractIngredients(String md) {
        // 优先取 "## 计算" 段落；否则取 "## 必备原料和工具"
        String calc = extractSection(md, "## 计算");
        String source = calc != null && !calc.trim().isEmpty() ? calc : extractSection(md, "## 必备原料和工具");
        if (source == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String line : source.split("\\r?\\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("-") || t.startsWith("*")) {
                String v = t.substring(1).trim();
                if (v.isEmpty()) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append(v);
            }
        }
        return sb.toString();
    }

    private String extractSteps(String md) {
        String op = extractSection(md, "## 操作");
        if (op == null) return "";
        StringBuilder sb = new StringBuilder();
        int idx = 1;
        for (String line : op.split("\\r?\\n")) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            // 匹配 "1. xxx" 或 "1) xxx"
            if (t.matches("^\\d+[.)、].*")) {
                String step = t.replaceFirst("^\\d+[.)、]\\s*", "").trim();
                if (step.isEmpty()) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append(idx++).append(". ").append(step);
            }
        }
        // 如果没匹配到编号，按行输出
        if (sb.length() == 0) {
            for (String line : op.split("\\r?\\n")) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append(idx++).append(". ").append(t);
            }
        }
        return sb.toString();
    }

    /** 提取某个 ## 标题下的内容（到下一个 ## 为止） */
    private String extractSection(String md, String heading) {
        int start = md.indexOf(heading);
        if (start < 0) return null;
        int contentStart = md.indexOf('\n', start);
        if (contentStart < 0) return "";
        int nextHeading = md.indexOf("\n## ", contentStart);
        String section;
        if (nextHeading < 0) {
            section = md.substring(contentStart);
        } else {
            section = md.substring(contentStart, nextHeading);
        }
        return section;
    }

    private String extractImage(String path, String md) {
        // 优先找同目录下的图片：菜谱名.jpg / 成品.jpg / 同名.png
        String dir = path.contains("/") ? path.substring(0, path.lastIndexOf('/')) : "";
        String fileName = path.substring(path.lastIndexOf('/') + 1);
        String baseName = fileName.endsWith(".md") ? fileName.substring(0, fileName.length() - 3) : fileName;
        String[] candidates = {baseName + ".jpg", baseName + ".png", baseName + ".jpeg", "成品.jpg", "成品.png"};
        for (String cand : candidates) {
            String imgPath = dir + "/" + cand;
            // 检查图片是否存在于文件树缓存
            if (cachedPaths != null && cachedPaths.contains(imgPath)) {
                return RAW_BASE + encodePath(imgPath);
            }
        }
        // md 内是否嵌入了图片 ![xx](url)
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("!\\[[^\\]]*\\]\\(([^)]+)\\)").matcher(md);
        if (m.find()) {
            String url = m.group(1).trim();
            if (url.startsWith("http")) return url;
            // 相对路径拼接
            return RAW_BASE + encodePath(dir + "/" + url);
        }
        return "";
    }

    private String encodePath(String path) {
        // 对路径各段做 UTF-8 URL 编码（保留 /）
        String[] segs = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segs.length; i++) {
            if (i > 0) sb.append("/");
            sb.append(encode(segs[i]));
        }
        return sb.toString();
    }

    private String encode(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return s;
        }
    }

    private String get(String urlStr) {
        // 使用系统 curl.exe 抓取（Windows 自带，证书库较新；JDK 1.8.0_40 默认证书库旧，访问 GitHub 会 PKIX 校验失败）
        Process proc = null;
        try {
            ProcessBuilder pb = new ProcessBuilder("curl.exe", "-s", "-L", "-m", "20",
                    "-H", "Accept: */*", "-H", "User-Agent: cloud-app-recipe", urlStr);
            pb.redirectErrorStream(true);
            proc = pb.start();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line).append("\n");
                }
            }
            proc.waitFor();
            String out = sb.toString();
            if (out == null || out.trim().isEmpty()) {
                throw new BusinessException("开源菜谱接口请求失败：无返回内容");
            }
            return out;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("调用开源菜谱接口失败：" + e.getMessage());
        } finally {
            if (proc != null) {
                proc.destroy();
            }
        }
    }
}
