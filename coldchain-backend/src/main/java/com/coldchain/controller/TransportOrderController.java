package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.entity.TransportOrder;
import com.coldchain.service.TransportOrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/order")
@RequiredArgsConstructor
public class TransportOrderController {

    private final TransportOrderService orderService;

    @GetMapping("/page")
    public Result<PageResult<TransportOrder>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String status) {
        Page<TransportOrder> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<TransportOrder> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.like(TransportOrder::getOrderNo, keyword);
        }
        if (status != null && !status.isBlank()) w.eq(TransportOrder::getStatus, status);
        w.orderByDesc(TransportOrder::getId);
        orderService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    @GetMapping("/list")
    public Result<List<TransportOrder>> list() {
        return Result.success(orderService.list());
    }

    @GetMapping("/{id}")
    public Result<TransportOrder> get(@PathVariable Long id) {
        return Result.success(orderService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> add(@RequestBody TransportOrder o) {
        orderService.save(o);
        return Result.success();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@RequestBody TransportOrder o) {
        orderService.updateById(o);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        orderService.removeById(id);
        return Result.success();
    }
}
