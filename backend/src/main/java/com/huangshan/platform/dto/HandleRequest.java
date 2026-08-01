package com.huangshan.platform.dto;

import lombok.Data;

@Data
public class HandleRequest {
    private String assignee;
    private String note;
    /** 处理状态：TODO / DOING / DONE */
    private String handleStatus;
    /** 是否联动隐藏该评价（与第 2 轮隐藏能力打通） */
    private Boolean alsoHide;
}
