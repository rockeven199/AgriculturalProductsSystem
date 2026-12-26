package com.coldchain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("cargo_damage")
public class CargoDamage {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long taskId;
    private Long batchId;
    private String damageType;
    private BigDecimal damagedQty;
    private BigDecimal damageRate;
    private LocalDateTime recordedAt;
    private String description;
}
