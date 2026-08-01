package com.huangshan.platform.dto;

import lombok.Data;
import java.util.List;

@Data
public class FeaturedRequest {
    private Boolean featured;
    private Integer weight;
    /** 展示位：detail 景点详情精华区 / home 首页口碑轮播 */
    private List<String> slots;
}
