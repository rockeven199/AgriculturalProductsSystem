package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.entity.Driver;
import com.coldchain.service.DriverService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/driver")
@RequiredArgsConstructor
public class DriverController {

    private final DriverService driverService;

    @GetMapping("/page")
    public Result<PageResult<Driver>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String status) {
        Page<Driver> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Driver> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.like(Driver::getName, keyword).or().like(Driver::getPhone, keyword);
        }
        if (status != null && !status.isBlank()) w.eq(Driver::getStatus, status);
        w.orderByDesc(Driver::getId);
        driverService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    @GetMapping("/list")
    public Result<List<Driver>> list() {
        return Result.success(driverService.list());
    }

    @GetMapping("/{id}")
    public Result<Driver> get(@PathVariable Long id) {
        return Result.success(driverService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> add(@RequestBody Driver d) {
        driverService.save(d);
        return Result.success();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@RequestBody Driver d) {
        driverService.updateById(d);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        driverService.removeById(id);
        return Result.success();
    }
}
