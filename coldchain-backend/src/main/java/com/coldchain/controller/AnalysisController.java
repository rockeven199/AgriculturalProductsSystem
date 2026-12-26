package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.common.Result;
import com.coldchain.dto.BatchDamageVO;
import com.coldchain.dto.TempCurveVO;
import com.coldchain.dto.VehicleCompareVO;
import com.coldchain.entity.*;
import com.coldchain.mapper.MetricResultMapper;
import com.coldchain.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 分析与可视化 - 需求4
 * 温度曲线 / 车辆异常对比 / 批次货损统计
 */
@RestController
@RequestMapping("/analysis")
@RequiredArgsConstructor
public class AnalysisController {

    private final TransportTaskService taskService;
    private final TransportOrderService orderService;
    private final ProductBatchService batchService;
    private final ProductCategoryService categoryService;
    private final SensorDataService sensorDataService;
    private final VehicleService vehicleService;
    private final CargoDamageService cargoDamageService;
    private final MetricResultMapper metricResultMapper;

    /**
     * 温度变化曲线(含阈值带与异常/填充标记)
     */
    @GetMapping("/temp-curve/{taskId}")
    public Result<TempCurveVO> tempCurve(@PathVariable Long taskId) {
        TransportTask task = taskService.getById(taskId);
        TempCurveVO vo = new TempCurveVO();
        if (task == null) {
            return Result.success(vo);
        }
        vo.setTaskNo(task.getTaskNo());

        // 解析品类阈值
        BigDecimal minT = null, maxT = null;
        if (task.getOrderId() != null) {
            TransportOrder order = orderService.getById(task.getOrderId());
            if (order != null && order.getBatchId() != null) {
                ProductBatch batch = batchService.getById(order.getBatchId());
                if (batch != null) {
                    vo.setBatchNo(batch.getBatchNo());
                    vo.setProductName(batch.getProductName());
                    if (batch.getCategoryId() != null) {
                        ProductCategory cat = categoryService.getById(batch.getCategoryId());
                        if (cat != null) {
                            minT = cat.getMinTemp();
                            maxT = cat.getMaxTemp();
                        }
                    }
                }
            }
        }
        vo.setMinThreshold(minT);
        vo.setMaxThreshold(maxT);

        // 温度时序点
        List<SensorData> sensors = sensorDataService.list(new LambdaQueryWrapper<SensorData>()
                .eq(SensorData::getTaskId, taskId)
                .orderByAsc(SensorData::getRecordedAt));
        List<TempCurveVO.CurvePoint> points = sensors.stream().map(s -> {
            TempCurveVO.CurvePoint p = new TempCurveVO.CurvePoint();
            p.setTime(s.getRecordedAt());
            p.setTemperature(s.getTemperature());
            p.setHumidity(s.getHumidity());
            p.setOutlier(s.getIsOutlier() != null && s.getIsOutlier() == 1);
            p.setFilled(s.getIsMissingFilled() != null && s.getIsMissingFilled() == 1);
            return p;
        }).toList();
        vo.setPoints(points);
        return Result.success(vo);
    }

    /**
     * 不同车辆的异常对比(超温时长/异常数/货损率)
     */
    @GetMapping("/vehicle-compare")
    public Result<List<VehicleCompareVO>> vehicleCompare() {
        List<Vehicle> vehicles = vehicleService.list();
        if (vehicles.isEmpty()) {
            return Result.success(Collections.emptyList());
        }
        Map<Long, Vehicle> vehicleMap = vehicles.stream()
                .collect(Collectors.toMap(Vehicle::getId, v -> v));

        // 所有任务按 vehicle_id 分组
        List<TransportTask> tasks = taskService.list();
        Map<Long, List<TransportTask>> taskByVehicle = tasks.stream()
                .filter(t -> t.getVehicleId() != null)
                .collect(Collectors.groupingBy(TransportTask::getVehicleId));

        // 指标按 taskId 索引
        List<MetricResult> metrics = metricResultMapper.selectList(null);
        Map<Long, MetricResult> metricByTask = metrics.stream()
                .collect(Collectors.toMap(MetricResult::getTaskId, m -> m, (a, b) -> a));

        List<VehicleCompareVO> result = new ArrayList<>();
        for (Vehicle v : vehicles) {
            VehicleCompareVO vo = new VehicleCompareVO();
            vo.setPlateNo(v.getPlateNo());
            List<TransportTask> vTasks = taskByVehicle.getOrDefault(v.getId(), Collections.emptyList());
            vo.setTaskCount(vTasks.size());
            int overTemp = 0;
            int exceptionCnt = 0;
            BigDecimal dmgRate = BigDecimal.ZERO;
            int valid = 0;
            for (TransportTask t : vTasks) {
                MetricResult m = metricByTask.get(t.getId());
                if (m != null) {
                    overTemp += m.getOverTempDuration() != null ? m.getOverTempDuration() : 0;
                    exceptionCnt += m.getExceptionCount() != null ? m.getExceptionCount() : 0;
                    if (m.getDamageRate() != null) {
                        dmgRate = dmgRate.add(m.getDamageRate());
                        valid++;
                    }
                }
            }
            vo.setOverTempDuration(overTemp);
            vo.setExceptionCount(exceptionCnt);
            // 平均货损率
            vo.setDamageRate(valid > 0
                    ? dmgRate.divide(BigDecimal.valueOf(valid), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO);
            result.add(vo);
        }
        return Result.success(result);
    }

    /**
     * 不同农产品批次的货损统计
     */
    @GetMapping("/batch-damage")
    public Result<List<BatchDamageVO>> batchDamage() {
        List<ProductBatch> batches = batchService.list();
        if (batches.isEmpty()) {
            return Result.success(Collections.emptyList());
        }
        // 所有货损按 batch_id 聚合
        List<CargoDamage> allDamages = cargoDamageService.list();
        Map<Long, BigDecimal> damagedByBatch = new HashMap<>();
        for (CargoDamage d : allDamages) {
            if (d.getBatchId() == null || d.getDamagedQty() == null) {
                continue;
            }
            damagedByBatch.merge(d.getBatchId(), d.getDamagedQty(), BigDecimal::add);
        }

        List<BatchDamageVO> result = new ArrayList<>();
        for (ProductBatch b : batches) {
            BatchDamageVO vo = new BatchDamageVO();
            vo.setBatchNo(b.getBatchNo());
            vo.setProductName(b.getProductName());
            vo.setTotalQty(b.getQuantity());
            BigDecimal damaged = damagedByBatch.getOrDefault(b.getId(), BigDecimal.ZERO);
            vo.setDamagedQty(damaged);
            if (b.getQuantity() != null
                    && b.getQuantity().compareTo(BigDecimal.ZERO) > 0) {
                vo.setDamageRate(damaged.multiply(new BigDecimal("100"))
                        .divide(b.getQuantity(), 2, RoundingMode.HALF_UP));
            } else {
                vo.setDamageRate(BigDecimal.ZERO);
            }
            result.add(vo);
        }
        return Result.success(result);
    }
}
