package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.ProductCategory;
import com.coldchain.mapper.ProductCategoryMapper;
import org.springframework.stereotype.Service;

@Service
public class ProductCategoryService extends ServiceImpl<ProductCategoryMapper, ProductCategory> {
}
