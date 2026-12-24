package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.BillBook;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 账本 Mapper
 */
@Mapper
public interface BillBookMapper extends BaseMapper<BillBook> {

    /**
     * 查询所有账本（按创建时间倒序）
     */
    List<BillBook>  selectAllOrderByCreateTime();

    /**
     * 查询默认账本
     */
    BillBook selectDefault();

    /**
     * 取消所有默认账本（把 is_default 都置为 false）
     */
    int clearAllDefault();
}
