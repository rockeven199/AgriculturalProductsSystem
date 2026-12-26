package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.SensorData;
import com.coldchain.mapper.SensorDataMapper;
import org.springframework.stereotype.Service;

@Service
public class SensorDataService extends ServiceImpl<SensorDataMapper, SensorData> {
}
