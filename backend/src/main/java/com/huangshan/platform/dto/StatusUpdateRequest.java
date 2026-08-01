package com.huangshan.platform.dto;

import lombok.Data;
import java.util.List;

@Data
public class StatusUpdateRequest {
    /** 目标状态：PENDING / APPROVED / HIDDEN */
    private String status;
    /** 批量操作时的评价 id 列表 */
    private List<Long> ids;
}
