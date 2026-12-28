package com.example.service.impl;

import com.example.common.BusinessException;
import com.example.entity.Bill;
import com.example.mapper.BillMapper;
import com.example.service.BillBookService;
import com.example.service.BillService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 账单 Service 实现
 */
@Service
@RequiredArgsConstructor
public class BillServiceImpl implements BillService {

    private final BillMapper billMapper;
    private final BillBookService billBookService;

    @Override
    public List<Bill> list(Long bookId) {
        billBookService.get(bookId);
        return billMapper.selectByBookIdOrderByDate(bookId);
    }

    @Override
    public List<Bill> listByDateRange(Long bookId, LocalDate start, LocalDate end) {
        billBookService.get(bookId);
        return billMapper.selectByBookIdAndDateRange(bookId, start, end);
    }

    @Override
    public Bill get(Long id) {
        Bill bill = billMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("账单不存在: " + id);
        }
        return bill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Bill create(Bill bill) {
        billBookService.get(bill.getBillBookId());
        if (bill.getAmount() == null || bill.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("金额必须大于 0");
        }
        billMapper.insert(bill);
        return bill;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Bill update(Long id, Bill bill) {
        Bill exist = get(id);
        exist.setBillBookId(bill.getBillBookId());
        exist.setCategoryId(bill.getCategoryId());
        exist.setType(bill.getType());
        exist.setAmount(bill.getAmount());
        exist.setBillDate(bill.getBillDate());
        exist.setNote(bill.getNote());
        billMapper.updateById(exist);
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (billMapper.selectById(id) == null) {
            throw new BusinessException("账单不存在: " + id);
        }
        billMapper.deleteById(id);
    }

    @Override
    public Map<String, Object> statistics(Long bookId) {
        return statistics(bookId, null, null);
    }

    @Override
    public Map<String, Object> statistics(Long bookId, LocalDate start, LocalDate end) {
        billBookService.get(bookId);
        BigDecimal income;
        BigDecimal expense;

        if (start != null && end != null) {
            income = billMapper.sumByBookIdAndTypeAndDateRange(bookId, Bill.Type.INCOME, start, end);
            expense = billMapper.sumByBookIdAndTypeAndDateRange(bookId, Bill.Type.EXPENSE, start, end);
        } else {
            income = billMapper.sumByBookIdAndType(bookId, Bill.Type.INCOME);
            expense = billMapper.sumByBookIdAndType(bookId, Bill.Type.EXPENSE);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("income", income);
        result.put("expense", expense);
        result.put("balance", income.subtract(expense));
        return result;
    }

    @Override
    public Map<String, Object> chartStatistics(Long bookId, LocalDate start, LocalDate end) {
        billBookService.get(bookId);
        Map<String, Object> result = new HashMap<>();
        result.put("byCategory", billMapper.sumByCategory(bookId, null, start, end));
        result.put("byDate", billMapper.sumByDate(bookId, start, end));
        return result;
    }

    @Override
    public List<Bill> query(Long bookId, Integer year, LocalDate start, LocalDate end,
                            Long categoryId, BigDecimal minAmount,
                            BigDecimal maxAmount, String keyword, Bill.Type type) {
        if (bookId != null) {
            billBookService.get(bookId);
        }
        return billMapper.query(bookId, year, start, end, categoryId,
                minAmount, maxAmount, keyword, type);
    }
}
