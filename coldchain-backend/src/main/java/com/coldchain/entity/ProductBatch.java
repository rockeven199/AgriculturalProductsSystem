package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("product_batch")
public class ProductBatch {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String batchNo;
    private String productName;
    private Long categoryId;
    private BigDecimal quantity;
    private String unit;
    private LocalDate productionDate;
    private String origin;
    private Integer shelfLifeDays;
    private String status;
    private LocalDateTime createdAt;
}
