package com.example.book.controller;

import com.example.book.entity.Book;
import com.example.book.service.BookService;
import com.example.common.BusinessException;
import com.example.common.Result;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 图书 CRUD 接口
 *   列表查询  GET    /book/list
 *   详情      GET    /book/{id}
 *   新增      POST   /book
 *   编辑      PUT    /book/{id}
 *   删除      DELETE /book/{id}
 */
@RestController
@RequestMapping("/book")
public class BookController {

    private final BookService bookService;

    public BookController(BookService bookService) {
        this.bookService = bookService;
    }

    @GetMapping("/list")
    public Result<List<Book>> list() {
        return Result.success(bookService.list());
    }

    @GetMapping("/{id}")
    public Result<Book> get(@PathVariable Long id) {
        Book book = bookService.getById(id);
        if (book == null) {
            throw new BusinessException("图书不存在");
        }
        return Result.success(book);
    }

    @PostMapping
    public Result<Book> create(@RequestBody Book book) {
        book.setId(null);
        bookService.save(book);
        return Result.success(book);
    }

    @PutMapping("/{id}")
    public Result<Book> update(@PathVariable Long id, @RequestBody Book book) {
        Book exist = bookService.getById(id);
        if (exist == null) {
            throw new BusinessException("图书不存在");
        }
        book.setId(id);
        bookService.updateById(book);
        return Result.success(book);
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        bookService.removeById(id);
        return Result.success();
    }
}
