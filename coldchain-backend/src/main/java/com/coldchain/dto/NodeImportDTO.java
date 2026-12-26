package com.coldchain.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NodeImportDTO {
    private Long taskId;
    private String nodeName;
    private String nodeType;
    private LocalDateTime arrivedAt;
    private LocalDateTime departedAt;
    private Integer durationMin;
    private String remark;
}
