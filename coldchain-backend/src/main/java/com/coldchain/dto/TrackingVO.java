package com.coldchain.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class TrackingVO {
    private String batchNo;
    private String productName;
    private String batchStatus;
    private List<TaskTimeline> tasks;

    @Data
    public static class TaskTimeline {
        private String taskNo;
        private String plateNo;
        private String driverName;
        private LocalDateTime actualDeparture;
        private LocalDateTime actualArrival;
        private String status;
        private List<NodeItem> nodes;
        private MetricSummary metric;
    }

    @Data
    public static class NodeItem {
        private String nodeName;
        private String nodeType;
        private LocalDateTime arrivedAt;
        private LocalDateTime departedAt;
        private Integer durationMin;
        private String remark;
    }

    @Data
    public static class MetricSummary {
        private Integer overTempDuration;
        private java.math.BigDecimal tempFluctuation;
        private Integer transportDuration;
        private Integer exceptionCount;
        private java.math.BigDecimal damageRate;
    }
}
