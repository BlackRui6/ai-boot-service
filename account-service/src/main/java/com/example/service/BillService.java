package com.example.service;

import com.example.entity.Bill;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 账单 Service 接口
 */
public interface BillService {

    List<Bill> list(Long bookId);

    List<Bill> listByDateRange(Long bookId, LocalDate start, LocalDate end);

    Bill get(Long id);

    Bill create(Bill bill);

    Bill update(Long id, Bill bill);

    void delete(Long id);

    Map<String, Object> statistics(Long bookId);

    Map<String, Object> statistics(Long bookId, LocalDate start, LocalDate end);

    /** 图表统计：按分类、按日期汇总 */
    Map<String, Object> chartStatistics(Long bookId, LocalDate start, LocalDate end);

    /** 账单综合查询（年度/日期/分类/金额/内容/类型，均可选） */
    List<Bill> query(Long bookId, Integer year, LocalDate start, LocalDate end,
                     Long categoryId, java.math.BigDecimal minAmount,
                     java.math.BigDecimal maxAmount, String keyword, Bill.Type type);
}
