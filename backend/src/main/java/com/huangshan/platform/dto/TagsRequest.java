package com.huangshan.platform.dto;

import lombok.Data;
import java.util.List;

@Data
public class TagsRequest {
    private List<String> tags;
}
