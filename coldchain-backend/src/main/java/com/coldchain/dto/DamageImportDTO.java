package com.coldchain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DamageImportDTO {
    private Long taskId;
    private Long batchId;
    private String damageType;
    private BigDecimal damagedQty;
    private BigDecimal damageRate;
    private LocalDateTime recordedAt;
    private String description;
}
