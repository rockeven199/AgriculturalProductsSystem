package com.coldchain.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class TempCurveVO {
    private String taskNo;
    private String batchNo;
    private String productName;
    private BigDecimal minThreshold;
    private BigDecimal maxThreshold;
    private List<CurvePoint> points;

    @Data
    public static class CurvePoint {
        private LocalDateTime time;
        private BigDecimal temperature;
        private BigDecimal humidity;
        private Boolean outlier;
        private Boolean filled;
    }
}
