package com.coldchain.metric;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.common.BusinessException;
import com.coldchain.entity.*;
import com.coldchain.mapper.MetricResultMapper;
import com.coldchain.service.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 指标计算服务 - 需求3
 * 基于品类温度阈值计算: 超温时长 / 温度波动 / 运输耗时 / 异常事件数 / 货损率
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MetricCalcService {

    private final TransportTaskService taskService;
    private final TransportOrderService orderService;
    private final ProductBatchService batchService;
    private final ProductCategoryService categoryService;
    private final SensorDataService sensorDataService;
    private final TransportNodeService transportNodeService;
    private final CargoDamageService cargoDamageService;
    private final QualityExceptionService qualityExceptionService;
    private final MetricResultMapper metricResultMapper;

    /**
     * 计算并持久化指定运输任务的5项指标。
     * 幂等: 同任务重复计算时先删除旧记录再插入。
     */
    public MetricResult calc(Long taskId) {
        TransportTask task = taskService.getById(taskId);
        if (task == null) {
            throw new BusinessException("运输任务不存在: " + taskId);
        }

        // 1. 解析品类阈值 (task -> order -> batch -> category)
        BigDecimal minTemp = null;
        BigDecimal maxTemp = null;
        BigDecimal batchQuantity = null;
        Long batchId = null;
        if (task.getOrderId() != null) {
            TransportOrder order = orderService.getById(task.getOrderId());
            if (order != null && order.getBatchId() != null) {
                batchId = order.getBatchId();
                ProductBatch batch = batchService.getById(batchId);
                if (batch != null) {
                    batchQuantity = batch.getQuantity();
                    if (batch.getCategoryId() != null) {
                        ProductCategory cat = categoryService.getById(batch.getCategoryId());
                        if (cat != null) {
                            minTemp = cat.getMinTemp();
                            maxTemp = cat.getMaxTemp();
                        }
                    }
                }
            }
        }

        // 2. 取清洗后正常数据(排除异常值)
        List<SensorData> sensors = sensorDataService.list(new LambdaQueryWrapper<SensorData>()
                .eq(SensorData::getTaskId, taskId)
                .eq(SensorData::getIsOutlier, 0)
                .orderByAsc(SensorData::getRecordedAt));

        // 指标1: 超温时长(分钟) - 清洗后数据中温度越界的点数(1点=1分钟)
        // 同时统计超温连续段数
        int overTempMinutes = 0;
        int overTempSegments = 0;
        boolean inSegment = false;
        for (SensorData s : sensors) {
            boolean over = false;
            if (s.getTemperature() != null && minTemp != null && maxTemp != null) {
                int cmpMax = s.getTemperature().compareTo(maxTemp);
                int cmpMin = s.getTemperature().compareTo(minTemp);
                over = cmpMax > 0 || cmpMin < 0;
            }
            if (over) {
                overTempMinutes++;
                if (!inSegment) {
                    overTempSegments++;
                    inSegment = true;
                }
            } else {
                inSegment = false;
            }
        }

        // 指标2: 温度波动 - 清洗后温度标准差
        BigDecimal tempFluctuation = calcStdDev(sensors);

        // 指标3: 运输耗时(分钟) = actual_arrival - actual_departure
        Integer transportDuration = 0;
        if (task.getActualDeparture() != null && task.getActualArrival() != null) {
            transportDuration = (int) Duration.between(
                    task.getActualDeparture(), task.getActualArrival()).toMinutes();
        }

        // 4. 异常事件相关数据
        // 4.1 质量异常记录数
        long exceptionRecords = qualityExceptionService.count(new LambdaQueryWrapper<QualityException>()
                .eq(QualityException::getTaskId, taskId));

        // 4.2 延误节点数: remark 含 "延误" 的节点
        List<TransportNode> nodes = transportNodeService.list(new LambdaQueryWrapper<TransportNode>()
                .eq(TransportNode::getTaskId, taskId));
        long delayNodeCount = nodes.stream()
                .filter(n -> (n.getRemark() != null && n.getRemark().contains("延误"))
                        || (n.getNodeType() != null && n.getNodeType().contains("延误")))
                .count();

        // 指标4: 异常事件数量 = 质量异常数 + 超温连续段数 + 延误节点数
        int exceptionCount = (int) exceptionRecords + overTempSegments + (int) delayNodeCount;

        // 指标5: 货损率(%) = Σ damaged_qty / batch.quantity × 100
        BigDecimal damageRate = BigDecimal.ZERO;
        if (batchId != null && batchQuantity != null
                && batchQuantity.compareTo(BigDecimal.ZERO) > 0) {
            List<CargoDamage> damages = cargoDamageService.list(new LambdaQueryWrapper<CargoDamage>()
                    .eq(CargoDamage::getTaskId, taskId));
            BigDecimal totalDamaged = damages.stream()
                    .map(CargoDamage::getDamagedQty)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            damageRate = totalDamaged.multiply(new BigDecimal("100"))
                    .divide(batchQuantity, 2, RoundingMode.HALF_UP);
        }

        // 5. 持久化结果(先删后插, 幂等)
        metricResultMapper.delete(new LambdaQueryWrapper<MetricResult>()
                .eq(MetricResult::getTaskId, taskId));
        MetricResult result = new MetricResult();
        result.setTaskId(taskId);
        result.setOverTempDuration(overTempMinutes);
        result.setTempFluctuation(tempFluctuation);
        result.setTransportDuration(transportDuration);
        result.setExceptionCount(exceptionCount);
        result.setDamageRate(damageRate);
        result.setCalculatedAt(LocalDateTime.now());
        metricResultMapper.insert(result);

        log.info("任务{}指标计算完成: 超温{}分钟 波动{}℃ 耗时{}分钟 异常{}件 货损率{}%",
                taskId, overTempMinutes, tempFluctuation, transportDuration, exceptionCount, damageRate);
        return result;
    }

    /**
     * 取已计算的指标(无则返回null)
     */
    public MetricResult getByTaskId(Long taskId) {
        return metricResultMapper.selectOne(new LambdaQueryWrapper<MetricResult>()
                .eq(MetricResult::getTaskId, taskId)
                .last("LIMIT 1"));
    }

    /**
     * 计算温度标准差(保留2位小数)
     */
    private BigDecimal calcStdDev(List<SensorData> sensors) {
        List<BigDecimal> temps = sensors.stream()
                .map(SensorData::getTemperature)
                .filter(java.util.Objects::nonNull)
                .toList();
        if (temps.size() < 2) {
            return BigDecimal.ZERO;
        }
        double sum = 0;
        for (BigDecimal t : temps) {
            sum += t.doubleValue();
        }
        double mean = sum / temps.size();
        double variance = 0;
        for (BigDecimal t : temps) {
            double d = t.doubleValue() - mean;
            variance += d * d;
        }
        variance /= (temps.size() - 1);
        double std = Math.sqrt(variance);
        return BigDecimal.valueOf(std).setScale(2, RoundingMode.HALF_UP);
    }
}
