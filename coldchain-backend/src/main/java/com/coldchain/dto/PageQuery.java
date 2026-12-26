package com.coldchain.dto;

import lombok.Data;

@Data
public class PageQuery {
    private int pageNum = 1;
    private int pageSize = 10;
    private String keyword;
}
