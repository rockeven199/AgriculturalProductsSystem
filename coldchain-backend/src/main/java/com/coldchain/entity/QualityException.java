package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("quality_exception")
public class QualityException {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long batchId;
    private String exceptionType;
    private String severity;
    private LocalDateTime occurredAt;
    private String description;
    private Integer handled;
    private String handleRemark;
    private LocalDateTime createdAt;
}
