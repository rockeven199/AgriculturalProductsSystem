package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transport_node")
public class TransportNode {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private String nodeName;
    private String nodeType;
    private LocalDateTime arrivedAt;
    private LocalDateTime departedAt;
    private Integer durationMin;
    private String remark;
}
