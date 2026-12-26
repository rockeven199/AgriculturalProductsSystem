package com.coldchain.ai;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.coldchain.common.BusinessException;
import com.coldchain.config.OllamaProperties;
import com.coldchain.entity.AiReport;
import com.coldchain.entity.TransportTask;
import com.coldchain.mapper.AiReportMapper;
import com.coldchain.service.TransportTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * AI 报告生成服务 - 需求5
 * 编排: 汇总数据 → 构造提示词 → 调用 Ollama → 落库。
 * Ollama 不可用时返回降级提示, 不阻塞其他功能。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OllamaReportService {

    private final OllamaClient ollamaClient;
    private final PromptBuilder promptBuilder;
    private final AiReportMapper aiReportMapper;
    private final TransportTaskService taskService;
    private final OllamaProperties ollamaProperties;

    /**
     * 生成指定任务的运输质量报告。
     */
    public AiReport generate(Long taskId) {
        TransportTask task = taskService.getById(taskId);
        if (task == null) {
            throw new BusinessException("运输任务不存在: " + taskId);
        }

        String systemPrompt = promptBuilder.systemPrompt();
        String userPrompt = promptBuilder.userPrompt(taskId);

        String content;
        String modelName = ollamaProperties.getModel();

        if (!ollamaClient.isAvailable()) {
            log.warn("Ollama 服务不可用, 返回降级报告提示。baseUrl={}", ollamaProperties.getBaseUrl());
            content = "【降级提示】本地 Ollama 服务(" + ollamaProperties.getBaseUrl()
                    + ")当前不可用, 无法调用大模型生成归纳报告。\n\n"
                    + "请确认:\n"
                    + "1. 已安装并启动 Ollama(默认端口 11434);\n"
                    + "2. 已拉取模型 " + modelName + "(可执行 `ollama pull " + modelName + "`);\n"
                    + "3. application.yml 中 coldchain.ollama.base-url 配置正确。\n\n"
                    + "以下为本次运输的关键数据摘要(供人工分析):\n"
                    + userPrompt;
            modelName = modelName + "(不可用-降级)";
        } else {
            content = ollamaClient.chat(systemPrompt, userPrompt);
            if (content == null || content.isBlank()) {
                content = "【调用失败】Ollama 调用未返回有效内容, 请检查模型 "
                        + modelName + " 是否已正确拉取。";
            }
        }

        // 落库(保留历史, 每次生成一条新记录)
        AiReport report = new AiReport();
        report.setTaskId(taskId);
        report.setReportType("TRANSPORT_QUALITY");
        report.setContent(content);
        report.setModelName(modelName);
        report.setGeneratedAt(LocalDateTime.now());
        aiReportMapper.insert(report);

        log.info("任务{} AI报告生成完成, reportId={}", taskId, report.getId());
        return report;
    }

    /**
     * 查询任务最新 AI 报告
     */
    public AiReport getLatestByTaskId(Long taskId) {
        return aiReportMapper.selectOne(new LambdaQueryWrapper<AiReport>()
                .eq(AiReport::getTaskId, taskId)
                .orderByDesc(AiReport::getGeneratedAt)
                .last("LIMIT 1"));
    }

    /**
     * 列出全部报告(按生成时间倒序)
     */
    public java.util.List<AiReport> list() {
        return aiReportMapper.selectList(new LambdaQueryWrapper<AiReport>()
                .orderByDesc(AiReport::getGeneratedAt));
    }
}
