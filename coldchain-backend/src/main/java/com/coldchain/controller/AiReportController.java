package com.coldchain.controller;

import com.coldchain.ai.OllamaReportService;
import com.coldchain.common.Result;
import com.coldchain.entity.AiReport;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * AI 报告 - 需求5
 * 生成 / 查看 / 列表
 */
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiReportController {

    private final OllamaReportService ollamaReportService;

    /**
     * 触发 AI 报告生成(基于已计算指标与已导入数据)
     */
    @PostMapping("/generate/{taskId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<AiReport> generate(@PathVariable Long taskId) {
        return Result.success(ollamaReportService.generate(taskId));
    }

    /**
     * 查看任务最新 AI 报告
     */
    @GetMapping("/report/{taskId}")
    public Result<AiReport> report(@PathVariable Long taskId) {
        return Result.success(ollamaReportService.getLatestByTaskId(taskId));
    }

    /**
     * 报告列表(倒序)
     */
    @GetMapping("/list")
    public Result<List<AiReport>> list() {
        return Result.success(ollamaReportService.list());
    }
}
