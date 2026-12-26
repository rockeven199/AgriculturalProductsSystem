package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transport_task")
public class TransportTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskNo;
    private Long orderId;
    private Long vehicleId;
    private Long driverId;
    private LocalDateTime actualDeparture;
    private LocalDateTime actualArrival;
    private String status;
    private LocalDateTime createdAt;
}
