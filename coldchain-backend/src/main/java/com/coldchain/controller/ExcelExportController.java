package com.coldchain.controller;

import com.coldchain.export.ExcelExportService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

/**
 * 分析结果导出 - 需求6
 * GET /export/metric       导出全部任务指标
 * GET /export/exception    导出全部异常事件
 * GET /export/tracking/{batchId}  导出批次追踪结果
 */
@Slf4j
@RestController
@RequestMapping("/export")
@RequiredArgsConstructor
public class ExcelExportController {

    private final ExcelExportService excelExportService;

    @GetMapping("/metric")
    public void exportMetric(HttpServletResponse response) throws IOException {
        excelExportService.exportMetrics(response);
    }

    @GetMapping("/exception")
    public void exportException(HttpServletResponse response) throws IOException {
        excelExportService.exportExceptions(response);
    }

    @GetMapping("/tracking/{batchId}")
    public void exportTracking(@PathVariable Long batchId, HttpServletResponse response) throws IOException {
        excelExportService.exportTracking(response, batchId);
    }
}
