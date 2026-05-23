package com.example.blog.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ArticleVO {

    private Long id;
    private String title;
    private String summary;
    private String cover;
    private Long categoryId;
    private String categoryName;
    private Long userId;
    private String nickname;
    private String avatar;
    private Long viewCount;
    private Long likeCount;
    private Long commentCount;
    private Integer status;
    private List<String> tags;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
