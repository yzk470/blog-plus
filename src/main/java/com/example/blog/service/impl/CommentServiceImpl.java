package com.example.blog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.blog.common.BusinessException;
import com.example.blog.dto.CommentDTO;
import com.example.blog.entity.Article;
import com.example.blog.entity.Comment;
import com.example.blog.entity.User;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.CommentMapper;
import com.example.blog.service.CommentService;
import com.example.blog.service.UserService;
import com.example.blog.vo.CommentVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private final CommentMapper commentMapper;
    private final ArticleMapper articleMapper;
    private final UserService userService;

    @Override
    @Transactional
    @CacheEvict(value = "comments", key = "#dto.articleId")
    public CommentVO create(Long userId, CommentDTO dto) {
        log.info("发布评论: userId={}, articleId={}", userId, dto.getArticleId());

        Article article = articleMapper.selectById(dto.getArticleId());
        if (article == null || article.getStatus() == 0) {
            throw new BusinessException("文章不存在");
        }

        Comment comment = new Comment();
        comment.setArticleId(dto.getArticleId());
        comment.setUserId(userId);
        comment.setContent(dto.getContent());
        comment.setParentId(dto.getParentId());
        comment.setReplyToId(dto.getReplyToId());
        commentMapper.insert(comment);

        // 更新文章评论数
        articleMapper.incrCommentCount(dto.getArticleId());

        log.info("评论发布成功: commentId={}, articleId={}", comment.getId(), dto.getArticleId());
        return toVO(comment);
    }

    @Override
    @Transactional
    @CacheEvict(value = "comments", allEntries = true)
    public void delete(Long userId, Long commentId) {
        log.info("删除评论: userId={}, commentId={}", userId, commentId);
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        User user = userService.getById(userId);
        if (user == null || (!comment.getUserId().equals(userId) && user.getRole() != 1)) {
            throw new BusinessException(403, "无权删除此评论");
        }

        commentMapper.deleteById(commentId);
        articleMapper.decrCommentCount(comment.getArticleId());
        log.info("评论删除成功: commentId={}", commentId);
    }

    @Override
    @Cacheable(value = "comments", key = "#articleId")
    public List<CommentVO> listByArticle(Long articleId) {
        List<Comment> comments = commentMapper.selectList(
                new LambdaQueryWrapper<Comment>()
                        .eq(Comment::getArticleId, articleId)
                        .orderByAsc(Comment::getCreateTime)
        );

        // Build tree structure
        Map<Long, List<Comment>> parentMap = comments.stream()
                .collect(Collectors.groupingBy(c -> c.getParentId() == null ? 0L : c.getParentId()));

        List<CommentVO> roots = new ArrayList<>();
        for (Comment comment : parentMap.getOrDefault(0L, List.of())) {
            CommentVO vo = toVO(comment);
            vo.setReplies(buildReplies(comment.getId(), parentMap));
            roots.add(vo);
        }
        return roots;
    }

    @Override
    @Transactional
    @CacheEvict(value = "comments", allEntries = true)
    public void like(Long commentId) {
        log.info("点赞评论: commentId={}", commentId);
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException("评论不存在");
        }
        commentMapper.incrLikeCount(commentId);
        log.info("评论点赞成功: commentId={}", commentId);
    }

    private List<CommentVO> buildReplies(Long parentId, Map<Long, List<Comment>> parentMap) {
        List<CommentVO> replies = new ArrayList<>();
        for (Comment comment : parentMap.getOrDefault(parentId, List.of())) {
            CommentVO vo = toVO(comment);
            vo.setReplies(buildReplies(comment.getId(), parentMap));
            replies.add(vo);
        }
        return replies;
    }

    private CommentVO toVO(Comment comment) {
        CommentVO vo = new CommentVO();
        BeanUtil.copyProperties(comment, vo);

        User user = userService.getById(comment.getUserId());
        if (user != null) {
            vo.setNickname(user.getNickname());
            vo.setAvatar(user.getAvatar());
            vo.setUserRole(user.getRole());
        }

        if (comment.getReplyToId() != null) {
            User replyTo = userService.getById(comment.getReplyToId());
            if (replyTo != null) {
                vo.setReplyToNickname(replyTo.getNickname());
            }
        }

        return vo;
    }

    @Override
    public long countAll() {
        return commentMapper.countAll();
    }
}
