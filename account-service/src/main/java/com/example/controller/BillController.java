package com.example.controller;

import com.example.common.Result;
import com.example.entity.Bill;
import com.example.service.BillService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/bills")
@RequiredArgsConstructor
public class BillController {

    private final BillService service;

    @GetMapping
    public Result<List<Bill>> list(
            @RequestParam Long bookId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        if (start != null && end != null) {
            return Result.success(service.listByDateRange(bookId, start, end));
        }
        return Result.success(service.list(bookId));
    }

    @GetMapping("/{id}")
    public Result<Bill> get(@PathVariable Long id) {
        return Result.success(service.get(id));
    }

    @PostMapping
    public Result<Bill> create(@RequestBody Bill bill) {
        return Result.success(service.create(bill));
    }

    @PutMapping("/{id}")
    public Result<Bill> update(@PathVariable Long id, @RequestBody Bill bill) {
        return Result.success(service.update(id, bill));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return Result.success();
    }

    @GetMapping("/statistics")
    public Result<Map<String, Object>> statistics(
            @RequestParam Long bookId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        if (start != null && end != null) {
            return Result.success(service.statistics(bookId, start, end));
        }
        return Result.success(service.statistics(bookId));
    }

    /** 图表统计：按分类汇总 + 按日期趋势 */
    @GetMapping("/chart")
    public Result<Map<String, Object>> chart(
            @RequestParam Long bookId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return Result.success(service.chartStatistics(bookId, start, end));
    }
}
