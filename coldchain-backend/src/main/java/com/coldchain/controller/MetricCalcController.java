package com.coldchain.controller;

import com.coldchain.common.Result;
import com.coldchain.entity.MetricResult;
import com.coldchain.metric.MetricCalcService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 指标计算 - 需求3
 */
@RestController
@RequestMapping("/metric")
@RequiredArgsConstructor
public class MetricCalcController {

    private final MetricCalcService metricCalcService;

    /**
     * 触发指标计算(幂等, 可重复执行)
     */
    @PostMapping("/calc/{taskId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<MetricResult> calc(@PathVariable Long taskId) {
        return Result.success(metricCalcService.calc(taskId));
    }

    /**
     * 查询某任务已计算的指标
     */
    @GetMapping("/{taskId}")
    public Result<MetricResult> get(@PathVariable Long taskId) {
        return Result.success(metricCalcService.getByTaskId(taskId));
    }
}
