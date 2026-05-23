package com.example.blog.service;

import com.example.blog.dto.CommentDTO;
import com.example.blog.vo.CommentVO;

import java.util.List;

public interface CommentService {

    CommentVO create(Long userId, CommentDTO dto);

    void delete(Long userId, Long commentId);

    List<CommentVO> listByArticle(Long articleId);

    void like(Long commentId);

    long countAll();
}
