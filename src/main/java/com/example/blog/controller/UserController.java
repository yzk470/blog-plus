package com.example.blog.controller;

import com.example.blog.common.Result;
import com.example.blog.dto.PasswordDTO;
import com.example.blog.dto.UserUpdateDTO;
import com.example.blog.service.UserService;
import com.example.blog.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/info")
    public Result<UserVO> info(@RequestAttribute("userId") Long userId) {
        UserVO vo = userService.getCurrentUser(userId);
        return Result.success(vo);
    }

    @PutMapping("/info")
    public Result<?> updateInfo(@RequestAttribute("userId") Long userId,
                                 @Valid @RequestBody UserUpdateDTO dto) {
        userService.updateInfo(userId, dto);
        return Result.success("修改成功");
    }

    @PutMapping("/password")
    public Result<?> updatePassword(@RequestAttribute("userId") Long userId,
                                     @Valid @RequestBody PasswordDTO dto) {
        userService.updatePassword(userId, dto);
        return Result.success("密码修改成功，请重新登录");
    }
}
