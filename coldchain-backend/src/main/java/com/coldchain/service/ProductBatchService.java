package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.ProductBatch;
import com.coldchain.mapper.ProductBatchMapper;
import org.springframework.stereotype.Service;

@Service
public class ProductBatchService extends ServiceImpl<ProductBatchMapper, ProductBatch> {
}
