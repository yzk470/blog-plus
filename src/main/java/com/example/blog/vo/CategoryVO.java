package com.example.blog.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CategoryVO {

    private Long id;
    private String name;
    private String description;
    private Integer sort;
    private Long articleCount;
    private LocalDateTime createTime;
}
