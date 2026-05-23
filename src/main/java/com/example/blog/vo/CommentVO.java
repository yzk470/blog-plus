package com.example.blog.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class CommentVO {

    private Long id;
    private Long articleId;
    private Long userId;
    private String nickname;
    private String avatar;
    private Integer userRole;
    private String content;
    private Long likeCount;
    private Long parentId;
    private Long replyToId;
    private String replyToNickname;
    private List<CommentVO> replies;
    private LocalDateTime createTime;
}
