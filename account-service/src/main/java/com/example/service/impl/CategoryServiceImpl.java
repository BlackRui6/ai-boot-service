package com.example.service.impl;

import com.example.common.BusinessException;
import com.example.entity.Category;
import com.example.mapper.CategoryMapper;
import com.example.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 分类 Service 实现
 */
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;

    @Override
    public List<Category> list() {
        return categoryMapper.selectAllOrderByTypeAndTime();
    }

    @Override
    public List<Category> listByType(Category.Type type) {
        return categoryMapper.selectByType(type);
    }

    @Override
    public Category get(Long id) {
        Category c = categoryMapper.selectById(id);
        if (c == null) {
            throw new BusinessException("分类不存在: " + id);
        }
        return c;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Category create(Category category) {
        if (categoryMapper.existsByNameAndType(category.getName(), category.getType())) {
            throw new BusinessException("分类已存在: " + category.getName());
        }
        categoryMapper.insert(category);
        return category;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Category update(Long id, Category category) {
        Category exist = get(id);
        exist.setName(category.getName());
        exist.setIcon(category.getIcon());
        exist.setType(category.getType());
        categoryMapper.updateById(exist);
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (categoryMapper.selectById(id) == null) {
            throw new BusinessException("分类不存在: " + id);
        }
        categoryMapper.deleteById(id);
    }
}
