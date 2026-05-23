package com.example.blog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.blog.common.BusinessException;
import com.example.blog.entity.Article;
import com.example.blog.entity.Category;
import com.example.blog.mapper.ArticleMapper;
import com.example.blog.mapper.CategoryMapper;
import com.example.blog.service.CategoryService;
import com.example.blog.vo.CategoryVO;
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
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;
    private final ArticleMapper articleMapper;

    @Override
    @Transactional
    @CacheEvict(value = "categories", allEntries = true)
    public Category create(String name, String description, Integer sort) {
        log.info("新增分类: name={}", name);
        if (categoryMapper.selectCount(new LambdaQueryWrapper<Category>().eq(Category::getName, name)) > 0) {
            throw new BusinessException("分类名称已存在");
        }
        Category category = new Category();
        category.setName(name);
        category.setDescription(description);
        category.setSort(sort != null ? sort : 0);
        categoryMapper.insert(category);
        log.info("分类新增成功: id={}, name={}", category.getId(), name);
        return category;
    }

    @Override
    @Transactional
    @CacheEvict(value = "categories", allEntries = true)
    public Category update(Long id, String name, String description, Integer sort) {
        log.info("修改分类: id={}, name={}", id, name);
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException("分类不存在");
        }
        if (name != null) {
            Category exist = categoryMapper.selectOne(new LambdaQueryWrapper<Category>().eq(Category::getName, name).ne(Category::getId, id));
            if (exist != null) {
                throw new BusinessException("分类名称已存在");
            }
            category.setName(name);
        }
        if (description != null) category.setDescription(description);
        if (sort != null) category.setSort(sort);
        categoryMapper.updateById(category);
        log.info("分类修改成功: id={}", id);
        return category;
    }

    @Override
    @Transactional
    @CacheEvict(value = "categories", allEntries = true)
    public void delete(Long id) {
        log.info("删除分类: id={}", id);
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException("分类不存在");
        }
        long articleCount = articleMapper.selectCount(new LambdaQueryWrapper<Article>().eq(Article::getCategoryId, id));
        if (articleCount > 0) {
            throw new BusinessException("该分类下有" + articleCount + "篇文章，无法删除");
        }
        categoryMapper.deleteById(id);
        log.info("分类删除成功: id={}", id);
    }

    @Override
    @Cacheable(value = "categories", key = "'list'")
    public List<CategoryVO> listWithCount() {
        List<Category> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<Category>().orderByAsc(Category::getSort)
        );
        return categories.stream().map(c -> {
            CategoryVO vo = new CategoryVO();
            BeanUtil.copyProperties(c, vo);
            vo.setArticleCount(articleMapper.selectCount(
                    new LambdaQueryWrapper<Article>().eq(Article::getCategoryId, c.getId()).eq(Article::getStatus, 1)
            ));
            return vo;
        }).toList();
    }

    @Override
    public Category getById(Long id) {
        return categoryMapper.selectById(id);
    }
}
