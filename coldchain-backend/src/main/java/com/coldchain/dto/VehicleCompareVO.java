package com.coldchain.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class VehicleCompareVO {
    private String plateNo;
    private Integer overTempDuration;
    private Integer exceptionCount;
    private BigDecimal damageRate;
    private Integer taskCount;
}
