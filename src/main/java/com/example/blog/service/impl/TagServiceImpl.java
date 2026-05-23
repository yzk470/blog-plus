package com.example.blog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.blog.common.BusinessException;
import com.example.blog.entity.ArticleTag;
import com.example.blog.entity.Tag;
import com.example.blog.mapper.ArticleTagMapper;
import com.example.blog.mapper.TagMapper;
import com.example.blog.service.TagService;
import com.example.blog.vo.TagVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TagServiceImpl implements TagService {

    private final TagMapper tagMapper;
    private final ArticleTagMapper articleTagMapper;

    @Override
    @Transactional
    @CacheEvict(value = "tags", allEntries = true)
    public Tag create(String name) {
        log.info("新增标签: name={}", name);
        if (tagMapper.selectCount(new LambdaQueryWrapper<Tag>().eq(Tag::getName, name)) > 0) {
            throw new BusinessException("标签名称已存在");
        }
        Tag tag = new Tag();
        tag.setName(name);
        tagMapper.insert(tag);
        log.info("标签新增成功: id={}, name={}", tag.getId(), name);
        return tag;
    }

    @Override
    @Transactional
    @CacheEvict(value = "tags", allEntries = true)
    public void delete(Long id) {
        log.info("删除标签: id={}", id);
        if (tagMapper.selectById(id) == null) {
            throw new BusinessException("标签不存在");
        }
        tagMapper.deleteById(id);
        articleTagMapper.delete(new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getTagId, id));
        log.info("标签删除成功: id={}", id);
    }

    @Override
    @Cacheable(value = "tags", key = "'list'")
    public List<TagVO> listWithCount() {
        List<Tag> tags = tagMapper.selectList(
                new LambdaQueryWrapper<Tag>().orderByDesc(Tag::getCreateTime)
        );
        return tags.stream().map(t -> {
            TagVO vo = new TagVO();
            BeanUtil.copyProperties(t, vo);
            vo.setArticleCount(articleTagMapper.selectCount(
                    new LambdaQueryWrapper<ArticleTag>().eq(ArticleTag::getTagId, t.getId())
            ));
            return vo;
        }).toList();
    }

    @Override
    @Cacheable(value = "tags", key = "'hot-'+#limit")
    public List<TagVO> hotTags(int limit) {
        List<TagVO> all = listWithCount();
        return all.stream()
                .sorted((a, b) -> Long.compare(b.getArticleCount(), a.getArticleCount()))
                .limit(limit)
                .toList();
    }

    @Override
    public Tag getById(Long id) {
        return tagMapper.selectById(id);
    }
}
