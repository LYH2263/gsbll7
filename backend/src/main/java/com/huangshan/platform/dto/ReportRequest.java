package com.huangshan.platform.dto;

import lombok.Data;

@Data
public class ReportRequest {
    private String reporter;
    private String reason;
    private String detail;
}
