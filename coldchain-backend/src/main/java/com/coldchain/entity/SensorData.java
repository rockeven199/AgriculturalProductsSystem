package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sensor_data")
public class SensorData {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long vehicleId;
    private Long batchId;
    private LocalDateTime recordedAt;
    private BigDecimal temperature;
    private BigDecimal humidity;
    private Integer isOutlier;
    private Integer isMissingFilled;
    private String dataQuality;
}
