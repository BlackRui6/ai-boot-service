package com.example.recipe.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.recipe.entity.RecipeFavorite;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RecipeFavoriteMapper extends BaseMapper<RecipeFavorite> {
}
