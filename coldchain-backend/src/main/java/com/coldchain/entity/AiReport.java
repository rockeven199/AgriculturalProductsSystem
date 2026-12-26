package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("ai_report")
public class AiReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String reportType;
    private String content;
    private String modelName;
    private LocalDateTime generatedAt;
}
