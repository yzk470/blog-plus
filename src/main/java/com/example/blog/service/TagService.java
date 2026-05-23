package com.example.blog.service;

import com.example.blog.entity.Tag;
import com.example.blog.vo.TagVO;

import java.util.List;

public interface TagService {

    Tag create(String name);

    void delete(Long id);

    List<TagVO> listWithCount();

    List<TagVO> hotTags(int limit);

    Tag getById(Long id);
}
