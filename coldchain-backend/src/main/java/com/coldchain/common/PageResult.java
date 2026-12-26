package com.coldchain.common;

import lombok.Data;

import java.util.List;

@Data
public class PageResult<T> {
    private long total;
    private List<T> records;

    public static <T> PageResult<T> of(long total, List<T> records) {
        PageResult<T> r = new PageResult<>();
        r.total = total;
        r.records = records;
        return r;
    }
}
