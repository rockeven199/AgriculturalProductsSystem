package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.Vehicle;
import com.coldchain.mapper.VehicleMapper;
import org.springframework.stereotype.Service;

@Service
public class VehicleService extends ServiceImpl<VehicleMapper, Vehicle> {
}
