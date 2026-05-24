package com.example.blog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.blog.common.BusinessException;
import com.example.blog.dto.ArticleSaveDTO;
import com.example.blog.entity.*;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.ArticleTagMapper;
import com.example.blog.mapper.CategoryMapper;
import com.example.blog.mapper.CommentMapper;
import com.example.blog.mapper.TagMapper;
import com.example.blog.service.ArticleService;
import com.example.blog.service.UserService;
import com.example.blog.util.RedisUtil;
import com.example.blog.vo.ArticleDetailVO;
import com.example.blog.vo.ArticleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleServiceImpl implements ArticleService {

    private final ArticleMapper articleMapper;
    private final ArticleTagMapper articleTagMapper;
    private final CommentMapper commentMapper;
    private final CategoryMapper categoryMapper;
    private final TagMapper tagMapper;
    private final UserService userService;
    private final RedisUtil redisUtil;

    private static final String HOT_ARTICLES_KEY = "hot_articles";
    private static final String ARTICLE_VIEW_KEY = "article_view:";
    private static final String ARTICLE_LIKE_KEY = "article_like:";

    @Override
    @Transactional
    @CacheEvict(value = {"articles", "hotArticles"}, allEntries = true)
    public ArticleVO create(Long userId, ArticleSaveDTO dto) {
        log.info("发布文章: userId={}, title={}", userId, dto.getTitle());

        User user = userService.getById(userId);
        if (user == null || user.getRole() != 1) {
            throw new BusinessException(403, "仅管理员可发布文章");
        }

        Article article = new Article();
        article.setTitle(dto.getTitle());
        article.setContent(dto.getContent());
        article.setSummary(dto.getSummary());
        article.setCover(dto.getCover());
        article.setCategoryId(dto.getCategoryId());
        article.setUserId(userId);
        article.setStatus(dto.getStatus() != null ? dto.getStatus() : 1);
        articleMapper.insert(article);

        // 保存标签关联
        if (dto.getTagIds() != null && !dto.getTagIds().isEmpty()) {
            List<ArticleTag> articleTags = dto.getTagIds().stream().map(tagId -> {
                ArticleTag at = new ArticleTag();
                at.setArticleId(article.getId());
                at.setTagId(tagId);
                return at;
            }).toList();
            articleTagMapper.insert(articleTags);
        }

        log.info("文章发布成功: articleId={}, title={}", article.getId(), article.getTitle());
        redisUtil.delete(HOT_ARTICLES_KEY);
        return toVO(article, tagIdsToNames(dto.getTagIds()));
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.Caching(evict = {
            @CacheEvict(value = {"articles", "hotArticles"}, allEntries = true),
            @CacheEvict(value = "articleDetail", key = "#id")
    })
    public ArticleVO update(Long userId, Long id, ArticleSaveDTO dto) {
        log.info("修改文章: userId={}, articleId={}", userId, id);

        Article article = articleMapper.selectById(id);
        if (article == null) {
            throw new BusinessException("文章不存在");
        }
        if (!article.getUserId().equals(userId)) {
            throw new BusinessException(403, "只能修改自己的文章");
        }

        article.setTitle(dto.getTitle());
        article.setContent(dto.getContent());
        article.setSummary(dto.getSummary());
        article.setCover(dto.getCover());
        article.setCategoryId(dto.getCategoryId());
        if (dto.getStatus() != null) article.setStatus(dto.getStatus());
        articleMapper.updateById(article);

        // 更新标签关联
        if (dto.getTagIds() != null) {
            articleTagMapper.delete(new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getArticleId, id));
            if (!dto.getTagIds().isEmpty()) {
                List<ArticleTag> articleTags = dto.getTagIds().stream().map(tagId -> {
                    ArticleTag at = new ArticleTag();
                    at.setArticleId(id);
                    at.setTagId(tagId);
                    return at;
                }).toList();
                articleTagMapper.insert(articleTags);
            }
        }

        log.info("文章修改成功: articleId={}", id);
        redisUtil.delete(HOT_ARTICLES_KEY);
        return toVO(article, tagIdsToNames(dto.getTagIds()));
    }

    @Override
    @Transactional
    @org.springframework.cache.annotation.Caching(evict = {
            @CacheEvict(value = {"articles", "hotArticles"}, allEntries = true),
            @CacheEvict(value = "articleDetail", key = "#id"),
            @CacheEvict(value = "comments", key = "#id")
    })
    public void delete(Long userId, Long id) {
        log.info("删除文章: userId={}, articleId={}", userId, id);
        Article article = articleMapper.selectById(id);
        if (article == null) {
            throw new BusinessException("文章不存在");
        }
        if (!article.getUserId().equals(userId)) {
            User user = userService.getById(userId);
            if (user == null || user.getRole() != 1) {
                throw new BusinessException(403, "只能删除自己的文章");
            }
        }
        commentMapper.delete(new LambdaQueryWrapper<Comment>().eq(Comment::getArticleId, id));
        articleMapper.deleteById(id);
        articleTagMapper.delete(new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getArticleId, id));
        redisUtil.delete(HOT_ARTICLES_KEY);
        log.info("文章删除成功: articleId={}", id);
    }

    @Override
    @Cacheable(value = "articleDetail", key = "#id", unless = "#result == null")
    public ArticleDetailVO detail(Long id) {
        log.info("查看文章详情: articleId={}", id);
        Article article = articleMapper.selectById(id);
        if (article == null || article.getStatus() == 0) {
            throw new BusinessException("文章不存在");
        }

        // 阅读量+1（使用Redis防刷）
        String viewKey = ARTICLE_VIEW_KEY + id;
        Long viewCount = redisUtil.get(viewKey, Long.class);
        if (viewCount == null) {
            viewCount = article.getViewCount();
            redisUtil.set(viewKey, viewCount);
        }
        redisUtil.incr(viewKey, 1);
        articleMapper.incrViewCount(id);

        ArticleDetailVO vo = new ArticleDetailVO();
        BeanUtil.copyProperties(toVO(article, getTagNames(id)), vo);
        vo.setContent(article.getContent());

        // 更新热门文章缓存
        redisUtil.zIncrBy(HOT_ARTICLES_KEY, String.valueOf(id), 1);

        return vo;
    }

    @Override
    @Cacheable(value = "articles", key = "#page+'-'+#size+'-'+#sort+'-'+#categoryId+'-'+#tagId")
    public Page<ArticleVO> page(long page, long size, String sort, Long categoryId, Long tagId) {
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 1);

        if (categoryId != null) {
            wrapper.eq(Article::getCategoryId, categoryId);
        }

        // 按标签筛选
        if (tagId != null) {
            List<Long> articleIds = articleTagMapper.selectList(
                    new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getTagId, tagId)
            ).stream().map(ArticleTag::getArticleId).toList();
            if (articleIds.isEmpty()) {
                return new Page<>(page, size, 0);
            }
            wrapper.in(Article::getId, articleIds);
        }

        // 排序
        if ("hot".equals(sort)) {
            wrapper.orderByDesc(Article::getViewCount);
        } else {
            wrapper.orderByDesc(Article::getCreateTime);
        }

        Page<Article> articlePage = articleMapper.selectPage(new Page<>(page, size), wrapper);
        Page<ArticleVO> voPage = new Page<>(page, size, articlePage.getTotal());
        voPage.setRecords(articlePage.getRecords().stream()
                .map(a -> toVO(a, getTagNames(a.getId())))
                .toList());
        return voPage;
    }

    @Override
    @Cacheable(value = "search", key = "#keyword+'-'+#page+'-'+#size")
    public Page<ArticleVO> search(String keyword, long page, long size) {
        log.info("搜索文章: keyword={}, page={}, size={}", keyword, page, size);

        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 1)
                .and(w -> w.like(Article::getTitle, keyword).or().like(Article::getContent, keyword));

        Page<Article> articlePage = articleMapper.selectPage(new Page<>(page, size), wrapper);
        Page<ArticleVO> voPage = new Page<>(page, size, articlePage.getTotal());
        voPage.setRecords(articlePage.getRecords().stream()
                .map(a -> toVO(a, getTagNames(a.getId())))
                .toList());
        return voPage;
    }

    @Override
    @CacheEvict(value = "articleDetail", key = "#articleId")
    public void like(Long userId, Long articleId) {
        log.info("点赞文章: userId={}, articleId={}", userId, articleId);
        String key = ARTICLE_LIKE_KEY + articleId;
        if (redisUtil.sIsMember(key, userId.toString())) {
            throw new BusinessException("已经点过赞了");
        }
        redisUtil.sAdd(key, userId.toString());
        articleMapper.incrLikeCount(articleId);
        redisUtil.zIncrBy(HOT_ARTICLES_KEY, String.valueOf(articleId), 3);
        log.info("点赞成功: userId={}, articleId={}", userId, articleId);
    }

    @Override
    @CacheEvict(value = "articleDetail", key = "#articleId")
    public void unlike(Long userId, Long articleId) {
        log.info("取消点赞: userId={}, articleId={}", userId, articleId);
        String key = ARTICLE_LIKE_KEY + articleId;
        if (!redisUtil.sIsMember(key, userId.toString())) {
            throw new BusinessException("还没有点过赞");
        }
        redisUtil.sRemove(key, userId.toString());
        articleMapper.decrLikeCount(articleId);
        log.info("取消点赞成功: userId={}, articleId={}", userId, articleId);
    }

    @Override
    public boolean isLiked(Long userId, Long articleId) {
        return redisUtil.sIsMember(ARTICLE_LIKE_KEY + articleId, userId.toString());
    }

    @Override
    @Cacheable(value = "hotArticles", key = "#limit")
    public List<ArticleVO> hotArticles(int limit) {
        // 先从Redis获取（ZSet已按score倒序排列）
        Set<Object> cached = redisUtil.zReverseRange(HOT_ARTICLES_KEY, 0, limit - 1);
        if (cached != null && !cached.isEmpty()) {
            List<Long> ids = cached.stream().map(o -> Long.valueOf(o.toString())).toList();
            List<Article> articles = articleMapper.selectBatchIds(ids);
            if (!articles.isEmpty()) {
                // selectBatchIds不保证顺序，需按Redis排序重建
                java.util.Map<Long, Article> articleMap = articles.stream()
                        .collect(java.util.stream.Collectors.toMap(Article::getId, a -> a));
                return ids.stream()
                        .filter(articleMap::containsKey)
                        .map(id -> toVO(articleMap.get(id), getTagNames(id)))
                        .limit(limit)
                        .toList();
            }
        }

        // 缓存不存在则从DB查询
        List<Article> articles = articleMapper.selectList(
                new LambdaQueryWrapper<Article>()
                        .eq(Article::getStatus, 1)
                        .orderByDesc(Article::getViewCount)
                        .last("LIMIT " + limit)
        );

        // 写入缓存
        for (Article article : articles) {
            redisUtil.zAdd(HOT_ARTICLES_KEY, String.valueOf(article.getId()), article.getViewCount());
        }
        redisUtil.expire(HOT_ARTICLES_KEY, 1, TimeUnit.HOURS);

        return articles.stream()
                .map(a -> toVO(a, getTagNames(a.getId())))
                .toList();
    }

    private List<String> getTagNames(Long articleId) {
        List<ArticleTag> articleTags = articleTagMapper.selectList(
                new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getArticleId, articleId)
        );
        if (articleTags.isEmpty()) return Collections.emptyList();

        List<Long> tagIds = articleTags.stream().map(ArticleTag::getTagId).toList();
        return tagMapper.selectBatchIds(tagIds).stream().map(Tag::getName).toList();
    }

    private List<String> tagIdsToNames(List<Long> tagIds) {
        if (tagIds == null || tagIds.isEmpty()) return Collections.emptyList();
        return tagMapper.selectBatchIds(tagIds).stream().map(Tag::getName).toList();
    }

    private ArticleVO toVO(Article article, List<String> tags) {
        ArticleVO vo = new ArticleVO();
        BeanUtil.copyProperties(article, vo);

        Category category = categoryMapper.selectById(article.getCategoryId());
        if (category != null) {
            vo.setCategoryName(category.getName());
        }

        User user = userService.getById(article.getUserId());
        if (user != null) {
            vo.setNickname(user.getNickname());
            vo.setAvatar(user.getAvatar());
        }

        vo.setTags(tags);
        return vo;
    }

    // ====== Admin use ======

    public Page<ArticleVO> adminPage(long page, long size) {
        Page<Article> articlePage = articleMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<Article>().orderByDesc(Article::getCreateTime)
        );
        Page<ArticleVO> voPage = new Page<>(page, size, articlePage.getTotal());
        voPage.setRecords(articlePage.getRecords().stream()
                .map(a -> toVO(a, getTagNames(a.getId())))
                .toList());
        return voPage;
    }

    public long countAll() {
        return articleMapper.countPublished();
    }

    public long sumViews() {
        return articleMapper.sumViewCount();
    }
}
