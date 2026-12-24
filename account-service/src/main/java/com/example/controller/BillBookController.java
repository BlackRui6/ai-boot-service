package com.example.controller;

import com.example.common.Result;
import com.example.entity.BillBook;
import com.example.service.BillBookService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/bill-books")
@RequiredArgsConstructor
public class BillBookController {

    private final BillBookService service;

    @GetMapping
    public Result<List<BillBook>> list() {
        return Result.success(service.list());
    }

    @GetMapping("/{id}")
    public Result<BillBook> get(@PathVariable Long id) {
        return Result.success(service.get(id));
    }

    @PostMapping
    public Result<BillBook> create(@RequestBody BillBook book) {
        return Result.success(service.create(book));
    }

    @PutMapping("/{id}")
    public Result<BillBook> update(@PathVariable Long id, @RequestBody BillBook book) {
        return Result.success(service.update(id, book));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.success();
    }

    @GetMapping("/default")
    public Result<BillBook> getDefault() {
        return Result.success(service.getDefault());
    }




}
