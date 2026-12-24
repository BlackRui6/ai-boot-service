package com.example.service;

import com.example.entity.Category;

import java.util.List;

/**
 * 分类 Service 接口
 */
public interface CategoryService {

    List<Category> list();

    List<Category> listByType(Category.Type type);

    Category get(Long id);

    Category create(Category category);

    Category update(Long id, Category category);

    void delete(Long id);
}
