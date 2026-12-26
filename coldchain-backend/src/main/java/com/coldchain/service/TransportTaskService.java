package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.TransportTask;
import com.coldchain.mapper.TransportTaskMapper;
import org.springframework.stereotype.Service;

@Service
public class TransportTaskService extends ServiceImpl<TransportTaskMapper, TransportTask> {
}
