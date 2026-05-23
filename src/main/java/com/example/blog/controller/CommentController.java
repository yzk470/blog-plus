package com.example.blog.controller;

import com.example.blog.common.Result;
import com.example.blog.dto.CommentDTO;
import com.example.blog.service.CommentService;
import com.example.blog.vo.CommentVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @PostMapping
    public Result<CommentVO> create(@RequestAttribute("userId") Long userId,
                                     @Valid @RequestBody CommentDTO dto) {
        return Result.success(commentService.create(userId, dto));
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@RequestAttribute("userId") Long userId,
                            @PathVariable Long id) {
        commentService.delete(userId, id);
        return Result.success("删除成功");
    }

    @GetMapping("/article/{articleId}")
    public Result<List<CommentVO>> listByArticle(@PathVariable Long articleId) {
        return Result.success(commentService.listByArticle(articleId));
    }

    @PostMapping("/{id}/like")
    public Result<?> like(@PathVariable Long id) {
        commentService.like(id);
        return Result.success("点赞成功");
    }
}
