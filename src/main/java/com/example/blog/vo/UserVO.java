package com.example.blog.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String email;
    private String avatar;
    private String bio;
    private Integer role;
    private Integer status;
    private LocalDateTime createTime;
}
