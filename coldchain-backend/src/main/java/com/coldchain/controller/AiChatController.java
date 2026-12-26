package com.coldchain.controller;

import com.coldchain.ai.OllamaClient;
import com.coldchain.ai.PromptBuilder;
import com.coldchain.common.BusinessException;
import com.coldchain.common.Result;
import com.coldchain.config.OllamaProperties;
import com.coldchain.entity.*;
import com.coldchain.mapper.MetricResultMapper;
import com.coldchain.service.*;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 智能问答 - 概览页悬浮窗
 * 用户可基于数据库已有内容自由提问, 后端汇总数据后调用 Ollama 生成回答。
 */
@Slf4j
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiChatController {

    private final OllamaClient ollamaClient;
    private final OllamaProperties ollamaProperties;
    private final ProductBatchService batchService;
    private final TransportTaskService taskService;
    private final TransportOrderService orderService;
    private final VehicleService vehicleService;
    private final DriverService driverService;
    private final QualityExceptionService exceptionService;
    private final CargoDamageService damageService;
    private final SensorDataService sensorDataService;
    private final MetricResultMapper metricResultMapper;

    @PostMapping("/chat")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<String> chat(@RequestBody Map<String, String> body) {
        String question = body.get("question");
        if (question == null || question.isBlank()) {
            throw new BusinessException("问题不能为空");
        }

        String context = buildContext();
        String systemPrompt = buildSystemPrompt(context);

        String answer;
        if (!ollamaClient.isAvailable()) {
            answer = "AI 服务当前不可用（Ollama 未启动）。请确认 Ollama 已运行并拉取了模型 "
                    + ollamaProperties.getModel() + "。\n\n以下是数据库摘要供参考:\n" + context;
        } else {
            answer = ollamaClient.chat(systemPrompt, question);
            if (answer == null || answer.isBlank()) {
                answer = "AI 未能生成有效回答, 请稍后重试。";
            }
        }
        return Result.success(answer);
    }

    /**
     * 可选模型列表(含后端默认模型)
     */
    @GetMapping("/models")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Map<String, Object>> models() {
        List<String> available = new ArrayList<>(ollamaClient.listModels());
        String defaultModel = ollamaProperties.getModel();
        List<String> models = available.isEmpty() ? List.of(defaultModel) : available;
        Map<String, Object> data = Map.of(
                "models", models,
                "defaultModel", models.contains(defaultModel) ? defaultModel : models.get(0)
        );
        return Result.success(data);
    }

    /**
     * 流式问答：以 SSE 推送思考过程(thinking)与回答内容(content)
     */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public SseEmitter chatStream(@RequestBody Map<String, Object> body) {
        String question = body.get("question") == null ? "" : String.valueOf(body.get("question"));
        if (question.isBlank()) {
            throw new BusinessException("问题不能为空");
        }
        String model = body.get("model") == null || String.valueOf(body.get("model")).isBlank()
                ? ollamaProperties.getModel() : String.valueOf(body.get("model"));
        List<Map<String, String>> history = parseHistory(body.get("history"));
        String systemPrompt = buildSystemPrompt(buildContext());

        SseEmitter emitter = new SseEmitter((long) ollamaProperties.getTimeoutSeconds() * 1000 + 5000);
        if (!ollamaClient.isAvailable()) {
            sendEvent(emitter, "error", Map.of("message",
                    "AI 服务当前不可用（Ollama 未启动）。请确认 Ollama 已运行并拉取了模型 " + model + "。"));
            emitter.complete();
            return emitter;
        }

        new Thread(() -> {
            try {
                ollamaClient.chatStream(systemPrompt, question, history, model,
                        delta -> sendEvent(emitter, "thinking", Map.of("text", delta)),
                        delta -> sendEvent(emitter, "content", Map.of("text", delta)));
                sendEvent(emitter, "done", Map.of("model", model));
                emitter.complete();
            } catch (Exception e) {
                log.error("流式问答失败(model={}): {}", model, e.getMessage());
                sendEvent(emitter, "error", Map.of("message", "AI 调用失败: " + e.getMessage()));
                emitter.complete();
            }
        }, "ai-chat-stream").start();

        return emitter;
    }

    private void sendEvent(SseEmitter emitter, String name, Map<String, Object> data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            log.warn("SSE 推送失败({}): {}", name, e.getMessage());
        }
    }

    /** 解析并截取最近若干轮历史对话 */
    private List<Map<String, String>> parseHistory(Object raw) {
        List<Map<String, String>> history = new ArrayList<>();
        if (!(raw instanceof List<?> list)) {
            return history;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                continue;
            }
            String role = m.get("role") == null ? "" : String.valueOf(m.get("role"));
            String content = m.get("content") == null ? "" : String.valueOf(m.get("content"));
            if (content.isBlank() || (!"user".equals(role) && !"assistant".equals(role))) {
                continue;
            }
            history.add(Map.of("role", role, "content", content));
        }
        if (history.size() > 8) {
            return new ArrayList<>(history.subList(history.size() - 8, history.size()));
        }
        return history;
    }

    private String buildSystemPrompt(String context) {
        return """
                你是冷链运输质量分析系统的智能助手。用户会基于系统中的数据提问, 请根据下方提供的数据库摘要数据回答。
                如果数据不足以回答, 请明确说明缺少哪些信息。
                回答使用中文, 简洁清晰。

                【当前数据库摘要】
                """ + context;
    }

    /** 汇总数据库核心表的数据摘要 */
    private String buildContext() {
        StringBuilder sb = new StringBuilder();

        // 批次
        long batchCount = batchService.count();
        List<ProductBatch> batches = batchService.list(new LambdaQueryWrapper<ProductBatch>()
                .orderByDesc(ProductBatch::getId).last("LIMIT 5"));
        sb.append("批次总数: ").append(batchCount).append("\n");
        sb.append("近期批次:\n");
        for (ProductBatch b : batches) {
            sb.append("  - ").append(b.getBatchNo()).append(" 产品=").append(b.getProductName())
                    .append(" 数量=").append(b.getQuantity()).append(b.getUnit())
                    .append(" 状态=").append(b.getStatus()).append("\n");
        }

        // 运输任务
        long taskCount = taskService.count();
        List<TransportTask> tasks = taskService.list(new LambdaQueryWrapper<TransportTask>()
                .orderByDesc(TransportTask::getId).last("LIMIT 5"));
        sb.append("\n运输任务总数: ").append(taskCount).append("\n");
        sb.append("近期任务:\n");
        for (TransportTask t : tasks) {
            sb.append("  - ").append(t.getTaskNo()).append(" 状态=").append(t.getStatus());
            if (t.getActualDeparture() != null) sb.append(" 发车=").append(t.getActualDeparture());
            if (t.getActualArrival() != null) sb.append(" 到达=").append(t.getActualArrival());
            sb.append("\n");
        }

        // 车辆
        long vehicleCount = vehicleService.count();
        sb.append("\n车辆总数: ").append(vehicleCount).append("\n");

        // 司机
        long driverCount = driverService.count();
        sb.append("司机总数: ").append(driverCount).append("\n");

        // 质量异常
        long exCount = exceptionService.count();
        long unhandled = exceptionService.count(new LambdaQueryWrapper<QualityException>()
                .eq(QualityException::getHandled, 0));
        sb.append("\n质量异常总数: ").append(exCount).append(" (未处理: ").append(unhandled).append(")\n");
        List<QualityException> recentEx = exceptionService.list(new LambdaQueryWrapper<QualityException>()
                .orderByDesc(QualityException::getId).last("LIMIT 5"));
        for (QualityException e : recentEx) {
            sb.append("  - ").append(e.getExceptionType()).append("[").append(e.getSeverity()).append("]")
                    .append(" ").append(e.getDescription()).append("\n");
        }

        // 货损
        long dmgCount = damageService.count();
        sb.append("\n货损记录数: ").append(dmgCount).append("\n");

        // 指标
        List<MetricResult> metrics = metricResultMapper.selectList(new LambdaQueryWrapper<MetricResult>()
                .orderByDesc(MetricResult::getId).last("LIMIT 5"));
        sb.append("\n已计算指标的任务数: ").append(metrics.size()).append("\n");
        for (MetricResult m : metrics) {
            sb.append("  - 任务ID=").append(m.getTaskId())
                    .append(" 超温时长=").append(m.getOverTempDuration()).append("分钟")
                    .append(" 货损率=").append(m.getDamageRate()).append("%")
                    .append(" 异常数=").append(m.getExceptionCount()).append("\n");
        }

        // 传感器数据
        long sensorCount = sensorDataService.count();
        sb.append("\n传感器数据总条数: ").append(sensorCount).append("\n");

        return sb.toString();
    }
}
