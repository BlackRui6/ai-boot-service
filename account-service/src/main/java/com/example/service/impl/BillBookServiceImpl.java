package com.example.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.BusinessException;
import com.example.entity.BillBook;
import com.example.mapper.BillBookMapper;
import com.example.service.BillBookService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 账本 Service 实现
 */
@Service
@RequiredArgsConstructor
public class BillBookServiceImpl implements BillBookService {

    private final BillBookMapper billBookMapper;

    @Override
    public List<BillBook> list() {
        return billBookMapper.selectAllOrderByCreateTime();
    }

    @Override
    public BillBook get(Long id) {
        BillBook book = billBookMapper.selectById(id);
        if (book == null) {
            throw new BusinessException("账本不存在: " + id);
        }
        return book;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BillBook create(BillBook book) {
        // 如果设为默认，先把其他账本都取消默认
        if (Boolean.TRUE.equals(book.getIsDefault())) {
            billBookMapper.clearAllDefault();
        }
        if (book.getIsDefault() == null) {
            book.setIsDefault(false);
        }
        billBookMapper.insert(book);
        return book;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BillBook update(Long id, BillBook book) {
        BillBook exist = get(id);
        exist.setName(book.getName());
        exist.setDescription(book.getDescription());

        // 如果要设为默认
        if (Boolean.TRUE.equals(book.getIsDefault())
                && !Boolean.TRUE.equals(exist.getIsDefault())) {
            billBookMapper.clearAllDefault();
        }
        exist.setIsDefault(book.getIsDefault() != null ? book.getIsDefault() : false);
        billBookMapper.updateById(exist);
        return exist;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (billBookMapper.selectById(id) == null) {
            throw new BusinessException("账本不存在: " + id);
        }
        billBookMapper.deleteById(id);
    }

    @Override
    public BillBook getDefault() {
        BillBook b = billBookMapper.selectDefault();
        if (b == null) {
            // 没有默认账本就返回第一个
            List<BillBook> all = billBookMapper.selectList(
                    new LambdaQueryWrapper<BillBook>().last("LIMIT 1"));
            if (!all.isEmpty()) {
                return all.get(0);
            }
        }
        return b;
    }
}
