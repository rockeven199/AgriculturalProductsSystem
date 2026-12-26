package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.entity.TransportTask;
import com.coldchain.service.TransportTaskService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/task")
@RequiredArgsConstructor
public class TransportTaskController {

    private final TransportTaskService taskService;

    @GetMapping("/page")
    public Result<PageResult<TransportTask>> page(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) String status) {
        Page<TransportTask> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<TransportTask> w = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            w.like(TransportTask::getTaskNo, keyword);
        }
        if (status != null && !status.isBlank()) w.eq(TransportTask::getStatus, status);
        w.orderByDesc(TransportTask::getId);
        taskService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    @GetMapping("/list")
    public Result<List<TransportTask>> list() {
        return Result.success(taskService.list());
    }

    @GetMapping("/{id}")
    public Result<TransportTask> get(@PathVariable Long id) {
        return Result.success(taskService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> add(@RequestBody TransportTask t) {
        taskService.save(t);
        return Result.success();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@RequestBody TransportTask t) {
        taskService.updateById(t);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        taskService.removeById(id);
        return Result.success();
    }
}
