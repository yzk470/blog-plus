package com.example.blog.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.blog.common.PageResult;
import com.example.blog.common.Result;
import com.example.blog.dto.ArticleSaveDTO;
import com.example.blog.service.ArticleService;
import com.example.blog.vo.ArticleDetailVO;
import com.example.blog.vo.ArticleVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/articles")
@RequiredArgsConstructor
public class ArticleController {

    private final ArticleService articleService;

    @PostMapping
    public Result<ArticleVO> create(@RequestAttribute("userId") Long userId,
                                     @Valid @RequestBody ArticleSaveDTO dto) {
        ArticleVO vo = articleService.create(userId, dto);
        return Result.success("发布成功", vo);
    }

    @PutMapping("/{id}")
    public Result<ArticleVO> update(@RequestAttribute("userId") Long userId,
                                     @PathVariable Long id,
                                     @Valid @RequestBody ArticleSaveDTO dto) {
        ArticleVO vo = articleService.update(userId, id, dto);
        return Result.success("修改成功", vo);
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@RequestAttribute("userId") Long userId,
                            @PathVariable Long id) {
        articleService.delete(userId, id);
        return Result.success("删除成功");
    }

    @GetMapping("/{id}/detail")
    public Result<ArticleDetailVO> detail(@PathVariable Long id) {
        ArticleDetailVO vo = articleService.detail(id);
        return Result.success(vo);
    }

    @GetMapping
    public PageResult<ArticleVO> page(@RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "10") long size,
                                       @RequestParam(required = false) String sort,
                                       @RequestParam(required = false) Long categoryId,
                                       @RequestParam(required = false) Long tagId) {
        Page<ArticleVO> result = articleService.page(page, size, sort, categoryId, tagId);
        return PageResult.of(result.getRecords(), result.getTotal(), page, size);
    }

    @GetMapping("/search")
    public PageResult<ArticleVO> search(@RequestParam String keyword,
                                         @RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "10") long size) {
        Page<ArticleVO> result = articleService.search(keyword, page, size);
        return PageResult.of(result.getRecords(), result.getTotal(), page, size);
    }

    @PostMapping("/{id}/like")
    public Result<?> like(@RequestAttribute("userId") Long userId,
                          @PathVariable Long id) {
        articleService.like(userId, id);
        return Result.success("点赞成功");
    }

    @DeleteMapping("/{id}/like")
    public Result<?> unlike(@RequestAttribute("userId") Long userId,
                            @PathVariable Long id) {
        articleService.unlike(userId, id);
        return Result.success("取消点赞");
    }

    @GetMapping("/{id}/liked")
    public Result<Boolean> isLiked(@RequestAttribute("userId") Long userId,
                                   @PathVariable Long id) {
        return Result.success(articleService.isLiked(userId, id));
    }

    @GetMapping("/hot")
    public Result<List<ArticleVO>> hot(@RequestParam(defaultValue = "10") int limit) {
        return Result.success(articleService.hotArticles(limit));
    }
}
