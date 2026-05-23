package com.example.blog.controller;

import com.example.blog.common.Result;
import com.example.blog.entity.Category;
import com.example.blog.service.CategoryService;
import com.example.blog.vo.CategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @PostMapping
    public Result<Category> create(@RequestParam String name,
                                    @RequestParam(required = false) String description,
                                    @RequestParam(required = false) Integer sort) {
        return Result.success(categoryService.create(name, description, sort));
    }

    @PutMapping("/{id}")
    public Result<Category> update(@PathVariable Long id,
                                    @RequestParam(required = false) String name,
                                    @RequestParam(required = false) String description,
                                    @RequestParam(required = false) Integer sort) {
        return Result.success(categoryService.update(id, name, description, sort));
    }

    @DeleteMapping("/{id}")
    public Result<?> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return Result.success("删除成功");
    }

    @GetMapping
    public Result<List<CategoryVO>> list() {
        return Result.success(categoryService.listWithCount());
    }

    @GetMapping("/{id}")
    public Result<Category> getById(@PathVariable Long id) {
        return Result.success(categoryService.getById(id));
    }
}
