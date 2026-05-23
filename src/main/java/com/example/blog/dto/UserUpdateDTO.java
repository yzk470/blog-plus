package com.example.blog.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserUpdateDTO {

    @Size(max = 32, message = "昵称最长32位")
    private String nickname;

    private String avatar;

    @Size(max = 256, message = "简介最长256字")
    private String bio;
}
