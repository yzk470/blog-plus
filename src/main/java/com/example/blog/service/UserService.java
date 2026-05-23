package com.example.blog.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.blog.dto.*;
import com.example.blog.entity.User;
import com.example.blog.vo.LoginVO;
import com.example.blog.vo.UserVO;

public interface UserService {

    void register(RegisterDTO dto);

    LoginVO login(LoginDTO dto);

    void logout(Long userId);

    UserVO getCurrentUser(Long userId);

    void updateInfo(Long userId, UserUpdateDTO dto);

    void updatePassword(Long userId, PasswordDTO dto);

    User getById(Long id);

    Page<UserVO> adminUserPage(long page, long size);

    void adminUpdateUserStatus(Long id, Integer status);

    long countAll();
}
