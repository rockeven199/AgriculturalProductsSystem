package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.Driver;
import com.coldchain.mapper.DriverMapper;
import org.springframework.stereotype.Service;

@Service
public class DriverService extends ServiceImpl<DriverMapper, Driver> {
}
