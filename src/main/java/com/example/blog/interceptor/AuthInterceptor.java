package com.example.blog.interceptor;

import com.example.blog.common.BusinessException;
import com.example.blog.util.JwtUtil;
import com.example.blog.util.RedisUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final RedisUtil redisUtil;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        String uri = request.getRequestURI();

        // 非API请求(静态资源)直接放行; GET类型的公开API也放行
        boolean isPublicGet = !uri.startsWith("/api/")
                || ("GET".equalsIgnoreCase(method)
                    && (uri.startsWith("/api/articles") || uri.startsWith("/api/categories")
                        || uri.startsWith("/api/tags") || uri.startsWith("/api/comments/article")));

        String token = request.getHeader("Authorization");
        if (!StringUtils.hasText(token) || !token.startsWith("Bearer ")) {
            if (isPublicGet) return true;
            throw new BusinessException(401, "未登录或Token已过期");
        }

        token = token.substring(7);
        Long userId = jwtUtil.getUserId(token);

        if (userId == null) {
            if (isPublicGet) return true;
            throw new BusinessException(401, "Token无效或已过期");
        }

        String redisKey = "token:" + userId;
        String storedToken = redisUtil.get(redisKey, String.class);
        if (!token.equals(storedToken)) {
            if (isPublicGet) return true;
            log.warn("Token不匹配: userId={}", userId);
            throw new BusinessException(401, "账号已在其他设备登录或Token已过期");
        }

        request.setAttribute("userId", userId);
        request.setAttribute("username", jwtUtil.getUsername(token));
        return true;
    }
}
