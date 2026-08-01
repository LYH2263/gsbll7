package com.huangshan.platform.dto;

import java.util.List;

public class ReviewRequest {
    private Long attractionId;
    private String attractionName;
    private String attractionImage;
    private String username;
    private String userAvatar;
    private String orderNo;
    private Integer rating;
    private String content;
    private List<String> tags;

    public Long getAttractionId() { return attractionId; }
    public void setAttractionId(Long attractionId) { this.attractionId = attractionId; }
    public String getAttractionName() { return attractionName; }
    public void setAttractionName(String attractionName) { this.attractionName = attractionName; }
    public String getAttractionImage() { return attractionImage; }
    public void setAttractionImage(String attractionImage) { this.attractionImage = attractionImage; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getUserAvatar() { return userAvatar; }
    public void setUserAvatar(String userAvatar) { this.userAvatar = userAvatar; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
}
