package com.example.service;

import com.example.entity.BillBook;

import java.util.List;

/**
 * 账本 Service 接口
 */
public interface BillBookService {

    List<BillBook> list();

    BillBook get(Long id);

    BillBook create(BillBook book);

    BillBook update(Long id, BillBook book);

    void delete(Long id);

    BillBook getDefault();
}
