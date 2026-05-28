package cn.example.growthagent.interceptor;

import cn.example.growthagent.entity.User;
import cn.example.growthagent.repository.UserRepository;
import cn.example.growthagent.service.RedisCacheService;
import cn.example.growthagent.util.JwtUtil;
import cn.example.growthagent.util.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final RedisCacheService redisCacheService;

    public AuthInterceptor(UserRepository userRepository, JwtUtil jwtUtil, RedisCacheService redisCacheService) {
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.redisCacheService = redisCacheService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        if (token == null || token.isBlank()) {
            token = request.getHeader("X-User-Token");
        }

        if (token == null || token.isBlank()) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"未登录，请提供 Authorization: Bearer <token>\",\"data\":null}");
            return false;
        }

        // Check token blacklist
        if (redisCacheService.isTokenBlacklisted(token)) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"Token 已失效，请重新登录\",\"data\":null}");
            return false;
        }

        // Validate JWT
        if (!jwtUtil.isValid(token)) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"Token 无效或已过期\",\"data\":null}");
            return false;
        }

        Long userId = jwtUtil.getUserId(token);
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            response.setStatus(401);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"用户不存在\",\"data\":null}");
            return false;
        }

        UserContext.set(user);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
