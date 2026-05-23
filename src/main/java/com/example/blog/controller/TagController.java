package com.example.blog.controller;

import com.example.blog.common.Result;
import com.example.blog.entity.Tag;
import com.example.blog.service.TagService;
import com.example.blog.vo.TagVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService tagService;

    @PostMapping
    public Result<Tag> create(@RequestParam String name) {
        return Result.success(tagService.create(name));
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        tagService.delete(id);
        return Result.success("删除成功");
    }

    @GetMapping
    public Result<List<TagVO>> list() {
        return Result.success(tagService.listWithCount());
    }

    @GetMapping("/hot")
    public Result<List<TagVO>> hot(@RequestParam(defaultValue = "20") int limit) {
        return Result.success(tagService.hotTags(limit));
    }

    @GetMapping("/{id}")
    public Result<Tag> getById(@PathVariable Long id) {
        return Result.success(tagService.getById(id));
    }
}
