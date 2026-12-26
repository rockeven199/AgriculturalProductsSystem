package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.common.Result;
import com.coldchain.dto.TrackingVO;
import com.coldchain.entity.*;
import com.coldchain.mapper.MetricResultMapper;
import com.coldchain.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 运输批次追踪 - 需求6
 * GET /tracking/batch/{batchId} → 批次的任务链 + 节点时间线 + 关键指标
 */
@RestController
@RequestMapping("/tracking")
@RequiredArgsConstructor
public class TrackingController {

    private final ProductBatchService batchService;
    private final TransportOrderService orderService;
    private final TransportTaskService taskService;
    private final VehicleService vehicleService;
    private final DriverService driverService;
    private final TransportNodeService transportNodeService;
    private final MetricResultMapper metricResultMapper;

    @GetMapping("/batch/{batchId}")
    public Result<TrackingVO> trackBatch(@PathVariable Long batchId) {
        ProductBatch batch = batchService.getById(batchId);
        TrackingVO vo = new TrackingVO();
        if (batch == null) {
            return Result.success(vo);
        }
        vo.setBatchNo(batch.getBatchNo());
        vo.setProductName(batch.getProductName());
        vo.setBatchStatus(batch.getStatus());

        // batch -> orders -> tasks
        List<TransportOrder> orders = orderService.list(new LambdaQueryWrapper<TransportOrder>()
                .eq(TransportOrder::getBatchId, batchId));
        if (orders.isEmpty()) {
            vo.setTasks(Collections.emptyList());
            return Result.success(vo);
        }
        List<Long> orderIds = orders.stream().map(TransportOrder::getId).toList();
        List<TransportTask> tasks = taskService.list(new LambdaQueryWrapper<TransportTask>()
                .in(TransportTask::getOrderId, orderIds)
                .orderByAsc(TransportTask::getActualDeparture));
        if (tasks.isEmpty()) {
            vo.setTasks(Collections.emptyList());
            return Result.success(vo);
        }

        // 预取车辆/司机索引
        Set<Long> vehicleIds = tasks.stream().map(TransportTask::getVehicleId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Vehicle> vehicleMap = vehicleIds.isEmpty() ? Collections.emptyMap()
                : vehicleService.listByIds(vehicleIds).stream()
                .collect(Collectors.toMap(Vehicle::getId, v -> v));
        Set<Long> driverIds = tasks.stream().map(TransportTask::getDriverId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Driver> driverMap = driverIds.isEmpty() ? Collections.emptyMap()
                : driverService.listByIds(driverIds).stream()
                .collect(Collectors.toMap(Driver::getId, d -> d));

        // 预取节点和指标(按 taskId 分组)
        List<Long> taskIds = tasks.stream().map(TransportTask::getId).toList();
        Map<Long, List<TransportNode>> nodesByTask = transportNodeService.list(new LambdaQueryWrapper<TransportNode>()
                .in(TransportNode::getTaskId, taskIds)
                .orderByAsc(TransportNode::getArrivedAt))
                .stream().collect(Collectors.groupingBy(TransportNode::getTaskId));
        Map<Long, MetricResult> metricByTask = metricResultMapper.selectList(new LambdaQueryWrapper<MetricResult>()
                .in(MetricResult::getTaskId, taskIds))
                .stream().collect(Collectors.toMap(MetricResult::getTaskId, m -> m, (a, b) -> a));

        List<TrackingVO.TaskTimeline> timelines = new ArrayList<>();
        for (TransportTask t : tasks) {
            TrackingVO.TaskTimeline tl = new TrackingVO.TaskTimeline();
            tl.setTaskNo(t.getTaskNo());
            tl.setActualDeparture(t.getActualDeparture());
            tl.setActualArrival(t.getActualArrival());
            tl.setStatus(t.getStatus());
            if (t.getVehicleId() != null) {
                Vehicle v = vehicleMap.get(t.getVehicleId());
                if (v != null) tl.setPlateNo(v.getPlateNo());
            }
            if (t.getDriverId() != null) {
                Driver d = driverMap.get(t.getDriverId());
                if (d != null) tl.setDriverName(d.getName());
            }
            // 节点
            List<TransportNode> tnodes = nodesByTask.getOrDefault(t.getId(), Collections.emptyList());
            tl.setNodes(tnodes.stream().map(n -> {
                TrackingVO.NodeItem ni = new TrackingVO.NodeItem();
                ni.setNodeName(n.getNodeName());
                ni.setNodeType(n.getNodeType());
                ni.setArrivedAt(n.getArrivedAt());
                ni.setDepartedAt(n.getDepartedAt());
                ni.setDurationMin(n.getDurationMin());
                ni.setRemark(n.getRemark());
                return ni;
            }).toList());
            // 指标
            MetricResult m = metricByTask.get(t.getId());
            if (m != null) {
                TrackingVO.MetricSummary ms = new TrackingVO.MetricSummary();
                ms.setOverTempDuration(m.getOverTempDuration());
                ms.setTempFluctuation(m.getTempFluctuation());
                ms.setTransportDuration(m.getTransportDuration());
                ms.setExceptionCount(m.getExceptionCount());
                ms.setDamageRate(m.getDamageRate());
                tl.setMetric(ms);
            }
            timelines.add(tl);
        }
        vo.setTasks(timelines);
        return Result.success(vo);
    }
}
