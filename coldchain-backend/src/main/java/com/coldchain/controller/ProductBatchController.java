package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.entity.ProductBatch;
import com.coldchain.service.ProductBatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/batch")
@RequiredArgsConstructor
public class ProductBatchController {

    private final ProductBatchService batchService;

    @GetMapping("/page")
    public Result<PageResult<ProductBatch>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) Long categoryId,
                                                  @RequestParam(required = false) String status) {
        Page<ProductBatch> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ProductBatch> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.like(ProductBatch::getBatchNo, keyword).or().like(ProductBatch::getProductName, keyword);
        }
        if (categoryId != null) w.eq(ProductBatch::getCategoryId, categoryId);
        if (status != null && !status.isBlank()) w.eq(ProductBatch::getStatus, status);
        w.orderByDesc(ProductBatch::getId);
        batchService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    @GetMapping("/list")
    public Result<java.util.List<ProductBatch>> list() {
        return Result.success(batchService.list());
    }

    @GetMapping("/{id}")
    public Result<ProductBatch> get(@PathVariable Long id) {
        return Result.success(batchService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> add(@RequestBody ProductBatch b) {
        batchService.save(b);
        return Result.success();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@RequestBody ProductBatch b) {
        batchService.updateById(b);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        batchService.removeById(id);
        return Result.success();
    }
}
