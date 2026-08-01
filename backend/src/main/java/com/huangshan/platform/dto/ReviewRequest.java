package com.huangshan.platform.dto;

import lombok.Data;

@Data
public class ReviewRequest {
    private Long attractionId;
    private Long userId;
    private String username;
    /** 使用 Double 接收以便在 service 层显式拒绝小数评分 */
    private Double rating;
    private String content;
}
