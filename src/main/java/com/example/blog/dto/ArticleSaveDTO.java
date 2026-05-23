package com.example.blog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ArticleSaveDTO {

    @NotBlank(message = "标题不能为空")
    @Size(max = 256, message = "标题最长256字")
    private String title;

    @NotBlank(message = "内容不能为空")
    private String content;

    private String summary;

    private String cover;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    private List<Long> tagIds;

    private Integer status;
}
