package com.coldchain.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.entity.*;
import com.coldchain.mapper.MetricResultMapper;
import com.coldchain.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * AI 报告提示词构造器 - 需求5
 * 汇总超温事件/延误节点/质量异常/货损摘要, 拼装结构化提示词。
 * 关键边界: 显式约束模型"仅做归纳与建议, 不得判定食品是否合格"。
 */
@Component
@RequiredArgsConstructor
public class PromptBuilder {

    private final TransportTaskService taskService;
    private final TransportOrderService orderService;
    private final ProductBatchService batchService;
    private final ProductCategoryService categoryService;
    private final VehicleService vehicleService;
    private final DriverService driverService;
    private final SensorDataService sensorDataService;
    private final TransportNodeService transportNodeService;
    private final CargoDamageService cargoDamageService;
    private final QualityExceptionService qualityExceptionService;
    private final MetricResultMapper metricResultMapper;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /**
     * 系统提示: 定义角色、输出要求与边界约束。
     */
    public String systemPrompt() {
        return """
                你是一名冷链运输质量分析助手。请基于下方结构化的运输监测数据,完成以下工作:
                1. 归纳本次运输过程中出现的超温事件、运输延误和质量异常情况;
                2. 给出针对运输操作、温度管控和装卸环节的改进建议;
                3. 如有货损记录,分析可能的货损原因并给出处置建议。

                重要约束(必须严格遵守):
                - 你的回复仅为归纳分析与处理建议, 不得作为食品质量是否合格的判定依据;
                - 食品是否合格需由专业人员结合实际检测指标判定, 本系统不依赖大模型文字判断合格与否;
                - 输出使用中文, 结构清晰, 包含以下小节: 一、运输概况; 二、超温事件归纳; 三、延误与异常归纳; 四、货损分析; 五、处理建议。
                """;
    }

    /**
     * 用户提示: 任务相关的结构化数据。
     */
    public String userPrompt(Long taskId) {
        TransportTask task = taskService.getById(taskId);
        if (task == null) {
            return "运输任务不存在(taskId=" + taskId + ")";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("【运输任务概况】\n");
        sb.append("- 任务编号: ").append(task.getTaskNo()).append("\n");
        sb.append("- 实际发车: ").append(task.getActualDeparture() == null ? "未记录" : task.getActualDeparture().format(FMT)).append("\n");
        sb.append("- 实际到达: ").append(task.getActualArrival() == null ? "未记录" : task.getActualArrival().format(FMT)).append("\n");
        sb.append("- 任务状态: ").append(task.getStatus() == null ? "-" : task.getStatus()).append("\n");

        // 车辆与司机
        if (task.getVehicleId() != null) {
            Vehicle v = vehicleService.getById(task.getVehicleId());
            if (v != null) {
                sb.append("- 车辆: ").append(v.getPlateNo()).append(" 类型=").append(v.getVehicleType()).append("\n");
            }
        }
        if (task.getDriverId() != null) {
            Driver d = driverService.getById(task.getDriverId());
            if (d != null) {
                sb.append("- 司机: ").append(d.getName()).append(" 电话=").append(d.getPhone()).append("\n");
            }
        }

        // 批次与品类阈值
        BigDecimal minT = null, maxT = null, qty = null;
        if (task.getOrderId() != null) {
            TransportOrder order = orderService.getById(task.getOrderId());
            if (order != null) {
                sb.append("- 订单: ").append(order.getOrderNo()).append("\n");
                sb.append("- 发货地→目的地: ").append(order.getOriginAddr()).append(" → ").append(order.getDestAddr()).append("\n");
                if (order.getBatchId() != null) {
                    ProductBatch batch = batchService.getById(order.getBatchId());
                    if (batch != null) {
                        qty = batch.getQuantity();
                        sb.append("- 批次: ").append(batch.getBatchNo()).append(" 产品=").append(batch.getProductName())
                                .append(" 数量=").append(batch.getQuantity()).append(batch.getUnit()).append("\n");
                        if (batch.getCategoryId() != null) {
                            ProductCategory cat = categoryService.getById(batch.getCategoryId());
                            if (cat != null) {
                                minT = cat.getMinTemp();
                                maxT = cat.getMaxTemp();
                                sb.append("- 品类阈值: ").append(cat.getName())
                                        .append(" 温度区间=").append(minT).append("℃ ~ ").append(maxT).append("℃\n");
                            }
                        }
                    }
                }
            }
        }

        // 指标结果
        MetricResult metric = metricResultMapper.selectOne(new LambdaQueryWrapper<MetricResult>()
                .eq(MetricResult::getTaskId, taskId).last("LIMIT 1"));
        sb.append("\n【运输质量指标】\n");
        if (metric != null) {
            sb.append("- 超温时长: ").append(metric.getOverTempDuration()).append(" 分钟\n");
            sb.append("- 温度波动: ").append(metric.getTempFluctuation()).append("℃\n");
            sb.append("- 运输耗时: ").append(metric.getTransportDuration()).append(" 分钟\n");
            sb.append("- 异常事件数: ").append(metric.getExceptionCount()).append("\n");
            sb.append("- 货损率: ").append(metric.getDamageRate()).append("%\n");
        } else {
            sb.append("(指标未计算, 请先执行指标计算)\n");
        }

        // 超温事件段(连续越界区间)
        sb.append("\n【超温事件明细】\n");
        if (minT != null && maxT != null) {
            List<SensorData> sensors = sensorDataService.list(new LambdaQueryWrapper<SensorData>()
                    .eq(SensorData::getTaskId, taskId)
                    .eq(SensorData::getIsOutlier, 0)
                    .orderByAsc(SensorData::getRecordedAt));
            int seg = 0;
            boolean inSeg = false;
            java.time.LocalDateTime segStart = null;
            BigDecimal segMax = null;
            for (SensorData s : sensors) {
                if (s.getTemperature() == null) continue;
                boolean over = s.getTemperature().compareTo(maxT) > 0 || s.getTemperature().compareTo(minT) < 0;
                if (over) {
                    if (!inSeg) { inSeg = true; segStart = s.getRecordedAt(); segMax = s.getTemperature(); }
                    else { if (segMax == null || s.getTemperature().compareTo(segMax) > 0) segMax = s.getTemperature(); }
                } else if (inSeg) {
                    seg++;
                    sb.append("  段").append(seg).append(": ")
                            .append(segStart.format(FMT)).append(" ~ ").append(s.getRecordedAt().format(FMT))
                            .append(" 极值").append(segMax).append("℃\n");
                    inSeg = false;
                }
            }
            if (inSeg) {
                seg++;
                sb.append("  段").append(seg).append(": ")
                        .append(segStart.format(FMT)).append(" ~ 持续至末尾")
                        .append(" 极值").append(segMax).append("℃\n");
            }
            if (seg == 0) sb.append("  无超温事件\n");
        } else {
            sb.append("  未配置品类阈值, 无法判定超温\n");
        }

        // 延误节点
        sb.append("\n【运输节点与延误】\n");
        List<TransportNode> nodes = transportNodeService.list(new LambdaQueryWrapper<TransportNode>()
                .eq(TransportNode::getTaskId, taskId).orderByAsc(TransportNode::getArrivedAt));
        if (nodes.isEmpty()) {
            sb.append("  无节点记录\n");
        } else {
            for (TransportNode n : nodes) {
                sb.append("  - ").append(n.getNodeName()).append("[").append(n.getNodeType()).append("]")
                        .append(" 到达").append(n.getArrivedAt() == null ? "-" : n.getArrivedAt().format(FMT))
                        .append(" 离开").append(n.getDepartedAt() == null ? "-" : n.getDepartedAt().format(FMT))
                        .append(" 停留").append(n.getDurationMin()).append("分钟");
                if (n.getRemark() != null && !n.getRemark().isBlank()) sb.append(" 备注: ").append(n.getRemark());
                sb.append("\n");
            }
        }

        // 质量异常
        sb.append("\n【质量异常记录】\n");
        List<QualityException> exs = qualityExceptionService.list(new LambdaQueryWrapper<QualityException>()
                .eq(QualityException::getTaskId, taskId).orderByAsc(QualityException::getOccurredAt));
        if (exs.isEmpty()) {
            sb.append("  无异常记录\n");
        } else {
            for (QualityException e : exs) {
                sb.append("  - ").append(e.getExceptionType()).append("[").append(e.getSeverity()).append("]")
                        .append(" 发生").append(e.getOccurredAt() == null ? "-" : e.getOccurredAt().format(FMT))
                        .append(" ").append(e.getDescription()).append("\n");
            }
        }

        // 货损
        sb.append("\n【货损记录】\n");
        List<CargoDamage> dms = cargoDamageService.list(new LambdaQueryWrapper<CargoDamage>()
                .eq(CargoDamage::getTaskId, taskId));
        if (dms.isEmpty()) {
            sb.append("  无货损记录\n");
        } else {
            BigDecimal total = BigDecimal.ZERO;
            for (CargoDamage d : dms) {
                sb.append("  - ").append(d.getDamageType())
                        .append(" 数量").append(d.getDamagedQty()).append(" 费率").append(d.getDamageRate()).append("%")
                        .append(" ").append(d.getDescription()).append("\n");
                if (d.getDamagedQty() != null) total = total.add(d.getDamagedQty());
            }
            sb.append("  合计货损数量: ").append(total);
            if (qty != null) sb.append(" / 批次总量 ").append(qty);
            sb.append("\n");
        }

        sb.append("\n请基于以上数据生成运输质量报告与处理建议。再次提醒: 你不得判定食品是否合格。\n");
        return sb.toString();
    }
}
