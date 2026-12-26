package com.coldchain.cleanse;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.dto.CleansingSummary;
import com.coldchain.entity.*;
import com.coldchain.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 数据清洗服务 - 需求2
 * 时间对齐 / 去重 / 缺失值处理 / 异常值标记
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataCleansingService {

    private final SensorDataService sensorDataService;
    private final TransportTaskService taskService;
    private final ProductBatchService batchService;
    private final ProductCategoryService categoryService;

    /**
     * 对指定运输任务的温湿度数据执行清洗。
     * 幂等: 重复执行以 task_id 为单位重新计算标记。
     */
    public CleansingSummary cleansing(Long taskId) {
        TransportTask task = taskService.getById(taskId);
        if (task == null) {
            throw new IllegalArgumentException("运输任务不存在: " + taskId);
        }

        // 取该任务所有原始数据(按时间排序)
        List<SensorData> raw = sensorDataService.list(new LambdaQueryWrapper<SensorData>()
                .eq(SensorData::getTaskId, taskId)
                .orderByAsc(SensorData::getRecordedAt));
        CleansingSummary summary = new CleansingSummary();
        summary.setTaskId(taskId);
        summary.setRawCount(raw.size());

        if (raw.isEmpty()) {
            return summary;
        }

        // 1. 去重: 按 (task_id, recorded_at) 重复保留最新一条(以 id 最大)
        Map<LocalDateTime, SensorData> dedupMap = new TreeMap<>();
        int duplicateCount = 0;
        for (SensorData s : raw) {
            SensorData existing = dedupMap.get(s.getRecordedAt());
            if (existing == null) {
                dedupMap.put(s.getRecordedAt(), s);
            } else {
                // 已存在, 保留 id 较大的
                duplicateCount++;
                if (s.getId() > existing.getId()) {
                    // 删除旧的, 留新的
                    sensorDataService.removeById(existing.getId());
                    dedupMap.put(s.getRecordedAt(), s);
                } else {
                    sensorDataService.removeById(s.getId());
                }
            }
        }
        summary.setDuplicateRemoved(duplicateCount);
        List<SensorData> dedupList = new ArrayList<>(dedupMap.values());

        // 2. 异常值标记: 超出品类阈值区间 或 相邻点跳变 >8℃
        BigDecimal minT = null, maxT = null;
        if (dedupList.get(0).getBatchId() != null) {
            ProductBatch batch = batchService.getById(dedupList.get(0).getBatchId());
            if (batch != null) {
                ProductCategory cat = categoryService.getById(batch.getCategoryId());
                if (cat != null) {
                    minT = cat.getMinTemp();
                    maxT = cat.getMaxTemp();
                }
            }
        }
        int outlierCount = 0;
        BigDecimal prevTemp = null;
        for (SensorData s : dedupList) {
            boolean outlier = false;
            // 阈值越界
            if (minT != null && maxT != null && s.getTemperature() != null) {
                if (s.getTemperature().compareTo(maxT) > 0 || s.getTemperature().compareTo(minT) < 0) {
                    // 注意: 越界可能属于真实超温(非仪器异常), 这里仅标记严重跳变或明显仪器异常
                    // 超出阈值且偏离极远(>15℃)视为仪器异常
                    BigDecimal deviation = s.getTemperature().compareTo(maxT) > 0
                            ? s.getTemperature().subtract(maxT)
                            : minT.subtract(s.getTemperature());
                    if (deviation.compareTo(new BigDecimal("15")) > 0) {
                        outlier = true;
                    }
                }
            }
            // 相邻点跳变 >8℃ 视为异常
            if (prevTemp != null && s.getTemperature() != null) {
                BigDecimal jump = s.getTemperature().subtract(prevTemp).abs();
                if (jump.compareTo(new BigDecimal("8")) > 0) {
                    outlier = true;
                }
            }
            s.setIsOutlier(outlier ? 1 : 0);
            s.setIsMissingFilled(0);
            s.setDataQuality(outlier ? "OUTLIER" : "NORMAL");
            if (outlier) {
                outlierCount++;
                prevTemp = prevTemp; // 异常值不作为下一个比较基准
            } else {
                prevTemp = s.getTemperature();
            }
        }
        summary.setOutlierMarked(outlierCount);

        // 3. 时间对齐 + 缺失值插值: 在实际起止区间内, 检测 >2 分钟的空缺并线性插值
        int missingFilled = 0;
        // 确定时间区间(取数据首末,或任务实际起止)
        LocalDateTime start = dedupList.get(0).getRecordedAt();
        LocalDateTime end = dedupList.get(dedupList.size() - 1).getRecordedAt();
        List<SensorData> filled = new ArrayList<>();
        for (int i = 0; i < dedupList.size() - 1; i++) {
            SensorData cur = dedupList.get(i);
            SensorData next = dedupList.get(i + 1);
            filled.add(cur);
            long gapMin = Duration.between(cur.getRecordedAt(), next.getRecordedAt()).toMinutes();
            if (gapMin > 2) {
                // 缺失区间: 在每个整分钟补点(线性插值)
                long steps = gapMin;
                for (long k = 1; k < steps; k++) {
                    LocalDateTime t = cur.getRecordedAt().plusMinutes(k);
                    SensorData f = new SensorData();
                    f.setTaskId(taskId);
                    f.setVehicleId(cur.getVehicleId());
                    f.setBatchId(cur.getBatchId());
                    f.setRecordedAt(t);
                    // 线性插值温度/湿度
                    double ratio = (double) k / steps;
                    if (cur.getTemperature() != null && next.getTemperature() != null) {
                        double temp = cur.getTemperature().doubleValue()
                                + (next.getTemperature().doubleValue() - cur.getTemperature().doubleValue()) * ratio;
                        f.setTemperature(BigDecimal.valueOf(Math.round(temp * 100) / 100.0));
                    }
                    if (cur.getHumidity() != null && next.getHumidity() != null) {
                        double hum = cur.getHumidity().doubleValue()
                                + (next.getHumidity().doubleValue() - cur.getHumidity().doubleValue()) * ratio;
                        f.setHumidity(BigDecimal.valueOf(Math.round(hum * 100) / 100.0));
                    }
                    f.setIsOutlier(0);
                    f.setIsMissingFilled(1);
                    f.setDataQuality("FILLED");
                    filled.add(f);
                    missingFilled++;
                }
            }
        }
        filled.add(dedupList.get(dedupList.size() - 1));
        summary.setMissingFilled(missingFilled);

        // 4. 持久化: 先删除原有数据, 再批量写入清洗后数据
        sensorDataService.remove(new LambdaQueryWrapper<SensorData>().eq(SensorData::getTaskId, taskId));
        sensorDataService.saveBatch(filled);
        summary.setAlignedCount(filled.size());

        log.info("任务{}清洗完成: 原始{} 去重{} 缺失填充{} 异常{} 对齐后{}",
                taskId, summary.getRawCount(), duplicateCount, missingFilled, outlierCount, filled.size());
        return summary;
    }
}
