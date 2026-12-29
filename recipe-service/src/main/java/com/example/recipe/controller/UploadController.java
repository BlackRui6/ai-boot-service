package com.example.recipe.controller;

import com.example.common.BusinessException;
import com.example.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 本地文件上传（封面图 / 教程视频）
 *   POST /recipe/upload/image
 *   POST /recipe/upload/video
 * 文件保存到 ${recipe.upload.dir}，返回可访问的相对 URL（/recipe/files/xxx）
 */
@RestController
@RequestMapping("/recipe/upload")
public class UploadController {

    /** 本地保存目录，默认 E:/project/uploads/recipe */
    @Value("${recipe.upload.dir:E:/project/uploads/recipe}")
    private String uploadDir;

    private static final long IMAGE_MAX = 10 * 1024 * 1024L;   // 10MB
    private static final long VIDEO_MAX = 200 * 1024 * 1024L;  // 200MB

    private static final String[] IMAGE_EXTS = {".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp"};
    private static final String[] VIDEO_EXTS = {".mp4", ".webm", ".ogg", ".mov", ".m4v", ".avi", ".mkv"};

    @PostMapping("/image")
    public Result<Map<String, String>> uploadImage(@RequestParam("file") MultipartFile file) {
        return Result.success(save(file, "image", IMAGE_MAX, IMAGE_EXTS));
    }

    @PostMapping("/video")
    public Result<Map<String, String>> uploadVideo(@RequestParam("file") MultipartFile file) {
        return Result.success(save(file, "video", VIDEO_MAX, VIDEO_EXTS));
    }

    private Map<String, String> save(MultipartFile file, String type, long maxSize, String[] exts) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("文件不能为空");
        }
        if (file.getSize() > maxSize) {
            throw new BusinessException(type.equals("image") ? "图片大小不能超过 10MB" : "视频大小不能超过 200MB");
        }
        String original = file.getOriginalFilename();
        String ext = "";
        if (original != null) {
            int idx = original.lastIndexOf('.');
            if (idx >= 0) {
                ext = original.substring(idx).toLowerCase();
            }
        }
        boolean ok = false;
        for (String e : exts) {
            if (e.equals(ext)) {
                ok = true;
                break;
            }
        }
        if (!ok) {
            throw new BusinessException(type.equals("image")
                    ? "仅支持 jpg/jpeg/png/gif/webp/bmp 图片"
                    : "仅支持 mp4/webm/ogg/mov/m4v/avi/mkv 视频");
        }
        File dir = new File(uploadDir, type);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new BusinessException("创建上传目录失败");
        }
        String filename = UUID.randomUUID().toString().replace("-", "") + ext;
        File dest = new File(dir, filename);
        try {
            file.transferTo(dest);
        } catch (IOException e) {
            throw new BusinessException("文件保存失败：" + e.getMessage());
        }
        Map<String, String> data = new HashMap<>();
        // 前端通过网关 /api/recipe/recipe/files/** 访问，需由 RecipeController 的静态资源映射处理
        data.put("url", "/api/recipe/recipe/files/" + type + "/" + filename);
        data.put("name", filename);
        data.put("size", String.valueOf(file.getSize()));
        return data;
    }
}
