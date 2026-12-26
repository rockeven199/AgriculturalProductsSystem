package com.coldchain.dto;

import lombok.Data;

@Data
public class CleansingSummary {
    private Long taskId;
    private int rawCount;
    private int duplicateRemoved;
    private int missingFilled;
    private int outlierMarked;
    private int alignedCount;

    public int duplicateRemoved() { return duplicateRemoved; }
}
