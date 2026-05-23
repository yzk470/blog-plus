package com.example.blog.service;

import com.example.blog.entity.Category;
import com.example.blog.vo.CategoryVO;

import java.util.List;

public interface CategoryService {

    Category create(String name, String description, Integer sort);

    Category update(Long id, String name, String description, Integer sort);

    void delete(Long id);

    List<CategoryVO> listWithCount();

    Category getById(Long id);
}
