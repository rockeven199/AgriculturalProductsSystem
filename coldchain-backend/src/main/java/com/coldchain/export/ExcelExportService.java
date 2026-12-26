package com.coldchain.export;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.entity.*;
import com.coldchain.mapper.MetricResultMapper;
import com.coldchain.service.*;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Excel 导出服务 - 需求6
 * 流式输出 xlsx: 指标 / 异常 / 追踪结果
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExcelExportService {

    private final TransportTaskService taskService;
    private final TransportOrderService orderService;
    private final ProductBatchService batchService;
    private final VehicleService vehicleService;
    private final MetricResultMapper metricResultMapper;
    private final QualityExceptionService qualityExceptionService;
    private final TransportNodeService transportNodeService;
    private final CargoDamageService cargoDamageService;

    /**
     * 导出指标结果(全部任务)
     */
    public void exportMetrics(HttpServletResponse response) throws IOException {
        List<MetricResult> metrics = metricResultMapper.selectList(new LambdaQueryWrapper<MetricResult>()
                .orderByDesc(MetricResult::getTaskId));
        List<TransportTask> tasks = taskService.listByIds(metrics.stream()
                .map(MetricResult::getTaskId).filter(Objects::nonNull).toList());
        Map<Long, TransportTask> taskMap = new HashMap<>();
        for (TransportTask t : tasks) taskMap.put(t.getId(), t);

        List<String> head = List.of("任务编号", "任务ID", "超温时长(分钟)", "温度波动(℃)",
                "运输耗时(分钟)", "异常事件数", "货损率(%)", "计算时间");
        List<List<Object>> rows = new ArrayList<>();
        for (MetricResult m : metrics) {
            TransportTask t = taskMap.get(m.getTaskId());
            List<Object> row = new ArrayList<>();
            row.add(t == null ? "" : t.getTaskNo());
            row.add(m.getTaskId());
            row.add(m.getOverTempDuration());
            row.add(m.getTempFluctuation());
            row.add(m.getTransportDuration());
            row.add(m.getExceptionCount());
            row.add(m.getDamageRate());
            row.add(m.getCalculatedAt());
            rows.add(row);
        }
        writeSheet(response, "运输质量指标", head, rows);
    }

    /**
     * 导出异常事件(全部, 倒序)
     */
    public void exportExceptions(HttpServletResponse response) throws IOException {
        List<QualityException> exs = qualityExceptionService.list(new LambdaQueryWrapper<QualityException>()
                .orderByDesc(QualityException::getOccurredAt));
        List<String> head = List.of("ID", "任务ID", "批次ID", "异常类型", "严重度",
                "发生时间", "描述", "是否处理", "处理备注");
        List<List<Object>> rows = new ArrayList<>();
        for (QualityException e : exs) {
            List<Object> row = new ArrayList<>();
            row.add(e.getId());
            row.add(e.getTaskId());
            row.add(e.getBatchId());
            row.add(e.getExceptionType());
            row.add(e.getSeverity());
            row.add(e.getOccurredAt());
            row.add(e.getDescription());
            row.add(e.getHandled() != null && e.getHandled() == 1 ? "已处理" : "未处理");
            row.add(e.getHandleRemark());
            rows.add(row);
        }
        writeSheet(response, "质量异常记录", head, rows);
    }

    /**
     * 导出批次追踪结果(扁平化: 每行=一个节点+对应任务与指标)
     */
    public void exportTracking(HttpServletResponse response, Long batchId) throws IOException {
        ProductBatch batch = batchService.getById(batchId);
        String batchNo = batch == null ? "" : batch.getBatchNo();

        List<TransportOrder> orders = orderService.list(new LambdaQueryWrapper<TransportOrder>()
                .eq(TransportOrder::getBatchId, batchId));
        List<Long> orderIds = orders.stream().map(TransportOrder::getId).toList();
        List<TransportTask> tasks = orderIds.isEmpty() ? Collections.emptyList()
                : taskService.list(new LambdaQueryWrapper<TransportTask>()
                        .in(TransportTask::getOrderId, orderIds)
                        .orderByAsc(TransportTask::getActualDeparture));
        List<Long> taskIds = tasks.stream().map(TransportTask::getId).toList();

        Map<Long, Vehicle> vehicleMap = new HashMap<>();
        Set<Long> vids = new HashSet<>();
        for (TransportTask t : tasks) if (t.getVehicleId() != null) vids.add(t.getVehicleId());
        if (!vids.isEmpty()) for (Vehicle v : vehicleService.listByIds(vids)) vehicleMap.put(v.getId(), v);

        Map<Long, MetricResult> metricMap = new HashMap<>();
        if (!taskIds.isEmpty()) {
            for (MetricResult r : metricResultMapper.selectList(new LambdaQueryWrapper<MetricResult>()
                    .in(MetricResult::getTaskId, taskIds))) {
                metricMap.put(r.getTaskId(), r);
            }
        }

        List<TransportNode> nodes = taskIds.isEmpty() ? Collections.emptyList()
                : transportNodeService.list(new LambdaQueryWrapper<TransportNode>()
                        .in(TransportNode::getTaskId, taskIds)
                        .orderByAsc(TransportNode::getArrivedAt));
        List<CargoDamage> damages = taskIds.isEmpty() ? Collections.emptyList()
                : cargoDamageService.list(new LambdaQueryWrapper<CargoDamage>()
                        .in(CargoDamage::getTaskId, taskIds));

        List<String> head = List.of("批次号", "产品名称", "任务编号", "车牌号", "发车时间",
                "到达时间", "节点名称", "节点类型", "到达节点", "离开节点", "停留(分钟)",
                "超温时长(分钟)", "温度波动(℃)", "运输耗时(分钟)", "异常事件数", "货损率(%)");
        List<List<Object>> rows = new ArrayList<>();
        for (TransportNode n : nodes) {
            TransportTask t = null;
            for (TransportTask x : tasks) if (x.getId().equals(n.getTaskId())) { t = x; break; }
            MetricResult m = metricMap.get(n.getTaskId());
            List<Object> row = new ArrayList<>();
            row.add(batchNo);
            row.add(batch == null ? "" : batch.getProductName());
            row.add(t == null ? "" : t.getTaskNo());
            row.add(t == null || t.getVehicleId() == null ? ""
                    : vehicleMap.getOrDefault(t.getVehicleId(), new Vehicle()).getPlateNo());
            row.add(t == null ? "" : t.getActualDeparture());
            row.add(t == null ? "" : t.getActualArrival());
            row.add(n.getNodeName());
            row.add(n.getNodeType());
            row.add(n.getArrivedAt());
            row.add(n.getDepartedAt());
            row.add(n.getDurationMin());
            row.add(m == null ? "" : m.getOverTempDuration());
            row.add(m == null ? "" : m.getTempFluctuation());
            row.add(m == null ? "" : m.getTransportDuration());
            row.add(m == null ? "" : m.getExceptionCount());
            row.add(m == null ? "" : m.getDamageRate());
            rows.add(row);
        }
        if (!damages.isEmpty()) {
            StringBuilder dmg = new StringBuilder();
            for (CargoDamage d : damages) {
                dmg.append(d.getDamageType()).append(":").append(d.getDamagedQty()).append("; ");
            }
            List<Object> row = new ArrayList<>();
            row.add(batchNo);
            for (int i = 0; i < head.size() - 2; i++) row.add("");
            row.add("货损明细");
            row.add(dmg.toString());
            rows.add(row);
        }
        writeSheet(response, "批次追踪_" + batchNo, head, rows);
    }

    // ---- 通用写入 ----
    private void writeSheet(HttpServletResponse response, String sheetName,
                            List<String> head, List<List<Object>> data) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String fileName = URLEncoder.encode(sheetName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + fileName + ".xlsx");

        List<List<String>> headList = new ArrayList<>();
        for (String h : head) headList.add(Collections.singletonList(h));
        EasyExcel.write(response.getOutputStream())
                .head(headList)
                .sheet(0, sheetName)
                .doWrite(data);
    }
}
