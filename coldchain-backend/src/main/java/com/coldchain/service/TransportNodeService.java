package com.coldchain.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.coldchain.entity.TransportNode;
import com.coldchain.mapper.TransportNodeMapper;
import org.springframework.stereotype.Service;

@Service
public class TransportNodeService extends ServiceImpl<TransportNodeMapper, TransportNode> {
}
