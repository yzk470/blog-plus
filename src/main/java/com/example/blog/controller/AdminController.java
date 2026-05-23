package com.example.blog.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.blog.common.BusinessException;
import com.example.blog.common.PageResult;
import com.example.blog.common.Result;
import com.example.blog.service.CommentService;
import com.example.blog.service.UserService;
import com.example.blog.service.impl.ArticleServiceImpl;
import com.example.blog.vo.ArticleVO;
import com.example.blog.vo.DashboardVO;
import com.example.blog.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserService userService;
    private final ArticleServiceImpl articleServiceImpl;
    private final CommentService commentService;

    /** 校验管理员权限 */
    private void checkAdmin(Long userId) {
        var user = userService.getById(userId);
        if (user == null || user.getRole() != 1) {
            throw new BusinessException(403, "无管理员权限");
        }
    }

    // ====== Dashboard ======

    @GetMapping("/dashboard")
    public Result<DashboardVO> dashboard(@RequestAttribute("userId") Long userId) {
        checkAdmin(userId);
        DashboardVO vo = new DashboardVO();
        vo.setArticleCount(articleServiceImpl.countAll());
        vo.setCommentCount(commentService.countAll());
        vo.setTotalViewCount(articleServiceImpl.sumViews());
        vo.setUserCount(userService.countAll());
        return Result.success(vo);
    }

    // ====== User Management ======

    @GetMapping("/users")
    public PageResult<UserVO> userPage(@RequestAttribute("userId") Long userId,
                                        @RequestParam(defaultValue = "1") long page,
                                        @RequestParam(defaultValue = "10") long size) {
        checkAdmin(userId);
        Page<UserVO> result = userService.adminUserPage(page, size);
        return PageResult.of(result.getRecords(), result.getTotal(), page, size);
    }

    @PutMapping("/users/{id}/status")
    public Result<?> updateUserStatus(@RequestAttribute("userId") Long userId,
                                       @PathVariable Long id,
                                       @RequestBody Map<String, Integer> body) {
        checkAdmin(userId);
        userService.adminUpdateUserStatus(id, body.get("status"));
        return Result.success("操作成功");
    }

    // ====== Article Management ======

    @GetMapping("/articles")
    public PageResult<ArticleVO> articlePage(@RequestAttribute("userId") Long userId,
                                              @RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "10") long size) {
        checkAdmin(userId);
        Page<ArticleVO> result = articleServiceImpl.adminPage(page, size);
        return PageResult.of(result.getRecords(), result.getTotal(), page, size);
    }
}
