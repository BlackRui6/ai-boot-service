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
}
