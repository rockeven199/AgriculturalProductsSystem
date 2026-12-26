package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transport_order")
public class TransportOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long batchId;
    private String shipper;
    private String consignee;
    private String originAddr;
    private String destAddr;
    private LocalDateTime expectedDeparture;
    private LocalDateTime expectedArrival;
    private String status;
    private LocalDateTime createdAt;
}
