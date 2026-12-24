package com.example.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.entity.Bill;
import com.example.entity.BillBook;
import com.example.entity.Category;
import com.example.mapper.BillBookMapper;
import com.example.mapper.BillMapper;
import com.example.mapper.CategoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 启动时初始化一些示例数据，方便直接体验
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final BillBookMapper billBookMapper;
    private final CategoryMapper categoryMapper;
    private final BillMapper billMapper;

    @Override
    public void run(String... args) {
        // 检查是否已有数据
        Long count = billBookMapper.selectCount(null);
        if (count != null && count > 0) {
            log.info("数据库已有数据，跳过初始化");
            return;
        }

        log.info("开始初始化示例数据...");

        // 1. 账本
        BillBook mainBook = new BillBook();
        mainBook.setName("日常账本");
        mainBook.setDescription("日常收入支出记录");
        mainBook.setIsDefault(true);
        billBookMapper.insert(mainBook);

        BillBook workBook = new BillBook();
        workBook.setName("工作账本");
        workBook.setDescription("工作相关收支");
        billBookMapper.insert(workBook);

        // 2. 分类 - 支出
        Category food = createCategory("餐饮", Category.Type.EXPENSE, "🍜");
        Category transport = createCategory("交通", Category.Type.EXPENSE, "🚗");
        Category shopping = createCategory("购物", Category.Type.EXPENSE, "🛒");
        Category entertainment = createCategory("娱乐", Category.Type.EXPENSE, "🎮");
        Category rent = createCategory("房租", Category.Type.EXPENSE, "🏠");
        Category otherExpense = createCategory("其他支出", Category.Type.EXPENSE, "💸");

        // 3. 分类 - 收入
        Category salary = createCategory("工资", Category.Type.INCOME, "💰");
        Category bonus = createCategory("奖金", Category.Type.INCOME, "🎁");
        Category invest = createCategory("理财收益", Category.Type.INCOME, "📈");
        Category otherIncome = createCategory("其他收入", Category.Type.INCOME, "💵");

        // 4. 示例账单
        int year = LocalDate.now().getYear();
        int month = LocalDate.now().getMonthValue();

        createBill(mainBook.getId(), salary.getId(), Bill.Type.INCOME, new BigDecimal("12000"),
                LocalDate.of(year, month, 5), "月工资");
        createBill(mainBook.getId(), rent.getId(), Bill.Type.EXPENSE, new BigDecimal("3000"),
                LocalDate.of(year, month, 3), "房租");
        createBill(mainBook.getId(), food.getId(), Bill.Type.EXPENSE, new BigDecimal("258.50"),
                LocalDate.of(year, month, 7), "周末聚餐");
        createBill(mainBook.getId(), transport.getId(), Bill.Type.EXPENSE, new BigDecimal("120"),
                LocalDate.of(year, month, 8), "油费");
        createBill(mainBook.getId(), shopping.getId(), Bill.Type.EXPENSE, new BigDecimal("699"),
                LocalDate.of(year, month, 10), "买衣服");
        createBill(mainBook.getId(), entertainment.getId(), Bill.Type.EXPENSE, new BigDecimal("88"),
                LocalDate.of(year, month, 12), "电影票");
        createBill(mainBook.getId(), invest.getId(), Bill.Type.INCOME, new BigDecimal("156.80"),
                LocalDate.of(year, month, 15), "基金分红");

        log.info("示例数据初始化完成");
    }

    private Category createCategory(String name, Category.Type type, String icon) {
        Category c = new Category();
        c.setName(name);
        c.setType(type);
        c.setIcon(icon);
        categoryMapper.insert(c);
        return c;
    }

    private void createBill(Long bookId, Long categoryId, Bill.Type type,
                            BigDecimal amount, LocalDate date, String note) {
        Bill b = new Bill();
        b.setBillBookId(bookId);
        b.setCategoryId(categoryId);
        b.setType(type);
        b.setAmount(amount);
        b.setBillDate(date);
        b.setNote(note);
        billMapper.insert(b);
    }
}
