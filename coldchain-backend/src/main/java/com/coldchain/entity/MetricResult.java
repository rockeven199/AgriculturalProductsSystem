package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("metric_result")
public class MetricResult {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Integer overTempDuration;
    private BigDecimal tempFluctuation;
    private Integer transportDuration;
    private Integer exceptionCount;
    private BigDecimal damageRate;
    private LocalDateTime calculatedAt;
}
