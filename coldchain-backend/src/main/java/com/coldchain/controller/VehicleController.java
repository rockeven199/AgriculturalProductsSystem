package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.entity.Vehicle;
import com.coldchain.service.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/vehicle")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    @GetMapping("/page")
    public Result<PageResult<Vehicle>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(required = false) String status) {
        Page<Vehicle> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<Vehicle> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.like(Vehicle::getPlateNo, keyword);
        }
        if (status != null && !status.isBlank()) w.eq(Vehicle::getStatus, status);
        w.orderByDesc(Vehicle::getId);
        vehicleService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    @GetMapping("/list")
    public Result<List<Vehicle>> list() {
        return Result.success(vehicleService.list());
    }

    @GetMapping("/{id}")
    public Result<Vehicle> get(@PathVariable Long id) {
        return Result.success(vehicleService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> add(@RequestBody Vehicle v) {
        vehicleService.save(v);
        return Result.success();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@RequestBody Vehicle v) {
        vehicleService.updateById(v);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        vehicleService.removeById(id);
        return Result.success();
    }
}
