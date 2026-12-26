package com.coldchain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class SensorImportDTO {
    private Long taskId;
    private Long vehicleId;
    private Long batchId;
    private LocalDateTime recordedAt;
    private BigDecimal temperature;
    private BigDecimal humidity;
}
