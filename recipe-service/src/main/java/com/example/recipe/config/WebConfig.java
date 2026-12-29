package com.example.recipe.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * 上传文件静态资源映射：/recipe/files/** → 本地 ${recipe.upload.dir}
 * 前端经网关 /api/recipe/recipe/files/** 访问
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${recipe.upload.dir:E:/project/uploads/recipe}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = new File(uploadDir).toURI().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/recipe/files/**")
                .addResourceLocations(location);
    }
}
