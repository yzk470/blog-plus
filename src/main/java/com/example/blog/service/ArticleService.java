package com.example.blog.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.blog.dto.ArticleSaveDTO;
import com.example.blog.vo.ArticleDetailVO;
import com.example.blog.vo.ArticleVO;

import java.util.List;

public interface ArticleService {

    ArticleVO create(Long userId, ArticleSaveDTO dto);

    ArticleVO update(Long userId, Long id, ArticleSaveDTO dto);

    void delete(Long userId, Long id);

    ArticleDetailVO detail(Long id);

    Page<ArticleVO> page(long page, long size, String sort, Long categoryId, Long tagId);

    Page<ArticleVO> search(String keyword, long page, long size);

    void like(Long userId, Long articleId);

    void unlike(Long userId, Long articleId);

    boolean isLiked(Long userId, Long articleId);

    List<ArticleVO> hotArticles(int limit);
}
