package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.entity.QualityException;
import com.coldchain.service.QualityExceptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/exception")
@RequiredArgsConstructor
public class QualityExceptionController {

    private final QualityExceptionService exceptionService;

    /**
     * 异常事件查询(按类型/严重度/时间/批次筛选) - 需求6
     */
    @GetMapping("/page")
    public Result<PageResult<QualityException>> page(@RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String exceptionType,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Long batchId,
            @RequestParam(required = false) Long taskId,
            @RequestParam(required = false) Integer handled,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        Page<QualityException> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<QualityException> w = new LambdaQueryWrapper<>();
        if (exceptionType != null && !exceptionType.isBlank())
            w.eq(QualityException::getExceptionType, exceptionType);
        if (severity != null && !severity.isBlank())
            w.eq(QualityException::getSeverity, severity);
        if (batchId != null)
            w.eq(QualityException::getBatchId, batchId);
        if (taskId != null)
            w.eq(QualityException::getTaskId, taskId);
        if (handled != null)
            w.eq(QualityException::getHandled, handled);
        if (startTime != null)
            w.ge(QualityException::getOccurredAt, startTime);
        if (endTime != null)
            w.le(QualityException::getOccurredAt, endTime);
        if (keyword != null && !keyword.isBlank())
            w.like(QualityException::getDescription, keyword);
        w.orderByDesc(QualityException::getOccurredAt);
        exceptionService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    @GetMapping("/{id}")
    public Result<QualityException> get(@PathVariable Long id) {
        return Result.success(exceptionService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> add(@RequestBody QualityException e) {
        exceptionService.save(e);
        return Result.success();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> update(@RequestBody QualityException e) {
        exceptionService.updateById(e);
        return Result.success();
    }

    @PutMapping("/handle/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> handle(@PathVariable Long id, @RequestParam String remark) {
        QualityException e = exceptionService.getById(id);
        if (e != null) {
            e.setHandled(1);
            e.setHandleRemark(remark);
            exceptionService.updateById(e);
        }
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(@PathVariable Long id) {
        exceptionService.removeById(id);
        return Result.success();
    }
}
