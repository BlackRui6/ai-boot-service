package com.example.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.entity.Bill;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 账单 Mapper
 */
@Mapper
public interface BillMapper extends BaseMapper<Bill> {

    /**
     * 查询账本下所有账单（按日期倒序）
     */
    List<Bill> selectByBookIdOrderByDate(@Param("bookId") Long bookId);

    /**
     * 查询账本下指定日期区间的账单
     */
    List<Bill> selectByBookIdAndDateRange(@Param("bookId") Long bookId,
                                          @Param("start") LocalDate start,
                                          @Param("end") LocalDate end);

    /**
     * 统计账本总收入/总支出（全部时间）
     */
    BigDecimal sumByBookIdAndType(@Param("bookId") Long bookId,
                                  @Param("type") Bill.Type type);

    /**
     * 统计账本指定日期区间的总收入/总支出
     */
    BigDecimal sumByBookIdAndTypeAndDateRange(@Param("bookId") Long bookId,
                                               @Param("type") Bill.Type type,
                                               @Param("start") LocalDate start,
                                               @Param("end") LocalDate end);

    /**
     * 按分类汇总金额（可选日期区间、可选类型）
     */
    List<java.util.Map<String, Object>> sumByCategory(@Param("bookId") Long bookId,
                                                      @Param("type") Bill.Type type,
                                                      @Param("start") LocalDate start,
                                                      @Param("end") LocalDate end);

    /**
     * 按日期+类型汇总金额（可选日期区间）
     */
    List<java.util.Map<String, Object>> sumByDate(@Param("bookId") Long bookId,
                                                  @Param("start") LocalDate start,
                                                  @Param("end") LocalDate end);
}
