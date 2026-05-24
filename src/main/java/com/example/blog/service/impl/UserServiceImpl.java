package com.example.blog.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.blog.common.BusinessException;
import com.example.blog.dto.*;
import com.example.blog.entity.User;
import com.example.blog.mapper.UserMapper;
import com.example.blog.service.UserService;
import com.example.blog.util.JwtUtil;
import com.example.blog.util.RedisUtil;
import com.example.blog.vo.LoginVO;
import com.example.blog.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final RedisUtil redisUtil;
    private static final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    @Override
    @Transactional
    public void register(RegisterDTO dto) {
        log.info("用户注册: username={}, nickname={}", dto.getUsername(), dto.getNickname());

        if (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername())) > 0) {
            throw new BusinessException("账号已存在");
        }
        if (dto.getEmail() != null && userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getEmail, dto.getEmail())) > 0) {
            throw new BusinessException("邮箱已被注册");
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setPassword(encoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setEmail(dto.getEmail());
        user.setRole(0);
        user.setStatus(1);
        userMapper.insert(user);

        log.info("用户注册成功: userId={}, username={}", user.getId(), user.getUsername());
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        log.info("用户登录: username={}", dto.getUsername());

        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, dto.getUsername()));
        if (user == null) {
            log.warn("登录失败-账号不存在: username={}", dto.getUsername());
            throw new BusinessException("账号或密码错误");
        }
        if (user.getStatus() == 0) {
            log.warn("登录失败-账号被禁用: username={}", dto.getUsername());
            throw new BusinessException("账号已被禁用");
        }
        if (!encoder.matches(dto.getPassword(), user.getPassword())) {
            log.warn("登录失败-密码错误: username={}", dto.getUsername());
            throw new BusinessException("账号或密码错误");
        }

        String token = jwtUtil.generateToken(user.getId(), user.getUsername());
        redisUtil.set("token:" + user.getId(), token, 7, TimeUnit.DAYS);

        UserVO userVO = toVO(user);
        log.info("用户登录成功: userId={}, username={}", user.getId(), user.getUsername());
        return LoginVO.builder().token(token).user(userVO).build();
    }

    @Override
    public void logout(Long userId) {
        log.info("用户退出登录: userId={}", userId);
        redisUtil.delete("token:" + userId);
    }

    @Override
    @Cacheable(value = "users", key = "#userId")
    public UserVO getCurrentUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return toVO(user);
    }

    @Override
    @Transactional
    @CacheEvict(value = "users", key = "#userId")
    public void updateInfo(Long userId, UserUpdateDTO dto) {
        log.info("修改用户信息: userId={}", userId);
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (dto.getNickname() != null && !dto.getNickname().isBlank()) user.setNickname(dto.getNickname());
        if (dto.getAvatar() != null) {
            String newAvatar = dto.getAvatar().isBlank() ? null : dto.getAvatar();
            String oldAvatar = user.getAvatar();
            user.setAvatar(newAvatar);
            if (oldAvatar != null && oldAvatar.startsWith("/uploads/")
                    && !oldAvatar.equals(newAvatar)) {
                try {
                    Path oldFile = Paths.get(uploadDir).toAbsolutePath().normalize().resolve(oldAvatar.substring(9));
                    Files.deleteIfExists(oldFile);
                    log.info("已删除旧头像文件: {}", oldFile);
                } catch (Exception e) {
                    log.warn("删除旧头像文件失败: {}", e.getMessage());
                }
            }
        }
        if (dto.getBio() != null) user.setBio(dto.getBio().isBlank() ? null : dto.getBio());
        userMapper.updateById(user);
        log.info("修改用户信息成功: userId={}", userId);
    }

    @Override
    @Transactional
    @CacheEvict(value = "users", key = "#userId")
    public void updatePassword(Long userId, PasswordDTO dto) {
        log.info("修改密码: userId={}", userId);
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (!encoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码错误");
        }
        user.setPassword(encoder.encode(dto.getNewPassword()));
        userMapper.updateById(user);

        // 清除token，要求重新登录
        redisUtil.delete("token:" + userId);
        log.info("修改密码成功，已清除Token: userId={}", userId);
    }

    @Override
    public User getById(Long id) {
        return userMapper.selectById(id);
    }

    @Override
    public Page<UserVO> adminUserPage(long page, long size) {
        log.info("管理员查询用户列表: page={}, size={}", page, size);
        Page<User> userPage = userMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<User>().orderByDesc(User::getCreateTime)
        );
        Page<UserVO> voPage = new Page<>(page, size, userPage.getTotal());
        voPage.setRecords(userPage.getRecords().stream().map(this::toVO).toList());
        return voPage;
    }

    @Override
    @Transactional
    @CacheEvict(value = "users", key = "#id")
    public void adminUpdateUserStatus(Long id, Integer status) {
        log.info("管理员修改用户状态: userId={}, status={}", id, status);
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        user.setStatus(status);
        userMapper.updateById(user);
        if (status == 0) {
            redisUtil.delete("token:" + id);
            log.info("用户被禁用，已清除Token: userId={}", id);
        }
    }

    @Override
    public long countAll() {
        return userMapper.selectCount(null);
    }

    private UserVO toVO(User user) {
        UserVO vo = new UserVO();
        BeanUtil.copyProperties(user, vo);
        return vo;
    }
}
