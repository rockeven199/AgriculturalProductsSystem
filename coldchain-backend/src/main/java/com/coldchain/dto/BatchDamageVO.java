package com.coldchain.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class BatchDamageVO {
    private String batchNo;
    private String productName;
    private BigDecimal totalQty;
    private BigDecimal damagedQty;
    private BigDecimal damageRate;
}
