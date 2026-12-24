package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.Category;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * 分类 Mapper
 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {

    /**
     * 查询所有分类（按类型、创建时间排序）
     */
    List<Category> selectAllOrderByTypeAndTime();

    /**
     * 按类型查询
     */
    List<Category> selectByType(Category.Type type);

    /**
     * 判断分类名+类型是否已存在
     */
    boolean existsByNameAndType(String name, Category.Type type);
}
