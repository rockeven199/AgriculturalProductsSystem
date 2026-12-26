package com.coldchain.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.coldchain.cleanse.DataCleansingService;
import com.coldchain.common.BusinessException;
import com.coldchain.common.PageResult;
import com.coldchain.common.Result;
import com.coldchain.dto.CleansingSummary;
import com.coldchain.dto.DamageImportDTO;
import com.coldchain.dto.NodeImportDTO;
import com.coldchain.dto.SensorImportDTO;
import com.coldchain.entity.CargoDamage;
import com.coldchain.entity.SensorData;
import com.coldchain.entity.TransportNode;
import com.coldchain.service.CargoDamageService;
import com.coldchain.service.SensorDataService;
import com.coldchain.service.TransportNodeService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 数据导入与清洗 - 需求2
 * 支持: 传感器数据/运输节点/货损记录 三类数据导入,以及按任务执行数据清洗
 */
@RestController
@RequestMapping("/data")
@RequiredArgsConstructor
public class DataImportController {

    private final SensorDataService sensorDataService;
    private final TransportNodeService transportNodeService;
    private final CargoDamageService cargoDamageService;
    private final DataCleansingService dataCleansingService;
    private final ObjectMapper objectMapper;

    /**
     * 批量导入数据
     * type 取值: sensor / node / damage
     */
    @PostMapping("/import/{type}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Integer> importData(@PathVariable String type,
                                      @RequestBody List<Map<String, Object>> dataList) {
        if (dataList == null || dataList.isEmpty()) {
            return Result.success(0);
        }
        int count = switch (type) {
            case "sensor" -> importSensorData(toList(dataList, new TypeReference<List<SensorImportDTO>>() {}));
            case "node" -> importNodeData(toList(dataList, new TypeReference<List<NodeImportDTO>>() {}));
            case "damage" -> importDamageData(toList(dataList, new TypeReference<List<DamageImportDTO>>() {}));
            default -> throw new BusinessException("不支持的导入类型: " + type
                    + ", 请使用 sensor / node / damage");
        };
        return Result.success(count);
    }

    /**
     * 对指定任务执行数据清洗(时间对齐/去重/缺失值插值/异常值标记)
     */
    @PostMapping("/cleansing/{taskId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<CleansingSummary> cleansing(@PathVariable Long taskId) {
        return Result.success(dataCleansingService.cleansing(taskId));
    }

    /**
     * 分页查询传感器原始数据(可按任务/车辆/批次筛选)
     */
    @GetMapping("/sensor/page")
    public Result<PageResult<SensorData>> sensorPage(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) Long taskId,
            @RequestParam(required = false) Long vehicleId,
            @RequestParam(required = false) Long batchId) {
        Page<SensorData> p = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<SensorData> w = new LambdaQueryWrapper<>();
        w.eq(taskId != null, SensorData::getTaskId, taskId);
        w.eq(vehicleId != null, SensorData::getVehicleId, vehicleId);
        w.eq(batchId != null, SensorData::getBatchId, batchId);
        w.orderByAsc(SensorData::getRecordedAt);
        sensorDataService.page(p, w);
        return Result.success(PageResult.of(p.getTotal(), p.getRecords()));
    }

    // -------- 内部导入逻辑 --------

    private <T> List<T> toList(List<Map<String, Object>> raw, TypeReference<List<T>> ref) {
        try {
            return objectMapper.convertValue(raw, ref);
        } catch (Exception e) {
            throw new BusinessException("数据格式转换失败: " + e.getMessage());
        }
    }

    private int importSensorData(List<SensorImportDTO> list) {
        List<SensorData> entities = list.stream().map(dto -> {
            SensorData e = new SensorData();
            BeanUtils.copyProperties(dto, e);
            e.setIsOutlier(0);
            e.setIsMissingFilled(0);
            e.setDataQuality("RAW");
            return e;
        }).toList();
        sensorDataService.saveBatch(entities);
        return entities.size();
    }

    private int importNodeData(List<NodeImportDTO> list) {
        List<TransportNode> entities = list.stream().map(dto -> {
            TransportNode e = new TransportNode();
            BeanUtils.copyProperties(dto, e);
            return e;
        }).toList();
        transportNodeService.saveBatch(entities);
        return entities.size();
    }

    private int importDamageData(List<DamageImportDTO> list) {
        List<CargoDamage> entities = list.stream().map(dto -> {
            CargoDamage e = new CargoDamage();
            BeanUtils.copyProperties(dto, e);
            return e;
        }).toList();
        cargoDamageService.saveBatch(entities);
        return entities.size();
    }
}
